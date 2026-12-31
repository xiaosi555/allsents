package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuFramePanel(session: XingtuOverlaySession) {
    val colors=listOf(FrameColor.white,FrameColor.black,FrameColor.hex(0xECEDEF),FrameColor.hex(0xFBFAF6),FrameColor.hex(0xF6F2EA),FrameColor.hex(0x252525),FrameColor.hex(0xD8B7A6))
    Column(Modifier.fillMaxWidth().padding(top=16.dp,bottom=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        PanelSectionTitle("边框模板", "先选择样式，再调整边框细节")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
            FramePreset.all.forEachIndexed { index, preset ->
                val symbol = when (index % 5) { 0 -> "crop"; 1 -> "rectangle.portrait"; 2 -> "rectangle"; 3 -> "photo.artframe"; else -> "square" }
                IconTile(symbol, preset.title, selected = session.frameParams.style == preset.params.style) { session.frameParams = preset.params }
            }
        }
        PanelSectionTitle("边框外观", "设置边框颜色与内框效果")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            colors.forEach { color ->
                val selected = color == session.frameParams.color
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(Color(color.r, color.g, color.b))
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) Theme.text else Theme.dim.copy(alpha = 0.35f),
                            CircleShape,
                        )
                        .tap { session.frameParams = session.frameParams.copy(color = color) },
                )
            }
            Chip("内框",session.frameParams.inside){session.frameParams=session.frameParams.copy(inside=!session.frameParams.inside)}
        }
        PanelSectionTitle("边框参数")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            MiniSlider("粗细",session.frameParams.width,0f..1f,Modifier.weight(1f),labelWidth=40.dp,editableValue=true,historySession=session){session.frameParams=session.frameParams.copy(width=it)}
            MiniSlider("圆角",session.frameParams.radius,0f..1f,Modifier.weight(1f),labelWidth=40.dp,historySession=session){session.frameParams=session.frameParams.copy(radius=it)}
        }
        if(session.frameParams.style.hasCaption) {
            PanelSectionTitle("边框文字", "为拍立得或文字边框添加说明")
            TextField(
                value=session.frameParams.caption,onValueChange={session.frameParams=session.frameParams.copy(caption=it)},
                placeholder={Text("输入边框文字",color=Theme.dim)},singleLine=true,
                colors=TextFieldDefaults.colors(focusedContainerColor=Theme.chip,unfocusedContainerColor=Theme.chip,focusedTextColor=Theme.text,unfocusedTextColor=Theme.text,focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent),
                modifier=Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}
