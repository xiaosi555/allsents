package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReaderReadingPage(
    onBack: () -> Unit,
    bookTitle: String = "阅读示例",
    bookContent: String = "请选择书库中的本地 Markdown 或 TXT 文件开始阅读。",
    bookKey: String = "reader-demo"
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("reader_positions_v1", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val markdownLines = remember(bookContent) { parseReaderMarkdown(bookContent.lines()) }
    val lines = remember(markdownLines) { markdownLines.map { it.sourceLine } }
    val displayLines = remember(markdownLines) { markdownLines.map { it.displayText } }
    val lineStartOffsets = remember(displayLines) {
        var offset = 0
        displayLines.map { line ->
            val start = offset
            offset += line.length + 1
            start
        }
    }
    val plainContent = remember(displayLines) { displayLines.joinToString("\n") }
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
    var annotations by remember(bookKey) { mutableStateOf(loadReaderAnnotations(prefs, bookKey)) }
    var selectionMenuVisible by remember(bookKey) { mutableStateOf(false) }
    var selectionCopyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val readerTextToolbar = remember {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = if (selectionMenuVisible) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?
            ) {
                selectionCopyAction = onCopyRequested
                selectionMenuVisible = onCopyRequested != null
            }
            override fun hide() {
                selectionMenuVisible = false
                selectionCopyAction = null
            }
        }
    }
    var searchQuery by remember(bookKey) { mutableStateOf("") }
    var pendingProgress by remember(bookKey) { mutableFloatStateOf(0f) }
    var editingAnnotation by remember(bookKey) { mutableStateOf<ReaderAnnotation?>(null) }
    var annotationNoteDraft by remember(bookKey) { mutableStateOf("") }
    val annotationColors = listOf(0xFFFFD66B, 0xFF8ED1A8, 0xFF8FC5F2, 0xFFF4A6B8, 0xFFC3A6F2)
    var ttsStatus by remember(bookKey) { mutableStateOf("正在初始化系统 TTS…") }
    var ttsProgress by remember(bookKey) { mutableStateOf(0 to 0) }
    var ttsRate by remember(bookKey) { mutableFloatStateOf(prefs.getFloat("ttsRate:$bookKey", 1f)) }
    var ttsVoiceId by remember(bookKey) { mutableStateOf(prefs.getString("ttsVoice:$bookKey", null)) }
    var selectedTtsEnginePackage by remember(bookKey) { mutableStateOf(prefs.getString("ttsEngine:$bookKey", null)) }
    var ttsEngineMenuExpanded by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var ttsVoices by remember(bookKey) { mutableStateOf(emptyList<ReaderTtsVoice>()) }
    val installedTtsEngines = remember { ReaderTtsController.installedEngines(context) }
    val ttsController = remember(bookKey, selectedTtsEnginePackage) {
        ReaderTtsController(
            context = context,
            enginePackage = selectedTtsEnginePackage,
            onStatus = { ttsStatus = it },
            onProgress = { done, total -> ttsProgress = done to total },
            onVoices = { available -> ttsVoices = available }
        )
    }
    DisposableEffect(ttsController) { onDispose { ttsController.release() } }
    LaunchedEffect(ttsVoiceId, ttsController) {
        ttsController.setVoice(ttsVoiceId)
    }
    LaunchedEffect(ttsVoiceId, ttsController) {
        ttsController.setVoice(ttsVoiceId)
        prefs.edit().putString("ttsVoice:$bookKey", ttsVoiceId).apply()
    }
    LaunchedEffect(ttsRate, ttsController) {
        prefs.edit().putFloat("ttsRate:$bookKey", ttsRate).apply()
        ttsController.setRate(ttsRate)
    }
    LaunchedEffect(selectedTtsEnginePackage) {
        prefs.edit().putString("ttsEngine:$bookKey", selectedTtsEnginePackage).apply()
    }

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
    var collapsedHeadingIndices by remember(bookKey) { mutableStateOf<Set<Int>>(emptySet()) }
    val visibleHeadings = remember(headings, collapsedHeadingIndices, lines) {
        headings.filter { (index, _) ->
            val level = lines[index].trim().takeWhile { it == '#' }.length
            headings.filter { (ancestorIndex, _) ->
                ancestorIndex < index &&
                    lines[ancestorIndex].trim().takeWhile { it == '#' }.length < level
            }.all { (ancestorIndex, _) -> ancestorIndex !in collapsedHeadingIndices }
        }
    }
    val activeHeadingIndex = headings.filter { (index, _) -> (headingOffsets[index] ?: 0) <= scrollState.value }
        .maxByOrNull { headingOffsets[it.first] ?: 0 }?.first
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
    LaunchedEffect(showChrome, panel, scrollState.isScrollInProgress) {
        if (showChrome && panel == "none" && !scrollState.isScrollInProgress) {
            kotlinx.coroutines.delay(2800)
            if (panel == "none" && !scrollState.isScrollInProgress) showChrome = false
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
    BackHandler {
        when {
            panel != "none" -> panel = "none"
            showChrome -> showChrome = false
            else -> onBack()
        }
    }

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
                IconButton(onClick = { panel = if (panel == "重点") "none" else "重点" }) { Icon(Icons.Outlined.Tune, "重点标记", tint = pageText) }
            }
            HorizontalDivider(color = pageText.copy(alpha = .08f))
        }

        Box(
            Modifier.weight(1f).fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (panel == "none") showChrome = !showChrome }
        ) {
            CompositionLocalProvider(LocalTextToolbar provides readerTextToolbar) {
                SelectionContainer {
            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = pageMargin.dp, vertical = 26.dp)) {
                Text(bookTitle, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = pageText, lineHeight = 36.sp, fontFamily = fontFamily)
                Spacer(Modifier.height(25.dp))
                lines.forEachIndexed { lineIndex, raw ->
                    val block = markdownLines[lineIndex]
                    val displayText = block.displayText
                    if (block.kind == ReaderMarkdownKind.RULE) {
                        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = pageText.copy(alpha = .28f))
                    } else if (block.kind == ReaderMarkdownKind.FENCE) {
                        Spacer(Modifier.height(4.dp))
                    } else if (displayText.isBlank()) Spacer(Modifier.height(10.dp))
                    else {
                        val level = block.headingLevel
                        val isHeading = level in 1..6
                        val alignment = when (textAlignName) {
                            "两端对齐" -> TextAlign.Justify
                            "居中" -> TextAlign.Center
                            "右对齐" -> TextAlign.End
                            else -> TextAlign.Start
                        }
                        val lineStart = lineStartOffsets.getOrElse(lineIndex) { 0 }
                        val annotatedLine = buildAnnotatedString {
                            append(displayText)
                            annotations.forEach { mark ->
                                val range = resolveReaderAnnotationRange(plainContent, mark)
                                if (range != null) {
                                    val start = maxOf(range.first, lineStart)
                                    val end = minOf(range.last + 1, lineStart + displayText.length)
                                    if (start < end) addStyle(
                                        SpanStyle(background = Color(mark.color).copy(alpha = if (dark) .38f else .62f)),
                                        start - lineStart, end - lineStart
                                    )
                                }
                            }
                        }
                        Text(
                            annotatedLine,
                            fontSize = if (isHeading) (fontSize + if (level == 1) 7 else 3).sp else fontSize.sp,
                            fontWeight = if (isHeading || isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                            lineHeight = (fontSize * lineSpacing).sp,
                            color = pageText, textAlign = alignment,
                            fontFamily = if (block.kind == ReaderMarkdownKind.CODE || block.kind == ReaderMarkdownKind.TABLE) FontFamily.Monospace else fontFamily,
                            modifier = Modifier.fillMaxWidth()
                                .background(
                                    when {
                                        block.kind == ReaderMarkdownKind.CODE -> if (dark) Color(0xFF292D34) else Color(0xFFF0F1F3)
                                        block.kind == ReaderMarkdownKind.QUOTE -> MaterialTheme.colorScheme.primary.copy(alpha = if (dark) .12f else .07f)
                                        block.kind == ReaderMarkdownKind.TABLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)
                                        highlights.any { it.lineIndex == lineIndex } -> Color(0xFFFFE7A3).copy(alpha = if (dark) .22f else .58f)
                                        else -> Color.Transparent
                                    }, RoundedCornerShape(5.dp)
                                )
                                .padding(
                                    start = when (block.kind) {
                                        ReaderMarkdownKind.QUOTE -> 12.dp + ((block.quoteDepth - 1).coerceAtLeast(0) * 8).dp
                                        ReaderMarkdownKind.BULLET, ReaderMarkdownKind.NUMBERED -> 8.dp + (block.listDepth * 12).dp
                                        else -> if (isIndent && !isHeading) 18.dp else 0.dp
                                    },
                                    top = if (isHeading) 8.dp else 4.dp, bottom = if (isHeading) 8.dp else 4.dp
                                )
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
            }
            }

            if (selectionMenuVisible && panel == "none") {
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = if (dark) Color(0xFF303238) else Color(0xFFFFFEFC),
                    shadowElevation = 10.dp
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            selectionCopyAction?.invoke()
                            selectionMenuVisible = false
                            selectionCopyAction = null
                            scope.launch {
                                withFrameNanos { }
                                val selected = clipboardManager.getText()?.text?.trim().orEmpty()
                                if (selected.isBlank()) return@launch
                                val currentLine = lineOffsets.entries.filter { it.value <= scrollState.value }
                                    .maxByOrNull { it.value }?.key ?: 0
                                val preferred = lineStartOffsets.getOrElse(currentLine) { 0 }
                                val first = findReaderTextOccurrence(plainContent, selected, preferred) ?: return@launch
                                val end = first + selected.length
                                val mark = ReaderAnnotation(
                                    first, end, selected,
                                    plainContent.substring((first - 48).coerceAtLeast(0), first),
                                    plainContent.substring(end, (end + 48).coerceAtMost(plainContent.length)),
                                    System.currentTimeMillis()
                                )
                                annotations = annotations.filterNot { it.start == first && it.end == end } + mark
                                saveReaderAnnotations(prefs, bookKey, annotations)
                                annotationNoteDraft = ""
                                editingAnnotation = mark
                            }
                        }) { Text("高亮标注", color = MaterialTheme.colorScheme.primary) }
                        TextButton(onClick = {
                            selectionCopyAction?.invoke()
                            selectionMenuVisible = false
                            selectionCopyAction = null
                        }) { Text("复制", color = pageText) }
                        IconButton(onClick = {
                            readerTextToolbar.hide()
                        }) { Icon(Icons.Outlined.Close, "关闭选区工具栏", tint = pageText) }
                    }
                }
            }

            if (panel == "目录" || panel == "书签" || panel == "搜索" || panel == "重点") {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (dark) .42f else .24f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { panel = "none" }
                )
                Surface(
                    Modifier.align(Alignment.CenterStart).fillMaxHeight().widthIn(max = 310.dp).fillMaxWidth(.84f),
                    color = if (dark) Color(0xFF24262B) else Color(0xFFFFFEFC),
                    shadowElevation = 12.dp,
                    shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(when (panel) { "目录" -> "目录"; "书签" -> "书签"; "重点" -> "重点标记"; else -> "搜索正文" }, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pageText)
                            IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭") }
                        }
                        when (panel) {
                            "目录" -> {
                                Text(if (activeHeadingIndex != null) "当前章节 · ${headings.firstOrNull { it.first == activeHeadingIndex }?.second.orEmpty()}" else "章节导航", fontSize = 11.sp, color = mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                if (headings.isEmpty()) Text("本文档没有 Markdown 标题", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                    visibleHeadings.forEach { (index, heading) ->
                                        val level = lines[index].trim().takeWhile { it == '#' }.length
                                        val hasChildren = headings.any { (childIndex, _) ->
                                            childIndex > index &&
                                                lines[childIndex].trim().takeWhile { it == '#' }.length > level &&
                                                headings.none { (middleIndex, _) ->
                                                    middleIndex in (index + 1) until childIndex &&
                                                        lines[middleIndex].trim().takeWhile { it == '#' }.length <= level
                                                }
                                        }
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .background(
                                                    if (activeHeadingIndex == index) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) .18f else .09f)
                                                    else Color.Transparent,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .padding(start = ((level - 1).coerceAtLeast(0) * 10 + 4).dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasChildren) {
                                                IconButton(
                                                    onClick = {
                                                        collapsedHeadingIndices = if (index in collapsedHeadingIndices) {
                                                            collapsedHeadingIndices - index
                                                        } else {
                                                            collapsedHeadingIndices + index
                                                        }
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        if (index in collapsedHeadingIndices) Icons.Outlined.ChevronRight else Icons.Outlined.ExpandMore,
                                                        contentDescription = if (index in collapsedHeadingIndices) "展开章节" else "折叠章节",
                                                        tint = mutedText
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.width(32.dp))
                                            }
                                            Text(
                                                heading,
                                                Modifier.weight(1f).clickable { jumpToLine(index) }.padding(vertical = 7.dp),
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (activeHeadingIndex == index) MaterialTheme.colorScheme.primary else pageText
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                }
                            }
                            "重点" -> {
                                Text(highlights.size.toString() + " 处段落重点 · " + annotations.size + " 处文字高亮", fontSize = 11.sp, color = mutedText)
                                Spacer(Modifier.height(8.dp))
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                    if (highlights.isEmpty() && annotations.isEmpty()) {
                                        Text("长按段落可添加旧版重点；拖动选择正文可创建文字高亮和笔记。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    highlights.sortedBy { it.lineIndex }.forEach { mark ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f).clickable { jumpToLine(mark.lineIndex) }.padding(vertical = 10.dp)) {
                                                Text("段落重点 · 第 ${mark.lineIndex + 1} 行", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                                Text(mark.text, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(onClick = { toggleHighlight(mark.lineIndex, mark.text) }) {
                                                Icon(Icons.Outlined.DeleteOutline, "取消重点标记")
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                    annotations.sortedByDescending { it.createdAt }.forEach { mark ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(10.dp).background(Color(mark.color), RoundedCornerShape(50)))
                                            Column(Modifier.weight(1f).clickable {
                                                val range = resolveReaderAnnotationRange(plainContent, mark)
                                                val lineIndex = range?.first?.let { offset ->
                                                    lineStartOffsets.indexOfLast { it <= offset }.coerceAtLeast(0)
                                                } ?: 0
                                                jumpToLine(lineIndex)
                                            }.padding(start = 8.dp, top = 9.dp, bottom = 9.dp)) {
                                                Text(mark.text, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                                Text(mark.note.ifBlank { "添加笔记" }, fontSize = 10.sp, color = mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(onClick = {
                                                annotationNoteDraft = mark.note
                                                editingAnnotation = mark
                                            }) { Icon(Icons.Outlined.EditNote, "编辑笔记和颜色") }
                                            IconButton(onClick = {
                                                annotations = annotations.filterNot { it.createdAt == mark.createdAt }
                                                saveReaderAnnotations(prefs, bookKey, annotations)
                                            }) { Icon(Icons.Outlined.DeleteOutline, "删除文字标注") }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                    }
                                }
                            }
                            "书签" -> {
                                Text(bookmarks.size.toString() + " 个阅读位置", fontSize = 11.sp, color = mutedText)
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
                                Text(if (searchQuery.isBlank()) "搜索当前文档" else "找到 " + matches.size + " 处", fontSize = 11.sp, color = mutedText, modifier = Modifier.padding(vertical = 8.dp))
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

            if (panel == "颜色" || panel == "进度" || panel == "字体" || panel == "朗读") {
                Surface(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .heightIn(min = 150.dp, max = 340.dp),
                    color = if (dark) Color(0xFF24262B) else Color(0xFFFFFEFC),
                    shadowElevation = 14.dp,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(panel, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pageText)
                            IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭", tint = pageText) }
                        }
                        when (panel) {
                            "颜色" -> {
                                Text("阅读主题", fontSize = 12.sp, color = mutedText)
                                Spacer(Modifier.height(10.dp))
                                listOf("浅色", "护眼", "羊皮纸", "深灰", "夜间").chunked(3).forEach { group ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        group.forEach { item ->
                                            FilterChip(selected = theme == item, onClick = { theme = item }, label = { Text(item, fontSize = 12.sp) })
                                        }
                                    }
                                }
                                Text("主题会立即应用到正文和阅读界面。", fontSize = 11.sp, color = mutedText, modifier = Modifier.padding(top = 6.dp))
                            }
                            "进度" -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("阅读进度", Modifier.weight(1f), fontSize = 12.sp, color = mutedText)
                                    Text("${pendingProgress.toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pageText)
                                }
                                Slider(
                                    value = pendingProgress.coerceIn(0f, 100f),
                                    onValueChange = { pendingProgress = it },
                                    onValueChangeFinished = {
                                        scope.launch {
                                            scrollState.animateScrollTo(
                                                (pendingProgress / 100f * scrollState.maxValue).toInt().coerceIn(0, scrollState.maxValue)
                                            )
                                        }
                                    },
                                    valueRange = 0f..100f
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    OutlinedButton(onClick = {
                                        scope.launch { scrollState.animateScrollTo((scrollState.value - 520).coerceAtLeast(0)) }
                                    }) { Icon(Icons.Outlined.ChevronLeft, null); Text("上一页") }
                                    OutlinedButton(onClick = {
                                        scope.launch { scrollState.animateScrollTo((scrollState.value + 520).coerceAtMost(scrollState.maxValue)) }
                                    }) { Text("下一页"); Icon(Icons.Outlined.ChevronRight, null) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    OutlinedButton(
                                        enabled = headings.any { (index, _) -> (headingOffsets[index] ?: 0) < scrollState.value },
                                        onClick = {
                                            val previous = headings.lastOrNull { (index, _) -> (headingOffsets[index] ?: 0) < scrollState.value }
                                            previous?.let { jumpToLine(it.first) }
                                        }
                                    ) { Text("上一章") }
                                    OutlinedButton(
                                        enabled = headings.any { (index, _) -> (headingOffsets[index] ?: 0) > scrollState.value },
                                        onClick = {
                                            headings.firstOrNull { (index, _) -> (headingOffsets[index] ?: 0) > scrollState.value }
                                                ?.let { jumpToLine(it.first) }
                                        }
                                    ) { Text("下一章") }
                                }
                            }
                            "字体" -> {
                                Text("字号  ${fontSize.toInt()} sp", fontSize = 12.sp, color = pageText)
                                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 13f..34f)
                                Text("行距  ${lineSpacing} 倍", fontSize = 12.sp, color = pageText)
                                Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.2f..2.4f)
                                Text("页边距  ${pageMargin.toInt()} dp", fontSize = 12.sp, color = pageText)
                                Slider(value = pageMargin, onValueChange = { pageMargin = it }, valueRange = 12f..44f)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("默认", "宋体", "无衬线", "等宽").forEach { family ->
                                        FilterChip(selected = fontFamilyName == family, onClick = { fontFamilyName = family }, label = { Text(family, fontSize = 11.sp) })
                                    }
                                }
                                Text("段落对齐", fontSize = 12.sp, color = pageText, modifier = Modifier.padding(top = 7.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("左对齐", "两端对齐", "居中", "右对齐").forEach { alignment ->
                                        FilterChip(
                                            selected = textAlignName == alignment,
                                            onClick = { textAlignName = alignment },
                                            label = { Text(alignment, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = isBold, onClick = { isBold = !isBold }, label = { Text("加粗", fontSize = 10.sp) })
                                    FilterChip(selected = isItalic, onClick = { isItalic = !isItalic }, label = { Text("斜体", fontSize = 10.sp) })
                                    FilterChip(selected = isIndent, onClick = { isIndent = !isIndent }, label = { Text("首行缩进", fontSize = 10.sp) })
                                    FilterChip(selected = isUnderline, onClick = { isUnderline = !isUnderline }, label = { Text("下划线", fontSize = 10.sp) })
                                }
                            }
                            "朗读" -> {
                                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                                    Text("本机 TTS 朗读", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pageText)
                                    Text(ttsStatus, fontSize = 11.sp, color = mutedText, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                                    Text("朗读引擎", fontSize = 11.sp, color = mutedText)
                                    Box {
                                        OutlinedButton(onClick = { ttsEngineMenuExpanded = true }) {
                                            Text(installedTtsEngines.firstOrNull { it.packageName == selectedTtsEnginePackage }?.label
                                                ?: if (selectedTtsEnginePackage == null) "系统默认引擎" else selectedTtsEnginePackage!!)
                                            Icon(Icons.Outlined.ArrowDropDown, null)
                                        }
                                        DropdownMenu(expanded = ttsEngineMenuExpanded, onDismissRequest = { ttsEngineMenuExpanded = false }) {
                                            DropdownMenuItem(text = { Text("系统默认引擎") }, onClick = {
                                                selectedTtsEnginePackage = null
                                                ttsEngineMenuExpanded = false
                                            })
                                            installedTtsEngines.forEach { engine ->
                                                DropdownMenuItem(text = { Text(engine.label) }, onClick = {
                                                    selectedTtsEnginePackage = engine.packageName
                                                    ttsEngineMenuExpanded = false
                                                    ttsVoiceId = null
                                                })
                                            }
                                        }
                                    }
                                    Text("音色", fontSize = 11.sp, color = mutedText, modifier = Modifier.padding(top = 8.dp))
                                    OutlinedButton(onClick = { showVoicePicker = true }) {
                                        Text(
                                            ttsVoices.firstOrNull { it.id == ttsVoiceId }?.label
                                                ?: "系统默认音色",
                                            maxLines = 1
                                        )
                                        Icon(Icons.Outlined.ChevronRight, null)
                                    }
                                    Text("语速  ${String.format(java.util.Locale.ROOT, "%.1f", ttsRate)}×", fontSize = 11.sp, color = pageText, modifier = Modifier.padding(top = 8.dp))
                                    Slider(value = ttsRate, onValueChange = { ttsRate = it }, valueRange = .5f..2.5f)
                                    Text("进度  ${ttsProgress.first}/${ttsProgress.second} 段", fontSize = 11.sp, color = mutedText)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Button(onClick = {
                                            val currentLine = lineOffsets.entries.filter { it.value <= scrollState.value }
                                                .maxByOrNull { it.value }?.key ?: 0
                                            ttsController.speak(displayLines.drop(currentLine).filter { it.isNotBlank() }.joinToString("\\n"))
                                        }, enabled = ttsController.ready && !ttsController.speaking) {
                                            Icon(Icons.Outlined.PlayArrow, null)
                                            Text("从当前位置朗读")
                                        }
                                        OutlinedButton(onClick = {
                                            if (ttsStatus == "已暂停") ttsController.resume() else ttsController.pause()
                                        }, enabled = ttsController.speaking || ttsStatus == "已暂停") {
                                            Text(if (ttsStatus == "已暂停") "继续" else "暂停")
                                        }
                                        IconButton(onClick = { ttsController.stop() }) { Icon(Icons.Outlined.Stop, "停止朗读") }
                                    }
                                    Text("通过 Android TTS 标准接口调用设备已安装的引擎；可选择离线音色。声屿应用当前未对外声明 TTS_SERVICE，因此这里不会冒充直连声屿内部服务。", fontSize = 10.sp, color = mutedText, lineHeight = 15.sp)
                                }
                            }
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
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { panel = if (panel == "目录") "none" else "目录" }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.FormatListBulleted, "目录", tint = if (panel == "目录") MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(22.dp))
                        Text("目录", fontSize = 10.sp, color = if (panel == "目录") MaterialTheme.colorScheme.primary else mutedText)
                    }
                    Column(Modifier.weight(1f).clickable { panel = if (panel == "颜色") "none" else "颜色" }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Palette, "颜色", tint = if (panel == "颜色") MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(22.dp))
                        Text("颜色", fontSize = 10.sp, color = if (panel == "颜色") MaterialTheme.colorScheme.primary else mutedText)
                    }
                    Column(Modifier.weight(1f).clickable {
                        pendingProgress = progress.toFloat()
                        panel = if (panel == "进度") "none" else "进度"
                    }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.ShowChart, "进度", tint = if (panel == "进度") MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(22.dp))
                        Text("进度", fontSize = 10.sp, color = if (panel == "进度") MaterialTheme.colorScheme.primary else mutedText)
                    }
                    Column(Modifier.weight(1f).clickable { panel = if (panel == "字体") "none" else "字体" }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.TextFields, "字体", tint = if (panel == "字体") MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(22.dp))
                        Text("字体", fontSize = 10.sp, color = if (panel == "字体") MaterialTheme.colorScheme.primary else mutedText)
                    }
                    Column(Modifier.weight(1f).clickable { panel = if (panel == "朗读") "none" else "朗读" }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Headphones, "朗读", tint = if (panel == "朗读") MaterialTheme.colorScheme.primary else mutedText, modifier = Modifier.size(22.dp))
                        Text("朗读", fontSize = 10.sp, color = if (panel == "朗读") MaterialTheme.colorScheme.primary else mutedText)
                    }
                }
            }
        }


        if (showVoicePicker) {
            Dialog(
                onDismissRequest = { showVoicePicker = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                ReaderVoicePickerPage(
                    voices = ttsVoices,
                    selectedVoiceId = ttsVoiceId,
                    engineKey = selectedTtsEnginePackage ?: "system-default",
                    isDark = dark,
                    pageBackground = pageBg,
                    pageText = pageText,
                    mutedText = mutedText,
                    onBack = { showVoicePicker = false },
                    onSelectVoice = { voiceId ->
                        ttsVoiceId = voiceId
                        showVoicePicker = false
                    },
                    onPreviewVoice = { voiceId -> ttsController.previewVoice(voiceId) }
                )
            }
        }

        if (editingAnnotation != null) {
            val editing = editingAnnotation!!
            AlertDialog(
                onDismissRequest = { editingAnnotation = null },
                title = { Text("编辑文字标注") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(editing.text, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        OutlinedTextField(
                            value = annotationNoteDraft,
                            onValueChange = { annotationNoteDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("笔记（可选）") },
                            minLines = 2
                        )
                        Text("高亮颜色", fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            annotationColors.forEach { color ->
                                Box(
                                    Modifier.size(28.dp)
                                        .background(Color(color), RoundedCornerShape(50))
                                        .clickable { editingAnnotation = editing.copy(color = color) }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        annotations = annotations.map {
                            if (it.createdAt == editing.createdAt) it.copy(color = editing.color, note = annotationNoteDraft.trim()) else it
                        }
                        saveReaderAnnotations(prefs, bookKey, annotations)
                        editingAnnotation = null
                    }) { Text("保存") }
                },
                dismissButton = { TextButton(onClick = { editingAnnotation = null }) { Text("取消") } }
            )
        }
    }
}
}
