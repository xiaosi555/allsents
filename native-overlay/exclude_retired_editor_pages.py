from pathlib import Path
import re

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
MAIN = ROOT / "MainActivity.kt"
LAYOUT = ROOT / "ui/LayoutScreen.kt"
MY = ROOT / "ui/MyScreens.kt"
RETIRED = [
    ROOT / "ui/ArticleEditorScreen.kt",
    ROOT / "ui/XiumiArticleLayoutScreen.kt",
]

for path in (MAIN, LAYOUT, MY, *RETIRED):
    if not path.is_file():
        raise SystemExit("Retired-page exclusion: required source missing: " + str(path))

# The classic 醒图 page and standalone 秀米 page stay in the repository,
# but are removed from this generated APK workspace after all legacy patchers run.
main = MAIN.read_text(encoding="utf-8")
main = re.sub(r"(?m)^import com\\.shiwanju\\.app\\.ui\\.(?:ArticleEditorScreen|XiumiArticleLayoutScreen)\\n", "", main)
main = re.sub(r'(?m)^\\s*"xiumi_article_layout"\\s*->\\s*XiumiArticleLayoutScreen\\([^\\n]*\\n?', "", main)
main = re.sub(r'(?m)^\\s*"xingtu_article_editor"\\s*->\\s*ArticleEditorScreen\\([^\\n]*\\n?', "", main)
if "ArticleEditorScreen" in main or "XiumiArticleLayoutScreen" in main:
    raise SystemExit("Retired editor references remain in MainActivity; refusing APK build")
MAIN.write_text(main, encoding="utf-8")

# Remove both legacy page launchers from the LayoutScreen top bar; keep Edit.
layout = LAYOUT.read_text(encoding="utf-8")
layout = re.sub(
    r'\\s*IconButton\\(\\s*onClick\\s*=\\s*\\{\\s*vm\\.navigateScreen\\("xingtu_article_editor"\\)\\s*\\}.*?contentDescription\\s*=\\s*"醒图文章编辑器".*?\\n\\s*\\}\\n',
    "\\n", layout, count=1, flags=re.S
)
layout = re.sub(
    r'\\s*IconButton\\(\\s*onClick\\s*=\\s*\\{\\s*vm\\.navigateScreen\\("xiumi_article_layout"\\)\\s*\\}.*?contentDescription\\s*=\\s*"秀米式文章排版".*?\\n\\s*\\}\\n',
    "\\n", layout, count=1, flags=re.S
)
layout = re.sub(r"(?m)^import androidx\\.compose\\.material\\.icons\\.outlined\\.(?:PhotoCamera|Palette)\\n", "", layout)
if "醒图文章编辑器" in layout or "秀米式文章排版" in layout:
    raise SystemExit("Retired editor buttons remain in LayoutScreen")
LAYOUT.write_text(layout, encoding="utf-8")

# Remove the 我的-page history-articles entry, without deleting its screen/source.
my = MY.read_text(encoding="utf-8")
lines = my.splitlines(keepends=True)
kept = []
removed_history = 0
for line in lines:
    if "历史文章" in line and re.search(r"(?i)(row|item|entry|card|action|button|tile|link|option)", line):
        removed_history += 1
        continue
    kept.append(line)
my = "".join(kept)
if removed_history == 0 and "历史文章" in my:
    # Multi-line Compose row fallback: locate its nearest row/item-style call and
    # remove that balanced call (plus a trailing click lambda, when present).
    token = '"历史文章"'
    pos = my.find(token)
    candidates = list(re.finditer(r"(?m)^\\s*([A-Z][A-Za-z0-9_]*(?:Row|Item|Entry|Card|Action|Button|Tile|Link|Option))\\s*\\(", my[:pos]))
    if candidates:
        call = candidates[-1]
        open_pos = my.find("(", call.start())
        depth = 0
        close_pos = -1
        in_string = False
        escaped = False
        for i in range(open_pos, len(my)):
            ch = my[i]
            if in_string:
                if escaped: escaped = False
                elif ch == "\\\\": escaped = True
                elif ch == '"': in_string = False
                continue
            if ch == '"': in_string = True
            elif ch == "(": depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    close_pos = i + 1
                    break
        if close_pos > 0:
            tail = close_pos
            while tail < len(my) and my[tail] in " \\t\\r\\n": tail += 1
            if tail < len(my) and my[tail] == "{":
                depth = 0
                in_string = False
                escaped = False
                for i in range(tail, len(my)):
                    ch = my[i]
                    if in_string:
                        if escaped: escaped = False
                        elif ch == "\\\\": escaped = True
                        elif ch == '"': in_string = False
                        continue
                    if ch == '"': in_string = True
                    elif ch == "{": depth += 1
                    elif ch == "}":
                        depth -= 1
                        if depth == 0:
                            close_pos = i + 1
                            break
            line_start = my.rfind("\\n", 0, call.start()) + 1
            line_end = my.find("\\n", close_pos)
            if line_end < 0: line_end = len(my)
            my = my[:line_start] + my[line_end + (1 if line_end < len(my) else 0):]
            removed_history = 1
if removed_history == 0 and "历史文章" in my:
    raise SystemExit("Could not safely remove the 我的-page 历史文章 entry; inspect MyScreens.kt")
MY.write_text(my, encoding="utf-8")

for path in RETIRED:
    path.unlink()
print("APK-only exclusion complete: old 醒图 and 秀米 screens removed from build workspace; repository sources untouched.")
print("Removed 我的-page 历史文章 entry:", removed_history)
