package com.noire.radioworld

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ThemeStore {
    val c1 = listOf(0xFF00D4FF, 0xFF6EE7B7, 0xFFFFE082, 0xFFC084FC)
    val c2 = listOf(0xFF2F7BFF, 0xFF22C55E, 0xFFFFD54A, 0xFF9B3DFF)
    val c3 = listOf(0xFF9B3DFF, 0xFF0D9488, 0xFFF59E0B, 0xFF6D28D9)
    var palette by mutableStateOf(0)
    var dark by mutableStateOf(true)
    var lang by mutableStateOf(0)

    fun load(c: Context) {
        val p = c.getSharedPreferences("noire_theme", 0)
        palette = p.getInt("palette", 0).coerceIn(0, 3)
        dark = p.getBoolean("dark", true)
        lang = p.getInt("lang", 0)
    }

    fun save(c: Context) {
        c.getSharedPreferences("noire_theme", 0).edit()
            .putInt("palette", palette).putBoolean("dark", dark).putInt("lang", lang).apply()
    }
}
