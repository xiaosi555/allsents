#!/usr/bin/env python3
"""Install record-only shared components without rewriting the original Readest bookshelf."""
from pathlib import Path
import shutil

UI = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
OVERLAY = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui")

component_source = OVERLAY / "RecordLibraryComponents.kt"
if not component_source.is_file():
    raise SystemExit(f"Missing shared record-library components: {component_source}")
shutil.copy2(component_source, UI / "RecordLibraryComponents.kt")

# The deploy archive may contain an older RecordLibraryPages.kt without Image.
# Install the maintained overlay explicitly and verify the Compose Image import.
pages_source = OVERLAY / "RecordLibraryPages.kt"
if not pages_source.is_file():
    raise SystemExit(f"Missing record-library pages: {pages_source}")
pages = pages_source.read_text(encoding="utf-8")
image_import = "import androidx.compose.foundation.Image"
if image_import not in pages.splitlines():
    raise SystemExit("RecordLibraryPages.kt missing Compose Image import")
shutil.copy2(pages_source, UI / "RecordLibraryPages.kt")
installed_pages = (UI / "RecordLibraryPages.kt").read_text(encoding="utf-8")
if image_import not in installed_pages.splitlines():
    raise SystemExit("RecordLibraryPages.kt Image import was not installed")


screen = UI / "ReadestLibraryScreen.kt"
source = screen.read_text(encoding="utf-8")
# Readest must retain its own original search, grid, empty state and cover ratio.
required = (
    "// WeRead bookshelf search strip",
    "搜索书名或作者",
    "LazyVerticalGrid(",
    "GridCells.Fixed(3)",
    "开启阅读",
    "从设备选择文件导入",
    ".aspectRatio(.69f)",
)
for marker in required:
    if marker not in source:
        raise SystemExit("Original Readest bookshelf marker missing: " + marker)
for forbidden in ("RecordLibrarySearchBar(", "RecordLibraryGrid(", "RecordLibraryEmptyState("):
    if forbidden in source:
        raise SystemExit("Record-only component unexpectedly wired into Readest: " + forbidden)
if 'if (recordKind != null && activeGroup == null)' not in source:
    raise SystemExit("Record add card must remain conditional and absent from original reading")
for marker in ("recordKind: String? = null", "recordEntries: List<RecordLibraryEntry> = emptyList()", "ReadestWeReadGridBookItem("):
    if marker not in source:
        raise SystemExit("Shared Readest library adapter missing: " + marker)
for marker in ("ReadestLibraryScreen(", "recordKind = kind", "additionalGroups = RecordLibraryStore.groups(context, kind)"):
    if marker not in installed_pages:
        raise SystemExit("Record library not connected to Readest: " + marker)
print("Original Readest bookshelf and shared record adapters verified.")
