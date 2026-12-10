from pathlib import Path
import re

# The old Markdown viewer was reachable only through the retired "文字工具"
# destination. Keep this build step as a cleanup guard so older build archives
# cannot accidentally package the removed page or route.
ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
MAIN = ROOT / "MainActivity.kt"
HOME = UI / "HomeHubScreen.kt"
MANIFEST = Path("source/ShiWanJu-Android/app/src/main/AndroidManifest.xml")

if not HOME.is_file() or not MAIN.is_file():
    raise SystemExit("Cannot verify removed text-tools destination: Android home or MainActivity is missing.")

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
main = re.sub(r"(?m)^\s*import com\.shiwanju\.app\.ui\.(?:MdViewerPage|ReaderLibraryPage|ReaderReadingPage)\s*\n", "", main)
main = re.sub(r'(?m)^\s*vm\.screen == "(?:md_viewer|reader_reading)" -> [^\n]*\n', "", main)
main = re.sub(
    r'(?m)^\s*vm\.screen == "reader_library" -> ReaderLibraryPage\(\n.*?^\s*\)\s*\n',
    "",
    main,
    flags=re.MULTILINE | re.DOTALL
)
MAIN.write_text(main, encoding="utf-8")

# The removed Reader TTS adapter no longer needs package-visibility access.
if MANIFEST.is_file():
    manifest = MANIFEST.read_text(encoding="utf-8")
    manifest = re.sub(
        r'\s*<intent>\s*<action\s+android:name="android.intent.action.TTS_SERVICE"\s*/>\s*</intent>',
        "",
        manifest
    )
    manifest = re.sub(r"<queries>\s*</queries>", "", manifest)
    MANIFEST.write_text(manifest, encoding="utf-8")

for filename in (
    "MdViewerPage.kt",
    "ReaderLibraryPage.kt",
    "ReaderReadingPage.kt",
    "ReaderLocalData.kt",
    "ReaderMarkdownEngine.kt",
    "ReaderTtsEngine.kt",
):
    (UI / filename).unlink(missing_ok=True)

if 'onNavigate("md_viewer")' in HOME.read_text(encoding="utf-8") or 'onNavigate("reader_library")' in HOME.read_text(encoding="utf-8"):
    raise SystemExit("文字工具入口仍然连接到已移除页面。")
if any(token in MAIN.read_text(encoding="utf-8") for token in ("MdViewerPage", "ReaderLibraryPage", "ReaderReadingPage", 'vm.screen == "md_viewer"', 'vm.screen == "reader_library"', 'vm.screen == "reader_reading"')):
    raise SystemExit("已移除页面仍残留在 MainActivity 路由中。")
if any((UI / name).exists() for name in ("MdViewerPage.kt", "ReaderLibraryPage.kt", "ReaderReadingPage.kt", "ReaderLocalData.kt", "ReaderMarkdownEngine.kt", "ReaderTtsEngine.kt")):
    raise SystemExit("已移除页面的 Kotlin 源文件仍残留。")

print("Retired text-tools destination removed: no Markdown/Reader page source, route, or TTS adapter is packaged.")
