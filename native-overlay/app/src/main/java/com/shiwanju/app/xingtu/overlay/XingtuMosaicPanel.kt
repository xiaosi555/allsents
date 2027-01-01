package com.shiwanju.app.xingtu.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.sym
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuMosaicPanel(session: XingtuOverlaySession) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            MosaicStyle.entries.forEach { style ->
                MosaicStyleTile(
                    style = style,
                    selected = session.mosaicStyle == style && !session.mosaicErasing,
                    onClick = {
                        session.mosaicStyle = style
                        session.mosaicErasing = false
                    },
                )
            }
            Column(
                Modifier.size(56.dp, 62.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (session.mosaicErasing) Theme.chip else Color.Transparent)
                    .tap { session.mosaicErasing = !session.mosaicErasing },
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(sym("eraser"), null, tint = if (session.mosaicErasing) Theme.accent else Theme.text, modifier = Modifier.size(21.dp))
                Text("橡皮", color = Theme.text, fontSize = 10.sp, maxLines = 1)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniSlider("笔刷大小", session.mosaicBrushSize, 0.008f..0.12f, editableValue = true) { session.mosaicBrushSize = it }
            MiniSlider("强度", session.mosaicStrength, 0.05f..1f) { session.mosaicStrength = it }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("撤销", false, symbol = "arrow.uturn.backward") { session.undoMosaic() }
            Chip("重做", false, symbol = "arrow.uturn.forward") { session.redoMosaic() }
            Chip("清空", false, symbol = "trash") { session.clearMosaic() }
        }
    }
}

@Composable
private fun MosaicStyleTile(
    style: MosaicStyle,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier.size(56.dp, 62.dp).clip(RoundedCornerShape(8.dp))
            .background(if (selected) Theme.chip else Color.Transparent)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Theme.text else Theme.dim.copy(alpha = 0.22f),
                RoundedCornerShape(8.dp),
            )
            .tap(onClick = onClick),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(44.dp, 32.dp).clip(RoundedCornerShape(5.dp))) {
            val colors = listOf(
                Color(0xFF5C8792), Color(0xFFD7A36A), Color(0xFF78966C),
                Color(0xFFB86F68), Color(0xFF8C7AA8), Color(0xFFE0C58A),
            )
            drawRect(Color(0xFF34434B))
            when (style) {
                MosaicStyle.PIXEL -> {
                    val cellW = size.width / 6f
                    val cellH = size.height / 4f
                    for (y in 0 until 4) for (x in 0 until 6) {
                        drawRect(colors[(x + y * 2) % colors.size], androidx.compose.ui.geometry.Offset(x * cellW, y * cellH), androidx.compose.ui.geometry.Size(cellW + 0.5f, cellH + 0.5f))
                    }
                }
                MosaicStyle.BLUR -> {
                    drawRect(brush = androidx.compose.ui.graphics.Brush.linearGradient(colors))
                    drawCircle(Color(0xFFEFCE9D).copy(alpha = 0.48f), size.minDimension * 0.34f, androidx.compose.ui.geometry.Offset(size.width * 0.3f, size.height * 0.48f))
                    drawCircle(Color(0xFF648B9B).copy(alpha = 0.52f), size.minDimension * 0.4f, androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.52f))
                }
                MosaicStyle.HEX -> {
                    val radius = size.height / 3.2f
                    for (row in 0..2) for (col in 0..4) {
                        val cx = col * radius * 1.72f + if (row % 2 == 0) radius else radius * 1.86f
                        val cy = row * radius * 1.55f + radius
                        val path = Path().apply {
                            for (i in 0..5) {
                                val angle = Math.PI / 3.0 * i
                                val x = cx + kotlin.math.cos(angle).toFloat() * radius
                                val y = cy + kotlin.math.sin(angle).toFloat() * radius
                                if (i == 0) moveTo(x, y) else lineTo(x, y)
                            }
                            close()
                        }
                        drawPath(path, colors[(row + col) % colors.size])
                    }
                }
                MosaicStyle.CRYSTAL -> {
                    val cellW = size.width / 4f
                    val cellH = size.height / 3f
                    for (y in 0 until 3) for (x in 0 until 4) {
                        val left = x * cellW
                        val top = y * cellH
                        val path = Path().apply {
                            moveTo(left, top)
                            lineTo(left + cellW, top + cellH * 0.2f)
                            lineTo(left + cellW * 0.65f, top + cellH)
                            lineTo(left, top + cellH * 0.7f)
                            close()
                        }
                        drawPath(path, colors[(x + y * 3) % colors.size])
                    }
                }
            }
        }
        Text(style.title, color = if (selected) Theme.text else Theme.dim, fontSize = 10.sp, maxLines = 1)
    }
}
