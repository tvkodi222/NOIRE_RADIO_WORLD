package com.noire.radioworld

import radio.icons.StationLogo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

@Composable
fun BrowseScreen(
    regions: List<StationCatalog.Region>,
    selected: StationCatalog.Region,
    stations: List<SavedStation>,
    loading: Boolean,
    onSelect: (StationCatalog.Region) -> Unit,
    onPlay: (SavedStation) -> Unit,
    onClose: () -> Unit
) {
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    var sel by remember(selected) { mutableStateOf<String?>(BrowseMemory.country[selected.label]) }
    LaunchedEffect(sel) { BrowseMemory.country[selected.label] = sel }
    LaunchedEffect(selected, loading) {
        if (!loading && stations.isNotEmpty()) {
            BrowseMemory.scroll["${selected.label}|$sel"]?.let { listState.scrollToItem(it.first, it.second) }
        }
    }
    LaunchedEffect(selected, sel) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .drop(1)
            .collect { BrowseMemory.scroll["${selected.label}|$sel"] = it }
    }
    val countries = stations.map { it.country.ifBlank { "Ostalo" } }.distinct().sorted()
    val shown = if (sel == null) stations else stations.filter { it.country.ifBlank { "Ostalo" } == sel }
    var selectedUrl by remember { mutableStateOf<String?>(null) }
    val ordered = shown.groupBy { it.country.ifBlank { "Ostalo" } }.toList().sortedBy { it.first }
    val lazyIndex = HashMap<String, Int>().also { m ->
        var i = 0
        for ((_, list) in ordered) { i++; for (st in list) { m[st.url] = i; i++ } }
    }
    fun stepStation(d: Int) {
        val urls = ordered.flatMap { it.second }.map { it.url }
        if (urls.isEmpty()) return
        val cur = urls.indexOf(selectedUrl)
        val n = (if (cur < 0) 0 else cur + d).coerceIn(0, urls.lastIndex)
        selectedUrl = urls[n]
        lazyIndex[urls[n]]?.let { li -> scope.launch { listState.animateScrollToItem(li) } }
    }
    val tabs = listOf<String?>(null) + countries
    fun step(d: Int) {
        val i = tabs.indexOf(sel).let { if (it < 0) 0 else it }
        val n = (i + d).coerceIn(0, tabs.lastIndex)
        sel = tabs[n]
        scope.launch { rowState.animateScrollToItem(n) }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                    Key.DirectionLeft -> { step(-1); true }
                    Key.DirectionRight -> { step(1); true }
                    Key.DirectionUp -> { stepStation(-1); true }
                    Key.DirectionDown -> { stepStation(1); true }
                    else -> false
                }
            }
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("PRONAĐI STANICE"),
                color = Color(0xFFB58CFF),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text(tr("ZATVORI"), color = Color(0xFF9AA4B2))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            regions.forEach { r ->
                TextButton(onClick = { onSelect(r) }) {
                    Text(
                        r.label,
                        color = if (r == selected) Color(0xFFB58CFF) else Color(0xFF9AA4B2),
                        fontWeight = if (r == selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        if (countries.size > 1) {
            LazyRow(
                state = rowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull() ?: continue
                                if (c.type == PointerType.Mouse && c.pressed && c.previousPressed) {
                                    val dx = c.position.x - c.previousPosition.x
                                    if (dx != 0f) scope.launch { rowState.scrollBy(-dx) }
                                }
                            }
                        }
                    }
            ) {
                item { CountryChip("SVE", sel == null) { sel = null } }
                items(countries) { c -> CountryChip(c, sel == c) { sel = c } }
            }
        }
        Text(
            if (loading) "Učitavam stanice..." else "${shown.size} stanica",
            color = Color(0xFF9AA4B2),
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            val groups = shown.groupBy { it.country.ifBlank { "Ostalo" } }.toList().sortedBy { it.first }
            groups.forEach { (country, list) ->
                item(key = "h_$country") {
                    Text(country.uppercase(), color = Color(0xFFB58CFF), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                }
            items(list, key = { it.url }) { st ->
                val active = st.url == selectedUrl
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(if (active) com.noire.radioworld.NeonBrush else androidx.compose.ui.graphics.SolidColor(Color(0xFF191626)), RoundedCornerShape(14.dp))
                        .clickable { onPlay(st) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StationLogo(name = st.title(), streamUrl = st.url, resolver = Icons.get(androidx.compose.ui.platform.LocalContext.current), country = st.country)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            st.title(),
                            color = if (active) Color(0xFF000000) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            st.quality(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) Color(0xFF3A2E00) else Color(0xFF9AA4B2)
                        )
                    }
                }
            }
            }
        }
    }
}


@Composable
private fun CountryChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (active) Color(0xFF000000) else Color(0xFFB58CFF),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(if (active) com.noire.radioworld.NeonBrush else androidx.compose.ui.graphics.SolidColor(Color(0xFF191626)), RoundedCornerShape(50))
            .border(if (active) 2.dp else 0.dp, if (active) Color(0xFFFFFFFF) else Color.Transparent, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

object BrowseMemory {
    val country = HashMap<String, String?>()
    val scroll = HashMap<String, Pair<Int, Int>>()
}
