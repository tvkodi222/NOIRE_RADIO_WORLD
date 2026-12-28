package com.noire.radioworld

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedStation(
    val url: String,
    val name: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val country: String = ""
) {
    fun title(): String {
        val n = name.trim()
        return if (n.isNotBlank() && n != "Nepoznata stanica") n else url
    }

    fun quality(): String {
        val c = codec.trim().uppercase()
        return when {
            c.isNotBlank() && bitrate > 0 -> "$c $bitrate kbps"
            c.isNotBlank() -> c
            bitrate > 0 -> "$bitrate kbps"
            else -> "Unknown"
        }
    }
}

object FavoriteStore {
    private const val PREFS = "noire_radio"
    private const val KEY = "favorite_urls"

    private fun parseUrl(raw: String, depth: Int = 0): SavedStation? {
        if (depth > 5) return null
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (text.startsWith("{")) {
            val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
            val inner = parseUrl(obj.optString("url"), depth + 1) ?: return null
            return inner.copy(
                name = obj.optString("name").ifBlank { inner.name },
                codec = obj.optString("codec").ifBlank { inner.codec },
                bitrate = obj.optInt("bitrate", 0).takeIf { it > 0 } ?: inner.bitrate,
                country = obj.optString("country").ifBlank { inner.country }
            )
        }
        return if (text.startsWith("http://") || text.startsWith("https://")) {
            SavedStation(url = text)
        } else null
    }

    @Synchronized
    fun load(context: Context): List<SavedStation> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i)
                if (obj != null) parseUrl(obj.toString()) else parseUrl(arr.optString(i))
            }.distinctBy { it.url }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun save(context: Context, stations: List<SavedStation>) {
        val arr = JSONArray()
        stations.forEach { s ->
            arr.put(
                JSONObject()
                    .put("url", s.url)
                    .put("name", s.name)
                    .put("codec", s.codec)
                    .put("bitrate", s.bitrate)
                    .put("country", s.country)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun repair(context: Context): List<SavedStation> {
        val cleaned = load(context)
        save(context, cleaned)
        return cleaned
    }

    @Synchronized
    fun remove(context: Context, url: String): List<SavedStation> {
        val updated = load(context).filterNot { it.url == url }
        save(context, updated)
        return updated
    }

    @Synchronized
    fun upsert(context: Context, station: SavedStation): List<SavedStation> {
        val current = load(context)
        val index = current.indexOfFirst { it.url == station.url }
        val merged = if (index >= 0) {
            val old = current[index]
            station.copy(
                name = station.name.ifBlank { old.name },
                codec = station.codec.ifBlank { old.codec },
                bitrate = if (station.bitrate > 0) station.bitrate else old.bitrate,
                country = station.country.ifBlank { old.country },
            )
        } else station
        val updated = if (index >= 0) {
            current.toMutableList().also { it[index] = merged }
        } else {
            current + merged
        }
        save(context, updated)
        return updated
    }
}
