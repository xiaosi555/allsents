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
    '<?xml version="1.0" encoding="utf-8"?>\\n'
    '<resources><color name="splash_window_background">#01CC7A</color></resources>\\n',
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
                        for item_name in ("android:windowBackground", "android:windowSplashScreenBackground"):
                            item = next((node for node in style.findall("item") if node.get("name") == item_name), None)
                            if item is None:
                                item = ET.SubElement(style, "item", {"name": item_name})
                            item.text = "@color/splash_window_background"
                        changed = True
                if changed:
                    theme_tree.write(theme_file, encoding="utf-8", xml_declaration=True)

cairosvg.svg2png(url=str(svg), write_to=str(drawable / "logo2.png"), output_width=2200, output_height=792)
shutil.copy2(overlay / "ui/IconSplashScreen.kt", java / "ui/IconSplashScreen.kt")
main = java / "MainActivity.kt"
source = main.read_text(encoding="utf-8")
if "IconSplashScreen(vm.iconStyle)" not in source:
    start = source.index("        setContent {")
    end = source.index("\n        }\n    }\n}", start) + len("\n        }")
    replacement = """        val splashWindowColor = when (vm.iconStyle) {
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
            val showSplash = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
            ShiWanJuTheme(dark = vm.screen == "layout") {
                if (showSplash.value) {
                    com.shiwanju.app.ui.IconSplashScreen(vm.iconStyle) { showSplash.value = false }
                } else {
                    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show(); vm.message = null } }
                    if (vm.screen == "layout") LayoutScreen(vm) else MyScreen(vm)
                }
            }
        }"""
    source = source[:start] + replacement + source[end:]
    main.write_text(source, encoding="utf-8")
print("Logo 2 rendered into drawable resources; splash uses the image in the original text block.")
