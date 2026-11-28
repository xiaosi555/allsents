package com.shiwanju.app.ui.v3.crop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 醒图 3.0 独立裁剪取景层。
 * rect 使用当前预览图的归一化坐标；onChange 只更新编辑态，不写入原图。
 */
@Composable
fun XingtuCropCanvas(
    bitmap: Bitmap,
    cropRect: XingtuCropRect,
    lockedAspect: Float? = null,
    modifier: Modifier = Modifier,
    onChange: (XingtuCropRect) -> Unit,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val latestCropRect = rememberUpdatedState(cropRect)
    val latestOnChange = rememberUpdatedState(onChange)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(bitmap, lockedAspect) {
                var startRect = latestCropRect.value.clamped()
                var startPoint = Offset.Zero
                var mode = DragMode.NONE
                detectDragGestures(
                    onDragStart = { point ->
                        startRect = latestCropRect.value.clamped()
                        startPoint = point
                        val scale = min(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                        val dw = bitmap.width * scale
                        val dh = bitmap.height * scale
                        val bounds = Rect((size.width - dw) / 2f, (size.height - dh) / 2f, (size.width + dw) / 2f, (size.height + dh) / 2f)
                        mode = chooseMode(point, startRect, bounds)
                    },
                    onDrag = { change, _ ->
                        if (mode == DragMode.NONE) return@detectDragGestures
                        val scale = min(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                        val dw = (bitmap.width * scale).coerceAtLeast(1f)
                        val dh = (bitmap.height * scale).coerceAtLeast(1f)
                        val dx = (change.position.x - startPoint.x) / dw
                        val dy = (change.position.y - startPoint.y) / dh
                        latestOnChange.value(updateRect(startRect, mode, dx, dy, lockedAspect).clamped())
                        change.consume()
                    },
                    onDragEnd = { mode = DragMode.NONE },
                    onDragCancel = { mode = DragMode.NONE },
                )
            }
        ) {
            val iw = image.width.toFloat()
            val ih = image.height.toFloat()
            val scale = min(size.width / iw, size.height / ih)
            val dw = iw * scale
            val dh = ih * scale
            val left = (size.width - dw) / 2f
            val top = (size.height - dh) / 2f
            val imageBounds = Rect(left, top, left + dw, top + dh)
            drawImage(image, dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(dw.toInt().coerceAtLeast(1), dh.toInt().coerceAtLeast(1)))
            val r = cropRect.clamped()
            val frame = Rect(left + r.x * dw, top + r.y * dh, left + r.right * dw, top + r.bottom * dh)
            val shade = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(imageBounds)
                addRect(frame)
            }
            drawPath(shade, Color.Black.copy(alpha = .58f))
            for (i in 1..2) {
                val x = frame.left + frame.width * i / 3f
                val y = frame.top + frame.height * i / 3f
                drawLine(Color.White.copy(alpha = .48f), Offset(x, frame.top), Offset(x, frame.bottom), 1f)
                drawLine(Color.White.copy(alpha = .48f), Offset(frame.left, y), Offset(frame.right, y), 1f)
            }
            drawRect(Color.White, topLeft = Offset(frame.left, frame.top), size = androidx.compose.ui.geometry.Size(frame.width, frame.height), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
            val corner = min(24f, min(frame.width, frame.height) / 4f)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round)
            listOf(
                Offset(frame.left, frame.top) to Offset(1f, 1f),
                Offset(frame.right, frame.top) to Offset(-1f, 1f),
                Offset(frame.left, frame.bottom) to Offset(1f, -1f),
                Offset(frame.right, frame.bottom) to Offset(-1f, -1f),
            ).forEach { (p, sign) ->
                val path = Path().apply {
                    moveTo(p.x + sign.x * corner, p.y)
                    lineTo(p.x, p.y)
                    lineTo(p.x, p.y + sign.y * corner)
                }
                drawPath(path, Color.White, style = stroke)
            }
        }
    }
}

private enum class DragMode { NONE, MOVE, LEFT, RIGHT, TOP, BOTTOM, TL, TR, BL, BR }

private fun chooseMode(point: Offset, r: XingtuCropRect, imageBounds: Rect): DragMode {
    val f = Rect(imageBounds.left + r.x * imageBounds.width, imageBounds.top + r.y * imageBounds.height, imageBounds.left + r.right * imageBounds.width, imageBounds.top + r.bottom * imageBounds.height)
    val hit = 36f
    fun near(p: Offset) = (point - p).getDistance() <= hit
    if (near(Offset(f.left, f.top))) return DragMode.TL
    if (near(Offset(f.right, f.top))) return DragMode.TR
    if (near(Offset(f.left, f.bottom))) return DragMode.BL
    if (near(Offset(f.right, f.bottom))) return DragMode.BR
    if (point.x in f.left-hit..f.left+hit && point.y in f.top..f.bottom) return DragMode.LEFT
    if (point.x in f.right-hit..f.right+hit && point.y in f.top..f.bottom) return DragMode.RIGHT
    if (point.y in f.top-hit..f.top+hit && point.x in f.left..f.right) return DragMode.TOP
    if (point.y in f.bottom-hit..f.bottom+hit && point.x in f.left..f.right) return DragMode.BOTTOM
    return if (f.contains(point)) DragMode.MOVE else DragMode.NONE
}

private fun updateRect(s: XingtuCropRect, mode: DragMode, dx: Float, dy: Float, aspect: Float?): XingtuCropRect {
    if (mode == DragMode.MOVE) return s.copy(
        x = (s.x + dx).coerceIn(0f, 1f - s.width),
        y = (s.y + dy).coerceIn(0f, 1f - s.height),
    )
    var l = s.x; var t = s.y; var r = s.right; var b = s.bottom
    when (mode) {
        DragMode.LEFT, DragMode.TL, DragMode.BL -> l = (l + dx).coerceIn(0f, r - .04f)
        DragMode.RIGHT, DragMode.TR, DragMode.BR -> r = (r + dx).coerceIn(l + .04f, 1f)
        else -> Unit
    }
    when (mode) {
        DragMode.TOP, DragMode.TL, DragMode.TR -> t = (t + dy).coerceIn(0f, b - .04f)
        DragMode.BOTTOM, DragMode.BL, DragMode.BR -> b = (b + dy).coerceIn(t + .04f, 1f)
        else -> Unit
    }
    if (aspect != null) {
        val ratio = aspect.coerceAtLeast(.01f)
        if (mode in setOf(DragMode.TL, DragMode.TR, DragMode.BL, DragMode.BR)) {
            val anchorX = if (mode == DragMode.TL || mode == DragMode.BL) r else l
            val anchorY = if (mode == DragMode.TL || mode == DragMode.TR) b else t
            val signX = if (mode == DragMode.TL || mode == DragMode.BL) -1f else 1f
            val signY = if (mode == DragMode.TL || mode == DragMode.TR) -1f else 1f
            val w = max(.04f, min(abs(r-l), abs(b-t) * ratio))
            val h = w / ratio
            l = if (signX < 0) anchorX - w else anchorX
            r = if (signX < 0) anchorX else anchorX + w
            t = if (signY < 0) anchorY - h else anchorY
            b = if (signY < 0) anchorY else anchorY + h
            if (l < 0f || t < 0f || r > 1f || b > 1f) return s
        } else if (mode == DragMode.LEFT || mode == DragMode.RIGHT) {
            val centerY = (t + b) / 2f
            val maxHeight = 2f * min(centerY, 1f - centerY)
            val maxWidth = if (mode == DragMode.LEFT) r else 1f - l
            val h = min((r - l) / ratio, min(maxHeight, maxWidth / ratio)).coerceAtLeast(.01f)
            val w = h * ratio
            if (mode == DragMode.LEFT) l = r - w else r = l + w
            t = centerY - h / 2f
            b = centerY + h / 2f
        } else if (mode == DragMode.TOP || mode == DragMode.BOTTOM) {
            val centerX = (l + r) / 2f
            val maxWidth = 2f * min(centerX, 1f - centerX)
            val maxHeight = if (mode == DragMode.TOP) b else 1f - t
            val w = min((b - t) * ratio, min(maxWidth, maxHeight * ratio)).coerceAtLeast(.01f)
            val h = w / ratio
            l = centerX - w / 2f
            r = centerX + w / 2f
            if (mode == DragMode.TOP) t = b - h else b = t + h
        }
    }
    return XingtuCropRect(l, t, r-l, b-t)
}
