package com.noire.radioworld

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StreamRecorder(private val context: Context) {
    @Volatile private var running = false
    private var thread: Thread? = null
    private var conn: HttpURLConnection? = null
    private var out: OutputStream? = null
    private var pendingUri: Uri? = null

    var lastError: String? = null
        private set
    var currentName: String? = null
        private set
    var currentLocation: String? = null
        private set

    fun isRecording(): Boolean = running

    fun start(streamUrl: String, stationName: String): String? {
        if (running) return currentName
        lastError = null

        val safe = stationName.replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "radio" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (streamUrl.contains("aac", true)) "aac" else "mp3"
        val fileName = "${safe}_$stamp.$ext"
        val mime = if (ext == "aac") "audio/aac" else "audio/mpeg"

        currentName = fileName
        currentLocation = "Music/NoireRadio/$fileName"
        running = true

        thread = Thread {
            var finalExt = ext
            var finalMime = mime
            var finalName = fileName
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, mime)
                        put(
                            MediaStore.Audio.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_MUSIC + "/NoireRadio"
                        )
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: throw IOException("cannot create media entry")
                    pendingUri = uri
                    out = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("cannot open output")
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_MUSIC
                        ),
                        "NoireRadio"
                    )
                    if (!dir.exists()) dir.mkdirs()
                    out = FileOutputStream(File(dir, fileName))
                }

                val c = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "NoireRadioWorld/3.1")
                    setRequestProperty("Icy-MetaData", "0")
                }
                conn = c
                if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")

                val ct = (c.contentType ?: "").lowercase()
                finalExt = when {
                    ct.contains("aac") -> "aac"
                    ct.contains("ogg") -> "ogg"
                    ct.contains("mpeg") -> "mp3"
                    else -> ext
                }
                finalMime = when (finalExt) {
                    "aac" -> "audio/aac"
                    "ogg" -> "audio/ogg"
                    else -> "audio/mpeg"
                }
                finalName = "${safe}_$stamp.$finalExt"
                currentName = finalName
                currentLocation = "Music/NoireRadio/$finalName"

                val fos = out!!
                val buf = ByteArray(32 * 1024)
                c.inputStream.use { input ->
                    while (running) {
                        val n = input.read(buf)
                        if (n < 0) break
                        fos.write(buf, 0, n)
                        fos.flush()
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "stream error"
            } finally {
                running = false
                runCatching { out?.flush() }
                runCatching { out?.close() }
                out = null
                runCatching { conn?.disconnect() }
                conn = null
                pendingUri?.let { uri ->
                    runCatching {
                        val done = ContentValues().apply {
                            put(MediaStore.Audio.Media.IS_PENDING, 0)
                            put(MediaStore.Audio.Media.DISPLAY_NAME, finalName)
                            put(MediaStore.Audio.Media.MIME_TYPE, finalMime)
                        }
                        context.contentResolver.update(uri, done, null, null)
                    }
                }
            }
        }.also { it.start() }

        return fileName
    }

    fun stop(): String? {
        running = false
        runCatching { conn?.disconnect() }
        thread?.join(3000)
        thread = null
        runCatching { out?.flush() }
        runCatching { out?.close() }
        out = null
        return currentName
    }
}
