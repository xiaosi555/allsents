package com.shiwanju.app.xingtu.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.doodle.DoodleBrush
import com.shiwanju.app.xingtu.overlay.doodle.DoodleCategory
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColor
import com.shiwanju.app.xingtu.overlay.doodle.DoodleFaceRegion
import com.shiwanju.app.xingtu.overlay.doodle.DoodleJitter
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColorWell
import com.shiwanju.app.xingtu.overlay.doodle.FaceDetector
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuDoodlePanel(session: XingtuOverlaySession, sourceBitmap: Bitmap? = null) {
    val scope = rememberCoroutineScope()
    var detecting by remember { mutableStateOf(false) }
    var faceMessage by remember { mutableStateOf<String?>(null) }
    val freehand = DoodleBrush.entries.filter { it.category == DoodleCategory.PEN }
    val patterns = DoodleBrush.entries.filter { it.category == DoodleCategory.PATTERN }
    val makeup = DoodleBrush.entries.filter { it.category == DoodleCategory.MAKEUP }
    Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=6.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            freehand.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush;brush.defaultColor?.let{session.doodleColor=it};session.doodleOpacity=brush.defaultOpacity} }
            patterns.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush;brush.defaultColor?.let{session.doodleColor=it};session.doodleOpacity=brush.defaultOpacity} }
            makeup.forEach { brush ->
                Chip(brush.title, session.doodleBrush == brush) {
                    session.doodleBrush = brush
                    brush.defaultColor?.let { session.doodleColor = it }
                    session.doodleOpacity = brush.defaultOpacity
                    val bitmap = sourceBitmap
                    if (bitmap == null) {
                        faceMessage = "请先载入图片"
                    } else {
                        detecting = true
                        faceMessage = "正在识别人脸关键点…"
                        scope.launch {
                            val detection = withContext(Dispatchers.Default) {
                                runCatching {
                                    val faces = FaceDetector.detect(bitmap)
                                    faces to DoodleFaceRegion.region(brush, faces, bitmap.width, bitmap.height)
                                }
                            }
                            detecting = false
                            detection.onSuccess { (faces, region) ->
                                session.setMakeupRegion(region.shapes, region.feather)
                                faceMessage = when {
                                    region.shapes.isNotEmpty() -> "已识别 " + faces.count { it.hasReliableLandmarks } + " 张可用人脸"
                                    faces.isEmpty() -> "未检测到人脸，请换一张清晰正脸照片"
                                    else -> "未获得可靠五官关键点，请尝试正脸照片"
                                }
                            }.onFailure { error ->
                                session.setMakeupRegion(emptyList(), 0f)
                                faceMessage = "人脸识别失败：" + (error.localizedMessage ?: "请稍后重试")
                            }
                        }
                    }
                }
            }
            DoodleBrush.shapes.forEach { brush -> Chip(brush.title,session.doodleBrush==brush){session.doodleBrush=brush} }
            Chip("橡皮",session.doodleBrush==DoodleBrush.ERASER){session.doodleBrush=DoodleBrush.ERASER}
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            DoodleColor.palette.forEach { color ->
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(color.r,color.g,color.b))
                    .then(if(color==session.doodleColor) Modifier.padding(3.dp).background(Color.White,CircleShape) else Modifier)
                    .tap { session.doodleColor=color })
            }
            DoodleColorWell(session.doodleColor) { session.doodleColor = it }
        }
        if (session.doodleBrush.category == DoodleCategory.PATTERN) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniSlider("间距", session.doodleJitter.spacing, 0.2f..4f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(spacing = it) }
                MiniSlider("散布", session.doodleJitter.scatter, 0f..3f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(scatter = it) }
                MiniSlider("大小抖动", session.doodleJitter.size, 0f..1f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(size = it) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniSlider("角度", session.doodleJitter.angle, 0f..1f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(angle = it) }
                MiniSlider("数量", session.doodleJitter.count, 1f..8f, Modifier.weight(1f)) { session.doodleJitter = session.doodleJitter.copy(count = it) }
            }
        }
        if (detecting || faceMessage != null) {
            Text(faceMessage ?: "", color = if (detecting) Color(0xFF80B5FF) else Color(0xFFBDBDBD), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            MiniSlider("粗细",session.doodleWidth,0.003f..0.12f,Modifier.weight(1f)){session.doodleWidth=it}
            MiniSlider("浓度",session.doodleOpacity,0.1f..1f,Modifier.weight(1f)){session.doodleOpacity=it}
            Chip("撤销",false){session.undoDoodle()}
            Chip("重做",false){session.redoDoodle()}
            Chip("自动圆润",session.doodleSmooth){session.doodleSmooth = !session.doodleSmooth}
            Chip("清空",false){session.clearDoodle()}
        }
    }
}
