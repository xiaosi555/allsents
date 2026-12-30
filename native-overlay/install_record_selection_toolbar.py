#!/usr/bin/env python3
"""Install the five supplied SVG record-selection actions consistently."""
from pathlib import Path

UI = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
screen = UI / "ReadestLibraryScreen.kt"
source = screen.read_text(encoding="utf-8")

helper = r'''
private data class RecordActionGlyph(val width: Float, val height: Float, val paths: List<String>)

private fun recordActionGlyph(key: String): RecordActionGlyph = when (key) {
    "cover" -> RecordActionGlyph(1228f, 1024f, listOf(
        "M1170.295467 569.480533v293.546667A160.904533 160.904533 0 0 1 1009.390933 1024H160.904533A160.904533 160.904533 0 0 1 0 863.095467V160.904533A160.904533 160.904533 0 0 1 160.904533 0h848.4864a160.904533 160.904533 0 0 1 160.904534 160.904533v408.576z m-87.790934-102.331733V160.904533a73.181867 73.181867 0 0 0-73.1136-73.1136H160.904533a73.181867 73.181867 0 0 0-73.1136 73.1136v472.405334a393.4208 393.4208 0 0 1 309.930667 86.016A482.850133 482.850133 0 0 1 848.418133 409.6c90.112 0 174.08 23.005867 234.018134 57.5488z m0 112.776533c-7.304533-11.400533-28.945067-29.696-59.869866-45.124266-46.967467-23.483467-106.9056-37.410133-174.148267-37.410134a395.127467 395.127467 0 0 0-370.8928 258.730667l-19.182933 52.906667a43.895467 43.895467 0 0 1-70.4512 17.954133 1426.773333 1426.773333 0 0 0-49.5616-42.734933 305.698133 305.698133 0 0 0-192.1024-67.447467c-19.797333 0-39.389867 1.8432-58.504534 5.5296v140.765867a73.1136 73.1136 0 0 0 73.1136 73.1136h848.4864a73.045333 73.045333 0 0 0 73.1136-73.1136V579.925333zM321.809067 468.104533a131.6864 131.6864 0 1 1 0-263.304533 131.6864 131.6864 0 0 1 0 263.304533z m0-87.790933a43.895467 43.895467 0 1 0 0-87.722667 43.895467 43.895467 0 0 0 0 87.722667z"
    ))
    "pin" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M565.37088 212.224l341.0432 304.46592c17.99168 20.93056 21.93408 49.50016 10.45504 74.57792-11.4688 25.088-35.76832 40.6016-63.32416 40.6016H728.4736v212.48C728.4736 903.8336 679.9872 952.32 620.48256 952.32h-215.9616c-59.4944 0-107.9808-48.47616-107.9808-107.9808V631.87968H171.45856c-27.55584 0-51.85536-15.53408-63.32416-40.61184-11.4688-25.088-7.53664-53.6576 10.45504-74.57792l341.0432-304.46592a69.70368 69.70368 0 0 1 52.86912-24.29952c20.35712 0 39.59808 8.88832 52.86912 24.29952zM368.52736 559.88224v284.4672a36.096 36.096 0 0 0 35.9936 35.98336h215.9616a36.096 36.096 0 0 0 35.9936-35.9936V559.88224h192.12288L512.50176 261.15072 176.40448 559.88224H368.5376zM896.84992 143.6672H128.1536A35.95264 35.95264 0 0 1 92.16 107.6736 35.95264 35.95264 0 0 1 128.1536 71.68h768.69632a35.95264 35.95264 0 0 1 35.9936 35.9936 35.95264 35.95264 0 0 1-35.9936 35.9936z"
    ))
    "group" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M0 416h860v80H0zM140 294h296a12 12 0 0 1 12 12v56a12 12 0 0 1-12 12H140a12 12 0 0 1-12-12v-56a12 12 0 0 1 12-12zM500 294h88a12 12 0 0 1 12 12v56a12 12 0 0 1-12 12h-88a12 12 0 0 1-12-12v-56a12 12 0 0 1 12-12z",
        "M700 944c44.112 0 80-35.888 80-80v-84h84c44.112 0 80-35.888 80-80V160c0-44.112-35.888-80-80-80H324c-44.112 0-80 35.888-80 80v84H160c-44.112 0-80 35.888-80 80v540c0 44.112 35.888 80 80 80h540m0 80H160c-88.366 0-160-71.634-160-160V324c0-88.366 71.634-160 160-160h4v-4c0-88.366 71.634-160 160-160h540c88.366 0 160 71.634 160 160v540c0 88.366-71.634 160-160 160h-4v4c0 88.366-71.634 160-160 160z",
        "M160 244c-44.112 0-80 35.888-80 80v540c0 44.112 35.888 80 80 80h540c44.112 0 80-35.888 80-80V324c0-44.112-35.888-80-80-80H160m0-80h540c88.366 0 160 71.634 160 160v540c0 88.366-71.634 160-160 160H160c-88.366 0-160-71.634-160-160V324c0-88.366 71.634-160 160-160z"
    ))
    "rename" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M585.1648 0v73.1648H146.2784c-40.3968 0-73.1136 32.768-73.1136 73.1136v731.4432c0 40.3968 32.768 73.1136 73.1136 73.1136h731.4432a73.1648 73.1648 0 0 0 73.1136-73.1136V438.784H1024v438.8864A146.2784 146.2784 0 0 1 877.7216 1024H146.2784A146.2784 146.2784 0 0 1 0 877.7216V146.2784A146.2784 146.2784 0 0 1 146.2784 0h438.8864z m-36.608 0h73.1648a36.5568 36.5568 0 1 1 0 73.1648h-73.1648a36.5568 36.5568 0 1 1 0-73.1648z m438.8864 365.7216c20.1728 0 36.5568 16.384 36.5568 36.5568v73.1648a36.5568 36.5568 0 1 1-73.1648 0V402.2784c0-20.1728 16.384-36.5568 36.608-36.5568zM391.6288 594.7904L960.512 25.9072a36.5568 36.5568 0 1 1 51.712 51.712L443.2384 646.5024a36.5568 36.5568 0 0 1-51.712-51.712h0.1024z"
    ))
    else -> RecordActionGlyph(1024f, 1024f, listOf(
        "M766.694036 1024H257.305964a124.377505 124.377505 0 0 1-124.377505-124.377505V265.794729h54.166403v591.72598a124.377505 124.377505 0 0 0 124.377505 124.377506h401.055266a124.377505 124.377505 0 0 0 124.377505-124.377506V265.794729h54.166403v633.889955a124.377505 124.377505 0 0 1-124.377505 124.315316z",
        "M349.531884 265.794729h54.166403v608.70351h-54.166403z",
        "M620.301713 265.794729h54.166403v608.70351h-54.166403z",
        "M78.762055 108.332807h866.47589v54.166403H78.762055z",
        "M349.531884 0h324.936232v54.166403H349.531884z"
    ))
}

@Composable
private fun RecordManagementAction(
    icon: String, label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val glyph = remember(icon) { recordActionGlyph(icon) }
    val vector = remember(icon) {
        ImageVector.Builder(
            name = "RecordAction_$icon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = glyph.width,
            viewportHeight = glyph.height
        ).apply {
            glyph.paths.forEach { path ->
                addPath(pathData = PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
            }
        }.build()
    }
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(vector, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp,
            maxLines = 1, softWrap = false)
    }
}
'''

if "private fun recordActionGlyph(key: String)" not in source:
    anchor = "@OptIn(ExperimentalFoundationApi::class)\n@Composable\ninternal fun ReadestLibraryScreen"
    if anchor not in source:
        raise SystemExit("Readest screen composable insertion anchor missing")
    source = source.replace(anchor, helper + "\n" + anchor, 1)

marker = "    if (coverSource != null) {"
end = source.find(marker)
if end < 0:
    raise SystemExit("Readest cover dialog anchor missing")
start = source.rfind("        if (selectionMode) {", 0, end)
if start < 0:
    raise SystemExit("Shared selection toolbar anchor missing")
new_block = '''        if (selectionMode) {
            if (recordKind != null) {
                Surface(color = colors.surface, shadowElevation = 8.dp) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding()
                            .heightIn(min = 70.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        RecordManagementAction("cover", "封面", selectedBooks.isNotEmpty(),
                            { coverPicker.launch("image/*") }, Modifier.weight(1f))
                        RecordManagementAction("pin",
                            if (selectedBooks.isNotEmpty() && selectedBooks.all { it.pinned }) "取消置顶" else "置顶",
                            selectedBooks.isNotEmpty(), {
                                val pin = selectedBooks.any { !it.pinned }
                                onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(pinned = pin) else it })
                                selectedUris = emptySet()
                            }, Modifier.weight(1f))
                        RecordManagementAction("group", "分组", selectedBooks.isNotEmpty(),
                            { showGroupDialog = true }, Modifier.weight(1f))
                        RecordManagementAction("rename", "重命名", selectedBooks.size == 1, {
                            val id = selectedBooks.single().uri
                            renamingEntry = recordEntries.firstOrNull { it.id == id }
                        }, Modifier.weight(1f))
                        RecordManagementAction("delete", "删除", selectedBooks.isNotEmpty(),
                            { pendingRemoval = selectedBooks }, Modifier.weight(1f))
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

check = screen.read_text(encoding="utf-8")
for token in ('RecordManagementAction("cover", "封面"', 'RecordManagementAction("pin"', 'RecordManagementAction("group", "分组"', 'RecordManagementAction("rename", "重命名"', 'RecordManagementAction("delete", "删除"'):
    if token not in check:
        raise SystemExit("Record action verification failed: " + token)
print("Five supplied SVG record actions installed in the build source.")
