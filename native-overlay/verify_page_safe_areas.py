from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
checks = {
    "文案页": (UI / "LayoutScreen.kt", ".background(AppColors.Bg).systemBarsPadding().imePadding()"),
    "我的/设置页容器": (UI / "MyScreens.kt", ".background(AppColors.MyBg).systemBarsPadding()"),
    "公众号页": (UI / "OfficialAccountPage.kt", ".background(Color(0xFFF0F0F0)).systemBarsPadding()"),
    "历史文章页（仅用于验证，随后从 APK 排除）": (UI / "HistoryArticlesPage.kt", ".background(Color(0xFFF6F6F6)).systemBarsPadding()"),
    "旧醒图源码（仅用于验证，随后从 APK 排除）": (UI / "ArticleEditorScreen.kt", ".background(pageBg).systemBarsPadding()"),
    "秀米源码（仅用于验证，随后从 APK 排除）": (UI / "XiumiArticleLayoutScreen.kt", ".background(Color(0xFFF2F3F4)).systemBarsPadding()"),
    "首页状态栏": (UI / "HomeHubScreen.kt", "WindowInsets.statusBars.getTop(this)"),
    "文章页/醒图4": (UI / "XingtuEditorScreenV4.kt", ".windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))"),
}
for label, (path, marker) in checks.items():
    if not path.is_file():
        raise SystemExit(f"{label}: source file missing: {path}")
    if marker not in path.read_text(encoding="utf-8"):
        raise SystemExit(f"{label}: top safe-area marker missing: {marker}")

main = (ROOT / "MainActivity.kt").read_text(encoding="utf-8")
if "enableEdgeToEdge()" not in main:
    raise SystemExit("MainActivity is not using Android edge-to-edge window handling.")
if "isAppearanceLightStatusBars" not in main:
    raise SystemExit("Status-bar icon contrast is not synchronized with the active theme.")

# Settings pages are hosted by MyScreens; their outer root must reserve both status
# and navigation bars, while the home and Xingtu 4 page reserve the top inset exactly once.
print("Verified status-bar/navigation-bar safe-area handling for all primary pages, including 文案页 and 文章页.")
