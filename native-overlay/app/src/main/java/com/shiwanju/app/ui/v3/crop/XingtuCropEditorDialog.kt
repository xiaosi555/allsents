package com.shiwanju.app.ui.v3.crop

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.shiwanju.app.ui.AppStyledSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun XingtuCropEditorDialog(
    bitmap: Bitmap,
    fileName: String,
    params: XingtuCropParams,
    onParamsChange: (XingtuCropParams) -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    val preview = remember(bitmap, params.flippedHorizontally, params.quarterTurns, params.straightenDegrees) {
        params.oriented(bitmap)
    }
    DisposableEffect(preview, bitmap) {
        onDispose { if (preview !== bitmap && !preview.isRecycled) preview.recycle() }
    }
    var straight by remember(params.straightenDegrees) { mutableStateOf(params.straightenDegrees) }
    var lockedRatio by remember { mutableStateOf<Float?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.96f), shape = RoundedCornerShape(18.dp), color = Color(0xFF202124)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("裁剪", color = Color.White, fontSize = 17.sp)
                Text(fileName, color = Color(0xFFAAAAAA), fontSize = 11.sp, maxLines = 1)
                XingtuCropCanvas(
                    bitmap = preview,
                    cropRect = params.rect,
                    lockedAspect = lockedRatio,
                    modifier = Modifier.fillMaxWidth().height(270.dp),
                    onChange = { onParamsChange(params.copy(rect = it)) },
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    XingtuCropAspect.values().forEach { aspect ->
                        CropAction(aspect.title) {
                            val ratio = when (aspect) {
                                XingtuCropAspect.FREE -> null
                                XingtuCropAspect.ORIGINAL -> preview.width.toFloat() / preview.height.toFloat()
                                else -> aspect.ratio
                            }
                            val imageAspect = preview.width.toFloat() / preview.height.toFloat()
                            lockedRatio = ratio?.div(imageAspect)
                            val rect = ratio?.let { XingtuCropParams.centeredAspect(it, imageAspect) } ?: XingtuCropRect()
                            onParamsChange(params.copy(rect = rect))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CropAction("旋转90°") { lockedRatio = lockedRatio?.let { if (it == 0f) null else 1f / it }; onParamsChange(params.rotateClockwise()) }
                    CropAction("水平翻转") { onParamsChange(params.flipHorizontal()) }
                    CropAction("垂直翻转") { onParamsChange(params.flipVertical()) }
                }
                Text("拉直 ${straight.toInt()}°", color = Color.White, fontSize = 12.sp)
                AppStyledSlider(value = straight, onValueChange = {
                    straight = it
                    onParamsChange(params.copy(straightenDegrees = it))
                }, valueRange = -30f..30f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    CropAction("重置") {
                        straight = 0f
                        lockedRatio = null
                        onParamsChange(XingtuCropParams())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF414347))) {
                            Text("取消", color = Color.White)
                        }
                        Button(onClick = onApply, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF168A63))) {
                            Text("应用裁剪", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CropAction(label: String, onClick: () -> Unit) {
    Surface(color = Color(0xFF383A3D), shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Text(label, color = Color.White, fontSize = 11.sp)
    }
}
