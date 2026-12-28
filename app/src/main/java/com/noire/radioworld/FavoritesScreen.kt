package com.noire.radioworld

import androidx.compose.ui.platform.LocalContext
import radio.icons.StationLogo

import androidx.compose.foundation.background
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
    onClose: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF080810))
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "MOJE STANICE (${stations.size})",
                color = Color(0xFFB58CFF),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text("ZATVORI", color = Color(0xFF9AA4B2))
            }
        }
        if (stations.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("Nema sačuvanih stanica.", color = Color(0xFF9AA4B2))
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            stations.forEach { st ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(Color(0xFF191626), RoundedCornerShape(14.dp))
                        .clickable { onPlay(st) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StationLogo(name = st.title(), streamUrl = st.url, resolver = Icons.get(LocalContext.current))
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
