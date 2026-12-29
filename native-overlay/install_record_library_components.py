#!/usr/bin/env python3
from pathlib import Path
import shutil
import re

ROOT = Path(".")
UI = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"
OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui"

component_source = OVERLAY / "RecordLibraryComponents.kt"
component_target = UI / "RecordLibraryComponents.kt"
if not component_source.is_file():
    raise SystemExit(f"Missing shared record-library components: {component_source}")
shutil.copy2(component_source, component_target)

screen = UI / "ReadestLibraryScreen.kt"
source = screen.read_text(encoding="utf-8")

search_start = source.find("        // WeRead bookshelf search strip")
search_end = source.find("\n\n        if (books.isNotEmpty() && selectionMode)", search_start)
if search_start < 0 or search_end < 0:
    if "RecordLibrarySearchBar(" not in source:
        raise SystemExit("Readest search-bar extraction anchors not found")
else:
    replacement = '''        RecordLibrarySearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "搜索书名或作者",
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp),
            containerColor = searchSurface,
            trailingContent = {
                Box(Modifier.width(1.dp).fillMaxHeight(.58f).background(colors.outlineVariant))
                TextButton(
                    onClick = onOpenOfficial,
                    contentPadding = PaddingValues(horizontal = 17.dp, vertical = 0.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)
                ) { Text("拾万句", fontSize = 15.sp, fontWeight = FontWeight.Medium) }
            }
        )'''
    source = source[:search_start] + replacement + source[search_end:]

# Move the no-results presentation into the common grid so the add card is always
# the first cell, including on a completely empty bookshelf.
if "        if (filtered.isEmpty()) {" in source:
    start = source.index("        if (filtered.isEmpty()) {")
    marker = source.find("        } else {\n            val visibleBooks", start)
    if marker < 0:
        raise SystemExit("Readest empty-state/grid boundary not found")
    source = source[:start] + "        val visibleBooks" + source[marker + len("        } else {\n            val visibleBooks"):]
    closing = "\n            }\n        }\n\n        if (selectionMode)"
    if closing not in source:
        raise SystemExit("Readest grid wrapper boundary not found")
    source = source.replace(closing, "\n            }\n\n        if (selectionMode)", 1)

grid_anchor = '''            ) {
                // Folders are first-class grid items: one folder occupies exactly one book-cover cell.'''
if "RecordLibraryAddCard(" not in source:
    if grid_anchor not in source:
        raise SystemExit("Readest grid insertion anchor not found")
    insertion = '''            ) {
                item(key = "readest-add-card") {
                    RecordLibraryAddCard(title = "导入书籍", onClick = onImport)
                }
                if (filtered.isEmpty()) {
                    item(key = "readest-empty-state", span = { GridItemSpan(maxLineSpan) }) {
                        RecordLibraryEmptyState(
                            imageVector = libraryReadingIcon,
                            title = if (books.isEmpty()) "开启阅读" else "没有找到相关书籍",
                            subtitle = if (books.isEmpty()) "从设备选择文件导入" else "试试其他书名或文件格式。",
                            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                            titleSize = if (books.isEmpty()) 24.sp else 18.sp
                        )
                    }
                }
                // Folders are first-class grid items: one folder occupies exactly one book-cover cell.'''
    source = source.replace(grid_anchor, insertion, 1)

if "RecordLibraryGrid(" not in source:
    grid_start = """            LazyVerticalGrid(
                columns = GridCells.Fixed(3),"""
    grid_replacement = """            RecordLibraryGrid("""
    if grid_start not in source:
        raise SystemExit("Readest shared three-column grid anchor not found")
    source = source.replace(grid_start, grid_replacement, 1)
    source = source.replace(
        "horizontalArrangement = Arrangement.spacedBy(18.dp),\\n                verticalArrangement = Arrangement.spacedBy(20.dp)",
        "horizontalSpacing = 18.dp,\\n                verticalSpacing = 20.dp",
        1
    )

if "RecordLibraryGrid(" in source:
    grid_call = source.find("RecordLibraryGrid(")
    grid_end = source.find(") {", grid_call)
    if grid_call >= 0 and grid_end > grid_call:
        call = source[grid_call:grid_end]
        call = re.sub(r"horizontalArrangement\\s*=\\s*Arrangement\\.spacedBy\\(18\\.dp\\),?", "horizontalSpacing = 18.dp,", call, count=1)
        call = re.sub(r"verticalArrangement\\s*=\\s*Arrangement\\.spacedBy\\(20\\.dp\\),?", "verticalSpacing = 20.dp", call, count=1)
        source = source[:grid_call] + call + source[grid_end:]
    source = re.sub(
        r"horizontalArrangement\\s*=\\s*Arrangement\\.spacedBy\\(18\\.dp\\),",
        "horizontalSpacing = 18.dp,",
        source,
        count=1
    )
    source = re.sub(
        r"verticalArrangement\\s*=\\s*Arrangement\\.spacedBy\\(20\\.dp\\)",
        "verticalSpacing = 20.dp",
        source,
        count=1
    )

source = source.replace(".aspectRatio(.69f)", ".aspectRatio(RECORD_LIBRARY_COVER_ASPECT_RATIO)")
source = source.replace("coverAspectRatio = 0.69f", "coverAspectRatio = RECORD_LIBRARY_COVER_ASPECT_RATIO")
screen.write_text(source, encoding="utf-8")

# Guard against accidental partial extraction or duplicate insertion.
verified = screen.read_text(encoding="utf-8")
for required in ("RecordLibrarySearchBar(", "RecordLibraryGrid(", "RecordLibraryAddCard(", "RecordLibraryEmptyState(", "RECORD_LIBRARY_COVER_ASPECT_RATIO"):
    if required not in verified:
        raise SystemExit("Readest shared-component integration verification failed: " + required)
if verified.count("RecordLibraryAddCard(") != 1:
    raise SystemExit("Readest add-card must be installed exactly once")
print("Shared record-library components installed and wired into Readest.")
