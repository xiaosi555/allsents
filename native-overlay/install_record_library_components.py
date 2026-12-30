#!/usr/bin/env python3
"""Install record-only shared components without rewriting the original Readest bookshelf."""
from pathlib import Path
import shutil
import re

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

# Wire record-specific rename and delete actions into the shared selection toolbar.
screen = UI / "ReadestLibraryScreen.kt"
source = screen.read_text(encoding="utf-8")

def replace_once(old, new, label):
    global source
    # Only treat the patch as already installed when its exact old anchor is
    # absent. A similar fragment elsewhere in the screen must not suppress it.
    if old not in source:
        if new in source:
            return
        raise SystemExit("Readest record action patch anchor missing: " + label)
    source = source.replace(old, new, 1)

replace_once(
    '    var pendingRemoval by remember { mutableStateOf<List<ReadestBook>>(emptyList()) }\n',
    '    var pendingRemoval by remember { mutableStateOf<List<ReadestBook>>(emptyList()) }\n'
    '    var renamingEntry by remember { mutableStateOf<RecordLibraryEntry?>(null) }\n',
    "rename state"
)
replace_once(
    '            coverSource != null || selectionMode || activeGroup != null\n',
    '            coverSource != null || renamingEntry != null || selectionMode || activeGroup != null\n',
    "back handler enabled"
)
replace_once(
    '            coverSource != null -> coverSource = null\n',
    '            coverSource != null -> coverSource = null\n'
    '            renamingEntry != null -> renamingEntry = null\n',
    "back handler branch"
)
replace_once(
    '                    TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { showGroupDialog = true }) {\n'
    '                        Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(4.dp)); Text("分组")\n'
    '                    }\n',
    '                    TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { showGroupDialog = true }) {\n'
    '                        Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(4.dp)); Text("分组")\n'
    '                    }\n'
    '                    if (recordKind != null && selectedBooks.size == 1) {\n'
    '                        TextButton(onClick = {\n'
    '                            val id = selectedBooks.single().uri\n'
    '                            renamingEntry = recordEntries.firstOrNull { it.id == id }\n'
    '                        }) { Text("重命名") }\n'
    '                    }\n',
    "rename toolbar action"
)
replace_once(
    '    if (pendingRemoval.isNotEmpty()) {\n',
    '    renamingEntry?.let { entry ->\n'
    '        RecordLibraryRenameDialog(\n'
    '            entry = entry,\n'
    '            onDismiss = { renamingEntry = null },\n'
    '            onSave = { title ->\n'
    '                val exists = books.any { it.uri == entry.id }\n'
    '                if (!exists) false else {\n'
    '                    onUpdateBooks(books.map { book -> if (book.uri == entry.id) book.copy(title = title) else book })\n'
    '                    selectedUris = emptySet()\n'
    '                    true\n'
    '                }\n'
    '            }\n'
    '        )\n'
    '    }\n'
    '\n'
    '    if (pendingRemoval.isNotEmpty()) {\n',
    "rename dialog"
)
replace_once(
    '            title = { Text(if (pendingRemoval.size == 1) "移除这本书？" else "批量移除书籍？") },\n'
    '            text = {\n'
    '                Text(if (pendingRemoval.size == 1) "“${pendingRemoval.first().title}”将从阅读列表移除，原始文件不会删除。"\n'
    '                    else "将从阅读列表移除 ${pendingRemoval.size} 本书，原始文件不会删除。")\n'
    '            },\n',
    '            title = { Text(if (recordKind != null) RecordLibraryStore.deleteTitle(recordKind, pendingRemoval.size)\n'
    '                else if (pendingRemoval.size == 1) "移除这本书？" else "批量移除书籍？") },\n'
    '            text = {\n'
    '                Text(if (recordKind != null) when (recordKind) {\n'
    '                    "article" -> if (pendingRemoval.size == 1) "删除后，该文章将从文章记录中移除。" else "删除后，选中的文章将从文章记录中移除。"\n'
    '                    "text" -> if (pendingRemoval.size == 1) "删除后，该文案将从文案记录中移除。" else "删除后，选中的文案将从文案记录中移除。"\n'
    '                    "read" -> if (pendingRemoval.size == 1) "删除后，该阅读记录将被移除。" else "删除后，选中的阅读记录将被移除。"\n'
    '                    else -> "删除后，选中的记录将被移除。"\n'
    '                } else if (pendingRemoval.size == 1) "“${pendingRemoval.first().title}”将从阅读列表移除，原始文件不会删除。"\n'
    '                    else "将从阅读列表移除 ${pendingRemoval.size} 本书，原始文件不会删除。")\n'
    '            },\n',
    "semantic delete copy"
)
replace_once(
    '                }, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) { Text("确认移除") }\n',
    '                }, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {\n'
    '                    Text(if (recordKind != null) "删除" else "确认移除")\n'
    '                }\n',
    "semantic delete button"
)
# Match the delete action by its semantic structure, not a whitespace-sensitive
# full source snippet. Earlier failures came from the packaged Readest screen
# differing slightly from the inspected artifact at this workflow step.
delete_toolbar_pattern = re.compile(
    r'(?P<prefix>TextButton\\(\\s*enabled\\s*=\\s*selectedBooks\\.isNotEmpty\\(\\)\\s*,'
    r'\\s*onClick\\s*=\\s*\\{\\s*pendingRemoval\\s*=\\s*selectedBooks\\s*\\}\\s*,'
    r'\\s*colors\\s*=\\s*ButtonDefaults\\.textButtonColors\\(contentColor\\s*=\\s*colors\\.error\\)\\s*\\)\\s*\\{)'
    r'(?P<body>.*?)'
    r'(?P<close>\\n\\s*\\})',
    re.DOTALL,
)
match = delete_toolbar_pattern.search(source)
if match:
    body = match.group("body")
    if 'Text(if (recordKind != null) "删除" else "移除")' not in body:
        indent = re.search(r'\\n(\\s*)\\S', body)
        inner = (indent.group(1) if indent else "                        ")
        new_body = (
            "\\n" + inner + 'if (recordKind == null) { Icon(appLineIconVector("delete"), null); Spacer(Modifier.width(4.dp)) }'
            + "\\n" + inner + 'Text(if (recordKind != null) "删除" else "移除")'
        )
        source = source[:match.start("body")] + new_body + source[match.end("body"):]
elif 'Text(if (recordKind != null) "删除" else "移除")' not in source:
    # Emit a focused excerpt to make any future mismatch diagnosable.
    marker = source.find("pendingRemoval = selectedBooks")
    excerpt = source[max(0, marker - 500):marker + 900] if marker >= 0 else source[-1800:]
    raise SystemExit("Record delete toolbar structure not found. Actual source excerpt:\\n" + excerpt)
screen.write_text(source, encoding="utf-8")
print("Record selection toolbar rename and semantic delete dialogs installed.")

print("Original Readest bookshelf and shared record adapters verified.")
