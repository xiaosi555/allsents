package com.shiwanju.app.xingtu.overlay

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.ui.Chip

@Composable
fun XingtuMosaicPanel(session: XingtuOverlaySession) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MosaicStyle.entries.forEach { style ->
                Chip(style.title, session.mosaicStyle == style && !session.mosaicErasing) {
                    session.mosaicStyle = style
                    session.mosaicErasing = false
                }
            }
            Chip("橡皮", session.mosaicErasing) { session.mosaicErasing = !session.mosaicErasing }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniSlider("笔刷大小", session.mosaicBrushSize, 0.008f..0.12f, Modifier.weight(1f)) { session.mosaicBrushSize = it }
            MiniSlider("强度", session.mosaicStrength, 0.05f..1f, Modifier.weight(1f)) { session.mosaicStrength = it }
            Chip("撤销一笔", false) { session.undoMosaic() }
            Chip("清空", false) { session.clearMosaic() }
        }
    }
}
