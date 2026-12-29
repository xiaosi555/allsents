from pathlib import Path
import re
import shutil

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
VM = ROOT / "ui/AppViewModel.kt"
MAIN = ROOT / "MainActivity.kt"
MY = ROOT / "ui/MyScreens.kt"
LAYOUT = ROOT / "ui/LayoutScreen.kt"
V4 = ROOT / "ui/XingtuEditorScreenV4.kt"
ARTICLE = ROOT / "ui/ArticleEditorScreen.kt"
XIUMI = ROOT / "ui/XiumiArticleLayoutScreen.kt"
CONVERSION = ROOT / "ui/ConversionHubScreen.kt"
CONVERSION_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ConversionHubScreen.kt")
CONVERSION_ENGINE = ROOT / "ui/ConversionEngine.kt"
CONVERSION_ENGINE_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ConversionEngine.kt")
QUOTE_PAGE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/QuoteCardsPage.kt")
QUOTE_SHARE_PAGE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/QuoteSharePage.kt")
QUOTE_SHARE_THEMES = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/QuoteShareOriginalThemes.kt")
GRADLE = Path("source/ShiWanJu-Android/app/build.gradle.kts")
HOME = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt")
IMAGE_EDIT_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuImageEditScreen.kt")
RECORD_PAGES_SOURCE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/RecordLibraryPages.kt")
OFFICIAL_PAGE = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/OfficialAccountPage.kt")
for p in (VM, MAIN, MY, LAYOUT, V4, ARTICLE, XIUMI, HOME, OFFICIAL_PAGE, CONVERSION_SOURCE, CONVERSION_ENGINE_SOURCE, QUOTE_PAGE, QUOTE_SHARE_PAGE, QUOTE_SHARE_THEMES, GRADLE, IMAGE_EDIT_SOURCE, RECORD_PAGES_SOURCE):
    if not p.is_file():
        raise SystemExit(f"Required home/navigation source missing: {p}")

# Install a genuinely separate default home. Keep the existing MyScreen and LayoutScreen intact.
shutil.copy2(HOME, ROOT / "ui/HomeHubScreen.kt")
shutil.copy2(IMAGE_EDIT_SOURCE, ROOT / "ui/XingtuImageEditScreen.kt")
shutil.copy2(RECORD_PAGES_SOURCE, ROOT / "ui/RecordLibraryPages.kt")
shutil.copy2(OFFICIAL_PAGE, ROOT / "ui/OfficialAccountPage.kt")
shutil.copy2(QUOTE_PAGE, ROOT / "ui/QuoteCardsPage.kt")
shutil.copy2(QUOTE_SHARE_PAGE, ROOT / "ui/QuoteSharePage.kt")
shutil.copy2(QUOTE_SHARE_THEMES, ROOT / "ui/QuoteShareOriginalThemes.kt")
shutil.copy2(CONVERSION_SOURCE, CONVERSION)
shutil.copy2(CONVERSION_ENGINE_SOURCE, CONVERSION_ENGINE)
# PDFBox Android provides real PDF text extraction and page rendering for local conversion.
gradle = GRADLE.read_text(encoding="utf-8")
pdfbox_dependency = 'implementation("com.tom-roush:pdfbox-android:2.0.27.0")'
if pdfbox_dependency not in gradle:
    if "dependencies {" not in gradle:
        raise SystemExit("Gradle dependencies block missing; cannot install PDF conversion engine")
    gradle = gradle.replace("dependencies {", "dependencies {\n    " + pdfbox_dependency, 1)
    GRADLE.write_text(gradle, encoding="utf-8")

# PDFBox's JPX/JPEG-2000 codec is optional. Keep it out of the APK and tell R8
# to ignore those optional references; ordinary PDF text/image operations remain.
PROGUARD = GRADLE.parent / "proguard-rules.pro"
proguard = PROGUARD.read_text(encoding="utf-8") if PROGUARD.is_file() else ""
optional_jpx_rule = "-dontwarn com.gemalto.jp2.**"
if optional_jpx_rule not in proguard:
    proguard = proguard.rstrip() + ("\n" if proguard.strip() else "") + optional_jpx_rule + "\n"
    PROGUARD.write_text(proguard, encoding="utf-8")

# Bundle default carousel artwork locally so the top slideshow works without network access.
RESOURCE_SOURCE = Path("native-overlay/app/src/main/res/drawable")
RESOURCE_TARGET = Path("source/ShiWanJu-Android/app/src/main/res/drawable")
for name in ("home_banner_1.xml", "home_banner_2.xml", "home_banner_3.xml"):
    source_asset = RESOURCE_SOURCE / name
    if not source_asset.is_file():
        raise SystemExit(f"Missing bundled homepage artwork: {source_asset}")
    shutil.copy2(source_asset, RESOURCE_TARGET / name)
vm = VM.read_text(encoding="utf-8")
if "mutableStateListOf" not in vm:
    anchor = "import androidx.compose.runtime.mutableStateOf\n"
    if anchor not in vm:
        raise SystemExit("AppViewModel state import anchor not found")
    vm = vm.replace(anchor, anchor + "import androidx.compose.runtime.mutableStateListOf\n", 1)
vm = vm.replace('var screen by mutableStateOf("layout")          // layout / my', 'var screen by mutableStateOf("home")            // home / layout / my / editor routes', 1)
if 'private val screenHistory = mutableStateListOf("home")' not in vm:
    # The home page is the initial route; the former layout page remains a separate destination.
    anchor = '    var screen by mutableStateOf("home")            // home / layout / my / editor routes\n'
    if anchor not in vm:
        raise SystemExit("AppViewModel screen state anchor not found")
    vm = vm.replace(anchor, anchor + '''    private val screenHistory = mutableStateListOf("home")
    // Restores the home copy-layout carousel after returning from a destination.
    var homeLayoutScrollIndex by mutableStateOf(0)
    var homeLayoutScrollOffset by mutableStateOf(0)
    // One stack for every navigation level: pages, editors and nested feature destinations.
    val canGoBackLevel: Boolean get() = screenHistory.size > 1
    val canGoBackScreen: Boolean get() = canGoBackLevel
    val previousScreen: String get() = screenHistory.getOrNull(screenHistory.lastIndex - 1).orEmpty()

    fun navigateLevel(destination: String) {
        if (destination.isBlank() || destination == screen) return
        // Re-entering an existing ancestor returns to it instead of creating a duplicate level.
        val ancestorIndex = screenHistory.indexOfLast { it == destination }
        if (ancestorIndex >= 0) {
            while (screenHistory.lastIndex > ancestorIndex) {
                screenHistory.removeAt(screenHistory.lastIndex)
            }
        } else {
            screenHistory.add(destination)
        }
        screen = destination
    }

    fun navigateScreen(destination: String) = navigateLevel(destination)

    fun goBackLevel(): Boolean {
        if (screenHistory.size <= 1) return false
        screenHistory.removeAt(screenHistory.lastIndex)
        screen = screenHistory.last()
        return true
    }

    fun goBackScreen(): Boolean = goBackLevel()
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
if "import com.shiwanju.app.ui.XingtuImageEditScreen" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("MainActivity HomeHubScreen import anchor not found")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.XingtuImageEditScreen\n", 1)
if "import com.shiwanju.app.ui.QuoteCardsPage" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("MainActivity HomeHubScreen import anchor not found")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.QuoteCardsPage\n", 1)
if "import com.shiwanju.app.ui.ConversionHubScreen" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("MainActivity HomeHubScreen import anchor not found")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ConversionHubScreen\n", 1)
if "import com.shiwanju.app.ui.RecordLibraryHome" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\\n"
    if anchor not in main:
        raise SystemExit("MainActivity HomeHubScreen import anchor not found")
    main = main.replace(anchor, anchor + """import com.shiwanju.app.ui.TextRecordHomeScreen
import com.shiwanju.app.ui.ArticleRecordHomeScreen
import com.shiwanju.app.ui.ImageRecordHomeScreen
import com.shiwanju.app.ui.RecordLibraryStore
""", 1)
if "import com.shiwanju.app.ui.ConversionTaskScreen" not in main:
    anchor = "import com.shiwanju.app.ui.ConversionHubScreen\n"
    if anchor not in main:
        raise SystemExit("MainActivity ConversionHubScreen import anchor not found")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.ConversionTaskScreen\n", 1)
if 'if (vm.screen == "home") true else !AppColors.IsDark' not in main:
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
new_routes = '''                    BackHandler(enabled = vm.canGoBackLevel) {
                        if (vm.screen == "layout") RecordLibraryStore.captureTextRecord(this@MainActivity, vm.ui.copyLines)
                        vm.goBackLevel()
                    }
                    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show(); vm.message = null } }
                    when {
                        vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        vm.screen == "quote_cards" -> QuoteCardsPage(vm) { vm.goBackLevel() }
                        vm.screen == "conversion" -> ConversionHubScreen(
                            onOpenTool = { vm.navigateScreen("conversion:" + it) },
                            onBack = { vm.goBackLevel() }
                        )
                        vm.screen.startsWith("conversion:") -> ConversionTaskScreen(
                            taskId = vm.screen.substringAfter("conversion:"),
                            onBack = { vm.goBackScreen() }
                        )
                        vm.screen.startsWith("image_record_home") -> {
                            val recordTool = vm.screen.substringAfter(":", "crop")
                            ImageRecordHomeScreen(
                                tool = recordTool,
                                onBack = { vm.goBackLevel() },
                                onAdd = { vm.navigateScreen("xingtu_image_editor:" + recordTool) },
                                onOpen = { entry -> vm.navigateScreen("xingtu_image_editor:crop:" + entry.payload) }
                            )
                        }
                        vm.screen == "copy_record_home" -> TextRecordHomeScreen(
                            vm,
                            onBack = { vm.goBackLevel() },
                            onAdd = { RecordLibraryStore.beginTextRecord(this@MainActivity, vm.ui.copyLines); vm.navigateScreen("layout") }
                        )
                        vm.screen == "article_record_home" -> ArticleRecordHomeScreen(
                            vm,
                            onBack = { vm.goBackLevel() },
                            onAdd = { RecordLibraryStore.beginCanvasRecord(this@MainActivity); vm.navigateScreen("xingtu_article_editor_v4") },
                            onOpen = { entry -> RecordLibraryStore.openCanvasRecord(this@MainActivity, entry); vm.navigateScreen("xingtu_article_editor_v4") }
                        )
                        vm.screen.startsWith("xingtu_image_editor:") -> {
                            val imageEditRoute = vm.screen.split(":")
                            XingtuImageEditScreen(vm, imageEditRoute.getOrNull(1) ?: "crop", imageEditRoute.getOrNull(2).orEmpty(), returnToArticleDock = vm.previousScreen == "xingtu_article_editor_v4") { vm.goBackLevel() }
                        }
                        vm.screen == "xiumi_article_layout" -> XiumiArticleLayoutScreen(vm) { vm.goBackLevel() }
                        vm.screen == "xingtu_article_editor" -> ArticleEditorScreen(vm) { vm.goBackLevel() }
                        vm.screen == "xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { RecordLibraryStore.captureCanvasRecord(this@MainActivity, "article"); vm.goBackLevel() }
                        vm.screen == "layout" -> LayoutScreen(vm)
                        vm.screen == "my" -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        vm.screen.startsWith("my:") -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        else -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                    }
'''
if old_routes in main:
    main = main.replace(old_routes, new_routes, 1)
elif 'HomeHubScreen(vm) { vm.navigateScreen(it) }' not in main:
    raise SystemExit("MainActivity screen dispatcher anchor not found")
if "HomeHubScreen(vm) { vm.navigateScreen(it) }" not in main or "vm.goBackScreen()" not in main:
    raise SystemExit("MainActivity root navigation/back-stack installation failed")
if 'vm.screen.startsWith("xingtu_image_editor:")' not in main:
    raise SystemExit("MainActivity standalone image editor route installation failed")
MAIN.write_text(main, encoding="utf-8")

# MyScreen stays visually unchanged; nested destinations now pop in entry order.
my = MY.read_text(encoding="utf-8")
my = my.replace('fun MyScreen(vm: AppViewModel) {', 'fun MyScreen(vm: AppViewModel, initialRoute: String = "home", onChildRouteChanged: (Boolean) -> Unit = {}) {', 1)
# Normalize the nested MyScreen route/back stack against the generated source.
my, route_decl_count = re.subn(
    r'var route by remember\s*\{\s*mutableStateOf\("home"\)\s*\}',
    'val routeStack = remember(initialRoute) { mutableStateListOf(initialRoute) }\n    val route = routeStack.last()\n    fun pushRoute(destination: String) { if (destination != route) { routeStack.add(destination); onChildRouteChanged(true) } }\n    fun popRoute() { if (routeStack.size > 1) { routeStack.removeAt(routeStack.lastIndex); onChildRouteChanged(routeStack.last() != "home") } else { onChildRouteChanged(false); vm.goBackScreen() } }',
    my, count=1,
)
if route_decl_count == 1:
    my = re.sub(
        r'BackHandler\s*\{\s*if\s*\(route\s*==\s*"home"\)\s*\{\s*vm\.screen\s*=\s*"layout"\s*\}\s*else\s*route\s*=\s*"home"\s*\}',
        'BackHandler { popRoute() }', my, count=1,
    )
my = my.replace('if (route == "official") { OfficialAccountPage { route = "home" } }',
                'if (route == "official") { OfficialAccountPage { popRoute() } }')
my = my.replace('IconButton(onClick = { if (route == "home") { vm.screen = "layout" } else route = "home" })',
                'IconButton(onClick = { popRoute() })')
# The My page is now hosted inside the shared homepage shell with its persistent
# bottom TabBar, so do not show a redundant top-left Back button on its root page.
my = my.replace(
    'IconButton(onClick = { popRoute() })',
    'if (route != "home") IconButton(onClick = { popRoute() })',
    1,
)
if 'if (route != "home") IconButton(onClick = { popRoute() })' not in my:
    raise SystemExit("MyScreen root back-button visibility patch failed")

my = my.replace('"official" -> OfficialAccountPage { route = "home" }',
                '"official" -> OfficialAccountPage { popRoute() }')
my = my.replace('else -> HomePage(vm) { route = it }',
                'else -> HomePage(vm) { pushRoute(it) }')
if 'var route by remember' in my or 'vm.screen = "layout"' in my:
    raise SystemExit("Legacy MyScreen single-route back logic remains")
MY.write_text(my, encoding="utf-8")

# Remove only the My root page heading. Child-page headers remain untouched.
# Locate the container holding Text(title) and omit that complete container
# on route=home, which also removes its vertical spacing.
my = MY.read_text(encoding="utf-8")
if "Text(title" in my and 'if (route != "home") {' not in my:
    title_pos = my.find("Text(title")
    candidates = list(re.finditer(r'(?m)^[ \t]*(?:Row|Column|Box)\s*\(', my[:title_pos]))
    if not candidates:
        raise SystemExit("My root title container not found; refusing to alter an unknown layout")
    container_start = candidates[-1].start()
    brace_open = my.find("{", candidates[-1].end(), title_pos + 1)
    if brace_open < 0:
        raise SystemExit("My root title container body not found")
    depth = 0
    container_end = -1
    for pos in range(brace_open, len(my)):
        if my[pos] == "{":
            depth += 1
        elif my[pos] == "}":
            depth -= 1
            if depth == 0:
                container_end = pos + 1
                break
    if container_end < 0:
        raise SystemExit("My root title container is unbalanced")
    line_start = my.rfind("\n", 0, container_start) + 1
    indent = my[line_start:container_start]
    block = my[container_start:container_end]
    # Preserve the real title binding for child routes; hide the entire root header.
    block = block.replace('Text(if (route == "home" || route == "profile") "个人信息" else title,', 'Text(title,')
    if 'Text(title,' not in block:
        raise SystemExit("My child title binding not found")
    guarded = indent + 'if (route != "home") {\n' + block + '\n' + indent + '}'
    my = my[:line_start] + guarded + my[container_end:]
    if 'if (route != "home") {' not in my:
        raise SystemExit("My root title route guard verification failed")
    MY.write_text(my, encoding="utf-8")
elif "Text(title" not in my:
    raise SystemExit("MyScreen title binding not found; refusing to remove an unrelated element")

# Keep the existing LayoutScreen UI. Add hierarchical back for its edit overlay:
# close the topmost floating window first, then the remaining window, then edit mode.
layout = LAYOUT.read_text(encoding="utf-8")
if "import androidx.compose.ui.platform.LocalContext" not in layout:
    layout = layout.replace("package com.shiwanju.app.ui\\n", "package com.shiwanju.app.ui\\nimport androidx.compose.ui.platform.LocalContext\\n", 1)
if "val recordContext = LocalContext.current" not in layout:
    layout = layout.replace("fun LayoutScreen(vm: AppViewModel) {", "fun LayoutScreen(vm: AppViewModel) {\\n    val recordContext = LocalContext.current", 1)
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
layout = layout.replace('''Image(painter = painterResource(R.drawable.app_logo), contentDescription = "拾万句", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp))''', '''Image(painter = painterResource(R.drawable.app_logo), contentDescription = "首页", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp).clickable { RecordLibraryStore.captureTextRecord(recordContext, vm.ui.copyLines); vm.goBackLevel() })''', 1)
layout = layout.replace('onClick = { vm.screen = "xingtu_article_editor" }', 'onClick = { vm.navigateScreen("xingtu_article_editor") }', 1)
layout = layout.replace('onClick = { vm.screen = "xiumi_article_layout" }', 'onClick = { vm.navigateScreen("xiumi_article_layout") }', 1)
layout = layout.replace('onClick = { vm.screen = "xingtu_article_editor_v4" }', 'onClick = { vm.navigateScreen("xingtu_article_editor_v4") }', 1)
layout = layout.replace('if (k == "my") vm.screen = "my" else vm.switchTab(k)', 'if (k == "my") vm.navigateScreen("my") else vm.switchTab(k)', 1)
LAYOUT.write_text(layout, encoding="utf-8")

# Make each editor's visible Back button use the same hierarchy as Android system Back.
v4 = V4.read_text(encoding="utf-8")
old_v4_back = '''    BackHandler(enabled = cropActive) { cropActive = false }
    BackHandler(enabled = adjustActive) {
        val original = File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile)
        val url = "https://xingtu.local/assets/" + original.name
        webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(original.name) + ",true)", null)
        adjustActive = false
    }

    BackHandler(enabled = true) {
        when {
            textEditing -> { textEditing = false; webView?.evaluateJavascript("xingtuEndTextEdit()", null) }
            panelVisible -> panelVisible = false
            selected != XingtuV4Selection.NONE -> selected = XingtuV4Selection.NONE
            else -> onBack()
        }
    }
'''
new_v4_back = '''    fun handleEditorBack() {
        when {
            cropActive -> cropActive = false
            adjustActive -> {
                val original = File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile)
                val url = "https://xingtu.local/assets/" + original.name
                webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(original.name) + ",true)", null)
                adjustActive = false
            }
            textEditing -> { textEditing = false; webView?.evaluateJavascript("xingtuEndTextEdit()", null) }
            panelVisible && selected == XingtuV4Selection.DECORATION && decorationTabHistory.isNotEmpty() -> {
                panelTab = decorationTabHistory.removeAt(decorationTabHistory.lastIndex)
            }
            panelVisible -> panelVisible = false
            selected != XingtuV4Selection.NONE -> selected = XingtuV4Selection.NONE
            else -> onBack()
        }
    }
    BackHandler(enabled = true) { handleEditorBack() }
'''
if old_v4_back in v4:
    v4 = v4.replace(old_v4_back, new_v4_back, 1)
elif "fun handleEditorBack()" not in v4:
    raise SystemExit("Xingtu 4.0 back-handler anchor missing")
v4 = v4.replace('TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 5.dp))', 'TextButton(onClick = { handleEditorBack() }, contentPadding = PaddingValues(horizontal = 5.dp))', 1)
v4 = v4.replace('UnifiedBackButton(onClick = onBack, tint = XingtuV4FixedDark.dim)', 'UnifiedBackButton(onClick = { handleEditorBack() }, tint = XingtuV4FixedDark.dim)', 1)
V4.write_text(v4, encoding="utf-8")

article = ARTICLE.read_text(encoding="utf-8")
old_article_back = '''    BackHandler {
        when {
            showArticleList -> showArticleList = false
            previewMode -> {
                previewMode = false
                editor?.evaluateJavascript("setEditable(true);setPreviewInfo('','','','');", null)
            }
            else -> saveDocument(onComplete = onBack)
        }
    }
'''
new_article_back = '''    fun handleArticleBack() {
        when {
            showArticleList -> showArticleList = false
            previewMode -> {
                previewMode = false
                editor?.evaluateJavascript("setEditable(true);setPreviewInfo('','','','');", null)
            }
            else -> saveDocument(onComplete = onBack)
        }
    }
    BackHandler { handleArticleBack() }
'''
if old_article_back in article:
    article = article.replace(old_article_back, new_article_back, 1)
elif "fun handleArticleBack()" not in article:
    raise SystemExit("Article editor back-handler anchor missing")
article = article.replace('IconButton(onClick = { saveDocument(onComplete = onBack) })', 'IconButton(onClick = { handleArticleBack() })', 1)
ARTICLE.write_text(article, encoding="utf-8")

xiumi = XIUMI.read_text(encoding="utf-8")
old_xiumi_back = ' BackHandler { if(dirty) save(); onBack() }'
new_xiumi_back = ''' fun handleXiumiBack() {
  if(preview) preview=false else { if(dirty) save(); onBack() }
 }
 BackHandler { handleXiumiBack() }'''
if old_xiumi_back in xiumi:
    xiumi = xiumi.replace(old_xiumi_back, new_xiumi_back, 1)
elif "fun handleXiumiBack()" not in xiumi:
    raise SystemExit("Xiumi editor back-handler anchor missing")
xiumi = xiumi.replace('IconButton(onClick={if(dirty) save();onBack()})', 'IconButton(onClick={handleXiumiBack()})', 1)
XIUMI.write_text(xiumi, encoding="utf-8")

# Add the GIF decoder; otherwise Coil would only display each animation's first frame.
gradle = GRADLE.read_text(encoding="utf-8")
gif_dependency = 'implementation("io.coil-kt:coil-gif:2.7.0")'
if gif_dependency not in gradle:
    anchor = 'implementation("io.coil-kt:coil-compose:2.7.0")'
    if anchor not in gradle:
        raise SystemExit("Coil Compose dependency anchor missing")
    gradle = gradle.replace(anchor, anchor + "\n    " + gif_dependency, 1)
    GRADLE.write_text(gradle, encoding="utf-8")

# The APK does not ship the Android Studio preview/inspection runtime.
gradle = gradle.replace('    debugImplementation("androidx.compose.ui:ui-tooling")\n', '')
# The debug signing key is retained, but the delivered APK must not be debuggable:
# R8 disables all optimization for debuggable variants even when minify is enabled.
if "isDebuggable = false" not in gradle:
    debug_anchor = '        debug {\n            isMinifyEnabled = true'
    if debug_anchor not in gradle:
        raise SystemExit("Debug build type anchor missing; refusing to ship an unshrunk APK")
    gradle = gradle.replace(debug_anchor, '        debug {\n            isDebuggable = false\n            isMinifyEnabled = true', 1)
    GRADLE.write_text(gradle, encoding="utf-8")
print("R8 shrinking enabled for distribution APK; debug signing retained.")


for path in (MAIN, MY, LAYOUT):
    source = path.read_text(encoding="utf-8")
    if re.search(r'vm\.screen\s*(?<!=)=(?!=)', source):
        raise SystemExit(f"Direct root-screen assignment remains in {path}")
print("Installed separate default home, root navigation stack, nested MyScreen stack, and hierarchical editor back.")
