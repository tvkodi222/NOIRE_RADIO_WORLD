package com.noire.radioworld.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class RadioPlayer(context: Context) {

    private val player = ExoPlayer.Builder(context.applicationContext).build()

    fun play(url: String) {
        val normalized = url.trim()
        if (!normalized.startsWith("http://") &&
            !normalized.startsWith("https://")
        ) return

        player.setMediaItem(MediaItem.fromUri(normalized))
        player.prepare()
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
    }

    fun addListener(listener: Player.Listener) {
        player.addListener(listener)
    }

    fun removeListener(listener: Player.Listener) {
        player.removeListener(listener)
    }

    fun release() {
        player.release()
    }
}
