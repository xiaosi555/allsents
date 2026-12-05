package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadestReaderScreen(bookTitle: String, bookContent: String, bookUri: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val lines = remember(bookContent) { bookContent.lines() }
    val headingOffsets = remember(bookUri) { mutableStateMapOf<Int, Int>() }
    var panel by remember(bookUri) { mutableStateOf(ReadestPanel.NONE) }
    var sideTab by remember(bookUri) { mutableStateOf(ReadestSideTab.TOC) }
    var searchOpen by remember(bookUri) { mutableStateOf(false) }
    var searchQuery by remember(bookUri) { mutableStateOf("") }
    var fontSize by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.fontSize(context, bookUri)) }
    var lineSpacing by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.lineSpacing(context, bookUri)) }
    var margin by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.pageMargin(context, bookUri)) }
    var theme by remember(bookUri) { mutableStateOf(ReadestLocalStore.theme(context, bookUri)) }
    var bookmarks by remember(bookUri) { mutableStateOf(ReadestLocalStore.loadBookmarks(context, bookUri)) }
    var restored by remember(bookUri) { mutableStateOf(false) }
    val headings = remember(lines) {
        lines.mapIndexedNotNull { i, line ->
            val t = line.trim()
            val level = t.takeWhile { it == '#' }.length
            if (level in 1..6 && t.length > level) Triple(i, level, t.drop(level).trim()) else null
        }
    }
    val dark = theme == "深灰" || theme == "夜间"
    val bg = when (theme) {
        "护眼" -> Color(0xFFE9E7D8)
        "羊皮纸" -> Color(0xFFF2E7D0)
        "深灰" -> Color(0xFF303238)
        "夜间" -> Color(0xFF17191D)
        else -> Color(0xFFFAF9F6)
    }
    val fg = if (dark) Color(0xFFE7E7E7) else Color(0xFF292A2D)
    val progress = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f

    LaunchedEffect(bookUri, scroll.maxValue) {
        if (!restored && (scroll.maxValue > 0 || ReadestLocalStore.progress(context, bookUri) == 0)) {
            scroll.scrollTo(ReadestLocalStore.progress(context, bookUri).coerceIn(0, scroll.maxValue))
            restored = true
        }
    }
    LaunchedEffect(bookUri, restored) {
        if (restored) snapshotFlow { scroll.value }.distinctUntilChanged().collect {
            ReadestLocalStore.saveProgress(context, bookUri, it)
        }
    }
    LaunchedEffect(bookUri, fontSize) { ReadestLocalStore.saveFontSize(context, bookUri, fontSize) }
    LaunchedEffect(bookUri, lineSpacing) { ReadestLocalStore.saveLineSpacing(context, bookUri, lineSpacing) }
    LaunchedEffect(bookUri, margin) { ReadestLocalStore.savePageMargin(context, bookUri, margin) }
    LaunchedEffect(bookUri, theme) { ReadestLocalStore.saveTheme(context, bookUri, theme) }

    BackHandler(enabled = searchOpen || panel != ReadestPanel.NONE) {
        if (searchOpen) searchOpen = false else panel = ReadestPanel.NONE
    }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = fg) }
            Text(bookTitle, Modifier.weight(1f), color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = {
                val current = scroll.value
                val active = headings.filter { (i, _, _) -> (headingOffsets[i] ?: Int.MAX_VALUE) <= current }.lastOrNull()
                val label = active?.third ?: ("阅读位置 " + (progress * 100).roundToInt() + "%")
                if (bookmarks.none { kotlin.math.abs(it.position - current) < 36 }) {
                    bookmarks = (bookmarks + ReadestBookmark(label, current, System.currentTimeMillis())).sortedBy { it.position }
                    ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
                }
                sideTab = ReadestSideTab.BOOKMARKS
                panel = ReadestPanel.BOOKMARKS
            }) { Icon(Icons.Outlined.BookmarkAdd, "添加书签", tint = fg) }
            IconButton(onClick = { searchOpen = true }) { Icon(Icons.Outlined.Search, "搜索", tint = fg) }
            IconButton(onClick = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC }) { Icon(Icons.Outlined.FormatListBulleted, "目录", tint = fg) }
        }
        HorizontalDivider(color = fg.copy(alpha = .1f))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SelectionContainer {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = margin.dp, vertical = 28.dp)) {
                    Text(bookTitle, color = fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 37.sp)
                    Spacer(Modifier.height(26.dp))
                    lines.forEachIndexed { index, raw ->
                        val value = raw.trimEnd()
                        val trimmed = value.trimStart()
                        val level = trimmed.takeWhile { it == '#' }.length
                        when {
                            value.isBlank() -> Spacer(Modifier.height(9.dp))
                            trimmed == "---" || trimmed == "***" ->
                                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = fg.copy(alpha = .25f))
                            level in 1..6 && trimmed.length > level -> Text(
                                trimmed.drop(level).trim(),
                                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 7.dp)
                                    .onGloballyPositioned { headingOffsets[index] = it.positionInParent().y.roundToInt() },
                                color = fg, fontSize = (fontSize + (4 - level).coerceAtLeast(0) * 1.5f).sp,
                                fontWeight = FontWeight.Bold, lineHeight = (fontSize * lineSpacing).sp
                            )
                            trimmed.startsWith(">") -> Text(trimmed.drop(1).trim(),
                                Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 8.dp)
                                    .background(fg.copy(alpha = .06f), RoundedCornerShape(8.dp)).padding(12.dp),
                                color = fg.copy(alpha = .75f), fontSize = fontSize.sp, lineHeight = (fontSize * lineSpacing).sp)
                            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Text("•  " + trimmed.drop(2),
                                Modifier.fillMaxWidth().padding(bottom = 7.dp), color = fg, fontSize = fontSize.sp,
                                lineHeight = (fontSize * lineSpacing).sp)
                            else -> Text(value, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                color = fg, fontSize = fontSize.sp, lineHeight = (fontSize * lineSpacing).sp)
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(58.dp).background(MaterialTheme.colorScheme.surface).navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            ReadestFooterButton(Icons.Outlined.FormatListBulleted, "目录") { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC }
            ReadestFooterButton(Icons.Outlined.Palette, "颜色") { panel = ReadestPanel.THEME }
            ReadestFooterButton(Icons.Outlined.Tune, "进度") { panel = ReadestPanel.PROGRESS }
            ReadestFooterButton(Icons.Outlined.TextFields, "字体") { panel = ReadestPanel.FONT }
            ReadestFooterButton(Icons.Outlined.Headphones, "朗读") { panel = ReadestPanel.MORE }
        }
    }

    if (panel == ReadestPanel.TOC || panel == ReadestPanel.BOOKMARKS) {
        ReadestSidePanel(
            title = bookTitle,
            selectedTab = sideTab,
            headings = headings,
            bookmarks = bookmarks,
            onTabChange = { sideTab = it },
            onClose = { panel = ReadestPanel.NONE },
            onJump = { position ->
                panel = ReadestPanel.NONE
                scope.launch {
                    val target = if (sideTab == ReadestSideTab.TOC) {
                        (headingOffsets[position] ?: (position * 60)).coerceIn(0, scroll.maxValue)
                    } else position.coerceIn(0, scroll.maxValue)
                    scroll.animateScrollTo(target)
                }
            },
            onDeleteBookmark = { item ->
                bookmarks = bookmarks.filterNot { it.createdAt == item.createdAt }
                ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
            }
        )
    }

    if (panel != ReadestPanel.NONE && panel != ReadestPanel.TOC && panel != ReadestPanel.BOOKMARKS) {
        ModalBottomSheet(onDismissRequest = { panel = ReadestPanel.NONE }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
                Text(when (panel) {
                    ReadestPanel.TOC -> "目录"
                    ReadestPanel.BOOKMARKS -> "书签"
                    ReadestPanel.FONT -> "字体与排版"
                    ReadestPanel.THEME -> "阅读主题"
                    ReadestPanel.PROGRESS -> "阅读进度"
                    else -> "更多阅读工具"
                }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                when (panel) {
                    ReadestPanel.TOC -> {
                        if (headings.isEmpty()) Text("当前文档没有识别到 Markdown 标题。")
                        else Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                            headings.forEach { (index, level, title) ->
                                Text(title, Modifier.fillMaxWidth().clickable {
                                    panel = ReadestPanel.NONE
                                    scope.launch { scroll.animateScrollTo((headingOffsets[index] ?: (index * 60)).coerceIn(0, scroll.maxValue)) }
                                }.padding(start = ((level - 1) * 12).dp, top = 10.dp, bottom = 10.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    ReadestPanel.BOOKMARKS -> {
                        if (bookmarks.isEmpty()) Text("还没有书签。")
                        bookmarks.forEach { item ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    panel = ReadestPanel.NONE
                                    scope.launch { scroll.animateScrollTo(item.position.coerceIn(0, scroll.maxValue)) }
                                }, modifier = Modifier.weight(1f)) { Text(item.title) }
                                IconButton(onClick = {
                                    bookmarks = bookmarks.filterNot { it.createdAt == item.createdAt }
                                    ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
                                }) { Icon(Icons.Outlined.DeleteOutline, "删除书签") }
                            }
                        }
                    }
                    ReadestPanel.FONT -> {
                        ReadestSetting("字号", fontSize, 13f..30f, { fontSize = it }, fontSize.toInt().toString() + " sp")
                        ReadestSetting("行距", lineSpacing, 1.2f..2.4f, { lineSpacing = it }, String.format("%.1f", lineSpacing))
                        ReadestSetting("页边距", margin, 12f..48f, { margin = it }, margin.toInt().toString() + " dp")
                    }
                    ReadestPanel.THEME -> {
                        listOf("浅色", "护眼", "羊皮纸", "深灰", "夜间").forEach { name ->
                            Row(Modifier.fillMaxWidth().clickable { theme = name }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = theme == name, onClick = { theme = name })
                                Text(name)
                            }
                        }
                    }
                    ReadestPanel.PROGRESS -> {
                        Text("当前阅读进度 " + (progress * 100).toInt() + "%")
                        Slider(value = progress.coerceIn(0f, 1f), onValueChange = {
                            scope.launch { scroll.scrollTo((it * scroll.maxValue).roundToInt()) }
                        })
                    }
                    ReadestPanel.MORE -> {
                        ListItem(leadingContent = { Icon(Icons.Outlined.Info, null) }, headlineContent = { Text("格式") }, supportingContent = { Text("当前支持本地 Markdown 与 TXT。") })
                        ListItem(leadingContent = { Icon(Icons.Outlined.Headphones, null) }, headlineContent = { Text("朗读") }, supportingContent = { Text("朗读引擎将在后续阶段独立接入。") })
                        ListItem(leadingContent = { Icon(Icons.Outlined.Note, null) }, headlineContent = { Text("笔记与高亮") }, supportingContent = { Text("后续阶段实现精确选区、批注与笔记管理。") })
                    }
                    ReadestPanel.NONE -> Unit
                }
                TextButton(onClick = { panel = ReadestPanel.NONE }, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
            }
        }
    }

    if (searchOpen) {
        AlertDialog(onDismissRequest = { searchOpen = false }, title = { Text("搜索正文") },
            text = {
                Column {
                    OutlinedTextField(searchQuery, { searchQuery = it }, singleLine = true, placeholder = { Text("输入要查找的文字") })
                    val matches = if (searchQuery.isBlank()) emptyList() else lines.mapIndexedNotNull { i, line ->
                        if (line.contains(searchQuery, true)) i to line.trim() else null
                    }.take(25)
                    matches.forEach { (index, line) ->
                        TextButton(onClick = {
                            searchOpen = false
                            scope.launch { scroll.animateScrollTo((headingOffsets[index] ?: index * 60).coerceIn(0, scroll.maxValue)) }
                        }) { Text(line.take(70), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                    if (searchQuery.isNotBlank() && matches.isEmpty()) Text("没有找到匹配内容")
                }
            },
            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("完成") } })
    }
}

@Composable
private fun RowScope.ReadestFooterButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, modifier = Modifier.size(21.dp))
        Text(label, fontSize = 10.sp)
    }
}

@Composable
private fun ReadestSetting(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit, label: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValue, valueRange = range)
    }
}
