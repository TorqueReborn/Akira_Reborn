package com.ghostreborn.akira.ui.login

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object AuthRepository {
    private const val API_URL = "https://api.mkissa.net/api"
    private const val BUILD_ID = "194"

    private const val AUTHENTICATE_MUTATION = """
mutation(
  ${'$'}username: String
  ${'$'}email: String
  ${'$'}password: String!
  ${'$'}recaptchCode: String
  ${'$'}captchaProvider: String
) {
  authenticate(
    serviceName: "password"
    params: {
      user: { username: ${'$'}username, email: ${'$'}email }
      password: ${'$'}password
      recaptchCode: ${'$'}recaptchCode
      captchaProvider: ${'$'}captchaProvider
    }
  ) {
    sessionId
    tokens {
      refreshToken
      accessToken
    }
    user {
      _id
      username
      displayName
      picture
      emails {
        verified
        address
      }
    }
  }
}
"""

    fun hashPasswordToSha256(password: String): String {
        val trimmed = password.trim()
        val isSha256 = trimmed.length == 64 && trimmed.all { (it in '0'..'9') || (it in 'a'..'f') || (it in 'A'..'F') }
        if (isSha256) return trimmed.lowercase()

        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(trimmed.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun authenticate(
        usernameOrEmail: String,
        rawPassword: String,
        recaptchCode: String,
        captchaProvider: String = "turnstile",
    ): String = withContext(Dispatchers.IO) {
        val trimmedIdentifier = usernameOrEmail.trim()
        val hashedPassword = hashPasswordToSha256(rawPassword)
        val isEmail = trimmedIdentifier.contains("@")

        val variablesObj = JSONObject().apply {
            if (isEmail) {
                put("email", trimmedIdentifier)
            } else {
                put("username", trimmedIdentifier)
            }
            put("password", hashedPassword)
            put("recaptchCode", recaptchCode.trim())
            put("captchaProvider", captchaProvider)
        }

        val requestBodyObj = JSONObject().apply {
            put("query", AUTHENTICATE_MUTATION.trimIndent())
            put("variables", variablesObj)
        }

        val url = URL(API_URL)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 20000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:155.0) Gecko/20100101 Firefox/155.0",
            )
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Origin", "https://youtu-chan.com")
            setRequestProperty("Referer", "https://youtu-chan.com/")
            setRequestProperty("x-build-id", BUILD_ID)
            setRequestProperty("Host", "api.mkissa.net")
            setRequestProperty("Sec-Fetch-Dest", "empty")
            setRequestProperty("Sec-Fetch-Mode", "cors")
            setRequestProperty("Sec-Fetch-Site", "cross-site")
            setRequestProperty("Priority", "u=4")
        }

        try {
            connection.outputStream.use { os ->
                os.write(requestBodyObj.toString().toByteArray(Charsets.UTF_8))
            }

            val statusCode = connection.responseCode
            val inputStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val rawResponse = inputStream?.bufferedReader()?.use { it.readText() } ?: ""

            rawResponse.ifBlank { "HTTP $statusCode (Empty Response)" }
        } catch (e: Exception) {
            e.message ?: "Authentication network error occurred"
        } finally {
            connection.disconnect()
        }
    }
}
