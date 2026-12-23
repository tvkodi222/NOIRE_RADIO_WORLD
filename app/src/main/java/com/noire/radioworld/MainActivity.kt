package com.noire.radioworld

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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.noire.radioworld.player.RadioPlayer

class MainActivity : ComponentActivity() {

    private lateinit var radioPlayer: RadioPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        radioPlayer = RadioPlayer(this)

        setContent {
            RadioWorldScreen(
                radioPlayer = radioPlayer
            )
        }
    }

    override fun onDestroy() {
        radioPlayer.release()
        super.onDestroy()
    }
}

@Composable
private fun RadioWorldScreen(radioPlayer: RadioPlayer) {
    var url by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("READY TO PLAY") }

    DisposableEffect(radioPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                status = if (isPlaying) "PLAYING" else "NOT PLAYING"
            }

            override fun onPlayerError(error: PlaybackException) {
                playing = false
                status = "PLAYBACK ERROR: ${error.errorCodeName}"
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_BUFFERING) {
                    status = "BUFFERING..."
                } else if (playbackState == Player.STATE_READY) {
                    status = "READY"
                } else if (playbackState == Player.STATE_ENDED) {
                    status = "STREAM ENDED"
                }
            }
        }

        radioPlayer.addListener(listener)
        onDispose {
            radioPlayer.removeListener(listener)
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

                Text(status, color = Color(0xFFB58CFF))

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

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            radioPlayer.play(url)
                            status = "CONNECTING..."
                        },
                        enabled = !playing && url.isNotBlank()
                    ) {
                        Text("PLAY")
                    }

                    Button(
                        onClick = { radioPlayer.pause() },
                        enabled = playing
                    ) {
                        Text("PAUSE")
                    }

                    OutlinedButton(
                        onClick = {
                            radioPlayer.stop()
                            playing = false
                            status = "STOPPED"
                        }
                    ) {
                        Text("STOP")
                    }
                }
            }
        }
    }
}
