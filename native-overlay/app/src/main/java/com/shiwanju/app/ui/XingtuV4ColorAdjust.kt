package com.shiwanju.app.ui

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taoo.xiutu.tools.adjust.*
import com.taoo.xiutu.tools.color.CurveShape
import com.taoo.xiutu.tools.color.V3
import com.shiwanju.app.xingtu.overlay.ui.sym
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val adjustAccent = Color(0xFF80B5FF)
private val adjustText get() = XingtuV4FixedDark.text
private val adjustMuted get() = XingtuV4FixedDark.dim

@Composable
fun XingtuV4ColorAdjustEditor(source: Bitmap, onCancel: () -> Unit, onPreview: (Bitmap) -> Unit, onConfirm: (Bitmap) -> Unit) {
    var group by remember { mutableStateOf(AdjustGroup.LIGHT) }
    var selectedKey by remember { mutableStateOf(AdjustKey.BRIGHTNESS) }
    var params by remember(source) { mutableStateOf(AdjustParams()) }
    var sub by remember { mutableStateOf<AdjustSub?>(null) }
    var hslColor by remember { mutableStateOf(HSLColor.RED) }
    var curveChannel by remember { mutableIntStateOf(0) }
    var selectedLocal by remember { mutableStateOf<Long?>(null) }
    var previewBitmap by remember(source) { mutableStateOf(source) }
    var rendering by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val paramsState = rememberUpdatedState(params)
    val subState = rememberUpdatedState(sub)
    val renderMutex = remember(source) { kotlinx.coroutines.sync.Mutex() }
    var draggingLocalId by remember { mutableStateOf<Long?>(null) }

    // GPU 调色不能并发跑多个预览任务：滑块连续变化时只串行渲染，并丢弃已经过期的结果。
    // 不再人为等待 70ms；预览使用 720px 以内的轻量图，确认时仍使用原始分辨率。
    LaunchedEffect(source, params, sub, selectedLocal) {
        renderMutex.withLock {
            val renderParams = paramsState.value
            val renderSub = subState.value
            val renderLocal = selectedLocal

            // 初次进入时参数为空，无需启动调色渲染管线；直接显示原图。
            // 避免部分设备在首次创建 GPU/色彩处理上下文时因空操作而闪退。
            if (renderParams.isIdentity) {
                previewBitmap = source
                return@withLock
            }

            val ratio = min(1f, 720f / max(source.width, source.height).toFloat())
            val small = if (ratio < 1f) {
                Bitmap.createScaledBitmap(source, (source.width * ratio).roundToInt().coerceAtLeast(1),
                    (source.height * ratio).roundToInt().coerceAtLeast(1), true)
            } else source
            val preview = try {
                withContext(Dispatchers.Default) {
                    AdjustRender.apply(small, renderParams,
                        if (renderSub == AdjustSub.LOCAL) renderParams.locals else null, renderLocal)
                }
            } finally {
                if (small !== source && !small.isRecycled) small.recycle()
            }
            if (renderParams == paramsState.value && renderSub == subState.value && renderLocal == selectedLocal) {
                previewBitmap = preview
                onPreview(preview)
            }
        }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).navigationBarsPadding().imePadding().background(XingtuV4FixedDark.bg)) {
        Image(bitmap = previewBitmap.asImageBitmap(), contentDescription = "调色实时预览",
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                .pointerInput(sub, source.width, source.height) {
                    if (sub == AdjustSub.LOCAL) {
                        fun normalized(position: androidx.compose.ui.geometry.Offset): Pair<Float, Float> {
                            val scale = min(size.width / source.width.toFloat(), size.height / source.height.toFloat())
                            val drawW = source.width * scale
                            val drawH = source.height * scale
                            val left = (size.width - drawW) / 2f
                            val top = (size.height - drawH) / 2f
                            return ((position.x - left) / drawW).coerceIn(0f, 1f) to ((position.y - top) / drawH).coerceIn(0f, 1f)
                        }
                        detectDragGestures(
                            onDragStart = { start ->
                                val (x, y) = normalized(start)
                                val current = paramsState.value
                                val hit = current.locals.minByOrNull { p -> (p.cx - x) * (p.cx - x) + (p.cy - y) * (p.cy - y) }
                                    ?.takeIf { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) < 0.0256f }
                                val point = hit ?: LocalAdjust(cx = x, cy = y)
                                val base = if (hit == null) current.copy(locals = current.locals + point) else current
                                selectedLocal = point.id
                                draggingLocalId = point.id
                                params = updateAdjustLocal(base, point.id) { it.copy(cx = x, cy = y) }
                            },
                            onDrag = { change, _ ->
                                val id = draggingLocalId ?: return@detectDragGestures
                                val (x, y) = normalized(change.position)
                                params = updateAdjustLocal(paramsState.value, id) { it.copy(cx = x, cy = y) }
                                change.consume()
                            },
                            onDragEnd = { draggingLocalId = null },
                            onDragCancel = { draggingLocalId = null }
                        )
                    }
                }, contentScale = ContentScale.Fit)

        if (sub == null) {
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val range = if (selectedKey.bipolar) -1f..1f else 0f..1f
                // photo 原版布局：上方只显示当前选中项目的滑块，下方横向排列这一组的全部工具。
                XingtuAdjustSlider(selectedKey.title, params[selectedKey], range) { params = params.with(selectedKey, it) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    group.items.forEach { item ->
                        when (item) {
                            is AdjustItem.Key -> {
                                val key = item.key
                                Surface(
                                    color = if (selectedKey == key) adjustAccent.copy(alpha = .2f) else XingtuV4FixedDark.card,
                                    shape = CircleShape, modifier = Modifier.widthIn(min = 62.dp).clickable { selectedKey = key }
                                ) {
                                    Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(26.dp).clip(CircleShape).background(if (selectedKey == key) adjustAccent.copy(alpha = .18f) else XingtuV4FixedDark.field), contentAlignment = Alignment.Center) {
                                            Icon(sym(adjustSymbol(key.title)), contentDescription = key.title, tint = if (selectedKey == key) adjustAccent else adjustMuted, modifier = Modifier.size(18.dp))
                                        }
                                        Text(key.title, color = if (selectedKey == key) adjustAccent else adjustText, fontSize = 11.sp)
                                        if (params[key] != 0f) Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(adjustAccent))
                                    }
                                }
                            }
                            is AdjustItem.Sub -> {
                                val itemSub = item.sub
                                Surface(
                                    color = XingtuV4FixedDark.field, shape = CircleShape,
                                    modifier = Modifier.widthIn(min = 62.dp).clickable { sub = itemSub }
                                ) {
                                    Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(22.dp).clip(CircleShape).background(XingtuV4FixedDark.line), contentAlignment = Alignment.Center) {
                                            Text(itemSub.title.take(1), color = adjustMuted, fontSize = 12.sp)
                                        }
                                        Text(itemSub.title, color = if (params.isChanged(itemSub)) adjustAccent else adjustText, fontSize = 11.sp)
                                        if (params.isChanged(itemSub)) Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(adjustAccent))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { sub = null }) { Text("‹ 返回", color = adjustAccent) }
                    Spacer(Modifier.weight(1f))
                    Text(sub!!.title, color = XingtuV4FixedDark.text, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { params = resetAdjustSub(params, sub!!) }) { Text("重置", color = adjustMuted) }
                }
                when (sub) {
                    AdjustSub.HSL -> {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            HSLColor.entries.forEach { color ->
                                Surface(color = if (hslColor == color) adjustAccent.copy(alpha = .22f) else XingtuV4FixedDark.field, shape = CircleShape, modifier = Modifier.clickable { hslColor = color }) {
                                    Text(color.title, color = if (hslColor == color) adjustAccent else adjustText, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), fontSize = 12.sp)
                                }
                            }
                        }
                        val v = params.hsl[hslColor.ordinal]
                        XingtuAdjustSlider("色相", v.x, -1f..1f) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(x = n) }) }
                        XingtuAdjustSlider("饱和度", v.y, -1f..1f) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(y = n) }) }
                        XingtuAdjustSlider("明度", v.z, -1f..1f) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(z = n) }) }
                    }
                    AdjustSub.CURVE -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            listOf("RGB", "红", "绿", "蓝").forEachIndexed { i, label -> TextButton(onClick = { curveChannel = i }) { Text(label, color = if (curveChannel == i) adjustAccent else adjustText) } }
                        }
                        val points = params.curves.channels[curveChannel]
                        Canvas(Modifier.fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.small).background(XingtuV4FixedDark.card)
                            .border(1.dp, Color(0xFF555555), MaterialTheme.shapes.small)
                            .pointerInput(curveChannel, points) {
                                detectTapGestures { pos ->
                                    val x = (pos.x / size.width).coerceIn(0f, 1f)
                                    val y = (1f - pos.y / size.height).coerceIn(0f, 1f)
                                    val next = (points + CurvePoint(x, y)).distinctBy { (it.x * 1000).roundToInt() }.sortedBy { it.x }
                                    params = params.copy(curves = params.curves.with(curveChannel, next))
                                }
                            }) {
                            for (i in 1..3) {
                                val x = size.width * i / 4f; val y = size.height * i / 4f
                                drawLine(Color(0xFF484848), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1.dp.toPx())
                                drawLine(Color(0xFF484848), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.dp.toPx())
                            }
                            val shape = CurveShape(points.map { PointF(it.x, it.y) })
                            val path = Path()
                            for (i in 0..120) {
                                val x = i / 120f; val y = shape.value(x.toDouble()).toFloat()
                                val p = androidx.compose.ui.geometry.Offset(x * size.width, (1f - y) * size.height)
                                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                            }
                            drawPath(path, adjustAccent, style = Stroke(2.dp.toPx()))
                            points.forEach { drawCircle(Color.White, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(it.x * size.width, (1f - it.y) * size.height)) }
                        }
                        Text("点击曲线添加控制点；RGB 与红绿蓝通道分别调整。", color = adjustMuted, fontSize = 11.sp)
                    }
                    AdjustSub.SPLIT -> {
                        val v = params.split
                        XingtuAdjustSlider("暗部色相", v.shadowHue, 0f..1f) { params = params.copy(split = v.copy(shadowHue = it)) }
                        XingtuAdjustSlider("暗部强度", v.shadowAmount, 0f..1f) { params = params.copy(split = v.copy(shadowAmount = it)) }
                        XingtuAdjustSlider("亮部色相", v.highlightHue, 0f..1f) { params = params.copy(split = v.copy(highlightHue = it)) }
                        XingtuAdjustSlider("亮部强度", v.highlightAmount, 0f..1f) { params = params.copy(split = v.copy(highlightAmount = it)) }
                        XingtuAdjustSlider("平衡", v.balance, -1f..1f) { params = params.copy(split = v.copy(balance = it)) }
                    }
                    AdjustSub.SKIN -> {
                        XingtuAdjustSlider("肤色", params[AdjustKey.SKIN_TONE], -1f..1f) { params = params.with(AdjustKey.SKIN_TONE, it) }
                        XingtuAdjustSlider("白皙", params[AdjustKey.SKIN_WHITEN], 0f..1f) { params = params.with(AdjustKey.SKIN_WHITEN, it) }
                    }
                    AdjustSub.LOCAL -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val point = LocalAdjust(cx = .5f, cy = .5f)
                                params = params.copy(locals = params.locals + point)
                                selectedLocal = point.id
                            }) { Text("＋ 添加局部点", color = adjustAccent) }
                            TextButton(onClick = {
                                val id = selectedLocal
                                params = params.copy(locals = params.locals.filterNot { it.id == id })
                                selectedLocal = params.locals.lastOrNull()?.id
                            }, enabled = selectedLocal != null) { Text("删除选中点", color = adjustMuted) }
                        }
                        params.locals.forEachIndexed { index, point ->
                            Surface(color = if (selectedLocal == point.id) adjustAccent.copy(alpha = .18f) else XingtuV4FixedDark.field, shape = CircleShape, modifier = Modifier.clickable { selectedLocal = point.id }) {
                                Text("局部点 " + (index + 1), color = adjustText, modifier = Modifier.padding(9.dp), fontSize = 12.sp)
                            }
                        }
                        val point = params.locals.firstOrNull { it.id == selectedLocal }
                        if (point != null) {
                            XingtuAdjustSlider("范围", point.radius, .03f..0.8f) { n -> params = updateAdjustLocal(params, point.id) { it.copy(radius = n) } }
                            XingtuAdjustSlider("亮度", point.brightness, -1f..1f) { n -> params = updateAdjustLocal(params, point.id) { it.copy(brightness = n) } }
                            XingtuAdjustSlider("对比度", point.contrast, -1f..1f) { n -> params = updateAdjustLocal(params, point.id) { it.copy(contrast = n) } }
                            XingtuAdjustSlider("饱和度", point.saturation, -1f..1f) { n -> params = updateAdjustLocal(params, point.id) { it.copy(saturation = n) } }
                            XingtuAdjustSlider("色温", point.temperature, -1f..1f) { n -> params = updateAdjustLocal(params, point.id) { it.copy(temperature = n) } }
                        } else Text("添加局部点后，可调整其范围、亮度、对比度、饱和度和色温。", color = adjustMuted, fontSize = 12.sp)
                    }
                    null -> Unit
                }
            }
        }

        Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
                Icon(sym("xmark"), contentDescription = "关闭", tint = adjustMuted, modifier = Modifier.size(20.dp))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val categoryCount = AdjustGroup.entries.size
                val minTabsWidth = (categoryCount * 50 + (categoryCount - 1) * 14).dp
                val needsScroll = minTabsWidth > maxWidth
                Row(
                    Modifier.then(if (needsScroll) Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth().fillMaxHeight()),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdjustGroup.entries.forEach { item ->
                        val active = group == item
                        Column(
                            Modifier.widthIn(min = 50.dp).fillMaxHeight().clickable {
                                group = item
                                selectedKey = item.keys.firstOrNull() ?: AdjustKey.BRIGHTNESS
                                sub = null
                            }.padding(horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(item.title, color = if (active) adjustAccent else adjustMuted, fontSize = 13.sp, maxLines = 1, softWrap = false, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                            Box(Modifier.padding(top = 3.dp).width(18.dp).height(2.dp).background(if (active) adjustAccent else Color.Transparent))
                        }
                    }
                }
            }
            Box(
                Modifier.size(40.dp).clickable(enabled = !rendering) {
                    scope.launch {
                        rendering = true
                        try {
                            val result = withContext(Dispatchers.Default) { AdjustRender.apply(source, params) }
                            onConfirm(result)
                        } finally { rendering = false }
                    }
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(sym("checkmark"), contentDescription = if (rendering) "处理中" else "确定", tint = if (rendering) adjustMuted else adjustAccent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun XingtuAdjustSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = adjustText, fontSize = 12.sp)
            Text((value * 100).roundToInt().toString(), color = XingtuV4FixedDark.text, fontSize = 11.sp)
        }
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range, modifier = Modifier.fillMaxWidth().height(32.dp))
    }
}

private fun adjustSymbol(title: String): String = when (title) {
    "亮度" -> "sun.max"
    "对比度" -> "circle.lefthalf.filled"
    "曝光" -> "plusminus"
    "光感" -> "sun.haze"
    "高光" -> "rays"
    "暗部" -> "moon.fill"
    "饱和度" -> "paintpalette"
    "色温" -> "thermometer.medium"
    "色调" -> "rainbow"
    "清晰度", "锐化", "细节" -> "dial.medium"
    "褪色" -> "sun.dust"
    "颗粒" -> "aqi.medium"
    else -> "slider.horizontal.3"
}

private fun updateAdjustLocal(params: AdjustParams, id: Long, update: (LocalAdjust) -> LocalAdjust) =
    params.copy(locals = params.locals.map { if (it.id == id) update(it) else it })

private fun resetAdjustSub(params: AdjustParams, sub: AdjustSub): AdjustParams = when (sub) {
    AdjustSub.LOCAL -> params.copy(locals = emptyList())
    AdjustSub.HSL -> params.copy(hsl = List(HSLColor.entries.size) { V3.ZERO })
    AdjustSub.SKIN -> params.with(AdjustKey.SKIN_TONE, 0f).with(AdjustKey.SKIN_WHITEN, 0f)
    AdjustSub.SPLIT -> params.copy(split = SplitTone())
    AdjustSub.CURVE -> params.copy(curves = params.curves.with(0, CurveSet.IDENTITY))
}
