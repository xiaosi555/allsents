package com.shiwanju.app.ui

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.shiwanju.app.xingtu.overlay.XingtuOverlayPanel
import com.shiwanju.app.xingtu.overlay.XingtuOverlaySession
import com.shiwanju.app.xingtu.overlay.ui.XingtuV4CategoryActionDock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val adjustAccent: Color get() = AppColors.Theme
private val adjustText get() = XingtuV4FixedDark.text
private val adjustMuted get() = XingtuV4FixedDark.dim

@Composable
fun XingtuV4ColorAdjustEditor(source: Bitmap, onCancel: () -> Unit, onPreview: (Bitmap) -> Unit, onConfirm: (Bitmap) -> Unit, onSwitchTool: ((String) -> Unit)? = null, onSave: ((Bitmap) -> Unit)? = null, onUndo: () -> Unit = {}, onRedo: () -> Unit = {}, canUndo: Boolean = false, canRedo: Boolean = false, active: Boolean = true, overlayPreview: ((Bitmap) -> Bitmap)? = null, compareBitmap: Bitmap? = null, layerSession: XingtuOverlaySession? = null, layerBaseBitmap: Bitmap? = null, onAddLayer: () -> Unit = {}, searchTarget: String? = null) {
    fun deliverAdjusted(bitmap: Bitmap) { onConfirm(bitmap) }
    var group by remember { mutableStateOf(AdjustGroup.LIGHT) }
    var selectedKey by remember { mutableStateOf(AdjustKey.BRIGHTNESS) }
    var params by remember(source) { mutableStateOf(AdjustParams()) }
    var undoParams by remember(source) { mutableStateOf(listOf<AdjustParams>()) }
    var redoParams by remember(source) { mutableStateOf(listOf<AdjustParams>()) }
    var lastParams by remember(source) { mutableStateOf(params) }
    var historyAction by remember { mutableStateOf(false) }
    var adjustGestureStart by remember(source) { mutableStateOf<AdjustParams?>(null) }
    fun beginAdjustGesture() { if (adjustGestureStart == null) adjustGestureStart = params }
    fun finishAdjustGesture() {
        val before = adjustGestureStart ?: return
        if (before != params) { undoParams = (undoParams + before).takeLast(100); redoParams = emptyList() }
        adjustGestureStart = null
        lastParams = params
    }
    LaunchedEffect(params) {
        if (params != lastParams) {
            if (!historyAction && adjustGestureStart == null) {
                undoParams = (undoParams + lastParams).takeLast(100)
                redoParams = emptyList()
            }
            lastParams = params
            historyAction = false
        }
    }
    fun undoAdjust() {
        finishAdjustGesture()
        if (undoParams.isNotEmpty()) {
            redoParams = (redoParams + params).takeLast(100)
            historyAction = true
            params = undoParams.last()
            undoParams = undoParams.dropLast(1)
        } else onUndo()
    }
    fun redoAdjust() {
        finishAdjustGesture()
        if (redoParams.isNotEmpty()) {
            undoParams = (undoParams + params).takeLast(100)
            historyAction = true
            params = redoParams.last()
            redoParams = redoParams.dropLast(1)
        } else onRedo()
    }
    var sub by remember { mutableStateOf<AdjustSub?>(null) }
    val searchItemRequester = remember { BringIntoViewRequester() }
    var searchItemPending by remember { mutableStateOf(false) }
    LaunchedEffect(searchItemPending, selectedKey, group, sub) {
        if (searchItemPending && sub == null) {
            withFrameNanos { }
            searchItemRequester.bringIntoView()
            searchItemPending = false
        }
    }
    LaunchedEffect(searchTarget) {
        val target = searchTarget ?: return@LaunchedEffect
        val normalizedTarget = target.trim()
        val key = when (normalizedTarget) {
            "亮度与曝光" -> AdjustKey.BRIGHTNESS
            else -> AdjustKey.entries.firstOrNull { it.group != null && it.title.equals(normalizedTarget, ignoreCase = true) }
        }
        val targetSub = when (normalizedTarget) {
            "局部调色" -> AdjustSub.LOCAL
            "色相与色彩", "明度" -> AdjustSub.HSL
            "曲线" -> AdjustSub.CURVE
            "肤色调整" -> AdjustSub.SKIN
            "色调分离" -> AdjustSub.SPLIT
            else -> null
        }
        if (key != null) {
            group = key.group ?: group
            selectedKey = key
            sub = null
            searchItemPending = true
        } else if (targetSub != null) {
            val owner = AdjustGroup.entries.firstOrNull { g -> g.items.any { it is AdjustItem.Sub && it.sub == targetSub } }
            if (owner != null) {
                group = owner
                sub = targetSub
            }
        }
    }
    var panelVisible by remember { mutableStateOf(true) }
    var comparing by remember { mutableStateOf(false) }
    var layerPanelVisible by remember { mutableStateOf(false) }
    var layerPanelTab by remember { mutableStateOf("图层") }
    var hslColor by remember { mutableStateOf(HSLColor.RED) }
    var curveChannel by remember { mutableIntStateOf(0) }
    var selectedLocal by remember { mutableStateOf<Long?>(null) }
    var previewBitmap by remember(source) { mutableStateOf(source) }
    var rendering by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = active) {
        when {
            layerPanelVisible -> { layerSession?.rollbackToCheckpoint(); layerPanelVisible = false }
            sub != null -> sub = null
            panelVisible -> panelVisible = false
            else -> onCancel()
        }
    }
    val paramsState = rememberUpdatedState(params)
    val subState = rememberUpdatedState(sub)
    val renderMutex = remember(source) { kotlinx.coroutines.sync.Mutex() }
    var draggingLocalId by remember { mutableStateOf<Long?>(null) }

    fun applyAndConfirm() {
        if (rendering) return
        scope.launch {
            rendering = true
            try {
                val result = withContext(Dispatchers.Default) { AdjustRender.apply(source, params) }
                onConfirm(result)
                if (onSwitchTool != null) panelVisible = false
            } finally { rendering = false }
        }
    }
    fun saveAdjusted() {
        if (rendering) return
        scope.launch {
            rendering = true
            try {
                val result = withContext(Dispatchers.Default) { AdjustRender.apply(source, params) }
                if (onSave != null) onSave.invoke(result) else onConfirm(result)
            } finally { rendering = false }
        }
    }
    fun cancelCurrentTool() {
        adjustGestureStart = null
        val initial = AdjustParams()
        params = initial
        lastParams = initial
        undoParams = emptyList()
        redoParams = emptyList()
        historyAction = false
        group = AdjustGroup.LIGHT
        selectedKey = AdjustKey.BRIGHTNESS
        sub = null
        selectedLocal = null
        draggingLocalId = null
        if (onSwitchTool != null) panelVisible = false else onCancel()
    }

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

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).imePadding()) {
        XingtuImageEditTopBar(
            onBack = { when { sub != null -> sub = null; panelVisible -> panelVisible = false; else -> onCancel() } }, onUndo = ::undoAdjust, onRedo = ::redoAdjust,
            onSave = { saveAdjusted() },
            canUndo = undoParams.isNotEmpty() || canUndo, canRedo = redoParams.isNotEmpty() || canRedo
        )
        val visiblePreview = remember(previewBitmap, overlayPreview) { overlayPreview?.invoke(previewBitmap) ?: previewBitmap }
        val originalComposite = compareBitmap ?: source
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
            Image(bitmap = (if (comparing) originalComposite else visiblePreview).asImageBitmap(), contentDescription = "调色实时预览",
                modifier = Modifier.fillMaxSize().pointerInput(sub, source.width, source.height) {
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
                                beginAdjustGesture()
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
                            onDragEnd = { draggingLocalId = null; finishAdjustGesture() },
                            onDragCancel = { draggingLocalId = null; finishAdjustGesture() }
                        )
                    }
                }, contentScale = ContentScale.Fit)
            XingtuEditorCanvasControls(Modifier.align(Alignment.BottomEnd).padding(8.dp),
                onCompareChange = { comparing = it }, onOpenLayers = { layerPanelVisible = true })
        }

        if (panelVisible) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp).height(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { params = AdjustParams(); sub = null; selectedLocal = null },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text("重置全部调色", color = adjustMuted, fontSize = 11.sp)
            }
        }

        if (sub == null) {
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val range = if (selectedKey.bipolar) -1f..1f else 0f..1f
                // photo 原版布局：上方只显示当前选中项目的滑块，下方横向排列这一组的全部工具。
                XingtuAdjustSlider(selectedKey.title, params[selectedKey], range, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.with(selectedKey, it) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    group.items.forEach { item ->
                        when (item) {
                            is AdjustItem.Key -> {
                                val key = item.key
                                Column(
                                    Modifier.widthIn(min = 58.dp).then(if (selectedKey == key) Modifier.bringIntoViewRequester(searchItemRequester) else Modifier).clickable { selectedKey = key }.padding(horizontal = 7.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(sym(adjustSymbol(key.title)), contentDescription = key.title,
                                        tint = if (selectedKey == key) adjustAccent else adjustMuted,
                                        modifier = Modifier.size(23.dp))
                                    Text(key.title, color = if (selectedKey == key) adjustAccent else adjustText, fontSize = 11.sp)
                                    Box(Modifier.width(16.dp).height(2.dp).background(if (selectedKey == key) adjustAccent else Color.Transparent))
                                }
                            }
                            is AdjustItem.Sub -> {
                                val itemSub = item.sub
                                Column(
                                    Modifier.widthIn(min = 58.dp).clickable { sub = itemSub }.padding(horizontal = 7.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(sym(adjustSymbol(itemSub.title)), contentDescription = itemSub.title,
                                        tint = if (params.isChanged(itemSub)) adjustAccent else adjustMuted,
                                        modifier = Modifier.size(23.dp))
                                    Text(itemSub.title, color = if (params.isChanged(itemSub)) adjustAccent else adjustText, fontSize = 11.sp)
                                    Box(Modifier.width(16.dp).height(2.dp).background(if (params.isChanged(itemSub)) adjustAccent else Color.Transparent))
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
                    TextButton(onClick = { params = resetAdjustSub(params, sub!!) }) { Text("重置当前分类", color = adjustMuted) }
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
                        XingtuAdjustSlider("色相", v.x, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(x = n) }) }
                        XingtuAdjustSlider("饱和度", v.y, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(y = n) }) }
                        XingtuAdjustSlider("明度", v.z, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = params.copy(hsl = params.hsl.toMutableList().also { it[hslColor.ordinal] = v.copy(z = n) }) }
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
                        XingtuAdjustSlider("暗部色相", v.shadowHue, 0f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.copy(split = v.copy(shadowHue = it)) }
                        XingtuAdjustSlider("暗部强度", v.shadowAmount, 0f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.copy(split = v.copy(shadowAmount = it)) }
                        XingtuAdjustSlider("亮部色相", v.highlightHue, 0f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.copy(split = v.copy(highlightHue = it)) }
                        XingtuAdjustSlider("亮部强度", v.highlightAmount, 0f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.copy(split = v.copy(highlightAmount = it)) }
                        XingtuAdjustSlider("平衡", v.balance, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.copy(split = v.copy(balance = it)) }
                    }
                    AdjustSub.SKIN -> {
                        XingtuAdjustSlider("肤色", params[AdjustKey.SKIN_TONE], -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.with(AdjustKey.SKIN_TONE, it) }
                        XingtuAdjustSlider("白皙", params[AdjustKey.SKIN_WHITEN], 0f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { params = params.with(AdjustKey.SKIN_WHITEN, it) }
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
                            XingtuAdjustSlider("范围", point.radius, .03f..0.8f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = updateAdjustLocal(params, point.id) { it.copy(radius = n) } }
                            XingtuAdjustSlider("亮度", point.brightness, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = updateAdjustLocal(params, point.id) { it.copy(brightness = n) } }
                            XingtuAdjustSlider("对比度", point.contrast, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = updateAdjustLocal(params, point.id) { it.copy(contrast = n) } }
                            XingtuAdjustSlider("饱和度", point.saturation, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = updateAdjustLocal(params, point.id) { it.copy(saturation = n) } }
                            XingtuAdjustSlider("色温", point.temperature, -1f..1f, onGestureStart = ::beginAdjustGesture, onGestureFinish = ::finishAdjustGesture) { n -> params = updateAdjustLocal(params, point.id) { it.copy(temperature = n) } }
                        } else Text("添加局部点后，可调整其范围、亮度、对比度、饱和度和色温。", color = adjustMuted, fontSize = 12.sp)
                    }
                    null -> Unit
                }
            }
        }

        XingtuV4CategoryActionDock(
            tabs = AdjustGroup.entries.map { it.title },
            selectedTab = group.title,
            onTab = { title ->
                AdjustGroup.entries.firstOrNull { it.title == title }?.let { item ->
                    group = item
                    selectedKey = item.keys.firstOrNull() ?: AdjustKey.BRIGHTNESS
                    sub = null
                }
            },
            onClose = ::cancelCurrentTool,
            onConfirm = ::applyAndConfirm,
            accent = adjustAccent,
            muted = adjustMuted,
            confirmEnabled = !rendering
        )
        }
        if (!panelVisible) XingtuImageEditToolDock("color") { id ->
            if (id == "color") panelVisible = true
            else if (!rendering) scope.launch {
                rendering = true
                try {
                    val result = withContext(Dispatchers.Default) { AdjustRender.apply(source, params) }
                    deliverAdjusted(result)
                    onSwitchTool?.invoke(id)
                } finally { rendering = false }
            }
        }
    }
    if (layerPanelVisible && layerSession != null) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .58f)).clickable { layerSession.rollbackToCheckpoint(); layerPanelVisible = false })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(XingtuV4FixedDark.card)) {
            XingtuOverlayPanel(session = layerSession, sourceBitmap = layerBaseBitmap, tab = layerPanelTab,
                onTab = { layerPanelTab = it },
                onFinish = { layerSession.commitCheckpoint(); layerPanelVisible = false },
                onClose = { layerSession.rollbackToCheckpoint(); layerPanelVisible = false },
                onAddLayer = onAddLayer, maxHeight = 420.dp, contentMaxHeight = 300.dp)
        }
    }
}

}

@Composable
private fun XingtuAdjustSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onGestureStart: () -> Unit, onGestureFinish: () -> Unit, onChange: (Float) -> Unit) {
    var gestureStarted by remember(title) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = adjustText, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(48.dp))
        XingtuV4StyledSlider(
            value = value.coerceIn(range),
            valueRange = range,
            onValueChange = { next -> if (!gestureStarted) { gestureStarted = true; onGestureStart() }; onChange(next) },
            onValueChangeFinished = { if (gestureStarted) { gestureStarted = false; onGestureFinish() } },
            modifier = Modifier.weight(1f).height(30.dp)
        )
        Text(
            (value * 100).roundToInt().toString(),
            color = adjustText.copy(alpha = .7f),
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(36.dp)
        )
    }
}

private fun adjustSymbol(title: String): String = when (title) {
    // 光效
    "亮度" -> "adjust.brightness"
    "对比度" -> "adjust.contrast"
    "曝光" -> "adjust.exposure"
    "光感" -> "adjust.ambient-light"
    "高光" -> "adjust.highlights"
    "暗部" -> "adjust.blacks"
    "氛围" -> "adjust.ambiance"
    "智能补光" -> "adjust.fill-light"
    "局部调色" -> "adjust.local"
    // 色彩
    "饱和度" -> "adjust.saturation"
    "自然饱和度" -> "adjust.vibrance"
    "色温" -> "adjust.temperature"
    "色调" -> "adjust.tint"
    "去灰" -> "adjust.dehaze"
    "褪色" -> "adjust.fade"
    "HSL" -> "adjust.hsl"
    "肤色调整" -> "adjust.skin-panel"
    "色调分离" -> "adjust.split-tone"
    "曲线" -> "adjust.curves"
    // 细节
    "锐化" -> "adjust.sharpen"
    "清晰度" -> "adjust.clarity"
    "降噪" -> "adjust.denoise"
    "颗粒" -> "adjust.grain"
    "色散" -> "adjust.fringe"
    "暗角" -> "adjust.vignette"
    // 光影
    "自然光" -> "adjust.natural-light"
    "弱光" -> "adjust.low-light"
    "逆光" -> "adjust.backlight"
    "校正光" -> "adjust.even-light"
    "氛围光" -> "adjust.mood-light"
    "柔光" -> "adjust.bloom"
    // 子面板内的独立调节项
    "色相" -> "adjust.hue"
    "明度" -> "adjust.luminance"
    "肤色" -> "adjust.skin-tone"
    "白皙" -> "adjust.skin-whiten"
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
