from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
MAIN = ROOT / "MainActivity.kt"
HOME = UI / "HomeHubScreen.kt"
SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderLibraryPage.kt")
READING_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderReadingPage.kt")
DATA_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ReaderLocalData.kt")
TARGET = UI / "ReaderLibraryPage.kt"

for path in (MAIN, HOME, SOURCE, READING_SOURCE, DATA_SOURCE):
    if not path.is_file():
        raise SystemExit(f"Required Reader source missing: {path}")

TARGET.write_text(SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderReadingPage.kt").write_text(READING_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")
(UI / "ReaderLocalData.kt").write_text(DATA_SOURCE.read_text(encoding="utf-8"), encoding="utf-8")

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

print("Reader library UI installed; legacy Markdown viewer remains available as its first import/read target.")
