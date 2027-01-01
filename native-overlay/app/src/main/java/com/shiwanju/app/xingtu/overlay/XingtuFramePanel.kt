package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.tap

@Composable
fun XingtuFramePanel(session: XingtuOverlaySession) {
    val colors=listOf(FrameColor.white,FrameColor.black,FrameColor.hex(0xECEDEF),FrameColor.hex(0xFBFAF6),FrameColor.hex(0xF6F2EA),FrameColor.hex(0x252525),FrameColor.hex(0xD8B7A6))
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        PanelSectionTitle("边框模板")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
            FramePreset.all.forEach { preset ->
                FramePresetPreview(
                    preset = preset,
                    selected = session.frameParams.style == preset.params.style && session.frameParams.color == preset.params.color,
                    onClick = { session.frameParams = preset.params },
                )
            }
        }
        PanelSectionTitle("边框外观")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            colors.forEach { color ->
                val selected = color == session.frameParams.color
                Box(
                    Modifier.size(44.dp).tap { session.frameParams = session.frameParams.copy(color = color) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape)
                            .background(Color(color.r, color.g, color.b))
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) Theme.text else Theme.dim.copy(alpha = 0.35f),
                                CircleShape,
                            ),
                    )
                }
            }
            Chip("内框",session.frameParams.inside){session.frameParams=session.frameParams.copy(inside=!session.frameParams.inside)}
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniSlider("粗细", session.frameParams.width, 0f..1f, editableValue = true, historySession = session) { session.frameParams = session.frameParams.copy(width = it) }
            MiniSlider("圆角", session.frameParams.radius, 0f..1f, historySession = session) { session.frameParams = session.frameParams.copy(radius = it) }
        }
        if(session.frameParams.style.hasCaption) {
            PanelSectionTitle("边框文字")
            TextField(
                value=session.frameParams.caption,onValueChange={session.frameParams=session.frameParams.copy(caption=it)},
                placeholder={Text("输入边框文字",color=Theme.dim)},singleLine=true,
                colors=TextFieldDefaults.colors(focusedContainerColor=Theme.chip,unfocusedContainerColor=Theme.chip,focusedTextColor=Theme.text,unfocusedTextColor=Theme.text,focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent),
                modifier=Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FramePresetPreview(
    preset: FramePreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val preview = remember(preset.id) {
        val photo = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(android.graphics.Color.rgb(112, 153, 174))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.rgb(221, 185, 145)
        canvas.drawRect(0f, 48f, 96f, 96f, paint)
        paint.color = android.graphics.Color.rgb(83, 119, 91)
        canvas.drawCircle(70f, 34f, 22f, paint)
        paint.color = android.graphics.Color.rgb(245, 220, 171)
        canvas.drawCircle(26f, 27f, 13f, paint)
        val params = preset.params.copy(
            width = 0.42f,
            radius = 0.25f,
            caption = if (preset.params.style.hasCaption) "MEMORY" else "",
        )
        params.apply(photo).also { result ->
            if (result !== photo) photo.recycle()
        }
    }
    Box(
        Modifier.width(72.dp).height(82.dp).clip(RoundedCornerShape(9.dp))
            .background(Theme.chip)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Theme.text else Theme.dim.copy(alpha = 0.28f),
                RoundedCornerShape(9.dp),
            )
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BitmapImage(preview, Modifier.fillMaxWidth().weight(1f))
            Text(preset.title, color = if (selected) Theme.text else Theme.dim, fontSize = 10.sp, maxLines = 1)
        }
    }
}
