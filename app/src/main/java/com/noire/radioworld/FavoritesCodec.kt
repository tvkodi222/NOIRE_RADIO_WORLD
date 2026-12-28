package com.noire.radioworld

import org.json.JSONArray
import org.json.JSONObject

object FavoritesCodec {

    fun decode(raw: String): List<SavedStation> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index)
            if (obj != null) parse(obj.toString()) else parse(array.optString(index))
        }.distinctBy { it.url }
    }.getOrDefault(emptyList())

    fun encode(stations: List<SavedStation>): String {
        val array = JSONArray()
        stations.forEach { station ->
            array.put(
                JSONObject()
                    .put("url", station.url)
                    .put("name", station.name)
                    .put("codec", station.codec)
                    .put("bitrate", station.bitrate)
                    .put("country", station.country)
            )
        }
        return array.toString()
    }

    fun merge(existing: SavedStation, incoming: SavedStation): SavedStation =
        incoming.copy(
            name = incoming.name.ifBlank { existing.name },
            codec = incoming.codec.ifBlank { existing.codec },
            bitrate = if (incoming.bitrate > 0) incoming.bitrate else existing.bitrate,
            country = incoming.country.ifBlank { existing.country },
        )

    fun upsert(stations: List<SavedStation>, station: SavedStation): List<SavedStation> {
        val index = stations.indexOfFirst { it.url == station.url }
        return if (index >= 0) {
            stations.toMutableList().also { it[index] = merge(it[index], station) }
        } else {
            stations + station
        }
    }

    fun remove(stations: List<SavedStation>, url: String): List<SavedStation> =
        stations.filterNot { it.url == url }

    private fun parse(raw: String, depth: Int = 0): SavedStation? {
        if (depth > 5) return null
        val text = raw.trim()
        if (text.isEmpty()) return null

        if (text.startsWith("{")) {
            val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
            val inner = parse(obj.optString("url"), depth + 1) ?: return null
            return inner.copy(
                name = obj.optString("name").ifBlank { inner.name },
                codec = obj.optString("codec").ifBlank { inner.codec },
                bitrate = obj.optInt("bitrate", 0).takeIf { it > 0 } ?: inner.bitrate,
                country = obj.optString("country").ifBlank { inner.country },
            )
        }

        return if (text.startsWith("http://") || text.startsWith("https://")) {
            SavedStation(url = text)
        } else {
            null
        }
    }
}
