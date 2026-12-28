package com.noire.radioworld

import radio.icons.StationLogo

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import kotlinx.coroutines.launch

import kotlinx.coroutines.delay

import androidx.compose.foundation.clickable

import androidx.compose.material3.IconButton

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.noire.radioworld.audio.EqualizerPanel
import com.noire.radioworld.stream.QualityDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.extractor.metadata.icy.IcyHeaders
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.noire.radioworld.player.RadioPlaybackService

class MainActivity : ComponentActivity() {

    private var controllerFuture:
        com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionToken = SessionToken(
            this,
            ComponentName(this, RadioPlaybackService::class.java)
        )

        val future = MediaController.Builder(this, sessionToken)
            .buildAsync()

        controllerFuture = future

        setContent {
            var player by remember { mutableStateOf<Player?>(null) }
            var connectionError by remember { mutableStateOf(false) }

            DisposableEffect(future) {
                future.addListener({
                    try {
                        player = future.get()
                    } catch (_: Exception) {
                        connectionError = true
                    }
                }, mainExecutor)

                onDispose { }
            }

            RadioWorldScreen(
                player = player,
                connectionError = connectionError
            )
        }
    }

    override fun onDestroy() {
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun RadioWorldScreen(
    player: Player?,
    connectionError: Boolean
) {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("noire_radio", android.content.Context.MODE_PRIVATE)
    }
    var url by remember {
        mutableStateOf(preferences.getString("last_radio_url", "") ?: "")
    }
    var playing by remember { mutableStateOf(false) }
    var playReason by remember { mutableStateOf(-1) }
    var status by remember { mutableStateOf("CONNECTING TO RADIO SERVICE") }
    var currentTrack by remember { mutableStateOf("NOIRÉ RADIO WORLD") }
    var audioCodec by remember { mutableStateOf("") }
    var audioBitrate by remember { mutableStateOf(0) }
    var icyName by remember { mutableStateOf("") }
    var icyBitrate by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<SavedStation>>(emptyList()) }
    var searchBusy by remember { mutableStateOf(false) }
    var searchPage by remember { mutableStateOf(0) }
    var searchHasMore by remember { mutableStateOf(false) }
    var lastSearchQuery by remember { mutableStateOf("") }
    var lastSearchPage by remember { mutableStateOf(0) }
    var recording by remember { mutableStateOf(false) }
    var recSeconds by remember { mutableStateOf(0) }
    var recFile by remember { mutableStateOf<String?>(null) }
    var recStatus by remember { mutableStateOf("STOPPED") }
    val scope = rememberCoroutineScope()
    val recorder = remember { StreamRecorder(context) }
    var showEq by remember { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableStateOf(0) }
    var sleepLeft by remember { mutableStateOf(0) }
    val playStream: (String) -> Unit = { stream ->
        player?.apply {
            val shown = icyName.ifBlank { stream }
            setMediaItem(
                MediaItem.Builder()
                    .setUri(stream)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(shown)
                            .setArtist("NOIRÉ RADIO WORLD")
                            .build()
                    )
                    .build()
            )
            prepare()
            playWhenReady = true
        }
    }

    val sendSleep: (Int) -> Unit = { minutes ->
        val i = Intent(context, RadioPlaybackService::class.java).apply {
            action = if (minutes <= 0)
                RadioPlaybackService.ACTION_SLEEP_CANCEL
            else
                RadioPlaybackService.ACTION_SLEEP
            putExtra(RadioPlaybackService.EXTRA_MINUTES, minutes)
        }
        context.startService(i)
    }

    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes <= 0) {
            sleepLeft = 0
            return@LaunchedEffect
        }
        var left = sleepMinutes * 60
        while (left > 0) {
            sleepLeft = left
            delay(1000)
            left -= 1
        }
        player?.pause()
        sleepLeft = 0
        sleepMinutes = 0
    }

    if (showEq) {
        EqualizerPanel(onClose = { showEq = false })
        return
    }

    QualityDialog(
        visible = showQuality,
        currentUrl = url,
        codec = audioCodec,
        bitrate = if (audioBitrate > 0) audioBitrate else icyBitrate,
        onSelect = { chosen ->
            url = chosen
            preferences.edit().putString("last_radio_url", chosen).apply()
            playStream(chosen)
            showQuality = false
        },
        onDismiss = { showQuality = false }
    )
    LaunchedEffect(recording) {
        while (recording) {
            delay(1000)
            recSeconds += 1
            if (!recorder.isRecording()) {
                recording = false
                recStatus = "ERROR: ${recorder.lastError ?: "stream stopped"}"
            }
        }
    }

    DisposableEffect(player) {

        val updateStatus = {
            val p = player
            if (p != null) {
                val state = when (p.playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN"
                }
                playing = p.isPlaying
                status = "PLAYING=${p.isPlaying} | " +
                    "READY=${p.playWhenReady} | " +
                    "SUPPRESSION=${p.playbackSuppressionReason} | " +
                    "STATE=$state | REASON=$playReason"
            }
        }

        val listener = object : Player.Listener {
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                val title = mediaMetadata.title?.toString()?.trim()
                val artist = mediaMetadata.artist?.toString()?.trim()
                val display = listOfNotNull(artist, title)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" - ")
                if (display.isNotBlank()) currentTrack = display
                android.util.Log.d("NOIRE_ICY", "title=$title artist=$artist")
            }

            override fun onMetadata(metadata: Metadata) {
                for (i in 0 until metadata.length()) {
                    val info = metadata[i] as? IcyInfo
                    val title = info?.title?.trim()
                    if (!title.isNullOrBlank()) {
                        currentTrack = title
                    }
                    val headers = metadata[i] as? IcyHeaders
                    if (headers != null) {
                        val stationName = headers.name?.trim()
                        if (!stationName.isNullOrBlank()) icyName = stationName
                        if (headers.bitrate > 0) icyBitrate = headers.bitrate / 1000
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val (codec, kbps) = readAudioFormat(tracks)
                audioCodec = codec
                audioBitrate = kbps
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateStatus()
            }

            override fun onPlayWhenReadyChanged(
                playWhenReady: Boolean,
                reason: Int
            ) {
                playReason = reason
                updateStatus()
            }

            override fun onPlaybackSuppressionReasonChanged(reason: Int) {
                updateStatus()
            }

            override fun onPlaybackStateChanged(state: Int) {
                updateStatus()
            }

            override fun onPlayerError(error: PlaybackException) {
                playing = false
                status = "ERROR: ${error.errorCodeName}"
            }
        }

        player?.addListener(listener)

        onDispose {
            player?.removeListener(listener)
        }
    }

    val background = Brush.verticalGradient(
        listOf(
            Color(0xFF101020),
            Color(0xFF080810),
            Color(0xFF050509)
        )
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB58CFF),
            onPrimary = Color.White,
            secondary = Color(0xFFE0C8FF),
            background = Color(0xFF080810),
            surface = Color(0xFF191626),
            onSurface = Color.White
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF080810)
        ) {
            // NOIRE_FAVORITES_UI
            var favorites by remember {
                mutableStateOf(FavoriteStore.repair(context))
            }
            var browseOpen by remember { mutableStateOf(false) }
            val browseRegions = remember { StationCatalog.regions() }
            var browseRegion by remember { mutableStateOf(browseRegions[0]) }
            var browseStations by remember { mutableStateOf(emptyList<SavedStation>()) }
            var browseLoading by remember { mutableStateOf(false) }
            var browseLoaded by remember { mutableStateOf(false) }
            var favoritesOpen by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                Text(
                    "NOIRÉ",
                    color = Color(0xFFB58CFF),
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "RADIO WORLD",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "NOW PLAYING",
                    color = Color(0xFFB58CFF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    currentTrack,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(36.dp))

                Text(
                    when {
                        connectionError -> "SERVICE CONNECTION ERROR"
                        player == null -> "CONNECTING..."
                        else -> status
                    },
                    color = Color(0xFFB58CFF)
                )

                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        preferences.edit().putString("last_radio_url", it).apply()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Radio stream URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 16.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF191626),
                        unfocusedContainerColor = Color(0xFF191626),
                        focusedBorderColor = Color(0xFFB58CFF),
                        unfocusedBorderColor = Color(0xFF777080),
                        focusedLabelColor = Color(0xFFB58CFF),
                        unfocusedLabelColor = Color.LightGray,
                        cursorColor = Color(0xFFB58CFF)
                    )
                )

                Button(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(context, GlobeActivity::class.java)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2A5CFF),
                        contentColor = Color.White
                    )
                ) {
                    Text("EXPLORE THE WORLD GLOBE")
                }

                LaunchedEffect(Unit) {
                    if (favorites.any { it.name.isBlank() }) {
                        favorites = StationSearch.enrich(favorites)
                        FavoriteStore.save(context, favorites)
                    }
                }

                                StationPanel(
                    name = icyName.ifBlank { currentTrack },
                    url = url,
                    codec = audioCodec,
                    bitrate = if (audioBitrate > 0) audioBitrate else icyBitrate,
                    favorites = favorites,
                    onFavoritesChange = { favorites = it }
                )

                LaunchedEffect(browseOpen, browseRegion) {
                    if (!browseOpen || browseLoaded) return@LaunchedEffect
                    browseLoading = true
                    try {
                        browseStations = StationCatalog.load(browseRegion)
                        browseLoaded = true
                    } finally {
                        browseLoading = false
                    }
                }

OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("SEARCH STANICA") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                searchResults = emptyList()
                            }) { Text("✕") }
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val q = searchQuery.trim()
                            val startPage = if (q == lastSearchQuery) lastSearchPage else 0
                            scope.launch {
                                searchBusy = true
                                val res = StationSearch.search(searchQuery, favorites, startPage * 25)
                                searchResults = res.items
                                searchHasMore = res.hasMore
                                searchPage = startPage
                                lastSearchQuery = q
                                lastSearchPage = startPage
                                searchBusy = false
                            }
                        },
                        enabled = searchQuery.isNotBlank() && !searchBusy
                    ) { Text(if (searchBusy) "TRAŽIM..." else "TRAŽI") }
                    Button(onClick = {
                        searchQuery = ""
                        searchResults = emptyList()
                        searchPage = 0
                        searchHasMore = false
                    }) { Text("OČISTI") }
                }
                if (searchResults.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val p = (searchPage - 1).coerceAtLeast(0)
                                scope.launch {
                                    searchBusy = true
                                    val res = StationSearch.search(searchQuery, favorites, p * 25)
                                    searchResults = res.items
                                    searchHasMore = res.hasMore
                                    searchPage = p
                                    lastSearchQuery = searchQuery.trim()
                                    lastSearchPage = p
                                    searchBusy = false
                                }
                            },
                            enabled = searchPage > 0 && !searchBusy
                        ) { Text("◀") }
                        Text("Strana ${searchPage + 1}", Modifier.weight(1f))
                        Button(
                            onClick = {
                                val p = searchPage + 1
                                scope.launch {
                                    searchBusy = true
                                    val res = StationSearch.search(searchQuery, favorites, p * 25)
                                    searchResults = res.items
                                    searchHasMore = res.hasMore
                                    searchPage = p
                                    lastSearchQuery = searchQuery.trim()
                                    lastSearchPage = p
                                    searchBusy = false
                                }
                            },
                            enabled = searchHasMore && !searchBusy
                        ) { Text("▶") }
                    }
                }
                searchResults.forEach { station ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            url = station.url
                            icyName = station.name
                            audioCodec = station.codec
                            audioBitrate = station.bitrate
                            playStream(station.url)
                            lastSearchQuery = searchQuery.trim()
                            lastSearchPage = searchPage
                            searchResults = emptyList()
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StationLogo(name = station.title(), streamUrl = station.url, resolver = Icons.get(context), country = station.country)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(station.title(), maxLines = 1)
                            Text(
                                station.quality(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9AA4B2)
                            )
                        }
                        Text("▶", color = Color(0xFF9AA4B2))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (!recording) {
                                val f = recorder.start(url, icyName.ifBlank { "radio" })
                                if (f != null) {
                                    recording = true
                                    recSeconds = 0
                                    recFile = f
                                    recStatus = "RECORDING"
                                } else {
                                    recStatus = "ERROR: ${recorder.lastError ?: "cannot start"}"
                                }
                            } else {
                                recFile = recorder.stop()
                                recording = false
                                recStatus = "STOPPED"
                            }
                        },
                        enabled = url.isNotBlank()
                    ) { Text(if (recording) "STOP" else "REC") }

                    Column {
                        Text(
                            if (recording) "RECORDING" else recStatus,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "%02d:%02d".format(recSeconds / 60, recSeconds % 60),
                            color = Color(0xFF9AA4B2)
                        )
                        recFile?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9AA4B2)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        enabled = url.isNotBlank(),
                        onClick = {
                            val u = url.trim()
                            if (u.startsWith("http://") || u.startsWith("https://")) {
                                try {
                                    favorites = FavoriteStore.upsert(
                                        context,
                                        SavedStation(
                                            url = u,
                                            name = icyName,
                                            codec = audioCodec,
                                            bitrate = if (audioBitrate > 0) audioBitrate else icyBitrate
                                        )
                                    )
                                    status = "SAČUVANO: ${favorites.size} stanica"
                                } catch (e: Exception) {
                                    status = "GRESKA SAVE: ${e.message}"
                                }
                            }
                        }
                    ) {
                        Text("SAČUVAJ")
                    }

                Button(onClick = { browseOpen = true }) {
                    Text("PRONAĐI STANICE")
                }
                Spacer(Modifier.height(8.dp))
                    Button(onClick = { favoritesOpen = true }) {
                        Text("MOJE STANICE (${favorites.size})")
                    }

                    Button(onClick = { showEq = true }) {
                        Text("EQ")
                    }

                    Button(onClick = { showQuality = true }) {
                        Text("KVALITET")
                    }

                    Spacer(Modifier.height(8.dp))

                    Column {
                        Text(
                            if (sleepMinutes > 0)
                                "SLEEP %02d:%02d".format(sleepLeft / 60, sleepLeft % 60)
                            else "SLEEP TIMER",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (sleepMinutes > 0) Color(0xFF34D399) else Color(0xFF9AA4B2)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 30, 60, 90).forEach { m ->
                                Button(
                                    onClick = { sleepMinutes = m; sendSleep(m) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) { Text("${m}m", fontSize = 11.sp) }
                            }
                            if (sleepMinutes > 0) {
                                TextButton(onClick = { sleepMinutes = 0; sendSleep(0) }) {
                                    Text("OFF", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val stream = url.trim()
                            if (stream.startsWith("https://") ||
                                stream.startsWith("http://")
                            ) {
                                player?.apply {
                                    val currentUrl = currentMediaItem
                                        ?.localConfiguration?.uri?.toString()

                                    if (currentUrl != stream) {
                                        currentTrack = "ČEKA SE PESMA..."
                                        setMediaItem(
                                            MediaItem.Builder()
                                                .setUri(stream)
                                                .build()
                                        )
                                        prepare()
                                    }
                                    play()
                                }
                                status = "CONNECTING..."
                            } else {
                                status = "INVALID STREAM URL"
                            }
                        },
                        enabled = player != null && !playing && url.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF8B5CF6),
                            contentColor = Color.White
                        )
                    ) {
                        Text("PLAY")
                    }

                    Button(
                        onClick = { player?.pause() },
                        enabled = player != null && playing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF383044),
                            contentColor = Color.White
                        )
                    ) {
                        Text("PAUSE")
                    }

                    OutlinedButton(
                        onClick = {
                            player?.stop()
                            playing = false
                            status = "STOPPED"
                        },
                        enabled = player != null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White
                        )
                    ) {
                        Text("STOP")
                    }
                }
            }
                if (browseOpen) {
                    BrowseScreen(
                        regions = browseRegions,
                        selected = browseRegion,
                        stations = browseStations,
                        loading = browseLoading,
                        onSelect = { browseRegion = it; browseLoaded = false },
                        onPlay = { st ->
                            url = st.url; icyName = st.title()
                            audioCodec = st.codec; audioBitrate = st.bitrate
                            browseOpen = false; playStream(st.url)
                        },
                        onClose = { browseOpen = false })
                }
                if (favoritesOpen) {
                    FavoritesScreen(favorites,
                        onPlay = { st ->
                            url = st.url; icyName = st.title()
                            audioCodec = st.codec; audioBitrate = st.bitrate
                            favoritesOpen = false; playStream(st.url)
                        },
                        onDelete = { favorites = FavoriteStore.remove(context, it) },
                        onImport = { incoming ->
                            var merged = favorites
                            incoming.forEach { merged = FavoriteStore.upsert(context, it) }
                            favorites = merged
                        },
                        onMove = { from, to ->
                            val list = favorites.toMutableList()
                            if (from in list.indices && to in list.indices) {
                                list.add(to, list.removeAt(from))
                                favorites = list
                                FavoriteStore.save(context, favorites)
                            }
                        },
                        onClose = { favoritesOpen = false })
                }
            }
        }
    }
}

private fun readAudioFormat(tracks: Tracks): Pair<String, Int> {
    for (group in tracks.groups) {
        for (i in 0 until group.length) {
            val mime = group.getTrackFormat(i).sampleMimeType ?: continue
            if (!mime.startsWith("audio/")) continue
            val codec = when (mime) {
                "audio/mpeg" -> "MP3"
                "audio/mp4a-latm", "audio/aac" -> "AAC"
                "audio/aacp" -> "AAC+"
                "audio/opus" -> "OPUS"
                "audio/flac" -> "FLAC"
                "audio/vorbis" -> "VORBIS"
                "audio/ac3" -> "AC3"
                "audio/eac3" -> "EAC3"
                else -> mime.removePrefix("audio/").uppercase()
            }
            val raw = group.getTrackFormat(i).bitrate
            return codec to if (raw > 0) raw / 1000 else 0
        }
    }
    return "" to 0
}
