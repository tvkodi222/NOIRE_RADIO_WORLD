package com.noire.radioworld.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Accent = Color(0xFF34D399)
private val Dim = Color(0xFF9AA4B2)
private val BgEq = Color(0xFF0B0F14)

@Composable
fun AutoEqScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<AutoEq.Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var applying by remember { mutableStateOf("") }
    var applied by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        entries = runCatching { AutoEq.index(ctx) }.getOrDefault(emptyList())
        loading = false
    }

    val results = remember(query, entries) {
        if (query.trim().length < 2) emptyList()
        else entries.filter { it.name.contains(query.trim(), true) }.take(80)
    }

    Column(Modifier.fillMaxSize().background(BgEq).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("AUTOEQ", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Slušalice iz celog sveta", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onClose) { Text("ZATVORI", color = Accent) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Traži model (Sony, JBL, Bose...)") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = Accent,
                unfocusedLabelColor = Dim,
                cursorColor = Accent,
                focusedBorderColor = Accent,
                unfocusedBorderColor = Color(0xFF2A3646)
            )
        )
        Spacer(Modifier.height(8.dp))
        if (loading) Text("UČITAVAM BAZU (6000+ modela)...", color = Dim, fontSize = 13.sp)
        if (applied.isNotBlank()) Text("Primenjeno: $applied", color = Accent, fontSize = 13.sp)
        if (applying.isNotBlank()) Text("Primenjujem: $applying", color = Dim, fontSize = 13.sp)
        if (!loading && query.trim().length < 2)
            Text("Ukucaj bar 2 slova da pretražiš bazu.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
            items(results) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (applying.isBlank()) {
                            applying = e.name
                            scope.launch {
                                val c = AutoEq.curve(e)
                                if (c != null) {
                                    for (i in 0 until 10) {
                                        AudioEffects.setBand(i, c[i])
                                        EqStore.saveBand(ctx, i, c[i])
                                    }
                                    EqStore.savePreset(ctx, "AutoEQ: ${e.name}")
                                    applied = e.name
                                }
                                applying = ""
                            }
                        }
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(e.source, color = Dim, fontSize = 11.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1D2633)))
            }
        }
    }
}
