package com.noire.radioworld

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object StationCatalog {
    private const val BASE = "https://de1.api.radio-browser.info/json/stations"
    private val EX_YU = listOf("RS", "HR", "BA", "SI", "MK", "ME")
    private val EUROPE = listOf(
        "AL", "AD", "AT", "BY", "BE", "BG", "CY", "CZ", "DK", "EE", "FI",
        "FR", "DE", "GR", "HU", "IS", "IE", "IT", "XK", "LV", "LI", "LT",
        "LU", "MT", "MD", "MC", "NL", "NO", "PL", "PT", "RO", "RU", "SM",
        "SK", "ES", "SE", "CH", "TR", "UA", "GB", "VA"
    )

    data class Region(val label: String, val codes: List<String>, val limitPerCountry: Int)

    fun regions(): List<Region> = listOf(
        Region("EX-YU", EX_YU, 170),
        Region("EVROPA", EUROPE, 50),
        Region("SVET", emptyList(), 3000)
    )

    suspend fun load(region: Region): List<SavedStation> = withContext(Dispatchers.IO) {
        val raw = if (region.codes.isEmpty()) {
            top(region.limitPerCountry)
        } else {
            region.codes.flatMap { byCountry(it, region.limitPerCountry) }
        }
        raw.distinctBy { it.url }.sortedBy { it.country.ifBlank { "~" } }
    }

    private fun byCountry(code: String, limit: Int): List<SavedStation> =
        get("$BASE/bycountrycodeexact/$code?hidebroken=true&order=clickcount&reverse=true&limit=$limit")

    private fun top(limit: Int): List<SavedStation> {
        val out = mutableListOf<SavedStation>()
        var offset = 0
        while (out.size < limit) {
            val take = minOf(500, limit - out.size)
            val page = get("$BASE/topclick?hidebroken=true&limit=$take&offset=$offset")
            if (page.isEmpty()) break
            out += page
            offset += page.size
        }
        return out
    }

    private fun get(url: String): List<SavedStation> = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 12000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "NoireRadioWorld/3.4")
        try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val u = o.optString("url_resolved").ifBlank { o.optString("url") }
                if (!u.startsWith("http")) null else SavedStation(
                    url = u,
                    name = o.optString("name"),
                    codec = o.optString("codec"),
                    bitrate = o.optInt("bitrate", 0),
                    country = o.optString("country")
                )
            }
        } finally { conn.disconnect() }
    }.getOrDefault(emptyList())
}
