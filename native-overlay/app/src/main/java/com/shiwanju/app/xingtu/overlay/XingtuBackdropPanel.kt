package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuBackdropPanel(session: XingtuOverlaySession) {
    val p = session.backdropParams
    val colors = listOf(
        FrameColor.white, FrameColor.black, FrameColor.hex(0xE9E4DA),
        FrameColor.hex(0xF6DDE3), FrameColor.hex(0xD9E9F4),
        FrameColor.hex(0xDCEBDD), FrameColor.hex(0xF4D7A1),
    )
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PanelSectionTitle("画布比例")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackdropRatio.entries.forEachIndexed { index, ratio ->
                val symbol = when (index % 5) {
                    0 -> "crop"; 1 -> "rectangle.portrait"; 2 -> "rectangle"
                    3 -> "aspectratio"; else -> "square"
                }
                IconTile(symbol, ratio.title, selected = p.ratio == ratio) {
                    session.backdropParams = p.copy(ratio = ratio)
                }
            }
        }

        PanelSectionTitle("背景填充")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackdropFill.entries.forEach { fill ->
                IconTile(fill.symbol, fill.title, selected = p.fill == fill) {
                    session.backdropParams = p.copy(fill = fill)
                }
            }
        }

        if (p.fill != BackdropFill.BLUR) {
            PanelSectionTitle(if (p.fill == BackdropFill.GRADIENT) "渐变颜色" else "背景颜色")
            BackdropColorRow("主色", p.colorA, colors) { session.backdropParams = p.copy(colorA = it) }
            if (p.fill == BackdropFill.GRADIENT || p.fill.isPattern) {
                BackdropColorRow("辅助色", p.colorB, colors) { session.backdropParams = p.copy(colorB = it) }
            }
        }

        PanelSectionTitle("布局参数")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniSlider("留白", p.scale, 0.3f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = session) {
                session.backdropParams = p.copy(scale = it)
            }
            MiniSlider("圆角", p.radius, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = session) {
                session.backdropParams = p.copy(radius = it)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniSlider("阴影", p.shadow, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = session) {
                session.backdropParams = p.copy(shadow = it)
            }
            when (p.fill) {
                BackdropFill.BLUR -> MiniSlider("模糊", p.blur, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, editableValue = true, historySession = session) {
                    session.backdropParams = p.copy(blur = it)
                }
                else -> Spacer(Modifier.weight(1f))
            }
        }

        when (p.fill) {
            BackdropFill.BLUR -> MiniSlider(
                "压暗", p.dim, 0f..1f, Modifier.padding(horizontal = 16.dp), historySession = session,
            ) { session.backdropParams = p.copy(dim = it) }
            BackdropFill.GRADIENT -> Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniSlider("方向", p.angle, 0f..360f, Modifier.weight(1f), labelWidth = 40.dp, historySession = session) {
                    session.backdropParams = p.copy(angle = it)
                }
                MiniSlider("压暗", p.dim, 0f..1f, Modifier.weight(1f), labelWidth = 40.dp, historySession = session) {
                    session.backdropParams = p.copy(dim = it)
                }
            }
            BackdropFill.SOLID -> Unit
            else -> if (p.fill.isPattern) {
                MiniSlider("图案大小", p.pattern, 0f..1f, Modifier.padding(horizontal = 16.dp), historySession = session) {
                    session.backdropParams = p.copy(pattern = it)
                }
            }
        }
    }
}

@Composable
private fun BackdropColorRow(
    label: String,
    selected: FrameColor,
    colors: List<FrameColor>,
    onSelect: (FrameColor) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, color = Theme.dim, fontSize = 11.sp, modifier = Modifier.width(48.dp))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            colors.forEach { color ->
                val chosen = color == selected
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(Color(color.r, color.g, color.b))
                        .border(
                            if (chosen) 2.dp else 1.dp,
                            if (chosen) Theme.text else Theme.dim.copy(alpha = 0.35f),
                            CircleShape,
                        )
                        .tap { onSelect(color) },
                )
            }
        }
    }
}
