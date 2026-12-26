package com.noire.radioworld

import android.content.ComponentName
import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.media3.common.PlaybackException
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
                }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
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

                // NOIRE_FAVORITES_UI
                var favorites by remember {
                    mutableStateOf(
                        runCatching {
                            val a = org.json.JSONArray(
                                preferences.getString("favorite_urls", "[]") ?: "[]"
                            )
                            (0 until a.length()).map { a.getString(it) }
                        }.getOrDefault(emptyList<String>())
                    )
                }
                var favoritesOpen by remember { mutableStateOf(false) }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        enabled = url.isNotBlank(),
                        onClick = {
                            val u = url.trim()
                            if ((u.startsWith("http://") || u.startsWith("https://"))
                                && u !in favorites
                            ) {
                                favorites = favorites + u
                                preferences.edit().putString(
                                    "favorite_urls",
                                    org.json.JSONArray(favorites).toString()
                                ).apply()
                            }
                        }
                    ) {
                        Text("SAČUVAJ")
                    }

                    Button(onClick = { favoritesOpen = true }) {
                        Text("MOJE STANICE (${favorites.size})")
                    }

                    DropdownMenu(
                        expanded = favoritesOpen,
                        onDismissRequest = { favoritesOpen = false }
                    ) {
                        favorites.forEach { station ->
                            DropdownMenuItem(
                                text = { Text(station, maxLines = 1) },
                                onClick = {
                                    url = station
                                    preferences.edit()
                                        .putString("last_radio_url", station)
                                        .apply()
                                    favoritesOpen = false
                                }
                            )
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
        }
    }
}
