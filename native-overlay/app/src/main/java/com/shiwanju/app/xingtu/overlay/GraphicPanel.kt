package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.press
import com.shiwanju.app.xingtu.overlay.ui.sym
import com.shiwanju.app.xingtu.overlay.ui.tap
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class GraphicTab(val title: String, val symbol: String) {
    KIND("形状", "square.grid.2x2"), COLOR("颜色", "paintpalette"), STROKE("描边", "pencil.tip"),
    SHADOW("阴影", "shadow"), SIZE("大小", "aspectratio"), CORNER("边角", "square"),
}

/**
 * 形状面板：加方块、圆、多边形、星形、箭头、气泡……，改颜色、描边、阴影、大小和边角。
 * 形状和文字、贴纸一样浮在照片上面，AI 修图不会把它画进照片里。
 */
@Composable
fun GraphicPanel(s: XingtuOverlaySession) {
    var tab by remember { mutableStateOf(GraphicTab.KIND) }
    val selected = s.selected?.takeIf { it.isGraphic }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth().height(44.dp).horizontalScroll(rememberScrollState()).padding(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (item in GraphicTab.entries) {
                        val active = tab == item
                        Column(
                            Modifier.height(44.dp).clickable { tab = item },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        ) {
                            Text(item.title, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = if (active) Theme.text else Theme.dim, maxLines = 1)
                            androidx.compose.foundation.layout.Box(Modifier.size(16.dp, 2.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (active) Theme.text else androidx.compose.ui.graphics.Color.Transparent))
                        }
                    }
                }
            }
        }
        PanelSectionTitle(tab.title, when (tab) {
            GraphicTab.KIND -> "选择形状类型，点击即可添加到画布"
            GraphicTab.COLOR -> "设置填充颜色与透明度"
            GraphicTab.STROKE -> "设置轮廓颜色与粗细"
            GraphicTab.SHADOW -> "调整阴影虚实、距离和方向"
            GraphicTab.SIZE -> "精确调整形状宽度与高度"
            GraphicTab.CORNER -> "调整圆角、切角或多边形边数"
        })
        Box(Modifier.fillMaxWidth()) {
            if (tab == GraphicTab.KIND) Kinds(s, selected)
            else if (selected != null) Content(s, tab, selected)
        }
    }
}

/** 改选中形状的样式参数。 */
private fun XingtuOverlaySession.changeGraphic(body: (GraphicStyle) -> GraphicStyle) =
    change { item -> item.graphic?.let { item.copy(graphic = body(it)) } ?: item }

/** 点击任意形状都新建对象，不覆盖画布上已有的形状。 */
@Composable
private fun Kinds(s: XingtuOverlaySession, selected: OverlayItem?) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp, max = 168.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(GraphicKind.entries, key = { it.name }) { kind ->
            val on = s.graphicKindSelection == kind
            Column(
                Modifier.fillMaxWidth().press {
                    s.graphicKindSelection = kind
                    s.addGraphic(kind)
                }.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val fg = if (on) Theme.accent else Theme.text
                Icon(
                    sym(kind.symbol),
                    contentDescription = kind.title,
                    tint = fg,
                    modifier = Modifier.size(24.dp),
                )
                Text(kind.title, fontSize = 11.sp, color = fg, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Content(s: XingtuOverlaySession, tab: GraphicTab, item: OverlayItem) {
    val g = item.graphic ?: GraphicStyle()
    val pad = Modifier.padding(horizontal = 16.dp)
    when (tab) {
        GraphicTab.KIND -> Unit
        GraphicTab.COLOR -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // "关掉" = 不填充，只留描边。
            OverlayColorRow(if (g.fill) item.color else null, allowsNone = true, historySession = s) { c ->
                s.change { i ->
                    val ig = i.graphic ?: return@change i
                    if (c != null) {
                        i.copy(color = c, graphic = ig.copy(fill = true))
                    } else {
                        val stroked = if (i.strokeOn) i else i.copy(strokeOn = true, strokeColor = i.color)
                        stroked.copy(graphic = ig.copy(fill = false))
                    }
                }
            }
            MiniSlider("不透明度", item.opacity, 0.05f..1f, pad, labelWidth = 56.dp, historySession = s) { v -> s.change { it.copy(opacity = v) } }
        }
        GraphicTab.STROKE -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OverlayColorRow(if (item.strokeOn) item.strokeColor else null, allowsNone = true, historySession = s) { c ->
                s.change { i ->
                    if (c != null) i.copy(strokeOn = true, strokeColor = c)
                    else i.copy(strokeOn = false, graphic = i.graphic?.copy(fill = true))
                }
            }
            MiniSlider("粗细", item.strokeWidth, 0.05f..1f, pad, editableValue = true, historySession = s) { v -> s.change { it.copy(strokeOn = true, strokeWidth = v) } }
        }
        GraphicTab.SHADOW -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(if (item.shadowOn) item.shadowColor else null, allowsNone = true, historySession = s) { c ->
                s.change { if (c != null) it.copy(shadowOn = true, shadowColor = c) else it.copy(shadowOn = false) }
            }
            Row(pad, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSlider("虚实", item.shadowBlur, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowBlur = v) } }
                MiniSlider("距离", item.shadowDistance, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, editableValue = true, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowDistance = v) } }
            }
            Row(pad, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MiniSlider("角度", item.shadowAngle, 0f..360f, Modifier.weight(1f), labelWidth = 40.dp, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowAngle = v) } }
                MiniSlider("浓度", item.shadowOpacity, 0.1f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowOpacity = v) } }
            }
        }
        GraphicTab.SIZE -> Column(pad.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MiniSlider("宽", item.size * item.scale, 0.03f..1.4f, editableValue = true, labelWidth = 40.dp, historySession = s) { v -> s.change { it.copy(size = v / max(it.scale, 0.01f)) } }
            // 高按"高 / 宽"调，滑条用对数刻度：细长的字幕条和瘦高的竖条都好调。
            MiniSlider("高", log2(max(g.aspect, 0.05f)), -4.3f..2f, labelWidth = 40.dp, historySession = s) { v -> s.changeGraphic { it.copy(aspect = 2f.pow(v)) } }
        }
        GraphicTab.CORNER -> Column(pad.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (g.kind != GraphicKind.ELLIPSE && g.kind != GraphicKind.HEART) {
                MiniSlider("圆角", g.corner, 0f..1f, editableValue = true, historySession = s) { v -> s.changeGraphic { it.copy(corner = v) } }
            }
            if (g.kind == GraphicKind.RECT) {
                MiniSlider("切角", g.cut, 0f..0.5f, historySession = s) { v -> s.changeGraphic { it.copy(cut = v) } }
                // 手机屏幕窄，四个角的开关单独放一行
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((bit, title) in listOf(1 to "左上", 2 to "右上", 8 to "左下", 4 to "右下")) {
                        Chip(title, g.cutCorners and bit != 0) {
                            s.changeGraphic { st ->
                                val corners = st.cutCorners xor bit
                                st.copy(cutCorners = corners, cut = if (st.cut == 0f && corners and bit != 0) 0.25f else st.cut)
                            }
                        }
                    }
                }
            }
            if (g.kind == GraphicKind.POLYGON || g.kind == GraphicKind.STAR) {
                val star = g.kind == GraphicKind.STAR
                MiniSlider(if (star) "角数" else "边数", g.sides.toFloat(), if (star) 4f..12f else 3f..12f, historySession = s) { v ->
                    s.changeGraphic { it.copy(sides = v.roundToInt()) }
                }
            }
        }
    }
}
