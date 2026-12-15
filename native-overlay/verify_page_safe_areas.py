from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
checks = {
    "文案页": (UI / "LayoutScreen.kt", [".background(AppColors.Bg).systemBarsPadding().imePadding()"]),
    "我的/设置页容器": (UI / "MyScreens.kt", [".background(AppColors.MyBg).systemBarsPadding()"]),
    "公众号页": (UI / "OfficialAccountPage.kt", [".systemBarsPadding().background(Color(0xFFF0F0F0))"]),
    "历史文章页（仅用于验证，随后从 APK 排除）": (UI / "HistoryArticlesPage.kt", [".systemBarsPadding()", ".statusBarsPadding()", "WindowInsets.statusBars", "WindowInsets.safeDrawing"]),
    "旧醒图源码（仅用于验证，随后从 APK 排除）": (UI / "ArticleEditorScreen.kt", [".background(pageBg).systemBarsPadding()", "WindowInsets.statusBars", "WindowInsets.safeDrawing"]),
    "秀米源码（仅用于验证，随后从 APK 排除）": (UI / "XiumiArticleLayoutScreen.kt", [".systemBarsPadding()", ".statusBarsPadding()", "WindowInsets.statusBars", "WindowInsets.safeDrawing"]),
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
        raise SystemExit(f"{label}: no status-bar/safe-drawing inset found; expected one of {markers}")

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
    raise SystemExit("Status/navigation bar icon contrast is not synchronized with the active surface.")
if "systemBarSurface.luminance()" not in main:
    raise SystemExit("System-bar icon contrast is not derived from the actual surface luminance.")
if "MaterialTheme.colorScheme.background" not in main:
    raise SystemExit("Generic status bar is not using the active Compose page background.")
if "AppColors.MyBg" in main:
    raise SystemExit("A fixed global background is still used for generic status bars.")
if "window.statusBarColor = systemBarColor" not in main or "window.decorView.setBackgroundColor(systemBarColor)" not in main:
    raise SystemExit("Non-home status-bar background is not explicitly synchronized with its page surface.")
if 'vm.screen != "readest_library"' not in main:
    raise SystemExit("Readest route is still overridden by the generic app status-bar surface.")

print("Verified top safe-area handling for 文案页、文章页、首页、公众号页、我的/设置页 and retained legacy screens.")
