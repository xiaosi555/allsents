package com.shiwanju.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Shared 16dp hollow-ring slider; Material Slider retains drag, tap, keyboard and accessibility behavior. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppStyledSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    surfaceColor: Color = MaterialTheme.colorScheme.surface
) {
    // Match the neutral spacing controls in both light and dark surfaces.
    val darkSurface = surfaceColor.luminance() < 0.5f
    val neutral = if (darkSurface) Color(0xFFAAB2BD) else Color(0xFF59616B)
    val neutralTrack = if (darkSurface) Color(0xFF3B4248) else Color(0xFFD8DDE4)
    val ringColor = neutral
    val activeTrackColor = neutral
    val inactiveTrackColor = neutralTrack
    val dark = surfaceColor.luminance() < 0.5f
    val ringColor = if (dark) Color(0xFFB8B8B8) else Color(0xFF666666)
    val activeTrackColor = ringColor
    val inactiveTrackColor = if (dark) Color(0xFF3B4248) else Color(0xFFD8DDE4)
    val disabledColor = ringColor.copy(alpha = 0.38f)
    val ring = if (enabled) ringColor else disabledColor
    val active = if (enabled) activeTrackColor else disabledColor
    val inactive = if (enabled) inactiveTrackColor else disabledColor.copy(alpha = 0.5f)
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(thumbColor = ring, activeTrackColor = active, inactiveTrackColor = inactive),
        thumb = {
            Canvas(Modifier.size(16.dp)) {
                val radius = 8.dp.toPx()
                drawCircle(surfaceColor, radius)
                drawCircle(ring, radius - 0.5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
            }
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                val span = state.valueRange.endInclusive - state.valueRange.start
                val fraction = if (span > 0f) ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f) else 0f
                val y = size.height / 2f
                val rtl = layoutDirection == LayoutDirection.Rtl
                val start = if (rtl) size.width else 0f
                val end = if (rtl) 0f else size.width
                val current = start + (end - start) * fraction
                val stroke = 2.dp.toPx()
                drawLine(inactive, Offset(start, y), Offset(end, y), stroke, cap = StrokeCap.Round)
                if (fraction > 0f) drawLine(active, Offset(start, y), Offset(current, y), stroke, cap = StrokeCap.Round)
                if (state.steps > 0) {
                    for (i in 1..state.steps) {
                        val f = i.toFloat() / (state.steps + 1)
                        val x = start + (end - start) * f
                        drawCircle(if (f <= fraction) surfaceColor else ring.copy(alpha = .45f), 1.dp.toPx(), Offset(x, y))
                    }
                }
            }
        }
    )
}
