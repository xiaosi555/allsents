package com.shiwanju.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class ReaderBookmark(val title: String, val position: Int, val createdAt: Long)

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

@Composable
fun ReaderReadingPage(
    onBack: () -> Unit,
    bookTitle: String = "阅读示例",
    bookContent: String = "请选择书库中的本地 Markdown 或 TXT 文件开始阅读。",
    bookKey: String = "reader-demo"
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader_positions_v1", android.content.Context.MODE_PRIVATE) }
    var panel by remember { mutableStateOf("none") }
    var theme by remember(bookKey) { mutableStateOf(prefs.getString("theme:$bookKey", "浅色") ?: "浅色") }
    var fontSize by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("font:$bookKey", 18f)) }
    var lineSpacing by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("spacing:$bookKey", 1.65f)) }
    var scrollMode by remember(bookKey) { mutableStateOf(prefs.getString("mode:$bookKey", "滚动") ?: "滚动") }
    var fontFamilyName by remember(bookKey) { mutableStateOf(prefs.getString("family:$bookKey", "默认") ?: "默认") }
    val readerFontFamily = when (fontFamilyName) {
        "宋体" -> FontFamily.Serif
        "等宽" -> FontFamily.Monospace
        "无衬线" -> FontFamily.SansSerif
        else -> FontFamily.Default
    }
    var bookmarks by remember(bookKey) { mutableStateOf(loadReaderBookmarks(prefs, bookKey)) }
    var searchQuery by remember(bookKey) { mutableStateOf("") }
    val lines = remember(bookContent) { bookContent.lines() }
    val scrollState = rememberScrollState()
    val headingOffsets = remember(bookKey) { mutableStateMapOf<Int, Int>() }
    val lineOffsets = remember(bookKey) { mutableStateMapOf<Int, Int>() }
    val readerScope = rememberCoroutineScope()
    val pageBg = when (theme) {
        "护眼" -> Color(0xFFE8E6D5)
        "夜间" -> Color(0xFF202124)
        else -> MaterialTheme.colorScheme.background
    }
    val pageText = if (theme == "夜间") Color(0xFFE4E4E4) else MaterialTheme.colorScheme.onBackground

    var positionRestored by remember(bookKey) { mutableStateOf(false) }
    LaunchedEffect(bookKey, scrollState.maxValue) {
        if (!positionRestored && (scrollState.maxValue > 0 || prefs.getInt(bookKey, 0) == 0)) {
            val saved = prefs.getInt(bookKey, 0).coerceIn(0, Int.MAX_VALUE)
            scrollState.scrollTo(saved.coerceAtMost(scrollState.maxValue))
            positionRestored = true
        }
    }
    LaunchedEffect(bookKey, positionRestored) {
        if (positionRestored) {
            snapshotFlow { scrollState.value }.distinctUntilChanged().collect { position ->
                prefs.edit().putInt(bookKey, position).apply()
            }
        }
    }
    LaunchedEffect(bookKey, theme, fontSize, lineSpacing, scrollMode, fontFamilyName) {
        prefs.edit()
            .putString("theme:$bookKey", theme)
            .putFloat("font:$bookKey", fontSize)
            .putFloat("spacing:$bookKey", lineSpacing)
            .putString("mode:$bookKey", scrollMode)
            .putString("family:$bookKey", fontFamilyName)
            .apply()
    }
    BackHandler { if (panel != "none") panel = "none" else onBack() }

    Column(Modifier.fillMaxSize().background(pageBg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = pageText) }
            Column(Modifier.weight(1f)) {
                Text(bookTitle, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pageText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (lines.size > 1) "${lines.size} 行 · 本地阅读" else "本地阅读", fontSize = 11.sp, color = pageText.copy(alpha = .65f))
            }
            IconButton(onClick = {
                val current = scrollState.value
                val percent = if (scrollState.maxValue > 0) current * 100 / scrollState.maxValue else 0
                val heading = headingOffsets.entries.filter { it.value <= current }.maxByOrNull { it.value }?.key
                val title = if (heading != null) lines.getOrNull(heading)?.trim()?.trimStart('#')?.trim().orEmpty().ifBlank { "阅读位置" } else "阅读进度 $percent%"
                if (bookmarks.none { kotlin.math.abs(it.position - current) < 24 }) {
                    bookmarks = (bookmarks + ReaderBookmark(title, current, System.currentTimeMillis())).sortedBy { it.position }
                    saveReaderBookmarks(prefs, bookKey, bookmarks)
                }
                panel = "书签"
            }) {
                Icon(Icons.Outlined.BookmarkAdd, "添加书签", tint = pageText)
            }
            IconButton(onClick = { panel = if (panel == "搜索") "none" else "搜索" }) { Icon(Icons.Outlined.Search, "搜索正文", tint = pageText) }
            IconButton(onClick = { panel = if (panel == "目录") "none" else "目录" }) { Icon(Icons.Outlined.FormatListBulleted, "目录", tint = pageText) }
            IconButton(onClick = { panel = if (panel == "设置") "none" else "设置" }) { Icon(Icons.Outlined.Tune, "阅读设置", tint = pageText) }
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            if (panel == "搜索") {
                val matches = remember(bookContent, searchQuery) {
                    if (searchQuery.isBlank()) emptyList() else lines.mapIndexedNotNull { index, line ->
                        if (line.contains(searchQuery.trim(), ignoreCase = true)) index to line.trim() else null
                    }
                }
                Column(Modifier.width(250.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("搜索正文", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭搜索") }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("输入关键词") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, "清空")
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(if (searchQuery.isBlank()) "输入关键词搜索当前文档" else "找到 ${matches.size} 处", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                        matches.forEach { (lineIndex, snippet) ->
                            Column(Modifier.fillMaxWidth().clickable {
                                val target = (lineOffsets[lineIndex] ?: 0).coerceIn(0, scrollState.maxValue)
                                panel = "none"
                                readerScope.launch { scrollState.animateScrollTo(target) }
                            }.padding(vertical = 9.dp, horizontal = 4.dp)) {
                                Text("第 ${lineIndex + 1} 行", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                Text(snippet, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            } else if (panel == "目录" || panel == "书签") {
                if (panel == "书签") {
                    Column(Modifier.width(230.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                        Text("书签", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        if (bookmarks.isEmpty()) {
                            Text("还没有书签，点击顶部书签图标保存当前位置。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            bookmarks.forEachIndexed { index, mark ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable {
                                        panel = "none"
                                        readerScope.launch { scrollState.animateScrollTo(mark.position.coerceIn(0, scrollState.maxValue)) }
                                    }.padding(vertical = 7.dp)) {
                                        Text(mark.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${if (scrollState.maxValue > 0) (mark.position * 100 / scrollState.maxValue).coerceIn(0, 100) else 0}% · ${java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(mark.createdAt))}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        bookmarks = bookmarks.filterIndexed { i, _ -> i != index }
                                        saveReaderBookmarks(prefs, bookKey, bookmarks)
                                    }) { Icon(Icons.Outlined.DeleteOutline, "删除书签", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                } else {
                val headings = remember(bookContent) { lines.mapIndexedNotNull { index, line ->
                    val trimmed = line.trim()
                    val level = trimmed.takeWhile { it == '#' }.length
                    if (level in 1..6 && trimmed.length > level) (index to trimmed.drop(level).trim()) else null
                } }
                Column(Modifier.width(230.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                    Text("目录", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    if (headings.isEmpty()) Text("本文档没有 Markdown 标题", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    headings.forEach { (lineIndex, heading) ->
                        Text(heading, Modifier.fillMaxWidth().clickable {
                            val target = (headingOffsets[lineIndex] ?: 0).coerceIn(0, scrollState.maxValue)
                            panel = "none"
                            readerScope.launch { scrollState.animateScrollTo(target) }
                        }.padding(vertical = 9.dp, horizontal = 6.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scrollState).padding(horizontal = 24.dp, vertical = 24.dp)) {
                Text(bookTitle, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = pageText, lineHeight = 34.sp, fontFamily = readerFontFamily)
                Spacer(Modifier.height(22.dp))
                lines.forEachIndexed { lineIndex, raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isBlank()) Spacer(Modifier.height(10.dp))
                    else {
                        val headingLevel = trimmed.takeWhile { it == '#' }.length
                        val isHeading = headingLevel in 1..6 && trimmed.length > headingLevel
                        val text = if (isHeading) trimmed.drop(headingLevel).trim() else trimmed
                        Text(
                            text,
                            fontSize = if (isHeading) (fontSize + (if (headingLevel == 1) 7 else 3)).sp else fontSize.sp,
                            fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal,
                            lineHeight = (fontSize * lineSpacing).sp,
                            color = pageText,
                            fontFamily = readerFontFamily,
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = if (isHeading) 8.dp else 2.dp)
                                .onGloballyPositioned { coordinates ->
                                    val y = coordinates.positionInParent().y.toInt()
                                    lineOffsets[lineIndex] = y
                                    if (isHeading) headingOffsets[lineIndex] = y
                                }
                        )
                    }
                }
            }
        }
        if (panel == "设置") {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("阅读设置", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭") }
                }
                Text("主题背景", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("浅色", "护眼", "夜间").forEach { FilterChip(selected = theme == it, onClick = { theme = it }, label = { Text(it) }) }
                }
                Text("字号  ${fontSize.toInt()} sp", fontSize = 12.sp)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..30f)
                Text("行距  ${String.format("%.1f", lineSpacing)}", fontSize = 12.sp)
                Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.2f..2.3f)
                Text("字体", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("默认", "宋体", "无衬线", "等宽").forEach { family ->
                        FilterChip(selected = fontFamilyName == family, onClick = { fontFamilyName = family }, label = { Text(family, fontSize = 11.sp) })
                    }
                }
                Text("阅读方式", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("滚动", "翻页").forEach { FilterChip(selected = scrollMode == it, onClick = { scrollMode = it }, label = { Text(it) }) }
                }
                Text("当前版本已支持连续滚动；翻页模式将在下一步接入。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val progress = if (scrollState.maxValue > 0) (scrollState.value * 100 / scrollState.maxValue).coerceIn(0, 100) else 0
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$progress%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("滚动阅读", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { panel = "设置" }) { Icon(Icons.Outlined.TextFields, "外观设置") }
            }
        }
    }
}
