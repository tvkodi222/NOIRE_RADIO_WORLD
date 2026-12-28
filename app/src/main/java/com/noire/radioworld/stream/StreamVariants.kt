package com.noire.radioworld.stream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class StreamVariant(
    val url: String,
    val codec: String?,
    val bitrate: Int?
) {
    fun label(): String {
        val c = codec ?: "Unknown"
        val b = if (bitrate != null) "$bitrate kbps" else "bitrate unknown"
        return "$c · $b"
    }
}

object StreamVariants {

    suspend fun detect(url: String): List<StreamVariant> = withContext(Dispatchers.IO) {
        val direct = guess(url)
        val lower = url.lowercase()
        if (lower.endsWith(".m3u") || lower.endsWith(".m3u8") || lower.endsWith(".pls")) {
            val body = fetch(url)
            val found = when {
                lower.endsWith(".pls") -> parsePls(body, url)
                else -> parseM3u(body, url)
            }
            if (found.isEmpty()) listOf(direct) else found.distinctBy { it.url }
        } else {
            listOf(direct)
        }
    }

    private fun fetch(url: String): String = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "NOIRE_RADIO_WORLD")
        val stream = conn.inputStream
        val text = stream.bufferedReader().use { it.readText() }
        conn.disconnect()
        text.take(256 * 1024)
    }.getOrDefault("")

    private fun parseM3u(body: String, base: String): List<StreamVariant> {
        return body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .map { guess(it) }
            .toList()
    }

    private fun parsePls(body: String, base: String): List<StreamVariant> {
        return body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("File", ignoreCase = true) && it.contains("=") }
            .mapNotNull { it.substringAfter("=").trim().takeIf { u -> u.startsWith("http") } }
            .map { guess(it) }
            .toList()
    }

    fun guess(url: String): StreamVariant {
        val lower = url.lowercase()
        val codec = when {
            lower.contains(".aac") || lower.contains("aac") -> "AAC"
            lower.contains(".m3u8") || lower.contains("hls") -> "AAC/HLS"
            lower.contains(".ogg") || lower.contains("ogg") -> "OGG"
            lower.contains(".mp3") || lower.contains("mp3") -> "MP3"
            else -> null
        }
        val bitrate = Regex("(\\d{2,3})\\s*kbps", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.get(1)?.toIntOrNull()
        return StreamVariant(url, codec, bitrate)
    }
}
