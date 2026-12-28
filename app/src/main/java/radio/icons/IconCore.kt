package radio.icons

import org.jsoup.Jsoup
import java.io.File

enum class IconSource { APPLE_TOUCH, LINK_ICON, STANDARD_PATH, SOCIAL, EXTERNAL }

data class IconCandidate(val url: String, val source: IconSource, val declaredPx: Int = 0)

data class StationIcon(
    val url: String,
    val source: IconSource,
    val size: Int,
    val isVector: Boolean,
    val file: File,
)

object IconHtmlParser {
    fun parse(html: String, pageUrl: String): List<IconCandidate> {
        val doc = Jsoup.parse(html, pageUrl)
        val links = doc.select("link[rel][href]").mapNotNull { el ->
            val rel = el.attr("rel").lowercase().split(Regex("\\s+"))
            val source = when {
                rel.any { it.startsWith("apple-touch-icon") } -> IconSource.APPLE_TOUCH
                "icon" in rel -> IconSource.LINK_ICON
                else -> return@mapNotNull null
            }
            val declared = Regex("(\\d+)[xX](\\d+)").findAll(el.attr("sizes"))
                .mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull()
                ?: if (source == IconSource.APPLE_TOUCH) 180 else 0
            IconCandidate(el.absUrl("href"), source, declared)
        }
        val social = doc.select(
            "meta[property=og:image], meta[name=twitter:image], meta[property=twitter:image]"
        ).map { IconCandidate(it.absUrl("content"), IconSource.SOCIAL) }

        return (links + social)
            .filter { it.url.startsWith("https://") || it.url.startsWith("http://") }
            .map { it.copy(url = it.url.replaceFirst("http://", "https://")) }
            .distinctBy { it.url }
    }
}

object IconRanking {
    const val GOOD_PX = 180

    fun order(candidates: List<IconCandidate>): List<IconCandidate> =
        candidates.sortedWith(
            compareBy<IconCandidate> { tier(it) }
                .thenByDescending { it.declaredPx }
                .thenBy { it.source.ordinal }
        )

    private fun tier(c: IconCandidate): Int = when {
        c.declaredPx >= GOOD_PX -> 0
        c.url.substringBefore('?').endsWith(".svg", ignoreCase = true) -> 1
        c.source == IconSource.SOCIAL -> 3
        c.declaredPx in 1..32 -> 4
        else -> 2
    }

    fun isUsable(source: IconSource, info: ImageInfo): Boolean {
        if (info.isVector) return true
        val short = minOf(info.width, info.height)
        val long = maxOf(info.width, info.height)
        if (short < 16) return false
        val maxRatio = if (source == IconSource.SOCIAL) 1.25 else 2.0
        return long.toDouble() / short <= maxRatio
    }
}

data class ImageInfo(val width: Int, val height: Int, val isVector: Boolean = false)

object ImageProbe {
    fun probe(b: ByteArray): ImageInfo? {
        fun u(i: Int) = b[i].toInt() and 0xFF
        fun be16(i: Int) = (u(i) shl 8) or u(i + 1)
        fun le16(i: Int) = u(i) or (u(i + 1) shl 8)
        fun le24(i: Int) = le16(i) or (u(i + 2) shl 16)
        fun ascii(i: Int, s: String) = b.size >= i + s.length && s.indices.all { u(i + it) == s[it].code }

        if (b.size >= 24 && u(0) == 0x89 && ascii(1, "PNG")) {
            return ImageInfo((be16(16) shl 16) or be16(18), (be16(20) shl 16) or be16(22))
        }
        if (b.size >= 10 && ascii(0, "GIF8")) return ImageInfo(le16(6), le16(8))
        if (b.size >= 22 && le16(0) == 0 && le16(2) == 1) {
            val best = (0 until le16(4))
                .map { 6 + it * 16 }
                .filter { it + 16 <= b.size }
                .map { (if (u(it) == 0) 256 else u(it)) to (if (u(it + 1) == 0) 256 else u(it + 1)) }
                .maxByOrNull { it.first * it.second } ?: return null
            return ImageInfo(best.first, best.second)
        }
        if (b.size >= 30 && ascii(0, "RIFF") && ascii(8, "WEBP")) {
            return when {
                ascii(12, "VP8X") -> ImageInfo(le24(24) + 1, le24(27) + 1)
                ascii(12, "VP8L") -> {
                    val bits = le16(21) or (le16(23) shl 16)
                    ImageInfo((bits and 0x3FFF) + 1, ((bits shr 14) and 0x3FFF) + 1)
                }
                ascii(12, "VP8 ") -> ImageInfo(le16(26) and 0x3FFF, le16(28) and 0x3FFF)
                else -> null
            }
        }
        if (b.size >= 4 && u(0) == 0xFF && u(1) == 0xD8) {
            var i = 2
            while (i + 9 <= b.size && u(i) == 0xFF) {
                val marker = u(i + 1)
                if (marker == 0xFF) { i++; continue }
                if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                    return ImageInfo(be16(i + 7), be16(i + 5))
                }
                i += 2 + be16(i + 2)
            }
            return null
        }
        val head = String(b, 0, minOf(b.size, 1024), Charsets.UTF_8).lowercase()
        val isSvg = "<svg" in head && "<html" !in head
        return if (isSvg) ImageInfo(0, 0, isVector = true) else null
    }
}
