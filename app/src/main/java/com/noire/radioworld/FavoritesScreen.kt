package com.noire.radioworld

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import radio.icons.StationLogo

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FavoritesScreen(
    stations: List<SavedStation>,
    onPlay: (SavedStation) -> Unit,
    onDelete: (String) -> Unit,
    onImport: (List<SavedStation>) -> Unit,
    onMove: (Int, Int) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) FavoriteTransfer.write(context, uri, stations)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val imported = FavoriteTransfer.read(context, uri)
            if (imported.isNotEmpty()) onImport(imported)
        }
    }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val selected = remember { mutableStateOf(0) }
    val rowPx = with(density) { 74.dp.toPx() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(stations.size) { if (selected.value > stations.lastIndex) selected.value = stations.lastIndex.coerceAtLeast(0) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
            .padding(20.dp)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                    Key.DirectionUp -> { if (selected.value > 0) selected.value--; scope.launch { scrollState.animateScrollTo((selected.value * rowPx).toInt()) }; true }
                    Key.DirectionDown -> { if (selected.value < stations.lastIndex) selected.value++; scope.launch { scrollState.animateScrollTo((selected.value * rowPx).toInt()) }; true }
                    else -> false
                }
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "MOJE STANICE (${stations.size})",
                color = Color(0xFFB58CFF),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                Text(tr("UVOZ"), color = Color(0xFFB58CFF))
            }
            TextButton(onClick = { exportLauncher.launch("noire-favorites.json") }) {
                Text(tr("IZVOZ"), color = Color(0xFF34D399))
            }
            TextButton(onClick = onClose) {
                Text(tr("ZATVORI"), color = Color(0xFF9AA4B2))
            }
        }
        if (stations.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(tr("Nema sačuvanih stanica."), color = Color(0xFF9AA4B2))
        }
        Column(Modifier.verticalScroll(scrollState)) {
            stations.forEachIndexed { index, st ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(com.noire.radioworld.NeonBrush, RoundedCornerShape(14.dp))
                        .clickable { onPlay(st) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StationLogo(name = st.title(), streamUrl = st.url, resolver = Icons.get(LocalContext.current), country = st.country)
                    Column(Modifier.weight(1f)) {
                        Text(
                            st.title(),
                            color = if (index == selected.value) Color(0xFF000000) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            st.quality(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == selected.value) Color(0xFF3A2E00) else Color(0xFF9AA4B2)
                        )
                    }
                    Text(
                        "\u2191",
                        color = if (index > 0) Color(0xFFB58CFF) else Color(0xFF3A3550),
                        fontSize = 20.sp,
                        modifier = Modifier.clickable(enabled = index > 0) { onMove(index, index - 1) }
                    )
                    Text(
                        "\u2193",
                        color = if (index < stations.lastIndex) Color(0xFFB58CFF) else Color(0xFF3A3550),
                        fontSize = 20.sp,
                        modifier = Modifier.clickable(enabled = index < stations.lastIndex) { onMove(index, index + 1) }
                    )
                    Text(
                        "\u2715",
                        color = Color(0xFF9AA4B2),
                        fontSize = 18.sp,
                        modifier = Modifier.clickable { onDelete(st.url) }
                    )
                }
            }
        }
    }
}
