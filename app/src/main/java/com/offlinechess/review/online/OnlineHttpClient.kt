package com.offlinechess.review.online

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class HttpTextResponse(
    val statusCode: Int,
    val body: String
)

fun interface HttpTextFetcher {
    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String>): HttpTextResponse
}

/**
 * Lightweight, dependency-free HTTPS GET client using Android's standard [HttpURLConnection].
 * Enforces explicit connect/read timeouts and a hard byte cap so malformed upstream responses
 * can never exhaust memory.
 */
class UrlConnectionHttpFetcher(
    private val connectTimeoutMs: Int = 12_000,
    private val readTimeoutMs: Int = 20_000,
    private val maxBodyBytes: Int = 8 * 1024 * 1024
) : HttpTextFetcher {

    override fun get(url: String, headers: Map<String, String>): HttpTextResponse {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            for ((key, value) in headers) {
                setRequestProperty(key, value)
            }
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.use { readBoundedUtf8(it, maxBodyBytes) }.orEmpty()
            HttpTextResponse(statusCode = code, body = body)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = stream.read(buf)
            if (n <= 0) break
            val allowed = minOf(n, maxBytes - total)
            if (allowed > 0) {
                out.write(buf, 0, allowed)
                total += allowed
            }
            if (total >= maxBytes) break
        }
        return out.toString(Charsets.UTF_8.name())
    }

    companion object {
        const val USER_AGENT = "BrilliantAnalyser/1.1 (Android; Chess Game Review)"
    }
}
