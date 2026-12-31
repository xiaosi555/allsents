package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile

@Composable
fun XingtuMosaicPanel(session: XingtuOverlaySession) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelSectionTitle("马赛克样式", "选择模糊、像素或纹理效果")
        val styles = MosaicStyle.entries.toList()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            styles.chunked(3).forEach { rowStyles ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    rowStyles.forEach { style ->
                        val index = styles.indexOf(style)
                        val symbol = when (index % 4) { 0 -> "square.grid.3x3.fill"; 1 -> "checkerboard.rectangle"; 2 -> "sparkles"; else -> "circle.grid.3x3" }
                        IconTile(symbol, style.title, selected = session.mosaicStyle == style && !session.mosaicErasing) {
                            session.mosaicStyle = style
                            session.mosaicErasing = false
                        }
                    }
                    repeat(3 - rowStyles.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconTile("eraser", "橡皮", selected = session.mosaicErasing) { session.mosaicErasing = !session.mosaicErasing }
            }
        }
        PanelSectionTitle("笔刷参数", "调整涂抹范围与遮挡强度")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniSlider("笔刷大小", session.mosaicBrushSize, 0.008f..0.12f, Modifier.weight(1f), labelWidth = 40.dp, editableValue = true) { session.mosaicBrushSize = it }
            MiniSlider("强度", session.mosaicStrength, 0.05f..1f, Modifier.weight(1f), labelWidth = 40.dp) { session.mosaicStrength = it }
        }
        PanelSectionTitle("笔画操作")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("撤销", false, symbol = "arrow.uturn.backward") { session.undoMosaic() }
            Chip("重做", false, symbol = "arrow.uturn.forward") { session.redoMosaic() }
            Chip("清空", false, symbol = "trash") { session.clearMosaic() }
        }
    }
}
