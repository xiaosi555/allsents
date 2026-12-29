#!/usr/bin/env python3
from pathlib import Path
import re, shutil

root = Path(".")
base = root / "source/ShiWanJu-Android/app/src/main"
ui = base / "java/com/shiwanju/app/ui"
ui.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "native-overlay/app/src/main/java/com/shiwanju/app/ui/AppLineIcons.kt", ui / "AppLineIcons.kt")

def patch(path, transform):
    p = ui / path
    if not p.is_file():
        print("WARN: icon target missing:", path)
        return
    s = p.read_text(encoding="utf-8")
    updated = transform(s)
    if updated != s:
        p.write_text(updated, encoding="utf-8")
        print("Applied global line icons:", path)

def home(s):
    start = s.find("private val homeLinePaths = mapOf(")
    end = s.find("private fun homeLayoutPreviewImage", start)
    if start < 0 or end < 0:
        if "appLineIconVector(name)" not in s:
            raise SystemExit("Home line icon block not found")
    else:
        s = s[:start] + '''private fun homeLineIcon(name: String): ImageVector = appLineIconVector(name)

''' + s[end:]

    # Home follows the app appearance setting. Keep the image carousel and
    # its colorful feature cards intact, but adapt every surrounding surface.
    replacements = [
        ("Column(Modifier.fillMaxSize().background(Color.Black)) {",
         "Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {"),
        ("0.68f to Color(0xCC000000),",
         "0.68f to if (AppColors.IsDark) Color(0xCC000000) else Color(0xCCF7F8F9),"),
        ("0.88f to Color(0xF5000000),",
         "0.88f to if (AppColors.IsDark) Color(0xF5000000) else Color(0xF5F7F8F9),"),
        ("1f to Color(0xFF000000)",
         "1f to AppColors.MyBg"),
        (".background(Color.White.copy(alpha = 0.28f))",
         ".background(if (AppColors.IsDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.18f))"),
        (".background(Color.White.copy(alpha = 0.20f))",
         ".background(if (AppColors.IsDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.12f))"),
        ('tint = Color.White,',
         'tint = if (AppColors.IsDark) Color.White else Color(0xFF202124),'),
        ('color = Color.White.copy(alpha = 0.68f),',
         'color = if (AppColors.IsDark) Color.White.copy(alpha = 0.68f) else Color(0xFF202124),'),
    ]
    for old, new in replacements:
        if old in s:
            s = s.replace(old, new, 1)
        elif new not in s:
            # Homepage overlay may already use newer theme-aware gradient code.
            # In that case the legacy black gradient anchors are obsolete:
            # gradientBase already resolves to the active theme and the final
            # stop already uses AppColors.MyBg.
            if old.startswith(".background(Color.White.copy(alpha = "):
                print("Homepage theme anchor already updated or absent; skip:", old)
                continue
            # This text-contrast anchor was removed by a later homepage layout
            # revision. Its absence is expected; do not fail the entire build.
            if old == "color = Color.White.copy(alpha = 0.68f),":
                print("Homepage optional legacy text-color anchor absent; skip:", old)
                continue
            if old in (
                "0.68f to Color(0xCC000000),",
                "0.88f to Color(0xF5000000),",
                "1f to Color(0xFF000000)",
            ) and (
                "val gradientBase = if (AppColors.IsDark) Color.Black else AppColors.MyBg" in s
                or ("val gradientBase = AppColors.MyBg" in s and "val gradientStops = when" in s)
            ):
                print("Homepage gradient already uses layered theme-aware stops; skip legacy anchor:", old)
                continue
            raise SystemExit("Homepage theme anchor missing: " + old)
    return s

patch("HomeHubScreen.kt", home)

replacements = {
    "ReadestReaderChrome.kt": {
        "ArrowBack":"back", "BookmarkBorder":"bookmark-outline", "Bookmark":"bookmark",
        "FormatListBulleted":"list", "MoreVert":"more", "Search":"search", "Palette":"palette",
        "TextFields":"font", "Tune":"tune", "Headphones":"headphones", "NoteAlt":"note", "Info":"info"
    },
    "ReadestFooterPanel.kt": {"Close":"close"},
    "ReadestReaderSettingsPanels.kt": {
        "PlayArrow":"play", "Pause":"pause", "Stop":"stop", "Timer":"timer",
        "ChevronRight":"chevron-right", "BookmarkBorder":"bookmark-outline", "FirstPage":"first-page",
        "Headphones":"headphones", "TextFields":"font", "NavigateBefore":"chevron-left",
        "NavigateNext":"chevron-right", "SkipPrevious":"previous", "SkipNext":"next"
    },
    "ReadestSidePanel.kt": {
        "ArrowBack":"back", "BookmarkBorder":"bookmark-outline", "Close":"close",
        "ChevronRight":"chevron-right", "ExpandMore":"chevron-down", "DeleteOutline":"delete",
        "FormatListBulleted":"list", "NoteAlt":"note", "Search":"search"
    },
    "RecordLibraryComponents.kt": {"Search":"search", "Close":"close", "AddCircleOutline":"plus"},
    "ReadestLibraryScreen.kt": {
        "Search":"search", "Close":"close", "AddCircleOutline":"plus", "CheckCircleOutline":"check",
        "Sort":"sort", "Check":"check", "MenuBook":"book", "Add":"plus", "DeleteOutline":"delete",
        "MoreVert":"more"
    },
    "UnifiedBackButton.kt": {"ArrowBack":"back"},
"ArticleEditorScreen.kt": {"ArrowBack":"back", "Undo":"undo", "Redo":"redo", "Check":"check", "Close":"close"},
    "HistoryArticlesPage.kt": {"ArrowBack":"back", "Search":"search", "MoreHoriz":"more", "Refresh":"refresh"},
    "OfficialAccountPage.kt": {"ArrowBack":"back", "Search":"search", "MoreHoriz":"more", "Star":"bookmark"},
    "ReaderLibraryPage.kt": {"ErrorOutline":"info", "ArrowBack":"back", "Search":"search", "GridView":"grid", "ViewList":"list", "Close":"close", "Add":"plus", "MenuBook":"book", "DeleteOutline":"delete", "ChevronRight":"chevron-right"},
    "ReaderReadingPage.kt": {"ArrowBack":"back", "BookmarkAdd":"bookmark", "Search":"search", "FormatListBulleted":"list", "Tune":"tune", "Close":"close", "ChevronRight":"chevron-right", "ExpandMore":"chevron-down", "DeleteOutline":"delete", "EditNote":"note", "ChevronLeft":"chevron-left", "ArrowDropDown":"chevron-down", "PlayArrow":"play", "Stop":"stop", "Palette":"palette", "ShowChart":"grid", "TextFields":"font", "Headphones":"headphones"},
    "ReadestFixedLayoutScreen.kt": {"ArrowBack":"back", "MenuBook":"book", "ChevronLeft":"chevron-left", "ChevronRight":"chevron-right"},
    "ReadestReaderScreen.kt": {"ContentCopy":"note", "DeleteOutline":"delete", "EditNote":"note", "Search":"search", "MenuBook":"book", "Translate":"translate", "Headphones":"headphones", "Build":"settings", "Check":"check"},
    "ThemeSettings.kt": {"Palette":"palette", "Contrast":"brightness", "Widgets":"grid"},
    "XiumiArticleLayoutScreen.kt": {"ArrowBack":"back"}
}
for path, mapping in replacements.items():
    def transform(s, mapping=mapping):
        for old, key in mapping.items():
            s = re.sub(r"Icons\.(?:Outlined|Filled|Rounded|Default)\." + re.escape(old) + r"\b", 'appLineIconVector("' + key + '")', s)
        if "appLineIconVector(" in s and "import androidx.compose.ui.graphics.vector.ImageVector" not in s and path == "UnifiedBackButton.kt":
            pass
        return s
    patch(path, transform)

# Apply the same semantic glyph map to every UI Kotlin file, not only the
# explicitly listed screens. Only Material icon references are replaced;
# brand marks, user images, decorative assets and content artwork stay intact.
global_icons = {}
for mapping in replacements.values():
    global_icons.update(mapping)

unmapped = set()
for kotlin_file in ui.glob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    def replace_icon(match):
        name = match.group(1)
        key = global_icons.get(name)
        if key:
            return 'appLineIconVector("' + key + '")'
        unmapped.add(name)
        return match.group(0)
    updated = re.sub(r"Icons\.(?:Outlined|Filled|Rounded|Default)\.(\w+)", replace_icon, source)
    if updated != source:
        kotlin_file.write_text(updated, encoding="utf-8")
        print("Applied global line icons:", kotlin_file.name)

if unmapped:
    print("Unmapped Material icon names requiring semantic review:", ", ".join(sorted(unmapped)))

print("Global UI icon layer installed; page geometry and click handlers retained.")
