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
for forbidden in ("RecordLibrarySearchBar(", "RecordLibraryGrid(", "RecordLibraryAddCard(", "RecordLibraryEmptyState("):
    if forbidden in source:
        raise SystemExit("Record-only component unexpectedly wired into Readest: " + forbidden)
print("Record-only shared components installed; original Readest bookshelf preserved.")
