from pathlib import Path
import re
import shutil

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
VM = ROOT / "ui/AppViewModel.kt"
MAIN = ROOT / "MainActivity.kt"
MY = ROOT / "ui/MyScreens.kt"
LAYOUT = ROOT / "ui/LayoutScreen.kt"
GRADLE = Path("source/ShiWanJu-Android/app/build.gradle.kts")
HOME = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt")
for p in (VM, MAIN, MY, LAYOUT, HOME, GRADLE):
    if not p.is_file():
        raise SystemExit(f"Required home/navigation source missing: {p}")

# Install a genuinely separate default home. Keep the existing MyScreen and LayoutScreen intact.
shutil.copy2(HOME, ROOT / "ui/HomeHubScreen.kt")
vm = VM.read_text(encoding="utf-8")
if "mutableStateListOf" not in vm:
    anchor = "import androidx.compose.runtime.mutableStateOf\n"
    if anchor not in vm:
        raise SystemExit("AppViewModel state import anchor not found")
    vm = vm.replace(anchor, anchor + "import androidx.compose.runtime.mutableStateListOf\n", 1)
vm = vm.replace('var screen by mutableStateOf("layout")          // layout / my', 'var screen by mutableStateOf("home")            // home / layout / my / editor routes', 1)
if 'private val screenHistory = mutableStateListOf("home")' not in vm:
    anchor = '    var screen by mutableStateOf("home")            // home / layout / my / editor routes\n'
    if anchor not in vm:
        raise SystemExit("AppViewModel screen state anchor not found")
    vm = vm.replace(anchor, anchor + '''    private val screenHistory = mutableStateListOf("home")
    val canGoBackScreen: Boolean get() = screenHistory.size > 1

    fun navigateScreen(destination: String) {
        if (destination.isBlank() || destination == screen) return
        screenHistory.add(destination)
        screen = destination
    }

    fun goBackScreen(): Boolean {
        if (screenHistory.size <= 1) return false
        screenHistory.removeAt(screenHistory.lastIndex)
        screen = screenHistory.last()
        return true
    }
''', 1)
VM.write_text(vm, encoding="utf-8")

# Root navigation stack. Child editors keep priority for their own panels, selections and keyboard.
main = MAIN.read_text(encoding="utf-8")
if "import androidx.activity.compose.BackHandler" not in main:
    anchor = "import androidx.activity.compose.setContent\n"
    if anchor not in main:
        raise SystemExit("MainActivity setContent import anchor not found")
    main = main.replace(anchor, anchor + "import androidx.activity.compose.BackHandler\n", 1)
if "import com.shiwanju.app.ui.HomeHubScreen" not in main:
    anchor = "import com.shiwanju.app.ui.MyScreen\n"
    if anchor not in main:
        raise SystemExit("MainActivity MyScreen import anchor not found")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.HomeHubScreen\n", 1)
if 'if (vm.screen == "home") false else !AppColors.IsDark' not in main:
    main = main.replace('!AppColors.IsDark\n', 'if (vm.screen == "home") false else !AppColors.IsDark\n', 1)
old_routes = '''                    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show(); vm.message = null } }
                    when (vm.screen) {
                        "xiumi_article_layout" -> XiumiArticleLayoutScreen(vm) { vm.screen = "layout" }
                        "xingtu_article_editor" -> ArticleEditorScreen(vm) { vm.screen = "layout" }
                        "xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { vm.screen = "layout" }
                        "layout" -> LayoutScreen(vm)
                        else -> MyScreen(vm)
                    }
'''
new_routes = '''                    BackHandler(enabled = vm.canGoBackScreen) { vm.goBackScreen() }
                    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show(); vm.message = null } }
                    when {
                        vm.screen == "home" -> HomeHubScreen { vm.navigateScreen(it) }
                        vm.screen == "xiumi_article_layout" -> XiumiArticleLayoutScreen(vm) { vm.goBackScreen() }
                        vm.screen == "xingtu_article_editor" -> ArticleEditorScreen(vm) { vm.goBackScreen() }
                        vm.screen == "xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { vm.goBackScreen() }
                        vm.screen == "layout" -> LayoutScreen(vm)
                        vm.screen == "my" -> MyScreen(vm)
                        vm.screen.startsWith("my:") -> MyScreen(vm, vm.screen.substringAfter("my:"))
                        else -> HomeHubScreen { vm.navigateScreen(it) }
                    }
'''
if old_routes in main:
    main = main.replace(old_routes, new_routes, 1)
elif 'HomeHubScreen { vm.navigateScreen(it) }' not in main:
    raise SystemExit("MainActivity screen dispatcher anchor not found")
if "HomeHubScreen { vm.navigateScreen(it) }" not in main or "vm.goBackScreen()" not in main:
    raise SystemExit("MainActivity root navigation/back-stack installation failed")
MAIN.write_text(main, encoding="utf-8")

# MyScreen stays visually unchanged; nested destinations now pop in entry order.
my = MY.read_text(encoding="utf-8")
my = my.replace('fun MyScreen(vm: AppViewModel) {', 'fun MyScreen(vm: AppViewModel, initialRoute: String = "home") {', 1)
old_local = '''    var route by remember { mutableStateOf("home") }
    BackHandler { if (route == "home") { vm.screen = "layout" } else route = "home" }

    if (route == "official") { OfficialAccountPage { route = "home" } } else if (route == "history_articles") { HistoryArticlesPage { route = "home" } } else Column'''
new_local = '''    val routeStack = remember(initialRoute) { mutableStateListOf(initialRoute) }
    val route = routeStack.last()
    fun pushRoute(destination: String) { if (destination != route) routeStack.add(destination) }
    fun popRoute() { if (routeStack.size > 1) routeStack.removeAt(routeStack.lastIndex) else vm.goBackScreen() }
    BackHandler { popRoute() }

    if (route == "official") { OfficialAccountPage { popRoute() } } else if (route == "history_articles") { HistoryArticlesPage { popRoute() } } else Column'''
if old_local in my:
    my = my.replace(old_local, new_local, 1)
my = my.replace('''            IconButton(onClick = { if (route == "home") { vm.screen = "layout" } else route = "home" }) {''', '''            IconButton(onClick = { popRoute() }) {''', 1)
my = my.replace('''                "history_articles" -> HistoryArticlesPage { route = "home" }
                "official" -> OfficialAccountPage { route = "home" }
                else -> HomePage(vm) { route = it }''', '''                "history_articles" -> HistoryArticlesPage { popRoute() }
                "official" -> OfficialAccountPage { popRoute() }
                else -> HomePage(vm) { pushRoute(it) }''', 1)
if 'var route by remember' in my or 'vm.screen = "layout"' in my:
    raise SystemExit("Legacy MyScreen single-route back logic remains")
MY.write_text(my, encoding="utf-8")

# Keep the existing LayoutScreen UI. Add hierarchical back for its edit overlay:
# close the topmost floating window first, then the remaining window, then edit mode.
layout = LAYOUT.read_text(encoding="utf-8")
if "import androidx.activity.compose.BackHandler" not in layout:
    package_anchor = "package com.shiwanju.app.ui\n"
    if package_anchor not in layout:
        raise SystemExit("LayoutScreen package anchor missing")
    layout = layout.replace(package_anchor, package_anchor + "import androidx.activity.compose.BackHandler\n", 1)
edit_overlay_anchor = '    var front by remember { mutableStateOf("settings") }\n'
edit_overlay_back = '''    var front by remember { mutableStateOf("settings") }
    BackHandler(enabled = vm.editing) {
        when {
            front == "title" && vm.showTitle -> vm.showTitle = false
            front == "settings" && vm.showSettings -> vm.showSettings = false
            vm.showTitle -> vm.showTitle = false
            vm.showSettings -> vm.showSettings = false
            else -> vm.toggleEditing()
        }
    }
'''
if edit_overlay_anchor in layout:
    layout = layout.replace(edit_overlay_anchor, edit_overlay_back, 1)
elif "BackHandler(enabled = vm.editing)" not in layout:
    raise SystemExit("LayoutScreen EditOverlay back-handler anchor missing")
layout = layout.replace('''Image(painter = painterResource(R.drawable.app_logo), contentDescription = "拾万句", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp))''', '''Image(painter = painterResource(R.drawable.app_logo), contentDescription = "首页", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp).clickable { vm.navigateScreen("home") })''', 1)
layout = layout.replace('onClick = { vm.screen = "xingtu_article_editor" }', 'onClick = { vm.navigateScreen("xingtu_article_editor") }', 1)
layout = layout.replace('onClick = { vm.screen = "xiumi_article_layout" }', 'onClick = { vm.navigateScreen("xiumi_article_layout") }', 1)
layout = layout.replace('onClick = { vm.screen = "xingtu_article_editor_v4" }', 'onClick = { vm.navigateScreen("xingtu_article_editor_v4") }', 1)
layout = layout.replace('if (k == "my") vm.screen = "my" else vm.switchTab(k)', 'if (k == "my") vm.navigateScreen("my") else vm.switchTab(k)', 1)
LAYOUT.write_text(layout, encoding="utf-8")

# Add the GIF decoder; otherwise Coil would only display each animation's first frame.
gradle = GRADLE.read_text(encoding="utf-8")
gif_dependency = 'implementation("io.coil-kt:coil-gif:2.7.0")'
if gif_dependency not in gradle:
    anchor = 'implementation("io.coil-kt:coil-compose:2.7.0")'
    if anchor not in gradle:
        raise SystemExit("Coil Compose dependency anchor missing")
    gradle = gradle.replace(anchor, anchor + "\n    " + gif_dependency, 1)
    GRADLE.write_text(gradle, encoding="utf-8")

for path in (MAIN, MY, LAYOUT):
    source = path.read_text(encoding="utf-8")
    if re.search(r'vm\.screen\s*(?<!=)=(?!=)', source):
        raise SystemExit(f"Direct root-screen assignment remains in {path}")
print("Installed separate default home, root navigation stack, nested MyScreen stack, and hierarchical editor back.")
