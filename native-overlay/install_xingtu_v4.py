#!/usr/bin/env python3
"""Install the independent Xingtu 4.0 framework into the generated Android project."""
from pathlib import Path
import re
import shutil

ROOT = Path(".")
JAVA = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
UI = JAVA / "ui"
MAIN = JAVA / "MainActivity.kt"
LAYOUT = UI / "LayoutScreen.kt"
OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuEditorScreenV4.kt"
TARGET = UI / "XingtuEditorScreenV4.kt"

for path in (MAIN, LAYOUT, OVERLAY):
    if not path.is_file():
        raise SystemExit(f"Xingtu 4.0 install: required source missing: {path}")

UI.mkdir(parents=True, exist_ok=True)
shutil.copy2(OVERLAY, TARGET)

main = MAIN.read_text(encoding="utf-8")
import_line = "import com.shiwanju.app.ui.XingtuEditorScreenV4"
if import_line not in main:
    anchor = "import com.shiwanju.app.ui.LayoutScreen"
    if anchor not in main:
        raise SystemExit("Xingtu 4.0 install: cannot find LayoutScreen import anchor")
    main = main.replace(anchor, anchor + "\n" + import_line, 1)

route = '"xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { vm.screen = "layout" }'
if route not in main:
    anchor = '"xingtu_article_editor" -> ArticleEditorScreen(vm) { vm.screen = "layout" }'
    if anchor in main:
        main = main.replace(anchor, anchor + "\n                        " + route, 1)
    else:
        dispatcher = re.search(r'when\s*\(\s*vm\.screen\s*\)\s*\{', main)
        if not dispatcher:
            raise SystemExit("Xingtu 4.0 install: screen dispatcher not found")
        close = main.find('"layout" -> LayoutScreen(vm)', dispatcher.start())
        if close < 0:
            raise SystemExit("Xingtu 4.0 install: layout route not found")
        main = main[:close] + route + "\n                        " + main[close:]

layout = LAYOUT.read_text(encoding="utf-8")
if "import androidx.compose.material3.TextButton" not in layout:
    package_end = layout.find("\n")
    if package_end < 0:
        raise SystemExit("Xingtu 4.0 install: LayoutScreen package declaration is malformed")
    layout = layout[:package_end + 1] + "import androidx.compose.material3.TextButton\n" + layout[package_end + 1:]
entry = 'TextButton(onClick = { vm.screen = "xingtu_article_editor_v4" }) { Text("醒图 4.0", color = AppColors.Theme, fontSize = 12.sp) }'
if entry not in layout:
    anchor = 'contentDescription = "秀米式文章排版"'
    at = layout.find(anchor)
    if at < 0:
        raise SystemExit("Xingtu 4.0 install: cannot find existing Xiumi top-bar entry")
    line_start = layout.rfind("\n", 0, at) + 1
    layout = layout[:line_start] + "        " + entry + "\n" + layout[line_start:]

MAIN.write_text(main, encoding="utf-8")
LAYOUT.write_text(layout, encoding="utf-8")

# Fail closed: route, entry, and independent composable must all exist.
check_main = MAIN.read_text(encoding="utf-8")
check_layout = LAYOUT.read_text(encoding="utf-8")
check_screen = TARGET.read_text(encoding="utf-8")
required = [
    route,
    import_line,
    "fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit)",
    'onClick = { vm.screen = "xingtu_article_editor_v4" }',
    "xingtuV4TextTools",
    "xingtuV4ImageTools",
    "二级面板容器",
]
for token in required:
    source = check_screen if token.startswith(("fun Xingtu", "xingtuV4", "二级")) else check_main + check_layout
    if token not in source:
        raise SystemExit("Xingtu 4.0 install verification failed: " + token)

print("Xingtu 4.0 installed: independent screen, route, and LayoutScreen entry verified.")
