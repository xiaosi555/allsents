package com.shiwanju.app.xingtu.overlay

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
import com.shiwanju.app.xingtu.overlay.doodle.DoodleBrush
import com.shiwanju.app.xingtu.overlay.doodle.DoodleCategory
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColor
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.MiniSlider
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuDoodlePanel(session: XingtuOverlaySession) {
    val freehand = DoodleBrush.entries.filter { it.category == DoodleCategory.PEN }
    val patterns = DoodleBrush.entries.filter { it.category == DoodleCategory.PATTERN }
    Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=6.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            freehand.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush;brush.defaultColor?.let{session.doodleColor=it};session.doodleOpacity=brush.defaultOpacity} }
            patterns.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush;brush.defaultColor?.let{session.doodleColor=it};session.doodleOpacity=brush.defaultOpacity} }
            DoodleBrush.shapes.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush} }
            Chip("橡皮",session.doodleBrush==DoodleBrush.ERASER){session.doodleBrush=DoodleBrush.ERASER}
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            DoodleColor.palette.forEach { color ->
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(color.r,color.g,color.b))
                    .then(if(color==session.doodleColor) Modifier.padding(3.dp).background(Color.White,CircleShape) else Modifier)
                    .tap { session.doodleColor=color })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            MiniSlider("粗细",session.doodleWidth,0.003f..0.12f,Modifier.weight(1f)){session.doodleWidth=it}
            MiniSlider("浓度",session.doodleOpacity,0.1f..1f,Modifier.weight(1f)){session.doodleOpacity=it}
            Chip("撤销",false){session.undoDoodle()}
            Chip("清空",false){session.clearDoodle()}
        }
    }
}
