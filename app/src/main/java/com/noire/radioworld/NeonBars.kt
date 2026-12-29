package com.noire.radioworld

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

@Composable
fun NeonBars(active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bars")
    val n = 32
    val heights = List(n) { i ->
        transition.animateFloat(
            initialValue = 0.15f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(450 + (i * 53) % 500, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "bar$i"
        )
    }
    Canvas(modifier.padding(vertical = 8.dp).fillMaxWidth().height(48.dp)) {
        val step = size.width / n
        val w = step * 0.62f
        heights.forEachIndexed { i, state ->
            val h = size.height * (if (active) state.value else 0.12f)
            drawRoundRect(
                color = lerp(Neon.Cyan, Neon.Purple, i / (n - 1f)),
                topLeft = Offset(i * step, size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2)
            )
        }
    }
}
