from pathlib import Path
import base64
import zlib

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
HOME = ROOT / "ui/HomeHubScreen.kt"
MAIN = ROOT / "MainActivity.kt"
PAYLOAD = Path("native-overlay/md_viewer_source.zlib.b64")
# Android 11+ package visibility: allow the app to discover installed system TTS services.
MANIFEST = Path("source/ShiWanJu-Android/app/src/main/AndroidManifest.xml")
if not MANIFEST.is_file():
    raise SystemExit(f"Required Android manifest missing: {MANIFEST}")
manifest_text = MANIFEST.read_text(encoding="utf-8")
if "android.intent.action.TTS_SERVICE" not in manifest_text:
    queries = """    <queries>
        <intent>
            <action android:name="android.intent.action.TTS_SERVICE" />
        </intent>
    </queries>
"""
    manifest_text = manifest_text.replace("<application", queries + "    <application", 1)
    MANIFEST.write_text(manifest_text, encoding="utf-8")

for path in (HOME, MAIN, PAYLOAD):
    if not path.is_file():
        raise SystemExit(f"Required MD viewer input missing: {path}")

# Expand the checked-in compressed Kotlin source into the Android project.
target = ROOT / "ui/MdViewerPage.kt"
target_source = zlib.decompress(base64.b64decode(PAYLOAD.read_text(encoding="ascii").strip())).decode("utf-8")
target_source = target_source.replace("target.outputStream().use(input::copyTo)", "target.outputStream().use { output -> input.copyTo(output) }")
target_source = target_source.replace("PaddingValues(horizontal = 14.dp, vertical = 4.dp, bottom = 24.dp)", "PaddingValues(start = 14.dp, top = 4.dp, end = 14.dp, bottom = 24.dp)")

# Multi-level Markdown outline: headings are parsed once and shared by the TOC and reader.
target_source = target_source.replace(
    "import androidx.compose.foundation.lazy.items\n",
    "import androidx.compose.foundation.lazy.items\nimport androidx.compose.foundation.lazy.rememberLazyListState\nimport kotlinx.coroutines.launch\n"
)
outline_helpers = r"""
private data class MdHeading(val lineIndex: Int, val level: Int, val title: String)

private fun markdownHeadings(source: String): List<MdHeading> {
    val lines = source.lines()
    val result = mutableListOf<MdHeading>()
    val atx = Regex("^(#{1,6})[ \\t]+(.+?)\\s*#*\\s*$")
    val setext1 = Regex("^=+\\s*$")
    val setext2 = Regex("^-+\\s*$")
    lines.forEachIndexed { index, raw ->
        val line = raw.trim()
        val match = atx.matchEntire(line)
        when {
            match != null -> result += MdHeading(index, match.groupValues[1].length, match.groupValues[2].trim())
            index + 1 < lines.size && line.isNotBlank() && setext1.matches(lines[index + 1].trim()) ->
                result += MdHeading(index, 1, line)
            index + 1 < lines.size && line.isNotBlank() && setext2.matches(lines[index + 1].trim()) ->
                result += MdHeading(index, 2, line)
        }
    }
    return result
}

@Composable
private fun MarkdownOutline(
    headings: List<MdHeading>,
    collapsed: Set<Int>,
    onToggle: (Int) -> Unit,
    onJump: (Int) -> Unit
) {
    if (headings.isEmpty()) return
    var expanded by remember { mutableStateOf(true) }
    val visible = headings.filterIndexed { index, heading ->
        (0 until index).none { parentIndex ->
            val parent = headings[parentIndex]
            parent.level < heading.level &&
                parent.lineIndex in collapsed &&
                (parentIndex + 1 until index).none { between -> headings[between].level <= parent.level }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.List, contentDescription = "目录", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("目录", Modifier.weight(1f).padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("${headings.size} 个标题", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = if (expanded) "收起目录" else "展开目录", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (expanded) {
                visible.forEach { heading ->
                    val hasChildren = headings.any { it.lineIndex > heading.lineIndex && it.level > heading.level &&
                        headings.none { middle -> middle.lineIndex > heading.lineIndex && middle.lineIndex < it.lineIndex && middle.level <= heading.level } }
                    Row(
                        Modifier.fillMaxWidth().padding(start = ((heading.level - 1) * 13).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            heading.title,
                            Modifier.weight(1f).clickable { onJump(heading.lineIndex) }.padding(vertical = 6.dp),
                            color = if (heading.level == 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = if (heading.level == 1) 14.sp else 13.sp,
                            fontWeight = if (heading.level == 1) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasChildren) {
                            IconButton(onClick = { onToggle(heading.lineIndex) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    if (heading.lineIndex in collapsed) Icons.Outlined.ChevronRight else Icons.Outlined.ExpandMore,
                                    contentDescription = if (heading.lineIndex in collapsed) "展开子标题" else "折叠子标题",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
"""
if "private data class MdHeading" not in target_source:
    target_source = target_source.replace("private data class MdFile(val file: File) {", outline_helpers + "\nprivate data class MdFile(val file: File) {", 1)
target_source = target_source.replace(
    "    var message by remember { mutableStateOf(\"\") }",
    "    var message by remember { mutableStateOf(\"\") }\n    val headings = remember(source) { markdownHeadings(source) }\n    var collapsedHeadings by remember(source) { mutableStateOf(headings.filter { it.level >= 2 }.map { it.lineIndex }.toSet()) }\n    var outlineOpen by remember(source) { mutableStateOf(false) }",
    1
)
old_reader = """            LazyColumn(Modifier.fillMaxSize().background(Color.White), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                item { Text(current!!.nameWithoutExtension, color = Color(0xFF222222), fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp) }
                items(source.lines().mapIndexed { i, line -> i to line }, key = { it.first }) { (_, line) -> MarkdownLine(line) }
            }"""
new_reader = """            val readerState = rememberLazyListState()
            val readerScope = rememberCoroutineScope()
            LaunchedEffect(activeSpeechChunk, current!!.absolutePath) {
                if (activeSpeechChunk.isNotBlank()) {
                    val activeLineIndex = source.lines().indexOfFirst { rawLine ->
                        val plainLine = markdownSpeechText(rawLine)
                        plainLine.isNotBlank() && (
                            plainLine.contains(activeSpeechChunk, ignoreCase = true) ||
                            activeSpeechChunk.contains(plainLine, ignoreCase = true)
                        )
                    }
                    if (activeLineIndex >= 0) readerState.animateScrollToItem(activeLineIndex + 1)
                }
            }
            var selectionMenuVisible by remember { mutableStateOf(false) }
            var selectionCopyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            val readerTextToolbar = remember {
                object : TextToolbar {
                    override val status: TextToolbarStatus
                        get() = if (selectionMenuVisible) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
                    override fun showMenu(rect: Rect, onCopyRequested: (() -> Unit)?, onPasteRequested: (() -> Unit)?, onCutRequested: (() -> Unit)?, onSelectAllRequested: (() -> Unit)?) {
                        selectionCopyAction = onCopyRequested
                        selectionMenuVisible = onCopyRequested != null
                    }
                    override fun hide() {
                        selectionMenuVisible = false
                        selectionCopyAction = null
                    }
                }
            }
            val readerPositionKey = current!!.absolutePath
            val readerPositionPrefs = remember { context.getSharedPreferences("md_reader_positions", Context.MODE_PRIVATE) }
            LaunchedEffect(readerPositionKey) {
                val savedIndex = readerPositionPrefs.getInt("line:$readerPositionKey", 0).coerceAtLeast(0)
                val savedOffset = readerPositionPrefs.getInt("offset:$readerPositionKey", 0).coerceAtLeast(0)
                readerState.scrollToItem(savedIndex, savedOffset)
            }
            LaunchedEffect(readerPositionKey) {
                snapshotFlow { readerState.firstVisibleItemIndex to readerState.firstVisibleItemScrollOffset }
                    .distinctUntilChanged()
                    .collect { (index, offset) ->
                        readerPositionPrefs.edit()
                            .putInt("line:$readerPositionKey", index)
                            .putInt("offset:$readerPositionKey", offset)
                            .apply()
                    }
            }
            Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalTextToolbar provides readerTextToolbar) {
                    SelectionContainer {
                    LazyColumn(state = readerState, modifier = Modifier.fillMaxSize().background(Color.White), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    item { Text(current!!.nameWithoutExtension, color = Color(0xFF222222), fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp) }
                    items(source.lines().mapIndexed { i, line -> i to line }, key = { it.first }) { (_, line) ->
                        val plainLine = markdownSpeechText(line)
                        val isActiveSpeechLine = activeSpeechChunk.isNotBlank() && plainLine.isNotBlank() && (
                            plainLine.contains(activeSpeechChunk, ignoreCase = true) ||
                            activeSpeechChunk.contains(plainLine, ignoreCase = true)
                        )
                        Box(
                            Modifier.fillMaxWidth()
                                .background(
                                    if (isActiveSpeechLine) Color(0xFFFFE9A8) else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = if (isActiveSpeechLine) 8.dp else 0.dp, vertical = if (isActiveSpeechLine) 6.dp else 0.dp)
                        ) { MarkdownLine(line) }
                    }
                    }
                    }
                }
                if (selectionMenuVisible) {
                    Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp), shape = RoundedCornerShape(22.dp), color = AppColors.MyCard, shadowElevation = 8.dp) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                selectionCopyAction?.invoke()
                                selectionMenuVisible = false
                                message = "已复制所选内容"
                            }) {
                                Icon(Icons.Outlined.ContentCopy, null)
                                Text("复制", Modifier.padding(start = 5.dp))
                            }
                            TextButton(onClick = {
                                selectionCopyAction?.invoke()
                                selectionMenuVisible = false
                                readerScope.launch {
                                    withFrameNanos { }
                                    val selected = clipboardManager.getText()?.text?.trim().orEmpty()
                                    if (selected.isBlank()) {
                                        message = "没有读取到选中的文字"
                                    } else {
                                        val fullText = markdownSpeechText(source)
                                        val startAt = fullText.indexOf(selected)
                                        if (startAt < 0) {
                                            message = "无法定位所选文字在正文中的位置，请重新选择后再试"
                                        } else {
                                            startReading(fullText.substring(startAt))
                                        }
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.VolumeUp, null)
                                Text("听当前", Modifier.padding(start = 5.dp))
                            }
                        }
                    }
                }

                if (miniPlayerVisible) {
                    LaunchedEffect(miniPlayerVisible, miniPlayerExpanded, miniPlayerTouchToken) {
                        if (miniPlayerVisible && miniPlayerExpanded) {
                            delay(3000)
                            if (miniPlayerVisible && miniPlayerExpanded) {
                                miniPlayerExpanded = false
                                miniPlayerX = 0f
                            }
                        }
                    }
                    val compactWidthPx = with(miniPlayerDensity) { 54.dp.toPx() }
                    val expandedWidthPx = with(miniPlayerDensity) { 174.dp.toPx() }
                    val screenWidthPx = with(miniPlayerDensity) { miniPlayerConfiguration.screenWidthDp.dp.toPx() }
                    val playerWidthPx = if (miniPlayerExpanded) expandedWidthPx else compactWidthPx
                    val playerHeightPx = with(miniPlayerDensity) { 54.dp.toPx() }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset { IntOffset(miniPlayerX.roundToInt(), miniPlayerY.roundToInt()) }
                            .pointerInput(miniPlayerExpanded) {
                                detectDragGestures(
                                    onDragStart = { miniPlayerTouchToken++ },
                                    onDragEnd = {
                                        val maxX = (screenWidthPx - playerWidthPx).coerceAtLeast(0f)
                                        miniPlayerX = if (miniPlayerX + playerWidthPx / 2f < screenWidthPx / 2f) 0f else maxX
                                        miniPlayerTouchToken++
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    miniPlayerX = (miniPlayerX + dragAmount.x).coerceIn(0f, (screenWidthPx - playerWidthPx).coerceAtLeast(0f))
                                    miniPlayerY = (miniPlayerY + dragAmount.y).coerceIn(-with(miniPlayerDensity) { 600.dp.toPx() }, -playerHeightPx)
                                    miniPlayerTouchToken++
                                }
                            }
                            .pointerInput(miniPlayerExpanded) {
                                detectTapGestures(
                                    onTap = {
                                        if (!miniPlayerExpanded) {
                                            miniPlayerExpanded = true
                                            miniPlayerTouchToken++
                                        }
                                    },
                                    onLongPress = { stopReading() }
                                )
                            },
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (miniPlayerExpanded) 0.96f else 0.58f),
                        shadowElevation = 8.dp
                    ) {
                        if (miniPlayerExpanded) {
                            Row(
                                modifier = Modifier.height(54.dp).width(174.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = "音频播放", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                IconButton(onClick = {
                                    miniPlayerTouchToken++
                                    if (speaking) pauseReading() else startReading()
                                }) {
                                    Icon(if (speaking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = if (speaking) "暂停" else "播放",
                                        tint = MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(onClick = { stopReading() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "关闭并停止", tint = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier.size(54.dp).clickable {
                                    miniPlayerExpanded = true
                                    miniPlayerTouchToken++
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = "展开音频播放器", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                            }
                        }
                    }
                }
                if (headings.isNotEmpty()) {
                    Box(Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp)) {
                        FloatingActionButton(
                            onClick = { outlineOpen = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Outlined.List, contentDescription = "打开目录")
                        }
                        DropdownMenu(
                            expanded = outlineOpen,
                            onDismissRequest = { outlineOpen = false },
                            modifier = Modifier.widthIn(min = 220.dp, max = 320.dp).heightIn(max = 420.dp)
                        ) {
                            MarkdownOutline(
                                headings = headings,
                                collapsed = collapsedHeadings,
                                onToggle = { line -> collapsedHeadings = if (line in collapsedHeadings) collapsedHeadings - line else collapsedHeadings + line },
                                onJump = { line ->
                                    outlineOpen = false
                                    readerScope.launch { readerState.animateScrollToItem(line + 1) }
                                }
                            )
                        }
                    }
                }
            }"""
if old_reader in target_source:
    target_source = target_source.replace(old_reader, new_reader, 1)
elif "MarkdownOutline(" not in target_source:
    raise SystemExit("Could not locate Markdown reader list for TOC insertion.")
target.write_text(target_source, encoding="utf-8")

target_source = target_source.replace("Column(Modifier.fillMaxSize().background(Color(0xFFF1F1F1)).statusBarsPadding())", "Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).statusBarsPadding())")
target_source = target_source.replace("Row(Modifier.fillMaxWidth().height(54.dp).background(Color.White).padding(horizontal = 6.dp)", "Row(Modifier.fillMaxWidth().height(52.dp).background(XingtuV4FixedDark.bg).padding(horizontal = 10.dp)")
target_source = target_source.replace('Icon(Icons.Outlined.ArrowBack, "返回", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.ArrowBack, "返回", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('color = Color(0xFF202020), fontSize = 18.sp', 'color = XingtuV4FixedDark.text, fontSize = 18.sp')
target_source = target_source.replace('tint = Color(0xFF333333)', 'tint = XingtuV4FixedDark.text')
target_source = target_source.replace('Icon(Icons.Outlined.Search, "搜索", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.Search, "搜索", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('Icon(Icons.Outlined.MoreHoriz, "更多", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.MoreHoriz, "更多", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('Text("我的 Markdown", color = Color(0xFF333333)', 'Text("我的 Markdown", color = XingtuV4FixedDark.text')
target_source = target_source.replace('Text("${files.size} 个文件", color = Color.Gray', 'Text("${files.size} 个文件", color = XingtuV4FixedDark.dim')

# Imported Markdown document cards follow the app's active Material theme.
file_card_replacements = [
    (
        'Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).clickable { open(doc.file) }.padding(16.dp)) {',
        'Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).clickable { open(doc.file) }.padding(16.dp)) {'
    ),
    (
        'Text(doc.title, color = Color(0xFF242424)',
        'Text(doc.title, color = MaterialTheme.colorScheme.onSurface'
    ),
    (
        '}, Modifier.padding(top = 6.dp), color = Color.Gray, fontSize = 12.sp',
        '}, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp'
    ),
    (
        'Modifier.padding(top = 8.dp), color = Color.LightGray, fontSize = 11.sp',
        'Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp'
    ),
]
for old_style, new_style in file_card_replacements:
    if old_style not in target_source:
        raise SystemExit("Markdown imported-file card theme patch anchor missing: " + old_style)
    target_source = target_source.replace(old_style, new_style, 1)

# Keep Markdown file cards and the reader outline surfaces identical to Settings cards.
target_source = target_source.replace(
    "containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)",
    "containerColor = AppColors.MyCard"
)
target_source = target_source.replace(
    "color = MaterialTheme.colorScheme.onSurfaceVariant",
    "color = AppColors.MyDim"
)
target_source = target_source.replace(
    "color = MaterialTheme.colorScheme.onSurface",
    "color = AppColors.MyText"
)
target_source = target_source.replace(
    "background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))",
    "background(AppColors.MyCard, RoundedCornerShape(12.dp))"
)
target_source = target_source.replace(
    "color = MaterialTheme.colorScheme.onSurface",
    "color = AppColors.MyText"
)
target_source = target_source.replace(
    "color = MaterialTheme.colorScheme.onSurfaceVariant",
    "color = AppColors.MyDim"
)
target_source = target_source.replace(
    "modifier = Modifier.widthIn(min = 220.dp, max = 320.dp).heightIn(max = 420.dp)",
    "modifier = Modifier.widthIn(min = 220.dp, max = 320.dp).heightIn(max = 420.dp).background(AppColors.MyCard, RoundedCornerShape(12.dp))"
)
# Markdown reader speech: Android system TTS, rate persistence, and overflow-menu ordering.
package_anchor = "package com.shiwanju.app.ui\n"
if package_anchor not in target_source:
    raise SystemExit("Markdown viewer package declaration missing.")
speech_imports = [
    "import androidx.compose.material.icons.outlined.SettingsVoice",
    "import androidx.compose.material.icons.outlined.Stop",
    "import androidx.compose.material.icons.outlined.VolumeUp",
    "import androidx.compose.material3.Surface",
    "import androidx.compose.runtime.CompositionLocalProvider",
    "import android.os.Bundle",
    "import android.speech.tts.TextToSpeech",
    "import android.speech.tts.UtteranceProgressListener",
    "import androidx.compose.runtime.DisposableEffect",
    "import androidx.compose.material3.Slider",
    "import androidx.compose.foundation.text.selection.SelectionContainer",
    "import androidx.compose.ui.platform.LocalClipboardManager",
    "import androidx.compose.ui.platform.LocalTextToolbar",
    "import androidx.compose.ui.platform.TextToolbar",
    "import androidx.compose.ui.platform.TextToolbarStatus",
    "import androidx.compose.ui.geometry.Rect",
    "import androidx.compose.runtime.withFrameNanos",
    "import java.util.Locale",
    "import androidx.compose.runtime.LaunchedEffect",
    "import androidx.compose.runtime.snapshotFlow",
    "import kotlinx.coroutines.flow.distinctUntilChanged",
    "import kotlinx.coroutines.delay",
    "import androidx.compose.material.icons.outlined.MusicNote",
    "import androidx.compose.material.icons.outlined.PlayArrow",
    "import androidx.compose.material.icons.outlined.Pause",
    "import androidx.compose.material.icons.outlined.Close",
    "import androidx.compose.foundation.gestures.detectDragGestures",
    "import androidx.compose.foundation.gestures.detectTapGestures",
    "import androidx.compose.ui.input.pointer.pointerInput",
    "import androidx.compose.ui.unit.IntOffset",
    "import androidx.compose.ui.geometry.Offset",
    "import androidx.compose.ui.platform.LocalDensity",
    "import androidx.compose.ui.platform.LocalConfiguration",
    "import kotlin.math.roundToInt",
]
for import_line in speech_imports:
    if import_line not in target_source:
        target_source = target_source.replace(package_anchor, package_anchor + import_line + "\n", 1)

speech_helpers = r"""
private fun markdownSpeechText(source: String): String {
    return source
        .replace(Regex("(?s)\\x60\\x60\\x60.*?\\x60\\x60\\x60"), " ")
        .replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
        .replace(Regex("(?m)^\\s*>\\s?"), "")
        .replace(Regex("(?m)^\\s*[-*+]\\s+"), "")
        .replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
        .replace(Regex("([*_~]{1,3})(.*?)\\1"), "$2")
        .replace(Regex("(?m)^\\s*[-*_]{3,}\\s*$"), "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

private fun markdownSpeechChunks(text: String, maxLength: Int): List<String> {
    val limit = maxLength.coerceAtLeast(200)
    val output = mutableListOf<String>()
    var current = StringBuilder()
    val sentences = text.split(Regex("(?<=[。！？；.!?])"))
    sentences.forEach { sentence ->
        if (sentence.length > limit) {
            if (current.isNotEmpty()) {
                output += current.toString().trim()
                current = StringBuilder()
            }
            sentence.chunked(limit).forEach { part ->
                if (part.isNotBlank()) output += part.trim()
            }
        } else {
            if (current.length + sentence.length > limit && current.isNotEmpty()) {
                output += current.toString().trim()
                current = StringBuilder()
            }
            current.append(sentence)
        }
    }
    if (current.isNotEmpty()) output += current.toString().trim()
    return output.filter { it.isNotBlank() }
}
"""
if "private fun markdownSpeechText(source: String)" not in target_source:
    helper_anchor = "private data class MdFile(val file: File) {"
    if helper_anchor not in target_source:
        raise SystemExit("Markdown file model insertion point missing.")
    target_source = target_source.replace(helper_anchor, speech_helpers + "\n" + helper_anchor, 1)

state_anchor = '    var message by remember { mutableStateOf("") }'
speech_state = """    val speechPreferences = remember { context.getSharedPreferences("md_reader_speech", Context.MODE_PRIVATE) }
    var speechRate by remember { mutableStateOf(speechPreferences.getFloat("rate", 2.0f).coerceIn(0.3f, 3.0f)) }
    var speechPitch by remember { mutableStateOf(speechPreferences.getFloat("pitch", 1.0f).coerceIn(0.5f, 2.0f)) }
    var speechVoiceName by remember { mutableStateOf(speechPreferences.getString("voice", "").orEmpty()) }
    var availableSpeechVoices by remember { mutableStateOf<List<String>>(emptyList()) }
    var voiceMenuOpen by remember { mutableStateOf(false) }
    var speechEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var speechReady by remember { mutableStateOf(false) }
    var speechInitFinished by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var speechChunks by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeSpeechChunk by remember { mutableStateOf("") }
    var speechDialog by remember { mutableStateOf(false) }
    var lastSpeechUtterance by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    var miniPlayerVisible by remember { mutableStateOf(false) }
    var miniPlayerExpanded by remember { mutableStateOf(true) }
    var miniPlayerPaused by remember { mutableStateOf(false) }
    var miniPlayerX by remember { mutableStateOf(0f) }
    var miniPlayerY by remember { mutableStateOf(0f) }
    var miniPlayerTouchToken by remember { mutableStateOf(0) }
    val miniPlayerDensity = LocalDensity.current
    val miniPlayerConfiguration = LocalConfiguration.current
"""
if "var speechRate by remember" not in target_source:
    if state_anchor not in target_source:
        raise SystemExit("Markdown reader state insertion point missing.")
    target_source = target_source.replace(state_anchor, state_anchor + "\n" + speech_state.rstrip(), 1)

effect_anchor = '    var outlineOpen by remember(source) { mutableStateOf(false) }'
speech_effect = r"""
    DisposableEffect(context) {
        val initLock = Any()
        var created: TextToSpeech? = null
        var earlyStatus: Int? = null
        var disposed = false

        fun finishInitialization(instance: TextToSpeech, status: Int) {
            speechInitFinished = true
            if (status != TextToSpeech.SUCCESS) {
                speechReady = false
                message = "系统朗读服务初始化失败，请检查手机的文字转语音（TTS）服务是否已启用"
                return
            }

            // Install callbacks first. Voice enumeration and language metadata are optional:
            // some Android TTS providers throw while exposing voices, but can still speak.
            runCatching {
                instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val chunkIndex = utteranceId?.substringAfterLast('_')?.toIntOrNull()
                        if (chunkIndex != null) activeSpeechChunk = speechChunks.getOrNull(chunkIndex).orEmpty()
                    }
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == lastSpeechUtterance) speaking = false
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == lastSpeechUtterance) {
                            speaking = false
                            message = "系统朗读失败，请检查当前语音引擎"
                        }
                    }
                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (utteranceId == lastSpeechUtterance) {
                            speaking = false
                            message = "系统朗读失败（$errorCode）"
                        }
                    }
                })
            }.onFailure {
                message = "朗读回调设置异常：${it.message ?: "未知错误"}"
            }

            runCatching { instance.setLanguage(Locale.SIMPLIFIED_CHINESE) }
            val voices = runCatching { instance.voices.orEmpty() }.getOrDefault(emptyList())
                .sortedWith(compareBy({ if (it.locale.language == "zh") 0 else 1 }, { it.name }))
            availableSpeechVoices = voices.map { it.name }.distinct()
            val savedVoice = speechPreferences.getString("voice", "").orEmpty()
            val preferredVoice = savedVoice.takeIf { name -> voices.any { it.name == name } }
                ?: voices.firstOrNull { it.locale.language == "zh" }?.name
                ?: runCatching { instance.voice?.name }.getOrNull().orEmpty()
            speechVoiceName = preferredVoice
            voices.firstOrNull { it.name == preferredVoice }?.let { voice ->
                runCatching { instance.setVoice(voice) }
            }
            runCatching { instance.setSpeechRate(speechRate.coerceIn(0.3f, 3.0f)) }
            runCatching { instance.setPitch(speechPitch.coerceIn(0.5f, 2.0f)) }

            if (!disposed) {
                speechReady = true
                message = ""
            }
        }

        val listener = TextToSpeech.OnInitListener { status ->
            val instance = synchronized(initLock) {
                created ?: run { earlyStatus = status; null }
            }
            if (instance != null && !disposed) finishInitialization(instance, status)
        }

        val engine = runCatching { TextToSpeech(context.applicationContext, listener) }
            .getOrElse { error ->
                speechReady = false
                speechInitFinished = true
                message = "无法启动系统朗读服务：${error.message ?: "请检查手机 TTS 设置"}"
                null
            }

        if (engine != null) {
            val pendingStatus = synchronized(initLock) {
                created = engine
                earlyStatus.also { earlyStatus = null }
            }
            speechEngine = engine
            pendingStatus?.let { finishInitialization(engine, it) }
        }

        onDispose {
            disposed = true
            engine?.let {
                runCatching { it.stop() }
                it.shutdown()
            }
            speechEngine = null
            speechReady = false
            speechInitFinished = false
            speaking = false
        }
    }
"""
if "DisposableEffect(context)" not in target_source:
    if effect_anchor not in target_source:
        raise SystemExit("Markdown reader speech lifecycle insertion point missing.")
    target_source = target_source.replace(effect_anchor, effect_anchor + "\n" + speech_effect.rstrip(), 1)

open_anchor = '    fun open(file: File) { current = file; source = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(""); editing = false; changed = false }'
timeout_block = r"""
    LaunchedEffect(speechEngine, speechInitFinished) {
        if (speechEngine != null && !speechInitFinished) {
            delay(15000)
            if (speechEngine != null && !speechInitFinished) {
                message = "系统朗读服务响应超时，请到手机设置中检查并启用文字转语音（TTS）引擎"
            }
        }
    }
"""
if "系统朗读服务响应超时" not in target_source:
    target_source = target_source.replace(open_anchor, timeout_block.rstrip() + "\n" + open_anchor, 1)
open_replacement = '    fun open(file: File) { speechEngine?.stop(); speaking = false; current = file; source = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(""); editing = false; changed = false }'
if open_anchor in target_source:
    target_source = target_source.replace(open_anchor, open_replacement, 1)
elif open_replacement not in target_source:
    raise SystemExit("Markdown open action anchor missing.")

back_anchor = '    fun back() { when { editing -> if (changed) save() else editing = false; current != null -> { current = null; source = "" }; else -> onBack() } }'
speech_actions = r"""
    fun stopReading() {
        speechEngine?.stop()
        speaking = false
        lastSpeechUtterance = ""
        miniPlayerVisible = false
        miniPlayerPaused = false
    }
    fun pauseReading() {
        speechEngine?.stop()
        speaking = false
        miniPlayerPaused = true
        miniPlayerVisible = true
    }
    fun startReading(selectedText: String? = null) {
        val engine = speechEngine
        if (engine == null || !speechReady) {
            message = "系统朗读服务正在初始化，请稍后再试"
            return
        }
        val plainText = if (selectedText != null) selectedText.trim() else markdownSpeechText(source)
        if (plainText.isBlank()) {
            message = if (selectedText != null) "没有读取到选中的文字" else "当前文档没有可朗读的正文"
            return
        }
        val selectedVoice = runCatching { engine.voices.orEmpty().firstOrNull { it.name == speechVoiceName } }.getOrNull()
        if (selectedVoice != null) {
            runCatching { engine.setVoice(selectedVoice) }
        } else {
            val languageResult = runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setLanguage(Locale.getDefault()) }
            }
        }
        runCatching { engine.setSpeechRate(speechRate.coerceIn(0.3f, 3.0f)) }
        runCatching { engine.setPitch(speechPitch.coerceIn(0.5f, 2.0f)) }
        val chunks = markdownSpeechChunks(plainText, TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500))
        if (chunks.isEmpty()) {
            message = "当前没有可朗读的文字"
            return
        }
        engine.stop()
        speechChunks = chunks
        activeSpeechChunk = chunks.firstOrNull().orEmpty()
        miniPlayerVisible = true
        miniPlayerExpanded = true
        miniPlayerPaused = false
        miniPlayerTouchToken++
        val token = System.nanoTime().toString()
        val utteranceIds = chunks.indices.map { "md_" + token + "_" + it }
        lastSpeechUtterance = utteranceIds.last()
        speaking = true
        chunks.forEachIndexed { index, chunk ->
            val result = runCatching {
                engine.speak(chunk, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), utteranceIds[index])
            }.getOrDefault(TextToSpeech.ERROR)
            if (result == TextToSpeech.ERROR) {
                runCatching { engine.stop() }
                speaking = false
                message = "系统朗读启动失败，请检查手机的文字转语音引擎是否可用"
                return
            }
        }
    }
"""
if "fun startReading()" not in target_source:
    if back_anchor not in target_source:
        raise SystemExit("Markdown back action anchor missing.")
    new_back = back_anchor.replace("fun back() { when {", "fun back() { if (speaking) stopReading(); when {")
    target_source = target_source.replace(back_anchor, speech_actions.rstrip() + "\n" + new_back, 1)

toolbar_old = """            if (current != null) {
                IconButton(onClick = { if (editing) save() else editing = true }) { Icon(if (editing) Icons.Outlined.Save else Icons.Outlined.Edit, if (editing) "保存" else "编辑", tint = XingtuV4FixedDark.text) }
            } else IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Outlined.Search, "搜索", tint = Color(0xFF888888)) }"""
toolbar_new = """            if (current == null) IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Outlined.Search, "搜索", tint = Color(0xFF888888)) }
            else if (!editing) IconButton(onClick = { if (speaking) stopReading() else startReading() }) {
                Icon(if (speaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp, if (speaking) "停止朗读" else "朗读", tint = XingtuV4FixedDark.text)
            }"""
toolbar_start = "            if (current != null) {"
toolbar_end_marker = '            } else IconButton(onClick = { searching = !searching; query = "" }) {'
toolbar_start_index = target_source.find(toolbar_start)
toolbar_end_index = target_source.find(toolbar_end_marker, toolbar_start_index)
toolbar_line_end = target_source.find("\n", toolbar_end_index)
if toolbar_start_index >= 0 and toolbar_end_index >= 0 and toolbar_line_end >= 0:
    target_source = target_source[:toolbar_start_index] + toolbar_new + target_source[toolbar_line_end:]
elif toolbar_new not in target_source:
    raise SystemExit("Markdown reader toolbar edit button anchor missing.")

menu_old = """                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("新建 MD") }, leadingIcon = { Icon(Icons.Outlined.Add, null) }, onClick = { menu = false; create() })
                    DropdownMenuItem(text = { Text("导入 MD 文件") }, leadingIcon = { Icon(Icons.Outlined.FileOpen, null) }, onClick = { menu = false; importFile.launch(arrayOf("text/*", "application/octet-stream")) })
                    if (current != null) {
                        DropdownMenuItem(text = { Text("导出文件") }, leadingIcon = { Icon(Icons.Outlined.FileDownload, null) }, onClick = { menu = false; exportFile.launch(current!!.name) })
                        DropdownMenuItem(text = { Text("复制 Markdown") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { menu = false; (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Markdown", source)); message = "已复制源文" })
                        DropdownMenuItem(text = { Text("分享") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { menu = false; share() })
                        DropdownMenuItem(text = { Text("删除文件", color = Color(0xFFCC4444)) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFCC4444)) }, onClick = { menu = false; askDelete = true })
                    }
                }"""
menu_new = """                DropdownMenu(menu, { menu = false }) {
                    if (current != null) {
                        DropdownMenuItem(
                            text = { Text(if (editing) "保存" else "编辑") },
                            leadingIcon = { Icon(if (editing) Icons.Outlined.Save else Icons.Outlined.Edit, null) },
                            onClick = { menu = false; if (editing) save() else { stopReading(); editing = true } }
                        )
                        if (!editing) {
                            DropdownMenuItem(
                                text = { Text("朗读设置") },
                                leadingIcon = { Icon(Icons.Outlined.SettingsVoice, null) },
                                onClick = { menu = false; speechDialog = true }
                            )
                            DropdownMenuItem(text = { Text("导出文件") }, leadingIcon = { Icon(Icons.Outlined.FileDownload, null) }, onClick = { menu = false; exportFile.launch(current!!.name) })
                            DropdownMenuItem(text = { Text("复制 Markdown") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { menu = false; (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Markdown", source)); message = "已复制源文" })
                            DropdownMenuItem(text = { Text("分享") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { menu = false; share() })
                            DropdownMenuItem(text = { Text("删除文件", color = Color(0xFFCC4444)) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFCC4444)) }, onClick = { menu = false; askDelete = true })
                        }
                    } else {
                        DropdownMenuItem(text = { Text("新建 MD") }, leadingIcon = { Icon(Icons.Outlined.Add, null) }, onClick = { menu = false; create() })
                        DropdownMenuItem(text = { Text("导入 MD 文件") }, leadingIcon = { Icon(Icons.Outlined.FileOpen, null) }, onClick = { menu = false; importFile.launch(arrayOf("text/*", "application/octet-stream")) })
                    }
                }"""
if menu_old in target_source:
    target_source = target_source.replace(menu_old, menu_new, 1)
elif menu_new not in target_source:
    raise SystemExit("Markdown reader overflow menu anchor missing.")

dialog_anchor = '    if (askDelete) AlertDialog(onDismissRequest = { askDelete = false },'
speech_dialog = r"""
    if (speechDialog) AlertDialog(
        onDismissRequest = { speechDialog = false },
        title = { Text("朗读设置") },
        text = {
            Column {
                Text("音色", fontSize = 14.sp)
                Box {
                    TextButton(onClick = { voiceMenuOpen = true }) { Text(speechVoiceName.ifBlank { "系统默认音色" }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    DropdownMenu(expanded = voiceMenuOpen, onDismissRequest = { voiceMenuOpen = false }) {
                        availableSpeechVoices.forEach { voiceName ->
                            DropdownMenuItem(text = { Text(voiceName, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = {
                                speechVoiceName = voiceName
                                speechPreferences.edit().putString("voice", voiceName).apply()
                                speechEngine?.voices?.firstOrNull { it.name == voiceName }?.let { speechEngine?.setVoice(it) }
                                voiceMenuOpen = false
                            })
                        }
                    }
                }
                Text("语速：" + String.format(Locale.getDefault(), "%.2f", speechRate) + "×", fontSize = 14.sp)
                Slider(value = speechRate, onValueChange = { value ->
                    speechRate = value
                    speechPreferences.edit().putFloat("rate", value).apply()
                    speechEngine?.setSpeechRate(value)
                }, valueRange = 0.3f..3.0f, steps = 53)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0.30×", color = Color.Gray, fontSize = 11.sp)
                    Text("3.00×", color = Color.Gray, fontSize = 11.sp)
                }
                Text("音调：" + String.format(Locale.getDefault(), "%.2f", speechPitch) + "×", fontSize = 14.sp)
                Slider(value = speechPitch, onValueChange = { value ->
                    speechPitch = value
                    speechPreferences.edit().putFloat("pitch", value).apply()
                    speechEngine?.setPitch(value)
                }, valueRange = 0.5f..2.0f, steps = 29)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (speaking) stopReading() else startReading()
                speechDialog = false
            }) { Text(if (speaking) "停止朗读" else "开始朗读") }
        },
        dismissButton = {
            TextButton(onClick = { speechDialog = false }) { Text("关闭") }
        }
    )
"""
if "if (speechDialog) AlertDialog(" not in target_source:
    if dialog_anchor not in target_source:
        raise SystemExit("Markdown delete dialog insertion point missing.")
    target_source = target_source.replace(dialog_anchor, speech_dialog.rstrip() + "\n    " + dialog_anchor, 1)

if 'Text("朗读设置")' not in target_source:
    raise SystemExit("Markdown reader speech menu verification failed.")
if 'speechPreferences.edit().putFloat("rate", value).apply()' not in target_source:
    raise SystemExit("Markdown reader rate persistence verification failed.")
if "engine.setSpeechRate(speechRate.coerceIn(0.3f, 3.0f))" not in target_source:
    raise SystemExit("Markdown reader TTS speed verification failed.")


target.write_text(target_source, encoding="utf-8")

home = HOME.read_text(encoding="utf-8")
# Keep the legacy Markdown Reader entry separate from the new Readest entry.
# Readest occupies the former palette slot and must not be overwritten by this installer.
old = '"文字工具" to Icons.Outlined.TextFields'
new = '"Reader" to Icons.Filled.MenuBook'
# Older homepage revisions stored the Markdown Reader as a HomeToolEntry.
# The current homepage has moved "文字工具" into the second-row shortcut cards.
# Preserve that visible label/icon and attach the existing Markdown Reader route
# to the same shortcut instead of renaming it or aborting the entire build.
secondary_reader = 'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { }'
secondary_reader_wired = 'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("md_viewer") }'
if old in home:
    home = home.replace(old, new, 1)
elif new not in home:
    if secondary_reader in home:
        home = home.replace(secondary_reader, secondary_reader_wired, 1)
    elif secondary_reader_wired not in home:
        raise SystemExit("Cannot locate either the legacy Reader slot or the current 文字工具 shortcut.")

legacy_route = 'if (label == "Reader") onNavigate("md_viewer")'
if legacy_route not in home and secondary_reader_wired not in home:
    old_call = 'items.forEach { (label, icon) -> HomeToolEntry(label, icon, Modifier.weight(1f)) }'
    new_call = '''items.forEach { (label, icon) ->
                            if (label == "Reader") {
                                HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("md_viewer") }
                            } else {
                                HomeToolEntry(label, icon, Modifier.weight(1f))
                            }
                        }'''
    if old_call in home:
        home = home.replace(old_call, new_call, 1)
    elif 'if (label == "配色") {' in home:
        anchor = 'items.forEach { (label, icon) ->\n                            if (label == "配色") {'
        wired = '''items.forEach { (label, icon) ->
                            if (label == "Reader") {
                                HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("md_viewer") }
                            } else if (label == "配色") {'''
        if anchor not in home:
            raise SystemExit("Cannot locate the updated home tool-entry branch.")
        home = home.replace(anchor, wired, 1)
    else:
        raise SystemExit("Cannot wire the legacy Reader homepage entry.")

# Support both the original no-callback helper and the newer callback-capable helper.
old_helper = '''private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },'''
new_helper = '''private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),'''
if old_helper in home:
    home = home.replace(old_helper, new_helper, 1)
if 'onClick: () -> Unit = {})' not in home and 'onClick: (() -> Unit)? = null' not in home:
    raise SystemExit("HomeToolEntry callback installation failed.")
if 'clickable(onClick = onClick)' not in home and '.clickable { onClick?.invoke() }' not in home:
    raise SystemExit("HomeToolEntry click handling verification failed.")
if '"Readest"' not in home or 'onNavigate("readest_library")' not in home:
    raise SystemExit("Readest homepage entry was not preserved.")
if 'onNavigate("md_viewer")' not in home:
    raise SystemExit("Legacy Reader route verification failed.")


main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.MdViewerPage" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("Cannot find HomeHubScreen import.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.MdViewerPage\n", 1)
if 'vm.screen == "md_viewer" -> MdViewerPage' not in main:
    anchor = '                        vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }\n'
    if anchor not in main:
        raise SystemExit("Cannot find the home route in MainActivity.")
    main = main.replace(anchor, anchor + '                        vm.screen == "md_viewer" -> MdViewerPage { vm.goBackScreen() }\n', 1)
MAIN.write_text(main, encoding="utf-8")

# Persist the transformed homepage before verifying it and continuing to MainActivity.
HOME.write_text(home, encoding="utf-8")

home_after_install = HOME.read_text(encoding="utf-8")
if '"Reader" to Icons.Filled.MenuBook' not in home_after_install and secondary_reader_wired not in home_after_install:
    raise SystemExit("Reader homepage route verification failed: neither legacy Reader nor wired 文字工具 shortcut is present.")
if 'vm.screen == "md_viewer" -> MdViewerPage' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("MD route verification failed.")
if not target.is_file() or target.stat().st_size < 5000:
    raise SystemExit("Markdown page source did not expand correctly.")
print("MD viewer installed: read-first page, explicit edit mode, local file list, create/import/export, search, copy/share/delete.")
