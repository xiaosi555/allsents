from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
MAIN = ROOT / "MainActivity.kt"
HOME = UI / "HomeHubScreen.kt"
SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderLibraryPage.kt")
TARGET = UI / "ReaderLibraryPage.kt"

for path in (MAIN, HOME, SOURCE):
    if not path.is_file():
        raise SystemExit(f"Required Reader source missing: {path}")

TARGET.write_text(SOURCE.read_text(encoding="utf-8"), encoding="utf-8")

home = HOME.read_text(encoding="utf-8")
home = home.replace('if (label == "Reader") onNavigate("md_viewer")',
                    'if (label == "Reader") onNavigate("reader_library")', 1)
if 'if (label == "Reader") onNavigate("reader_library")' not in home:
    raise SystemExit("Cannot route Reader homepage entry to the library.")
HOME.write_text(home, encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.ReaderLibraryPage" not in main:
    anchor = "import com.shiwanju.app.ui.MdViewerPage\n"
    if anchor not in main:
        raise SystemExit("Cannot find MdViewerPage import in MainActivity.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ReaderLibraryPage\n", 1)

route = '                        vm.screen == "md_viewer" -> MdViewerPage { vm.goBackScreen() }'
new_route = '                        vm.screen == "reader_library" -> ReaderLibraryPage(\n                            onBack = { vm.goBackScreen() },\n                            onOpenMarkdown = { vm.navigateScreen("md_viewer") }\n                        )\n' + route
if 'vm.screen == "reader_library" -> ReaderLibraryPage(' not in main:
    if route not in main:
        raise SystemExit("Cannot find existing Markdown route in MainActivity.")
    main = main.replace(route, new_route, 1)
MAIN.write_text(main, encoding="utf-8")

if 'onNavigate("reader_library")' not in HOME.read_text(encoding="utf-8"):
    raise SystemExit("Reader homepage route verification failed.")
if 'vm.screen == "reader_library" -> ReaderLibraryPage(' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("Reader library route verification failed.")

# Add real reading-appearance controls to the existing Markdown reading surface.
MD_PAGE = UI / "MdViewerPage.kt"
md = MD_PAGE.read_text(encoding="utf-8")
package_anchor = "package com.shiwanju.app.ui\\n"
for imp in (
    "import androidx.compose.material3.LocalTextStyle",
    "import androidx.compose.ui.text.TextStyle",
):
    if imp not in md:
        md = md.replace(package_anchor, package_anchor + imp + "\\n", 1)

state_anchor = '    var outlineOpen by remember(source) { mutableStateOf(false) }'
settings_state = """    var readerFontSize by remember { mutableStateOf(18f) }
    var readerLineSpacing by remember { mutableStateOf(1.55f) }
    var readerMargin by remember { mutableStateOf(20f) }
    var readerTheme by remember { mutableStateOf("纸白") }
    var readerSettingsOpen by remember { mutableStateOf(false) }
    val readerBackground = when (readerTheme) {
        "羊皮" -> Color(0xFFF1E8D5)
        "灰白" -> Color(0xFFF0F1F3)
        else -> Color(0xFFFAF9F6)
    }"""
if "var readerFontSize by remember" not in md:
    if state_anchor not in md:
        raise SystemExit("Reader appearance state anchor missing.")
    md = md.replace(state_anchor, state_anchor + "\\n" + settings_state, 1)

md = md.replace(
    "CompositionLocalProvider(LocalTextToolbar provides readerTextToolbar)",
    "CompositionLocalProvider(LocalTextToolbar provides readerTextToolbar, LocalTextStyle provides TextStyle(fontSize = readerFontSize.sp, lineHeight = (readerFontSize * readerLineSpacing).sp))",
    1
)
md = md.replace(
    "Modifier.fillMaxSize().background(Color.White), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)",
    "Modifier.fillMaxSize().background(readerBackground), contentPadding = PaddingValues(horizontal = readerMargin.dp, vertical = 24.dp)",
    1
)

# Make the controls reachable from the reader's existing overflow menu.
menu_anchor = '                DropdownMenu(menu, { menu = false }) {\\n                    if (current != null) {'
menu_item = """                    if (current != null) {
                        DropdownMenuItem(
                            text = { Text("阅读外观") },
                            leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                            onClick = { menu = false; readerSettingsOpen = true }
                        )"""
if "text = { Text(\"阅读外观\") }" not in md:
    if menu_anchor not in md:
        raise SystemExit("Reader overflow menu anchor missing.")
    md = md.replace(menu_anchor, menu_item, 1)

dialog_anchor = '    if (speechDialog) AlertDialog('
appearance_dialog = """    if (readerSettingsOpen) AlertDialog(
        onDismissRequest = { readerSettingsOpen = false },
        title = { Text("阅读外观") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("页面背景", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("纸白", "羊皮", "灰白").forEach { theme ->
                        FilterChip(
                            selected = readerTheme == theme,
                            onClick = { readerTheme = theme },
                            label = { Text(theme) }
                        )
                    }
                }
                Text("字号：${readerFontSize.toInt()} sp", fontSize = 13.sp)
                Slider(
                    value = readerFontSize,
                    onValueChange = { readerFontSize = it },
                    valueRange = 14f..26f,
                    steps = 11
                )
                Text("行距：${String.format(Locale.getDefault(), "%.2f", readerLineSpacing)}", fontSize = 13.sp)
                Slider(
                    value = readerLineSpacing,
                    onValueChange = { readerLineSpacing = it },
                    valueRange = 1.2f..2.2f,
                    steps = 9
                )
                Text("正文边距：${readerMargin.toInt()} dp", fontSize = 13.sp)
                Slider(
                    value = readerMargin,
                    onValueChange = { readerMargin = it },
                    valueRange = 12f..36f,
                    steps = 11
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { readerSettingsOpen = false }) { Text("完成") }
        }
    )
"""
if "if (readerSettingsOpen) AlertDialog(" not in md:
    if dialog_anchor not in md:
        raise SystemExit("Reader appearance dialog insertion anchor missing.")
    md = md.replace(dialog_anchor, appearance_dialog + "\\n    " + dialog_anchor, 1)

if 'Text("阅读外观")' not in md or "readerBackground" not in md or "readerFontSize" not in md:
    raise SystemExit("Reader appearance integration verification failed.")
MD_PAGE.write_text(md, encoding="utf-8")

print("Reader library UI installed; legacy Markdown viewer remains available as its first import/read target.")
