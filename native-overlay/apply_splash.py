#!/usr/bin/env python3
from pathlib import Path
import shutil
import cairosvg
import xml.etree.ElementTree as ET

root = Path(".")
java = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
overlay = root / "native-overlay/app/src/main/java/com/shiwanju/app"
svg = root / "native-overlay/app/src/main/res/drawable-nodpi/logo2.svg"
if not svg.is_file():
    raise SystemExit("Missing Logo 2 vector asset: " + str(svg))
project = root / "source/ShiWanJu-Android/app"
res = project / "src/main/res"
drawable = res / "drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)

# Prevent the pre-Compose window from exposing the platform's black default.
values = res / "values"
values.mkdir(parents=True, exist_ok=True)
(values / "splash_window_colors.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<resources><color name="splash_window_background">#01CC7A</color></resources>\n',
    encoding="utf-8"
)

# Android 12+ displays the system splash before Compose can draw. Keep a real
# launcher mark there so a slow ViewModel/store initialization never leaves a
# blank primary-color screen. The layer-list is also the pre-Android-12 fallback.
logo_source = res / "drawable-nodpi" / "app_logo.png"
if not logo_source.is_file():
    raise SystemExit("Missing generated app logo for splash screen: " + str(logo_source))
from PIL import Image
splash_logo = drawable / "splash_logo.png"
with Image.open(logo_source) as image:
    image.convert("RGBA").resize((256, 256), Image.Resampling.LANCZOS).save(splash_logo, optimize=True)
(res / "drawable" / "splash_window_background.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\\n'
    '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\\n'
    '    <item android:drawable="@color/splash_window_background" />\\n'
    '    <item android:width="112dp" android:height="112dp" android:gravity="center">\\n'
    '        <bitmap android:src="@drawable/splash_logo" android:gravity="fill" />\\n'
    '    </item>\\n'
    '</layer-list>\\n',
    encoding="utf-8"
)
v31 = res / "values-v31"
v31.mkdir(parents=True, exist_ok=True)
(v31 / "themes.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\\n'
    '<resources>\\n'
    '    <style name="Theme.ShiWanJu" parent="android:Theme.Material.NoActionBar">\\n'
    '        <item name="android:windowBackground">@drawable/splash_window_background</item>\\n'
    '        <item name="android:windowSplashScreenBackground">@color/splash_window_background</item>\\n'
    '        <item name="android:windowSplashScreenAnimatedIcon">@drawable/splash_logo</item>\\n'
    '        <item name="android:statusBarColor">@android:color/black</item>\\n'
    '        <item name="android:navigationBarColor">@android:color/black</item>\\n'
    '    </style>\\n'
    '</resources>\\n',
    encoding="utf-8"
)
manifest = project / "src/main/AndroidManifest.xml"
if manifest.is_file():
    tree = ET.parse(manifest)
    app = tree.getroot().find("application")
    android_ns = "{http://schemas.android.com/apk/res/android}"
    theme_ref = app.get(android_ns + "theme", "") if app is not None else ""
    theme_name = theme_ref.rsplit("/", 1)[-1]
    if theme_name:
        for folder in res.glob("values*"):
            for theme_file in (folder / "styles.xml", folder / "themes.xml"):
                if not theme_file.is_file():
                    continue
                theme_tree = ET.parse(theme_file)
                changed = False
                for style in theme_tree.getroot().findall("style"):
                    if style.get("name") == theme_name:
                        theme_items = {
                            "android:windowBackground": "@drawable/splash_window_layer",
                            "android:windowSplashScreenBackground": "@color/splash_window_background",
                            "android:windowSplashScreenAnimatedIcon": "@drawable/icon_style_original",
                        }
                        for item_name, item_value in theme_items.items():
                            item = next((node for node in style.findall("item") if node.get("name") == item_name), None)
                            if item is None:
                                item = ET.SubElement(style, "item", {"name": item_name})
                            item.text = item_value
                        changed = True
                if changed:
                    theme_tree.write(theme_file, encoding="utf-8", xml_declaration=True)

cairosvg.svg2png(url=str(svg), write_to=str(drawable / "logo2.png"), output_width=2200, output_height=792)

# Use the square, mask-safe app mark for the native launch window. The
# horizontal Logo 2 remains in the Compose splash screen.
drawable_xml = res / "drawable"
drawable_xml.mkdir(parents=True, exist_ok=True)
(drawable_xml / "splash_window_layer.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">'
    '<item android:drawable="@color/splash_window_background" />'
    '<item><bitmap android:src="@drawable/icon_style_original" android:gravity="center" android:filter="true" /></item>'
    '</layer-list>\n',
    encoding="utf-8"
)
shutil.copy2(overlay / "ui/IconSplashScreen.kt", java / "ui/IconSplashScreen.kt")
main = java / "MainActivity.kt"
source = main.read_text(encoding="utf-8")
if "IconSplashScreen(vm.iconStyle)" not in source:
    start = source.index("        setContent {")
    end = source.index("\n        }\n    }\n}", start) + len("\n        }")
    replacement = """        // Do not access AppViewModel before the first frame. Previously
        // vm.iconStyle/vm.screen were read before the splash could draw, so a
        // stalled homepage initialization left only the window's solid color.
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.rgb(1, 204, 122))
        )
        setContent {
            val showSplash = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(true)
            }
            ShiWanJuTheme {
                if (showSplash.value) {
                    com.shiwanju.app.ui.IconSplashScreen("original") {
                        showSplash.value = false
                    }
                } else {
                    ShiWanJuTheme(dark = vm.screen == "layout") {
                        LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show(); vm.message = null } }
                        if (vm.screen == "layout") LayoutScreen(vm) else MyScreen(vm)
                    }
                }
            }
        }"""
    source = source[:start] + replacement + source[end:]
    main.write_text(source, encoding="utf-8")
if not (drawable_xml / "splash_window_layer.xml").is_file():
    raise SystemExit("Pre-Compose splash logo layer was not generated")
if not (drawable / "icon_style_original.png").is_file():
    raise SystemExit("Original splash mark drawable is missing")
print("Splash window displays the square brand mark; Compose splash is independent of homepage ViewModel startup.")
