package com.noire.radioworld

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val LANGS = listOf("English","Svenska","Deutsch","EX-YU","Français","Español","Türkçe","العربية","Italiano","Русский")

private val MENU_TEXT = listOf(
    listOf("Settings", "Colors", "Language", "Close"),
    listOf("Inställningar", "Färger", "Språk", "Stäng"),
    listOf("Einstellungen", "Farben", "Sprache", "Schließen"),
    listOf("Podešavanja", "Boje", "Jezik", "Zatvori"),
    listOf("Paramètres", "Couleurs", "Langue", "Fermer"),
    listOf("Ajustes", "Colores", "Idioma", "Cerrar"),
    listOf("Ayarlar", "Renkler", "Dil", "Kapat"),
    listOf("الإعدادات", "الألوان", "اللغة", "إغلاق"),
    listOf("Impostazioni", "Colori", "Lingua", "Chiudi"),
    listOf("Настройки", "Цвета", "Язык", "Закрыть")
)

private fun menuText(i: Int): String =
    MENU_TEXT[ThemeStore.lang.coerceIn(0, MENU_TEXT.lastIndex)][i]

private val MENU_TEXT2 = listOf(
    listOf("Display", "Dark", "Light", "Add station (URL)", "ADD", "🚗 DRIVE MODE", "Station added", "URL must start with http:// or https://"),
    listOf("Skärm", "Mörkt", "Ljust", "Lägg till station (URL)", "LÄGG TILL", "🚗 KÖRLÄGE", "Station tillagd", "URL måste börja med http:// eller https://"),
    listOf("Display", "Dunkel", "Hell", "Sender hinzufügen (URL)", "HINZUFÜGEN", "🚗 FAHRMODUS", "Sender hinzugefügt", "URL muss mit http:// oder https:// beginnen"),
    listOf("Display", "Tamno", "Svetlo", "Dodaj stanicu (URL)", "DODAJ", "🚗 FAHRMODUS", "Stanica dodata", "URL mora početi sa http:// ili https://"),
    listOf("Affichage", "Sombre", "Clair", "Ajouter une station (URL)", "AJOUTER", "🚗 MODE CONDUITE", "Station ajoutée", "L'URL doit commencer par http:// ou https://"),
    listOf("Pantalla", "Oscuro", "Claro", "Añadir emisora (URL)", "AÑADIR", "🚗 MODO CONDUCCIÓN", "Emisora añadida", "La URL debe empezar por http:// o https://"),
    listOf("Ekran", "Koyu", "Açık", "İstasyon ekle (URL)", "EKLE", "🚗 SÜRÜŞ MODU", "İstasyon eklendi", "URL http:// veya https:// ile başlamalı"),
    listOf("العرض", "داكن", "فاتح", "إضافة محطة (URL)", "إضافة", "🚗 وضع القيادة", "تمت إضافة المحطة", "يجب أن يبدأ الرابط بـ http:// أو https://"),
    listOf("Schermo", "Scuro", "Chiaro", "Aggiungi stazione (URL)", "AGGIUNGI", "🚗 MODALITÀ GUIDA", "Stazione aggiunta", "L'URL deve iniziare con http:// o https://"),
    listOf("Экран", "Тёмная", "Светлая", "Добавить станцию (URL)", "ДОБАВИТЬ", "🚗 РЕЖИМ ВОЖДЕНИЯ", "Станция добавлена", "URL должен начинаться с http:// или https://")
)

private fun menuText2(i: Int): String =
    MENU_TEXT2[ThemeStore.lang.coerceIn(0, MENU_TEXT2.lastIndex)][i]

@Composable
fun SettingsSheet(context: Context, onClose: () -> Unit, onDrive: () -> Unit) {
    var newUrl by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Neon.Bg)
                .border(BorderStroke(1.5.dp, Neon.Line), RoundedCornerShape(22.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(menuText(0), color = Neon.Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            Text(menuText(1), color = Neon.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (i in 0..3) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(ThemeStore.c1[i]))
                            .border(
                                if (ThemeStore.palette == i) BorderStroke(3.dp, Color.White) else BorderStroke(1.dp, Neon.Sub),
                                CircleShape
                            )
                            .clickable { ThemeStore.palette = i; ThemeStore.save(context) }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(menuText2(0) + ": " + menuText2(if (ThemeStore.dark) 1 else 2), color = Neon.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                NeonButton(onClick = { ThemeStore.dark = !ThemeStore.dark; ThemeStore.save(context) }) {
                    Text(menuText2(if (ThemeStore.dark) 2 else 1).uppercase())
                }
            }
            Spacer(Modifier.height(18.dp))

            Text(menuText(2), color = Neon.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            for ((i, l) in LANGS.withIndex()) {
                Row(
                    Modifier.fillMaxWidth().clickable { ThemeStore.lang = i; ThemeStore.save(context) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (ThemeStore.lang == i) "● " else "○ ", color = Neon.Cyan)
                    Text(l, color = Neon.Text)
                }
            }
            Spacer(Modifier.height(18.dp))

            Text(menuText2(3), color = Neon.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newUrl,
                onValueChange = { newUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("http:// ili https://") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
            Spacer(Modifier.height(8.dp))
            NeonButton(onClick = {
                val u = newUrl.trim()
                if (u.startsWith("http://") || u.startsWith("https://")) {
                    FavoriteStore.upsert(context, SavedStation(url = u, name = "Moja stanica"))
                    Toast.makeText(context, menuText2(6), Toast.LENGTH_SHORT).show()
                    newUrl = ""
                } else {
                    Toast.makeText(context, menuText2(7), Toast.LENGTH_SHORT).show()
                }
            }) { Text(menuText2(4)) }
            Spacer(Modifier.height(18.dp))

            NeonButton(onClick = onDrive) { Text(menuText2(5)) }
            Spacer(Modifier.height(14.dp))
            NeonButton(onClick = onClose) { Text(menuText(3)) }
        }
    }
}

@Composable
fun DriveMode(currentTrack: String, onPrev: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Neon.Bg).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("FAHRMODUS", color = Neon.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            Text(currentTrack, color = Neon.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                NeonButton(onClick = onPrev, contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp)) { Text("◀", fontSize = 22.sp) }
                NeonButton(onClick = onNext, contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp)) { Text("▶", fontSize = 22.sp) }
            }
            Spacer(Modifier.height(40.dp))
            NeonButton(onClick = onPlayPause, contentPadding = PaddingValues(horizontal = 40.dp, vertical = 20.dp)) {
                Text("⏯  PLAY / PAUZA", fontSize = 20.sp)
            }
            Spacer(Modifier.height(30.dp))
            NeonButton(onClick = onClose) { Text(menuText(3)) }
        }
    }
}
