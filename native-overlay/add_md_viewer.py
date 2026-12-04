from pathlib import Path
import base64
import zlib

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
HOME = ROOT / "ui/HomeHubScreen.kt"
MAIN = ROOT / "MainActivity.kt"
PAYLOAD = Path("native-overlay/md_viewer_source.zlib.b64")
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
            Box(Modifier.fillMaxSize()) {
                LazyColumn(state = readerState, modifier = Modifier.fillMaxSize().background(Color.White), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    item { Text(current!!.nameWithoutExtension, color = Color(0xFF222222), fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp) }
                    items(source.lines().mapIndexed { i, line -> i to line }, key = { it.first }) { (_, line) -> MarkdownLine(line) }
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
# Temporary source inspection for the Markdown reader toolbar implementation.
for _needle in ("MoreHoriz", "DropdownMenu(", "IconButton(", "current != null", "current!!"):
    _positions = [i for i in range(len(target_source)) if target_source.startswith(_needle, i)]
    for _pos in _positions[:4]:
        _start = max(0, target_source.rfind("\\n", 0, _pos - 900))
        _end = target_source.find("\\n", _pos + 1800)
        print("MD_READER_DEBUG", _needle, target_source[_start:_end if _end >= 0 else len(target_source)])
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
target.write_text(target_source, encoding="utf-8")

home = HOME.read_text(encoding="utf-8")
old = '"图片工具" to Icons.Outlined.PhotoLibrary, "文字工具" to Icons.Outlined.TextFields,'
new = '"MD 查看" to Icons.Outlined.Article, "文字工具" to Icons.Outlined.TextFields,'
if old in home:
    home = home.replace(old, new, 1)
elif '"MD 查看" to Icons.Outlined.Article' not in home:
    raise SystemExit("Cannot find the first homepage third-row tool.")
old_call = 'items.forEach { (label, icon) -> HomeToolEntry(label, icon, Modifier.weight(1f)) }'
new_call = '''items.forEach { (label, icon) ->
                            HomeToolEntry(label, icon, Modifier.weight(1f)) {
                                if (label == "MD 查看") onNavigate("md_viewer")
                            }
                        }'''
if old_call in home:
    home = home.replace(old_call, new_call, 1)
elif 'onNavigate("md_viewer")' not in home:
    raise SystemExit("Cannot wire the MD homepage entry.")
home = home.replace(
    'private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier) {\n    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },',
    'private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {\n    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),',
    1
)
if 'onClick: () -> Unit = {})' not in home:
    raise SystemExit("HomeToolEntry callback installation failed.")
HOME.write_text(home, encoding="utf-8")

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

if '"MD 查看" to Icons.Outlined.Article' not in HOME.read_text(encoding="utf-8"):
    raise SystemExit("MD home label verification failed.")
if 'vm.screen == "md_viewer" -> MdViewerPage' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("MD route verification failed.")
if not target.is_file() or target.stat().st_size < 5000:
    raise SystemExit("Markdown page source did not expand correctly.")
print("MD viewer installed: read-first page, explicit edit mode, local file list, create/import/export, search, copy/share/delete.")
