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
import com.noire.radioworld.audio.EqStore
import kotlin.math.ceil

class RadioPlaybackService : MediaLibraryService() {

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCmds = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                .add(androidx.media3.session.SessionCommand(EQ_NEXT_ACTION, Bundle.EMPTY))
                .build()
            val playerCmds = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                .buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCmds)
                .setAvailablePlayerCommands(playerCmds)
                .setCustomLayout(ImmutableList.of(eqButton()))
                .build()
        }

        override fun onPostConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ) {
            super.onPostConnect(session, controller)
            session.setCustomLayout(controller, ImmutableList.of(eqButton()))
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: Bundle
        ): ListenableFuture<androidx.media3.session.SessionResult> {
            if (customCommand.customAction == EQ_NEXT_ACTION) {
                handler.post { cycleEq() }
            }
            return Futures.immediateFuture(
                androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS)
            )
        }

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

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val favs = FavoriteStore.load(this@RadioPlaybackService)
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) item else {
                    val st = favs.firstOrNull { it.url == item.mediaId }
                        ?: searchResults.firstOrNull { it.url == item.mediaId }
                        ?: SavedStation(url = item.mediaId, name = item.mediaId)
                    stationItem(st)
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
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
    private var exoPlayer: ExoPlayer? = null
    private val EQ_NEXT_ACTION = "noire_eq_next"

    private fun eqButton(): androidx.media3.session.CommandButton {
        val cur = EqStore.getPreset(this)
        val label = if (cur.isBlank()) "AUTOEQ" else "EQ: " + cur
        return androidx.media3.session.CommandButton.Builder()
            .setDisplayName(label)
            .setIconResId(android.R.drawable.ic_menu_preferences)
            .setSessionCommand(androidx.media3.session.SessionCommand(EQ_NEXT_ACTION, Bundle.EMPTY))
            .build()
    }

    private fun cycleEq() {
        val list = com.noire.radioworld.audio.EqPresets.genres
        if (list.isEmpty()) return
        val cur = EqStore.getPreset(this)
        val idx = list.indexOfFirst { it.first == cur }
        val (name, curve) = list[(idx + 1) % list.size]
        curve.take(10).forEachIndexed { i, v ->
            AudioEffects.setBand(i, v)
            EqStore.saveBand(this, i, v)
        }
        EqStore.savePreset(this, name)
        mediaSession?.setCustomLayout(ImmutableList.of(eqButton()))
    }


    private fun stepStation(delta: Int) {
        val exo = exoPlayer ?: return
        val stations = FavoriteStore.load(this)
        if (stations.isEmpty()) return
        val current = exo.currentMediaItem?.localConfiguration?.uri?.toString()
        val found = stations.indexOfFirst { it.url == current }
        val size = stations.size
        val next = if (found < 0) 0 else ((found + delta) % size + size) % size
        val station = stations[next]
        val item = androidx.media3.common.MediaItem.Builder()
            .setUri(station.url)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(station.title())
                    .setArtist("NOIRÉ RADIO WORLD")
                    .build()
            )
            .build()
        lastItem = item
        retryAttempts = 0
        exo.setMediaItem(item)
        exo.prepare()
        exo.playWhenReady = true
    }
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
        EqStore.load(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exoPlayer = player
        val sessionPlayer = object : androidx.media3.common.ForwardingPlayer(player) {
            override fun seekToNext() = stepStation(1)
            override fun seekToNextMediaItem() = stepStation(1)
            override fun seekToPrevious() = stepStation(-1)
            override fun seekToPreviousMediaItem() = stepStation(-1)
            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            override fun isCommandAvailable(command: Int): Boolean =
                availableCommands.contains(command)
            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true
        }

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

        mediaSession = MediaLibrarySession.Builder(this, sessionPlayer, libraryCallback)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SLEEP -> beginSleep(intent.getIntExtra(EXTRA_MINUTES, 0))
            ACTION_SLEEP_CANCEL -> stopSleep()
            ACTION_ALARM -> startAlarmPlayback(intent)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun startAlarmPlayback(intent: Intent) {
        val url = intent.getStringExtra(EXTRA_ALARM_URL) ?: return
        val name = intent.getStringExtra(EXTRA_ALARM_NAME).orEmpty()
        val p = mediaSession?.player ?: return
        val item = androidx.media3.common.MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(name.ifBlank { url })
                    .setArtist("NOIRÉ RADIO WORLD")
                    .build()
            ).build()
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = true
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
        const val ACTION_ALARM = "com.noire.radioworld.ALARM"
        const val EXTRA_ALARM_URL = "alarm_url"
        const val EXTRA_ALARM_NAME = "alarm_name"
        const val EXTRA_MINUTES = "minutes"
    }
}
