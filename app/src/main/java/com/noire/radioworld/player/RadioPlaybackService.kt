package com.noire.radioworld.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.noire.radioworld.FavoriteStore
import com.noire.radioworld.SavedStation
import com.noire.radioworld.StationSearch
import com.noire.radioworld.StationCatalog
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.noire.radioworld.audio.AudioEffects
import kotlin.math.ceil

class RadioPlaybackService : MediaLibraryService() {

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId("noire_root")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Noire Radio")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return when {
                parentId == "noire_favorites" -> {
                    val all = FavoriteStore.load(this@RadioPlaybackService)
                        .map { AutoArtwork.attach(this@RadioPlaybackService, stationItem(it), it) }
                    Futures.immediateFuture(
                        LibraryResult.ofItemList(ImmutableList.copyOf(slice(all, page, pageSize)), params)
                    )
                }
                parentId == "noire_regions" -> {
                    val folders = StationCatalog.regions().map {
                        folderItem("noire_region_${it.label}", it.label)
                    }
                    Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(folders), params))
                }
                parentId.startsWith("noire_region_") -> {
                    val label = parentId.removePrefix("noire_region_")
                    val region = StationCatalog.regions().firstOrNull { it.label == label }
                    if (region == null) {
                        Futures.immediateFuture(
                            LibraryResult.ofItemList(ImmutableList.copyOf(emptyList<MediaItem>()), params)
                        )
                    } else {
                        Futures.submit(Callable {
                            val stations = runBlocking { StationCatalog.load(region) }
                                .map { AutoArtwork.attach(this@RadioPlaybackService, stationItem(it), it) }
                            LibraryResult.ofItemList(
                                ImmutableList.copyOf(slice(stations, page, pageSize)),
                                params
                            )
                        }, ioExecutor)
                    }
                }
                else -> {
                    val folders = listOf(
                        folderItem("noire_favorites", "Favorites"),
                        folderItem("noire_regions", "Regions"),
                    )
                    Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(folders), params))
                }
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val folderTitle = when {
                mediaId == "noire_root" -> "Noire Radio"
                mediaId == "noire_favorites" -> "Favorites"
                mediaId == "noire_regions" -> "Regions"
                mediaId.startsWith("noire_region_") -> mediaId.removePrefix("noire_region_")
                else -> null
            }
            if (folderTitle != null) {
                return Futures.immediateFuture(LibraryResult.ofItem(folderItem(mediaId, folderTitle), null))
            }
            val station = FavoriteStore.load(this@RadioPlaybackService).firstOrNull { it.url == mediaId }
                ?: SavedStation(url = mediaId, name = mediaId)
            return Futures.immediateFuture(
                LibraryResult.ofItem(AutoArtwork.attach(this@RadioPlaybackService, stationItem(station), station), null)
            )
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            serviceScope.launch {
                val found = runCatching<List<SavedStation>> {
                    StationSearch.search(
                        query = query,
                        local = FavoriteStore.load(this@RadioPlaybackService),
                    ).items
                }.getOrDefault(emptyList())
                searchResults = found
                session.notifySearchResultChanged(browser, query, found.size, params)
            }
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val all = searchResults.map { AutoArtwork.attach(this@RadioPlaybackService, stationItem(it), it) }
            val items = if (pageSize > 0) all.drop(page * pageSize).take(pageSize) else all
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }
        private fun folderItem(id: String, title: String): MediaItem =
            MediaItem.Builder()
                .setMediaId(id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build()
                )
                .build()

        private fun <T> slice(all: List<T>, page: Int, pageSize: Int): List<T> =
            if (pageSize > 0) all.drop(page * pageSize).take(pageSize) else all

        private fun stationItem(station: SavedStation): MediaItem {
            val subtitle = station.quality().let { if (it == "Unknown") "NOIRÉ RADIO WORLD" else it }
            return MediaItem.Builder()
                .setMediaId(station.url)
                .setUri(Uri.parse(station.url))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(station.title())
                        .setArtist(subtitle)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .build()
                )
                .build()
        }
    }

    private var mediaSession: MediaLibrarySession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var sleepEndAt = 0L
    private var sleepTick: Runnable? = null
    private var baseTitle = ""
    private var lastItem: MediaItem? = null
    private var retryAttempts = 0
    private val reconnectPolicy = ReconnectPolicy()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var searchResults: List<SavedStation> = emptyList()
    private var retryRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                AudioEffects.attach(audioSessionId)
            }
        })

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                lastItem = mediaItem
                retryAttempts = 0
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) retryAttempts = 0
            }

            override fun onPlayerError(error: PlaybackException) {
                scheduleReconnect(player)
            }
        })

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, com.noire.radioworld.MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SLEEP -> beginSleep(intent.getIntExtra(EXTRA_MINUTES, 0))
            ACTION_SLEEP_CANCEL -> stopSleep()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun scheduleReconnect(player: ExoPlayer) {
        val item = lastItem ?: player.currentMediaItem ?: return
        if (retryAttempts >= 3) return
        retryAttempts += 1
        retryRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            runCatching {
                player.setMediaItem(item)
                player.prepare()
                player.playWhenReady = true
            }
        }
        retryRunnable = runnable
        handler.postDelayed(runnable, reconnectPolicy.delayFor(retryAttempts) ?: return)
    }

    private fun beginSleep(minutes: Int) {
        stopSleep(keepLabel = true)
        val player = mediaSession?.player ?: return
        if (minutes <= 0) {
            updateSleepLabel(null)
            return
        }
        val item = player.currentMediaItem ?: return
        baseTitle = item.mediaMetadata.title?.toString().orEmpty()
            .ifBlank { item.localConfiguration?.uri?.toString().orEmpty() }
        sleepEndAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleTick()
    }

    private fun scheduleTick() {
        sleepTick?.let { handler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                val remain = sleepEndAt - System.currentTimeMillis()
                if (remain <= 0) {
                    mediaSession?.player?.pause()
                    stopSleep()
                    return
                }
                val minsLeft = ceil(remain / 60_000.0).toInt()
                updateSleepLabel("SLEEP · još $minsLeft min")
                handler.postDelayed(this, 30_000)
            }
        }
        sleepTick = runnable
        handler.post(runnable)
    }

    private fun stopSleep(keepLabel: Boolean = false) {
        sleepTick?.let { handler.removeCallbacks(it) }
        sleepTick = null
        sleepEndAt = 0L
        if (!keepLabel) updateSleepLabel(null)
    }

    private fun updateSleepLabel(label: String?) {
        val player = mediaSession?.player ?: return
        val item = player.currentMediaItem ?: return
        val title = baseTitle.ifBlank {
            item.mediaMetadata.title?.toString().orEmpty()
        }
        val metadata = item.mediaMetadata.buildUpon()
            .setTitle(title)
            .setArtist(label ?: "NOIRÉ RADIO WORLD")
            .build()
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            item.buildUpon().setMediaMetadata(metadata).build()
        )
        if (label == null) baseTitle = ""
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onDestroy() {
        sleepTick?.let { handler.removeCallbacks(it) }
        retryRunnable?.let { handler.removeCallbacks(it) }
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        AudioEffects.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SLEEP = "com.noire.radioworld.SLEEP"
        const val ACTION_SLEEP_CANCEL = "com.noire.radioworld.SLEEP_CANCEL"
        const val EXTRA_MINUTES = "minutes"
    }
}
