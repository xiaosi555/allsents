package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.compose.foundation.background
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
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuBackdropPanel(session: XingtuOverlaySession) {
    val p=session.backdropParams
    val colors=listOf(FrameColor.white,FrameColor.black,FrameColor.hex(0xE9E4DA),FrameColor.hex(0xF6DDE3),FrameColor.hex(0xD9E9F4),FrameColor.hex(0xDCEBDD),FrameColor.hex(0xF4D7A1))
    Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=6.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        PanelSectionTitle("画布比例", "选择输出画幅与留白构图")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            BackdropRatio.entries.forEachIndexed { index, ratio ->
                val symbol = when (index % 5) { 0 -> "crop"; 1 -> "rectangle.portrait"; 2 -> "rectangle"; 3 -> "aspectratio"; else -> "square" }
                IconTile(symbol, ratio.title, selected = p.ratio == ratio) { session.backdropParams = p.copy(ratio = ratio) }
            }
        }
        PanelSectionTitle("背景填充", "选择纯色、渐变、模糊或图案")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            BackdropFill.entries.forEachIndexed { index, fill ->
                val symbol = when (index % 4) { 0 -> "paintpalette"; 1 -> "rainbow"; 2 -> "cloud.fog"; else -> "checkerboard.rectangle" }
                IconTile(symbol, fill.title, selected = p.fill == fill) { session.backdropParams = p.copy(fill = fill) }
            }
        }
        PanelSectionTitle("背景颜色", "可分别设置主色与辅助色")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            colors.forEach { color -> Box(Modifier.size(26.dp).clip(CircleShape).background(Color(color.r,color.g,color.b)).tap{session.backdropParams=p.copy(colorA=color)}) }
            colors.forEach { color -> Box(Modifier.size(26.dp).clip(CircleShape).background(Color(color.r,color.g,color.b)).tap{session.backdropParams=p.copy(colorB=color)}) }
        }
        PanelSectionTitle("布局参数", "调整背景与照片之间的空间关系")
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            MiniSlider("留白",p.scale,0.3f..1f,Modifier.weight(1f)){session.backdropParams=p.copy(scale=it)}
            MiniSlider("圆角",p.radius,0f..1f,Modifier.weight(1f)){session.backdropParams=p.copy(radius=it)}
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            MiniSlider("阴影",p.shadow,0f..1f,Modifier.weight(1f)){session.backdropParams=p.copy(shadow=it)}
            MiniSlider(if(p.fill==BackdropFill.BLUR)"模糊" else "图案",if(p.fill==BackdropFill.BLUR)p.blur else p.pattern,0f..1f,Modifier.weight(1f)){session.backdropParams=if(p.fill==BackdropFill.BLUR)p.copy(blur=it) else p.copy(pattern=it)}
        }
        if(p.fill==BackdropFill.GRADIENT) {
            PanelSectionTitle("渐变参数")
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                MiniSlider("方向",p.angle,0f..360f,Modifier.weight(1f)){session.backdropParams=p.copy(angle=it)}
                MiniSlider("压暗",p.dim,0f..1f,Modifier.weight(1f)){session.backdropParams=p.copy(dim=it)}
            }
        }
    }
}
