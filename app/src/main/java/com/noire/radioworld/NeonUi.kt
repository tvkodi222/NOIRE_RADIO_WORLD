package com.noire.radioworld

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Neon {
    private val p get() = ThemeStore.palette
    val Bg get() = if (ThemeStore.dark) Color(0xFF050B1A) else Color(0xFFF2F6FC)
    val Cyan get() = Color(ThemeStore.c1[p])
    val Blue get() = Color(ThemeStore.c2[p])
    val Purple get() = Color(ThemeStore.c3[p])
    val Text get() = if (ThemeStore.dark) Color(0xFFEAF6FF) else Color(0xFF0B1730)
    val Sub get() = if (ThemeStore.dark) Color(0xFF8FB3D9) else Color(0xFF4A5A70)
    val Line get() = Brush.horizontalGradient(listOf(Cyan, Blue, Purple))
}

@Composable
fun NeonCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Neon.Bg)
            .border(BorderStroke(1.5.dp, Neon.Line), RoundedCornerShape(22.dp))
            .padding(14.dp),
        content = content
    )
}

@Composable
fun NeonGlobeButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(Neon.Cyan, Neon.Blue, Neon.Purple)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        BasicText(label, style = TextStyle(Color.White, 15.sp, FontWeight.Bold))
    }
}

@Composable
fun NeonPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .border(BorderStroke(1.dp, Neon.Cyan), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(label, style = TextStyle(Neon.Text, 13.sp, FontWeight.Medium))
    }
}
