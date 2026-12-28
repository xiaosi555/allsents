#!/usr/bin/env python3
from pathlib import Path

project = Path("source/ShiWanJu-Android/app")
p = project / "src/main/java/com/shiwanju/app/ui/MyScreens.kt"
s = p.read_text(encoding="utf-8")

old_view = 'ThemeChip(if (grid) "列表" else "宫格", false, dark = false) { vm.setTextViewMode(if (grid) "list" else "grid") }'
new_view = 'MyTextControlIcon(if (grid) "list" else "grid", if (grid) "列表" else "宫格") { vm.setTextViewMode(if (grid) "list" else "grid") }'
old_sort = 'ThemeChip(if (sorting) "完成" else "排序", sorting, dark = false) { sorting = !sorting }'
new_sort = 'MyTextControlIcon(if (sorting) "done" else "sort", if (sorting) "完成" else "排序", selected = sorting) { sorting = !sorting }'
start = s.index("private fun TextsPage(")
end = s.index("\n@Composable", start)
section = s[start:end]
for old, new in [(old_view, new_view), (old_sort, new_sort)]:
    if section.count(old) != 1:
        raise SystemExit("My TextsPage control anchor missing or ambiguous: " + old)
    section = section.replace(old, new, 1)
s = s[:start] + section + s[end:]

helper = """
@Composable
private fun MyTextControlIcon(
    kind: String,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val icon = when (kind) {
        "grid" -> R.drawable.my_text_grid
        "list" -> R.drawable.my_text_list
        "sort" -> R.drawable.my_text_sort
        "done" -> R.drawable.my_text_done
        else -> error("Unknown text control icon: " + kind)
    }
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(icon),
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else AppColors.MyDim.copy(alpha = 0.68f),
            modifier = Modifier.size(24.dp)
        )
    }
}
"""
if "private fun MyTextControlIcon(" not in s:
    s += "\n" + helper

# Same 1024 viewport, 24dp rendered size and approximately 64-unit line weight.
# Grid geometry follows the supplied four rounded squares, with normalized 64-unit outlines.
grid = "M160 80H396Q476 80 476 160V396Q476 476 396 476H160Q80 476 80 396V160Q80 80 160 80ZM160 144Q144 144 144 160V396Q144 412 160 412H396Q412 412 412 396V160Q412 144 396 144ZM628 80H864Q944 80 944 160V396Q944 476 864 476H628Q548 476 548 396V160Q548 80 628 80ZM628 144Q612 144 612 160V396Q612 412 628 412H864Q880 412 880 396V160Q880 144 864 144ZM160 548H396Q476 548 476 628V864Q476 944 396 944H160Q80 944 80 864V628Q80 548 160 548ZM160 612Q144 612 144 628V864Q144 880 160 880H396Q412 880 412 864V628Q412 612 396 612ZM628 548H864Q944 548 944 628V864Q944 944 864 944H628Q548 944 548 864V628Q548 548 628 548ZM628 612Q612 612 612 628V864Q612 880 628 880H864Q880 880 880 864V628Q880 612 864 612Z"
list_paths = [
    "M909.061224 185.469388h-323.918367c-11.493878 0-20.897959-9.404082-20.897959-20.897959s9.404082-20.897959 20.897959-20.89796h323.918367c11.493878 0 20.897959 9.404082 20.89796 20.89796s-9.404082 20.897959-20.89796 20.897959zM909.061224 415.346939h-323.918367c-11.493878 0-20.897959-9.404082-20.897959-20.897959s9.404082-20.897959 20.897959-20.89796h323.918367c11.493878 0 20.897959 9.404082 20.89796 20.89796s-9.404082 20.897959-20.89796 20.897959z",
    "M909.061224 640h-323.918367c-11.493878 0-20.897959-9.404082-20.897959-20.897959s9.404082-20.897959 20.897959-20.897959h323.918367c11.493878 0 20.897959 9.404082 20.89796 20.897959s-9.404082 20.897959-20.89796 20.897959zM909.061224 869.877551h-323.918367c-11.493878 0-20.897959-9.404082-20.897959-20.897959s9.404082-20.897959 20.897959-20.897959h323.918367c11.493878 0 20.897959 9.404082 20.89796 20.897959s-9.404082 20.897959-20.89796 20.897959z",
    "M391.836735 470.204082H177.632653c-45.97551 0-83.591837-37.616327-83.591837-83.591837V172.408163c0-45.97551 37.616327-83.591837 83.591837-83.591836h214.204082c45.97551 0 83.591837 37.616327 83.591836 83.591836v214.204082c0 45.97551-37.616327 83.591837-83.591836 83.591837zM177.632653 130.612245c-22.987755 0-41.795918 18.808163-41.795918 41.795918v214.204082c0 22.987755 18.808163 41.795918 41.795918 41.795918h214.204082c22.987755 0 41.795918-18.808163 41.795918-41.795918V172.408163c0-22.987755-18.808163-41.795918-41.795918-41.795918H177.632653z",
    "M391.836735 924.734694H177.632653c-45.97551 0-83.591837-37.616327-83.591837-83.591837v-214.204081c0-45.97551 37.616327-83.591837 83.591837-83.591837h214.204082c45.97551 0 83.591837 37.616327 83.591836 83.591837v214.204081c0 45.97551-37.616327 83.591837-83.591836 83.591837zM177.632653 585.142857c-22.987755 0-41.795918 18.808163-41.795918 41.795919v214.204081c0 22.987755 18.808163 41.795918 41.795918 41.795919h214.204082c22.987755 0 41.795918-18.808163 41.795918-41.795919v-214.204081c0-22.987755-18.808163-41.795918-41.795918-41.795919H177.632653z"
]
sort = "M800.256 741.888l47.616-47.616a31.744 31.744 0 0 1 45.056 45.056l-102.4 102.4a31.744 31.744 0 0 1-54.272-22.528V204.8a32.256 32.256 0 0 1 64 0zM153.6 237.056a32.256 32.256 0 0 1 0-64h460.8a32.256 32.256 0 0 1 0 64zM153.6 544.256a32.256 32.256 0 0 1 0-64h460.8a32.256 32.256 0 0 1 0 64zM153.6 851.456a32.256 32.256 0 0 1 0-64h460.8a32.256 32.256 0 0 1 0 64z"
done = "M160 512L384 736L864 256"
icons = {
    "grid": [(grid, "")],
    "list": [(v, ' android:strokeColor="#FF000000" android:strokeWidth="22" android:strokeLineJoin="round"') for v in list_paths],
    "sort": [(sort, "")],
    "done": [(done, ' android:strokeColor="#FF000000" android:strokeWidth="64" android:strokeLineCap="round" android:strokeLineJoin="round"')]
}
out = project / "src/main/res/drawable"
out.mkdir(parents=True, exist_ok=True)
for name, paths in icons.items():
    xml = '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="1024" android:viewportHeight="1024">\n'
    for d, extra in paths:
        fill = "@android:color/transparent" if name == "done" else "#FF000000"
        xml += '    <path android:fillColor="' + fill + '" android:fillType="evenOdd"' + extra + ' android:pathData="' + d + '" />\n'
    xml += '</vector>\n'
    (out / ("my_text_" + name + ".xml")).write_text(xml, encoding="utf-8")

assert old_view not in section and old_sort not in section
assert s.count("MyTextControlIcon(") == 3
assert "vm.setTextViewMode(if (grid) \"list\" else \"grid\")" in s
assert "sorting = !sorting" in s
p.write_text(s, encoding="utf-8")
print("My TextsPage grid/list/sort controls replaced with theme-tinted 24dp icons; original callbacks preserved.")


# Remove only the trailing card chevrons on My Texts and My More.
s = p.read_text(encoding="utf-8")
row_head = "private fun ListRow(name: String, summary: String, onClick: () -> Unit) {"
if s.count(row_head) != 1:
    raise SystemExit("My ListRow signature missing or ambiguous")
s = s.replace(row_head, "private fun ListRow(name: String, summary: String, showArrow: Boolean = true, onClick: () -> Unit) {", 1)
row_start = s.index("private fun ListRow(")
row_end = s.index("\n}", row_start)
row = s[row_start:row_end]
arrow = next((line for line in row.splitlines() if 'Text("›"' in line), None)
if arrow is None:
    raise SystemExit("My ListRow chevron missing")
row = row.replace(arrow, '        if (showArrow) {\n' + arrow + '\n        } else {\n            Spacer(Modifier.padding(start = 7.dp))\n        }', 1)
s = s[:row_start] + row + s[row_end:]
s += """
@Composable
private fun ArrowlessListRow(name: String, summary: String, onClick: () -> Unit) {
    ListRow(name, summary, showArrow = false, onClick = onClick)
}
"""
for page in ("TextsPage", "MorePage"):
    start = s.index("private fun " + page + "(")
    end = s.index("\n}", start)
    part = s[start:end]
    if "ListRow(" not in part:
        raise SystemExit("No list cards in " + page)
    part = part.replace("ListRow(", "ArrowlessListRow(")
    s = s[:start] + part + s[end:]
assert s.count("showArrow: Boolean = true") == 1
assert s.count("showArrow = false") == 1
p.write_text(s, encoding="utf-8")
print("My Texts and More card chevrons removed; other pages unchanged.")

# Remove the six card arrows on the My root page only.
s = p.read_text(encoding="utf-8")
home_start = s.index("private fun HomePage(")
home_end = s.index("\n@Composable", home_start)
home = s[home_start:home_end]
for title in ("账号", "文案", "版式", "更多", "公众号", "备份"):
    needle = 'ListRow("' + title + '"'
    if home.count(needle) > 1:
        raise SystemExit("Duplicate My root card: " + title)
    home = home.replace(needle, 'ArrowlessListRow("' + title + '"')
s = s[:home_start] + home + s[home_end:]
group_start = s.index("private fun HomeGroupRow(")
group_end = s.index("\n}", group_start)
group = s[group_start:group_end]
arrows = [line for line in group.splitlines() if 'Text("›"' in line]
if len(arrows) != 1:
    raise SystemExit("My root grouped-card arrow anchor missing or ambiguous")
group = group.replace(arrows[0], "", 1)
s = s[:group_start] + group + s[group_end:]
if "ArrowlessListRow(" not in home or 'Text("›"' in group:
    raise SystemExit("My root arrow removal verification failed")
p.write_text(s, encoding="utf-8")
print("My root card arrows removed; profile header and other pages preserved.")
