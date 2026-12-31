package com.shiwanju.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.content.ClipData
import android.widget.Toast
import android.os.Build
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReadestReaderScreen(
    bookTitle: String,
    bookContent: String,
    bookUri: String,
    bookFormat: String = "",
    bookAuthor: String = "",
    bookCoverPath: String = "",
    originalHtml: String? = null,
    originalFormat: String? = null,
    initialPosition: Int? = null,
    initialLine: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val ttsPreferences = remember(context) { context.getSharedPreferences("readest_reader_v1", Context.MODE_PRIVATE) }
    val activity = remember(context) { context.findReadestActivity() }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val pageOffset = remember(bookUri) { Animatable(0f) }
    var pageWidthPx by remember(bookUri) { mutableFloatStateOf(1f) }
    var pageTurning by remember(bookUri) { mutableStateOf(false) }
    var documentParsingComplete by remember(bookUri, bookContent) { mutableStateOf(false) }
    // Parse and publish source-safe chunks incrementally. Each block keeps its
    // absolute source line so TOC, annotations, selection and saved positions do
    // not shift as later chunks are appended.
    val parsedDocument by produceState(
        initialValue = Triple(emptyList<String>(), emptyList<ReadestMarkdownBlock>(), 0),
        bookContent
    ) {
        val parsedLines = withContext(Dispatchers.Default) {
            bookContent.lineSequence().toList()
        }
        val chunkRanges = withContext(Dispatchers.Default) {
            readestMarkdownChunkRanges(parsedLines, maxChunkLines = 700)
        }
        val parsedBlocks = ArrayList<ReadestMarkdownBlock>()
        var parsedCharacterCount = 0
        for (range in chunkRanges) {
            val chunkBlocks = withContext(Dispatchers.Default) {
                readestParseMarkdown(parsedLines.subList(range.first, range.last + 1))
                    .map { block -> block.copy(line = block.line + range.first) }
            }
            parsedBlocks.addAll(chunkBlocks)
            parsedCharacterCount += parsedLines.subList(range.first, range.last + 1)
                .sumOf { line -> line.count { !it.isWhitespace() } }
            value = Triple(parsedLines, parsedBlocks.toList(), parsedCharacterCount)
            // Yield between chunks so Compose can display the newly available
            // content before the background parser proceeds with the next batch.
            kotlinx.coroutines.yield()
        }
        if (chunkRanges.isEmpty()) value = Triple(parsedLines, emptyList(), 0)
        documentParsingComplete = true
    }
    val lines = parsedDocument.first
    val documentBlocks = parsedDocument.second
    // Build the source-line chunk index away from the UI thread. The index
    // walks every parsed block to estimate chunk weights; doing that inside
    // remember() made large-book composition pay an avoidable main-thread cost.
    val documentChunkIndex by produceState(
        initialValue = ReadestDocumentChunkIndex(emptyList()),
        documentParsingComplete,
        bookUri
    ) {
        value = if (documentParsingComplete) {
            withContext(Dispatchers.Default) { ReadestDocumentChunkIndex(documentBlocks) }
        } else {
            ReadestDocumentChunkIndex(emptyList())
        }
    }
    val characterCount = parsedDocument.third
    val estimatedMinutes = (characterCount / 450).coerceAtLeast(1)
    var fontFamilyId by remember(bookUri) { mutableStateOf(ReadestLocalStore.fontFamily(context, bookUri)) }
    val readerFontFamily by produceState<FontFamily>(initialValue = FontFamily.Default, fontFamilyId, context) {
        value = when (fontFamilyId) {
            "alibaba" -> withContext(Dispatchers.IO) {
                runCatching {
                    val cached = java.io.File(context.cacheDir, "readest_fonts/AlibabaPuHuiTi-3-55-Regular.ttf")
                    val expectedLength = 8_532_824L
                    if (!cached.isFile || cached.length() != expectedLength) {
                        cached.parentFile?.mkdirs()
                        val temporary = java.io.File(cached.parentFile, cached.name + ".download")
                        try {
                            val connection = java.net.URL(
                                "https://raw.githubusercontent.com/JOYCEQL/magic-resume/8f9445dfc0c3d230ef305b8c03df51b6e52156ee/public/fonts/AlibabaPuHuiTi-3-55-Regular.ttf"
                            ).openConnection().apply {
                                connectTimeout = 15_000
                                readTimeout = 60_000
                                setRequestProperty("User-Agent", "allsents-android-reader")
                            }
                            connection.getInputStream().use { input ->
                                temporary.outputStream().use { output -> input.copyTo(output) }
                            }
                            val valid = temporary.isFile && temporary.length() == expectedLength &&
                                temporary.inputStream().use { input ->
                                    val header = ByteArray(4)
                                    input.read(header) == 4 && header.contentEquals(byteArrayOf(0, 1, 0, 0))
                                }
                            if (!valid) error("字体文件校验失败")
                            if (cached.exists()) cached.delete()
                            if (!temporary.renameTo(cached)) error("字体缓存写入失败")
                        } finally {
                            if (temporary.exists()) temporary.delete()
                        }
                    }
                    FontFamily(Font(cached, weight = FontWeight.Normal))
                }.getOrDefault(FontFamily.Default)
            }
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            else -> FontFamily.Default
        }
    }
    val headingOffsets = remember(bookUri, fontFamilyId) { mutableStateMapOf<Int, Int>() }
    // Keep high-frequency layout callbacks out of Compose snapshot state. A large
    // book can report thousands of block measurements; publishing every write
    // would repeatedly recompose the entire reader and delay toolbar input.
    val blockBounds = remember(bookUri, fontFamilyId) { HashMap<Int, Pair<Int, Int>>() }
    val paragraphLineBounds = remember(bookUri, fontFamilyId) { HashMap<Int, List<ReadestMeasuredLine>>() }
    var measurementRevision by remember(bookUri, fontFamilyId) { mutableIntStateOf(0) }
    var measurementUpdatePending by remember(bookUri, fontFamilyId) { mutableStateOf(false) }
    var panel by remember(bookUri) { mutableStateOf(ReadestPanel.NONE) }
    var chromeVisible by remember(bookUri) { mutableStateOf(false) }
    var sideTab by remember(bookUri) { mutableStateOf(ReadestSideTab.TOC) }
    var searchOpen by remember(bookUri) { mutableStateOf(false) }
    var searchQuery by remember(bookUri) { mutableStateOf("") }
    var showInfo by remember(bookUri) { mutableStateOf(false) }
    var originalFormatOpen by remember(bookUri) { mutableStateOf(false) }
    var fontSize by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.fontSize(context, bookUri)) }
    var lineSpacing by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.lineSpacing(context, bookUri)) }
    var margin by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.pageMargin(context, bookUri)) }
    remember(context, bookUri) { ReadestLocalStore.migratePagingDefaults(context, bookUri) }
    var pagingMode by remember(bookUri) { mutableStateOf(ReadestLocalStore.pagingMode(context, bookUri)) }
    fun scheduleMeasurementRefresh() {
        // Block coordinates are collected outside snapshot state. Publish one
        // debounced revision after the initial layout so derived chapter anchors
        // can be cached instead of rebuilt on every scroll tick.
        if (!measurementUpdatePending) {
            measurementUpdatePending = true
            scope.launch {
                delay(120)
                measurementUpdatePending = false
                measurementRevision++
            }
        }
    }
    LaunchedEffect(pagingMode) {
        pageTurning = false
        pageOffset.snapTo(0f)
    }
    var pageAnimation by remember(bookUri) { mutableStateOf(ReadestLocalStore.pageAnimation(context, bookUri)) }
    var theme by remember(bookUri) { mutableStateOf(normalizeReadestTheme(ReadestLocalStore.theme(context, bookUri))) }
    var brightness by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.brightness(context, bookUri)) }
    var brightnessCustomized by remember(bookUri) { mutableStateOf(ReadestLocalStore.hasBrightnessOverride(context, bookUri)) }
    var paperTexture by remember(bookUri) { mutableStateOf(ReadestLocalStore.paperTexture(context, bookUri)) }
    var paperTextureOpacity by remember(bookUri) { mutableFloatStateOf(ReadestLocalStore.paperTextureOpacity(context, bookUri)) }
    var paperTextureSize by remember(bookUri) { mutableStateOf(ReadestLocalStore.paperTextureSize(context, bookUri)) }
    var bookmarks by remember(bookUri) { mutableStateOf(ReadestLocalStore.loadBookmarks(context, bookUri)) }
    var annotations by remember(bookUri) { mutableStateOf(ReadestLocalStore.loadAnnotations(context, bookUri)) }
    var restored by remember(bookUri) { mutableStateOf(false) }
    var positionHistory by remember(bookUri) { mutableStateOf(ReadestLocalStore.loadPositionHistory(context, bookUri)) }
    var historyCursor by remember(bookUri) { mutableIntStateOf(positionHistory.lastIndex) }
    var ttsStatus by remember(bookUri) { mutableStateOf("正在连接本地语音引擎…") }
    var ttsRate by remember(bookUri) { mutableFloatStateOf(ttsPreferences.getFloat("ttsRate:$bookUri", 1f).coerceIn(0.5f, 2.5f)) }
    val ttsEngines = remember(context) { ReaderTtsController.installedEngines(context) }
    val preferredLocalEngine = remember(ttsEngines) {
        ttsEngines.firstOrNull { it.packageName == "org.nobody.multitts" }?.packageName
    }
    var selectedTtsEngine by remember(bookUri) {
        mutableStateOf(
            ttsPreferences.getString("ttsEngine:$bookUri", null)
                ?.takeIf { saved -> ttsEngines.any { it.packageName == saved } }
                ?: preferredLocalEngine
        )
    }
    var ttsVoiceId by remember(bookUri, selectedTtsEngine) {
        mutableStateOf(ttsPreferences.getString("ttsVoice:$bookUri", null))
    }
    var voicePickerOpen by remember(bookUri) { mutableStateOf(false) }
    var favoriteVoiceIds by remember(selectedTtsEngine) {
        mutableStateOf(ttsPreferences.getStringSet("ttsVoiceFavorites:${selectedTtsEngine ?: "default"}", emptySet())?.toSet().orEmpty())
    }
    var pinnedVoiceIds by remember(selectedTtsEngine) {
        mutableStateOf(ttsPreferences.getStringSet("ttsVoicePinned:${selectedTtsEngine ?: "default"}", emptySet())?.toSet().orEmpty())
    }
    var ttsVoices by remember(bookUri) { mutableStateOf(emptyList<ReaderTtsVoice>()) }
    var ttsProgress by remember(bookUri) { mutableStateOf(0 to 0) }
    var timerRemainingSeconds by remember(bookUri) { mutableIntStateOf(0) }
    var timerChapterEnd by remember(bookUri) { mutableStateOf(false) }
    var timerSheetOpen by remember(bookUri) { mutableStateOf(false) }
    var selectedSpeakLine by remember(bookUri) { mutableIntStateOf(-1) }
    var selectedExcerpt by remember(bookUri) { mutableStateOf("") }
    var selectionAnchor by remember(bookUri) { mutableStateOf(IntOffset.Zero) }
    var selectionToolbarVisible by remember(bookUri) { mutableStateOf(false) }
    var selectedAnnotationStyle by remember(bookUri) { mutableStateOf("高亮") }
    var selectedAnnotationColor by remember(bookUri) { mutableStateOf("#F7D34A") }
    var annotationNoteDialog by remember(bookUri) { mutableStateOf(false) }
    var annotationNote by remember(bookUri) { mutableStateOf("") }
    var proofreadDialog by remember(bookUri) { mutableStateOf(false) }
    var proofreadReplacement by remember(bookUri) { mutableStateOf("") }

    val headings by produceState(
        initialValue = emptyList<ReadestTocEntry>(),
        lines, bookUri, documentBlocks, documentChunkIndex, bookTitle
    ) {
        value = withContext(Dispatchers.Default) {
        // Semantic headings are emitted by format parsers; this conservative
        // fallback also recognizes chapter-title lines in plain-text exports
        // whose source format has no embedded outline metadata.
        val chapterPattern = Regex(
            """^(第[0-9０-９零〇○一二两三四五六七八九十百千万亿]+[章节回卷部篇节](?:\s*[:：、.．-]\s*[^。！？!?；;]{1,72}|\s+[^。！？!?；;]{1,72})?|(?:序章|楔子|引子|前言|后记|结语|尾声|番外(?:篇)?|附录)(?:\s*[:：、.．-]\s*[^。！？!?；;]{1,72}|\s+[^。！？!?；;]{1,72})?|(?:chapter|part|book|volume|section)\s+(?:[0-9０-９]+|[ivxlcdm]+|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)(?:\s*[:：.\-–—]\s*[^.!?;]{1,72}|\s+(?-i:[A-Z])[^.!?;]{0,71})?|(?:prologue|epilogue|preface|foreword|afterword|appendix)(?:\s*[:：.\-–—]\s*[^.!?;]{1,72})?)$""",
            RegexOption.IGNORE_CASE
        )
        val markerPattern = Regex("^\\[\\[READest_TOC:([1-6])\\|([^|]*)\\|(.*)]]$")
        // Reuse these matchers for every candidate line. Compiling a Regex
        // inside mapIndexedNotNull created new patterns repeatedly on large books.
        val setextH1Pattern = Regex("={3,}")
        val setextH2Pattern = Regex("-{3,}")
        // Resolve each marker's next content line in one reverse pass. Repeated
        // forward scans made generated EPUBs with many anchors quadratic.
        val nextContentLine = IntArray(lines.size) { -1 }
        var nextContent = -1
        for (lineIndex in lines.lastIndex downTo 0) {
            val candidateText = lines[lineIndex].trim()
            if (candidateText.isNotBlank() && !markerPattern.matches(candidateText)) {
                nextContent = lineIndex
            }
            nextContentLine[lineIndex] = nextContent
        }
        val markerTargets = lines.indices.mapNotNull { markerIndex ->
            val match = markerPattern.matchEntire(lines[markerIndex].trim()) ?: return@mapNotNull null
            val targetLine = nextContentLine.getOrElse(markerIndex + 1) { -1 }
                .takeIf { it >= 0 } ?: markerIndex
            Triple(targetLine, android.net.Uri.decode(match.groupValues[2]),
                android.net.Uri.decode(match.groupValues[3]))
        }
        val anchoredTargetLines = markerTargets.map { it.first }.toSet()
        val sourceHrefByTarget = markerTargets.associate { (line, href, title) ->
            (line to title) to href
        }
        // Keep an O(1) lookup for each generated EPUB anchor. Searching the
        // marker list again for every marker made large, chapter-heavy books
        // quadratic even after the next-content-line pass was optimized.
        val markerTargetBySource = markerTargets.associate { (line, href, title) ->
            (href to title) to line
        }
        val detected = lines.mapIndexedNotNull { i, line ->
            val t = line.trim()
            val level = t.takeWhile { it == '#' }.length
            val sourceAnchor = markerPattern.matchEntire(t)
            when {
                sourceAnchor != null -> {
                    val targetLine = markerTargetBySource[
                        android.net.Uri.decode(sourceAnchor.groupValues[2]) to
                            android.net.Uri.decode(sourceAnchor.groupValues[3])
                    ] ?: i
                    Triple(targetLine, sourceAnchor.groupValues[1].toInt(),
                        android.net.Uri.decode(sourceAnchor.groupValues[3]))
                }
                i !in anchoredTargetLines && level in 1..6 && t.length > level -> Triple(i, level, t.drop(level).trim())
                i !in anchoredTargetLines && i + 1 < lines.size && setextH1Pattern.matches(lines[i + 1].trim()) -> Triple(i, 1, t)
                i !in anchoredTargetLines && i + 1 < lines.size && setextH2Pattern.matches(lines[i + 1].trim()) -> Triple(i, 2, t)
                i !in anchoredTargetLines && t.length <= 96 && chapterPattern.matches(t) -> Triple(i, 1, t)
                else -> null
            }
        }
        // Documents without a semantic outline still get a stable root entry
        // instead of an empty TOC panel.
        val resolved = detected.ifEmpty {
            listOf(Triple(documentBlocks.firstOrNull()?.line ?: 0, 1, bookTitle.ifBlank { "正文" }))
        }
        resolved.map { entry ->
            // Store the actual parsed document-block index, not the ordinal
            // position in the TOC list. A book may contain many paragraphs
            // between headings, and multiple headings may share nearby lines.
            val matchingBlockIndex = documentChunkIndex.findBlockIndexAtOrAfter(entry.first)
                .takeIf { it >= 0 }
                ?: documentBlocks.lastIndex.coerceAtLeast(0)
            ReadestTocEntry(
                sourceLine = entry.first,
                level = entry.second,
                title = entry.third,
                blockIndex = matchingBlockIndex,
                sourceHref = sourceHrefByTarget[entry.first to entry.third]
            )
        }
        }
    }
    val dark = isSystemInDarkTheme()
    val themePalette = readestThemePalette(theme, dark)
    val bg = themePalette.background
    val fg = themePalette.foreground
    val chromeBg = remember(bg, dark) { readestChromeSurfaceColor(bg, dark) }
    // All Material controls inside the reader inherit the selected reading palette.
    // Neutral surfaces are blended with the page instead of using generic black/gray defaults.
    val readerColorScheme = MaterialTheme.colorScheme.copy(
        primary = themePalette.accent,
        onPrimary = fg,
        primaryContainer = themePalette.accent.copy(alpha = .16f).compositeOver(chromeBg),
        onPrimaryContainer = fg,
        secondary = themePalette.accent,
        onSecondary = fg,
        secondaryContainer = themePalette.accent.copy(alpha = .13f).compositeOver(chromeBg),
        onSecondaryContainer = fg,
        background = bg,
        onBackground = fg,
        surface = chromeBg,
        onSurface = fg,
        surfaceVariant = fg.copy(alpha = if (dark) .10f else .055f).compositeOver(chromeBg),
        onSurfaceVariant = fg.copy(alpha = .72f),
        outline = fg.copy(alpha = .26f),
        outlineVariant = fg.copy(alpha = .15f)
    )

    // Keep the Android status bar visually continuous with the reading page.
    // The icon contrast follows the actual selected page background, not only system theme.
    val statusBarWindow = activity?.window
    val previousStatusBarColor = remember(statusBarWindow) { statusBarWindow?.statusBarColor }
    val previousNavigationBarColor = remember(statusBarWindow) { statusBarWindow?.navigationBarColor }
    val statusBarController = remember(statusBarWindow) {
        statusBarWindow?.let { WindowInsetsControllerCompat(it, it.decorView) }
    }
    val previousLightStatusIcons = remember(statusBarController) {
        statusBarController?.isAppearanceLightStatusBars
    }
    val previousLightNavigationIcons = remember(statusBarController) {
        statusBarController?.isAppearanceLightNavigationBars
    }
    // Update the status-bar surface synchronously with chrome state. Do not animate
    // status-bar visibility with the toolbar: Android's system-bar reveal animation
    // was causing the status-bar color patch to lag behind the Compose toolbar.
    fun setReaderChromeVisible(visible: Boolean) {
        val color = if (visible) chromeBg else bg
        // Update the status-bar surface and icon contrast before changing visibility,
        // so the system bar appears with the same color as the reader toolbar.
        // Keep system bars transparent; the Compose toolbar/page paints behind them.
        statusBarWindow?.statusBarColor = android.graphics.Color.TRANSPARENT
        statusBarWindow?.navigationBarColor = android.graphics.Color.TRANSPARENT
        statusBarController?.isAppearanceLightStatusBars = color.luminance() > 0.5f
        statusBarController?.isAppearanceLightNavigationBars = color.luminance() > 0.5f
        statusBarController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            statusBarController?.show(WindowInsetsCompat.Type.statusBars())
        } else {
            statusBarController?.hide(WindowInsetsCompat.Type.statusBars())
        }
        chromeVisible = visible
    }
    SideEffect {
        statusBarWindow?.let { window ->
            val activeSystemBarColor = if (chromeVisible) chromeBg else bg
            // Never paint a separate status/navigation strip. The page and toolbar
            // surfaces extend behind the transparent system-bar insets.
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
            }
            statusBarController?.isAppearanceLightStatusBars = activeSystemBarColor.luminance() > 0.5f
            statusBarController?.isAppearanceLightNavigationBars = activeSystemBarColor.luminance() > 0.5f
            statusBarController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            // Status bar and reader chrome share one visibility state. The status-bar
            // color is applied first so it never appears with the previous surface color.
            if (chromeVisible) {
                statusBarController?.show(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                )
            } else {
                statusBarController?.hide(
                    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                )
            }
        }
    }
    DisposableEffect(statusBarWindow, statusBarController) {
        onDispose {
            statusBarWindow?.let { window ->
                previousStatusBarColor?.let { window.statusBarColor = it }
                previousNavigationBarColor?.let { window.navigationBarColor = it }
                statusBarController?.show(WindowInsetsCompat.Type.systemBars())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    // Keep transparent system bars scrim-free when returning to the library.
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
            }
            previousLightStatusIcons?.let {
                statusBarController?.isAppearanceLightStatusBars = it
            }
            previousLightNavigationIcons?.let {
                statusBarController?.isAppearanceLightNavigationBars = it
            }
        }
    }
    val progress = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
    val viewport = scroll.viewportSize.coerceAtLeast(1)
    // Measured coordinates are document-layout dependent. Font size, line
    // spacing, page margin and viewport changes invalidate both block and line
    // anchors; retaining the old values can leave off-screen placeholders with
    // stale heights and send TOC/search navigation to incorrect positions.
    LaunchedEffect(bookUri, fontSize, lineSpacing, margin, viewport) {
        blockBounds.clear()
        paragraphLineBounds.clear()
        headingOffsets.clear()
        measurementUpdatePending = false
        measurementRevision = 0
    }
    // Scroll mode does not need page pagination. Avoid rebuilding the complete
    // page map whenever block measurement changes; that work belongs only to page mode.
    val pageLayout = if (pagingMode == "page") remember(
        bookUri, viewport, margin, fontSize, lineSpacing, fontFamilyId,
        measurementRevision
    ) {
        val measuredBlocks = documentBlocks.mapNotNull { block ->
            val bounds = blockBounds[block.line] ?: return@mapNotNull null
            val measuredHeight = (bounds.second - bounds.first).coerceAtLeast(1)
            val measuredLines = paragraphLineBounds[block.line].orEmpty()
            fun measuredTextBlock(kind: ReadestMeasuredBlockKind) = ReadestMeasuredBlock(
                sourceLine = block.line,
                kind = kind,
                lines = measuredLines,
                measuredHeightPx = measuredHeight
            )
            when (block.type) {
                ReadestBlockType.PARAGRAPH -> if (measuredLines.isEmpty()) {
                    ReadestMeasuredBlock(block.line, ReadestMeasuredBlockKind.OTHER, measuredHeightPx = measuredHeight)
                } else measuredTextBlock(ReadestMeasuredBlockKind.PARAGRAPH)
                ReadestBlockType.HEADING -> measuredTextBlock(ReadestMeasuredBlockKind.HEADING)
                ReadestBlockType.BULLET, ReadestBlockType.NUMBERED -> measuredTextBlock(ReadestMeasuredBlockKind.LIST_ITEM)
                ReadestBlockType.QUOTE -> measuredTextBlock(ReadestMeasuredBlockKind.QUOTE)
                ReadestBlockType.CODE -> measuredTextBlock(ReadestMeasuredBlockKind.CODE)
                ReadestBlockType.TABLE -> if (measuredLines.isEmpty()) {
                    ReadestMeasuredBlock(block.line, ReadestMeasuredBlockKind.TABLE, measuredHeightPx = measuredHeight)
                } else measuredTextBlock(ReadestMeasuredBlockKind.TABLE)
                ReadestBlockType.IMAGE -> ReadestMeasuredBlock(block.line, ReadestMeasuredBlockKind.OTHER, measuredHeightPx = measuredHeight)
                ReadestBlockType.RULE -> ReadestMeasuredBlock(block.line, ReadestMeasuredBlockKind.RULE, measuredHeightPx = measuredHeight)
            }
        }
        ReadestPaginationEngine.paginate(
            blocks = measuredBlocks,
            pageHeightPx = (viewport - with(density) { 34.dp.roundToPx() }).coerceAtLeast(1),
            // Every block owns its semantic padding in ReadestDocumentBlock.
            // A second generic gap here doubled paragraph spacing and made
            // imports with many short blocks look uneven.
            paragraphGapPx = 0
        )
    } else emptyList()
    val pageStartOffsets = if (pagingMode == "page") buildList {
        pageLayout.forEachIndexed { pageIndex, page ->
            val pageStart = if (pageIndex == 0) {
                0
            } else {
                val firstFragment = page.fragments.firstOrNull()
                val blockTop = firstFragment?.let { blockBounds[it.sourceLine]?.first }
                val lineTop = if (firstFragment != null && firstFragment.kind in setOf(
                        ReadestMeasuredBlockKind.PARAGRAPH,
                        ReadestMeasuredBlockKind.HEADING,
                        ReadestMeasuredBlockKind.LIST_ITEM,
                        ReadestMeasuredBlockKind.QUOTE,
                        ReadestMeasuredBlockKind.CODE,
                        ReadestMeasuredBlockKind.TABLE
                    )) {
                    paragraphLineBounds[firstFragment.sourceLine]
                        ?.getOrNull(firstFragment.firstLineIndex)?.topInBlockPx ?: 0
                } else 0
                val measuredStart = ((blockTop ?: 0) + lineTop).coerceAtLeast(0)
                // Keep one monotonically increasing anchor per generated page.
                // Use the last emitted value rather than referring to this list
                // while it is still being initialized.
                maxOf(measuredStart, (lastOrNull() ?: 0) + 1)
            }
            add(pageStart)
        }
    } else emptyList()
    // In continuous-scroll mode the viewport index is arithmetic. Building a
    // complete list of viewport offsets and scanning it on every scroll frame
    // made progress updates O(document height / viewport) even though no page
    // map is needed in this mode.
    val scrollStep = viewport.coerceAtLeast(1)
    val totalScreens = if (pagingMode == "page") {
        pageStartOffsets.size.coerceAtLeast(1)
    } else {
        ((scroll.maxValue.toLong() + scrollStep - 1L) / scrollStep).toInt().coerceAtLeast(1)
    }
    val currentScreen = if (pagingMode == "page") {
        (pageStartOffsets.indexOfLast { it <= scroll.value }.coerceAtLeast(0) + 1)
            .coerceIn(1, totalScreens)
    } else {
        (scroll.value / scrollStep + 1).coerceIn(1, totalScreens)
    }
    // Coordinates are stable for a given parsed document/font layout. Cache
    // heading anchors so ordinary scrolling does not rebuild and sort the TOC.
    val measuredHeadingPositions = remember(headings, measurementRevision) {
        headings.mapNotNull { entry ->
            blockBounds[entry.sourceLine]?.first?.let { entry to it }
        }.distinctBy { it.second }.sortedBy { it.second }
    }
    val chapterPositions = remember(measuredHeadingPositions) {
        measuredHeadingPositions.map { (entry, top) -> entry.title to top }
    }
    fun lastPositionIndex(count: Int, positionAt: (Int) -> Int): Int {
        var low = 0
        var high = count
        while (low < high) {
            val middle = (low + high) ushr 1
            if (positionAt(middle) <= scroll.value) low = middle + 1 else high = middle
        }
        return low - 1
    }
    val currentChapterIndex = lastPositionIndex(chapterPositions.size) { chapterPositions[it].second }
    val currentChapter = chapterPositions.getOrNull(currentChapterIndex)?.first ?: "开篇"
    // The quiet running chapter label follows only level-one headings.
    val topChapterPositions = remember(measuredHeadingPositions) {
        measuredHeadingPositions.filter { it.first.level == 1 }
    }
    val currentTopChapterIndex = lastPositionIndex(topChapterPositions.size) {
        topChapterPositions[it].second
    }
    val currentTopChapterTitle = topChapterPositions.getOrNull(currentTopChapterIndex)
        ?.first?.title.orEmpty()
    // Match a book-reading viewport: reserve the full system-bar safe areas plus
    // the actual chrome heights even while Android bars/chrome are temporarily hidden.
    // This keeps the text column inside one stable reading rectangle.
    val statusBarReserve = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val navigationBarReserve = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val headerBarHeight = 44.dp
    val footerBarHeight = 64.dp
    // Readest uses page margins for the reading area; toolbars overlay those margins.
    // Keep the status/navigation safe areas, but do not permanently deduct full toolbar heights.
    val topChromeInset = statusBarReserve
    val bottomChromeInset = navigationBarReserve + 44.dp
    val activeHeadingLine = measuredHeadingPositions
        .getOrNull(currentChapterIndex)?.first?.sourceLine
    // Once layout has populated the ordered block coordinates, locate the
    // current reading block in logarithmic time instead of scanning the book
    // on every scroll update. During the first incomplete layout, retain the
    // conservative linear fallback.
    // First/last anchors alone do not prove that every intermediate block
    // has a measured coordinate. Require a complete index before binary search;
    // otherwise a missing middle entry can be treated as +infinity and report
    // the wrong chapter while the first layout is still settling.
    val allBlockCoordinatesReady = documentBlocks.isNotEmpty() &&
        blockBounds.size >= documentBlocks.size
    val currentReadLine = if (allBlockCoordinatesReady) {
        val blockIndex = lastPositionIndex(documentBlocks.size) { index ->
            blockBounds[documentBlocks[index].line]?.first ?: Int.MAX_VALUE
        }
        documentBlocks.getOrNull(blockIndex)?.line ?: 0
    } else {
        documentBlocks.lastOrNull { block ->
            (blockBounds[block.line]?.first ?: Int.MAX_VALUE) <= scroll.value
        }?.line ?: 0
    }
    fun speechTextFromLine(startLine: Int, endLine: Int = lines.size): String = documentBlocks.asSequence()
        .filter { it.line >= startLine && it.line < endLine }
        .mapNotNull { block -> if (block.type == ReadestBlockType.RULE) null else if (block.type == ReadestBlockType.TABLE) block.rows.joinToString("；") { it.joinToString("，") } else block.text }
        .filter { it.isNotBlank() }.joinToString("\n").replace(Regex("[*_~#>]"), "").trim()
        .let { spoken ->
            val prefs = context.getSharedPreferences("readest_reader_v1", Context.MODE_PRIVATE)
            val from = prefs.getString("proofreadSource:$bookUri", null)
            val to = prefs.getString("proofreadTarget:$bookUri", null)
            if (!from.isNullOrBlank() && to != null) spoken.replace(from, to) else spoken
        }
    fun chapterSpeechText(startLine: Int): String {
        val nextLine = headings.firstOrNull { it.first > startLine }?.first ?: lines.size
        return speechTextFromLine(startLine.coerceIn(0, lines.size), nextLine.coerceIn(0, lines.size))
    }

    fun recordPositionHistory(fraction: Float) {
        val normalized = fraction.coerceIn(0f, 1f)
        val last = positionHistory.getOrNull(historyCursor)
        if (last == null || kotlin.math.abs(last - normalized) >= 0.008f) {
            val next = (positionHistory.take(historyCursor + 1) + normalized).takeLast(50)
            positionHistory = next
            historyCursor = next.lastIndex
            ReadestLocalStore.savePositionHistory(context, bookUri, next)
        }
    }
    val jumpToPosition: (Int) -> Unit = { requested ->
        val currentFraction = if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f
        recordPositionHistory(currentFraction)
        scope.launch { scroll.animateScrollTo(requested.coerceIn(0, scroll.maxValue)) }
    }
    val jumpToDocumentLine: (Int) -> Unit = { line ->
        scope.launch {
            // TOC navigation must use the block's document-space Y coordinate.
            // headingOffsets is measured inside the block wrapper and is only a
            // local offset; using it as a scroll target sent chapters back near 0.
            // In paged mode the authoritative navigation target is the first
            // rendered page containing the requested source line. The hidden
            // measurement column can have a different scroll coordinate after
            // page fragmentation, so never prefer its raw Y value in page mode.
            val pageIndex = pageLayout.indexOfFirst { page ->
                page.fragments.any { it.sourceLine == line }
            }.takeIf { it >= 0 } ?: pageLayout.indexOfFirst { page ->
                page.fragments.any { it.sourceLine >= line }
            }.takeIf { it >= 0 }
            val pageTarget = pageIndex?.let { pageStartOffsets.getOrNull(it) }

            // Large EPUB/MOBI/AZW3 books may need more than three seconds for
            // Compose to measure all blocks. Wait for the requested block, then
            // fall forward to the next measured block instead of silently
            // abandoning a valid TOC tap.
            val measuredTarget = withTimeoutOrNull(10_000L) {
                snapshotFlow { blockBounds[line]?.first }
                    .first { it != null }
            }
            val nextMeasuredBlock = documentChunkIndex.findBlockAtOrAfter(line)
                ?.let { block -> blockBounds[block.line]?.first }
            val target = if (pagingMode == "page") {
                pageTarget ?: measuredTarget ?: nextMeasuredBlock
            } else {
                measuredTarget ?: nextMeasuredBlock ?: pageTarget
            } ?: return@launch
            jumpToPosition(target.coerceIn(0, scroll.maxValue))
        }
    }
    LaunchedEffect(bookUri, initialLine, documentParsingComplete, pagingMode) {
        if (initialLine == null || !documentParsingComplete) return@LaunchedEffect
        val line = initialLine.coerceAtLeast(0)
        val anchorLine = documentChunkIndex.findBlockAtOrAfter(line)?.line ?: line
        // Wait for normal progress restoration first; otherwise it can overwrite
        // the search jump while the document is still being measured.
        snapshotFlow { restored }.first { it }
        val target = if (pagingMode == "page") {
            withTimeoutOrNull(15_000L) {
                snapshotFlow {
                    val index = pageLayout.indexOfFirst { page ->
                        page.fragments.any { it.sourceLine == line }
                    }.takeIf { it >= 0 } ?: pageLayout.indexOfFirst { page ->
                        page.fragments.any { it.sourceLine >= line }
                    }.takeIf { it >= 0 }
                    index?.let { pageStartOffsets.getOrNull(it) }
                }.first { it != null }
            }
        } else {
            withTimeoutOrNull(15_000L) {
                snapshotFlow { blockBounds[anchorLine]?.first }.first { it != null }
            }
        }
        if (target != null) {
            snapshotFlow { scroll.maxValue }.first { it > 0 || target == 0 }
            scroll.scrollTo(target.coerceIn(0, scroll.maxValue))
        }
    }
    val jumpToFraction: (Float) -> Unit = { fraction ->
        jumpToPosition((fraction.coerceIn(0f, 1f) * scroll.maxValue).roundToInt())
    }
    val turnPage: (Boolean) -> Unit = { forward ->
        val current = scroll.value
        val currentPageIndex = pageStartOffsets.indexOfLast { it <= current }.coerceAtLeast(0)
        val targetPageIndex = if (forward) currentPageIndex + 1 else currentPageIndex - 1
        val target = pageStartOffsets.getOrNull(targetPageIndex) ?: current
        if (pagingMode == "page" && !pageTurning && target != current) {
            pageTurning = true
            recordPositionHistory(if (scroll.maxValue > 0) current.toFloat() / scroll.maxValue else 0f)
            scope.launch {
                try {
                    if (pageAnimation == "none") {
                        pageOffset.snapTo(0f)
                        scroll.scrollTo(target)
                    } else {
                        // Keep each gesture to one viewport and serialize turns so
                        // rapid swipes cannot calculate from an intermediate position.
                        val direction = if (forward) -1f else 1f
                        pageOffset.animateTo(direction * pageWidthPx, animationSpec = androidx.compose.animation.core.tween(150))
                        scroll.scrollTo(target)
                        pageOffset.snapTo(-direction * pageWidthPx)
                        pageOffset.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(180))
                    }
                } finally {
                    pageOffset.snapTo(0f)
                    pageTurning = false
                }
            }
        }
    }
    val goToHistory: (Int) -> Unit = { index ->
        positionHistory.getOrNull(index)?.let { fraction ->
            historyCursor = index
            scope.launch { scroll.animateScrollTo((fraction * scroll.maxValue).roundToInt().coerceIn(0, scroll.maxValue)) }
        }
    }
    val ttsController = remember(bookUri, selectedTtsEngine) {
        ReaderTtsController(
            context = context,
            enginePackage = selectedTtsEngine,
            onStatus = { ttsStatus = it },
            onProgress = { done, total -> ttsProgress = done to total },
            onVoices = { available -> ttsVoices = available }
        )
    }
    fun speakFromLine(startLine: Int, chapterOnly: Boolean = false) {
        val safeLine = startLine.coerceIn(0, lines.size)
        val text = if (chapterOnly) chapterSpeechText(safeLine) else speechTextFromLine(safeLine)
        ttsController.speak(text.ifBlank { bookContent })
    }
    DisposableEffect(ttsController) { onDispose { ttsController.release() } }
    LaunchedEffect(selectedTtsEngine, ttsController) {
        ttsVoiceId = ttsPreferences.getString("ttsVoice:$bookUri", null)
        ttsPreferences.edit().putString("ttsEngine:$bookUri", selectedTtsEngine).apply()
    }
    LaunchedEffect(ttsVoiceId, ttsController) {
        ttsController.setVoice(ttsVoiceId)
        ttsPreferences.edit().putString("ttsVoice:$bookUri", ttsVoiceId).apply()
    }
    LaunchedEffect(ttsRate, ttsController) {
        ttsController.setRate(ttsRate)
        ttsPreferences.edit().putFloat("ttsRate:$bookUri", ttsRate).apply()
    }

    LaunchedEffect(timerRemainingSeconds) {
        if (timerRemainingSeconds > 0) {
            delay(1000)
            timerRemainingSeconds = (timerRemainingSeconds - 1).coerceAtLeast(0)
            if (timerRemainingSeconds == 0) {
                ttsController.stop()
                timerChapterEnd = false
            }
        }
    }
    LaunchedEffect(ttsStatus, timerChapterEnd) {
        if (timerChapterEnd && ttsStatus == "朗读完成") timerChapterEnd = false
    }

    LaunchedEffect(bookUri, scroll.maxValue, documentParsingComplete, initialPosition) {
        val savedFraction = ReadestLocalStore.progressFraction(context, bookUri)
        val legacyPosition = ReadestLocalStore.progress(context, bookUri)
        if (!restored && (initialPosition != null && documentParsingComplete || scroll.maxValue > 0 || (savedFraction == null && legacyPosition == 0) || savedFraction == 0f)) {
            if (initialPosition != null && (!documentParsingComplete || (initialPosition > 0 && scroll.maxValue == 0))) return@LaunchedEffect
            val fraction = if (initialPosition != null) 0f else savedFraction ?: if (scroll.maxValue > 0) {
                (legacyPosition.toFloat() / scroll.maxValue).coerceIn(0f, 1f)
            } else 0f
            if (initialPosition != null) scroll.scrollTo(initialPosition.coerceIn(0, scroll.maxValue))
            else scroll.scrollTo((fraction * scroll.maxValue).roundToInt().coerceIn(0, scroll.maxValue))
            restored = true
            if (positionHistory.isEmpty()) {
                positionHistory = listOf(fraction)
                historyCursor = 0
                ReadestLocalStore.savePositionHistory(context, bookUri, positionHistory)
            } else {
                historyCursor = positionHistory.lastIndex
            }
        }
    }
    LaunchedEffect(bookUri, restored) {
        if (restored) {
            snapshotFlow { scroll.value to scroll.maxValue }
                .distinctUntilChanged()
                .collect { (position, maxPosition) ->
                    ReadestLocalStore.saveProgress(context, bookUri, position)
                    ReadestLocalStore.saveProgressFraction(
                        context, bookUri,
                        if (maxPosition > 0) position.toFloat() / maxPosition else 0f
                    )
                }
            }
        }
    LaunchedEffect(bookUri, restored) {
        if (restored) {
            snapshotFlow { scroll.value to scroll.maxValue }
                .distinctUntilChanged()
                .collectLatest { (position, maxPosition) ->
                    delay(900)
                    if (maxPosition > 0 && scroll.value == position && scroll.maxValue == maxPosition) {
                        recordPositionHistory(position.toFloat() / maxPosition)
                    }
                }
        }
    }
    LaunchedEffect(bookUri, fontSize) { ReadestLocalStore.saveFontSize(context, bookUri, fontSize) }
    LaunchedEffect(bookUri, fontFamilyId) { ReadestLocalStore.saveFontFamily(context, bookUri, fontFamilyId) }
    LaunchedEffect(bookUri, pagingMode) { ReadestLocalStore.savePagingMode(context, bookUri, pagingMode) }
    LaunchedEffect(bookUri, pageAnimation) { ReadestLocalStore.savePageAnimation(context, bookUri, pageAnimation) }
    LaunchedEffect(bookUri, lineSpacing) { ReadestLocalStore.saveLineSpacing(context, bookUri, lineSpacing) }
    LaunchedEffect(bookUri, margin) { ReadestLocalStore.savePageMargin(context, bookUri, margin) }
    LaunchedEffect(bookUri, theme) { ReadestLocalStore.saveTheme(context, bookUri, theme) }
    LaunchedEffect(bookUri, paperTexture) { ReadestLocalStore.savePaperTexture(context, bookUri, paperTexture) }
    LaunchedEffect(bookUri, paperTextureOpacity) { ReadestLocalStore.savePaperTextureOpacity(context, bookUri, paperTextureOpacity) }
    LaunchedEffect(bookUri, paperTextureSize) { ReadestLocalStore.savePaperTextureSize(context, bookUri, paperTextureSize) }
    val originalWindowBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    LaunchedEffect(activity, brightness, brightnessCustomized) {
        activity?.window?.let { window ->
            val attributes = window.attributes
            // -1f means follow the phone's current system brightness.
            attributes.screenBrightness = if (brightnessCustomized) brightness.coerceIn(0.05f, 1f) else -1f
            window.attributes = attributes
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val attributes = window.attributes
                attributes.screenBrightness = originalWindowBrightness
                window.attributes = attributes
            }
        }
    }

    BackHandler(enabled = originalFormatOpen || selectionToolbarVisible || showInfo || searchOpen || panel != ReadestPanel.NONE) {
        when {
            originalFormatOpen -> originalFormatOpen = false
            selectionToolbarVisible -> selectionToolbarVisible = false
            showInfo -> showInfo = false
            searchOpen -> searchOpen = false
            panel != ReadestPanel.NONE -> panel = ReadestPanel.NONE
        }
    }

    MaterialTheme(colorScheme = readerColorScheme) {
    Box(Modifier.fillMaxSize().background(bg)) {
        ReadestPaperTextureOverlay(paperTexture, paperTextureOpacity, dark, paperTextureSize)
        AnimatedVisibility(
            visible = chromeVisible && panel == ReadestPanel.NONE,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .zIndex(3f).background(chromeBg).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            // Hide the top chrome immediately; an exit animation retains its whole
            // content layer over the document and looks like a delayed color patch.
            exit = ExitTransition.None
        ) {
            // Keep the toolbar surface inside the animated content. A background on
            // AnimatedVisibility's outer modifier survives until its exit transition
            // completes, leaving a stale color patch after the user hides the chrome.
            Box(Modifier.fillMaxWidth().background(chromeBg)) {
                Column {
        ReadestHeaderBar(
            title = bookTitle,
            contentColor = fg,
            backgroundColor = chromeBg,
            isBookmarked = bookmarks.any { kotlin.math.abs(it.position - scroll.value) < 36 },
            onBack = onBack,
            onToggleBookmark = {
                val current = scroll.value
                val existing = bookmarks.firstOrNull { kotlin.math.abs(it.position - current) < 36 }
                if (existing != null) {
                    bookmarks = bookmarks.filterNot { it.createdAt == existing.createdAt }
                } else {
                    val active = headings.filter { (i, _, _) -> (blockBounds[i]?.first ?: Int.MAX_VALUE) <= current }.lastOrNull()
                    val label = active?.third ?: ("阅读位置 " + (progress * 100).roundToInt() + "%")
                    bookmarks = (bookmarks + ReadestBookmark(label, current, System.currentTimeMillis())).sortedBy { it.position }
                }
                ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
            },
            onSearch = { searchOpen = true },
            onOpenToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },
            onOpenAnnotations = { sideTab = ReadestSideTab.ANNOTATIONS; panel = ReadestPanel.TOC },
            onOpenBookmarks = { sideTab = ReadestSideTab.BOOKMARKS; panel = ReadestPanel.TOC },
            onOpenFont = { panel = ReadestPanel.FONT },
            onOpenTheme = { panel = ReadestPanel.THEME },
            onShowInfo = { showInfo = true },
            onOpenOriginalFormat = if (originalHtml.isNullOrBlank() ||
                (originalFormat != "HTML" && originalFormat != "MD")) null
                else { { originalFormatOpen = true } }
        )
        HorizontalDivider(color = fg.copy(alpha = .025f))
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .padding(top = topChromeInset, bottom = bottomChromeInset)
                .pointerInput(panel, searchOpen, pagingMode, scroll.viewportSize, scroll.maxValue) {
                    // Use one gesture recognizer for both tap zones and horizontal swipes.
                    // Two competing pointerInput detectors can cancel each other: a tap
                    // detector waiting for up may consume/cancel the same gesture that the
                    // horizontal pager is trying to recognize.
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        var lastPosition = down.position
                        var totalDelta = Offset.Zero
                        var moved = false
                        var horizontalSwipe = false
                        var released = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                released = true
                                break
                            }

                            val delta = change.position - lastPosition
                            totalDelta += delta
                            lastPosition = change.position

                            if (!moved && totalDelta.getDistance() > viewConfiguration.touchSlop) {
                                moved = true
                                horizontalSwipe =
                                    kotlin.math.abs(totalDelta.x) > kotlin.math.abs(totalDelta.y) * 1.15f
                            }
                            if (horizontalSwipe) {
                                change.consume()
                            }
                        }

                        if (released && !searchOpen && !showInfo && !selectionToolbarVisible) {
                            if (horizontalSwipe && panel == ReadestPanel.NONE) {
                                val threshold = maxOf(48f, size.width * 0.12f)
                                if (pagingMode == "page" && kotlin.math.abs(totalDelta.x) >= threshold) {
                                    turnPage(totalDelta.x < 0f)
                                }
                            } else if (!moved) {
                                if (panel != ReadestPanel.NONE) {
                                    // A center tap backs out one layer: dismiss the
                                    // active feature panel and return to the reader toolbar.
                                    panel = ReadestPanel.NONE
                                    setReaderChromeVisible(true)
                                } else {
                                    val edge = size.width * 0.24f
                                    when {
                                        pagingMode == "page" && down.position.x <= edge -> turnPage(false)
                                        pagingMode == "page" && down.position.x >= size.width - edge -> turnPage(true)
                                        else -> setReaderChromeVisible(!chromeVisible)
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                pageWidthPx = with(density) { maxWidth.toPx() }
                val pageScrollLock = remember(pagingMode) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            // In page mode, stop vertical touch scrolling while keeping
                            // programmatic scrollTo available for horizontal page turns.
                            return if (pagingMode == "page" && kotlin.math.abs(available.y) > kotlin.math.abs(available.x)) {
                                Offset(0f, available.y)
                            } else Offset.Zero
                        }
                    }
                }
                // Establish the reading viewport first. Its outer insets reduce the
                // actual layout width/height before any text is measured, preventing
                // glyphs and line boxes from being laid out beyond the visible page.
                // Match Readest's reader architecture: a bounded page viewport,
                // with the document itself owning the vertical scroll range and
                // chrome rendered as independent overlays outside this viewport.
                // A fixed SectionInfo-style strip remains visible independently of toolbar state.
                // Match Readest's default 44px top margin band (SectionInfo).
                // The title lives in this page margin, not inside the toolbar.
                val chapterInfoHeight = headerBarHeight
                if (!chromeVisible && currentTopChapterTitle.isNotBlank()) {
                    Box(
                        Modifier.fillMaxWidth().height(chapterInfoHeight).align(Alignment.TopCenter),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            currentTopChapterTitle,
                            Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(horizontal = margin.dp),
                            color = fg.copy(alpha = .62f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start
                        )
                    }
                }
                Box(
                    Modifier.fillMaxSize()
                        // Reserve the chapter strip in both scroll and paged layouts.
                        .padding(top = chapterInfoHeight)
                        .clipToBounds()
                ) {
                    SelectionContainer(modifier = Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                // The selection layer must occupy the complete reading
                                // viewport. Otherwise it can measure to the document's
                                // visible height and clip the scrollable child.
                                .fillMaxSize()
                                .nestedScroll(pageScrollLock)
                                .verticalScroll(scroll, enabled = true)
                                .graphicsLayer {
                                    translationX = pageOffset.value
                                    // In page mode this full-document layer remains laid out
                                    // to measure every block, but the user sees only the
                                    // fixed-viewport fragment renderer below.
                                    alpha = if (pagingMode == "page") 0f else 1f
                                }
                                .padding(
                                    start = margin.dp,
                                    end = margin.dp,

                                )
                        ) {
                    // First perform one complete measurement pass so every source
                    // anchor has a stable height. After that, continuous-scroll
                    // mode keeps only the viewport plus a one-viewport buffer as
                    // real Compose content; off-screen blocks become height
                    // placeholders. This preserves ScrollState and source offsets
                    // while avoiding thousands of expensive text/layout nodes on
                    // every subsequent frame. Paged mode still measures the full
                    // document because its page map depends on those line boxes.
                    val viewportRenderingReady =
                        pagingMode != "page" &&
                            measurementRevision > 0 &&
                            blockBounds.size >= documentBlocks.size
                    val visibleContentTop = (scroll.value - viewport).coerceAtLeast(0)
                    val visibleContentBottom = scroll.value + viewport * 2

                    // Once every block has a measured position, binary-search the
                    // source-ordered bounds to find the viewport window. A single
                    // leading/trailing spacer preserves the document's scroll height,
                    // so off-screen blocks no longer need individual Compose nodes.
                    var renderStartIndex = 0
                    var renderEndIndex = documentBlocks.size
                    var canUseViewportRange = viewportRenderingReady && documentBlocks.isNotEmpty()
                    if (canUseViewportRange) {
                        var low = 0
                        var high = documentBlocks.size
                        while (low < high) {
                            val middle = (low + high) ushr 1
                            val bounds = blockBounds[documentBlocks[middle].line]
                            if (bounds == null) {
                                canUseViewportRange = false
                                break
                            }
                            if (bounds.second < visibleContentTop) low = middle + 1 else high = middle
                        }
                        if (canUseViewportRange) {
                            renderStartIndex = low.coerceIn(0, documentBlocks.lastIndex)
                            low = renderStartIndex
                            high = documentBlocks.size
                            while (low < high) {
                                val middle = (low + high) ushr 1
                                val bounds = blockBounds[documentBlocks[middle].line]
                                if (bounds == null) {
                                    canUseViewportRange = false
                                    break
                                }
                                if (bounds.first <= visibleContentBottom) low = middle + 1 else high = middle
                            }
                            if (canUseViewportRange) {
                                renderEndIndex = low.coerceIn(renderStartIndex + 1, documentBlocks.size)
                            }
                        }
                    }

                    if (canUseViewportRange) {
                        val firstBounds = blockBounds[documentBlocks[renderStartIndex].line]
                        if (firstBounds != null && firstBounds.first > 0) {
                            Spacer(
                                Modifier.height(
                                    with(density) { firstBounds.first.toDp() }
                                )
                            )
                        }
                    }

                    for (blockIndex in renderStartIndex until renderEndIndex) {
                        val block = documentBlocks[blockIndex]
                        Box(
                            Modifier.fillMaxWidth().onGloballyPositioned { coordinates ->
                                val top = coordinates.positionInParent().y.roundToInt()
                                val measuredBounds = top to (top + coordinates.size.height)
                                if (blockBounds[block.line] != measuredBounds) {
                                    blockBounds[block.line] = measuredBounds
                                    scheduleMeasurementRefresh()
                                }
                            }
                        ) {
                            ReadestDocumentBlock(
                                block, fontSize, lineSpacing, readerFontFamily, fg, annotations, headingOffsets,
                                maxBlockHeight = with(density) { viewport.coerceAtLeast(160).toDp() },
                                onParagraphLines = { measuredLines ->
                                    if (paragraphLineBounds[block.line] != measuredLines) {
                                        paragraphLineBounds[block.line] = measuredLines
                                        scheduleMeasurementRefresh()
                                    }
                                },
                                onLongPress = { excerpt, line, anchor ->
                                    selectedSpeakLine = line
                                    selectedExcerpt = excerpt.trim()
                                    selectionAnchor = anchor
                                    if (selectedExcerpt.isNotEmpty()) {
                                        selectionToolbarVisible = true
                                        setReaderChromeVisible(true)
                                        panel = ReadestPanel.NONE
                                    }
                                },
                                onAnnotationTap = { annotation, anchor ->
                                    selectedExcerpt = annotation.excerpt
                                    selectedSpeakLine = block.line
                                    selectionAnchor = anchor
                                    selectedAnnotationStyle = annotation.kind
                                    selectedAnnotationColor = annotation.color
                                    selectionToolbarVisible = true
                                    setReaderChromeVisible(true)
                                    panel = ReadestPanel.NONE
                                }
                            )
                        }
                    }

                    if (canUseViewportRange && renderEndIndex < documentBlocks.size) {
                        val lastVisibleBounds = blockBounds[documentBlocks[renderEndIndex - 1].line]
                        val lastDocumentBounds = blockBounds[documentBlocks.last().line]
                        if (lastVisibleBounds != null && lastDocumentBounds != null) {
                            val trailingHeight = (lastDocumentBounds.second - lastVisibleBounds.second).coerceAtLeast(0)
                            if (trailingHeight > 0) {
                                Spacer(
                                    Modifier.height(
                                        with(density) { trailingHeight.toDp() }
                                    )
                                )
                            }
                        }
                    }
                    }
                    if (pagingMode == "page") {
                        // Render only the fragments assigned to the active page.
                        // The invisible full-document layer above is measurement-only;
                        // it supplies real line boxes for every page before navigation.
                        SelectionContainer(modifier = Modifier.fillMaxSize()) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 680.dp)
                                    .padding(
                                        start = margin.dp,
                                        end = margin.dp,

                                    )
                            ) {
                                val visibleFragments = pageLayout.getOrNull(currentScreen - 1)?.fragments.orEmpty()
                                visibleFragments.forEach { fragment ->
                                    val block = documentChunkIndex.findBlockAtLine(fragment.sourceLine)
                                    if (block != null) {
                                        Box(Modifier.fillMaxWidth()) {
                                            ReadestDocumentBlock(
                                                block = block,
                                                fontSize = fontSize,
                                                lineSpacing = lineSpacing,
                                                fontFamily = readerFontFamily,
                                                foreground = fg,
                                                annotations = annotations,
                                                headingOffsets = headingOffsets,
                                                maxBlockHeight = with(density) {
                                                    viewport.coerceAtLeast(160).toDp()
                                                },
                                                fragment = fragment,
                                                onParagraphLines = {},
                                                onLongPress = { excerpt, line, anchor ->
                                                    selectedSpeakLine = line
                                                    selectedExcerpt = excerpt.trim()
                                                    selectionAnchor = anchor
                                                    if (selectedExcerpt.isNotEmpty()) {
                                                        selectionToolbarVisible = true
                                                        setReaderChromeVisible(true)
                                                        panel = ReadestPanel.NONE
                                                    }
                                                },
                                                onAnnotationTap = { annotation, anchor ->
                                                    selectedExcerpt = annotation.excerpt
                                                    selectedSpeakLine = block.line
                                                    selectionAnchor = anchor
                                                    selectedAnnotationStyle = annotation.kind
                                                    selectedAnnotationColor = annotation.color
                                                    selectionToolbarVisible = true
                                                    setReaderChromeVisible(true)
                                                    panel = ReadestPanel.NONE
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Page mode renders only the active page's measured fragments;
                    // the old next-page mask is intentionally removed.
                }
                }
            }
        }
    if (!chromeVisible && panel == ReadestPanel.NONE) {
        ReadestPageStatusBar(
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars),
            currentPage = currentScreen,
            totalPages = totalScreens,
            backgroundColor = bg,
            contentColor = fg,
        )
    }
    val showProgressBand = chromeVisible && panel == ReadestPanel.NONE
    val remainingMinutes = if (progress >= 1f) 0 else
        kotlin.math.ceil(characterCount * (1f - progress) / 450f).toInt().coerceAtLeast(1)
    AnimatedVisibility(
        visible = showProgressBand,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .zIndex(2f).padding(bottom = 8.dp + navigationBarReserve),
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
            ReadestReadingProgressBand(
                progress = progress,
                remainingMinutes = remainingMinutes,
                backgroundColor = bg,
                contentColor = fg,
                onClick = { panel = ReadestPanel.PROGRESS }
            )
        }
    }
    val showFooterPanel = panel == ReadestPanel.FONT || panel == ReadestPanel.THEME ||
        panel == ReadestPanel.PROGRESS || panel == ReadestPanel.SPEAK
    AnimatedVisibility(
        visible = showFooterPanel,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .zIndex(2f).padding(bottom = navigationBarReserve),
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        Box(Modifier.fillMaxWidth()) {
        ReadestFooterPanel(backgroundColor = bg, contentColor = fg) {
            when (panel) {
                ReadestPanel.FONT -> ReadestFontSettingsPanel(
                    fontSize = fontSize,
                    lineSpacing = lineSpacing,
                    margin = margin,
                    fontFamily = fontFamilyId,
                    fontPreviewFamily = readerFontFamily,
                    pagingMode = pagingMode,
                    pageAnimation = pageAnimation,
                    onFontSizeChange = { fontSize = it },
                    onLineSpacingChange = { lineSpacing = it },
                    onMarginChange = { margin = it },
                    onFontFamilyChange = { fontFamilyId = it },
                    onPagingModeChange = { pagingMode = it },
                    onPageAnimationChange = { pageAnimation = it }
                )
                ReadestPanel.THEME -> ReadestThemeSettingsPanel(
                    theme = theme,
                    brightness = brightness,
                    dark = dark,
                    paperTexture = paperTexture,
                    paperTextureOpacity = paperTextureOpacity,
                    paperTextureSize = paperTextureSize,
                    onThemeChange = { theme = it },
                    onBrightnessChange = {
                        brightness = it
                        brightnessCustomized = true
                        ReadestLocalStore.saveBrightness(context, bookUri, it)
                    },
                    onPaperTextureChange = { paperTexture = it },
                    onPaperTextureOpacityChange = { paperTextureOpacity = it },
                    onPaperTextureSizeChange = { paperTextureSize = it }
                )
                ReadestPanel.PROGRESS -> ReadestProgressSettingsPanel(
                    progress = progress,
                    currentChapter = currentChapter,
                    canPreviousPage = scroll.value > 0,
                    canNextPage = scroll.value < scroll.maxValue,
                    canPreviousChapter = currentChapterIndex > 0,
                    canNextChapter = chapterPositions.isNotEmpty() &&
                        (currentChapterIndex < chapterPositions.lastIndex),
                    onSeek = jumpToFraction,
                    onPreviousPage = {
                        val index = pageStartOffsets.indexOfLast { it <= scroll.value }.coerceAtLeast(0)
                        pageStartOffsets.getOrNull(index - 1)?.let(jumpToPosition)
                    },
                    onNextPage = {
                        val index = pageStartOffsets.indexOfLast { it <= scroll.value }.coerceAtLeast(0)
                        pageStartOffsets.getOrNull(index + 1)?.let(jumpToPosition)
                    },
                    onPreviousChapter = { chapterPositions.getOrNull(currentChapterIndex - 1)?.second?.let(jumpToPosition) },
                    onNextChapter = {
                        val nextIndex = if (currentChapterIndex < 0) 0 else currentChapterIndex + 1
                        chapterPositions.getOrNull(nextIndex)?.second?.let(jumpToPosition)
                    },
                )
                ReadestPanel.SPEAK -> ReadestSpeakSettingsPanel(
                    status = ttsStatus,
                    progress = ttsProgress,
                    rate = ttsRate,
                    voices = ttsVoices,
                    selectedVoiceId = ttsVoiceId,
                    engines = ttsEngines,
                    selectedEngine = selectedTtsEngine,
                    onRateChange = { ttsRate = it },
                    onVoiceChange = { ttsVoiceId = it },
                    onEngineChange = { selectedTtsEngine = it },
                    onOpenVoicePicker = { voicePickerOpen = true },
                    onPlayFromBeginning = { speakFromLine(0) },
                    onPlayFromChapter = { speakFromLine(activeHeadingLine ?: 0, chapterOnly = true) },
                    onPlayFromCurrent = { speakFromLine(currentReadLine) },
                    onPlayFromSelection = { if (selectedSpeakLine >= 0) speakFromLine(selectedSpeakLine) },
                    selectionAvailable = selectedSpeakLine >= 0,
                    selectionLabel = if (selectedSpeakLine >= 0) "已选第 ${selectedSpeakLine + 1} 行" else "长按正文段落选择起读位置",
                    onPause = { ttsController.pause() },
                    onResume = { ttsController.resume() },
                    onStop = { ttsController.stop(); timerRemainingSeconds = 0; timerChapterEnd = false },
                    onRetry = { ttsController.retry() },
                    timerLabel = when {
                        timerChapterEnd -> "本章结束后关闭"
                        timerRemainingSeconds > 0 -> "剩余 " + (timerRemainingSeconds / 60) + ":" + (timerRemainingSeconds % 60).toString().padStart(2, '0')
                        else -> "未设置"
                    },
                    onOpenTimer = { timerSheetOpen = true }
                )
                else -> Unit
            }
        }
        }
    }

    if (voicePickerOpen) {
        ReadestVoicePickerDialog(
            voices = ttsVoices,
            selectedVoiceId = ttsVoiceId,
            favoriteIds = favoriteVoiceIds,
            pinnedIds = pinnedVoiceIds,
            backgroundColor = bg,
            foregroundColor = fg,
            dark = dark,
            paperTexture = paperTexture,
            paperTextureOpacity = paperTextureOpacity,
            paperTextureSize = paperTextureSize,
            onFavoriteChange = { id ->
                val updated = if (id in favoriteVoiceIds) favoriteVoiceIds - id else favoriteVoiceIds + id
                favoriteVoiceIds = updated
                ttsPreferences.edit().putStringSet(
                    "ttsVoiceFavorites:${selectedTtsEngine ?: "default"}", updated
                ).apply()
            },
            onPinChange = { id ->
                val updated = if (id in pinnedVoiceIds) pinnedVoiceIds - id else pinnedVoiceIds + id
                pinnedVoiceIds = updated
                ttsPreferences.edit().putStringSet(
                    "ttsVoicePinned:${selectedTtsEngine ?: "default"}", updated
                ).apply()
            },
            onPreview = { ttsController.previewVoice(it) },
            onSelect = {
                ttsVoiceId = it
                voicePickerOpen = false
            },
            onDismiss = { voicePickerOpen = false }
        )
    }

        AnimatedVisibility(
            visible = chromeVisible && panel == ReadestPanel.NONE,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .zIndex(3f).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            Box(Modifier.fillMaxWidth()) {
            ReadestMobileFooterBar(
            selectedPanel = panel,
            backgroundColor = chromeBg,
            contentColor = fg,
            onToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },
            onColor = { panel = if (panel == ReadestPanel.THEME) ReadestPanel.NONE else ReadestPanel.THEME },
            onProgress = { panel = if (panel == ReadestPanel.PROGRESS) ReadestPanel.NONE else ReadestPanel.PROGRESS },
            onFont = { panel = if (panel == ReadestPanel.FONT) ReadestPanel.NONE else ReadestPanel.FONT },
            onSpeak = { panel = if (panel == ReadestPanel.SPEAK) ReadestPanel.NONE else ReadestPanel.SPEAK }
            )
            }
        }

    if (panel == ReadestPanel.TOC || panel == ReadestPanel.BOOKMARKS) {
        ReadestSidePanel(
            title = bookTitle,
            format = bookFormat.ifBlank { "文档" },
            author = bookAuthor,
            coverPath = bookCoverPath,
            backgroundColor = bg,
            contentColor = fg,
            selectedTab = sideTab,
            headings = headings,
            bookmarks = bookmarks,
            annotations = annotations,
            searchLines = lines,
            activeHeadingLine = activeHeadingLine,
            currentPosition = scroll.value,
            maxPosition = scroll.maxValue,
            chapterPositions = chapterPositions,
            onJumpToCurrent = {
                panel = ReadestPanel.NONE
                jumpToPosition(scroll.value)
            },
            onTabChange = { sideTab = it },
            onClose = { panel = ReadestPanel.NONE },
            onJump = { position ->
                if (sideTab == ReadestSideTab.TOC) {
                    // EPUB headings may be measured a moment after the TOC is
                    // opened. Wait for the real document coordinate instead of
                    // estimating with lineNumber * 60, which can land in the
                    // wrong paragraph or appear not to navigate at all.
                    panel = ReadestPanel.NONE
                    jumpToDocumentLine(position)
                } else {
                    panel = ReadestPanel.NONE
                    jumpToPosition(position.coerceIn(0, scroll.maxValue))
                }
            },
            onDeleteBookmark = { item ->
                bookmarks = bookmarks.filterNot { it.createdAt == item.createdAt }
                ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
            },
            onDeleteAnnotation = { item ->
                annotations = annotations.filterNot { it.createdAt == item.createdAt }
                ReadestLocalStore.saveAnnotations(context, bookUri, annotations)
            },
            onEditAnnotation = { item ->
                selectedExcerpt = item.excerpt
                annotationNote = item.note
                annotationNoteDialog = true
            },
            onJumpToLine = { line ->
                panel = ReadestPanel.NONE
                jumpToDocumentLine(line)
            }
        )
    }


    if (selectionToolbarVisible && selectedExcerpt.isNotBlank()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val toolbarTop = (selectionAnchor.y - with(density) { 152.dp.roundToPx() }).coerceAtLeast(with(density) { 8.dp.roundToPx() })
        Popup(
            alignment = Alignment.TopStart,
            offset = IntOffset(with(density) { 12.dp.roundToPx() }, toolbarTop),
            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
        ) {
        ReadestSelectionToolbar(
            modifier = Modifier.width(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 24.dp),
            backgroundColor = chromeBg,
            contentColor = fg,
            selectedStyle = selectedAnnotationStyle,
            selectedColor = selectedAnnotationColor,
            onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Readest selection", selectedExcerpt))
                Toast.makeText(context, "已复制选中文字", Toast.LENGTH_SHORT).show()
                selectionToolbarVisible = false
            },
            onDelete = {
                val before = annotations.size
                annotations = annotations.filterNot { it.excerpt == selectedExcerpt }
                ReadestLocalStore.saveAnnotations(context, bookUri, annotations)
                Toast.makeText(context, if (before == annotations.size) "该选区尚无标注" else "已删除标注", Toast.LENGTH_SHORT).show()
                selectionToolbarVisible = false
            },
            onEdit = {
                annotationNote = annotations.firstOrNull { it.excerpt == selectedExcerpt }?.note.orEmpty()
                annotationNoteDialog = true
            },
            onSearch = { searchQuery = selectedExcerpt; searchOpen = true; selectionToolbarVisible = false },
            onDictionary = {
                val url = "https://en.wiktionary.org/wiki/" + Uri.encode(selectedExcerpt.trim())
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                selectionToolbarVisible = false
            },
            onTranslate = {
                val url = "https://translate.google.com/?sl=auto&tl=zh-CN&text=" + Uri.encode(selectedExcerpt)
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                selectionToolbarVisible = false
            },
            onSpeak = {
                ttsController.speak(selectedExcerpt)
                selectionToolbarVisible = false
            },
            onProofread = { proofreadReplacement = selectedExcerpt; proofreadDialog = true },
            onStyleChange = { style -> selectedAnnotationStyle = style },
            onColorChange = { color ->
                selectedAnnotationColor = color
                val existing = annotations.firstOrNull { it.excerpt == selectedExcerpt }
                val item = ReadestAnnotation(
                    excerpt = selectedExcerpt,
                    position = (blockBounds[selectedSpeakLine]?.first ?: scroll.value).coerceAtLeast(0),
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    kind = selectedAnnotationStyle,
                    color = color,
                    note = existing?.note.orEmpty()
                )
                annotations = (annotations.filterNot { it.excerpt == selectedExcerpt } + item).sortedByDescending { it.createdAt }
                ReadestLocalStore.saveAnnotations(context, bookUri, annotations)
                Toast.makeText(context, "已添加" + selectedAnnotationStyle, Toast.LENGTH_SHORT).show()
                selectionToolbarVisible = false
            }
        )
        }
    }

    if (annotationNoteDialog) {
        AlertDialog(
            onDismissRequest = { annotationNoteDialog = false },
            containerColor = chromeBg, titleContentColor = fg, textContentColor = fg,
            title = { Text("添加笔记 / 批注") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedExcerpt, maxLines = 4, overflow = TextOverflow.Ellipsis,
                        color = fg)
                    OutlinedTextField(
                        value = annotationNote, onValueChange = { annotationNote = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 3,
                        placeholder = { Text("写下这段文字带给你的想法…") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val existing = annotations.firstOrNull { it.excerpt == selectedExcerpt }
                    val item = ReadestAnnotation(
                        excerpt = selectedExcerpt,
                        position = existing?.position ?: (blockBounds[selectedSpeakLine]?.first ?: scroll.value).coerceAtLeast(0),
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        kind = existing?.kind ?: selectedAnnotationStyle,
                        color = existing?.color ?: selectedAnnotationColor,
                        note = annotationNote.trim()
                    )
                    annotations = (annotations.filterNot { it.excerpt == selectedExcerpt } + item).sortedByDescending { it.createdAt }
                    ReadestLocalStore.saveAnnotations(context, bookUri, annotations)
                    annotationNoteDialog = false
                    selectionToolbarVisible = false
                    Toast.makeText(context, "笔记已保存", Toast.LENGTH_SHORT).show()
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { annotationNoteDialog = false }) { Text("取消") } }
        )
    }

    if (proofreadDialog) {
        AlertDialog(
            onDismissRequest = { proofreadDialog = false },
            containerColor = chromeBg, titleContentColor = fg, textContentColor = fg,
            title = { Text("校对替换规则") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("将选中文字在朗读时替换为：", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = proofreadReplacement, onValueChange = { proofreadReplacement = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 2
                    )
                    Text("此规则仅影响本书朗读，不修改原始书籍文件。", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    context.getSharedPreferences("readest_reader_v1", Context.MODE_PRIVATE).edit()
                        .putString("proofreadSource:$bookUri", selectedExcerpt)
                        .putString("proofreadTarget:$bookUri", proofreadReplacement).apply()
                    proofreadDialog = false
                    selectionToolbarVisible = false
                    Toast.makeText(context, "朗读校对规则已保存", Toast.LENGTH_SHORT).show()
                }) { Text("保存规则") }
            },
            dismissButton = { TextButton(onClick = { proofreadDialog = false }) { Text("取消") } }
        )
    }

    if (timerSheetOpen) {
        ReadestSleepTimerSheet(
            backgroundColor = bg,
            contentColor = fg,
            selectedMinutes = if (timerRemainingSeconds > 0) (timerRemainingSeconds / 60).coerceAtLeast(1) else 0,
            chapterEndEnabled = timerChapterEnd,
            onSelectMinutes = { minutes ->
                timerChapterEnd = false
                timerRemainingSeconds = minutes * 60
                timerSheetOpen = false
            },
            onChapterEnd = {
                timerRemainingSeconds = 0
                timerChapterEnd = true
                timerSheetOpen = false
                val startLine = currentReadLine
                if (ttsStatus == "正在朗读" || ttsStatus == "已暂停") speakFromLine(startLine, chapterOnly = true)
            },
            onCancel = {
                timerRemainingSeconds = 0
                timerChapterEnd = false
                timerSheetOpen = false
            },
            onDismiss = { timerSheetOpen = false }
        )
    }

    if (searchOpen) {
        AlertDialog(onDismissRequest = { searchOpen = false }, containerColor = chromeBg, titleContentColor = fg, textContentColor = fg, title = { Text("搜索正文") },
            text = {
                Column {
                    OutlinedTextField(searchQuery, { searchQuery = it }, singleLine = true, placeholder = { Text("输入要查找的文字") })
                    val matches = if (searchQuery.isBlank()) emptyList() else lines.mapIndexedNotNull { i, line ->
                        if (line.contains(searchQuery, true)) i to line.trim() else null
                    }.take(25)
                    matches.forEach { (index, line) ->
                        TextButton(onClick = {
                            searchOpen = false
                            jumpToDocumentLine(index)
                        }) { Text(line.take(70), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                    if (searchQuery.isNotBlank() && matches.isEmpty()) Text("没有找到匹配内容")
                }
            },
            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("完成") } })
    } 
    if (originalFormatOpen && !originalHtml.isNullOrBlank()) {
        ReadestOriginalFormatDialog(
            title = bookTitle,
            html = originalHtml,
            baseUri = bookUri,
            backgroundColor = bg,
            contentColor = fg,
            onDismiss = { originalFormatOpen = false }
        )
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            containerColor = chromeBg, titleContentColor = fg, textContentColor = fg,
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
}


@Composable
private fun ReadestSelectionToolbar(
    modifier: Modifier = Modifier,
    backgroundColor: Color,
    contentColor: Color,
    selectedStyle: String,
    selectedColor: String,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onSearch: () -> Unit,
    onDictionary: () -> Unit,
    onTranslate: () -> Unit,
    onSpeak: () -> Unit,
    onProofread: () -> Unit,
    onStyleChange: (String) -> Unit,
    onColorChange: (String) -> Unit
) {
    val colors = listOf("#F46B70", "#F7D34A", "#42D98B", "#559CF2", "#A889F5")
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        color = backgroundColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 12.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, contentColor.copy(alpha = .18f))
    ) {
        Column(Modifier.padding(horizontal = 7.dp, vertical = 7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                ReadestSelectionAction(Icons.Outlined.ContentCopy, "复制", contentColor, onCopy)
                ReadestSelectionAction(Icons.Outlined.DeleteOutline, "删除标注", contentColor, onDelete)
                ReadestSelectionAction(Icons.Outlined.EditNote, "笔记", contentColor, onEdit)
                ReadestSelectionAction(Icons.Outlined.Search, "搜索", contentColor, onSearch)
                ReadestSelectionAction(Icons.Outlined.MenuBook, "词典", contentColor, onDictionary)
                ReadestSelectionAction(Icons.Outlined.Translate, "翻译", contentColor, onTranslate)
                ReadestSelectionAction(Icons.Outlined.Headphones, "朗读", contentColor, onSpeak)
                ReadestSelectionAction(Icons.Outlined.Build, "校对", contentColor, onProofread)
            }
            HorizontalDivider(Modifier.padding(vertical = 5.dp), color = contentColor.copy(alpha = .18f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                ReadestSelectionStyle("A", "高亮", selectedStyle == "高亮", contentColor, onStyleChange)
                ReadestSelectionStyle("A", "下划线", selectedStyle == "下划线", contentColor, onStyleChange)
                ReadestSelectionStyle("A", "波浪线", selectedStyle == "波浪线", contentColor, onStyleChange)
                ReadestSelectionStyle("笔", "笔记", selectedStyle == "笔记", contentColor, onStyleChange)
                Spacer(Modifier.width(5.dp))
                colors.forEach { color ->
                    Box(
                        Modifier.size(32.dp).background(Color(android.graphics.Color.parseColor(color)), androidx.compose.foundation.shape.CircleShape)
                            .clickable { onColorChange(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedColor.equals(color, true)) Icon(Icons.Outlined.Check, null,
                            tint = Color.Black, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadestSelectionAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, contentColor: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp),
            tint = contentColor)
    }
}

@Composable
private fun ReadestSelectionStyle(label: String, style: String, selected: Boolean, contentColor: Color, onClick: (String) -> Unit) {
    Surface(
        modifier = Modifier.size(34.dp).clickable { onClick(style) },
        shape = androidx.compose.foundation.shape.CircleShape,
        color = if (selected) contentColor.copy(alpha = .16f) else contentColor.copy(alpha = .055f),
        border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, contentColor.copy(alpha = .65f))
            else androidx.compose.foundation.BorderStroke(1.dp, contentColor.copy(alpha = .22f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                color = contentColor)
        }
    }
}


private fun readestCssColor(value: String?, fallback: Color): Color {
    if (value.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(fallback)
}

private fun readestCssFontFamily(value: String?, fontFilePath: String? = null): androidx.compose.ui.text.font.FontFamily? {
    if (!fontFilePath.isNullOrBlank()) {
        val fontFile = java.io.File(fontFilePath)
        if (fontFile.isFile && fontFile.length() in 1..(8L * 1024L * 1024L)) {
            val embedded = runCatching {
                androidx.compose.ui.text.font.FontFamily(
                    androidx.compose.ui.text.font.Font(fontFile, weight = FontWeight.Normal)
                )
            }.getOrNull()
            if (embedded != null) return embedded
        }
    }
    return when (value) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "sans-serif" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "monospace" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> null
    }
}

@Composable
private fun ReadestDocumentBlock(
    block: ReadestMarkdownBlock,
    fontSize: Float,
    lineSpacing: Float,
    fontFamily: FontFamily,
    foreground: Color,
    annotations: List<ReadestAnnotation>,
    headingOffsets: SnapshotStateMap<Int, Int>,
    maxBlockHeight: androidx.compose.ui.unit.Dp,
    fragment: ReadestBlockFragment? = null,
    onParagraphLines: (List<ReadestMeasuredLine>) -> Unit,
    onLongPress: (String, Int, IntOffset) -> Unit,
    onAnnotationTap: (ReadestAnnotation, IntOffset) -> Unit
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val typography = ReadestTypographyMetrics.from(fontSize, lineSpacing)
    val lineHeight = typography.bodyLineHeight.sp
    // Text-based blocks use the same normalized text coordinate space in
    // measurement and rendering. Code keeps its literal source, including newlines.
    val measuredKind = when (block.type) {
        ReadestBlockType.PARAGRAPH -> ReadestMeasuredBlockKind.PARAGRAPH
        ReadestBlockType.HEADING -> ReadestMeasuredBlockKind.HEADING
        ReadestBlockType.QUOTE -> ReadestMeasuredBlockKind.QUOTE
        ReadestBlockType.BULLET, ReadestBlockType.NUMBERED -> ReadestMeasuredBlockKind.LIST_ITEM
        ReadestBlockType.CODE -> ReadestMeasuredBlockKind.CODE
        else -> null
    }
    val sourceDisplayText = if (block.type == ReadestBlockType.CODE) block.text else readestInlineText(block.text).text
    val textFragment = fragment?.takeIf {
        it.sourceLine == block.line && it.kind == measuredKind && measuredKind != null
    }
    val fragmentText = textFragment?.let { range ->
        val start = range.startOffset.coerceIn(0, sourceDisplayText.length)
        val end = range.endOffset.coerceIn(start, sourceDisplayText.length)
        sourceDisplayText.substring(start, end)
    } ?: sourceDisplayText
    val reportMeasuredLines: (androidx.compose.ui.text.TextLayoutResult) -> Unit = { layout ->
        if (fragment == null) {
            onParagraphLines((0 until layout.lineCount).map { index ->
                ReadestMeasuredLine(
                    startOffset = layout.getLineStart(index),
                    endOffset = layout.getLineEnd(index),
                    heightPx = (layout.getLineBottom(index) - layout.getLineTop(index)).roundToInt().coerceAtLeast(1),
                    topInBlockPx = layout.getLineTop(index).roundToInt()
                )
            })
        }
    }
    var blockAnchor by remember(block.line) { mutableStateOf(IntOffset.Zero) }
    Box(Modifier.fillMaxWidth()
        .pointerInput(block.text, block.line) {
            detectTapGestures(
                onTap = {
                    val matched = annotations.firstOrNull { it.excerpt.isNotBlank() && block.text.contains(it.excerpt, ignoreCase = true) }
                    if (matched != null) onAnnotationTap(matched, blockAnchor)
                },
                onLongPress = {
                    onLongPress(block.text.ifBlank { block.rows.joinToString(" · ") { it.joinToString(" / ") } }, block.line, blockAnchor)
                }
            )
        }
        .onGloballyPositioned {
            // Only the measurement layer has document-wide coordinates. A
            // visible page fragment is positioned locally within its page and
            // must not overwrite TOC/chapter anchors.
            if (fragment == null) {
                headingOffsets[block.line] = it.positionInParent().y.roundToInt()
            }
            blockAnchor = IntOffset(it.positionInRoot().x.roundToInt(), it.positionInRoot().y.roundToInt())
        }
    ) {
    when (block.type) {
        ReadestBlockType.HEADING -> {
            val size = typography.headingFontSize(block.level)
            Text(
                readestInlineText(fragmentText),
                Modifier.fillMaxWidth().padding(
                    top = if (textFragment?.continuesFromPreviousPage == true) 0.dp else typography.headingTopGap(block.level).dp,
                    bottom = if (textFragment?.continuesOnNextPage == true) 0.dp else typography.paragraphGapDp.dp
                ),
                onTextLayout = reportMeasuredLines,
                color = foreground, fontSize = size.sp, fontWeight = FontWeight.Bold, lineHeight = (size * lineSpacing).sp,
                fontFamily = fontFamily, textAlign = TextAlign.Justify
            )
        }
        ReadestBlockType.PARAGRAPH -> Text(
            readestAnnotatedText(fragmentText, annotations),
            Modifier.fillMaxWidth().padding(
                // Reflowable formats share one paragraph rhythm; source CSS margins
                // and font declarations must not make EPUB/MOBI/AZW3/TXT/MD drift apart.
                top = 0.dp,
                bottom = if (textFragment?.continuesOnNextPage == true) 0.dp else typography.paragraphGapDp.dp
            ),
            onTextLayout = reportMeasuredLines,
            color = foreground, fontSize = fontSize.sp, lineHeight = (fontSize * lineSpacing).sp,
            fontFamily = fontFamily, textAlign = TextAlign.Justify, letterSpacing = 0.12.sp
        )
        ReadestBlockType.QUOTE -> Surface(Modifier.fillMaxWidth().padding(bottom = if (textFragment?.continuesOnNextPage == true) 0.dp else typography.quoteGapDp.dp),
            color = foreground.copy(alpha = .055f), shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)) {
            Row(Modifier.padding(13.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.width(3.dp).height(28.dp).background(foreground.copy(alpha = .45f), RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(12.dp))
                Text(
                    readestInlineText(fragmentText),
                    Modifier.weight(1f),
                    onTextLayout = reportMeasuredLines,
                    color = foreground.copy(alpha = .82f),
                    fontSize = fontSize.sp,
                    lineHeight = lineHeight,
                    fontFamily = fontFamily,
                    letterSpacing = 0.12.sp
                )
            }
        }
        ReadestBlockType.BULLET, ReadestBlockType.NUMBERED -> Row(
            Modifier.fillMaxWidth().padding(start = (5 + block.depth * 18).dp, end = 2.dp, bottom = typography.listGapDp.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                if (textFragment?.continuesFromPreviousPage == true) "" else if (block.type == ReadestBlockType.BULLET) "•" else block.level.toString() + ".",
                Modifier.width(25.dp),
                color = foreground.copy(alpha = .72f),
                fontSize = fontSize.sp,
                lineHeight = lineHeight,
                fontFamily = fontFamily
            )
            Text(
                readestInlineText(fragmentText),
                Modifier.weight(1f),
                onTextLayout = reportMeasuredLines,
                color = foreground,
                fontSize = fontSize.sp,
                lineHeight = lineHeight,
                fontFamily = fontFamily,
                letterSpacing = 0.12.sp
            )
        }
        ReadestBlockType.CODE -> Surface(Modifier.fillMaxWidth().padding(vertical = 10.dp),
            color = foreground.copy(alpha = .07f), shape = RoundedCornerShape(10.dp)) {
            Text(fragmentText, Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
                onTextLayout = reportMeasuredLines,
                color = foreground.copy(alpha = .9f),
                fontSize = (fontSize - 3).coerceAtLeast(11f).sp, lineHeight = ((fontSize - 3).coerceAtLeast(11f) * lineSpacing).sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        }
        ReadestBlockType.RULE -> HorizontalDivider(Modifier.padding(vertical = 18.dp), color = foreground.copy(alpha = .2f))
        ReadestBlockType.IMAGE -> {
            val imagePath = block.imagePath
            val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = imagePath) {
                value = withContext(Dispatchers.IO) {
                    if (imagePath.isNullOrBlank()) null else runCatching {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(imagePath, bounds)
                        val maxDimension = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                        val sample = (maxDimension / 1800).coerceAtLeast(1)
                        val options = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeFile(imagePath, options)?.asImageBitmap()
                    }.getOrNull()
                }
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = block.text.ifBlank { "EPUB 图片" },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(vertical = 12.dp),
                    contentScale = ContentScale.Fit
                )
            } else if (block.text.isNotBlank()) {
                Text(block.text, Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    color = foreground.copy(alpha = .65f), fontSize = (fontSize - 2).sp)
            }
        }
        ReadestBlockType.TABLE -> {
            // Keep table columns readable instead of squeezing every cell into
            // the viewport; wide tables scroll horizontally inside the text area.
            val columnCount = block.rows.maxOfOrNull { it.size } ?: 0
            val cellFontSize = (fontSize - 2).coerceAtLeast(11f)
            val columnWidths = remember(block.rows, cellFontSize) {
                (0 until columnCount).map { column ->
                    val longest = block.rows.maxOfOrNull { it.getOrNull(column)?.length ?: 0 } ?: 0
                    ((longest * cellFontSize * .54f + 28f).coerceIn(116f, 240f)).dp
                }
            }
            val tableWidth = columnWidths.fold(0.dp) { total, width -> total + width }
            // Measure table rows independently so long tables participate in the
            // same page-fragment flow as paragraphs instead of becoming nested
            // vertically-scrollable islands inside a single reading page.
            val measuredTableRows = remember(block.line) {
                androidx.compose.runtime.mutableStateMapOf<Int, ReadestMeasuredLine>()
            }
            val visibleRowIndices = if (fragment?.kind == ReadestMeasuredBlockKind.TABLE) {
                (fragment.firstLineIndex until fragment.endLineIndexExclusive).toList()
            } else block.rows.indices.toList()
            Column(
                Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(
                        top = if (fragment?.continuesFromPreviousPage == true) 0.dp else typography.tableGapDp.dp,
                        bottom = if (fragment?.continuesOnNextPage == true) 0.dp else typography.tableGapDp.dp
                    )
            ) {
                visibleRowIndices.forEach { rowIndex ->
                    val row = block.rows.getOrNull(rowIndex) ?: return@forEach
                    Row(
                        Modifier.width(tableWidth + 16.dp)
                            .onGloballyPositioned { coordinates ->
                                if (fragment == null) {
                                    measuredTableRows[rowIndex] = ReadestMeasuredLine(
                                        startOffset = rowIndex,
                                        endOffset = rowIndex + 1,
                                        heightPx = coordinates.size.height.coerceAtLeast(1),
                                        topInBlockPx = (
                                            coordinates.positionInParent().y +
                                                with(density) { 10.dp.toPx() }
                                            ).roundToInt()
                                    )
                                    onParagraphLines(measuredTableRows.values.sortedBy { it.startOffset })
                                }
                            }
                            .background(if (rowIndex == 0) foreground.copy(alpha = .08f) else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                    ) {
                        for (column in 0 until columnCount) {
                            Text(
                                readestAnnotatedText(row.getOrNull(column).orEmpty(), annotations),
                                Modifier.width(columnWidths[column]).padding(end = 8.dp),
                                color = foreground,
                                fontSize = cellFontSize.sp,
                                fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                                lineHeight = (cellFontSize * lineSpacing).sp,
                                fontFamily = fontFamily
                            )
                        }
                    }
                    HorizontalDivider(Modifier.width(tableWidth + 16.dp), color = foreground.copy(alpha = .12f))
                }
            }
        }
    }
    }
}


private fun readestAnnotatedText(source: String, annotations: List<ReadestAnnotation>): androidx.compose.ui.text.AnnotatedString {
    val base = readestInlineText(source)
    return androidx.compose.ui.text.buildAnnotatedString {
        append(base)
        annotations.forEach { annotation ->
            val start = base.text.indexOf(annotation.excerpt, ignoreCase = true)
            if (start >= 0 && annotation.excerpt.isNotEmpty()) {
                val end = (start + annotation.excerpt.length).coerceAtMost(base.length)
                val markColor = runCatching { Color(android.graphics.Color.parseColor(annotation.color)) }
                    .getOrDefault(Color(0xFFF7D34A))
                when (annotation.kind) {
                    "下划线", "波浪线" -> addStyle(
                        androidx.compose.ui.text.SpanStyle(
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            color = markColor
                        ), start, end
                    )
                    else -> addStyle(
                        androidx.compose.ui.text.SpanStyle(background = markColor.copy(alpha = .38f)),
                        start, end
                    )
                }
            }
        }
    }
}

// Shared immutable matcher: this renderer calls readestInlineText repeatedly for
// every paragraph and again during layout. Compiling the same expression per block
// created avoidable allocation/CPU pressure on large books and toolbar recompositions.
private val READEST_INLINE_TEXT_PATTERN = Regex(
    """(\[\[READest_SPAN_START:[^\]]+]]|\[\[READest_SPAN_END]]|\*\*.+?\*\*|__.+?__|\*[^*]+\*|`[^`]+`)"""
)

private fun readestInlineText(source: String): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        val tick = 96.toChar()
        val pattern = READEST_INLINE_TEXT_PATTERN
        var cursor = 0
        pattern.findAll(source).forEach { match ->
            append(source.substring(cursor, match.range.first))
            val token = match.value
            when {
                token.startsWith("[[READest_SPAN_START:") -> {
                    val values = token.removePrefix("[[READest_SPAN_START:").removeSuffix("]]").split("|")
                    val color = values.getOrNull(0)?.takeIf { it != "-" }?.let {
                        runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
                    }
                    // Ignore source-book font families; retain only semantic emphasis.
                    val family: androidx.compose.ui.text.font.FontFamily? = null
                    val weight = if (values.getOrNull(2) == "bold") FontWeight.Bold else null
                    val style = if (values.getOrNull(3) == "italic") androidx.compose.ui.text.font.FontStyle.Italic else null
                    val decoration = when (values.getOrNull(4)) {
                        "underline" -> androidx.compose.ui.text.style.TextDecoration.Underline
                        "line-through" -> androidx.compose.ui.text.style.TextDecoration.LineThrough
                        else -> null
                    }
                    pushStyle(androidx.compose.ui.text.SpanStyle(
                        color = color ?: Color.Unspecified, fontFamily = family, fontWeight = weight,
                        fontStyle = style, textDecoration = decoration
                    ))
                }
                token == "[[READest_SPAN_END]]" -> pop()
                token.startsWith("**") -> { pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(token.removePrefix("**").removeSuffix("**")); pop() }
                token.startsWith("__") -> { pushStyle(androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)); append(token.removePrefix("__").removeSuffix("__")); pop() }
                token.firstOrNull() == tick -> { pushStyle(androidx.compose.ui.text.SpanStyle(background = Color(0x18000000), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)); append(token.trim(tick)); pop() }
                else -> { pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)); append(token.trim('*')); pop() }
            }
            cursor = match.range.last + 1
        }
        append(source.substring(cursor))
    }

@Composable
private fun ReadestSetting(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit, label: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppStyledSlider(value = value, onValueChange = onValue, valueRange = range)
    }
}


private fun Context.findReadestActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
