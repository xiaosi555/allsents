from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
MAIN = ROOT / "MainActivity.kt"
HOME = UI / "HomeHubScreen.kt"

for path in (MAIN, HOME):
    if not path.is_file():
        raise SystemExit(f"Required Android navigation source missing: {path}")

# Remove the retired Reader/Markdown destination from the extracted app.
# The Readest implementation below remains an independent, separately routed module.
home = HOME.read_text(encoding="utf-8")
home = home.replace(
    'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("md_viewer") }',
    'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { }'
)
home = home.replace(
    'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("reader_library") }',
    'HomeSecondaryEntry("文字工具", Icons.Outlined.TextFields, Modifier.weight(1f), activeTheme, cardEnd) { }'
)
HOME.write_text(home, encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")

def remove_when_branch(source: str, route_name: str) -> str:
    # Remove only the requested branch, stopping at the next sibling branch.
    # Avoid DOTALL regexes: nested Compose calls can corrupt the dispatcher.
    lines = source.splitlines(keepends=True)
    index = 0
    while index < len(lines):
        match = re.match(r'^(\s*)vm\.screen\s*==\s*"' + re.escape(route_name) + r'"\s*->', lines[index])
        if not match:
            index += 1
            continue
        indent = len(match.group(1))
        end = index + 1
        while end < len(lines):
            next_branch = re.match(r'^(\s*)(?:vm\.screen\s*==|else\s*->)', lines[end])
            if next_branch and len(next_branch.group(1)) == indent:
                break
            end += 1
        del lines[index:end]
    return "".join(lines)

main = re.sub(r"(?m)^import com\.shiwanju\.app\.ui\.(?:MdViewerPage|ReaderLibraryPage|ReaderReadingPage)\s*\n", "", main)
for retired_route in ("md_viewer", "reader_library", "reader_reading"):
    main = remove_when_branch(main, retired_route)
MAIN.write_text(main, encoding="utf-8")

for filename in (
    "MdViewerPage.kt",
    "ReaderLibraryPage.kt",
    "ReaderReadingPage.kt",
    "ReaderLocalData.kt",
    "ReaderMarkdownEngine.kt",
):
    (UI / filename).unlink(missing_ok=True)

if 'onNavigate("md_viewer")' in HOME.read_text(encoding="utf-8") or 'onNavigate("reader_library")' in HOME.read_text(encoding="utf-8"):
    raise SystemExit("文字工具入口仍然连接到已移除页面。")
if any(token in MAIN.read_text(encoding="utf-8") for token in ("MdViewerPage", "ReaderLibraryPage", "ReaderReadingPage", 'vm.screen == "md_viewer"', 'vm.screen == "reader_library"', 'vm.screen == "reader_reading"')):
    raise SystemExit("已移除页面仍残留在 MainActivity 路由中。")
print("Retired text-tools destination removed; continuing with independent Readest installation.")

# Install the new Readest implementation as a separate destination. Legacy Reader files above stay untouched.
READEST_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReadestLibraryPage.kt")
if not READEST_SOURCE.is_file():
    raise SystemExit(f"Readest source missing: {READEST_SOURCE}")
(UI / "ReadestLibraryPage.kt").write_text(READEST_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.ReadestLibraryPage" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("Cannot find HomeHubScreen import for Readest.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ReadestLibraryPage\n", 1)
route = '                        vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }'
new_route = '                        vm.screen == "readest_library" -> ReadestLibraryPage(onBack = { vm.goBackScreen() })\n' + route
if 'vm.screen == "readest_library" -> ReadestLibraryPage' not in main:
    if route not in main:
        raise SystemExit("Cannot find home route for Readest.")
    main = main.replace(route, new_route, 1)
MAIN.write_text(main, encoding="utf-8")
if 'vm.screen == "readest_library" -> ReadestLibraryPage' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("Readest route verification failed.")
# The TTS controller is shared by Readest; retain it while excluding old Reader screens.
tts_source = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderTtsEngine.kt")
if not tts_source.is_file():
    raise SystemExit(f"Readest shared TTS engine source missing: {tts_source}")
(UI / "ReaderTtsEngine.kt").write_text(tts_source.read_text(encoding="utf-8"), encoding="utf-8")
print("Independent Readest page installed; legacy Reader entry and implementation preserved.")


# The Readest implementation is intentionally installed as a separate module set.
for filename in ("ReadestModels.kt", "ReadestLibraryScreen.kt", "ReadestLibraryPage.kt", "ReadestImportParser.kt", "ReadestMobiAdapter.kt", "ReadestFixedLayoutScreen.kt", "ReadestReaderScreen.kt", "ReadestPaginationEngine.kt", "ReadestSidePanel.kt", "ReadestReaderChrome.kt", "ReadestFooterPanel.kt", "ReadestReaderSettingsPanels.kt", "ReadestOriginalFormatView.kt", "ReadestDocumentLoader.kt"):
    source = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui") / filename
    if not source.is_file():
        raise SystemExit(f"Readest module missing: {source}")
    (UI / filename).write_text(source.read_text(encoding="utf-8"), encoding="utf-8")

# Do not bundle large third-party font binaries in the APK.
# The optional font is downloaded into app-private cache only when selected.
# Keep its license notice in the repository for attribution and compliance.


# Readest milestone 1: align the reader chrome and wire every visible header action
# to an existing, real screen action. This runs after the isolated Readest source
# modules are copied into the Android project; the legacy Reader remains untouched.
READ_EST_SCREEN = UI / "ReadestReaderScreen.kt"
READ_EST_MODELS = UI / "ReadestModels.kt"

def replace_readest_once(source, old, new, label):
    # The source modules may already contain a UI milestone from a previous
    # iteration. Treat an already-applied replacement as success so the
    # installer remains repeatable across Kotlin compile and APK workflows.
    count = source.count(old)
    if count == 0:
        already_applied = {
            "document info state": "var showInfo" in source,
            "reader header actions": "onToggleBookmark" in source,
            "reader back hierarchy": "showInfo -> showInfo = false" in source,
            # Annotation navigation is a tab within the TOC drawer in this native UI.
            "annotation side panel visibility": "panel == ReadestPanel.TOC || panel == ReadestPanel.BOOKMARKS" in source,
            "document information dialog": "if (showInfo)" in source,
            "TOC footer panel toggle": "if (panel == ReadestPanel.TOC)" in source,
        }
        if new in source or already_applied.get(label, False):
            return source
    if count != 1:
        raise SystemExit(f"Readest UI patch anchor mismatch for {label}: expected 1, found {count}")
    return source.replace(old, new, 1)

models = READ_EST_MODELS.read_text(encoding="utf-8")
models = replace_readest_once(
    models,
    "    NONE, TOC, BOOKMARKS, FONT, THEME, PROGRESS, SPEAK",
    "    NONE, TOC, ANNOTATIONS, BOOKMARKS, FONT, THEME, PROGRESS, SPEAK",
    "annotation panel state"
)
READ_EST_MODELS.write_text(models, encoding="utf-8")

screen = READ_EST_SCREEN.read_text(encoding="utf-8")
screen = replace_readest_once(
    screen,
    '    var searchOpen by remember(bookUri) { mutableStateOf(false) }',
    '    var searchOpen by remember(bookUri) { mutableStateOf(false) }\n    var infoDialogOpen by remember(bookUri) { mutableStateOf(false) }',
    "document info state"
)
old_header = """        ReadestHeaderBar(
            title = bookTitle,
            contentColor = fg,
            onBack = onBack,
            onAddBookmark = {
                val current = scroll.value
                val active = headings.filter { (i, _, _) -> (headingOffsets[i] ?: Int.MAX_VALUE) <= current }.lastOrNull()
                val label = active?.third ?: ("阅读位置 " + (progress * 100).roundToInt() + "%")
                if (bookmarks.none { kotlin.math.abs(it.position - current) < 36 }) {
                    bookmarks = (bookmarks + ReadestBookmark(label, current, System.currentTimeMillis())).sortedBy { it.position }
                    ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
                }
                sideTab = ReadestSideTab.BOOKMARKS
                panel = ReadestPanel.BOOKMARKS
            },
            onSearch = { searchOpen = true },
            onOpenToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC }
        )"""
new_header = """        ReadestHeaderBar(
            title = bookTitle,
            contentColor = fg,
            isBookmarked = bookmarks.any { kotlin.math.abs(it.position - scroll.value) < 36 },
            onBack = onBack,
            onToggleBookmark = {
                val current = scroll.value
                val existing = bookmarks.firstOrNull { kotlin.math.abs(it.position - current) < 36 }
                bookmarks = if (existing != null) {
                    bookmarks.filterNot { it.createdAt == existing.createdAt }
                } else {
                    val active = headings.filter { (i, _, _) -> (headingOffsets[i] ?: Int.MAX_VALUE) <= current }.lastOrNull()
                    val label = active?.third ?: ("阅读位置 " + (progress * 100).roundToInt() + "%")
                    (bookmarks + ReadestBookmark(label, current, System.currentTimeMillis())).sortedBy { it.position }
                }
                ReadestLocalStore.saveBookmarks(context, bookUri, bookmarks)
            },
            onSearch = { searchOpen = true },
            onOpenToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },
            onOpenAnnotations = { sideTab = ReadestSideTab.ANNOTATIONS; panel = ReadestPanel.ANNOTATIONS },
            onShowInfo = { infoDialogOpen = true }
        )"""
screen = replace_readest_once(screen, old_header, new_header, "reader header actions")
screen = replace_readest_once(
    screen,
    '    BackHandler(enabled = searchOpen || panel != ReadestPanel.NONE || !chromeVisible) {\n        when {\n            searchOpen -> searchOpen = false',
    '    BackHandler(enabled = infoDialogOpen || searchOpen || panel != ReadestPanel.NONE || !chromeVisible) {\n        when {\n            infoDialogOpen -> infoDialogOpen = false\n            searchOpen -> searchOpen = false',
    "reader back hierarchy"
)
screen = replace_readest_once(
    screen,
    '    if (panel == ReadestPanel.TOC || panel == ReadestPanel.BOOKMARKS) {',
    '    if (panel == ReadestPanel.TOC || panel == ReadestPanel.ANNOTATIONS || panel == ReadestPanel.BOOKMARKS) {',
    "annotation side panel visibility"
)
constEnd = """            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("完成") } })
    }
    }
}"""
constInfo = """            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("完成") } })
    }

    if (infoDialogOpen) {
        val formatLabel = bookUri.substringBefore('?').substringAfterLast('.', "文档").uppercase()
        val characterCount = bookContent.count { !it.isWhitespace() }
        AlertDialog(
            onDismissRequest = { infoDialogOpen = false },
            title = { Text("文档信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(bookTitle, fontWeight = FontWeight.SemiBold)
                    Text("格式：$formatLabel")
                    Text("正文字符：$characterCount")
                    Text("章节标题：${headings.size}")
                    Text("阅读进度：${(progress * 100).roundToInt()}%")
                }
            },
            confirmButton = {
                TextButton(onClick = { infoDialogOpen = false }) { Text("完成") }
            }
        )
    }
    }
}"""
screen = replace_readest_once(screen, constEnd, constInfo, "document information dialog")
READ_EST_SCREEN.write_text(screen, encoding="utf-8")
print("Readest header milestone installed: bookmark toggle, search, TOC, annotation navigation and document info.")


# Readest milestone 1b: the reader source now owns its full-screen Box composition.
# Do not wrap it in another Column/Box here; the body, header, footer, panels and
# side drawer are already sibling overlays in ReadestReaderScreen.kt.
screen = READ_EST_SCREEN.read_text(encoding="utf-8")
screen = replace_readest_once(
    screen,
    '            onToc = { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC },',
    '            onToc = {\n                if (panel == ReadestPanel.TOC) panel = ReadestPanel.NONE\n                else { sideTab = ReadestSideTab.TOC; panel = ReadestPanel.TOC }\n            },',
    "TOC footer panel toggle"
)
READ_EST_SCREEN.write_text(screen, encoding="utf-8")
print("Readest overlay composition preserved; TOC footer uses a consistent toggle.")


# AndroidSVG is used only to rasterize EPUB-packaged SVG resources into cached PNGs.
# Keep the dependency declaration idempotent because this installer runs in both
# Kotlin-check and APK workflows against a freshly extracted source archive.
GRADLE_APP = Path("source/ShiWanJu-Android/app/build.gradle.kts")
if not GRADLE_APP.is_file():
    raise SystemExit(f"Android app Gradle file missing: {GRADLE_APP}")
gradle_text = GRADLE_APP.read_text(encoding="utf-8")
svg_dependency = 'implementation("com.caverock:androidsvg-aar:1.4")'
if svg_dependency not in gradle_text:
    dependency_block = re.search(r"(?m)^\s*dependencies\s*\{", gradle_text)
    if dependency_block is None:
        raise SystemExit("Cannot find app dependencies block for AndroidSVG")
    gradle_text = gradle_text[:dependency_block.end()] + "\n    " + svg_dependency + gradle_text[dependency_block.end():]
    GRADLE_APP.write_text(gradle_text, encoding="utf-8")
if svg_dependency not in GRADLE_APP.read_text(encoding="utf-8"):
    raise SystemExit("AndroidSVG dependency installation verification failed")
print("AndroidSVG dependency installed for safe EPUB SVG rasterization.")

# Bundle the MIT-licensed MOBI/KF8 parser into the Android source tree.
# Keep its original package namespace so the parser remains isolated from app UI.
MOBI_SOURCE = Path("native-overlay/app/src/main/java/com/localreader/lib/mobi")
MOBI_TARGET = Path("source/ShiWanJu-Android/app/src/main/java/com/localreader/lib/mobi")
if not MOBI_SOURCE.is_dir():
    raise SystemExit(f"MOBI parser source missing: {MOBI_SOURCE}")
for source in MOBI_SOURCE.rglob("*"):
    if source.is_file() and source.suffix in (".kt", ".md", ""):
        target = MOBI_TARGET / source.relative_to(MOBI_SOURCE)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(source.read_bytes())
if not (MOBI_TARGET / "LICENSE").is_file():
    raise SystemExit("MOBI parser MIT license was not installed.")
print("MIT MOBI/KF8 parser and license installed.")
