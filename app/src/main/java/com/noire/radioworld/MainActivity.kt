package com.noire.radioworld

import android.content.ComponentName
import android.os.Bundle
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
    var url by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("CONNECTING TO RADIO SERVICE") }

    DisposableEffect(player) {
        val listener = object : Player.Listener {

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                status = if (isPlaying) "PLAYING" else "NOT PLAYING"
            }

            override fun onPlaybackStateChanged(state: Int) {
                status = when (state) {
                    Player.STATE_BUFFERING -> "BUFFERING..."
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "STREAM ENDED"
                    Player.STATE_IDLE -> "READY TO PLAY"
                    else -> status
                }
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

    MaterialTheme {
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
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Radio stream URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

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
                                    setMediaItem(MediaItem.fromUri(stream))
                                    prepare()
                                    play()
                                }
                                status = "CONNECTING..."
                            } else {
                                status = "INVALID STREAM URL"
                            }
                        },
                        enabled = player != null &&
                            !playing &&
                            url.isNotBlank()
                    ) {
                        Text("PLAY")
                    }

                    Button(
                        onClick = {
                            player?.pause()
                        },
                        enabled = player != null && playing
                    ) {
                        Text("PAUSE")
                    }

                    OutlinedButton(
                        onClick = {
                            player?.stop()
                            playing = false
                            status = "STOPPED"
                        },
                        enabled = player != null
                    ) {
                        Text("STOP")
                    }
                }
            }
        }
    }
}
