package com.shiwanju.app.xingtu.overlay.doodle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.tap

/** Original photo-style HSV color well: rainbow ring and live hue/saturation/brightness picker. */
@Composable
fun DoodleColorWell(color: DoodleColor, onPick: (DoodleColor) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Box(
        Modifier.size(30.dp).clip(CircleShape)
            .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
            .tap { picking = true },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(17.dp).clip(CircleShape).background(Color(color.r, color.g, color.b)))
    }
    if (picking) {
        val hsv = remember(color) {
            FloatArray(3).also {
                android.graphics.Color.RGBToHSV(
                    (color.r.coerceIn(0f, 1f) * 255).toInt(),
                    (color.g.coerceIn(0f, 1f) * 255).toInt(),
                    (color.b.coerceIn(0f, 1f) * 255).toInt(), it,
                )
            }
        }
        var h by remember(color) { mutableFloatStateOf(hsv[0]) }
        var sat by remember(color) { mutableFloatStateOf(hsv[1]) }
        var value by remember(color) { mutableFloatStateOf(hsv[2]) }
        fun apply() {
            val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, sat, value))
            onPick(DoodleColor(
                android.graphics.Color.red(argb) / 255f,
                android.graphics.Color.green(argb) / 255f,
                android.graphics.Color.blue(argb) / 255f,
            ))
        }
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = Theme.panel,
            title = { Text("自定义颜色", color = Color.White) },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("完成", color = Theme.accent) } },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(9.dp)).background(Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, value)))))
                    Slider(value = h, onValueChange = { h = it; apply() }, valueRange = 0f..360f)
                    Slider(value = sat, onValueChange = { sat = it; apply() }, valueRange = 0f..1f)
                    Slider(value = value, onValueChange = { value = it; apply() }, valueRange = 0f..1f)
                }
            },
        )
    }
}
