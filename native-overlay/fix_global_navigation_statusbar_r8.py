#!/usr/bin/env python3
from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android")
JAVA = ROOT / "app/src/main/java/com/shiwanju/app"
UI = JAVA / "ui"

def read(path: Path) -> str:
    if not path.is_file():
        raise SystemExit(f"Required source missing: {path}")
    return path.read_text(encoding="utf-8")

def write(path: Path, source: str) -> None:
    path.write_text(source, encoding="utf-8")

def replace_once(source: str, old: str, new: str, label: str) -> str:
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one source anchor, found {count}")
    return source.replace(old, new, 1)

# 1) A single app-level screen stack. Existing vm.screen assignments are
# forward navigation; back actions pop the previous route. Home is the root.
vm_path = UI / "AppViewModel.kt"
vm = read(vm_path)
old_screen = '    var screen by mutableStateOf("layout")          // layout / my'
new_screen = '''    private val screenState = mutableStateOf("home")
    private val screenHistory = mutableListOf<String>()
    var screen: String
        get() = screenState.value
        set(value) {
            if (value == screenState.value) return
            if (value == "home") screenHistory.clear()
            else screenHistory.add(screenState.value)
            screenState.value = value
        }

    /** Pop exactly one app route. Returns false only when already at the home root. */
    fun navigateBack(): Boolean {
        if (screenHistory.isEmpty()) return false
        screenState.value = screenHistory.removeAt(screenHistory.lastIndex)
        return true
    }
'''
vm = replace_once(vm, old_screen, new_screen, "AppViewModel global navigation state")
write(vm_path, vm)

# 2) Android system Back uses the same stack as visible page back controls.
main_path = JAVA / "MainActivity.kt"
main = read(main_path)
if "import androidx.activity.compose.BackHandler" not in main:
    main = replace_once(main, "import androidx.activity.ComponentActivity\n", "import androidx.activity.ComponentActivity\nimport androidx.activity.compose.BackHandler\n", "MainActivity BackHandler import")
main = main.replace('            LaunchedEffect(Unit) { if (vm.screen == "layout") vm.screen = "home" }\n', "")
main = main.replace('LaunchedEffect(Unit) { if (vm.screen == "layout") vm.screen = "home" }', "")
# Route callbacks are back actions, not new forward navigations.
main = main.replace('{ vm.screen = "layout" }', '{ vm.navigateBack() }')
main = main.replace('{ vm.screen = "home" }', '{ vm.navigateBack() }')
if "BackHandler(enabled = vm.screen != \"home\")" not in main:
    main = replace_once(main, "        setContent {\n", "        setContent {\n            BackHandler(enabled = vm.screen != \"home\") { vm.navigateBack() }\n", "MainActivity root BackHandler")

# System-bar icon color follows the surface actually shown by each route.
old_status = '''                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
                        !AppColors.IsDark
                }'''
new_status = '''                SideEffect {
                    // true means dark system-bar icons; choose from the actual page surface.
                    val darkSystemBarSurface = when (vm.screen) {
                        "xiumi_article_layout" -> false
                        "my", "my_texts", "my_layouts", "my_more", "official_account" -> AppColors.IsDark
                        else -> true // Home, 文案页 and 文章页 use dark surfaces.
                    }
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkSystemBarSurface
                        isAppearanceLightNavigationBars = !darkSystemBarSurface
                    }
                }'''
if old_status in main:
    main = replace_once(main, old_status, new_status, "route-aware system bar contrast")
elif "darkSystemBarSurface" not in main:
    raise SystemExit("MainActivity: cannot find the existing status-bar SideEffect to update")
write(main_path, main)

# 3) My-page nested routes pop locally first; the My root pops the app stack.
my_path = UI / "MyScreens.kt"
my = read(my_path)
my = replace_once(my,
    '    BackHandler { if (route == "home") { vm.screen = "layout" } else route = "home" }',
    '    BackHandler { if (route == "home") vm.navigateBack() else route = "home" }',
    "My page system BackHandler")
my = replace_once(my,
    'IconButton(onClick = { if (route == "home") { vm.screen = "layout" } else route = "home" }) {',
    'IconButton(onClick = { if (route == "home") vm.navigateBack() else route = "home" }) {',
    "My page toolbar back button")
write(my_path, my)

# 4) 文案页 logo is a direct Home shortcut; remove camera and palette routes,
# leaving only the Edit action at the top right.
layout_path = UI / "LayoutScreen.kt"
layout = read(layout_path)
layout = re.sub(r'^import androidx\.compose\.material\.icons\.outlined\.PhotoCamera\n', '', layout, flags=re.M)
layout = re.sub(r'^import androidx\.compose\.material\.icons\.outlined\.Palette\n', '', layout, flags=re.M)
logo_old = 'Image(painter = painterResource(R.drawable.app_logo), contentDescription = "拾万句", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp))'
logo_new = 'Image(painter = painterResource(R.drawable.app_logo), contentDescription = "返回主页", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp).clickable { vm.screen = "home" })'
layout = replace_once(layout, logo_old, logo_new, "文案页 logo home shortcut")
start = layout.find('        IconButton(\n            onClick = { vm.screen = "xingtu_article_editor" }')
if start < 0:
    raise SystemExit("文案页 camera entry block not found")
end = layout.find('        ThemeChip(if (vm.editing) "完成" else "编辑", vm.editing) { vm.toggleEditing() }', start)
if end < 0:
    raise SystemExit("文案页 Edit button not found after camera entry")
layout = layout[:start] + layout[end:]
palette_start = layout.find('        // Xiumi-style article layout entry:')
if palette_start >= 0:
    palette_end = layout.find('\n    }', palette_start)
    if palette_end < 0:
        raise SystemExit("文案页 palette entry block is not balanced")
    layout = layout[:palette_start] + layout[palette_end:]
if 'contentDescription = "醒图文章编辑器"' in layout or 'contentDescription = "秀米式文章排版"' in layout:
    raise SystemExit("Obsolete camera/palette entry remains in 文案页 TopBar")
if 'ThemeChip(if (vm.editing) "完成" else "编辑", vm.editing)' not in layout:
    raise SystemExit("文案页 Edit action was accidentally removed")
write(layout_path, layout)

# 5) Home tools become plain icons above labels: no colored tile backgrounds.
home_path = UI / "HomeScreen.kt"
home = read(home_path)
old_tool = '''                            Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF252D20)), contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = HomeAccent.copy(alpha = .9f), modifier = Modifier.size(25.dp))
                            }'''
new_tool = '''                            Icon(icon, contentDescription = label, tint = HomeAccent.copy(alpha = .9f), modifier = Modifier.size(28.dp))'''
if old_tool in home:
    home = home.replace(old_tool, new_tool, 1)
elif 'Icon(icon, contentDescription = label, tint = HomeAccent.copy(alpha = .9f), modifier = Modifier.size(28.dp))' in home or 'Icon(icon, contentDescription = null, tint = HomeAccent.copy(alpha = .95f), modifier = Modifier.size(27.dp))' in home:
    # The home source already uses plain icons; keep the patch idempotent.
    pass
else:
    raise SystemExit("Home tool icon source is neither the old tile nor the verified plain-icon layout")
write(home_path, home)

# 6) Restore R8 + resource shrinking for debug without removing features.
gradle_path = ROOT / "app/build.gradle.kts"
gradle = read(gradle_path)
if "debug {" not in gradle:
    gradle = replace_once(gradle, "    buildTypes {\n", '''    buildTypes {
        debug {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
''', "Gradle debug R8 configuration")
else:
    debug_match = re.search(r'(?s)debug\s*\{(.*?)\n\s*\}', gradle)
    if not debug_match:
        raise SystemExit("Gradle debug build type exists but cannot be parsed safely")
    body = debug_match.group(1)
    required = ["isMinifyEnabled = true", "isShrinkResources = true", '"proguard-rules.pro"']
    missing = [item for item in required if item not in body]
    if missing:
        raise SystemExit("Gradle debug build type is incomplete: " + ", ".join(missing))
if not (ROOT / "app/proguard-rules.pro").is_file():
    raise SystemExit("R8 requires the existing app/proguard-rules.pro; refusing to build without keep rules")
write(gradle_path, gradle)

# 7) Acceptance checks before Kotlin compilation.
vm = read(vm_path)
main = read(main_path)
my = read(my_path)
layout = read(layout_path)
home = read(home_path)
gradle = read(gradle_path)
checks = {
    "home is initial root": 'mutableStateOf("home")' in vm,
    "route history exists": "screenHistory.add(screenState.value)" in vm and "screenHistory.removeAt(screenHistory.lastIndex)" in vm,
    "system back uses shared stack": 'BackHandler(enabled = vm.screen != "home") { vm.navigateBack() }' in main,
    "all top-level back callbacks pop": 'vm.screen = "layout"' not in main and 'vm.screen = "home"' not in main,
    "My page back uses stack": "vm.navigateBack()" in my and 'vm.screen = "layout"' not in my,
    "logo returns home": 'contentDescription = "返回主页"' in layout and 'clickable { vm.screen = "home" }' in layout,
    "only edit remains in 文案页 top bar": "ThemeChip(if (vm.editing)" in layout and "醒图文章编辑器" not in layout and "秀米式文章排版" not in layout,
    "home tools have no tile backgrounds": old_tool not in home and "Color(0xFF252D20)" not in home,
    "debug R8 enabled": "isMinifyEnabled = true" in gradle and "isShrinkResources = true" in gradle,
    "route-aware system bar contrast": "darkSystemBarSurface" in main and "isAppearanceLightNavigationBars" in main,
}
failed = [name for name, ok in checks.items() if not ok]
if failed:
    raise SystemExit("Global navigation/status bar/R8 acceptance checks failed: " + "; ".join(failed))
print("Verified: home-root navigation stack, unified system back, My-page nested back, logo home shortcut, simplified 文案页 toolbar, plain home tool icons, route-aware system/navigation bar contrast, and Debug R8/resource shrinking.")
