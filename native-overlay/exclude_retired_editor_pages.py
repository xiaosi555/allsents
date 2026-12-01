from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
MAIN = ROOT / "MainActivity.kt"
LAYOUT = ROOT / "ui/LayoutScreen.kt"
MY = ROOT / "ui/MyScreens.kt"
OFFICIAL = ROOT / "ui/OfficialAccountPage.kt"
RETIRED = [
    ROOT / "ui/HistoryArticlesPage.kt",
    ROOT / "ui/ArticleEditorScreen.kt",
    ROOT / "ui/XiumiArticleLayoutScreen.kt",
]

for path in (MAIN, LAYOUT, MY, OFFICIAL, *RETIRED):
    if not path.is_file():
        raise SystemExit("Retired-page exclusion: required source missing: " + str(path))

# Keep these pages in GitHub; exclude them only from the generated APK workspace.
main = MAIN.read_text(encoding="utf-8")
main = re.sub(r"(?m)^import com\.shiwanju\.app\.ui\.(?:ArticleEditorScreen|XiumiArticleLayoutScreen)\n", "", main)
main = re.sub(r'(?m)^\s*(?:vm\.screen\s*==\s*)?"xiumi_article_layout"\s*->\s*XiumiArticleLayoutScreen\([^\n]*\n?', "", main)
main = re.sub(r'(?m)^\s*(?:vm\.screen\s*==\s*)?"xingtu_article_editor"\s*->\s*ArticleEditorScreen\([^\n]*\n?', "", main)
main = re.sub(r'(?m)^\s*vm\.screen\s*==\s*"xiumi_article_layout"\s*->\s*XiumiArticleLayoutScreen\([^\n]*\n?', "", main)
main = re.sub(r'(?m)^\s*vm\.screen\s*==\s*"xingtu_article_editor"\s*->\s*ArticleEditorScreen\([^\n]*\n?', "", main)
main = re.sub(r"(?m)^import .*HistoryArticlesPage.*\n", "", main)
main = re.sub(r"(?m)^[^\n]*HistoryArticlesPage[^\n]*\n?", "", main)
if "HistoryArticlesPage" in main or "ArticleEditorScreen" in main or "XiumiArticleLayoutScreen" in main:
    raise SystemExit("Retired editor references remain in MainActivity; refusing APK build")
MAIN.write_text(main, encoding="utf-8")

# Strip the temporary article-metadata dialog only from the generated APK source.
# Its full implementation remains in native-overlay/OfficialAccountPage.kt in GitHub.
official = OFFICIAL.read_text(encoding="utf-8")
official = official.replace("import android.content.ClipData\n", "")
official = official.replace("import android.content.ClipboardManager\n", "")
official = official.replace("    var showArticleInfo by remember { mutableStateOf(false) }\n", "")
official = official.replace('                    DropdownMenuItem(text = { Text("查看文章资料（临时）") }, onClick = { menu = false; showArticleInfo = true })\n', "")
dialog_start = official.find("    if (showArticleInfo) {")
dialog_end = official.find("    if (adding) AlertDialog(", dialog_start)
if dialog_start < 0 or dialog_end < 0:
    raise SystemExit("Temporary article-info dialog anchors not found in generated OfficialAccountPage.kt")
official = official[:dialog_start] + official[dialog_end:]
if "showArticleInfo" in official or "查看文章资料（临时）" in official:
    raise SystemExit("Temporary article-info dialog remains in generated APK source")
OFFICIAL.write_text(official, encoding="utf-8")

# Remove both legacy page launchers from the LayoutScreen top bar; keep Edit.
layout = LAYOUT.read_text(encoding="utf-8")
layout = re.sub(
    r'\s*IconButton\(\s*onClick\s*=\s*\{\s*vm\.navigateScreen\("xingtu_article_editor"\)\s*\}.*?contentDescription\s*=\s*"醒图文章编辑器".*?\n\s*\}\n',
    "\n", layout, count=1, flags=re.S
)
layout = re.sub(
    r'\s*IconButton\(\s*onClick\s*=\s*\{\s*vm\.navigateScreen\("xiumi_article_layout"\)\s*\}.*?contentDescription\s*=\s*"秀米式文章排版".*?\n\s*\}\n',
    "\n", layout, count=1, flags=re.S
)
layout = re.sub(r"(?m)^import androidx\.compose\.material\.icons\.outlined\.(?:PhotoCamera|Palette)\n", "", layout)
if "醒图文章编辑器" in layout or "秀米式文章排版" in layout:
    raise SystemExit("Retired editor buttons remain in LayoutScreen")
LAYOUT.write_text(layout, encoding="utf-8")

# History navigation is removed by the source-generation patches before this stage.
# Assert that no call sites remain, then remove the retired screen from the APK workspace.
my = MY.read_text(encoding="utf-8")
if "HistoryArticlesPage" in my or '"history_articles"' in my or "历史文章" in my:
    raise SystemExit("Retired history page references or entry remain in generated MyScreens.kt")
MY.write_text(my, encoding="utf-8")

for path in RETIRED:
    path.unlink()
print("APK-only exclusion complete: 历史文章、old 醒图 and 秀米 screens removed from build workspace; repository sources untouched.")
print("Removed 我的-page 历史文章 entry:", removed_history)
