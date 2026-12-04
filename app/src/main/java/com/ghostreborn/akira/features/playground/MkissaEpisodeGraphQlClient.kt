package com.ghostreborn.akira.features.playground

import android.content.Context
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** Encrypted Mkissa episode GraphQL client. */
internal object MkissaEpisodeGraphQlClient {
    private const val PAGE_ORIGIN = MkissaCryptoEngine.DEFAULT_PAGE_ORIGIN
    private const val PAGE_REFERER = "$PAGE_ORIGIN/"
    private const val LANE = MkissaCryptoEngine.EPISODE_LANE
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    @Volatile private var cachedMaterial: MkissaCryptoEngine.BootstrapMaterial? = null
    private val cacheLock = Any()

    fun execute(context: Context, document: String, variables: JSONObject): Pair<Int, String> {
        require(document.contains(Regex("\\bepisode\\s*\\(", RegexOption.IGNORE_CASE))) {
            "The encrypted Mkissa client currently supports episode queries only"
        }
        val queryHash = MkissaCryptoEngine.queryHash(document)
        val material = getBootstrapMaterial(context, LANE)
        val body = buildRequestBody(document, variables, queryHash, material)
        val (status, responseBody) = postGraphQl(body)
        val response = try { JSONObject(responseBody) } catch (e: Exception) {
            throw IOException("Mkissa returned non-JSON response (HTTP $status)", e)
        }
        val encrypted = response.optJSONObject("data")?.optString("tobeparsed", "")?.takeIf { it.isNotBlank() }
        if (encrypted != null) {
            val plaintext = try {
                MkissaCryptoEngine.decryptPayload(encrypted, material.key)
            } catch (firstError: Exception) {
                invalidateCache()
                val fresh = getBootstrapMaterial(context, LANE, forceRefresh = true)
                try {
                    MkissaCryptoEngine.decryptPayload(encrypted, fresh.key)
                } catch (retryError: Exception) {
                    retryError.addSuppressed(firstError)
                    throw IOException("Episode response decryption failed after bootstrap refresh", retryError)
                }
            }
            return status to try { JSONObject(plaintext).toString(2) } catch (_: Exception) { plaintext }
        }
        return status to response.toString(2)
    }

    private fun buildRequestBody(
        document: String, variables: JSONObject, qh: String,
        material: MkissaCryptoEngine.BootstrapMaterial
    ): String {
        val aaReq = MkissaCryptoEngine.encryptRequestMetadata(
            material.key, material.epoch, qh, System.currentTimeMillis(), LANE
        )
        val extensions = JSONObject()
            .put("persistedQuery", JSONObject().put("version", 1).put("sha256Hash", qh))
            .put("k", LANE)
            .put("aaReq", aaReq)
        return JSONObject().put("query", document).put("variables", variables).put("extensions", extensions).toString()
    }

    private fun getBootstrapMaterial(context: Context, lane: String, forceRefresh: Boolean = false): MkissaCryptoEngine.BootstrapMaterial {
        val now = System.currentTimeMillis()
        if (!forceRefresh) cachedMaterial?.let { if (it.switchAt == null || now < it.switchAt) return it }
        synchronized(cacheLock) {
            if (forceRefresh) cachedMaterial = null
            else cachedMaterial?.let { if (it.switchAt == null || now < it.switchAt) return it }
            var lastError: Exception? = null
            for (candidate in MkissaCryptoEngine.epochCandidates(now)) {
                try {
                    val json = fetchBootstrap(context, candidate, lane)
                    val returnedLane = if (json.has("k") && !json.isNull("k")) json.optString("k") else lane
                    if (returnedLane != lane) throw IOException("Bootstrap lane mismatch: $returnedLane")
                    val epoch = json.optLong("epoch", Long.MIN_VALUE)
                    if (epoch == Long.MIN_VALUE) throw IOException("Bootstrap response omitted epoch")
                    val partB = json.optString("partB", "")
                    if (partB.isBlank()) throw IOException("Bootstrap response omitted partB")
                    val switchAt = if (json.has("switchAt") && !json.isNull("switchAt")) json.optLong("switchAt") else null
                    return MkissaCryptoEngine.BootstrapMaterial(
                        epoch, switchAt, MkissaCryptoEngine.deriveContentKey(partB)
                    ).also { cachedMaterial = it }
                } catch (e: MkissaCloudflareBlockException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw IOException("Unable to obtain Mkissa $lane bootstrap material: ${lastError?.message}", lastError)
        }
    }

    private fun fetchBootstrap(context: Context, epoch: Long, lane: String): JSONObject {
        val host = URL(PAGE_ORIGIN).host
        val signature = MkissaCryptoEngine.bootstrapSignature(epoch, lane, host, keyGroupForHost(host))
        val browserResponse = MkissaBrowserBootstrap.fetch(
            context = context,
            pageOrigin = PAGE_ORIGIN,
            referer = PAGE_REFERER,
            requestUrl = MkissaCryptoEngine.bootstrapUrl(lane),
            buildId = MkissaCryptoEngine.BUILD_ID,
            signature = signature
        )
        if (
            browserResponse.status == 403 &&
            browserResponse.body.contains("Sorry, you have been blocked", ignoreCase = true)
        ) {
            val rayId = Regex("Cloudflare Ray ID:\\s*([0-9a-fA-F]+)", RegexOption.IGNORE_CASE)
                .find(browserResponse.body)
                ?.groupValues
                ?.getOrNull(1)
            throw MkissaCloudflareBlockException(rayId)
        }
        if (browserResponse.status !in 200..299) {
            throw IOException("Bootstrap HTTP ${browserResponse.status}: ${browserResponse.body.take(1_000)}")
        }
        return try {
            JSONObject(browserResponse.body)
        } catch (error: Exception) {
            throw IOException("Browser bootstrap returned invalid JSON", error)
        }
    }

    private fun postGraphQl(body: String): Pair<Int, String> {
        val connection = (URL(MkissaCryptoEngine.GRAPHQL_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-build-id", MkissaCryptoEngine.BUILD_ID)
            setRequestProperty("Origin", PAGE_ORIGIN)
            setRequestProperty("Referer", PAGE_REFERER)
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IOException("GraphQL HTTP $status: ${response.take(1000)}")
            return status to response
        } finally { connection.disconnect() }
    }

    private fun keyGroupForHost(host: String): String {
        val normalized = host.lowercase().removePrefix("www.")
        return if (normalized.isBlank() || normalized in setOf("mkissa.to", "localhost", "127.0.0.1")) "mkissa"
        else if (normalized.startsWith("192.168.") || normalized in setOf("youtu-chan.com", "isekai2nd.com")) "mirror"
        else "mkissa"
    }

    private fun invalidateCache() { synchronized(cacheLock) { cachedMaterial = null } }
}
