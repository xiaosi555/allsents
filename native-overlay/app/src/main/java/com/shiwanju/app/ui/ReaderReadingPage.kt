package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class ReaderBookmark(val title: String, val position: Int, val createdAt: Long)
private data class ReaderHighlight(val lineIndex: Int, val text: String, val createdAt: Long)

private fun loadReaderHighlights(prefs: android.content.SharedPreferences, bookKey: String): List<ReaderHighlight> {
    val raw = prefs.getString("highlights:$bookKey", "[]") ?: "[]"
    return runCatching {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReaderHighlight(item.optInt("lineIndex", -1), item.optString("text"), item.optLong("createdAt"))
        }.filter { it.lineIndex >= 0 }
    }.getOrDefault(emptyList())
}

private fun saveReaderHighlights(prefs: android.content.SharedPreferences, bookKey: String, highlights: List<ReaderHighlight>) {
    val array = org.json.JSONArray()
    highlights.forEach { item ->
        array.put(org.json.JSONObject().put("lineIndex", item.lineIndex).put("text", item.text).put("createdAt", item.createdAt))
    }
    prefs.edit().putString("highlights:$bookKey", array.toString()).apply()
}

private fun loadReaderBookmarks(prefs: android.content.SharedPreferences, bookKey: String): List<ReaderBookmark> {
    val raw = prefs.getString("bookmarks:$bookKey", "[]") ?: "[]"
    return runCatching {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReaderBookmark(item.optString("title", "阅读位置"), item.optInt("position", 0), item.optLong("createdAt"))
        }
    }.getOrDefault(emptyList())
}

private fun saveReaderBookmarks(prefs: android.content.SharedPreferences, bookKey: String, bookmarks: List<ReaderBookmark>) {
    val array = org.json.JSONArray()
    bookmarks.forEach { item ->
        array.put(org.json.JSONObject().put("title", item.title).put("position", item.position).put("createdAt", item.createdAt))
    }
    prefs.edit().putString("bookmarks:$bookKey", array.toString()).apply()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReaderReadingPage(
    onBack: () -> Unit,
    bookTitle: String = "阅读示例",
    bookContent: String = "请选择书库中的本地 Markdown 或 TXT 文件开始阅读。",
    bookKey: String = "reader-demo"
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader_positions_v1", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val lines = remember(bookContent) { bookContent.lines() }
    val scrollState = rememberScrollState()
    val headingOffsets = remember(bookKey) { mutableStateMapOf<Int, Int>() }
    val lineOffsets = remember(bookKey) { mutableStateMapOf<Int, Int>() }

    var panel by remember(bookKey) { mutableStateOf("none") }
    var settingTab by remember(bookKey) { mutableStateOf("主题") }
    var showChrome by remember(bookKey) { mutableStateOf(true) }
    var theme by remember(bookKey) { mutableStateOf(prefs.getString("theme:$bookKey", "浅色") ?: "浅色") }
    var fontSize by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("font:$bookKey", 18f)) }
    var lineSpacing by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("spacing:$bookKey", 1.65f)) }
    var scrollMode by remember(bookKey) { mutableStateOf(prefs.getString("mode:$bookKey", "滚动") ?: "滚动") }
    var fontFamilyName by remember(bookKey) { mutableStateOf(prefs.getString("family:$bookKey", "默认") ?: "默认") }
    var pageMargin by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("margin:$bookKey", 24f)) }
    var textAlignName by remember(bookKey) { mutableStateOf(prefs.getString("align:$bookKey", "左对齐") ?: "左对齐") }
    var isBold by remember(bookKey) { mutableStateOf(prefs.getBoolean("bold:$bookKey", false)) }
    var isItalic by remember(bookKey) { mutableStateOf(prefs.getBoolean("italic:$bookKey", false)) }
    var isIndent by remember(bookKey) { mutableStateOf(prefs.getBoolean("indent:$bookKey", false)) }
    var isUnderline by remember(bookKey) { mutableStateOf(prefs.getBoolean("underline:$bookKey", false)) }
    var bookmarks by remember(bookKey) { mutableStateOf(loadReaderBookmarks(prefs, bookKey)) }
    var highlights by remember(bookKey) { mutableStateOf(loadReaderHighlights(prefs, bookKey)) }
    var searchQuery by remember(bookKey) { mutableStateOf("") }
    var pendingProgress by remember(bookKey) { mutableFloatStateOf(0f) }

    val fontFamily = when (fontFamilyName) {
        "宋体" -> FontFamily.Serif
        "等宽" -> FontFamily.Monospace
        "无衬线" -> FontFamily.SansSerif
        else -> FontFamily.Default
    }
    val dark = theme == "夜间" || theme == "深灰"
    val pageBg = when (theme) {
        "护眼" -> Color(0xFFE8E6D5)
        "羊皮纸" -> Color(0xFFF2E7D0)
        "深灰" -> Color(0xFF303238)
        "夜间" -> Color(0xFF17191D)
        else -> Color(0xFFFAFAF8)
    }
    val pageText = if (dark) Color(0xFFE6E6E6) else Color(0xFF292A2D)
    val mutedText = pageText.copy(alpha = .58f)
    val progress = if (scrollState.maxValue > 0) (scrollState.value * 100f / scrollState.maxValue).toInt().coerceIn(0, 100) else 0
    val headings = remember(bookContent) {
        lines.mapIndexedNotNull { index, line ->
            val trimmed = line.trim()
            val level = trimmed.takeWhile { it == '#' }.length
            if (level in 1..6 && trimmed.length > level) index to trimmed.drop(level).trim() else null
        }
    }
    val matches = remember(bookContent, searchQuery) {
        if (searchQuery.isBlank()) emptyList() else lines.mapIndexedNotNull { index, line ->
            if (line.contains(searchQuery.trim(), ignoreCase = true)) index to line.trim() else null
        }
    }

    var restored by remember(bookKey) { mutableStateOf(false) }
    LaunchedEffect(bookKey, scrollState.maxValue) {
        if (!restored && (scrollState.maxValue > 0 || prefs.getInt(bookKey, 0) == 0)) {
            scrollState.scrollTo(prefs.getInt(bookKey, 0).coerceIn(0, scrollState.maxValue))
            restored = true
        }
    }
    LaunchedEffect(bookKey, restored) {
        if (restored) snapshotFlow { scrollState.value }.distinctUntilChanged().collect {
            prefs.edit().putInt(bookKey, it).apply()
        }
    }
    LaunchedEffect(bookKey, theme, fontSize, lineSpacing, scrollMode, fontFamilyName, pageMargin, textAlignName, isBold, isItalic, isIndent, isUnderline) {
        prefs.edit()
            .putString("theme:$bookKey", theme).putFloat("font:$bookKey", fontSize)
            .putFloat("spacing:$bookKey", lineSpacing).putString("mode:$bookKey", scrollMode)
            .putString("family:$bookKey", fontFamilyName).putFloat("margin:$bookKey", pageMargin)
            .putString("align:$bookKey", textAlignName).putBoolean("bold:$bookKey", isBold)
            .putBoolean("italic:$bookKey", isItalic).putBoolean("indent:$bookKey", isIndent)
            .putBoolean("underline:$bookKey", isUnderline).apply()
    }
    BackHandler { if (panel != "none") panel = "none" else onBack() }

    fun addBookmark() {
        val current = scrollState.value
        val heading = headingOffsets.entries.filter { it.value <= current }.maxByOrNull { it.value }?.key
        val title = if (heading != null) lines.getOrNull(heading)?.trim()?.trimStart('#')?.trim().orEmpty().ifBlank { "阅读位置" } else "阅读进度 " + progress + "%"
        if (bookmarks.none { kotlin.math.abs(it.position - current) < 24 }) {
            bookmarks = (bookmarks + ReaderBookmark(title, current, System.currentTimeMillis())).sortedBy { it.position }
            saveReaderBookmarks(prefs, bookKey, bookmarks)
        }
        panel = "书签"
    }
    fun jumpToLine(index: Int) {
        val target = (lineOffsets[index] ?: headingOffsets[index] ?: 0).coerceIn(0, scrollState.maxValue)
        panel = "none"
        scope.launch { scrollState.animateScrollTo(target) }
    }
    fun toggleHighlight(index: Int, text: String) {
        highlights = if (highlights.any { it.lineIndex == index }) {
            highlights.filterNot { it.lineIndex == index }
        } else {
            highlights + ReaderHighlight(index, text, System.currentTimeMillis())
        }
        saveReaderHighlights(prefs, bookKey, highlights)
    }

    Column(Modifier.fillMaxSize().background(pageBg).statusBarsPadding()) {
        if (showChrome) {
            Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = pageText) }
                Column(Modifier.weight(1f).padding(start = 2.dp)) {
                    Text(bookTitle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pageText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("本地阅读 · " + lines.size + " 行", fontSize = 10.sp, color = mutedText)
                }
                IconButton(onClick = { addBookmark() }) { Icon(Icons.Outlined.BookmarkAdd, "添加书签", tint = pageText) }
                IconButton(onClick = { panel = if (panel == "搜索") "none" else "搜索" }) { Icon(Icons.Outlined.Search, "搜索正文", tint = pageText) }
                IconButton(onClick = { panel = if (panel == "目录") "none" else "目录" }) { Icon(Icons.Outlined.FormatListBulleted, "目录", tint = pageText) }
                IconButton(onClick = { panel = if (panel == "设置") "none" else "设置" }) { Icon(Icons.Outlined.Tune, "阅读设置", tint = pageText) }
            }
            HorizontalDivider(color = pageText.copy(alpha = .08f))
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = pageMargin.dp, vertical = 26.dp)) {
                Text(bookTitle, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = pageText, lineHeight = 36.sp, fontFamily = fontFamily)
                Spacer(Modifier.height(25.dp))
                lines.forEachIndexed { lineIndex, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isBlank()) Spacer(Modifier.height(10.dp))
                    else {
                        val level = trimmed.takeWhile { it == '#' }.length
                        val isHeading = level in 1..6 && trimmed.length > level
                        val displayText = if (isHeading) trimmed.drop(level).trim() else trimmed
                        val alignment = when (textAlignName) {
                            "两端对齐" -> TextAlign.Justify
                            "居中" -> TextAlign.Center
                            "右对齐" -> TextAlign.End
                            else -> TextAlign.Start
                        }
                        Text(
                            displayText,
                            fontSize = if (isHeading) (fontSize + if (level == 1) 7 else 3).sp else fontSize.sp,
                            fontWeight = if (isHeading || isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                            lineHeight = (fontSize * lineSpacing).sp,
                            color = pageText, textAlign = alignment, fontFamily = fontFamily,
                            modifier = Modifier.fillMaxWidth()
                                .background(if (highlights.any { it.lineIndex == lineIndex }) Color(0xFFFFE7A3).copy(alpha = if (dark) .22f else .58f) else Color.Transparent, RoundedCornerShape(5.dp))
                                .combinedClickable(
                                    onClick = { },
                                    onLongClick = { if (!isHeading) toggleHighlight(lineIndex, displayText) }
                                )
                                .padding(start = if (isIndent && !isHeading) 18.dp else 0.dp, top = if (isHeading) 8.dp else 2.dp, bottom = if (isHeading) 8.dp else 2.dp)
                                .onGloballyPositioned { coordinates ->
                                    val y = coordinates.positionInParent().y.toInt()
                                    lineOffsets[lineIndex] = y
                                    if (isHeading) headingOffsets[lineIndex] = y
                                }
                        )
                    }
                }
                Spacer(Modifier.height(60.dp))
            }

            if (panel == "目录" || panel == "书签" || panel == "搜索" || panel == "重点") {
                Surface(
                    Modifier.align(Alignment.CenterStart).fillMaxHeight().widthIn(max = 310.dp).fillMaxWidth(.84f),
                    color = if (dark) Color(0xFF24262B) else Color(0xFFFFFEFC),
                    shadowElevation = 12.dp,
                    shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(when (panel) { "目录" -> "目录"; "书签" -> "书签"; "重点" -> "重点标记"; else -> "搜索正文" }, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭") }
                        }
                        when (panel) {
                            "目录" -> {
                                Text("章节导航", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                if (headings.isEmpty()) Text("本文档没有 Markdown 标题", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                    headings.forEach { (index, heading) ->
                                        Text(heading, Modifier.fillMaxWidth().clickable { jumpToLine(index) }
                                            .padding(start = ((lines[index].trim().takeWhile { it == '#' }.length - 1).coerceAtLeast(0) * 10).dp, top = 11.dp, bottom = 11.dp, end = 5.dp),
                                            fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                }
                            }
                            "重点" -> {
                                Text(highlights.size.toString() + " 处重点标记 · 长按正文段落可添加或取消", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                if (highlights.isEmpty()) {
                                    Text("长按正文中的段落，即可将它加入重点列表。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                        highlights.sortedBy { it.lineIndex }.forEach { mark ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f).clickable { jumpToLine(mark.lineIndex) }.padding(vertical = 10.dp)) {
                                                    Text("第 ${mark.lineIndex + 1} 段", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                                    Text(mark.text, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                                }
                                                IconButton(onClick = { toggleHighlight(mark.lineIndex, mark.text) }) {
                                                    Icon(Icons.Outlined.DeleteOutline, "取消重点标记")
                                                }
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                        }
                                    }
                                }
                            }
                            "书签" -> {
                                Text(bookmarks.size.toString() + " 个阅读位置", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                if (bookmarks.isEmpty()) Text("点击顶部书签按钮，保存当前阅读位置。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                    bookmarks.forEachIndexed { index, mark ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f).clickable {
                                                panel = "none"
                                                scope.launch { scrollState.animateScrollTo(mark.position.coerceIn(0, scrollState.maxValue)) }
                                            }.padding(vertical = 10.dp)) {
                                                Text(mark.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                val percentAtMark = if (scrollState.maxValue > 0) mark.position * 100 / scrollState.maxValue else 0
                                                val time = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(mark.createdAt))
                                                Text(percentAtMark.toString() + "% · " + time, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = {
                                                bookmarks = bookmarks.filterIndexed { i, _ -> i != index }
                                                saveReaderBookmarks(prefs, bookKey, bookmarks)
                                            }) { Icon(Icons.Outlined.DeleteOutline, "删除书签") }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                }
                            }
                            else -> {
                                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it },
                                    modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("输入关键词") },
                                    trailingIcon = { if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Outlined.Close, "清空") } })
                                Text(if (searchQuery.isBlank()) "搜索当前文档" else "找到 " + matches.size + " 处", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                    matches.forEach { (index, snippet) ->
                                        Column(Modifier.fillMaxWidth().clickable { jumpToLine(index) }.padding(vertical = 10.dp)) {
                                            Text("第 " + (index + 1) + " 行", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                            Text(snippet, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (panel == "设置") {
                Surface(
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().widthIn(max = 330.dp).fillMaxWidth(.88f),
                    color = if (dark) Color(0xFF24262B) else Color(0xFFFFFEFC),
                    shadowElevation = 12.dp,
                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("阅读设置", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭") }
                        }
                        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f), RoundedCornerShape(12.dp)).padding(3.dp)) {
                            listOf("主题", "布局", "字体", "更多").forEach { tab ->
                                Box(Modifier.weight(1f).background(if (settingTab == tab) MaterialTheme.colorScheme.surface else Color.Transparent, RoundedCornerShape(9.dp))
                                    .clickable { settingTab = tab }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(tab, fontSize = 12.sp, fontWeight = if (settingTab == tab) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
                            when (settingTab) {
                                "主题" -> {
                                    Text("阅读主题", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(9.dp))
                                    listOf("浅色", "羊皮纸", "护眼", "深灰", "夜间").chunked(3).forEach { group ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            group.forEach { item -> FilterChip(selected = theme == item, onClick = { theme = item }, label = { Text(item, fontSize = 11.sp) }) }
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text("页面预览", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Box(Modifier.fillMaxWidth().height(92.dp).padding(top = 8.dp).background(pageBg, RoundedCornerShape(12.dp)).padding(12.dp)) {
                                        Column {
                                            Text("Aa 中文阅读", color = pageText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            Text("让长篇阅读更舒适。", color = pageText.copy(alpha = .75f), fontSize = 11.sp)
                                        }
                                    }
                                }
                                "布局" -> {
                                    Text("阅读模式", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        listOf("滚动", "翻页").forEach { mode -> FilterChip(selected = scrollMode == mode, onClick = { scrollMode = mode }, label = { Text(mode) }) }
                                    }
                                    Text("页面边距  " + pageMargin.toInt() + " dp", fontSize = 12.sp, modifier = Modifier.padding(top = 13.dp))
                                    Slider(value = pageMargin, onValueChange = { pageMargin = it }, valueRange = 12f..44f)
                                    Text("行距  " + String.format("%.2f", lineSpacing), fontSize = 12.sp)
                                    Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.2f..2.4f)
                                    Text("段落排版", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                                    listOf("左对齐", "两端对齐", "居中", "右对齐").forEach { align ->
                                        Row(Modifier.fillMaxWidth().clickable { textAlignName = align }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = textAlignName == align, onClick = { textAlignName = align })
                                            Text(align, fontSize = 13.sp)
                                        }
                                    }
                                }
                                "字体" -> {
                                    Text("字体大小  " + fontSize.toInt() + " sp", fontSize = 12.sp)
                                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 13f..34f)
                                    Text("字体", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 7.dp))
                                    listOf("默认", "宋体", "无衬线", "等宽").forEach { family ->
                                        Row(Modifier.fillMaxWidth().clickable { fontFamilyName = family }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = fontFamilyName == family, onClick = { fontFamilyName = family })
                                            Text(family, fontSize = 13.sp)
                                        }
                                    }
                                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) { Text("加粗", Modifier.weight(1f), fontSize = 13.sp); Switch(checked = isBold, onCheckedChange = { isBold = it }) }
                                    Row(verticalAlignment = Alignment.CenterVertically) { Text("斜体", Modifier.weight(1f), fontSize = 13.sp); Switch(checked = isItalic, onCheckedChange = { isItalic = it }) }
                                    Row(verticalAlignment = Alignment.CenterVertically) { Text("下划线", Modifier.weight(1f), fontSize = 13.sp); Switch(checked = isUnderline, onCheckedChange = { isUnderline = it }) }
                                }
                                else -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Text("段首缩进", Modifier.weight(1f), fontSize = 13.sp); Switch(checked = isIndent, onCheckedChange = { isIndent = it }) }
                                    Text("当前文档设置会单独保存，不影响其他书籍。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                                    TextButton(onClick = {
                                        theme = "浅色"; fontSize = 18f; lineSpacing = 1.65f; scrollMode = "滚动"
                                        fontFamilyName = "默认"; pageMargin = 24f; textAlignName = "左对齐"
                                        isBold = false; isItalic = false; isIndent = false; isUnderline = false
                                    }) { Text("恢复默认阅读样式") }
                                }
                            }
                        }
                        FilledTonalButton(onClick = { panel = "none" }, modifier = Modifier.fillMaxWidth()) { Text("完成") }
                    }
                }
            }
        }

        if (showChrome) {
            HorizontalDivider(color = pageText.copy(alpha = .08f))
            Column(
                Modifier.fillMaxWidth()
                    .background(if (dark) Color(0xFF202226) else Color(0xFFF5F4F1))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { scrollState.animateScrollTo((scrollState.value - 520).coerceAtLeast(0)) } }) {
                        Icon(Icons.Outlined.ChevronLeft, "上一页", tint = pageText)
                    }
                    Column(Modifier.weight(1f)) {
                        Slider(value = pendingProgress.takeIf { it > 0f } ?: progress.toFloat(),
                            onValueChange = { pendingProgress = it },
                            onValueChangeFinished = {
                                scope.launch { scrollState.animateScrollTo((pendingProgress / 100f * scrollState.maxValue).toInt().coerceIn(0, scrollState.maxValue)) }
                                pendingProgress = 0f
                            }, valueRange = 0f..100f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(progress.toString() + "%", fontSize = 10.sp, color = mutedText)
                            Spacer(Modifier.weight(1f))
                            val currentHeading = headingOffsets.entries.filter { it.value <= scrollState.value }.maxByOrNull { it.value }?.key
                            Text(currentHeading?.let { lines.getOrNull(it)?.trim()?.trimStart('#')?.trim().orEmpty() }?.take(16) ?: "阅读进度", fontSize = 10.sp, color = mutedText, maxLines = 1)
                        }
                    }
                    IconButton(onClick = { scope.launch { scrollState.animateScrollTo((scrollState.value + 520).coerceAtMost(scrollState.maxValue)) } }) {
                        Icon(Icons.Outlined.ChevronRight, "下一页", tint = pageText)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    @Composable
                    fun ReaderAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean = false, action: () -> Unit) {
                        Column(
                            Modifier.weight(1f).clickable(onClick = action).padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = label, tint = if (selected) MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(21.dp))
                            Text(label, fontSize = 10.sp, color = if (selected) MaterialTheme.colorScheme.primary else mutedText, maxLines = 1)
                        }
                    }
                    ReaderAction(Icons.Outlined.FormatListBulleted, "目录", panel == "目录") { panel = if (panel == "目录") "none" else "目录" }
                    ReaderAction(Icons.Outlined.Search, "搜索", panel == "搜索") { panel = if (panel == "搜索") "none" else "搜索" }
                    ReaderAction(Icons.Outlined.BookmarkAdd, "书签", panel == "书签") { addBookmark() }
                    ReaderAction(Icons.Outlined.Bookmark, "重点", panel == "重点") { panel = if (panel == "重点") "none" else "重点" }
                    ReaderAction(Icons.Outlined.Palette, "主题", panel == "设置" && settingTab == "主题") { panel = "设置"; settingTab = "主题" }
                    ReaderAction(Icons.Outlined.TextFields, "字体", panel == "设置" && settingTab == "字体") { panel = "设置"; settingTab = "字体" }
                }
            }
        }
    }
}
