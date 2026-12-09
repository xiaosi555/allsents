from pathlib import Path
import re
from urllib.request import Request, urlopen

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
MAIN = ROOT / "MainActivity.kt"
HOME = UI / "HomeHubScreen.kt"
SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderLibraryPage.kt")
READING_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderReadingPage.kt")
DATA_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderLocalData.kt")
MARKDOWN_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderMarkdownEngine.kt")
TTS_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderTtsEngine.kt")
MANIFEST = Path("source/ShiWanJu-Android/app/src/main/AndroidManifest.xml")
TARGET = UI / "ReaderLibraryPage.kt"

for path in (MAIN, HOME, SOURCE, READING_SOURCE, DATA_SOURCE, MARKDOWN_SOURCE, TTS_SOURCE, MANIFEST):
    if not path.is_file():
        raise SystemExit(f"Required Reader source missing: {path}")

TARGET.write_text(SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderReadingPage.kt").write_text(READING_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderLocalData.kt").write_text(DATA_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderMarkdownEngine.kt").write_text(MARKDOWN_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderTtsEngine.kt").write_text(TTS_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")

manifest = MANIFEST.read_text(encoding="utf-8")
tts_query = """    <queries>
        <intent>
            <action android:name="android.intent.action.TTS_SERVICE" />
        </intent>
    </queries>
"""
if "android.intent.action.TTS_SERVICE" not in manifest:
    if "<queries>" in manifest:
        manifest = manifest.replace("<queries>", """<queries>
        <intent>
            <action android:name="android.intent.action.TTS_SERVICE" />
        </intent>""", 1)
    else:
        if "<application" not in manifest:
            raise SystemExit("Cannot add Android TTS package visibility query: application tag missing.")
        manifest = manifest.replace("<application", tts_query + "\n    <application", 1)
    MANIFEST.write_text(manifest, encoding="utf-8")

home = HOME.read_text(encoding="utf-8")
# The legacy Reader entry is wired by add_md_viewer.py as a HomeToolEntry
# callback. Replace only that callback; do not touch the separate Readest route.
legacy_md_callback = 'HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("md_viewer") }'
legacy_reader_callback = 'HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("reader_library") }'
if legacy_md_callback in home:
    home = home.replace(legacy_md_callback, legacy_reader_callback, 1)
elif 'if (label == "Reader") onNavigate("reader_library")' in home:
    pass
elif legacy_reader_callback not in home:
    raise SystemExit("Cannot route legacy Reader homepage callback to its library.")
HOME.write_text(home, encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.ReaderLibraryPage" not in main:
    anchor = "import com.shiwanju.app.ui.MdViewerPage\n"
    if anchor not in main:
        raise SystemExit("Cannot find MdViewerPage import in MainActivity.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ReaderLibraryPage\nimport com.shiwanju.app.ui.ReaderReadingPage\n", 1)

route = '                        vm.screen == "md_viewer" -> MdViewerPage { vm.goBackScreen() }'
new_route = '                        vm.screen == "reader_library" -> ReaderLibraryPage(\n                            onBack = { vm.goBackScreen() },\n                            onOpenMarkdown = { vm.navigateScreen("md_viewer") },\n                            onOpenReadingDemo = { vm.navigateScreen("reader_reading") }\n                        )\n' + route
if 'vm.screen == "reader_library" -> ReaderLibraryPage(' not in main:
    if route not in main:
        raise SystemExit("Cannot find existing Markdown route in MainActivity.")
    main = main.replace(route, new_route, 1)
if 'vm.screen == "reader_reading" -> ReaderReadingPage' not in main:
    if route not in main:
        raise SystemExit("Cannot find Markdown route for Reader reading screen.")
    main = main.replace(route, '                        vm.screen == "reader_reading" -> ReaderReadingPage(onBack = { vm.goBackScreen() })\n' + route, 1)
MAIN.write_text(main, encoding="utf-8")

if 'onNavigate("reader_library")' not in HOME.read_text(encoding="utf-8"):
    raise SystemExit("Reader homepage route verification failed.")
if 'vm.screen == "reader_library" -> ReaderLibraryPage(' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("Reader library route verification failed.")

# Keep the legacy Markdown reader source untouched; appearance controls will be implemented in Reader.

print("Reader library UI, Markdown block parser and Android TTS adapter installed; TTS service package visibility verified.")



# Install the new Readest implementation as a separate destination. Legacy Reader files above stay untouched.
READEST_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReadestLibraryPage.kt")
if not READEST_SOURCE.is_file():
    raise SystemExit(f"Readest source missing: {READEST_SOURCE}")
(UI / "ReadestLibraryPage.kt").write_text(READEST_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.ReadestLibraryPage" not in main:
    anchor = "import com.shiwanju.app.ui.MdViewerPage\n"
    if anchor not in main:
        raise SystemExit("Cannot find MdViewerPage import for Readest.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ReadestLibraryPage\n", 1)
route = '                        vm.screen == "md_viewer" -> MdViewerPage { vm.goBackScreen() }'
new_route = '                        vm.screen == "readest_library" -> ReadestLibraryPage(onBack = { vm.goBackScreen() })\n' + route
if 'vm.screen == "readest_library" -> ReadestLibraryPage' not in main:
    if route not in main:
        raise SystemExit("Cannot find Markdown route for Readest.")
    main = main.replace(route, new_route, 1)
MAIN.write_text(main, encoding="utf-8")
if 'vm.screen == "readest_library" -> ReadestLibraryPage' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("Readest route verification failed.")
print("Independent Readest page installed; legacy Reader entry and implementation preserved.")


# The Readest implementation is intentionally installed as a separate module set.
for filename in ("ReadestModels.kt", "ReadestLibraryScreen.kt", "ReadestLibraryPage.kt", "ReadestImportParser.kt", "ReadestMobiAdapter.kt", "ReadestFixedLayoutScreen.kt", "ReadestReaderScreen.kt", "ReadestPaginationEngine.kt", "ReadestSidePanel.kt", "ReadestReaderChrome.kt", "ReadestFooterPanel.kt", "ReadestReaderSettingsPanels.kt"):
    source = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui") / filename
    if not source.is_file():
        raise SystemExit(f"Readest module missing: {source}")
    (UI / filename).write_text(source.read_text(encoding="utf-8"), encoding="utf-8")

# Bundle one full-coverage commercial Chinese body font. Pin the immutable
# upstream revision and retain the font's separate license notice in assets.
FONT_ASSET_DIR = Path("source/ShiWanJu-Android/app/src/main/assets/fonts")
FONT_ASSET_DIR.mkdir(parents=True, exist_ok=True)
FONT_TARGET = FONT_ASSET_DIR / "AlibabaPuHuiTi-3-55-Regular.ttf"
FONT_URL = "https://raw.githubusercontent.com/JOYCEQL/magic-resume/8f9445dfc0c3d230ef305b8c03df51b6e52156ee/public/fonts/AlibabaPuHuiTi-3-55-Regular.ttf"
if not FONT_TARGET.is_file() or FONT_TARGET.stat().st_size != 8532824:
    request = Request(FONT_URL, headers={"User-Agent": "allsents-android-build"})
    with urlopen(request, timeout=90) as response:
        font_bytes = response.read()
    if len(font_bytes) != 8532824 or not font_bytes.startswith(b"\\x00\\x01\\x00\\x00"):
        raise SystemExit(f"Alibaba PuHuiTi font download validation failed: {len(font_bytes)} bytes")
    FONT_TARGET.write_bytes(font_bytes)
license_source = Path("native-overlay/app/src/main/assets/fonts/AlibabaPuHuiTi-3.0-LICENSE.txt")
if not license_source.is_file():
    raise SystemExit("Alibaba PuHuiTi license notice missing from repository.")
(FONT_ASSET_DIR / license_source.name).write_text(license_source.read_text(encoding="utf-8"), encoding="utf-8")
print(f"Alibaba PuHuiTi 3.0 regular font installed: {FONT_TARGET.stat().st_size} bytes.")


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
