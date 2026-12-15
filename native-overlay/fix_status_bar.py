from pathlib import Path
import re

p = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/MainActivity.kt")
s = p.read_text(encoding="utf-8")

# Use AndroidX edge-to-edge consistently. Do not override its decor-fitting
# policy with setDecorFitsSystemWindows(true); Compose routes reserve insets.
s = re.sub(r"(?m)^\s*WindowCompat\.setDecorFitsSystemWindows\(window,\s*(?:true|false)\)\s*\n?", "", s)

if "import androidx.compose.runtime.SideEffect" not in s:
    anchor = "import androidx.compose.runtime.LaunchedEffect\n"
    if anchor not in s: raise SystemExit("Missing Compose SideEffect import anchor")
    s = s.replace(anchor, anchor + "import androidx.compose.runtime.SideEffect\n", 1)
if "import androidx.core.view.WindowCompat" not in s:
    anchor = "import androidx.activity.enableEdgeToEdge\n"
    if anchor not in s: raise SystemExit("Missing WindowCompat import anchor")
    s = s.replace(anchor, anchor + "import androidx.core.view.WindowCompat\n", 1)
if "import androidx.compose.ui.graphics.luminance" not in s:
    anchor = "import androidx.compose.runtime.SideEffect\n"
    if anchor not in s: raise SystemExit("Missing Compose SideEffect import anchor")
    s = s.replace(anchor, anchor + "import androidx.compose.ui.graphics.luminance\n", 1)
anchor = '            ShiWanJuTheme(dark = vm.screen == "layout") {'
if "isAppearanceLightStatusBars" not in s:
    if anchor not in s: raise SystemExit("Missing theme anchor for status bar contrast")
    s = s.replace(anchor, anchor + """
                SideEffect {
                    // Status/navigation bars are transparent overlays. The active page's
                    // own Compose surface must remain visible behind the system insets;
                    // never paint a second, independently-colored status-bar rectangle.
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT

                    // Use the resolved theme surface only to select readable system-icon
                    // contrast. It must not be used as a replacement status-bar background.
                    val systemBarSurface = androidx.compose.material3.MaterialTheme.colorScheme.background
                    val useDarkSystemBarIcons = systemBarSurface.luminance() > 0.5f
                    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                    insetsController.isAppearanceLightStatusBars = useDarkSystemBarIcons
                    insetsController.isAppearanceLightNavigationBars = useDarkSystemBarIcons
                }""", 1)

if "enableEdgeToEdge()" not in s:
    raise SystemExit("Edge-to-edge setup is missing")
if "WindowCompat.setDecorFitsSystemWindows(window, true)" in s:
    raise SystemExit("Conflicting decorFitsSystemWindows(true) remains")
p.write_text(s, encoding="utf-8")
final = p.read_text(encoding="utf-8")
if ("isAppearanceLightStatusBars" not in final or "isAppearanceLightNavigationBars" not in final
        or "systemBarSurface.luminance()" not in final or "SideEffect {" not in final
        or "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in final
        or "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in final):
    raise SystemExit("Final MainActivity is missing transparent edge-to-edge system bars.")
if "window.decorView.setBackgroundColor(systemBarColor)" in final or "window.statusBarColor = systemBarColor" in final:
    raise SystemExit("A separately-painted status-bar background remains.")
if "WindowCompat.setDecorFitsSystemWindows(window, true)" in final:
    raise SystemExit("Conflicting decorFitsSystemWindows(true) remains in final MainActivity.")
print("Verified final MainActivity: transparent edge-to-edge system bars; icon contrast follows theme-surface luminance.")
