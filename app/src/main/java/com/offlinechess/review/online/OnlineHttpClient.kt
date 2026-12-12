package com.offlinechess.review.online

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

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
 * Enforces explicit connect/read timeouts, strict HTTPS host allowlisting across redirects,
 * and a hard byte cap so malformed upstream responses can never exhaust memory.
 */
class UrlConnectionHttpFetcher(
    private val connectTimeoutMs: Int = 12_000,
    private val readTimeoutMs: Int = 20_000,
    private val maxBodyBytes: Int = 8 * 1024 * 1024
) : HttpTextFetcher {

    override fun get(url: String, headers: Map<String, String>): HttpTextResponse {
        var currentUri = parseAndValidateAllowedUri(url)
        var redirects = 0

        while (true) {
            val connection = (URL(currentUri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                for ((key, value) in headers) {
                    setRequestProperty(key, value)
                }
            }
            try {
                val code = connection.responseCode
                if (code in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location")?.trim()
                        ?: throw IOException("Redirect response missing Location header")
                    if (redirects >= MAX_REDIRECTS) {
                        throw IOException("Too many redirects")
                    }
                    val resolved = try {
                        currentUri.resolve(location)
                    } catch (e: Exception) {
                        throw IOException("Invalid redirect target", e)
                    }
                    currentUri = validateAllowedUri(resolved)
                    redirects++
                    continue
                }

                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val body = stream?.use { readBoundedUtf8(it, maxBodyBytes) }.orEmpty()
                return HttpTextResponse(statusCode = code, body = body)
            } finally {
                connection.disconnect()
            }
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
        const val USER_AGENT = "BrilliantAnalyser/1.1.4 (Android; Chess Game Review)"
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val ALLOWED_HOSTS = setOf(
            "api.chess.com",
            "chess.com",
            "www.chess.com",
            "lichess.org",
            "www.lichess.org"
        )

        internal fun isAllowedHttpsUrl(rawUrl: String): Boolean = try {
            parseAndValidateAllowedUri(rawUrl)
            true
        } catch (_: IOException) {
            false
        }

        private fun parseAndValidateAllowedUri(rawUrl: String): URI {
            val uri = try {
                URI(rawUrl.trim())
            } catch (e: Exception) {
                throw IOException("Invalid request URL", e)
            }
            return validateAllowedUri(uri)
        }

        private fun validateAllowedUri(uri: URI): URI {
            val scheme = uri.scheme?.lowercase(Locale.US)
            val host = uri.host?.lowercase(Locale.US)
            if (scheme != "https" || host.isNullOrBlank()) {
                throw IOException("Disallowed request scheme or host")
            }
            if (!uri.userInfo.isNullOrEmpty()) {
                throw IOException("Credentials in request URL are not allowed")
            }
            if (uri.port != -1 && uri.port != 443) {
                throw IOException("Disallowed port in request URL")
            }
            if (host !in ALLOWED_HOSTS) {
                throw IOException("Disallowed host: $host")
            }
            return uri
        }
    }
}
