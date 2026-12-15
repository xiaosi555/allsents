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
if "import com.shiwanju.app.ui.AppColors" not in s:
    anchor = "import com.shiwanju.app.ui.AppViewModel\n"
    if anchor not in s: raise SystemExit("Missing AppColors import anchor")
    s = s.replace(anchor, anchor + "import com.shiwanju.app.ui.AppColors\n", 1)

anchor = '            ShiWanJuTheme(dark = vm.screen == "layout") {'
if "isAppearanceLightStatusBars" not in s:
    if anchor not in s: raise SystemExit("Missing theme anchor for status bar contrast")
    s = s.replace(anchor, anchor + """
                SideEffect {
                    // Home/My and Readest own route-aware top surfaces. Other routes use
                    // the same opaque surface behind the status bar as their page root.
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (vm.screen != "home" && !vm.screen.startsWith("my") && vm.screen != "readest_library") {
                        val systemBarSurface = when (vm.screen) {
                            "layout" -> AppColors.Bg
                            "xingtu_article_editor_v4" -> androidx.compose.ui.graphics.Color(0xFF101010)
                            else -> AppColors.MyBg
                        }
                        val systemBarColor = android.graphics.Color.rgb(
                            (systemBarSurface.red * 255).toInt(),
                            (systemBarSurface.green * 255).toInt(),
                            (systemBarSurface.blue * 255).toInt()
                        )
                        // Do not leave transparent status-bar pixels to the platform's
                        // default white window background on pages that reserve system insets.
                        window.statusBarColor = systemBarColor
                        window.decorView.setBackgroundColor(systemBarColor)
                        val useDarkSystemBarIcons = systemBarSurface.luminance() > 0.5f
                        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                        insetsController.isAppearanceLightStatusBars = useDarkSystemBarIcons
                        insetsController.isAppearanceLightNavigationBars = useDarkSystemBarIcons
                    }
                }""", 1)

if "enableEdgeToEdge()" not in s:
    raise SystemExit("Edge-to-edge setup is missing")
if "WindowCompat.setDecorFitsSystemWindows(window, true)" in s:
    raise SystemExit("Conflicting decorFitsSystemWindows(true) remains")
p.write_text(s, encoding="utf-8")
final = p.read_text(encoding="utf-8")
if ("isAppearanceLightStatusBars" not in final or "isAppearanceLightNavigationBars" not in final
        or "systemBarSurface.luminance()" not in final or "SideEffect {" not in final
        or "window.statusBarColor = systemBarColor" not in final
        or "window.decorView.setBackgroundColor(systemBarColor)" not in final):
    raise SystemExit("Final MainActivity is missing theme-aware status-bar icon contrast.")
if "WindowCompat.setDecorFitsSystemWindows(window, true)" in final:
    raise SystemExit("Conflicting decorFitsSystemWindows(true) remains in final MainActivity.")
print("Verified final MainActivity: status/navigation icon contrast follows the active system-bar surface luminance.")
