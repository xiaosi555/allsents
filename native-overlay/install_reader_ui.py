from pathlib import Path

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
for filename in ("ReadestModels.kt", "ReadestLibraryScreen.kt", "ReadestReaderScreen.kt", "ReadestSidePanel.kt", "ReadestReaderChrome.kt", "ReadestFooterPanel.kt", "ReadestReaderSettingsPanels.kt"):
    source = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui") / filename
    if not source.is_file():
        raise SystemExit(f"Readest module missing: {source}")
    (UI / filename).write_text(source.read_text(encoding="utf-8"), encoding="utf-8")
