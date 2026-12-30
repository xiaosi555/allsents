#!/usr/bin/env python3
"""Render the five record-selection actions as a consistent vertical icon/label dock."""
from pathlib import Path

UI = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
screen = UI / "ReadestLibraryScreen.kt"
icons = UI / "AppLineIcons.kt"

source = screen.read_text(encoding="utf-8")
marker = "    if (coverSource != null) {"
end = source.find(marker)
if end < 0:
    raise SystemExit("Readest cover dialog anchor missing")
start = source.rfind("        if (selectionMode) {", 0, end)
if start < 0:
    raise SystemExit("Shared selection toolbar anchor missing")

old_block = source[start:end]
if "Record selection vertical action dock" in old_block:
    print("Record selection vertical action dock already installed.")
else:
    new_block = '''        if (selectionMode) {
            if (recordKind != null) {
                // Record selection vertical action dock: same layout on 阅读、文章、文案、作图.
                Surface(color = colors.surface, shadowElevation = 8.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding()
                            .heightIn(min = 70.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val actionEnabled = selectedBooks.isNotEmpty()
                        val actionTint = if (actionEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = .38f)
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled) { coverPicker.launch("image/*") }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(appLineIconVector("image"), "封面", tint = actionTint, modifier = Modifier.size(22.dp))
                            Text("封面", fontSize = 11.sp, color = actionTint, maxLines = 1)
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled) {
                                    val pin = selectedBooks.any { !it.pinned }
                                    onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(pinned = pin) else it })
                                    selectedUris = emptySet()
                                }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(appLineIconVector("pin"), "置顶", tint = actionTint, modifier = Modifier.size(22.dp))
                            Text(if (selectedBooks.isNotEmpty() && selectedBooks.all { it.pinned }) "取消置顶" else "置顶",
                                fontSize = 11.sp, color = actionTint, maxLines = 1)
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled) { showGroupDialog = true }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(appLineIconVector("folder"), "分组", tint = actionTint, modifier = Modifier.size(22.dp))
                            Text("分组", fontSize = 11.sp, color = actionTint, maxLines = 1)
                        }
                        if (selectedBooks.size == 1) {
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val id = selectedBooks.single().uri
                                        renamingEntry = recordEntries.firstOrNull { it.id == id }
                                    }
                                    .padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(appLineIconVector("edit"), "重命名", tint = actionTint, modifier = Modifier.size(22.dp))
                                Text("重命名", fontSize = 11.sp, color = actionTint, maxLines = 1)
                            }
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = actionEnabled) { pendingRemoval = selectedBooks }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(appLineIconVector("delete"), "删除", tint = colors.error.copy(alpha = if (actionEnabled) 1f else .38f),
                                modifier = Modifier.size(22.dp))
                            Text("删除", fontSize = 11.sp,
                                color = colors.error.copy(alpha = if (actionEnabled) 1f else .38f), maxLines = 1)
                        }
                    }
                }
            } else {
                Surface(color = colors.surface, shadowElevation = 8.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { coverPicker.launch("image/*") }) {
                            Icon(Icons.Outlined.Image, null); Spacer(Modifier.width(4.dp)); Text("封面")
                        }
                        TextButton(enabled = selectedBooks.isNotEmpty(), onClick = {
                            val pin = selectedBooks.any { !it.pinned }
                            onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(pinned = pin) else it })
                            selectedUris = emptySet()
                        }) {
                            Icon(Icons.Outlined.PushPin, null); Spacer(Modifier.width(4.dp));
                            Text(if (selectedBooks.isNotEmpty() && selectedBooks.all { it.pinned }) "取消置顶" else "置顶")
                        }
                        TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { showGroupDialog = true }) {
                            Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(4.dp)); Text("分组")
                        }
                        TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { pendingRemoval = selectedBooks },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                            Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp)); Text("移除")
                        }
                    }
                }
            }
        }
    }

'''
    source = source[:start] + new_block + source[end:]
    screen.write_text(source, encoding="utf-8")

icon_source = icons.read_text(encoding="utf-8")
if '"pin" to listOf(' not in icon_source:
    anchor = '        "image" to listOf("M4 5H20V19H4Z", "M7 15L10 11L13 14L16 10L20 15", "M8 8H8.1"),\n'
    if anchor not in icon_source:
        raise SystemExit("AppLineIcons image icon anchor missing")
    icon_source = icon_source.replace(anchor, anchor +
        '        "pin" to listOf("M8 4H16L15 10L18 13V15H6V13L9 10Z", "M12 15V21"),\n'
        '        "folder" to listOf("M3.5 7H9L11 9H20.5V19H3.5Z"),\n', 1)
    icons.write_text(icon_source, encoding="utf-8")

check = screen.read_text(encoding="utf-8")
for token in ('"image"), "封面"', '"pin"), "置顶"', '"folder"), "分组"', '"edit"), "重命名"', '"delete"), "删除"'):
    if token not in check:
        raise SystemExit("Selection toolbar verification failed: " + token)
if check.count('modifier = Modifier.size(22.dp)') < 5:
    raise SystemExit("Selection toolbar icon size verification failed")
print("Record selection toolbar installed: 封面 → 置顶 → 分组 → 重命名 → 删除; 22dp icons, 11sp labels.")
