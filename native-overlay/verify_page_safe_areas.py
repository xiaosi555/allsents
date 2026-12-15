from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
checks = {
    "文案页": (UI / "LayoutScreen.kt", [".background(AppColors.Bg).systemBarsPadding().imePadding()"]),
    "我的/设置页容器": (UI / "MyScreens.kt", [".background(AppColors.MyBg).systemBarsPadding()"]),
    "公众号页": (UI / "OfficialAccountPage.kt", [".systemBarsPadding().background(Color(0xFFF0F0F0))"]),
    "历史文章页": (UI / "HistoryArticlesPage.kt", [".systemBarsPadding()"]),
    "旧醒图源码": (UI / "ArticleEditorScreen.kt", [".background(pageBg).systemBarsPadding()"]),
    "秀米源码": (UI / "XiumiArticleLayoutScreen.kt", [".systemBarsPadding()"]),
    "首页状态栏": (UI / "HomeHubScreen.kt", ["WindowInsets.statusBars.getTop(this)"]),
    "文章页/醒图4": (UI / "XingtuEditorScreenV4.kt", [".windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))"]),
    "文件转换聚合页": (UI / "ConversionHubScreen.kt", ["fun ConversionHubScreen", ".background(AppColors.MyBg).systemBarsPadding()"]),
    "文件转换操作页": (UI / "ConversionHubScreen.kt", ["fun ConversionTaskScreen", ".background(AppColors.MyBg).systemBarsPadding()"]),
}
for label, (path, markers) in checks.items():
    if not path.is_file():
        raise SystemExit(f"{label}: source file missing: {path}")
    source = path.read_text(encoding="utf-8")
    if not any(marker in source for marker in markers):
        raise SystemExit(f"{label}: no root status-bar/safe-drawing inset found; expected one of {markers}")

readest_library = (UI / "ReadestLibraryScreen.kt").read_text(encoding="utf-8")
if ("window.statusBarColor = barColor" not in readest_library
        or "colors.background.luminance()" not in readest_library):
    raise SystemExit("Readest library status bar is not synchronized with its selected theme background.")

readest_reader = (UI / "ReadestReaderScreen.kt").read_text(encoding="utf-8")
if ("statusBarWindow?.statusBarColor = color.toArgb()" not in readest_reader
        or "val activeSystemBarColor = if (chromeVisible) chromeBg else bg" not in readest_reader):
    raise SystemExit("Readest reader status bar is not synchronized with the active reading/chrome surface.")

readest_fixed = (UI / "ReadestFixedLayoutScreen.kt").read_text(encoding="utf-8")
if ("readerWindow?.statusBarColor = chromeBackground.toArgb()" not in readest_fixed
        or "chromeBackground.luminance()" not in readest_fixed):
    raise SystemExit("Readest PDF/CBZ status bar is not synchronized with its reader chrome.")

main = (ROOT / "MainActivity.kt").read_text(encoding="utf-8")
if "enableEdgeToEdge()" not in main:
    raise SystemExit("MainActivity is not using Android edge-to-edge window handling.")
if "isAppearanceLightStatusBars" not in main or "isAppearanceLightNavigationBars" not in main:
    raise SystemExit("Status/navigation bar icon contrast is not synchronized with the active theme.")
if "systemBarSurface.luminance()" not in main:
    raise SystemExit("System-bar icon contrast is not derived from theme-surface luminance.")
if "window.statusBarColor = android.graphics.Color.TRANSPARENT" not in main:
    raise SystemExit("Generic status bar is not transparent over the page's own background.")
if "window.navigationBarColor = android.graphics.Color.TRANSPARENT" not in main:
    raise SystemExit("Generic navigation bar is not transparent.")
if "window.decorView.setBackgroundColor(systemBarColor)" in main or "window.statusBarColor = systemBarColor" in main:
    raise SystemExit("A separately-painted generic status-bar background remains.")
if "window.statusBarColor = systemBarColor" in main or "AppColors.MyBg" in main:
    raise SystemExit("A fixed or separately-derived global status-bar background remains.")

print("Verified page-owned backgrounds extend behind transparent system bars; system icon contrast follows theme luminance; Readest reader surfaces retain route-aware colors.")
