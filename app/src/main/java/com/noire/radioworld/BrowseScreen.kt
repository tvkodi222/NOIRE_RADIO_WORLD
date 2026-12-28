package com.noire.radioworld

import radio.icons.StationLogo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
fun BrowseScreen(
    regions: List<StationCatalog.Region>,
    selected: StationCatalog.Region,
    stations: List<SavedStation>,
    loading: Boolean,
    onSelect: (StationCatalog.Region) -> Unit,
    onPlay: (SavedStation) -> Unit,
    onClose: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "PRONAĐI STANICE",
                color = Color(0xFFB58CFF),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text("ZATVORI", color = Color(0xFF9AA4B2))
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
        Text(
            if (loading) "Učitavam stanice..." else "${stations.size} stanica",
            color = Color(0xFF9AA4B2),
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        LazyColumn(Modifier.fillMaxSize()) {
            val groups = stations.groupBy { it.country.ifBlank { "Ostalo" } }.toList().sortedBy { it.first }
            groups.forEach { (country, list) ->
                item(key = "h_$country") {
                    Text(country.uppercase(), color = Color(0xFFB58CFF), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                }
            items(list, key = { it.url }) { st ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(Color(0xFF191626), RoundedCornerShape(14.dp))
                        .clickable { onPlay(st) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StationLogo(name = st.title(), streamUrl = st.url, resolver = Icons.get(androidx.compose.ui.platform.LocalContext.current))
                    androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            st.title(),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            st.quality(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9AA4B2)
                        )
                    }
                }
            }
            }
        }
    }
}
