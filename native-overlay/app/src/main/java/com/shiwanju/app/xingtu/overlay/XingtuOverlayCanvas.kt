package com.shiwanju.app.xingtu.overlay

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.sym
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin


/**
 * Keep oversized overlays in image coordinates. Unlike requiredSize(), this
 * reports a zero-sized layout slot to the parent while placing the child at
 * its real pixel dimensions, so Compose cannot coerce/center it when it grows
 * beyond the photo bounds.
 */
private fun Modifier.overlayPxSize(width: Float, height: Float): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(
        Constraints.fixed(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1))
    )
    layout(0, 0) { placeable.place(0, 0) }
}

/**
 * Native Compose canvas using the original photo OverlayRenderer.
 * The photo and all overlay objects share one image-relative coordinate system.
 */
@Composable
fun XingtuOverlayCanvas(
    bitmap: Bitmap,
    session: XingtuOverlaySession,
    modifier: Modifier = Modifier,
    originalBitmap: Bitmap = bitmap,
    onOpenLayers: () -> Unit = {},
    openPanelOnSelect: Boolean = true,
) {
    val density = LocalDensity.current
    var comparing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // 按住对比按钮显示未编辑原图；松开立即恢复完整编辑结果。
    val displayBitmap = remember(bitmap, originalBitmap, session.frameParams, session.backdropParams, session.doodleStrokes, session.activeDoodle, session.mosaicRevision, comparing) {
        if (comparing) originalBitmap else session.preview(bitmap)
    }
    val source = remember(displayBitmap) { displayBitmap.asImageBitmap() }
    BoxWithConstraints(
        modifier.background(Color(0xFF111111)).zIndex(1f).pointerInput(session.doodleMode, session.mosaicMode) {
            detectTapGestures(onTap = { if (!session.doodleMode && !session.mosaicMode) session.clearSelection() })
        },
        contentAlignment = Alignment.Center
    ) {
        val ratio = displayBitmap.width.toFloat() / max(displayBitmap.height, 1)
        val maxW = maxWidth
        val maxH = maxHeight
        val displayW = if (maxW.value / maxH.value > ratio) maxH * ratio else maxW
        val displayH = displayW / ratio
        val imageWidthPx = with(density) { displayW.toPx() }.coerceAtLeast(1f)
        val imageHeightPx = with(density) { displayH.toPx() }.coerceAtLeast(1f)
        Box(Modifier.size(displayW, displayH).clipToBounds()) {
            Image(source, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            if (session.doodleMode || session.mosaicMode) {
                Box(
                    Modifier.fillMaxSize().pointerInput(session.doodleMode, session.mosaicMode, imageWidthPx, imageHeightPx) {
                        detectDragGestures(
                            onDragStart = { point ->
                                val nx = (point.x / size.width).coerceIn(0f, 1f)
                                val ny = (point.y / size.height).coerceIn(0f, 1f)
                                if (session.mosaicMode) session.beginMosaic(nx, ny) else session.beginDoodle(nx, ny)
                            },
                            onDrag = { change, _ ->
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                if (session.mosaicMode) session.extendMosaic(nx, ny) else session.extendDoodle(nx, ny)
                                change.consume()
                            },
                            onDragEnd = { if (session.mosaicMode) session.finishMosaic() else session.finishDoodle() },
                            onDragCancel = { if (session.mosaicMode) session.cancelMosaic() else session.cancelDoodle() },
                        )
                    }
                )
            }
            if (!comparing) session.items.filter { it.visible }.forEach { item ->
                key(item.id) {
                    // Scale/position/rotation are view transforms, not bitmap appearance.
                    // Render at scale=1 and let graphicsLayer transform the cached bitmap;
                    // this prevents a full text/sticker/shape rasterization on every pinch frame.
                    val renderItem = remember(item.appearance) { item.appearance.copy(scale = 1f) }
                    val rendered = remember(renderItem, displayBitmap.width, displayBitmap.height) {
                        OverlayRenderer.render(renderItem, displayBitmap.width.toFloat(), 4096f)
                    }
                    if (rendered != null) {
                        val img = remember(rendered.bitmap) { rendered.bitmap.asImageBitmap() }
                        val scaleToDisplay = imageWidthPx / displayBitmap.width / rendered.k
                        val wPx = rendered.bitmap.width * scaleToDisplay
                        val hPx = rendered.bitmap.height * scaleToDisplay
                        val displayWPx = wPx * item.scale
                        val displayHPx = hPx * item.scale
                        val selected = session.selectedId == item.id
                        val current by rememberUpdatedState(item)
                        val currentWidth by rememberUpdatedState(displayWPx)
                        val currentHeight by rememberUpdatedState(displayHPx)
                        Box(
                            Modifier
                                .offset {
                                    IntOffset(
                                        (item.cx * imageWidthPx - wPx / 2f).roundToInt(),
                                        (item.cy * imageHeightPx - hPx / 2f).roundToInt(),
                                    )
                                }
                                .overlayPxSize(wPx, hPx)
                                .graphicsLayer {
                                    scaleX = item.scale
                                    scaleY = item.scale
                                    rotationZ = Math.toDegrees(item.rotation.toDouble()).toFloat()
                                }
                                .pointerInput(item.id) {
                                    detectTapGestures(
                                        onTap = {
                                            session.selectedId = item.id
                                            if (openPanelOnSelect) session.requestDecorationEdit(item.id)
                                        },
                                        onDoubleTap = {
                                            session.selectedId = item.id
                                            session.requestDecorationEdit(item.id)
                                            if (!item.locked && !item.isSticker && !item.isImage && item.graphic == null) {
                                                session.editText(item.id)
                                            }
                                        },
                                    )
                                }
                                .pointerInput(item.id, imageWidthPx, imageHeightPx) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        if (item.locked) return@awaitEachGesture
                                        session.selectedId = item.id
                                        session.beginItemGesture()
                                        try {
                                            do {
                                                val event = awaitPointerEvent()
                                                if (event.changes.any { it.pressed }) {
                                                    val activePointers = event.changes.filter { it.pressed }
                                                    val pan = if (activePointers.isEmpty()) Offset.Zero else Offset(
                                                        activePointers.sumOf { (it.position.x - it.previousPosition.x).toDouble() }.toFloat() / activePointers.size,
                                                        activePointers.sumOf { (it.position.y - it.previousPosition.y).toDouble() }.toFloat() / activePointers.size,
                                                    )
                                                    var zoom = 1f
                                                    var rotation = 0f
                                                    if (activePointers.size >= 2) {
                                                        val first = activePointers[0]
                                                        val second = activePointers[1]
                                                        val oldDx = second.previousPosition.x - first.previousPosition.x
                                                        val oldDy = second.previousPosition.y - first.previousPosition.y
                                                        val newDx = second.position.x - first.position.x
                                                        val newDy = second.position.y - first.position.y
                                                        val oldDistance = kotlin.math.sqrt(oldDx * oldDx + oldDy * oldDy).coerceAtLeast(1f)
                                                        val newDistance = kotlin.math.sqrt(newDx * newDx + newDy * newDy).coerceAtLeast(1f)
                                                        zoom = newDistance / oldDistance
                                                        rotation = Math.toDegrees((atan2(newDy, newDx) - atan2(oldDy, oldDx)).toDouble()).toFloat()
                                                    }
                                                    if (pan != Offset.Zero || zoom != 1f || rotation != 0f) {
                                                        val cur = current
                                                        val c = cos(cur.rotation)
                                                        val s = sin(cur.rotation)
                                                        // Pointer positions are local to the transformed overlay. Convert
                                                        // the centroid-to-center vector back into image coordinates, then
                                                        // apply zoom/rotation around the two-finger centroid rather than
                                                        // around the overlay's own center.
                                                        val centroid = Offset(
                                                            activePointers.sumOf { it.position.x.toDouble() }.toFloat() / activePointers.size,
                                                            activePointers.sumOf { it.position.y.toDouble() }.toFloat() / activePointers.size,
                                                        )
                                                        val localCenterX = wPx / 2f
                                                        val localCenterY = hPx / 2f
                                                        val vectorLocalX = (localCenterX - centroid.x) * cur.scale
                                                        val vectorLocalY = (localCenterY - centroid.y) * cur.scale
                                                        val vectorX = vectorLocalX * c - vectorLocalY * s
                                                        val vectorY = vectorLocalX * s + vectorLocalY * c
                                                        val angleDelta = Math.toRadians(rotation.toDouble()).toFloat()
                                                        val dc = cos(angleDelta)
                                                        val ds = sin(angleDelta)
                                                        val nextScale = (cur.scale * zoom).coerceIn(0.2f, 10f)
                                                        val appliedZoom = nextScale / cur.scale.coerceAtLeast(0.0001f)
                                                        val transformedX = (vectorX * dc - vectorY * ds) * appliedZoom
                                                        val transformedY = (vectorX * ds + vectorY * dc) * appliedZoom
                                                        // The centroid's own movement is the ordinary pan component.
                                                        val panX = (pan.x * c - pan.y * s) * cur.scale
                                                        val panY = (pan.x * s + pan.y * c) * cur.scale
                                                        val centerDeltaX = panX + transformedX - vectorX
                                                        val centerDeltaY = panY + transformedY - vectorY
                                                        session.update(item.id) {
                                                            it.copy(
                                                                cx = it.cx + centerDeltaX / imageWidthPx,
                                                                cy = it.cy + centerDeltaY / imageHeightPx,
                                                                scale = nextScale,
                                                                rotation = it.rotation + angleDelta,
                                                            )
                                                        }
                                                    }
                                                    event.changes.forEach { it.consume() }
                                                }
                                            } while (event.changes.any { it.pressed })
                                        } finally {
                                            session.finishItemGesture()
                                        }
                                    }
                                },
                        ) {
                            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                            if (selected && !item.locked) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawRect(
                                        Color(0xFF80B5FF),
                                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                                    )
                                }
                                if (session.canRemoveLayer) {
                                    Box(
                                        Modifier.align(Alignment.TopStart).size(28.dp).clip(CircleShape)
                                            .background(Color.White).pointerInput(item.id) {
                                                detectTapGestures(onTap = { session.remove(item.id) })
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(sym("xmark"), null, tint = Color.Black, modifier = Modifier.size(14.dp)) }
                                }
                                Box(
                                    Modifier.align(Alignment.TopEnd).size(28.dp).clip(CircleShape)
                                        .background(Color.White).pointerInput(item.id) {
                                            detectTapGestures(onTap = { session.duplicate(item.id) })
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(sym("plus.square.on.square"), null, tint = Color.Black, modifier = Modifier.size(13.dp)) }
                                if (!item.isSticker && !item.isImage && item.graphic == null) {
                                    Box(
                                        Modifier.align(Alignment.CenterEnd).size(width = 24.dp, height = 42.dp)
                                            .pointerInput(item.id) {
                                                val startItem = current
                                                val fs = (startItem.size * startItem.scale * imageWidthPx).coerceAtLeast(1f)
                                                val startLen = if (startItem.wrap > 0f) startItem.wrap * fs else currentWidth
                                                var totalDrag = 0f
                                                detectDragGestures(
                                                    onDragStart = { session.beginItemGesture() },
                                                    onDragEnd = { session.finishItemGesture() },
                                                    onDragCancel = { session.cancelItemGesture() },
                                                ) { change, drag ->
                                                    totalDrag += drag.x * startItem.scale
                                                    val len = (startLen + totalDrag).coerceIn(fs * 1.05f, fs * 80f)
                                                    val shift = len - startLen
                                                    val dx = shift / 2f * cos(startItem.rotation)
                                                    val dy = shift / 2f * sin(startItem.rotation)
                                                    session.update(item.id) {
                                                        it.copy(wrap = len / fs, cx = startItem.cx + dx / imageWidthPx, cy = startItem.cy + dy / imageHeightPx)
                                                    }
                                                    change.consume()
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) { Box(Modifier.size(width = 5.dp, height = 26.dp).clip(CircleShape).background(Color.White)) }
                                }
                                Box(
                                    Modifier.align(Alignment.BottomEnd).size(32.dp).clip(CircleShape)
                                        .background(Color.White).pointerInput(item.id) {
                                            detectDragGestures(
                                                onDragStart = { session.beginItemGesture() },
                                                onDragEnd = { session.finishItemGesture() },
                                                onDragCancel = { session.cancelItemGesture() },
                                            ) { change, _ ->
                                                // This handle sits at the overlay's bottom-right corner.
                                                // Measure the pointer angle around the overlay center, not
                                                // around the small handle itself; otherwise tiny finger
                                                // movements near the handle center produce large angle jumps.
                                                val center = Offset(
                                                    size.width - wPx / 2f,
                                                    size.height - hPx / 2f,
                                                )
                                                val before = change.previousPosition - center
                                                val now = change.position - center
                                                val oldLength = before.getDistance().coerceAtLeast(1f)
                                                val newLength = now.getDistance().coerceAtLeast(1f)
                                                val delta = atan2(now.y, now.x) - atan2(before.y, before.x)
                                                session.update(item.id) {
                                                    it.copy(
                                                        scale = (it.scale * newLength / oldLength).coerceIn(0.2f, 10f),
                                                        rotation = it.rotation + delta,
                                                    )
                                                }
                                                change.consume()
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(sym("arrow.up.left.and.arrow.down.right"), null, tint = Color.Black, modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(12.dp).size(42.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = .62f))
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            comparing = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                comparing = false
                            }
                        })
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(sym("square.split.2x1"), contentDescription = "按住对比原图", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            // 与 photo 的编辑器一致：图层入口独立悬浮在画布右下角，位于对比按钮上方。
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 62.dp).size(42.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = .62f))
                    .clickable(onClick = onOpenLayers),
                contentAlignment = Alignment.Center
            ) {
                Icon(sym("square.3.layers.3d"), contentDescription = "图层", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }
    }
}
