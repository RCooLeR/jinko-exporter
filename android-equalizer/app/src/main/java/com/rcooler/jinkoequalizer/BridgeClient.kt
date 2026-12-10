package com.rcooler.jinkoequalizer

import java.net.HttpURLConnection
import java.net.URI
import java.time.Instant
import java.io.InputStream
import java.io.ByteArrayOutputStream

object BridgeClient {
    fun validateUrl(value: String): URI {
        val uri = try { URI(value.trim()) } catch (_: Exception) {
            throw IllegalArgumentException("Enter a valid HTTPS metrics URL")
        }
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null &&
            uri.rawQuery == null && uri.fragment == null && (uri.port == -1 || uri.port in 1..65535)) { "Use HTTPS without credentials, query parameters or fragments" }
        return uri
    }

    fun fetch(url: String): BridgeReading {
        val connection = validateUrl(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "text/plain")
        try {
            require(connection.responseCode == 200) { "Bridge returned HTTP ${connection.responseCode}" }
            val bytes = connection.inputStream.use { it.readBounded(2_000_000) }
            require(bytes.size <= 2_000_000) { "Bridge response is too large" }
            return BridgeMetrics.parse(bytes.toString(Charsets.UTF_8), Instant.now())
        } finally {
            connection.disconnect()
        }
    }
}

fun InputStream.readBounded(limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit + 1 - result.size()))
        if (count < 0) return result.toByteArray()
        result.write(buffer, 0, count)
        require(result.size() <= limit) { "Input is too large" }
    }
}
