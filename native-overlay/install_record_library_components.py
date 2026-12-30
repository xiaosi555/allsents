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

# Give the original Readest bookshelf page record-specific semantics without changing its import/open flow.
readest_page = UI / "ReadestLibraryPage.kt"
readest_page_source = readest_page.read_text(encoding="utf-8")
old_readest_call = '''            onOpenOfficial = { showOfficialPage = true }
        )'''
new_readest_call = '''            onOpenOfficial = { showOfficialPage = true },
            recordKind = "read",
            recordEntries = books.map { book ->
                RecordLibraryEntry(id = book.uri, title = book.title, subtitle = book.format, updatedAt = book.addedAt)
            }
        )'''
if old_readest_call in readest_page_source:
    readest_page_source = readest_page_source.replace(old_readest_call, new_readest_call, 1)
elif 'recordKind = "read"' not in readest_page_source:
    raise SystemExit("Readest homepage record adapter anchor missing.")
readest_page.write_text(readest_page_source, encoding="utf-8")

# Reading is an existing library, not a record-creation destination; keep its import card unchanged.
add_card_anchor = 'if (recordKind != null && activeGroup == null)'
if add_card_anchor in source:
    source = source.replace(add_card_anchor, 'if (recordKind != null && recordKind != "read" && activeGroup == null)', 1)
elif 'recordKind != "read" && activeGroup == null' not in source:
    raise SystemExit("Readest add-card condition anchor missing.")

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
    '            recordKind = recordKind,\n'
    '            onDismiss = { renamingEntry = null },\n'
    '            onSave = { title ->\n'
    '                val exists = books.any { it.uri == entry.id }\n'
    '                val duplicate = recordEntries.any { it.id != entry.id && it.title.trim() == title.trim() }\n'
    '                if (!exists || duplicate) false else {\n'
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
# Match the action by its stable click target. The packaged source uses
# Icons.Outlined.DeleteOutline (not appLineIconVector), so icon identity must
# not be part of the match.
toolbar_anchor = "TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { pendingRemoval = selectedBooks },"
toolbar_start = source.find(toolbar_anchor)
if toolbar_start < 0:
    raise SystemExit("Record delete toolbar click target missing. Source excerpt:\\n" + source[source.find("selectedBooks") - 500:source.find("selectedBooks") + 1600])
open_brace = source.find(") {", toolbar_start)
if open_brace < 0:
    raise SystemExit("Record delete toolbar opening block missing.")
body_start = open_brace + len(") {")
block_end = source.find("\n                    }", body_start)
if block_end < 0:
    raise SystemExit("Record delete toolbar closing block missing.")
body = source[body_start:block_end]
icon_prefix = 'Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp))'
if 'if (recordKind == null) { Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp)) }' in body:
    body = body.replace('if (recordKind == null) { Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp)) }', icon_prefix, 1)
elif 'if (recordKind == null) { Icon(appLineIconVector("delete"), null); Spacer(Modifier.width(4.dp)) }' in body:
    body = body.replace('if (recordKind == null) { Icon(appLineIconVector("delete"), null); Spacer(Modifier.width(4.dp)) }', 'Icon(appLineIconVector("delete"), null); Spacer(Modifier.width(4.dp))', 1)
elif 'Text(if (recordKind != null) "删除" else "移除")' not in body:
    body = '\n                        Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp))\n                        Text(if (recordKind != null) "删除" else "移除")'
source = source[:body_start] + body + source[block_end:]
# Keep the selection actions in the agreed semantic order: cover, pin, rename, delete, group.
group_line = next((line for line in source.splitlines(keepends=True)
    if "onClick = { showGroupDialog = true }" in line), None)
rename_start = source.find("                    if (recordKind != null && selectedBooks.size == 1) {")
delete_start = source.find("                    TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { pendingRemoval = selectedBooks },")
if group_line is not None and rename_start >= 0 and delete_start >= 0:
    group_start = source.find(group_line)
    group_end = source.find("\n                    }", group_start)
    rename_end = source.find("\n                    }", rename_start)
    delete_end = source.find("\n                    }", delete_start)
    if group_start >= 0 and group_end >= 0 and rename_end >= 0 and delete_end >= 0 and group_start < rename_start < delete_start:
        group_block = source[group_start:group_end + len("\n                    }")]
        rename_block = source[rename_start:rename_end + len("\n                    }")]
        delete_block = source[delete_start:delete_end + len("\n                    }")]
        span_end = delete_end + len("\n                    }")
        source = source[:group_start] + rename_block + "\n" + delete_block + "\n" + group_block + source[span_end:]
screen.write_text(source, encoding="utf-8")
print("Record selection toolbar rename and semantic delete dialogs installed.")


# Connect the shared text-record ID to the actual text editor route.
main_activity = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/MainActivity.kt")
main_source = main_activity.read_text(encoding="utf-8")
old_route = '''                        vm.screen == "copy_record_home" -> TextRecordHomeScreen(
                            vm,
                            onBack = { vm.goBackLevel() },
                            onAdd = { RecordLibraryStore.beginTextRecord(this@MainActivity, vm.ui.copyLines); vm.navigateScreen("layout") }
                        )'''
new_route = '''                        vm.screen == "copy_record_home" -> TextRecordHomeScreen(
                            vm,
                            onBack = { vm.goBackLevel() },
                            onAdd = { RecordLibraryStore.beginTextRecord(this@MainActivity, vm.ui.copyLines); vm.navigateScreen("layout") },
                            onOpen = { entry ->
                                RecordLibraryStore.openTextRecord(this@MainActivity, entry.id)?.let { lines ->
                                    vm.loadCopyRecord(lines)
                                    vm.navigateScreen("layout")
                                }
                            }
                        )'''
if old_route in main_source:
    main_source = main_source.replace(old_route, new_route, 1)
elif 'onOpen = { entry ->' not in main_source[main_source.find('vm.screen == "copy_record_home"'):main_source.find('vm.screen == "article_record_home"')]:
    raise SystemExit("Text record home route anchor missing.")
main_activity.write_text(main_source, encoding="utf-8")

view_model = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/AppViewModel.kt")
vm_source = view_model.read_text(encoding="utf-8")
vm_anchor = '    fun switchTab(tab: String) { updateUiQuiet { copy(tab = tab) } }'
vm_method = '    fun loadCopyRecord(lines: List<String>) = updateUi { copy(copyLines = lines) }'
if vm_method not in vm_source:
    if vm_anchor not in vm_source:
        raise SystemExit("AppViewModel text-record loading anchor missing.")
    vm_source = vm_source.replace(vm_anchor, vm_method + "\n" + vm_anchor, 1)
view_model.write_text(vm_source, encoding="utf-8")
print("Text record home now opens the same stored record ID in the text editor.")

print("Original Readest bookshelf and shared record adapters verified.")
