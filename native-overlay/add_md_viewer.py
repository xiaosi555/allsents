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

def remove_when_branch(source: str, route_name: str) -> str:
    # Remove only the requested branch, stopping at the next sibling branch.
    # Avoid DOTALL regexes: nested Compose calls can corrupt the dispatcher.
    lines = source.splitlines(keepends=True)
    index = 0
    while index < len(lines):
        match = re.match(r'^(\\s*)vm\\.screen\\s*==\\s*"' + re.escape(route_name) + r'"\\s*->', lines[index])
        if not match:
            index += 1
            continue
        indent = len(match.group(1))
        end = index + 1
        while end < len(lines):
            next_branch = re.match(r'^(\\s*)(?:vm\\.screen\\s*==|else\\s*->)', lines[end])
            if next_branch and len(next_branch.group(1)) == indent:
                break
            end += 1
        del lines[index:end]
    return "".join(lines)

main = re.sub(r"(?m)^import com\\.shiwanju\\.app\\.ui\\.(?:MdViewerPage|ReaderLibraryPage|ReaderReadingPage)\\s*\\n", "", main)
for retired_route in ("md_viewer", "reader_library", "reader_reading"):
    main = remove_when_branch(main, retired_route)
MAIN.write_text(main, encoding="utf-8")

# Keep Android TTS package visibility because the independent Readest reader uses it.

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
if any((UI / name).exists() for name in ("MdViewerPage.kt", "ReaderLibraryPage.kt", "ReaderReadingPage.kt", "ReaderLocalData.kt", "ReaderMarkdownEngine.kt")):
    raise SystemExit("已移除页面的 Kotlin 源文件仍残留。")

print("Retired text-tools destination removed; shared Readest TTS engine and package visibility are preserved.")
