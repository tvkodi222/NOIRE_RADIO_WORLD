package com.noire.radioworld.stream

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QualityDialog(
    visible: Boolean,
    currentUrl: String,
    codec: String,
    bitrate: Int,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("noire_eq", android.content.Context.MODE_PRIVATE) }
    var auto by remember { mutableStateOf(prefs.getBoolean("auto_quality", false)) }
    var variants by remember { mutableStateOf<List<StreamVariant>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(currentUrl, visible) {
        loading = true
        variants = withContext(Dispatchers.IO) {
            runCatching { StreamVariants.detect(currentUrl) }.getOrDefault(emptyList())
        }.distinctBy { it.url }
        loading = false
        if (auto && variants.size > 1) {
            variants.maxByOrNull { it.bitrate ?: 0 }?.let { onSelect(it.url) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ZATVORI") }
        },
        title = {
            Column {
                Text("KVALITET STRIMA", color = Color(0xFF34D399), fontSize = 12.sp)
                Text("Audio Quality", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Trenutno: ${codec.ifBlank { "Unknown" }}" +
                        if (bitrate > 0) " · $bitrate kbps" else "",
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto Quality", fontSize = 13.sp)
                    Switch(
                        checked = auto,
                        onCheckedChange = {
                            auto = it
                            prefs.edit().putBoolean("auto_quality", it).apply()
                            if (it && variants.size > 1) {
                                variants.maxByOrNull { v -> v.bitrate ?: 0 }?.let { onSelect(it.url) }
                            }
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))

                when {
                    loading -> Text("Proveravam da li stanica nudi druge kvalitete...", fontSize = 13.sp)
                    variants.size <= 1 -> Text(
                        "Ova stanica NE nudi druge stream kvalitete. Dostupan je samo jedan strim.",
                        fontSize = 13.sp,
                        color = Color(0xFFF59E0B)
                    )
                    else -> {
                        Text(
                            "Ova stanica nudi ${variants.size} različita kvaliteta:",
                            fontSize = 13.sp,
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        variants.forEach { v ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { onSelect(v.url) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(v.label(), fontSize = 14.sp)
                                if (v.url == currentUrl) {
                                    Text("AKTIVNO", color = Color(0xFF34D399), fontSize = 11.sp)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    )
}
