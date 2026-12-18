package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    showStepButtons: Boolean = false,
    step: Float = 1f,
    onValue: (Float) -> Unit
) {
    val display = (if (value % 1f == 0f) value.toInt().toString() else String.format(Locale.ROOT, "%.1f", value)) + suffix
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(label, color = AppColors.MyDim, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(58.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValue,
            valueRange = range,
            modifier = Modifier.weight(1f).height(32.dp),
            colors = SliderDefaults.colors(
                thumbColor = AppColors.MyText,
                activeTrackColor = Color(0xFF80B5FF),
                inactiveTrackColor = AppColors.MyLine
            )
        )
        if (showStepButtons) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.Field).clickable { onValue((value-step).coerceAtLeast(range.start)) }, contentAlignment = Alignment.Center) {
                Text("−", color = AppColors.MyText, fontSize = 17.sp)
            }
        }
        Box(
            Modifier.width(if (showStepButtons) 42.dp else 34.dp).height(28.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.Field),
            contentAlignment = Alignment.Center
        ) { Text(display, color = AppColors.MyText, fontSize = 11.sp, maxLines = 1) }
        if (showStepButtons) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.Field).clickable { onValue((value+step).coerceAtMost(range.endInclusive)) }, contentAlignment = Alignment.Center) {
                Text("+", color = AppColors.MyText, fontSize = 17.sp)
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
                        if (selected.equals(value, true)) AppColors.MyText else AppColors.MyHint, CircleShape)
                    .clickable { onSelect(value) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun XingtuV4TextEditorPanel(
    tab: String,
    onCommand: (String, String?) -> Unit,
    onCss: (String, String) -> Unit,
    onTab: (String) -> Unit = {},
    onClose: () -> Unit = {},
    onConfirm: () -> Unit = {}
) {
    var styleTab by rememberSaveable { mutableStateOf("文本") }
    var selectedColor by rememberSaveable { mutableStateOf("#222222") }
    var selectedFont by rememberSaveable { mutableStateOf("系统默认") }
    var fontSize by rememberSaveable { mutableFloatStateOf(18f) }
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
    fun applyStyleColor(color: String) {
        selectedColor = color
        when (styleTab) {
            "描边" -> {
                onCss("-webkit-text-stroke-color", rgba(color, outlineOpacity))
                if (outlineMode == "多层") onCss("text-shadow", "1px 0 ${rgba(color, outlineOpacity)},-1px 0 ${rgba(color, outlineOpacity)},0 1px ${rgba(color, outlineOpacity)},0 -1px ${rgba(color, outlineOpacity)}")
            }
            "阴影" -> {
                val r = Math.toRadians(shadowAngle.toDouble())
                onCss("text-shadow", "${kotlin.math.cos(r) * shadowDistance}px ${kotlin.math.sin(r) * shadowDistance}px ${shadowBlur}px ${rgba(color, shadowOpacity)}")
            }
            "发光" -> onCss("text-shadow", "0 0 ${glowWidth}px ${rgba(color, glowOpacity)}")
            "背景" -> onCss("background-color", rgba(color, backgroundOpacity))
            else -> onCss("color", color)
        }
    }

    Column(
        Modifier.fillMaxWidth().fillMaxHeight().background(AppColors.MyCard).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (tab == "样式") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).height(30.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("文本", "描边", "阴影", "发光", "背景").forEach { item ->
                    val active = styleTab == item
                    Column(Modifier.clickable { styleTab = item }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        XingtuV4DockIcon(when(item) { "文本" -> "文字"; "描边" -> "边框"; "阴影" -> "阴影"; "发光" -> "装饰"; else -> "背景" }, if (active) Color(0xFF80B5FF) else AppColors.MyDim, Modifier.size(17.dp))
                        Text(item, color = if (active) AppColors.MyText else AppColors.MyDim, fontSize = 10.sp)
                        Box(Modifier.padding(top = 1.dp).width(20.dp).height(2.dp).background(if (active) Color(0xFF4A91FF) else Color.Transparent))
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (tab) {
                "字体" -> {
                    Text("选择字体", color = AppColors.MyDim, fontSize = 11.sp)
                    val fonts = listOf("系统默认", "微软雅黑", "苹方", "思源黑体", "宋体", "楷体", "仿宋", "黑体", "圆体", "衬线", "无衬线", "等宽")
                    FlowRowCompat {
                        fonts.forEach { font ->
                            Box(
                                Modifier.widthIn(min = 78.dp).weight(1f).height(36.dp)
                                    .clip(RoundedCornerShape(7.dp)).background(AppColors.Field)
                                    .then(if (selectedFont == font) Modifier.border(1.5.dp, Color(0xFF3987F7), RoundedCornerShape(7.dp)) else Modifier)
                                    .clickable {
                                        selectedFont = font
                                        val cssFont = when (font) {
                                            "宋体" -> "SimSun, serif"
                                            "楷体" -> "KaiTi, serif"
                                            "黑体", "微软雅黑" -> "Microsoft YaHei, sans-serif"
                                            "仿宋" -> "FangSong, serif"
                                            "苹方" -> "PingFang SC, sans-serif"
                                            "思源黑体" -> "Noto Sans CJK SC, sans-serif"
                                            "圆体" -> "sans-serif-rounded"
                                            "等宽" -> "monospace"
                                            "衬线" -> "serif"
                                            "无衬线" -> "sans-serif"
                                            else -> "sans-serif"
                                        }
                                        onCommand("fontName", cssFont)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(font, color = if (selectedFont == font) Color(0xFF80B5FF) else AppColors.MyText, fontSize = 11.sp)
                            }
                        }
                    }
                    XingtuV4Parameter("字号", fontSize, 8f..136f, "", showStepButtons = true) { fontSize = it; onCss("font-size", "${it.toInt()}px") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("粗体" to ("B" to "bold"), "斜体" to ("I" to "italic"), "下划线" to ("U" to "underline"), "删除线" to ("S" to "strikeThrough")).forEach { (label, pair) ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(AppColors.Field).clickable { onCommand(pair.second, null) }.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(pair.first, color = AppColors.MyText, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                Text(label, color = AppColors.MyDim, fontSize = 10.sp)
                            }
                        }
                    }
                }
                "样式" -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            selectedColor = "#222222"
                            if (styleTab == "文本") { onCss("color", "#222222"); onCss("background-image", "none"); onCss("-webkit-background-clip", "initial") }
                            else applyStyleColor("#222222")
                        }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("恢复默认", color = AppColors.MyText, fontSize = 10.sp) }
                        TextButton(onClick = { customColor = selectedColor; showColorEditor = true }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("自定义色", color = AppColors.MyText, fontSize = 10.sp) }
                        TextButton(onClick = {
                            onCss("background-image", "linear-gradient(90deg,#F04438,#F5C542,#159765,#3978B7,#8B5CF6)")
                            onCss("-webkit-background-clip", "text")
                            onCss("color", "transparent")
                        }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("渐变文字", color = AppColors.MyText, fontSize = 10.sp) }
                    }
                    XingtuV4ColorPalette(selectedColor) { applyStyleColor(it) }
                    when (styleTab) {
                        "文本" -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("粗体" to ("B" to "bold"), "斜体" to ("I" to "italic"), "下划线" to ("U" to "underline"), "删除线" to ("S" to "strikeThrough")).forEach { (label, pair) ->
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(AppColors.Field).clickable { onCommand(pair.second, null) }.padding(vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(pair.first, color = AppColors.MyText, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                        Text(label, color = AppColors.MyDim, fontSize = 10.sp)
                                    }
                                }
                            }
                            XingtuV4Parameter("字号", fontSize, 8f..72f, "px") { fontSize = it; onCss("font-size", "${it.toInt()}px") }
                            XingtuV4Parameter("文字透明度", textOpacity, 0f..100f, "%") { textOpacity = it; onCss("color", rgba(selectedColor, it)) }
                        }
                        "描边" -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                listOf("单层", "多层").forEach { mode ->
                                    TextButton(onClick = { outlineMode = mode; applyStyleColor(selectedColor) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text(mode, color = if (outlineMode == mode) Color(0xFF80B5FF) else AppColors.MyText, fontSize = 10.sp)
                                    }
                                }
                            }
                            XingtuV4Parameter("描边粗细", outlineWidth, 0f..12f, "px") {
                                outlineWidth = it
                                onCss("-webkit-text-stroke-width", "${it}px")
                                if (outlineMode == "多层") onCss("text-shadow", "${it}px 0 ${rgba(selectedColor, outlineOpacity)},-${it}px 0 ${rgba(selectedColor, outlineOpacity)},0 ${it}px ${rgba(selectedColor, outlineOpacity)},0 -${it}px ${rgba(selectedColor, outlineOpacity)}")
                            }
                            XingtuV4Parameter("描边透明度", outlineOpacity, 0f..100f, "%") { outlineOpacity = it; applyStyleColor(selectedColor) }
                        }
                        "阴影" -> {
                            XingtuV4Parameter("模糊", shadowBlur, 0f..30f, "px") { shadowBlur = it; applyStyleColor(selectedColor) }
                            XingtuV4Parameter("距离", shadowDistance, 0f..30f, "px") { shadowDistance = it; applyStyleColor(selectedColor) }
                            XingtuV4Parameter("角度", shadowAngle, 0f..360f, "°") { shadowAngle = it; applyStyleColor(selectedColor) }
                            XingtuV4Parameter("透明度", shadowOpacity, 0f..100f, "%") { shadowOpacity = it; applyStyleColor(selectedColor) }
                        }
                        "发光" -> {
                            XingtuV4Parameter("发光范围", glowWidth, 0f..30f, "px") { glowWidth = it; applyStyleColor(selectedColor) }
                            XingtuV4Parameter("透明度", glowOpacity, 0f..100f, "%") { glowOpacity = it; applyStyleColor(selectedColor) }
                        }
                        "背景" -> {
                            XingtuV4Parameter("背景透明度", backgroundOpacity, 0f..100f, "%") { backgroundOpacity = it; applyStyleColor(selectedColor) }
                            XingtuV4Parameter("圆角", backgroundRadius, 0f..40f, "px") { backgroundRadius = it; onCss("border-radius", "${it}px") }
                        }
                    }
                }
                "排版" -> {
                    Text("段落对齐", color = AppColors.MyDim, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("左对齐" to ("≡" to "justifyLeft"), "居中" to ("☰" to "justifyCenter"), "右对齐" to ("≡" to "justifyRight"), "两端对齐" to ("☷" to "justifyFull")).forEach { (label, pair) ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(AppColors.Field).clickable { onCommand(pair.second, null) }.padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(pair.first, color = AppColors.MyText, fontSize = 19.sp)
                                Text(label, color = AppColors.MyDim, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                    Text("段落间距", color = AppColors.MyDim, fontSize = 11.sp)
                    XingtuV4Parameter("行间距", lineSpacing, 1f..3f, "x") { lineSpacing = it; onCss("line-height", it.toString()) }
                    XingtuV4Parameter("字间距", letterSpacing, -2f..12f, "px") { letterSpacing = it; onCss("letter-spacing", "${it}px") }
                    FlowRowCompat {
                        listOf("首行缩进" to "2em", "取消缩进" to "0", "段前12" to "12px", "段前24" to "24px", "段后12" to "12px", "段后24" to "24px").forEach { (label, value) ->
                            TextButton(onClick = {
                                when {
                                    label.startsWith("首行") || label.startsWith("取消") -> onCss("text-indent", value)
                                    label.startsWith("段前") -> onCss("margin-top", value)
                                    else -> onCss("margin-bottom", value)
                                }
                            }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text(label, color = AppColors.MyText, fontSize = 10.sp) }
                        }
                    }
                }
                "透明度" -> {
                    Text("文字整体透明度", color = AppColors.MyDim, fontSize = 11.sp)
                    XingtuV4Parameter("透明度", textOpacity, 0f..100f, "%") { textOpacity = it; onCss("opacity", (it / 100f).toString()) }
                    Text("此项会直接调整当前选中文字对象的整体透明度。", color = AppColors.MyDim, fontSize = 10.sp)
                }
            }
        }
        val tabScrollState = rememberScrollState()
        Row(
            Modifier.fillMaxWidth().height(46.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                XingtuV4DockIcon("关闭", AppColors.MyDim, Modifier.size(20.dp))
            }
            val categories = listOf("字体", "样式", "排版", "透明度")
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val minTabsWidth = (categories.size * 50 + (categories.size - 1) * 14).dp
                val needsScroll = minTabsWidth > maxWidth
                Row(
                    Modifier.then(if (needsScroll) Modifier.fillMaxHeight().horizontalScroll(tabScrollState) else Modifier.fillMaxWidth().fillMaxHeight()),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    categories.forEach { item ->
                        val active = tab == item
                        Column(
                            Modifier.widthIn(min = 50.dp).fillMaxHeight().clickable { onTab(item) }.padding(horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(item, color = if (active) AppColors.Theme else AppColors.MyDim, fontSize = 13.sp, maxLines = 1, softWrap = false, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                            Box(Modifier.padding(top = 3.dp).width(18.dp).height(2.dp).clip(CircleShape).background(if (active) AppColors.Theme else Color.Transparent))
                        }
                    }
                }
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center
            ) {
                XingtuV4DockIcon("确认", Color(0xFF80B5FF), Modifier.size(20.dp))
            }
        }
    }
    if (showColorEditor) {
        AlertDialog(
            onDismissRequest = { showColorEditor = false },
            title = { Text("自定义文字颜色") },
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
