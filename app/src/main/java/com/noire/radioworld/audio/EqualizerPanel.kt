package com.noire.radioworld.audio

import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private const val PREFS = "noire_eq"
private val Accent = Color(0xFF34D399)
private val Dim = Color(0xFF9AA4B2)
private val Bg = Color(0xFF0B0F14)

object EqPresets {
    val bands = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    val genres: List<Pair<String, FloatArray>> = listOf(
        "Flat" to floatArrayOf(0f,0f,0f,0f,0f,0f,0f,0f,0f,0f),
        "Rock" to floatArrayOf(5f,4f,3f,1f,-1f,-1f,0f,2f,3f,4f),
        "Pop" to floatArrayOf(-1f,0f,2f,4f,4f,2f,0f,-1f,-1f,-1f),
        "Jazz" to floatArrayOf(3f,2f,1f,2f,-1f,-1f,0f,1f,2f,3f),
        "Bass" to floatArrayOf(8f,7f,5f,2f,0f,0f,0f,0f,0f,0f),
        "Vocal" to floatArrayOf(-2f,-1f,0f,2f,4f,4f,3f,1f,0f,-1f),
        "Electronic" to floatArrayOf(5f,4f,1f,0f,-2f,2f,1f,1f,4f,5f),
        "Classical" to floatArrayOf(4f,3f,2f,1f,-1f,-1f,0f,2f,3f,4f),
        "Treble" to floatArrayOf(0f,0f,0f,0f,0f,1f,2f,4f,5f,6f),
        "Loudness" to floatArrayOf(6f,5f,3f,0f,-2f,-1f,0f,2f,4f,5f)
    )
}

object EqStore {
    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (i in 0 until 10) AudioEffects.setBand(i, p.getFloat("band_$i", 0f))
        AudioEffects.setPreamp(p.getFloat("preamp", 0f))
        AudioEffects.setLimiter(p.getBoolean("limiter", true))
    }
    fun saveBand(ctx: Context, index: Int, value: Float) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat("band_$index", value).apply()
    }
    fun savePreamp(ctx: Context, value: Float) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat("preamp", value).apply()
    }
    fun saveLimiter(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("limiter", on).apply()
    }
    fun savePreset(ctx: Context, name: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("preset", name).apply()
    }
    fun getPreset(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("preset", "") ?: ""
}

@Composable
fun EqualizerPanel(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var showAutoEq by remember { mutableStateOf(false) }
    if (showAutoEq) { AutoEqScreen(onClose = { showAutoEq = false }); return }
    val gains = remember { mutableStateListOf(*FloatArray(10) { AudioEffects.getBand(it) }.toTypedArray()) }
    var preamp by remember { mutableFloatStateOf(AudioEffects.getPreamp()) }
    var limiter by remember { mutableStateOf(true) }
    var activePreset by remember { mutableStateOf("") }
    val labels = listOf("31","62","125","250","500","1k","2k","4k","8k","16k")

    LaunchedEffect(Unit) {
        EqStore.load(ctx)
        for (i in 0 until 10) gains[i] = AudioEffects.getBand(i)
        preamp = AudioEffects.getPreamp()
        activePreset = EqStore.getPreset(ctx)
    }

    fun applyGenre(name: String, curve: FloatArray) {
        for (i in 0 until 10) {
            gains[i] = curve[i]
            AudioEffects.setBand(i, curve[i])
            EqStore.saveBand(ctx, i, curve[i])
        }
        activePreset = name
        EqStore.savePreset(ctx, name)
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF111823), Bg)))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("EQUALIZER", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("10-band Graphic", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (activePreset.isBlank()) "Ručno podešavanje" else activePreset,
                    color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium
                )
            }
            TextButton(onClick = onClose) { Text("ZATVORI", color = Accent) }
        }

        Spacer(Modifier.height(10.dp))

        Text("ZANR", color = Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EqPresets.genres.forEach { (name, curve) ->
                FilterChip(
                    selected = activePreset == name,
                    onClick = { applyGenre(name, curve) },
                    label = { Text(name, fontSize = 12.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PREAMP  ${preamp.roundToInt()} dB", color = Dim, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIMITER", color = Dim, fontSize = 11.sp)
                Spacer(Modifier.width(6.dp))
                Switch(checked = limiter, onCheckedChange = {
                    limiter = it
                    AudioEffects.setLimiter(it)
                    EqStore.saveLimiter(ctx, it)
                })
            }
        }
        Slider(
            value = preamp,
            onValueChange = { preamp = it; AudioEffects.setPreamp(it) },
            onValueChangeFinished = { EqStore.savePreamp(ctx, preamp) },
            valueRange = -12f..12f
        )

        Row(
            Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { i, label ->
                Column(
                    Modifier.width(40.dp).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("${gains[i].roundToInt()}", color = Accent, fontSize = 10.sp)
                    Box(Modifier.height(170.dp).width(30.dp), contentAlignment = Alignment.Center) {
                        Slider(
                            value = gains[i],
                            onValueChange = {
                                gains[i] = it
                                AudioEffects.setBand(i, it)
                                activePreset = ""
                                EqStore.savePreset(ctx, "")
                            },
                            onValueChangeFinished = { EqStore.saveBand(ctx, i, gains[i]) },
                            valueRange = -12f..12f,
                            modifier = Modifier.width(160.dp).rotate(-90f)
                        )
                    }
                    Text(label, color = Dim, fontSize = 10.sp)
                }
            }
        }

        var eqSelected by remember { mutableStateOf(0) }
        val eqFocus = remember { FocusRequester() }
        val eqActions: List<() -> Unit> = listOf(
            { showAutoEq = true },
            { applyGenre("Flat", EqPresets.genres.first().second) },
            {
                for (i in 0 until 10) {
                    gains[i] = 0f
                    AudioEffects.setBand(i, 0f)
                    EqStore.saveBand(ctx, i, 0f)
                }
                preamp = 0f
                AudioEffects.setPreamp(0f)
                EqStore.savePreamp(ctx, 0f)
                activePreset = ""
                EqStore.savePreset(ctx, "")
            }
        )
        Row(
            Modifier.fillMaxWidth()
                .focusRequester(eqFocus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    when (e.key) {
                        Key.DirectionDown, Key.DirectionRight -> { if (eqSelected < 2) eqSelected++; true }
                        Key.DirectionUp, Key.DirectionLeft -> { if (eqSelected > 0) eqSelected--; true }
                        Key.DirectionCenter, Key.Enter -> { eqActions[eqSelected](); true }
                        else -> false
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf("AUTOEQ", "FLAT", "RESET").forEachIndexed { i, label ->
                OutlinedButton(
                    onClick = { eqActions[i]() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (i == eqSelected) Color(0xFFFFD54A) else Color.Transparent
                    )
                ) { Text(label, color = if (i == eqSelected) Color(0xFF1A1A1A) else Accent) }
            }
        }
        LaunchedEffect(Unit) { eqFocus.requestFocus() }
    }
}
