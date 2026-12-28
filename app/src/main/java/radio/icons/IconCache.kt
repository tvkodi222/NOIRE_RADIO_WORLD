package radio.icons

import android.content.res.AssetManager
import java.io.File
import java.io.IOException
import java.security.MessageDigest

sealed interface CacheResult {
    data class Hit(val icon: StationIcon) : CacheResult
    object Negative : CacheResult
    object Miss : CacheResult
}

class IconCache(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val maxMemoryEntries: Int = 200,
    private val assets: AssetManager? = null,
) {
    private data class Entry(val icon: StationIcon?, val expiresAt: Long)

    private val memory = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Entry>) =
            size > maxMemoryEntries
    }

    @Synchronized
    fun peek(host: String): CacheResult = memory[host].toResult()

    @Synchronized
    fun get(host: String): CacheResult {
        memory[host]?.let { if (it.expiresAt > now()) return it.toResult() }
        val entry = readDisk(host) ?: return CacheResult.Miss
        memory[host] = entry
        return entry.toResult()
    }

    @Synchronized
    fun put(host: String, candidate: IconCandidate, info: ImageInfo, bytes: ByteArray, ttlMs: Long): StationIcon {
        dir.mkdirs()
        val image = file(host, "img")
        writeAtomically(image, bytes)
        val size = if (info.isVector) 0 else minOf(info.width, info.height)
        val icon = StationIcon(candidate.url, candidate.source, size, info.isVector, image)
        val expiresAt = now() + ttlMs
        writeMeta(host, listOf("$expiresAt", icon.source.name, "$size", "${info.isVector}", icon.url))
        memory[host] = Entry(icon, expiresAt)
        return icon
    }

    @Synchronized
    fun putNegative(host: String, ttlMs: Long) {
        dir.mkdirs()
        val expiresAt = now() + ttlMs
        writeMeta(host, listOf("$expiresAt"))
        file(host, "img").delete()
        memory[host] = Entry(null, expiresAt)
    }

    private fun Entry?.toResult(): CacheResult = when {
        this == null || expiresAt <= now() -> CacheResult.Miss
        icon == null -> CacheResult.Negative
        else -> CacheResult.Hit(icon)
    }

    private fun readDisk(host: String): Entry? {
        val lines = readMeta(host) ?: return null
        val expiresAt = lines.getOrNull(0)?.toLongOrNull()?.takeIf { it > now() } ?: return null
        if (lines.size == 1) return Entry(null, expiresAt)
        val image = ensureImage(host)
        if (lines.size < 5 || image == null) return null
        val source = IconSource.values().firstOrNull { it.name == lines[1] } ?: return null
        val size = lines[2].toIntOrNull() ?: return null
        return Entry(StationIcon(lines[4], source, size, lines[3].toBoolean(), image), expiresAt)
    }

    private fun readMeta(host: String): List<String>? {
        val f = file(host, "meta")
        val a = assets
        if (a != null) {
            runCatching {
                a.open("station_icons/${f.name}").bufferedReader().use { return it.readLines() }
            }
        }
        return if (f.isFile) runCatching { f.readLines() }.getOrNull() else null
    }

    private fun ensureImage(host: String): File? {
        val f = file(host, "img")
        val a = assets
        if (a != null) {
            val copied = runCatching {
                dir.mkdirs()
                a.open("station_icons/${f.name}").use { input ->
                    f.outputStream().use { input.copyTo(it) }
                }
                f
            }.getOrNull()
            if (copied != null) return copied
        }
        return if (f.isFile) f else null
    }

    private fun writeMeta(host: String, lines: List<String>) =
        writeAtomically(file(host, "meta"), lines.joinToString("\n") { it.replace("\n", "") }.toByteArray())

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val tmp = File.createTempFile("icon", ".tmp", target.parentFile)
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun file(host: String, ext: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(host.lowercase().toByteArray())
        return File(dir, hash.joinToString("") { "%02x".format(it) } + ".$ext")
    }
}
