#!/usr/bin/env python3
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET
from PIL import Image
import cairosvg

root = Path(".")
java = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
overlay = root / "native-overlay/app/src/main/java/com/shiwanju/app"
svg = root / "native-overlay/app/src/main/res/drawable-nodpi/logo2.svg"
if not svg.is_file():
    raise SystemExit("Missing Logo 2 vector asset: " + str(svg))

# Read the source vector's real viewBox ratio. Never squeeze the wordmark into
# the previous short text-line container.
svg_root = ET.parse(svg).getroot()
view_box = [float(x) for x in svg_root.attrib.get("viewBox", "").replace(",", " ").split()]
if len(view_box) != 4 or view_box[2] <= 0 or view_box[3] <= 0:
    raise SystemExit("Logo 2 SVG has no valid viewBox")
ratio = view_box[2] / view_box[3]

app_res = root / "source/ShiWanJu-Android/app/src/main/res"
drawable = app_res / "drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)
target = drawable / "logo2.png"

# Remove stale resources with the same Android resource name. Otherwise an
# older drawable/logo2 variant may win Android's resource selection.
for old in app_res.rglob("logo2.*"):
    if old != target and old.is_file():
        old.unlink()

cairosvg.svg2png(url=str(svg), write_to=str(target), output_width=2200)
with Image.open(target) as rendered:
    actual_ratio = rendered.width / rendered.height
    if abs(actual_ratio - ratio) > 0.015:
        raise SystemExit(f"Logo 2 render ratio mismatch: expected {ratio:.4f}, got {actual_ratio:.4f}")
    print(f"Logo 2 installed: {rendered.width}x{rendered.height}, aspect={actual_ratio:.4f}")

shutil.copy2(overlay / "ui/IconSplashScreen.kt", java / "ui/IconSplashScreen.kt")
main = java / "MainActivity.kt"
source = main.read_text(encoding="utf-8")
if "IconSplashScreen(vm.iconStyle)" not in source:
    start = source.index("        setContent {")
    end = source.index("\n        }\n    }\n}", start) + len("\n        }")
    replacement = """        setContent {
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
print("Splash screen now uses the repository Logo 2 asset at its native aspect ratio.")
