from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"


def replace_once(path: Path, old: str, new: str, label: str):
    source = path.read_text(encoding="utf-8")
    if new in source:
        return source
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected one patch anchor, found {count}: {old[:100]!r}")
    source = source.replace(old, new, 1)
    path.write_text(source, encoding="utf-8")
    return source


helper = UI / "PageSystemBarAppearance.kt"
helper.write_text('''package com.shiwanju.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat

@Composable
internal fun PageSystemBarAppearance(surfaceColor: Color) {
    val context = LocalContext.current
    val activity = remember(context) {
        var current: Context = context
        while (current is ContextWrapper) {
            if (current is Activity) return@remember current
            current = current.baseContext
        }
        current as? Activity
    }
    val useDarkIcons = surfaceColor.luminance() > 0.5f
    SideEffect {
        activity?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
        }
    }
}
''', encoding="utf-8")

main = ROOT / "MainActivity.kt"
s = main.read_text(encoding="utf-8")
if "import androidx.activity.SystemBarStyle" not in s:
    import_anchor = "import androidx.activity.enableEdgeToEdge"
    if import_anchor not in s:
        raise SystemExit("MainActivity enableEdgeToEdge import anchor missing")
    s = s.replace(import_anchor, "import androidx.activity.SystemBarStyle\n" + import_anchor, 1)
old_edge = "        enableEdgeToEdge()"
new_edge = """        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )"""
if old_edge in s:
    s = s.replace(old_edge, new_edge, 1)
elif "statusBarStyle = SystemBarStyle.auto(" not in s:
    raise SystemExit("MainActivity enableEdgeToEdge call anchor missing")
if "import androidx.compose.runtime.SideEffect" not in s:
    import_anchor = "import androidx.compose.runtime.LaunchedEffect\n"
    if import_anchor not in s:
        import_anchor = "import androidx.activity.enableEdgeToEdge\n"
    if import_anchor not in s:
        raise SystemExit("MainActivity SideEffect import anchor missing")
    s = s.replace(import_anchor, import_anchor + "import androidx.compose.runtime.SideEffect\n", 1)
s = re.sub(r"(?m)^\s*WindowCompat\.setDecorFitsSystemWindows\(window,\s*(?:true|false)\)\s*\n?", "", s)
old_global = '''                // Read Compose theme values in the composable scope, not inside SideEffect.
                val systemBarSurface = androidx.compose.material3.MaterialTheme.colorScheme.background
                val useDarkSystemBarIcons = systemBarSurface.luminance() > 0.5f
                SideEffect {
                    // Transparent system bars let each page's own surface extend behind
                    // the status/navigation insets instead of painting a separate bar.
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                    insetsController.isAppearanceLightStatusBars = useDarkSystemBarIcons
                    insetsController.isAppearanceLightNavigationBars = useDarkSystemBarIcons
                }'''
new_global = '''                SideEffect {
                    // Page roots draw their own surface behind transparent system bars.
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    // Android 10+ may add a contrast scrim even when the bar color is transparent.
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        window.isStatusBarContrastEnforced = false
                        window.isNavigationBarContrastEnforced = false
                    }
                    // Keep the decor fallback transparent; the page owns the visible surface.
                    window.decorView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }'''
if old_global in s:
    s = s.replace(old_global, new_global, 1)
elif "val systemBarSurface" in s or "useDarkSystemBarIcons" in s:
    raise SystemExit("Unrecognized global system-bar contrast block; refusing a broad replacement")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in s:
    anchor = '            ShiWanJuTheme(dark = vm.screen == "layout") {'
    if anchor not in s:
        raise SystemExit("MainActivity theme anchor missing")
    s = s.replace(anchor, anchor + "\n" + new_global, 1)

route_marker = "                if (showSplash.value) {"
if "PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)" not in s:
    if s.count(route_marker) != 1:
        raise SystemExit("MainActivity route-render anchor missing")
    s = s.replace(route_marker, """                if (vm.screen == "conversion" || vm.screen.startsWith("conversion:")) {
                    com.shiwanju.app.ui.PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)
                }
""" + route_marker, 1)
main.write_text(s, encoding="utf-8")

home = UI / "HomeHubScreen.kt"
s = home.read_text(encoding="utf-8")
old_home = """    SideEffect {
        context.findHomeActivity()?.window?.let { window ->
            // The expanded hero uses white icons; the sticky surface uses theme-aware contrast.
            val useDarkIcons = if (isMySection) AppColors.MyBg.luminance() > 0.5f else collapseProgress >= 0.5f && AppColors.MyBg.luminance() > 0.5f
            WindowCompat.getInsetsController(window, hostView).isAppearanceLightStatusBars = useDarkIcons
        }
    }
"""
new_home = """    // The hero's active image supplies the best available estimate of the
    // actual top-edge background; the sticky/My state uses its page surface.
"""
if old_home in s:
    s = s.replace(old_home, new_home, 1)
elif "val useDarkIcons = if (isMySection)" in s:
    raise SystemExit("Unrecognized HomeHub status-bar block; refusing a broad replacement")
marker = "    val cardEnd = lerp(activeTheme, Color.Black, 0.06f)"
if "val topStatusSurface = if (isMySection || collapseProgress >= 0.5f)" not in s:
    if s.count(marker) != 1:
        raise SystemExit("HomeHub active banner surface anchor missing")
    s = s.replace(marker, marker + """
    val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme
    SideEffect {
        context.findHomeActivity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, hostView).isAppearanceLightStatusBars =
                topStatusSurface.luminance() > 0.5f
        }
    }""", 1)
home.write_text(s, encoding="utf-8")

my_screens = UI / "MyScreens.kt"
s = my_screens.read_text(encoding="utf-8")
route_marker = "    val route = routeStack.last()"
if "PageSystemBarAppearance(AppColors.MyBg)" not in s:
    if s.count(route_marker) != 1:
        raise SystemExit("MyScreen route-state anchor missing")
    s = s.replace(route_marker, route_marker + "\n    PageSystemBarAppearance(AppColors.MyBg)", 1)
# The parent owns the only system-bar inset. Match its background to the active
# route so the status-bar area is the same continuous surface as the page.
my_root_old = ".background(AppColors.MyBg).systemBarsPadding()"
my_root_new = ".background(AppColors.MyBg).systemBarsPadding()"
if my_root_new not in s:
    legacy_root = '.background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding()'
    if s.count(legacy_root) == 1:
        s = s.replace(legacy_root, my_root_new, 1)
    elif s.count(my_root_old) != 1:
        raise SystemExit("MyScreen root background anchor is missing or ambiguous")
my_screens.write_text(s, encoding="utf-8")

official = UI / "OfficialAccountPage.kt"
s = official.read_text(encoding="utf-8")
official_correct = ".background(Color(0xFFF0F0F0)).systemBarsPadding()) {"
official_no_inset = ".background(AppColors.MyBg)) {"
official_wrong = ".systemBarsPadding().background(Color(0xFFF0F0F0))) {"
official_old = ".background(Color(0xFFF0F0F0)).statusBarsPadding()) {"
if official_no_inset not in s:
    if official_correct in s:
        s = s.replace(official_correct, official_no_inset, 1)
    elif official_wrong in s:
        s = s.replace(official_wrong, official_no_inset, 1)
    elif official_old in s:
        s = s.replace(official_old, official_no_inset, 1)
    else:
        raise SystemExit("OfficialAccountPage root background/inset order is unknown")
official.write_text(s, encoding="utf-8")

layout = UI / "LayoutScreen.kt"
s = layout.read_text(encoding="utf-8")
anchor = "fun LayoutScreen(vm: AppViewModel) {"
if "PageSystemBarAppearance(AppColors.Bg)" not in s:
    if s.count(anchor) != 1:
        raise SystemExit("LayoutScreen entry anchor missing")
    s = s.replace(anchor, anchor + "\n    PageSystemBarAppearance(AppColors.Bg)", 1)
layout.write_text(s, encoding="utf-8")

xingtu = UI / "XingtuEditorScreenV4.kt"
s = xingtu.read_text(encoding="utf-8")
anchor = "fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit) {"
if "PageSystemBarAppearance(XingtuV4FixedDark.bg)" not in s:
    if s.count(anchor) != 1:
        raise SystemExit("Xingtu editor entry anchor missing")
    s = s.replace(anchor, anchor + "\n    PageSystemBarAppearance(XingtuV4FixedDark.bg)", 1)
xingtu.write_text(s, encoding="utf-8")

quotes = UI / "QuoteCardsPage.kt"
s = quotes.read_text(encoding="utf-8")
anchor = "fun QuoteCardsPage(vm: AppViewModel, onBack: () -> Unit) {"
if "PageSystemBarAppearance(pageBackground)" not in s:
    if s.count(anchor) != 1:
        raise SystemExit("QuoteCardsPage entry anchor missing")
    s = s.replace(anchor, anchor + "\n", 1)
    marker = "    val pageBackground = if (isDarkAppearance) visualStyle.darkBackground else visualStyle.lightBackground"
    if s.count(marker) != 1:
        raise SystemExit("Quote page background anchor missing")
    s = s.replace(marker, marker + "\n    PageSystemBarAppearance(pageBackground)", 1)
quotes.write_text(s, encoding="utf-8")

library = UI / "ReadestLibraryScreen.kt"
library_source = library.read_text(encoding="utf-8")
if ("window.statusBarColor = android.graphics.Color.TRANSPARENT" in library_source
        and "window.navigationBarColor = android.graphics.Color.TRANSPARENT" in library_source
        and "window.isStatusBarContrastEnforced = false" in library_source
        and ".fillMaxSize().background(colors.background)" in library_source):
    pass  # Already migrated by the source overlay; keep this patch idempotent.
else:
    replace_once(library,
    '''            val barColor = colors.background.toArgb()
            window.statusBarColor = barColor
            // Keep the edge-to-edge area behind status icons identical to the library surface.
            window.decorView.setBackgroundColor(barColor)
            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars =
                colors.background.luminance() > .5f''',
    '''            // The library surface itself draws behind the transparent status bar.
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars =
                colors.background.luminance() > .5f''', "Readest library")

reader = UI / "ReadestReaderScreen.kt"
s = reader.read_text(encoding="utf-8")
s = s.replace("statusBarWindow?.statusBarColor = color.toArgb()", "statusBarWindow?.statusBarColor = android.graphics.Color.TRANSPARENT")
s = s.replace("statusBarWindow?.navigationBarColor = color.toArgb()", "statusBarWindow?.navigationBarColor = android.graphics.Color.TRANSPARENT")
s = s.replace("window.statusBarColor = activeSystemBarColor.toArgb()", "window.statusBarColor = android.graphics.Color.TRANSPARENT")
s = s.replace("window.navigationBarColor = activeSystemBarColor.toArgb()", "window.navigationBarColor = android.graphics.Color.TRANSPARENT")
old = ".zIndex(3f).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),"
new = ".zIndex(3f).background(chromeBg).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),"
if new not in s:
    if s.count(old) != 1:
        raise SystemExit("Readest reader top chrome inset anchor missing")
    s = s.replace(old, new, 1)
reader.write_text(s, encoding="utf-8")

fixed = UI / "ReadestFixedLayoutScreen.kt"
s = fixed.read_text(encoding="utf-8")
s = s.replace("readerWindow?.statusBarColor = chromeBackground.toArgb()", "readerWindow?.statusBarColor = android.graphics.Color.TRANSPARENT")
s = s.replace("readerWindow?.navigationBarColor = chromeBackground.toArgb()", "readerWindow?.navigationBarColor = android.graphics.Color.TRANSPARENT")
old_topbar = "            TopAppBar(\n                colors = TopAppBarDefaults.topAppBarColors("
new_topbar = "            TopAppBar(\n                modifier = Modifier.background(chromeBackground),\n                colors = TopAppBarDefaults.topAppBarColors("
if new_topbar not in s:
    if s.count(old_topbar) != 1:
        raise SystemExit("Readest PDF/CBZ top app bar anchor missing")
    s = s.replace(old_topbar, new_topbar, 1)
fixed.write_text(s, encoding="utf-8")


# Normalize My and Official final generated surfaces.
for target in (my_screens, official):
    src = target.read_text(encoding='utf-8')
    src = src.replace('Color(0xFFF0F0F0)', 'AppColors.MyBg')
    src = src.replace('.background(Color.White)', '.background(AppColors.MyCard)')
    src = src.replace('.background(Color(0xFFFFFFFF))', '.background(AppColors.MyCard)')
    src = src.replace('.background(Color(0xFF1F1F1F))', '.background(AppColors.MyCard)')
    src = src.replace('if (route == "official") AppColors.MyBg else AppColors.MyBg', 'AppColors.MyBg')
    target.write_text(src, encoding='utf-8')

# Explicitly theme the profile rows and its native editing dialogs.
my_source = my_screens.read_text(encoding="utf-8")
profile_start = my_source.find("private fun PersonalInfoPage(")
if profile_start >= 0:
    profile = my_source[profile_start:]
    profile = profile.replace(".background(colors.surface)", ".background(AppColors.MyCard)")
    profile = profile.replace('AlertDialog(onDismissRequest = { editing = null }, title', 'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MyCard, title')
    my_source = my_source[:profile_start] + profile
# Normalize actual composable calls, including legacy route-dependent variants.
my_source = re.sub(r'(?m)^[ \t]*(?:com\.shiwanju\.app\.ui\.)?PageSystemBarAppearance\([^\n]*\)[ \t]*

final_main = main.read_text(encoding="utf-8")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity status bar is not transparent")
if "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity navigation bar is not transparent")
if "systemBarSurface" in final_main or "useDarkSystemBarIcons" in final_main:
    raise SystemExit("MainActivity still applies one global theme-derived icon contrast")
for path, marker in (
    (my_screens, "PageSystemBarAppearance(AppColors.MyBg)"),
    (official, ".background(AppColors.MyBg)) {"),
    (home, "topStatusSurface.luminance() > 0.5f"),
    (main, "PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)"),
    (layout, "PageSystemBarAppearance(AppColors.Bg)"),
    (xingtu, "PageSystemBarAppearance(XingtuV4FixedDark.bg)"),
    (quotes, "PageSystemBarAppearance(pageBackground)"),
):
    if marker not in path.read_text(encoding="utf-8"):
        raise SystemExit(f"Missing page-owned system-bar contrast: {path.name}")
for path in (library, reader, fixed):
    source = path.read_text(encoding="utf-8")
    if "statusBarColor = " in source and "Color.TRANSPARENT" not in source:
        raise SystemExit(f"Non-transparent status-bar fill remains in {path.name}")
if "window.decorView.setBackgroundColor(barColor)" in library.read_text(encoding="utf-8"):
    raise SystemExit("Readest library still paints an independent status-bar background")

print("Verified transparent system bars, page-specific icon contrast, and Readest surfaces extending behind system insets.")
, '', my_source)
route_matches = list(re.finditer(r'(?m)^(?P<indent>[ \t]*)val route = routeStack\.last\(\)[ \t]*

final_main = main.read_text(encoding="utf-8")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity status bar is not transparent")
if "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity navigation bar is not transparent")
if "systemBarSurface" in final_main or "useDarkSystemBarIcons" in final_main:
    raise SystemExit("MainActivity still applies one global theme-derived icon contrast")
for path, marker in (
    (my_screens, "PageSystemBarAppearance(AppColors.MyBg)"),
    (official, ".background(AppColors.MyBg)) {"),
    (home, "topStatusSurface.luminance() > 0.5f"),
    (main, "PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)"),
    (layout, "PageSystemBarAppearance(AppColors.Bg)"),
    (xingtu, "PageSystemBarAppearance(XingtuV4FixedDark.bg)"),
    (quotes, "PageSystemBarAppearance(pageBackground)"),
):
    if marker not in path.read_text(encoding="utf-8"):
        raise SystemExit(f"Missing page-owned system-bar contrast: {path.name}")
for path in (library, reader, fixed):
    source = path.read_text(encoding="utf-8")
    if "statusBarColor = " in source and "Color.TRANSPARENT" not in source:
        raise SystemExit(f"Non-transparent status-bar fill remains in {path.name}")
if "window.decorView.setBackgroundColor(barColor)" in library.read_text(encoding="utf-8"):
    raise SystemExit("Readest library still paints an independent status-bar background")

print("Verified transparent system bars, page-specific icon contrast, and Readest surfaces extending behind system insets.")
, my_source))
if len(route_matches) != 1:
    raise SystemExit(f"MyScreen final route-state anchor expected once, found {len(route_matches)}")
route_match = route_matches[0]
my_source = my_source[:route_match.end()] + "\n" + route_match.group("indent") + "PageSystemBarAppearance(AppColors.MyBg)" + my_source[route_match.end():]
my_screens.write_text(my_source, encoding="utf-8")

final_main = main.read_text(encoding="utf-8")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity status bar is not transparent")
if "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in final_main:
    raise SystemExit("MainActivity navigation bar is not transparent")
if "systemBarSurface" in final_main or "useDarkSystemBarIcons" in final_main:
    raise SystemExit("MainActivity still applies one global theme-derived icon contrast")
for path, marker in (
    (my_screens, "PageSystemBarAppearance(AppColors.MyBg)"),
    (official, ".background(AppColors.MyBg)) {"),
    (home, "topStatusSurface.luminance() > 0.5f"),
    (main, "PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)"),
    (layout, "PageSystemBarAppearance(AppColors.Bg)"),
    (xingtu, "PageSystemBarAppearance(XingtuV4FixedDark.bg)"),
    (quotes, "PageSystemBarAppearance(pageBackground)"),
):
    if marker not in path.read_text(encoding="utf-8"):
        raise SystemExit(f"Missing page-owned system-bar contrast: {path.name}")
for path in (library, reader, fixed):
    source = path.read_text(encoding="utf-8")
    if "statusBarColor = " in source and "Color.TRANSPARENT" not in source:
        raise SystemExit(f"Non-transparent status-bar fill remains in {path.name}")
if "window.decorView.setBackgroundColor(barColor)" in library.read_text(encoding="utf-8"):
    raise SystemExit("Readest library still paints an independent status-bar background")

print("Verified transparent system bars, page-specific icon contrast, and Readest surfaces extending behind system insets.")
