package com.noire.radioworld.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.log10

object AutoEq {
    data class Entry(val name: String, val path: String, val source: String)
    private const val RAW = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results"
    val bands = floatArrayOf(31f,62f,125f,250f,500f,1000f,2000f,4000f,8000f,16000f)

    suspend fun index(ctx: Context): List<Entry> = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, "autoeq_index.md")
        val text = if (f.exists() && f.length() > 1000) f.readText() else {
            val t = http("$RAW/INDEX.md")
            if (t.isNotBlank()) f.writeText(t)
            t
        }
        parse(text)
    }

    private fun parse(text: String): List<Entry> {
        val re = Regex("""- \[(.+?)\]\(\./(.+?)\) by (.+)""")
        return text.lineSequence().mapNotNull { line ->
            val m = re.find(line) ?: return@mapNotNull null
            Entry(m.groupValues[1], m.groupValues[2], m.groupValues[3].trim())
        }.toList()
    }

    suspend fun curve(entry: Entry): FloatArray? = withContext(Dispatchers.IO) {
        val seg = entry.path.substringAfterLast('/')
        val url = "$RAW/${entry.path}/$seg%20GraphicEQ.txt"
        val txt = runCatching { http(url) }.getOrNull() ?: return@withContext null
        val pairs = txt.substringAfter("GraphicEQ:", txt).split(";").mapNotNull {
            val p = it.trim().split(Regex("\\s+"))
            if (p.size >= 2) runCatching { p[0].toFloat() to p[1].toFloat() }.getOrNull() else null
        }
        if (pairs.isEmpty()) return@withContext null
        FloatArray(bands.size) { i -> interp(pairs, bands[i]).coerceIn(-12f, 12f) }
    }

    private fun interp(p: List<Pair<Float,Float>>, f: Float): Float {
        if (f <= p.first().first) return p.first().second
        if (f >= p.last().first) return p.last().second
        for (i in 0 until p.size - 1) {
            val a = p[i]; val b = p[i+1]
            if (f >= a.first && f <= b.first) {
                val t = ((log10(f.toDouble()) - log10(a.first.toDouble())) /
                        (log10(b.first.toDouble()) - log10(a.first.toDouble()))).toFloat()
                return a.second + t * (b.second - a.second)
            }
        }
        return 0f
    }

    private fun http(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "NoireRadioWorld/3.3")
        return try {
            if (c.responseCode !in 200..299) "" else c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }
}
