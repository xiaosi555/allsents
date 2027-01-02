package com.shiwanju.app.xingtu.overlay

import com.shiwanju.app.xingtu.overlay.ui.PanelSectionTitle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.press
import com.shiwanju.app.xingtu.overlay.ui.sym
import com.shiwanju.app.xingtu.overlay.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TextTab(val title: String, val symbol: String) {
    PRESET("花字", "sparkles"), FONT("字体", "textformat"), COLOR("颜色", "paintpalette"),
    STROKE("描边", "pencil.tip"), SHADOW("阴影", "shadow"), BOX("背景", "square"),
    GLOW("发光", "sun.max"), LAYOUT("排版", "text.alignleft"),
}

/** 出错时的红字。 */
internal val problemColor = Color(1f, 0.45f, 0.4f)

/** 文字样式面板；进入文字工具时自动创建图层，所有设置作用于当前选中的文字。 */
@Composable
fun TextPanel(s: XingtuOverlaySession, allowAddText: Boolean = false) {
    var tab by remember { mutableStateOf(TextTab.PRESET) }
    var fontCategory by remember { mutableStateOf(FontCategory.COMMON) }
    val context = LocalContext.current
    LaunchedEffect(context) { FontStore.init(context) }
    val scope = rememberCoroutineScope()
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val font = withContext(Dispatchers.IO) { FontStore.importFonts(context, uris) }
            if (font != null) {
                fontCategory = FontCategory.MINE
                s.change { it.copy(fontID = font.id) }
            }
        }
    }
    val selected = s.selected?.takeIf { !it.isSticker }
    var editingId by remember(s) { mutableStateOf<String?>(null) }
    var editingText by remember(s) { mutableStateOf("") }
    val editFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(s.textEditRequestId) {
        val id = s.textEditRequestId
        if (id != null) {
            editingId = id
            editingText = s.items.firstOrNull { it.id == id }?.text.orEmpty()
            s.consumeTextEditRequest()
        }
    }
    LaunchedEffect(editingId) {
        if (editingId != null) {
            delay(120)
            editFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    if (editingId != null) {
        val finishEditing: () -> Unit = {
            val targetId = editingId
            if (targetId != null) {
                s.finishTextEditing(targetId, editingText)
            }
            editingId = null
            keyboardController?.hide()
            Unit
        }
        Dialog(
            onDismissRequest = finishEditing,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = finishEditing,
                    ),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            "完成",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Theme.accent,
                            modifier = Modifier.clickable(onClick = finishEditing).padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                    TextField(
                        value = editingText,
                        onValueChange = { editingText = it },
                        placeholder = {
                            Text(
                                "一句两句拾万句",
                                fontSize = 22.sp,
                                color = Theme.dim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.End,
                        ),
                        maxLines = 8,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Theme.accent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth()
                            .focusRequester(editFocusRequester),
                    )
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (allowAddText) {
            Text(
                "＋ 新增文字",
                color = Theme.accent,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().clickable { s.addText("一句两句拾万句") }.padding(vertical = 6.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (item in TextTab.entries) {
                        val on = tab == item
                        Column(
                            Modifier.height(44.dp).widthIn(min = 44.dp).clickable { tab = item }.padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                item.title,
                                fontSize = 12.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (on) Theme.text else Theme.dim,
                                maxLines = 1,
                            )
                            Box(Modifier.size(16.dp, 2.dp).clip(CircleShape).background(if (on) Theme.text else Color.Transparent))
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth()) {
            if (selected != null) {
                Content(s, tab, selected, fontCategory, { fontCategory = it }) {
                    importer.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/vnd.ms-opentype", "application/octet-stream"))
                }
            }
        }
    }
}

@Composable
private fun Content(
    s: XingtuOverlaySession, tab: TextTab, item: OverlayItem,
    category: FontCategory, onCategory: (FontCategory) -> Unit, onImport: () -> Unit,
) {
    val pad = Modifier
    when (tab) {
        TextTab.PRESET -> Presets(s, item)
        TextTab.FONT -> FontPicker(s, item, category, onCategory, onImport)
        TextTab.COLOR -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(item.color, historySession = s) { c -> if (c != null) s.change { it.copy(color = c) } }
            MiniSlider("不透明度", item.opacity, 0.1f..1f, pad, labelWidth = 56.dp, historySession = s) { v -> s.change { it.copy(opacity = v) } }
        }
        TextTab.STROKE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(if (item.strokeOn) item.strokeColor else null, allowsNone = true, historySession = s) { c ->
                s.change { if (c != null) it.copy(strokeOn = true, strokeColor = c) else it.copy(strokeOn = false) }
            }
            MiniSlider("粗细", item.strokeWidth, 0.05f..1f, pad, editableValue = true, historySession = s) { v -> s.change { it.copy(strokeOn = true, strokeWidth = v) } }
        }
        TextTab.SHADOW -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(if (item.shadowOn) item.shadowColor else null, allowsNone = true, historySession = s) { c ->
                s.change { if (c != null) it.copy(shadowOn = true, shadowColor = c) else it.copy(shadowOn = false) }
            }
            MiniSlider("虚实", item.shadowBlur, 0f..1f, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowBlur = v) } }
            MiniSlider("距离", item.shadowDistance, 0f..1f, editableValue = true, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowDistance = v) } }
            MiniSlider("角度", item.shadowAngle, 0f..360f, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowAngle = v) } }
            MiniSlider("浓度", item.shadowOpacity, 0.1f..1f, historySession = s) { v -> s.change { it.copy(shadowOn = true, shadowOpacity = v) } }
        }
        TextTab.BOX -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(if (item.boxOn) item.boxColor else null, allowsNone = true, historySession = s) { c ->
                s.change { if (c != null) it.copy(boxOn = true, boxColor = c) else it.copy(boxOn = false) }
            }
            EdgeRow {
                for (shape in OverlayShape.entries) {
                    val on = item.boxOn && item.boxShape == shape
                    Box(
                        Modifier.size(54.dp, 44.dp).tap { s.change { it.copy(boxOn = true, boxShape = shape) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        OverlayThumb("shape-${shape.name}", 54.dp, 36.dp, selected = on, fontSize = 15f) {
                            OverlayItem(text = "字", color = OverlayColor.black, boxOn = true, boxColor = OverlayColor.white, boxShape = shape)
                        }
                    }
                }
            }
            MiniSlider("浓度", item.boxOpacity, 0.1f..1f, historySession = s) { v -> s.change { it.copy(boxOn = true, boxOpacity = v) } }
            MiniSlider("留白", item.boxPadding, 0f..1f, editableValue = true, historySession = s) { v -> s.change { it.copy(boxOn = true, boxPadding = v) } }
        }
        TextTab.GLOW -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayColorRow(if (item.glowOn) item.glowColor else null, allowsNone = true, historySession = s) { c ->
                s.change { if (c != null) it.copy(glowOn = true, glowColor = c) else it.copy(glowOn = false) }
            }
            MiniSlider("大小", item.glowSize, 0f..1f, editableValue = true, historySession = s) { v -> s.change { it.copy(glowOn = true, glowSize = v) } }
            MiniSlider("强度", item.glowStrength, 0f..1f, historySession = s) { v -> s.change { it.copy(glowOn = true, glowStrength = v) } }
        }
        TextTab.LAYOUT -> Column(pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextToggle("竖排", item.vertical) {
                    s.change {
                        // 框拉过的长度横竖不通用，换方向就重来；竖排一列太长的，先按一列 8 个字排。
                        val v = !it.vertical
                        val longest = it.text.split("\n").maxOfOrNull { l -> l.length } ?: 0
                        it.copy(vertical = v, wrap = if (v && longest > 10) 8.3f else 0f)
                    }
                }
                Box(Modifier.size(1.dp, 20.dp).background(Theme.chip))
                for (a in OverlayAlign.entries) Toggle(a.symbol, item.align == a) { s.change { it.copy(align = a) } }
                Box(Modifier.size(1.dp, 20.dp).background(Theme.chip))
                Toggle("bold", item.bold) { s.change { it.copy(bold = !it.bold) } }
                Toggle("italic", item.italic) { s.change { it.copy(italic = !it.italic) } }
            }
            MiniSlider("字距", item.letterSpacing, -0.05f..0.8f, historySession = s) { v ->
                s.change { it.copy(letterSpacing = if (abs(v) < 0.02f) 0f else v) }
            }
            MiniSlider("行距", item.lineSpacing, -0.2f..1f, historySession = s) { v ->
                s.change { it.copy(lineSpacing = if (abs(v) < 0.03f) 0f else v) }
            }
            MiniSlider("大小", item.scale, 0.3f..5f, editableValue = true, historySession = s) { v -> s.change { it.copy(scale = v) } }
        }
    }
}

/** 和 Toggle 一样大的开关，但写字（"竖排"用图标说不清）。 */
@Composable
private fun TextToggle(title: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(50.dp, 44.dp).clip(RoundedCornerShape(8.dp))
            .background(Theme.chip)
            .border(1.dp, if (on) Theme.dim.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(8.dp))
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Theme.accent else Theme.text, maxLines = 1) }
}

@Composable
private fun Toggle(symbol: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
            .background(Theme.chip)
            .border(1.dp, if (on) Theme.dim.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(8.dp))
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(sym(symbol), null, tint = if (on) Theme.accent else Theme.text, modifier = Modifier.size(20.dp)) }
}

// MARK: 花字

@Composable
private fun Presets(s: XingtuOverlaySession, item: OverlayItem) {
    EdgeRow(spacing = 8.dp, verticalAlignment = Alignment.Top) {
        for (preset in OverlayPreset.all) {
            Column(
                Modifier.press { s.change { preset.applied(it) } },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OverlayThumb("preset-${preset.id}-${item.fontID}-${item.bold}-${item.italic}", 72.dp, 60.dp) {
                    preset.applied(OverlayItem(text = "字", fontID = item.fontID, bold = item.bold, italic = item.italic))
                }
                Text(preset.title, fontSize = 12.sp, color = Theme.text, maxLines = 1)
            }
        }
    }
}

// MARK: 字体

@Composable
private fun FontPicker(s: XingtuOverlaySession, item: OverlayItem, category: FontCategory, onCategory: (FontCategory) -> Unit, onImport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (c in FontCategory.entries) {
                val on = category == c
                Column(
                    Modifier.height(44.dp).widthIn(min = 44.dp).tap { onCategory(c) }.padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        c.title, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Theme.text else Theme.dim, maxLines = 1,
                    )
                    Box(Modifier.size(16.dp, 2.dp).clip(CircleShape).background(if (on) Theme.text else Color.Transparent))
                }
            }
        }
        EdgeRow(spacing = 8.dp) {
            if (category == FontCategory.MINE) {
                Box(Modifier.height(68.dp), contentAlignment = Alignment.Center) {
                    Chip("导入字体", false, symbol = "square.and.arrow.down", onClick = onImport)
                }
            }
            for (choice in FontStore.fonts(category)) FontChip(s, choice, item)
        }
        // 只在出错时显示一行原因（导入失败、下载失败）
        FontStore.note?.let {
            Text(it, fontSize = 11.sp, color = problemColor, maxLines = 2, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FontChip(s: XingtuOverlaySession, choice: FontChoice, item: OverlayItem) {
    val on = item.fontID == choice.id
    val ready = FontStore.isReady(choice)
    val progress = FontStore.progress(choice)
    var menu by remember { mutableStateOf(false) }
    val family = remember(choice.id, ready) {
        if (ready) FontFamily(androidx.compose.ui.text.font.Typeface(OverlayFonts.resolve(choice.id).typeface)) else null
    }
    Box {
        Column(
            Modifier.width(84.dp).height(68.dp).clip(RoundedCornerShape(8.dp))
                .background(Theme.chip)
                .border(1.dp, if (on) Theme.text.copy(alpha = 0.7f) else Theme.dim.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onLongClick = { if (choice.kind == FontChoice.Kind.CUSTOM) menu = true },
                    onClick = { pick(s, choice) },
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("拾万句 Aa", fontSize = 16.sp, fontFamily = family, color = if (on) Theme.accent else Theme.text, maxLines = 1)
                if (progress != null) {
                    Text(
                        "${(progress * 100).roundToInt()}%",
                        fontSize = 9.sp,
                        color = if (on) Theme.accent else Theme.dim,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                } else if (!ready) {
                    Icon(sym("arrow.down.circle"), null, tint = if (on) Theme.accent else Theme.dim, modifier = Modifier.size(12.dp).align(Alignment.TopEnd))
                }
            }
            Text(choice.title, fontSize = 10.sp, color = if (on) Theme.accent else Theme.text, maxLines = 1)
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = Theme.panel) {
            DropdownMenuItem(text = { Text("删除这款字体", color = Theme.red) }, onClick = { menu = false; FontStore.delete(choice) })
        }
    }
}

private fun pick(s: XingtuOverlaySession, choice: FontChoice) {
    FontStore.note = null
    if (FontStore.isReady(choice)) {
        s.change { it.copy(fontID = choice.id) }
        return
    }
    val target = s.selectedId
    FontStore.download(choice) { ok ->
        // 下载期间如果换了别的文字，就不动它了
        if (ok && target != null && s.selectedId == target) s.update(target) { it.copy(fontID = choice.id) }
    }
}
