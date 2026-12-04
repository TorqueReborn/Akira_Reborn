package com.ghostreborn.akira.features.playground

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Mkissa bundle build 193 content-lane crypto implementation. */
internal object MkissaCryptoEngine {
    const val BUILD_ID = "193"
    const val EPISODE_LANE = "k7"
    const val DEFAULT_PAGE_ORIGIN = "https://nexanime.app"
    const val DEFAULT_PAGE_HOST = "nexanime.app"
    const val API_ORIGIN = "https://api.mkissa.net"
    const val GRAPHQL_URL = "$API_ORIGIN/api"
    const val BOOTSTRAP_PATH = "/client-crypto/v1/bootstrap"

    private const val BOOT_PREFIX = "ueQcEF8Ty:"
    private const val KEY_GROUP = "mkissa"
    private const val EPOCH_LENGTH_MS = 315_360_000_000L
    private const val EPOCH_GRACE_MS = 86_400_000L
    private const val REQUEST_TIME_BUCKET_MS = 300_000L
    private const val B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val fragments = arrayOf("hI3RQE5scOQ=", "aZlAcGKA4p8=", "BpZqf9YyKxs=", "iXO5zhmOKgI=")

    data class BootstrapMaterial(val epoch: Long, val switchAt: Long?, val key: ByteArray)

    fun deriveMask(buildId: String = BUILD_ID): ByteArray {
        require(buildId.isNotEmpty())
        val salt = ByteArray(32) { i ->
            (buildId[i % buildId.length].code xor ((i * 205 + 41) and 0xff)).toByte()
        }
        val result = ByteArray(32)
        fragments.forEachIndexed { fi, fragment ->
            val bytes = base64Decode(fragment)
            require(bytes.size == 8)
            for (j in 0 until 8) {
                result[fi * 8 + j] = (bytes[j].toInt() xor salt[fi * 8 + j].toInt() xor
                    ((fi * 215 + j * 80) and 0xff)).toByte()
            }
        }
        return result
    }

    fun deriveContentKey(partBBase64: String, buildId: String = BUILD_ID): ByteArray {
        val partB = base64Decode(partBBase64)
        require(partB.size >= 32) { "Invalid bootstrap partB: expected at least 32 bytes" }
        val mask = deriveMask(buildId)
        return ByteArray(32) { (partB[it].toInt() xor mask[it].toInt()).toByte() }
    }

    fun bootstrapUrl(lane: String = EPISODE_LANE, apiOrigin: String = API_ORIGIN): String {
        require(lane.isNotBlank())
        return "${apiOrigin.trimEnd('/')}$BOOTSTRAP_PATH?buildId=$BUILD_ID&k=$lane"
    }

    fun bootstrapSignature(
        epoch: Long,
        lane: String = EPISODE_LANE,
        refererHost: String = DEFAULT_PAGE_HOST,
        keyGroup: String = KEY_GROUP,
        buildId: String = BUILD_ID
    ): String {
        val host = refererHost.trim().lowercase().removePrefix("www.")
        require(host.isNotBlank() && lane.isNotBlank())
        val first = hmacSha256(deriveMask(buildId), "$BOOT_PREFIX$buildId")
        return hmacSha256(first, "$lane:$buildId:$host:$keyGroup:$epoch").toHex()
    }

    fun epochCandidates(nowMillis: Long): List<Long> {
        val current = Math.floorDiv(nowMillis, EPOCH_LENGTH_MS)
        val first = if (nowMillis - current * EPOCH_LENGTH_MS < EPOCH_GRACE_MS && current > 0) current - 1 else current
        return listOf(first, current).distinct()
    }

    fun queryHash(document: String): String = sha256(document.toByteArray(StandardCharsets.UTF_8)).toHex()
    fun requestTimestamp(nowMillis: Long): Long = Math.floorDiv(nowMillis, REQUEST_TIME_BUCKET_MS) * REQUEST_TIME_BUCKET_MS

    fun requestIv(epoch: Long, buildId: String, queryHash: String, timestamp: Long, lane: String): ByteArray =
        sha256("$epoch:$buildId:$queryHash:$timestamp:$lane".toByteArray(StandardCharsets.UTF_8)).copyOfRange(0, 12)

    fun requestMetadataJson(
        epoch: Long, queryHash: String, timestamp: Long,
        lane: String = EPISODE_LANE, buildId: String = BUILD_ID
    ): String {
        require(queryHash.matches(Regex("[0-9a-f]{64}")) && lane.isNotBlank())
        return "{\"v\":1,\"ts\":$timestamp,\"epoch\":$epoch,\"buildId\":\"$buildId\",\"qh\":\"$queryHash\",\"k\":\"$lane\"}"
    }

    fun encryptRequestMetadata(
        key: ByteArray, epoch: Long, queryHash: String, nowMillis: Long,
        lane: String = EPISODE_LANE, buildId: String = BUILD_ID
    ): String {
        val timestamp = requestTimestamp(nowMillis)
        val iv = requestIv(epoch, buildId, queryHash, timestamp, lane)
        val plain = requestMetadataJson(epoch, queryHash, timestamp, lane, buildId).toByteArray(StandardCharsets.UTF_8)
        return encryptEnvelope(key, iv, plain)
    }

    fun encryptEnvelope(key: ByteArray, iv: ByteArray, plaintext: ByteArray): String {
        require(key.size == 32 && iv.size == 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plaintext)
        return base64Encode(byteArrayOf(1) + iv + encrypted)
    }

    fun decryptPayload(payloadBase64: String, key: ByteArray): String {
        require(key.size == 32)
        val envelope = base64Decode(payloadBase64)
        require(envelope.size >= 29 && envelope[0].toInt() == 1) { "Invalid Mkissa encrypted envelope" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, envelope.copyOfRange(1, 13)))
        return String(cipher.doFinal(envelope.copyOfRange(13, envelope.size)), StandardCharsets.UTF_8)
    }

    fun base64Decode(input: String): ByteArray {
        val text = input.filterNot { it.isWhitespace() }
        require(text.length % 4 == 0)
        if (text.isEmpty()) return ByteArray(0)
        val pad = when { text.endsWith("==") -> 2; text.endsWith("=") -> 1; else -> 0 }
        val out = ByteArray(text.length / 4 * 3 - pad)
        var oi = 0
        var i = 0
        while (i < text.length) {
            val a = decodeB64(text[i++]); val b = decodeB64(text[i++])
            val cChar = text[i++]; val dChar = text[i++]
            val c = if (cChar == '=') 0 else decodeB64(cChar)
            val d = if (dChar == '=') 0 else decodeB64(dChar)
            require(cChar != '=' || dChar == '=')
            require(dChar != '=' || i == text.length)
            val block = (a shl 18) or (b shl 12) or (c shl 6) or d
            if (oi < out.size) out[oi++] = (block ushr 16).toByte()
            if (oi < out.size) out[oi++] = (block ushr 8).toByte()
            if (oi < out.size) out[oi++] = block.toByte()
        }
        return out
    }

    fun base64Encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val a = bytes[i++].toInt() and 255
            val hasB = i < bytes.size
            val b = if (hasB) bytes[i++].toInt() and 255 else 0
            val hasC = i < bytes.size
            val c = if (hasC) bytes[i++].toInt() and 255 else 0
            out.append(B64[a ushr 2])
            out.append(B64[((a and 3) shl 4) or (b ushr 4)])
            out.append(if (hasB) B64[((b and 15) shl 2) or (c ushr 6)] else '=')
            out.append(if (hasC) B64[c and 63] else '=')
        }
        return out.toString()
    }

    fun bytesToHex(bytes: ByteArray): String = bytes.toHex()
    private fun decodeB64(c: Char): Int = B64.indexOf(c).also { require(it >= 0) { "Invalid Base64 character" } }
    private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun hmacSha256(key: ByteArray, text: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(text.toByteArray(StandardCharsets.UTF_8))
    }
    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 255) }
}
