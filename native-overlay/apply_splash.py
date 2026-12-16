#!/usr/bin/env python3
from pathlib import Path
import shutil
import cairosvg
import xml.etree.ElementTree as ET
from PIL import Image

root = Path(".")
java = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
overlay = root / "native-overlay/app/src/main/java/com/shiwanju/app"
project = root / "source/ShiWanJu-Android/app"
res = project / "src/main/res"
drawable = res / "drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)

# Generate a small transparent mark for the native window and Android 12 splash.
logo_source = drawable / "app_logo.png"
if not logo_source.is_file():
    raise SystemExit("Missing generated app logo for splash screen: " + str(logo_source))
splash_logo = drawable / "splash_logo.png"
with Image.open(logo_source) as image:
    image.convert("RGBA").resize((256, 256), Image.Resampling.LANCZOS).save(splash_logo, optimize=True)

values = res / "values"
values.mkdir(parents=True, exist_ok=True)
(values / "splash_window_colors.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<resources><color name="splash_window_background">#01CC7A</color></resources>\n',
    encoding="utf-8"
)

# Pre-Android-12 fallback: draw the mark in the window background itself.
drawable_xml = res / "drawable"
drawable_xml.mkdir(parents=True, exist_ok=True)
(drawable_xml / "splash_window_layer.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <item android:drawable="@color/splash_window_background" />\n'
    '    <item android:width="112dp" android:height="112dp" android:gravity="center">\n'
    '        <bitmap android:src="@drawable/splash_logo" android:gravity="fill" />\n'
    '    </item>\n'
    '</layer-list>\n',
    encoding="utf-8"
)

manifest = project / "src/main/AndroidManifest.xml"
if not manifest.is_file():
    raise SystemExit("AndroidManifest.xml is missing")
tree = ET.parse(manifest)
app = tree.getroot().find("application")
android_ns = "{http://schemas.android.com/apk/res/android}"
theme_ref = app.get(android_ns + "theme", "") if app is not None else ""
theme_name = theme_ref.rsplit("/", 1)[-1]
if not theme_name:
    raise SystemExit("Application theme is missing from AndroidManifest.xml")

# Keep API 21+ theme attributes free of API-31-only splash properties.
for folder in res.glob("values*"):
    if folder.name == "values-v31":
        continue
    for theme_file in (folder / "styles.xml", folder / "themes.xml"):
        if not theme_file.is_file():
            continue
        theme_tree = ET.parse(theme_file)
        changed = False
        for style in theme_tree.getroot().findall("style"):
            if style.get("name") != theme_name:
                continue
            for item in list(style.findall("item")):
                if item.get("name", "").startswith("android:windowSplashScreen"):
                    style.remove(item)
                    changed = True
            item = next((node for node in style.findall("item")
                         if node.get("name") == "android:windowBackground"), None)
            if item is None:
                item = ET.SubElement(style, "item", {"name": "android:windowBackground"})
            item.text = "@drawable/splash_window_layer"
            changed = True
        if changed:
            theme_tree.write(theme_file, encoding="utf-8", xml_declaration=True)

# Android 12+: the system-owned splash screen displays the mark before the
# Activity's first Compose frame, even if ViewModel initialization takes time.
v31 = res / "values-v31"
v31.mkdir(parents=True, exist_ok=True)
(v31 / "themes.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<resources>\n'
    '    <style name="' + theme_name + '" parent="android:Theme.Material.NoActionBar">\n'
    '        <item name="android:windowBackground">@drawable/splash_window_layer</item>\n'
    '        <item name="android:windowSplashScreenBackground">@color/splash_window_background</item>\n'
    '        <item name="android:windowSplashScreenAnimatedIcon">@drawable/splash_logo</item>\n'
    '        <item name="android:statusBarColor">@android:color/black</item>\n'
    '        <item name="android:navigationBarColor">@android:color/black</item>\n'
    '    </style>\n'
    '</resources>\n',
    encoding="utf-8"
)

svg = root / "native-overlay/app/src/main/res/drawable-nodpi/logo2.svg"
if not svg.is_file():
    raise SystemExit("Missing Logo 2 vector asset: " + str(svg))
cairosvg.svg2png(url=str(svg), write_to=str(drawable / "logo2.png"),
                 output_width=2200, output_height=792)
shutil.copy2(overlay / "ui/IconSplashScreen.kt", java / "ui/IconSplashScreen.kt")

main = java / "MainActivity.kt"
source = main.read_text(encoding="utf-8")
marker = "// SPLASH_VIEWMODEL_DEFERRED"
if marker not in source:
    start = source.index("        val splashWindowColor = when (vm.iconStyle)")
    end = source.index("\n        }\n    }\n}", start) + len("\n        }")
    replacement = """        // SPLASH_VIEWMODEL_DEFERRED
        // Read the tiny appearance preference only. Do not touch the delegated
        // AppViewModel until after the splash has been drawn for at least 1.55s.
        val splashStyle = getSharedPreferences("shiwanju", MODE_PRIVATE)
            .getString("icon_style", "original") ?: "original"
        val splashWindowColor = when (splashStyle) {
            "cowboy" -> android.graphics.Color.rgb(23, 59, 88)
            "code" -> android.graphics.Color.rgb(6, 20, 14)
            "line" -> android.graphics.Color.rgb(248, 247, 241)
            "plush" -> android.graphics.Color.rgb(199, 125, 145)
            "sky" -> android.graphics.Color.rgb(121, 199, 239)
            "space" -> android.graphics.Color.rgb(5, 8, 18)
            "graffiti" -> android.graphics.Color.rgb(220, 238, 255)
            "playful" -> android.graphics.Color.rgb(255, 217, 93)
            "8bit" -> android.graphics.Color.rgb(119, 113, 141)
            "sketch" -> android.graphics.Color.rgb(18, 59, 45)
            "classic" -> android.graphics.Color.rgb(23, 105, 194)
            else -> android.graphics.Color.rgb(1, 204, 122)
        }
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(splashWindowColor))
        setContent {
            val showSplash = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(true)
            }
            if (showSplash.value) {
                ShiWanJuTheme {
                    com.shiwanju.app.ui.IconSplashScreen(splashStyle) {
                        showSplash.value = false
                    }
                }
            } else {
                // This is the first access to the delegated ViewModel. If local
                // data migration is slow, the already-drawn logo remains visible.
                val vm = this@MainActivity.vm
                ShiWanJuTheme(dark = vm.screen == "layout") {
                    SideEffect {
                        window.statusBarColor = android.graphics.Color.TRANSPARENT
                        window.navigationBarColor = android.graphics.Color.TRANSPARENT
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            window.isStatusBarContrastEnforced = false
                            window.isNavigationBarContrastEnforced = false
                        }
                        window.decorView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                    if (vm.screen == "conversion" || vm.screen.startsWith("conversion:")) {
                        com.shiwanju.app.ui.PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)
                    }
                    BackHandler(enabled = vm.canGoBackScreen) { vm.goBackScreen() }
                    LaunchedEffect(vm.message) {
                        vm.message?.let {
                            Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                            vm.message = null
                        }
                    }
                    when {
                        vm.screen == "readest_library" -> ReadestLibraryPage(onBack = { vm.goBackScreen() })
                        vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        vm.screen == "quote_cards" -> QuoteCardsPage(vm) { vm.goBackScreen() }
                        vm.screen == "conversion" -> ConversionHubScreen(
                            onOpenTool = { vm.navigateScreen("conversion:" + it) },
                            onBack = { vm.goBackScreen() }
                        )
                        vm.screen.startsWith("conversion:") -> ConversionTaskScreen(
                            taskId = vm.screen.substringAfter("conversion:"),
                            onBack = { vm.goBackScreen() }
                        )
                        vm.screen == "xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { vm.goBackScreen() }
                        vm.screen == "layout" -> LayoutScreen(vm)
                        vm.screen == "my" -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        vm.screen.startsWith("my:") -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                        else -> HomeHubScreen(vm) { vm.navigateScreen(it) }
                    }
                }
            }
        }"""
    source = source[:start] + replacement + source[end:]
    main.write_text(source, encoding="utf-8")
else:
    print("MainActivity splash/ViewModel ordering already patched.")

# Fail early if the generated source regresses to touching vm before setContent.
final_source = main.read_text(encoding="utf-8")
set_content = final_source.index("        setContent {")
marker_pos = final_source.index(marker)
if marker_pos > set_content or "when (vm.iconStyle)" in final_source[:set_content]:
    raise SystemExit("Splash still accesses AppViewModel before Compose content")
if "IconSplashScreen(splashStyle)" not in final_source:
    raise SystemExit("Compose splash screen call is missing")
if not (drawable_xml / "splash_window_layer.xml").is_file():
    raise SystemExit("Native splash background layer was not generated")
print("Splash logo is available before Compose; AppViewModel is deferred until the splash completes.")
