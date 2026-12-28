package com.noire.radioworld

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object StationSearch {
    data class Page(val items: List<SavedStation>, val hasMore: Boolean)

    suspend fun search(query: String, local: List<SavedStation>, offset: Int = 0): Page =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isBlank()) return@withContext Page(local, false)
            val localHits = if (offset == 0) local.filter {
                it.title().contains(q, true) || it.url.contains(q, true)
            } else emptyList()
            val remote = runCatching { fetch(q, offset) }.getOrDefault(emptyList())
            Page((localHits + remote).distinctBy { it.url }, remote.size >= PAGE_SIZE)
        }

    private const val PAGE_SIZE = 25

    private fun fetch(q: String, offset: Int): List<SavedStation> {
        val encoded = URLEncoder.encode(q, "UTF-8")
        val conn = URL(
            "https://de1.api.radio-browser.info/json/stations/search" +
                "?hidebroken=true&limit=$PAGE_SIZE&offset=$offset&name=$encoded"
        ).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", "NoireRadioWorld/3.1")
        return try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val url = o.optString("url_resolved").ifBlank { o.optString("url") }
                if (!url.startsWith("http")) null else SavedStation(
                    url = url,
                    name = o.optString("name"),
                    codec = o.optString("codec"),
                    bitrate = o.optInt("bitrate", 0)
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun enrich(stations: List<SavedStation>): List<SavedStation> =
        withContext(Dispatchers.IO) {
            stations.map { s ->
                if (s.name.isNotBlank()) s else lookup(s.url) ?: s
            }
        }

    private fun lookup(url: String): SavedStation? = runCatching {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val conn = URL(
            "https://de1.api.radio-browser.info/json/stations/byurl?url=$encoded"
        ).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 10000
        conn.setRequestProperty("User-Agent", "NoireRadioWorld/3.2")
        try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            val o = arr.optJSONObject(0) ?: return null
            SavedStation(
                url = url,
                name = o.optString("name"),
                codec = o.optString("codec"),
                bitrate = o.optInt("bitrate", 0)
            )
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

}
