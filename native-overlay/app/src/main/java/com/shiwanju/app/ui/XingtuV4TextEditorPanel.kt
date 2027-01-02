package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.XingtuV4CategoryActionDock
import java.util.Locale

private val XingtuV4Palette = listOf(
    "#222222", "#000000", "#666666", "#FFFFFF", "#F04438",
    "#FF7F6B", "#E98BB7", "#A64B3C", "#F5C542", "#159765", "#3978B7", "#8B5CF6"
)

@Composable
private fun XingtuV4Parameter(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    editable: Boolean = false,
    showStepButtons: Boolean = editable,
    step: Float = 1f,
    onValue: (Float) -> Unit
) {
    val display = if (value % 1f == 0f) value.toInt().toString() else String.format(Locale.ROOT, "%.1f", value)
    var showInput by remember(label) { mutableStateOf(false) }
    var inputText by remember(label) { mutableStateOf(display) }
    val inputFocusRequester = remember(label) { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(showInput) { if (showInput) inputFocusRequester.requestFocus() }
    fun commitInput() {
        inputText.toFloatOrNull()?.let { onValue(it.coerceIn(range.start, range.endInclusive)) }
        showInput = false
    }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, color = XingtuV4FixedDark.subText, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(48.dp))
            AppStyledSlider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onValue,
                valueRange = range,
                modifier = Modifier.weight(1f).height(30.dp),
                surfaceColor = XingtuV4FixedDark.field
            )
            if (showStepButtons) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(XingtuV4FixedDark.field).clickable { onValue((value - step).coerceAtLeast(range.start)) }, contentAlignment = Alignment.Center) {
                    Text("−", color = XingtuV4FixedDark.text, fontSize = 16.sp)
                }
            }
            if (editable) {
                Box(
                    Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(6.dp)).background(XingtuV4FixedDark.field),
                    contentAlignment = Alignment.Center
                ) {
                    if (showInput) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = XingtuV4FixedDark.text, fontSize = 11.sp, textAlign = TextAlign.Center),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commitInput() }),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp).focusRequester(inputFocusRequester)
                        )
                    } else {
                        Text(
                            display,
                            color = XingtuV4FixedDark.text,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth().clickable { inputText = display; showInput = true },
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Text(display, color = XingtuV4FixedDark.text, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
            }
            if (showStepButtons) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(XingtuV4FixedDark.field).clickable { onValue((value + step).coerceAtMost(range.endInclusive)) }, contentAlignment = Alignment.Center) {
                    Text("+", color = XingtuV4FixedDark.text, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun XingtuV4ColorPalette(
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        XingtuV4Palette.forEach { value ->
            val parsed = remember(value) {
                runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(Color.Gray)
            }
            Box(
                Modifier.size(27.dp).clip(CircleShape).background(parsed)
                    .border(if (selected.equals(value, true)) 2.dp else 1.dp,
                        if (selected.equals(value, true)) XingtuV4FixedDark.text else XingtuV4FixedDark.hint, CircleShape)
                    .clickable { onSelect(value) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun XingtuV4TextEditorPanel(
    tab: String,
    contentMaxHeight: Dp = 300.dp,
    onCommand: (String, String?) -> Unit,
    onCss: (String, String) -> Unit,
    onTab: (String) -> Unit = {},
    onClose: () -> Unit = {},
    onConfirm: () -> Unit = {},
    activeFormats: Set<String> = emptySet(),
    activeFontWeight: Int = 400
) {
    var styleTab by rememberSaveable { mutableStateOf("文本") }
    var textColor by rememberSaveable { mutableStateOf("#222222") }
    var outlineColor by rememberSaveable { mutableStateOf("#222222") }
    var shadowColor by rememberSaveable { mutableStateOf("#222222") }
    var glowColor by rememberSaveable { mutableStateOf("#222222") }
    var backgroundColor by rememberSaveable { mutableStateOf("#222222") }
    var selectedFont by rememberSaveable { mutableStateOf("系统默认") }
    var fontSize by rememberSaveable { mutableFloatStateOf(18f) }
    var fontWeightValue by rememberSaveable { mutableFloatStateOf(activeFontWeight.toFloat()) }
    LaunchedEffect(activeFontWeight) { fontWeightValue = activeFontWeight.toFloat() }
    var textOpacity by rememberSaveable { mutableFloatStateOf(100f) }
    var outlineWidth by rememberSaveable { mutableFloatStateOf(2f) }
    var outlineOpacity by rememberSaveable { mutableFloatStateOf(100f) }
    var outlineMode by rememberSaveable { mutableStateOf("单层") }
    var shadowBlur by rememberSaveable { mutableFloatStateOf(8f) }
    var shadowDistance by rememberSaveable { mutableFloatStateOf(4f) }
    var shadowAngle by rememberSaveable { mutableFloatStateOf(45f) }
    var shadowOpacity by rememberSaveable { mutableFloatStateOf(100f) }
    var glowWidth by rememberSaveable { mutableFloatStateOf(8f) }
    var glowOpacity by rememberSaveable { mutableFloatStateOf(100f) }
    var backgroundOpacity by rememberSaveable { mutableFloatStateOf(100f) }
    var backgroundRadius by rememberSaveable { mutableFloatStateOf(8f) }
    var lineSpacing by rememberSaveable { mutableFloatStateOf(1.6f) }
    var letterSpacing by rememberSaveable { mutableFloatStateOf(0f) }
    var customColor by rememberSaveable { mutableStateOf("#222222") }
    var showColorEditor by rememberSaveable { mutableStateOf(false) }

    fun rgba(hex: String, alpha: Float): String {
        val c = android.graphics.Color.parseColor(hex)
        return "rgba(${android.graphics.Color.red(c)},${android.graphics.Color.green(c)},${android.graphics.Color.blue(c)},${(alpha / 100f).coerceIn(0f, 1f)})"
    }
    fun currentStyleColor(): String = when (styleTab) {
        "描边" -> outlineColor
        "阴影" -> shadowColor
        "发光" -> glowColor
        "背景" -> backgroundColor
        else -> textColor
    }
    fun updateTextShadow() {
        val shadows = mutableListOf<String>()
        if (shadowBlur > 0f || shadowDistance > 0f) {
            val angle = Math.toRadians(shadowAngle.toDouble())
            shadows += "${kotlin.math.cos(angle) * shadowDistance}px ${kotlin.math.sin(angle) * shadowDistance}px ${shadowBlur}px ${rgba(shadowColor, shadowOpacity)}"
        }
        if (glowWidth > 0f && glowOpacity > 0f) {
            shadows += "0 0 ${glowWidth}px ${rgba(glowColor, glowOpacity)}"
        }
        if (outlineMode == "多层" && outlineWidth > 0f && outlineOpacity > 0f) {
            val width = outlineWidth
            val color = rgba(outlineColor, outlineOpacity)
            shadows += "${width}px 0 $color"
            shadows += "-${width}px 0 $color"
            shadows += "0 ${width}px $color"
            shadows += "0 -${width}px $color"
        }
        onCss("text-shadow", shadows.joinToString(",").ifBlank { "none" })
    }
    fun applyStyleColor(color: String) {
        when (styleTab) {
            "描边" -> {
                outlineColor = color
                onCss("-webkit-text-stroke-color", rgba(color, outlineOpacity))
                updateTextShadow()
            }
            "阴影" -> {
                shadowColor = color
                updateTextShadow()
            }
            "发光" -> { glowColor = color; updateTextShadow() }
            "背景" -> { backgroundColor = color; onCss("background-color", rgba(color, backgroundOpacity)) }
            else -> {
                textColor = color
                onCss("background-image", "none")
                onCss("-webkit-background-clip", "initial")
                onCss("color", rgba(color, textOpacity))
            }
        }
    }
    fun resetCurrentStyle() {
        when (styleTab) {
            "文本" -> {
                textColor = "#222222"; textOpacity = 100f
                onCss("color", "")
                onCss("background-image", ""); onCss("-webkit-background-clip", ""); onCss("-webkit-text-fill-color", "")
            }
            "描边" -> {
                outlineColor = "#222222"; outlineWidth = 0f; outlineOpacity = 100f
                onCss("-webkit-text-stroke-width", ""); onCss("-webkit-text-stroke-color", ""); updateTextShadow()
            }
            "阴影" -> {
                shadowColor = "#222222"; shadowBlur = 0f; shadowDistance = 0f; shadowAngle = 45f; shadowOpacity = 100f
                updateTextShadow()
            }
            "发光" -> {
                glowColor = "#222222"; glowWidth = 0f; glowOpacity = 100f
                updateTextShadow()
            }
            "背景" -> {
                backgroundColor = "#222222"; backgroundOpacity = 0f; backgroundRadius = 0f
                onCss("background-color", ""); onCss("border-radius", "")
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (tab == "样式") {
            Row(
                Modifier.fillMaxWidth().height(36.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("文本", "描边", "阴影", "发光", "背景").forEach { item ->
                        val active = styleTab == item
                        Column(
                            Modifier.height(36.dp).clickable { styleTab = item },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                item,
                                color = if (active) XingtuV4FixedDark.text else XingtuV4FixedDark.subText,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                            )
                            Box(
                                Modifier.padding(top = 4.dp).width(16.dp).height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (active) AppColors.Theme else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (tab) {
                "字体" -> {
                    Text("字体选择", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                    val fonts = listOf(
                        "系统默认" to "-apple-system,BlinkMacSystemFont,\"Helvetica Neue\",\"PingFang SC\",\"Hiragino Sans GB\",\"Microsoft YaHei\",Arial,sans-serif",
                        "微软雅黑" to "\"Microsoft YaHei\",\"微软雅黑\",Arial,sans-serif",
                        "苹方" to "\"PingFang SC\",\"苹方\",sans-serif",
                        "黑体" to "SimHei,\"黑体\",sans-serif",
                        "宋体" to "SimSun,\"宋体\",serif",
                        "楷体" to "KaiTi,\"楷体\",STKaiti,serif",
                        "仿宋" to "FangSong,\"仿宋\",STFangsong,serif",
                        "Arial" to "Arial,Helvetica,sans-serif",
                        "Georgia" to "Georgia,serif",
                        "等宽" to "\"Courier New\",Courier,monospace"
                    )
                    FlowRowCompat {
                        fonts.forEach { (font, cssFont) ->
                            Box(
                                Modifier.widthIn(min = 68.dp).weight(1f).height(34.dp)
                                    .clip(RoundedCornerShape(7.dp)).background(XingtuV4FixedDark.field)
                                    .then(if (selectedFont == font) Modifier.border(1.5.dp, AppColors.Theme, RoundedCornerShape(7.dp)) else Modifier)
                                    .clickable { selectedFont = font; onCommand("fontName", cssFont) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(font, color = if (selectedFont == font) AppColors.Theme else XingtuV4FixedDark.text, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("仅使用常见系统字体与通用回退族；设备未安装时自动回退，公众号端以实际阅读设备显示为准。", color = XingtuV4FixedDark.subText, fontSize = 10.sp)
                }
                "字形" -> {
                    Text("文字格式", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("粗体" to ("B" to "bold"), "斜体" to ("I" to "italic"), "下划线" to ("U" to "underline"), "删除线" to ("S" to "strikeThrough")).forEach { (label, pair) ->
                            val active = activeFormats.contains(pair.second)
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .background(if (active) AppColors.Theme.copy(alpha = .15f) else XingtuV4FixedDark.field)
                                    .then(if (active) Modifier.border(1.dp, AppColors.Theme, RoundedCornerShape(8.dp)) else Modifier)
                                    .clickable { onCommand(pair.second, null) }.padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(pair.first, color = if (active) AppColors.Theme else XingtuV4FixedDark.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Text(label, color = if (active) AppColors.Theme else XingtuV4FixedDark.subText, fontSize = 9.sp)
                            }
                        }
                    }
                }
                "样式" -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { resetCurrentStyle() }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                            Text("重置当前项", color = XingtuV4FixedDark.text, fontSize = 10.sp)
                        }
                        TextButton(onClick = { customColor = currentStyleColor(); showColorEditor = true }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                            Text("自定义颜色", color = XingtuV4FixedDark.text, fontSize = 10.sp)
                        }
                        if (styleTab == "文本") {
                            TextButton(onClick = {
                                onCss("background-image", "linear-gradient(90deg,#F04438,#F5C542,#159765,#3978B7,#8B5CF6)")
                                onCss("-webkit-background-clip", "text")
                                onCss("color", "transparent")
                            }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("渐变文字", color = XingtuV4FixedDark.text, fontSize = 10.sp) }
                        }
                    }
                    XingtuV4ColorPalette(currentStyleColor()) { applyStyleColor(it) }
                    when (styleTab) {
                        "文本" -> {
                            XingtuV4Parameter("字号", fontSize, 8f..136f, "px", editable = true, showStepButtons = true) { fontSize = it; onCss("font-size", "${it.toInt()}px") }
                            XingtuV4Parameter("粗细", fontWeightValue, 100f..900f, "", step = 100f) {
                                fontWeightValue = it
                                onCommand("fontWeight", it.toInt().toString())
                            }
                            XingtuV4Parameter("文字透明度", textOpacity, 0f..100f, "%") { textOpacity = it; onCss("color", rgba(textColor, it)) }
                        }
                        "描边" -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                listOf("单层", "多层").forEach { mode ->
                                    TextButton(onClick = { outlineMode = mode; applyStyleColor(currentStyleColor()) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text(mode, color = if (outlineMode == mode) AppColors.Theme else XingtuV4FixedDark.text, fontSize = 10.sp)
                                    }
                                }
                            }
                            XingtuV4Parameter("描边粗细", outlineWidth, 0f..12f, "px") {
                                outlineWidth = it
                                onCss("-webkit-text-stroke-width", "${it}px")
                                updateTextShadow()
                            }
                            XingtuV4Parameter("描边透明度", outlineOpacity, 0f..100f, "%") { outlineOpacity = it; applyStyleColor(currentStyleColor()) }
                        }
                        "阴影" -> {
                            XingtuV4Parameter("模糊", shadowBlur, 0f..30f, "px") { shadowBlur = it; applyStyleColor(currentStyleColor()) }
                            XingtuV4Parameter("距离", shadowDistance, 0f..30f, "px") { shadowDistance = it; applyStyleColor(currentStyleColor()) }
                            XingtuV4Parameter("角度", shadowAngle, 0f..360f, "°") { shadowAngle = it; applyStyleColor(currentStyleColor()) }
                            XingtuV4Parameter("透明度", shadowOpacity, 0f..100f, "%") { shadowOpacity = it; applyStyleColor(currentStyleColor()) }
                        }
                        "发光" -> {
                            XingtuV4Parameter("发光范围", glowWidth, 0f..30f, "px") { glowWidth = it; applyStyleColor(currentStyleColor()) }
                            XingtuV4Parameter("透明度", glowOpacity, 0f..100f, "%") { glowOpacity = it; applyStyleColor(currentStyleColor()) }
                        }
                        "背景" -> {
                            XingtuV4Parameter("背景透明度", backgroundOpacity, 0f..100f, "%") { backgroundOpacity = it; applyStyleColor(currentStyleColor()) }
                            XingtuV4Parameter("圆角", backgroundRadius, 0f..40f, "px") { backgroundRadius = it; onCss("border-radius", "${it}px") }
                        }
                    }
                }
                "排版" -> {
                    val labels = listOf("上", "下", "左", "右")
                    val properties = listOf("top", "bottom", "left", "right")
                    var spacingPrefix by rememberSaveable { mutableStateOf("padding") }
                    var paddingValues by rememberSaveable { mutableStateOf(arrayListOf("0", "0", "0", "0")) }
                    var marginValues by rememberSaveable { mutableStateOf(arrayListOf("0", "0", "0", "0")) }
                    var activeIndex by rememberSaveable { mutableIntStateOf(0) }
                    var linkVertical by rememberSaveable { mutableStateOf(true) }
                    var linkHorizontal by rememberSaveable { mutableStateOf(false) }
                    val linkAll = linkVertical && linkHorizontal
                    val values = if (spacingPrefix == "padding") paddingValues else marginValues
                    val applyValue: (Int, String) -> Unit = { index, input ->
                        val affected = when {
                            linkAll -> labels.indices.toList()
                            linkVertical -> listOf(0, 1)
                            linkHorizontal -> listOf(2, 3)
                            else -> listOf(index)
                        }
                        val updated = ArrayList(values.toMutableList().also { list -> affected.forEach { list[it] = input } })
                        if (spacingPrefix == "padding") paddingValues = updated else marginValues = updated
                        input.toFloatOrNull()?.takeIf { it in 0f..100f }?.let { next ->
                            affected.forEach { onCss("$spacingPrefix-${properties[it]}", "${next}px") }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(36.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.width(116.dp).height(34.dp).clip(RoundedCornerShape(7.dp))
                                .background(XingtuV4FixedDark.field).padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("内边距" to "padding", "外边距" to "margin").forEach { (label, prefix) ->
                                val selected = spacingPrefix == prefix
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp))
                                        .background(if (selected) XingtuV4FixedDark.subText.copy(alpha = .25f) else Color.Transparent)
                                        .clickable { spacingPrefix = prefix },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, color = if (selected) XingtuV4FixedDark.text else XingtuV4FixedDark.subText.copy(alpha = .6f), fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        listOf("上下" to linkVertical, "左右" to linkHorizontal, "全部" to linkAll).forEachIndexed { index, item ->
                            val toggle: (Boolean) -> Unit = { checked ->
                                when (index) {
                                    0 -> {
                                        linkVertical = if (linkAll) true else checked
                                        linkHorizontal = false
                                    }
                                    1 -> {
                                        linkHorizontal = if (linkAll) true else checked
                                        linkVertical = false
                                    }
                                    else -> {
                                        linkVertical = checked
                                        linkHorizontal = checked
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(5.dp))
                                    .toggleable(value = item.second, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = toggle)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    Modifier.size(16.dp).clip(CircleShape)
                                        .background(if (item.second) XingtuV4FixedDark.subText else Color.Transparent)
                                        .border(1.dp, XingtuV4FixedDark.subText.copy(alpha = if (item.second) .85f else .55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.second) {
                                        androidx.compose.foundation.Canvas(Modifier.size(10.dp)) {
                                            val mark = androidx.compose.ui.graphics.Path().apply {
                                                moveTo(size.width * .18f, size.height * .50f)
                                                lineTo(size.width * .42f, size.height * .74f)
                                                lineTo(size.width * .82f, size.height * .27f)
                                            }
                                            drawPath(mark, XingtuV4FixedDark.field, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                                        }
                                    }
                                }
                                Text(item.first, color = XingtuV4FixedDark.subText.copy(alpha = if (item.second) .85f else .55f), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        labels.indices.forEach { index ->
                            val selected = activeIndex == index
                            val shape = RoundedCornerShape(7.dp)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(shape)
                                    .background(if (selected) XingtuV4FixedDark.subText.copy(alpha = .20f) else XingtuV4FixedDark.field)
                                    .border(1.dp, if (selected) XingtuV4FixedDark.subText.copy(alpha = .85f) else XingtuV4FixedDark.line, shape),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(labels[index], color = if (selected) XingtuV4FixedDark.text else XingtuV4FixedDark.subText, fontSize = 11.sp, maxLines = 1)
                                androidx.compose.foundation.text.BasicTextField(
                                    value = values[index],
                                    onValueChange = { input ->
                                        activeIndex = index
                                        if (input.isEmpty() || (input.matches(Regex("""\d{1,3}(\.\d{0,2})?""")) && (input.toFloatOrNull()?.let { it <= 100f } ?: true))) applyValue(index, input)
                                    },
                                    modifier = Modifier.fillMaxWidth().height(24.dp).onFocusChanged { if (it.isFocused) activeIndex = index },
                                    textStyle = androidx.compose.ui.text.TextStyle(color = XingtuV4FixedDark.text, fontSize = 13.sp, textAlign = TextAlign.Start),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                                    singleLine = true,
                                    decorationBox = { innerTextField ->
                                        Row(
                                            Modifier.fillMaxSize().padding(start = 10.dp, end = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(Modifier.weight(1f)) { innerTextField() }
                                            Text("px", color = XingtuV4FixedDark.subText.copy(alpha = .55f), fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    val sliderValue = (values[activeIndex].toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
                    AppStyledSlider(
                        value = sliderValue,
                        onValueChange = { applyValue(activeIndex, it.toInt().toString()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        surfaceColor = XingtuV4FixedDark.field
                    )
                    Text("段落对齐", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                    var paragraphAlignment by rememberSaveable { mutableStateOf("justifyLeft") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("左对齐" to "justifyLeft", "居中" to "justifyCenter", "右对齐" to "justifyRight", "两端对齐" to "justifyFull").forEachIndexed { index, (label, command) ->
                            val selected = paragraphAlignment == command
                            val contentColor = if (selected) XingtuV4FixedDark.text else XingtuV4FixedDark.subText
                            Column(
                                Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) XingtuV4FixedDark.subText.copy(alpha = .25f) else XingtuV4FixedDark.field)
                                    .clickable { paragraphAlignment = command; onCommand(command, null) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
                                    val lengths = if (index == 3) listOf(16f, 16f, 16f, 10f) else listOf(16f, 11f, 16f, 8f)
                                    val scale = size.width / 24f
                                    lengths.forEachIndexed { lineIndex, length ->
                                        val start = when (index) {
                                            1 -> (24f - length) / 2f
                                            2 -> 20f - length
                                            else -> 4f
                                        }
                                        val y = (5.25f + lineIndex * 4.5f) * scale
                                        drawLine(contentColor, androidx.compose.ui.geometry.Offset(start * scale, y), androidx.compose.ui.geometry.Offset((start + length) * scale, y), strokeWidth = 1.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(label, color = contentColor, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                    Text("段落间距", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                    XingtuV4Parameter("行间距", lineSpacing, 1f..3f, "x", step = 0.1f) { lineSpacing = it; onCss("line-height", it.toString()) }
                    XingtuV4Parameter("字间距", letterSpacing, -2f..12f, "px", step = 0.1f) { letterSpacing = it; onCss("letter-spacing", "${it}px") }
                    FlowRowCompat {
                        listOf("首行缩进" to "2em", "取消缩进" to "0", "段前12" to "12px", "段前24" to "24px", "段后12" to "12px", "段后24" to "24px").forEach { (label, value) ->
                            TextButton(onClick = {
                                when {
                                    label.startsWith("首行") || label.startsWith("取消") -> onCss("text-indent", value)
                                    label.startsWith("段前") -> onCss("margin-top", value)
                                    else -> onCss("margin-bottom", value)
                                }
                            }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text(label, color = XingtuV4FixedDark.text, fontSize = 10.sp) }
                        }
                    }
                }
                "透明度" -> {
                    XingtuV4Parameter("透明度", textOpacity, 0f..100f, "%") { textOpacity = it; onCss("opacity", (it / 100f).toString()) }
                }
            }
        }
        XingtuV4CategoryActionDock(
            tabs = listOf("字体", "字形", "样式", "排版", "透明度"),
            selectedTab = tab,
            onTab = onTab,
            onClose = onClose,
            onConfirm = onConfirm,
            accent = AppColors.Theme,
            muted = XingtuV4FixedDark.subText,
            iconlessTabs = setOf("字体", "字形", "样式", "排版", "透明度")
        )
    }
    if (showColorEditor) {
        AlertDialog(
            onDismissRequest = { showColorEditor = false },
            title = { Text(when (styleTab) { "描边" -> "自定义描边颜色"; "阴影" -> "自定义阴影颜色"; "发光" -> "自定义发光颜色"; "背景" -> "自定义背景颜色"; else -> "自定义文字颜色" }) },
            text = {
                OutlinedTextField(
                    value = customColor,
                    onValueChange = { customColor = it },
                    singleLine = true,
                    label = { Text("HEX 颜色值") },
                    placeholder = { Text("#RRGGBB") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val normalized = if (customColor.startsWith("#")) customColor else "#$customColor"
                    val valid = runCatching { android.graphics.Color.parseColor(normalized) }.isSuccess
                    if (valid) { applyStyleColor(normalized); showColorEditor = false }
                }) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { showColorEditor = false }) { Text("取消") } }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content
    )
}
