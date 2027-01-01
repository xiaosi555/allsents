package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import com.shiwanju.app.xingtu.overlay.ui.Theme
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
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuDoodlePanel(session: XingtuOverlaySession, markerOnly: Boolean = false) {
    if (markerOnly) {
        Column(
            Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            PanelSectionTitle("标记类型")
            DoodleBrush.shapes.chunked(4).forEach { rowBrushes ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowBrushes.forEach { brush ->
                        IconTile(brush.symbol, brush.title, selected = session.doodleBrush == brush) {
                            session.doodleBrush = brush
                            brush.defaultColor?.let { session.doodleColor = it }
                            session.doodleOpacity = brush.defaultOpacity
                        }
                    }
                    repeat(4 - rowBrushes.size) { Spacer(Modifier.width(54.dp)) }
                }
            }
            PanelSectionTitle("标记颜色")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DoodleColor.palette.forEach { color ->
                    Box(
                        Modifier.size(27.dp).clip(CircleShape)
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
            PanelSectionTitle("标记参数")
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniSlider("粗细", session.doodleWidth, 0.003f..0.12f, Modifier.weight(1f)) { session.doodleWidth = it }
                MiniSlider("浓度", session.doodleOpacity, 0.1f..1f, Modifier.weight(1f)) { session.doodleOpacity = it }
            }
            PanelSectionTitle("标记操作")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Chip("撤销", false, symbol = "arrow.uturn.backward") { session.undoDoodle() }
                Chip("重做", false, symbol = "arrow.uturn.forward") { session.redoDoodle() }
                Chip("清空", false, symbol = "trash") { session.clearDoodle() }
            }
        }
        return
    }
    val freehand = DoodleBrush.entries.filter { it.category == DoodleCategory.PEN }
    val patterns = DoodleBrush.entries.filter { it.category == DoodleCategory.PATTERN }
    Column(Modifier.fillMaxWidth().padding(top=5.dp,bottom=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        PanelSectionTitle("工具类型", "先选择绘制方式，再调整对应参数")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically) {
            val choices = if (markerOnly) DoodleBrush.shapes else freehand + patterns + DoodleBrush.ERASER
            choices.forEach { brush ->
                val symbol = when (brush) {
                    DoodleBrush.PEN -> "doodle.pen"
                    DoodleBrush.ARROW_PEN -> "doodle.arrow-pen"
                    DoodleBrush.MARKER -> "doodle.marker"
                    DoodleBrush.HIGHLIGHTER, DoodleBrush.BAR -> "doodle.highlighter"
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
                    DoodleBrush.ARROW -> "doodle.arrow"
                    DoodleBrush.RECT -> "doodle.rectangle"
                    DoodleBrush.ELLIPSE -> "doodle.circle"
                    DoodleBrush.NUMBER -> "doodle.number"
                    DoodleBrush.SPOT -> "doodle.focus"
                    DoodleBrush.ERASER -> "doodle.eraser"
                }
                IconTile(symbol, brush.title, selected = session.doodleBrush == brush) {
                    session.doodleBrush = brush
                    brush.defaultColor?.let { session.doodleColor = it }
                    session.doodleOpacity = brush.defaultOpacity
                }
            }
        }
        PanelSectionTitle("颜色", "选择预设颜色，或打开自定义取色")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            DoodleColor.palette.forEach { color ->
                Box(Modifier.size(27.dp).clip(CircleShape).background(Color(color.r,color.g,color.b))
                    .border(if (color == session.doodleColor) 2.dp else 1.dp, if (color == session.doodleColor) Theme.accent else Theme.dim.copy(alpha = 0.35f), CircleShape)
                    .tap { session.doodleColor=color })
            }
            DoodleColorWell(session.doodleColor) { session.doodleColor = it }
        }
        if (!markerOnly && session.doodleBrush.category == DoodleCategory.PATTERN) {
            PanelSectionTitle("图案参数", "控制图案分布、间距和方向")
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSlider("间距", session.doodleJitter.spacing, 0.2f..4f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(spacing = it) }
                MiniSlider("散布", session.doodleJitter.scatter, 0f..3f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(scatter = it) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSlider("大小抖动", session.doodleJitter.size, 0f..1f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(size = it) }
                MiniSlider("角度", session.doodleJitter.angle, 0f..1f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(angle = it) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSlider("数量", session.doodleJitter.count, 1f..8f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(count = it) }
            }
        }
        PanelSectionTitle(if (markerOnly) "标记参数" else "笔刷参数", "拖动滑块可实时调整画布效果")
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            MiniSlider("粗细",session.doodleWidth,0.003f..0.12f,Modifier.weight(1f)){session.doodleWidth=it}
            MiniSlider("浓度",session.doodleOpacity,0.1f..1f,Modifier.weight(1f)){session.doodleOpacity=it}
        }
        PanelSectionTitle("笔画操作")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically) {
            Chip("撤销",false,symbol="arrow.uturn.backward"){session.undoDoodle()}
            Chip("重做",false,symbol="arrow.uturn.forward"){session.redoDoodle()}
            if (!markerOnly) Chip("自动圆润",session.doodleSmooth,symbol="sparkles"){session.doodleSmooth = !session.doodleSmooth}
            Chip("清空",false,symbol="trash"){session.clearDoodle()}
        }
    }
}
