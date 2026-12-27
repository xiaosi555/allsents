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
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(28.dp)
        )
    }
}
"""
if "private fun MyTextControlIcon(" not in s:
    s += "\n" + helper

# All four controls use 28dp; normalize list to the grid's 960-unit optical footprint.
# Grid geometry follows the supplied four rounded squares, with normalized 64-unit outlines.
grid = "M112 32H348Q428 32 428 112V348Q428 428 348 428H112Q32 428 32 348V112Q32 32 112 32ZM112 96Q96 96 96 112V348Q96 364 112 364H348Q364 364 364 348V112Q364 96 348 96ZM676 32H912Q992 32 992 112V348Q992 428 912 428H676Q596 428 596 348V112Q596 32 676 32ZM676 96Q660 96 660 112V348Q660 364 676 364H912Q928 364 928 348V112Q928 96 912 96ZM112 596H348Q428 596 428 676V912Q428 992 348 992H112Q32 992 32 912V676Q32 596 112 596ZM112 660Q96 660 96 676V912Q96 928 112 928H348Q364 928 364 912V676Q364 660 348 660ZM676 596H912Q992 596 992 676V912Q992 992 912 992H676Q596 992 596 912V676Q596 596 676 596ZM676 660Q660 660 660 676V912Q660 928 676 928H912Q928 928 928 912V676Q928 660 912 660Z"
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
    "list": [(v, ' android:strokeColor="#FF000000" android:strokeWidth="56" android:strokeLineJoin="round"') for v in list_paths],
    "sort": [(sort, "")],
    "done": [(done, ' android:strokeColor="#FF000000" android:strokeWidth="64" android:strokeLineCap="round" android:strokeLineJoin="round"')]
}
out = project / "src/main/res/drawable"
out.mkdir(parents=True, exist_ok=True)
for name, paths in icons.items():
    xml = '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="1024" android:viewportHeight="1024">\n'
    if name == "list":
        # List bounds 94..930; grid bounds 32..992.
        xml += '    <group android:pivotX="512" android:pivotY="512" android:scaleX="1.14832536" android:scaleY="1.14832536">\n'
    for d, extra in paths:
        fill = "@android:color/transparent" if name == "done" else "#FF000000"
        xml += '    <path android:fillColor="' + fill + '" android:fillType="evenOdd"' + extra + ' android:pathData="' + d + '" />\n'
    if name == "list":
        xml += '    </group>\n'
    xml += '</vector>\n'
    (out / ("my_text_" + name + ".xml")).write_text(xml, encoding="utf-8")

assert old_view not in section and old_sort not in section
assert s.count("MyTextControlIcon(") == 3
assert "vm.setTextViewMode(if (grid) \"list\" else \"grid\")" in s
assert "sorting = !sorting" in s
p.write_text(s, encoding="utf-8")
print("My TextsPage grid/list/sort controls replaced with theme-tinted 28dp icons; original callbacks preserved.")
