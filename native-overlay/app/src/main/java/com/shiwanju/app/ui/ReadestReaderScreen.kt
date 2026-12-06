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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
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
    var chromeVisible by remember(bookUri) { mutableStateOf(true) }
    var sideTab by remember(bookUri) { mutableStateOf(ReadestSideTab.TOC) }
    var searchOpen by remember(bookUri) { mutableStateOf(false) }
    var searchQuery by remember(bookUri) { mutableStateOf("") }
    var showInfo by remember(bookUri) { mutableStateOf(false) }
    var fontSize by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.fontSize(context, bookUri)) }
    var lineSpacing by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.lineSpacing(context, bookUri)) }
    var margin by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.pageMargin(context, bookUri)) }
    var theme by remember(bookUri) { mutableStateOf(ReadestLocalStore.theme(context, bookUri)) }
    var bookmarks by remember(bookUri) { mutableStateOf(ReadestLocalStore.loadBookmarks(context, bookUri)) }
    var restored by remember(bookUri) { mutableStateOf(false) }
    var ttsStatus by remember(bookUri) { mutableStateOf("正在初始化 Android TTS…") }
    var ttsRate by remember(bookUri) { mutableFloatStateOf(1f) }
    var ttsVoiceId by remember(bookUri) { mutableStateOf<String?>(null) }
    var selectedTtsEngine by remember(bookUri) { mutableStateOf<String?>(null) }
    var ttsVoices by remember(bookUri) { mutableStateOf(emptyList<ReaderTtsVoice>()) }
    var ttsProgress by remember(bookUri) { mutableStateOf(0 to 0) }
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
    val activeHeadingLine = headings.filter { (line, _, _) -> (headingOffsets[line] ?: Int.MAX_VALUE) <= scroll.value }.lastOrNull()?.first
    val installedTtsEngines = remember { ReaderTtsController.installedEngines(context) }
    val ttsController = remember(bookUri, selectedTtsEngine) {
        ReaderTtsController(context, selectedTtsEngine,
            onStatus = { ttsStatus = it },
            onProgress = { done, total -> ttsProgress = done to total })
    }
    DisposableEffect(ttsController) { onDispose { ttsController.release() } }
    LaunchedEffect(ttsStatus, ttsController) {
        if (ttsStatus.startsWith("已连接")) {
            ttsVoices = ttsController.voices()
            ttsVoiceId?.let(ttsController::setVoice)
            ttsController.setRate(ttsRate)
        }
    }
    LaunchedEffect(ttsVoiceId, ttsController) { ttsController.setVoice(ttsVoiceId) }
    LaunchedEffect(ttsRate, ttsController) {
        ttsController.setRate(ttsRate)
        context.getSharedPreferences("readest_reader_v1", android.content.Context.MODE_PRIVATE)
            .edit().putFloat("ttsRate:$bookUri", ttsRate).apply()
    }
    LaunchedEffect(selectedTtsEngine) {
        context.getSharedPreferences("readest_reader_v1", android.content.Context.MODE_PRIVATE)
            .edit().putString("ttsEngine:$bookUri", selectedTtsEngine).apply()
    }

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

    BackHandler(enabled = searchOpen || panel != ReadestPanel.NONE || !chromeVisible) {
        when {
            searchOpen -> searchOpen = false
            panel != ReadestPanel.NONE -> panel = ReadestPanel.NONE
            else -> chromeVisible = true
        }
    }

    Box(Modifier.fillMaxSize().background(bg)) {
        if (chromeVisible) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()) {
                Column {
        ReadestHeaderBar(
            title = bookTitle,
            contentColor = fg,
            isBookmarked = bookmarks.any { kotlin.math.abs(it.position - scroll.value) < 36 },
            onBack = onBack,
            onToggleBookmark = {
                val current = scroll.value
                val existing = bookmarks.firstOrNull { kotlin.math.abs(it.position - current) < 36 }
                if (existing != null) {
                    bookmarks = bookmarks.filterNot { it.createdAt == existing.createdAt }
                } else {
                    val active = headings.filter { (i, _, _) -> (headingOffsets[i] ?: Int.MAX_VALUE) <= current }.lastOrNull()
                    val label = active?.third ?: ("阅读位置 " + (progress * 100).roundToInt() + "%")
                    bookmarks = (bookmarks + ReadestBookmark(label, current, System.currentTimeMillis())).sortedBy { it.position }
                }
                ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
            },
            onSearch = { searchOpen = true },
            onOpenToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },
            onOpenAnnotations = { sideTab = ReadestSideTab.ANNOTATIONS; panel = ReadestPanel.TOC },
            onShowInfo = { showInfo = true }
        )
        HorizontalDivider(color = fg.copy(alpha = .1f))
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .padding(top = if (chromeVisible) 44.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding() else 0.dp,
                    bottom = if (chromeVisible) 68.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp)
                .pointerInput(panel, searchOpen) {
                    detectTapGestures {
                        if (panel == ReadestPanel.NONE && !searchOpen) chromeVisible = !chromeVisible
                    }
                }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val readingWidth = maxWidth.coerceAtMost(760.dp)
                SelectionContainer {
                Column(
                    Modifier.width(readingWidth).align(Alignment.TopCenter).fillMaxHeight()
                        .verticalScroll(scroll).padding(horizontal = margin.dp, vertical = 30.dp)
                ) {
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
        }
    if (panel == ReadestPanel.FONT || panel == ReadestPanel.THEME ||
        panel == ReadestPanel.PROGRESS || panel == ReadestPanel.SPEAK) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(bottom = 60.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
        ) {
        ReadestFooterPanel {
            when (panel) {
                ReadestPanel.FONT -> ReadestFontSettingsPanel(
                    fontSize = fontSize,
                    lineSpacing = lineSpacing,
                    margin = margin,
                    onFontSizeChange = { fontSize = it },
                    onLineSpacingChange = { lineSpacing = it },
                    onMarginChange = { margin = it }
                )
                ReadestPanel.THEME -> ReadestThemeSettingsPanel(theme, onThemeChange = { theme = it })
                ReadestPanel.PROGRESS -> ReadestProgressSettingsPanel(progress) { value ->
                    scope.launch { scroll.scrollTo((value * scroll.maxValue).roundToInt()) }
                }
                ReadestPanel.SPEAK -> ReadestSpeakSettingsPanel(
                    status = ttsStatus,
                    progress = ttsProgress,
                    rate = ttsRate,
                    voices = ttsVoices,
                    selectedVoiceId = ttsVoiceId,
                    engines = installedTtsEngines,
                    selectedEngine = selectedTtsEngine,
                    onRateChange = { ttsRate = it },
                    onVoiceChange = { ttsVoiceId = it },
                    onEngineChange = { selectedTtsEngine = it },
                    onPlay = { ttsController.speak(bookContent) },
                    onPause = { ttsController.pause() },
                    onResume = { ttsController.resume() },
                    onStop = { ttsController.stop() }
                )
                else -> Unit
            }
        }
        }
    }

        if (chromeVisible) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()) {
            ReadestMobileFooterBar(
            selectedPanel = panel,
            onToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },
            onColor = { panel = if (panel == ReadestPanel.THEME) ReadestPanel.NONE else ReadestPanel.THEME },
            onProgress = { panel = if (panel == ReadestPanel.PROGRESS) ReadestPanel.NONE else ReadestPanel.PROGRESS },
            onFont = { panel = if (panel == ReadestPanel.FONT) ReadestPanel.NONE else ReadestPanel.FONT },
            onSpeak = { panel = if (panel == ReadestPanel.SPEAK) ReadestPanel.NONE else ReadestPanel.SPEAK }
            )
        }

    if (panel == ReadestPanel.TOC || panel == ReadestPanel.BOOKMARKS) {
        ReadestSidePanel(
            title = bookTitle,
            selectedTab = sideTab,
            headings = headings,
            bookmarks = bookmarks,
            activeHeadingLine = activeHeadingLine,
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
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("文档信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(bookTitle, fontWeight = FontWeight.SemiBold)
                    Text("格式：${bookUri.substringAfterLast('.', "").uppercase().ifBlank { "本地文档" }}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("阅读进度：${(progress * 100).toInt()}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("书签：${bookmarks.size} 个",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("完成") } }
        )
    }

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
