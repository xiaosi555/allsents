from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"

checks = {
    "文案页": (UI / "LayoutScreen.kt", [".background(AppColors.Bg).systemBarsPadding().imePadding()", "PageSystemBarAppearance(AppColors.Bg)"]),
    "我的/设置页容器": (UI / "MyScreens.kt", ["PageSystemBarAppearance(when (route)", "\"profile\" -> \"个人信息\"", "\"profile\" -> PersonalInfoPage()", "\"profile\" -> ProfilePageBg"]),
    "公众号页": (UI / "OfficialAccountPage.kt", [".background(Color(0xFFF0F0F0))"]),
    "首页状态栏": (UI / "HomeHubScreen.kt", ["val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme", "topStatusSurface.luminance() > 0.5f"]),
    "文章页/醒图4": (UI / "XingtuEditorScreenV4.kt", ["PageSystemBarAppearance(XingtuV4FixedDark.bg)", ".windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))"]),
    "文件转换聚合页": (UI / "ConversionHubScreen.kt", [".background(AppColors.MyBg).systemBarsPadding()"]),
    "文件转换操作页": (UI / "ConversionHubScreen.kt", ["fun ConversionTaskScreen", ".background(AppColors.MyBg).systemBarsPadding()"]),
}
for label, (path, markers) in checks.items():
    if not path.is_file():
        raise SystemExit(f"{label}: source file missing: {path}")
    source = path.read_text(encoding="utf-8")
    for marker in markers:
        if marker not in source:
            raise SystemExit(f"{label}: missing expected page-level safe-area/contrast marker: {marker}")

my_screen = (UI / "MyScreens.kt").read_text(encoding="utf-8")
profile_root = re.search(
    r'Column\(Modifier\.fillMaxSize\(\)\.background\(when \(route\) \{[^\n]*"profile" -> ProfilePageBg[^\n]*\}\)\.systemBarsPadding\(\)\)',
    my_screen
)
if not profile_root:
    raise SystemExit("个人信息页根容器/状态栏/导航栏安全区背景不是 ProfilePageBg (#191919)")
profile_root_source = profile_root.group(0)
if "else -> AppColors.MyBg" not in profile_root_source:
    raise SystemExit("个人信息页配色扩散到其他我的子页面，必须保留 AppColors.MyBg 默认分支")
system_bar_line = next(
    (line for line in my_screen.splitlines() if "PageSystemBarAppearance(when (route)" in line),
    ""
)
if '"profile" -> ProfilePageBg' not in system_bar_line or "else -> AppColors.MyBg" not in system_bar_line:
    raise SystemExit("个人信息页状态栏配色未限定到 profile 路由")
profile_page = (UI / "PersonalInfoPage.kt").read_text(encoding="utf-8")
for marker in (
    "Color(0xFF191919)", "Color(0xFF1F1F1F)",
    ".background(ProfilePageBg)", ".background(ProfileCardBg)",
    "containerColor = ProfileCardBg",
    "focusedContainerColor = ProfileCardBg",
    "unfocusedContainerColor = ProfileCardBg"
):
    if marker not in profile_page:
        raise SystemExit(f"个人信息页缺少专属亮暗主题/弹窗配色: {marker}")

helper = (UI / "PageSystemBarAppearance.kt").read_text(encoding="utf-8")
if "surfaceColor.luminance()" not in helper or "isAppearanceLightStatusBars = useDarkIcons" not in helper:
    raise SystemExit("Page-level icon contrast helper is not based on the supplied page surface color.")

main = (ROOT / "MainActivity.kt").read_text(encoding="utf-8")
if "enableEdgeToEdge(" not in main:
    raise SystemExit("MainActivity is not using Android edge-to-edge window handling.")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in main:
    raise SystemExit("MainActivity status bar is not transparent.")
if "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in main:
    raise SystemExit("MainActivity navigation bar is not transparent.")
if "SystemBarStyle.auto(" not in main:
    raise SystemExit("MainActivity does not explicitly disable edge-to-edge system-bar scrims.")
if "window.isStatusBarContrastEnforced = false" not in main or "window.isNavigationBarContrastEnforced = false" not in main:
    raise SystemExit("Android system-bar contrast enforcement can still paint a scrim.")
if "window.decorView.setBackgroundColor(android.graphics.Color.TRANSPARENT)" not in main:
    raise SystemExit("Window decor fallback is not transparent.")
if "systemBarSurface" in main or "useDarkSystemBarIcons" in main:
    raise SystemExit("MainActivity still uses one global theme color to determine every page's icon contrast.")
if "PageSystemBarAppearance(com.shiwanju.app.ui.AppColors.MyBg)" not in main or 'vm.screen.startsWith("conversion:")' not in main:
    raise SystemExit("Conversion routes do not receive page-specific system-bar contrast.")

library = (UI / "ReadestLibraryScreen.kt").read_text(encoding="utf-8")
if ("window.statusBarColor = android.graphics.Color.TRANSPARENT" not in library
        or "colors.background.luminance()" not in library
        or ".fillMaxSize().background(colors.background)" not in library
        or "window.decorView.setBackgroundColor(barColor)" in library):
    raise SystemExit("Readest library does not use its own full-bleed surface behind a transparent status bar.")

reader = (UI / "ReadestReaderScreen.kt").read_text(encoding="utf-8")
if ("window.statusBarColor = android.graphics.Color.TRANSPARENT" not in reader
        or "val activeSystemBarColor = if (chromeVisible) chromeBg else bg" not in reader
        or ".zIndex(3f).background(chromeBg).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)" not in reader
        or "Box(Modifier.fillMaxSize().background(bg))" not in reader):
    raise SystemExit("Readest reader page/toolbar surface is not extending behind its transparent status bar.")

fixed = (UI / "ReadestFixedLayoutScreen.kt").read_text(encoding="utf-8")
if ("readerWindow?.statusBarColor = android.graphics.Color.TRANSPARENT" not in fixed
        or "chromeBackground.luminance()" not in fixed
        or "modifier = Modifier.background(chromeBackground)" not in fixed):
    raise SystemExit("Readest PDF/CBZ top-bar surface is not continuous with its transparent status bar.")

quotes = (UI / "QuoteCardsPage.kt").read_text(encoding="utf-8")
if "PageSystemBarAppearance(pageBackground)" not in quotes:
    raise SystemExit("Quote cards page does not adapt system icon contrast to its selected visual background.")

readest_reader = UI / "ReadestReaderScreen.kt"
reader_source = readest_reader.read_text(encoding="utf-8")
for marker in (
    "window.statusBarColor = android.graphics.Color.TRANSPARENT",
    "statusBarWindow?.statusBarColor = android.graphics.Color.TRANSPARENT",
    "MaterialTheme(colorScheme = readerColorScheme)",
    "window.isStatusBarContrastEnforced = false",
):
    if marker not in reader_source:
        raise SystemExit(f"Readest reader is missing transparent/themed chrome behavior: {marker}")

readest_library = UI / "ReadestLibraryScreen.kt"
library_source = readest_library.read_text(encoding="utf-8")
for marker in (
    "window.statusBarColor = android.graphics.Color.TRANSPARENT",
    "window.isStatusBarContrastEnforced = false",
    "val searchSurface = palette.foreground.copy(",
    "MaterialTheme(colorScheme = colors) {",
):
    if marker not in library_source:
        raise SystemExit(f"Readest library is missing transparent/theme-aware UI behavior: {marker}")

readest_side_panel = UI / "ReadestSidePanel.kt"
side_source = readest_side_panel.read_text(encoding="utf-8")
if "primary = MaterialTheme.colorScheme.primary" not in side_source:
    raise SystemExit("Readest TOC selected state does not use the active reading accent.")

print("Verified page-owned backgrounds and icon contrast; transparent system bars; Readest library, reader and PDF surfaces extend behind status insets.")
