package com.shiwanju.app.xingtu.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.doodle.DoodleBrush
import com.shiwanju.app.xingtu.overlay.doodle.DoodleCategory
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColor
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColorWell
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuDoodlePanel(session: XingtuOverlaySession, markerOnly: Boolean = false) {
    val freehand = DoodleBrush.entries.filter { it.category == DoodleCategory.PEN }
    val patterns = DoodleBrush.entries.filter { it.category == DoodleCategory.PATTERN }
    val choices = if (markerOnly) DoodleBrush.shapes else freehand + patterns + DoodleBrush.ERASER

    Column(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PanelSectionTitle(if (markerOnly) "标记类型" else "工具类型")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.chunked(4).forEach { rowChoices ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowChoices.forEach { brush ->
                        IconTile(
                            symbol = if (markerOnly) brush.symbol else doodleSymbol(brush),
                            title = brush.title,
                            selected = session.doodleBrush == brush,
                            modifier = Modifier.weight(1f),
                        ) {
                            session.doodleBrush = brush
                            brush.defaultColor?.let { session.doodleColor = it }
                            session.doodleOpacity = brush.defaultOpacity
                        }
                    }
                    repeat(4 - rowChoices.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        PanelSectionTitle(if (markerOnly) "标记颜色" else "颜色")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DoodleColor.palette.forEach { color ->
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(Color(color.r, color.g, color.b))
                        .border(
                            if (color == session.doodleColor) 2.dp else 1.dp,
                            if (color == session.doodleColor) Theme.accent else Theme.dim.copy(alpha = 0.35f),
                            CircleShape,
                        )
                        .tap { session.doodleColor = color }
                )
            }
            DoodleColorWell(session.doodleColor) { session.doodleColor = it }
        }

        if (!markerOnly && session.doodleBrush.category == DoodleCategory.PATTERN) {
            PanelSectionTitle("图案参数")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniSlider("间距", session.doodleJitter.spacing, 0.2f..4f) {
                    session.doodleJitter = session.doodleJitter.copy(spacing = it)
                }
                MiniSlider("散布", session.doodleJitter.scatter, 0f..3f) {
                    session.doodleJitter = session.doodleJitter.copy(scatter = it)
                }
                MiniSlider("大小抖动", session.doodleJitter.size, 0f..1f) {
                    session.doodleJitter = session.doodleJitter.copy(size = it)
                }
                MiniSlider("角度", session.doodleJitter.angle, 0f..1f) {
                    session.doodleJitter = session.doodleJitter.copy(angle = it)
                }
                MiniSlider("数量", session.doodleJitter.count, 1f..8f) {
                    session.doodleJitter = session.doodleJitter.copy(count = it)
                }
            }
        }

        PanelSectionTitle(if (markerOnly) "标记参数" else "笔刷参数")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniSlider("粗细", session.doodleWidth, 0.003f..0.12f, editableValue = true) {
                session.doodleWidth = it
            }
            MiniSlider("浓度", session.doodleOpacity, 0.1f..1f) {
                session.doodleOpacity = it
            }
        }

        PanelSectionTitle(if (markerOnly) "标记操作" else "笔画操作")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chip("撤销", false, symbol = "arrow.uturn.backward") { session.undoDoodle() }
            Chip("重做", false, symbol = "arrow.uturn.forward") { session.redoDoodle() }
            if (!markerOnly) {
                Chip("自动圆润", session.doodleSmooth, symbol = "sparkles") {
                    session.doodleSmooth = !session.doodleSmooth
                }
            }
            Chip("清空", false, symbol = "trash") { session.clearDoodle() }
        }
    }
}

private fun doodleSymbol(brush: DoodleBrush): String = when (brush) {
    DoodleBrush.PEN -> "doodle.pen"
    DoodleBrush.ARROW_PEN -> "doodle.arrow-pen"
    DoodleBrush.MARKER -> "doodle.marker"
    DoodleBrush.HIGHLIGHTER -> "doodle.highlighter"
    DoodleBrush.BAR -> "marker.highlighter"
    DoodleBrush.PENCIL -> "doodle.pencil"
    DoodleBrush.CRAYON -> "doodle.crayon"
    DoodleBrush.CALLIGRAPHY -> "doodle.calligraphy"
    DoodleBrush.CLOUD -> "doodle.cloud"
    DoodleBrush.SPRAY -> "doodle.spray"
    DoodleBrush.DASHED -> "doodle.dashed"
    DoodleBrush.LINE -> "doodle.line"
    DoodleBrush.RAINBOW -> "doodle.rainbow"
    DoodleBrush.NEON -> "doodle.neon"
    DoodleBrush.SPARKLES -> "doodle.sparkles"
    DoodleBrush.STARS -> "doodle.stars"
    DoodleBrush.HEARTS -> "doodle.hearts"
    DoodleBrush.BUBBLES -> "doodle.bubbles"
    DoodleBrush.PETALS -> "doodle.petals"
    DoodleBrush.LEAVES -> "doodle.leaves"
    DoodleBrush.RAINDROPS -> "doodle.raindrops"
    DoodleBrush.SNOWFLAKES -> "doodle.snowflakes"
    DoodleBrush.NOTES -> "doodle.notes"
    DoodleBrush.ARROW -> "marker.arrow"
    DoodleBrush.RECT -> "marker.rectangle"
    DoodleBrush.ELLIPSE -> "marker.circle"
    DoodleBrush.NUMBER -> "marker.number"
    DoodleBrush.SPOT -> "doodle.focus"
    DoodleBrush.ERASER -> "doodle.eraser"
}
