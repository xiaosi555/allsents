from pathlib import Path

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
def edit(relative, old, new, expected=1):
    path = ROOT / relative
    if not path.is_file():
        raise SystemExit(f"Required page source missing: {path}")
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count == 0 and new in source:
        return
    if count != expected:
        raise SystemExit(f"{relative}: expected {expected} anchor(s), found {count}: {old}")
    path.write_text(source.replace(old, new, expected), encoding="utf-8")

# Keep edge-to-edge enabled. Each full-screen route owns exactly one root inset.
activity = ROOT / "MainActivity.kt"
a = activity.read_text(encoding="utf-8")
if "WindowCompat.setDecorFitsSystemWindows(window, true)" in a:
    a = a.replace("WindowCompat.setDecorFitsSystemWindows(window, true)", "")
    activity.write_text(a, encoding="utf-8")

edit("ui/HistoryArticlesPage.kt",
     ".background(Color(0xFFF6F6F6)).statusBarsPadding()) {",
     ".background(Color(0xFFF6F6F6)).systemBarsPadding()) {")

# The page background must remain outside the inset modifier so it fills the
# status-bar area; never put a separate background strip inside the inset.
official = ROOT / "ui/OfficialAccountPage.kt"
official_source = official.read_text(encoding="utf-8")
official_correct = ".background(Color(0xFFF0F0F0)).systemBarsPadding()) {"
official_theme = ".background(feedBackground).systemBarsPadding()) {"
official_wrong = ".systemBarsPadding().background(Color(0xFFF0F0F0))) {"
official_theme_wrong = ".systemBarsPadding().background(feedBackground)) {"
official_old = ".background(Color(0xFFF0F0F0)).statusBarsPadding()) {"
if official_correct not in official_source and official_theme not in official_source:
    if official_wrong in official_source:
        official_source = official_source.replace(official_wrong, official_correct, 1)
    elif official_theme_wrong in official_source:
        official_source = official_source.replace(official_theme_wrong, official_theme, 1)
    elif official_old in official_source:
        official_source = official_source.replace(official_old, official_correct, 1)
    else:
        raise SystemExit("OfficialAccountPage: cannot locate the root background/inset order")
    official.write_text(official_source, encoding="utf-8")

edit("ui/XiumiArticleLayoutScreen.kt",
     "Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {",
     "Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()) {")

# The official route shares the active My page background and system-bar contrast.
my = ROOT / "ui/MyScreens.kt"
my_source = my.read_text(encoding="utf-8")
my_source = my_source.replace('if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg', 'AppColors.MyBg')
my.write_text(my_source, encoding="utf-8")

checks = {
    "ui/LayoutScreen.kt": ".background(AppColors.Bg).systemBarsPadding().imePadding()",
    "ui/MyScreens.kt": ".background(AppColors.MyBg).systemBarsPadding()",
    "ui/HistoryArticlesPage.kt": ".background(Color(0xFFF6F6F6)).systemBarsPadding()",
    "ui/OfficialAccountPage.kt": ".background(feedBackground).systemBarsPadding()",
    "ui/ArticleEditorScreen.kt": ".background(pageBg).systemBarsPadding()",
    "ui/XiumiArticleLayoutScreen.kt": ".background(AppColors.MyBg).systemBarsPadding()",
}
for relative, marker in checks.items():
    if marker not in (ROOT / relative).read_text(encoding="utf-8"):
        raise SystemExit(f"Root system-bar inset verification failed: {relative}")

print("Verified page backgrounds extend behind one root systemBarsPadding inset.")
