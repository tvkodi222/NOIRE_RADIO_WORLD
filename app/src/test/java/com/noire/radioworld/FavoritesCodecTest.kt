package com.noire.radioworld

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesCodecTest {

    private fun station(
        url: String = "https://radio.rs/stream",
        name: String = "Radio",
        country: String = "RS",
        codec: String = "MP3",
        bitrate: Int = 128,
    ) = SavedStation(
        url = url,
        name = name,
        country = country,
        codec = codec,
        bitrate = bitrate,
    )

    @Test
    fun `round trip preserves all fields`() {
        val original = listOf(station())
        val decoded = FavoritesCodec.decode(FavoritesCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun `legacy plain url is accepted`() {
        val decoded = FavoritesCodec.decode("""["https://radio.rs/live"]""")
        assertEquals(1, decoded.size)
        assertEquals("https://radio.rs/live", decoded.first().url)
    }

    @Test
    fun `nested legacy json is accepted`() {
        val raw = """[{"url":"{\"url\":\"https://radio.rs/aac\"}","name":"Nested"}]"""
        val decoded = FavoritesCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals("https://radio.rs/aac", decoded.first().url)
        assertEquals("Nested", decoded.first().name)
    }

    @Test
    fun `merge preserves country when incoming is blank`() {
        val merged = FavoritesCodec.merge(station(country = "RS"), station(country = ""))
        assertEquals("RS", merged.country)
    }

    @Test
    fun `merge preserves bitrate when incoming is zero`() {
        val merged = FavoritesCodec.merge(station(bitrate = 192), station(bitrate = 0))
        assertEquals(192, merged.bitrate)
    }

    @Test
    fun `upsert replaces existing station without duplicates`() {
        val updated = FavoritesCodec.upsert(listOf(station(name = "Old")), station(name = "New"))
        assertEquals(1, updated.size)
        assertEquals("New", updated.first().name)
    }

    @Test
    fun `upsert appends new station`() {
        val result = FavoritesCodec.upsert(listOf(station(url = "https://a.rs")), station(url = "https://b.rs"))
        assertEquals(2, result.size)
    }

    @Test
    fun `remove deletes only matching url`() {
        val first = station(url = "https://a.rs")
        val second = station(url = "https://b.rs")
        val result = FavoritesCodec.remove(listOf(first, second), "https://a.rs")
        assertEquals(listOf(second), result)
    }

    @Test
    fun `invalid entries are ignored`() {
        val raw = """["nije-url", null, {"url":""}, "https://ok.rs"]"""
        val decoded = FavoritesCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertTrue(decoded.first().url.startsWith("https://"))
    }
}
