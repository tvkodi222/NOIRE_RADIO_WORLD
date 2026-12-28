package com.noire.radioworld.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.noire.radioworld.SavedStation
import radio.icons.CacheResult
import radio.icons.IconCache
import radio.icons.IconResolver
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.io.File

object AutoArtwork {
    @Volatile private var resolver: IconResolver? = null

    private fun resolver(context: Context): IconResolver =
        resolver ?: synchronized(this) {
            resolver ?: IconResolver(
                IconCache(File(context.applicationContext.cacheDir, "station_icons"), assets = context.applicationContext.assets)
            ).also { resolver = it }
        }

    fun attach(context: Context, item: MediaItem, station: SavedStation): MediaItem {
        val artwork = artworkData(context, station) ?: return item
        val metadata = item.mediaMetadata.buildUpon()
            .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        return item.buildUpon().setMediaMetadata(metadata).build()
    }

    private fun artworkData(context: Context, station: SavedStation): ByteArray? {
        val host = resolver(context).siteHost(station.url)
        val icon = host?.let { (resolver(context).peek(it) as? CacheResult.Hit)?.icon }
        if (icon != null && icon.file.length() <= 256 * 1024) {
            runCatching { icon.file.readBytes() }.getOrNull()?.let { return it }
        }
        return fallback(station.country)
    }

    private fun fallback(country: String): ByteArray? {
        val label = country.trim().ifBlank { return null }
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#1A0B2E"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B58CFF")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val code = Locale.getAvailableLocales()
            .firstOrNull { it.country.length == 2 && it.displayCountry.equals(label, true) }
            ?.country
        val text = if (code != null) {
            val base = 0x1F1E6
            val first = base + (code[0].uppercaseChar().code - 'A'.code)
            val second = base + (code[1].uppercaseChar().code - 'A'.code)
            String(Character.toChars(first)) + String(Character.toChars(second))
        } else label.uppercase()
        paint.textSize = if (code != null) size * 0.5f else size * 0.22f
        if (paint.measureText(text) > size * 0.9f) paint.textSize = size * 0.14f
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        c.drawText(text, size / 2f, y, paint)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }
}
