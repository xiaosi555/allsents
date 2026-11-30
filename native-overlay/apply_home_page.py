#!/usr/bin/env python3
from pathlib import Path
import re
import shutil

ROOT = Path(".")
JAVA = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
UI = JAVA / "ui"

# Install the dedicated native home screen.
shutil.copy2(
    ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/HomeScreen.kt",
    UI / "HomeScreen.kt"
)

# Let the existing My page open directly at one of its established subpages.
my_path = UI / "MyScreens.kt"
my = my_path.read_text(encoding="utf-8")
sig = re.search(r"@Composable\\s+fun MyScreen\\(vm: AppViewModel\\)\\s*\\{", my)
if not sig:
    raise SystemExit("Home page patch: MyScreen composable signature not found")
my = my[:sig.start()] + my[sig.start():].replace(
    sig.group(0),
    '@Composable\\nfun MyScreen(vm: AppViewModel, initialRoute: String = "home") {',
    1
)
route_pattern = re.compile(r'var route by remember \\{ mutableStateOf\\("home"\\) \\}')
if not route_pattern.search(my):
    raise SystemExit("Home page patch: MyScreen initial route state not found")
my = route_pattern.sub('var route by remember(initialRoute) { mutableStateOf(initialRoute) }', my, count=1)
my = my.replace('"texts" -> "文案"', '"texts" -> "文案记录"', 1)
my_path.write_text(my, encoding="utf-8")

# Wire all six home destinations to existing screens/routes.
main_path = JAVA / "MainActivity.kt"
main = main_path.read_text(encoding="utf-8")
for imp in (
    "import com.shiwanju.app.ui.HomeScreen",
    "import com.shiwanju.app.ui.OfficialAccountPage",
):
    if imp not in main:
        anchor = "import com.shiwanju.app.ui.LayoutScreen"
        if anchor not in main:
            raise SystemExit("Home page patch: MainActivity import anchor missing")
        main = main.replace(anchor, anchor + "\\n" + imp, 1)

dispatcher = re.search(r'when\\s*\\(\\s*vm\\.screen\\s*\\)\\s*\\{', main)
if not dispatcher:
    raise SystemExit("Home page patch: MainActivity screen dispatcher not found")
open_brace = main.find("{", dispatcher.start())
depth = 0
close_brace = -1
for pos in range(open_brace, len(main)):
    if main[pos] == "{":
        depth += 1
    elif main[pos] == "}":
        depth -= 1
        if depth == 0:
            close_brace = pos
            break
if close_brace < 0:
    raise SystemExit("Home page patch: MainActivity dispatcher braces are unbalanced")
block = main[dispatcher.start():close_brace + 1]
if '"home" -> HomeScreen(vm)' not in block:
    anchor = '                        "layout" -> LayoutScreen(vm)'
    if anchor not in block:
        raise SystemExit("Home page patch: layout route anchor missing")
    additions = '''                        "home" -> HomeScreen(vm) { vm.screen = "my" }
                        "official_account" -> OfficialAccountPage { vm.screen = "home" }
                        "my_texts" -> MyScreen(vm, initialRoute = "texts")
                        "my_layouts" -> MyScreen(vm, initialRoute = "layouts")
                        "my_more" -> MyScreen(vm, initialRoute = "more")
                        "my" -> MyScreen(vm, initialRoute = "home")
'''
    block = block.replace(anchor, additions + anchor, 1)
    main = main[:dispatcher.start()] + block + main[close_brace + 1:]

# First app entry becomes the new home; subsequent route changes are not overridden.
if 'LaunchedEffect(Unit) { if (vm.screen == "layout") vm.screen = "home" }' not in main:
    anchor = "        setContent {"
    if anchor not in main:
        raise SystemExit("Home page patch: setContent anchor missing")
    main = main.replace(anchor, anchor + '\\n            LaunchedEffect(Unit) { if (vm.screen == "layout") vm.screen = "home" }', 1)

main_path.write_text(main, encoding="utf-8")

# Verify labels, placeholders, destinations and route wiring before compilation.
home = (UI / "HomeScreen.kt").read_text(encoding="utf-8")
checks = {
    "main 文案页 entry": 'MainHomeCard("文案页"' in home and 'vm.screen = "layout"' in home,
    "main 文章页 entry": 'MainHomeCard("文章页"' in home and 'vm.screen = "xingtu_article_editor"' in home,
    "公众号 page entry": 'SmallHomeCard("拾万句"' in home and 'vm.screen = "official_account"' in home,
    "文案记录 entry": 'SmallHomeCard("文案记录"' in home and 'vm.screen = "my_texts"' in home,
    "版式 entry": 'SmallHomeCard("版式"' in home and 'vm.screen = "my_layouts"' in home,
    "更多 entry": 'SmallHomeCard("更多"' in home and 'vm.screen = "my_more"' in home,
    "non-interactive tool placeholders": "tools.chunked(4)" in home and ".clickable" not in home[home.index("val tools ="):home.index('Text("最近创作"')],
    "recent creations": 'Text("最近创作"' in home and "vm.data.articles" in home,
    "bottom navigation": 'Text("主页"' in home and 'Text("我的"' in home,
    "home route": '"home" -> HomeScreen(vm)' in main,
    "official account route": '"official_account" -> OfficialAccountPage' in main,
    "My subpage routing": 'initialRoute = "texts"' in main and 'initialRoute = "layouts"' in main and 'initialRoute = "more"' in main,
    "My page direct route": 'initialRoute: String = "home"' in my and 'mutableStateOf(initialRoute)' in my,
}
failed = [name for name, ok in checks.items() if not ok]
if failed:
    raise SystemExit("Home page acceptance checks failed: " + "; ".join(failed))
print("Home page installed: first row, second row, inert tool placeholders, recent creations, bottom navigation and all routes verified.")
