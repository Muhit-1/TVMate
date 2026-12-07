package com.tvmate.shared.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The signature "tuner dial": a frequency scale with an orange needle that moves to each new [reading]. */
@Composable
fun TunerDial(
    reading: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    // Each station gets its own spot on the scale.
    val needle = animateFloatAsState(
        0.12f + ((reading.hashCode() and 0x7fffffff) % 77) / 100f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow), label = "needle",
    )
    Column(
        modifier
            .fillMaxWidth()
            .background(TvMateColors.Ink, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(caption, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            reading,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
            color = Color.White, maxLines = 1,
            modifier = Modifier.fillMaxWidth().basicMarquee(),
        )
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(24.dp)) {
            val minor = 9.dp.toPx()
            var x = 0f
            var i = 0
            while (x <= size.width) {
                val isMajor = i % 5 == 0
                val top = if (isMajor) 0f else size.height * 0.45f
                drawLine(
                    color = Color.White.copy(alpha = if (isMajor) 1f else 0.4f),
                    start = Offset(x, top),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                )
                x += minor
                i++
            }
            val nx = size.width * needle.value.coerceIn(0f, 1f)
            drawLine(TvMateColors.Orange, Offset(nx, -4.dp.toPx()), Offset(nx, size.height + 4.dp.toPx()), strokeWidth = 2.dp.toPx())
            drawCircle(TvMateColors.Orange.copy(alpha = 0.25f), radius = 6.dp.toPx(), center = Offset(nx, size.height / 2), style = Stroke(2.dp.toPx()))
        }
    }
}
