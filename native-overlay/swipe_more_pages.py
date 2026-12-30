from pathlib import Path

target = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
if not target.is_file():
    raise SystemExit(f"Missing MyScreens.kt: {target}")

source = target.read_text(encoding="utf-8")
import_line = "import androidx.compose.foundation.gestures.detectHorizontalDragGestures\n"
if import_line not in source:
    import_anchor = "import androidx.compose.foundation.gestures.detectDragGestures\n"
    if import_anchor not in source:
        raise SystemExit("MyScreens gesture import anchor not found")
    source = source.replace(import_anchor, import_anchor + import_line, 1)

start = source.find("private fun MorePage(vm: AppViewModel) {")
if start < 0:
    raise SystemExit("MorePage function not found")
end = source.find("\n@Composable", start + 1)
if end < 0:
    end = len(source)
block = source[start:end]

if "morePageSwipeThreshold" not in block:
    tabs_anchor = '    val tabs = listOf("emoji" to "emoji", "history" to "往期", "gif" to "动图", "image" to "配图")\n'
    if tabs_anchor not in block:
        raise SystemExit("MorePage four-tab declaration not found")
    block = block.replace(
        tabs_anchor,
        tabs_anchor + "    val morePageSwipeThreshold = with(LocalDensity.current) { 56.dp.toPx() }\n",
        1,
    )

    column_anchor = "    Column(Modifier.fillMaxSize()) {\n"
    if column_anchor not in block:
        raise SystemExit("MorePage root Column anchor not found")
    column_replacement = """    Column(
        Modifier.fillMaxSize().pointerInput(tab, editKey) {
            if (editKey == null) {
                var totalHorizontalDrag = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalHorizontalDrag += dragAmount
                    },
                    onDragEnd = {
                        val currentIndex = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)
                        when {
                            totalHorizontalDrag <= -morePageSwipeThreshold && currentIndex < tabs.lastIndex ->
                                tab = tabs[currentIndex + 1].first
                            totalHorizontalDrag >= morePageSwipeThreshold && currentIndex > 0 ->
                                tab = tabs[currentIndex - 1].first
                        }
                    },
                )
            }
        }
    ) {
"""
    block = block.replace(column_anchor, column_replacement, 1)

source = source[:start] + block + source[end:]
target.write_text(source, encoding="utf-8")
print("MorePage: enabled horizontal swipe between Emoji, 往期, 动图 and 配图.")
