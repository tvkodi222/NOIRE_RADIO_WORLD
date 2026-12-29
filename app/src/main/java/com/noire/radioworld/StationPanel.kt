package com.noire.radioworld

import radio.icons.StationLogo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StationPanel(
    name: String,
    url: String,
    codec: String,
    bitrate: Int,
    favorites: List<SavedStation>,
    onFavoritesChange: (List<SavedStation>) -> Unit
) {
    val context = LocalContext.current
    val isFav = favorites.any { it.url == url }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp)
            .background(Color(0xFF0B1730), RoundedCornerShape(18.dp))
            .border(1.5.dp, Neon.Line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StationLogo(name = name, streamUrl = url, resolver = Icons.get(context))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(
                    codec.ifBlank { "STREAM" },
                    if (bitrate > 0) "$bitrate kbps" else "-"
                ).joinToString(" / "),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9AA4B2)
            )
        }
        Text(
            text = if (isFav) "\u2665\uFE0E" else "\u2661\uFE0E",
            color = Color(0xFF22D3EE),
            fontSize = 24.sp,
            modifier = Modifier.clickable(enabled = url.isNotBlank()) {
                val next = if (isFav) favorites.filterNot { it.url == url }
                else favorites + SavedStation(name, url, codec, bitrate)
                FavoriteStore.save(context, next)
                onFavoritesChange(next)
            }
        )
    }
}
