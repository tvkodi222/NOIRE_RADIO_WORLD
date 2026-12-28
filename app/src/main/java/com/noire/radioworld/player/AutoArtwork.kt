package com.noire.radioworld.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.noire.radioworld.SavedStation
import radio.icons.CacheResult
import radio.icons.IconCache
import radio.icons.IconResolver
import java.io.File

object AutoArtwork {
    @Volatile private var resolver: IconResolver? = null

    private fun resolver(context: Context): IconResolver =
        resolver ?: synchronized(this) {
            resolver ?: IconResolver(
                IconCache(File(context.applicationContext.cacheDir, "station_icons"))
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
        val host = resolver(context).siteHost(station.url) ?: return null
        val icon = (resolver(context).peek(host) as? CacheResult.Hit)?.icon ?: return null
        if (icon.file.length() > 256 * 1024) return null
        return runCatching { icon.file.readBytes() }.getOrNull()
    }
}
