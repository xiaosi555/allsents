#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
java = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"

def replace_once(rel, old, new, label):
    path = java / rel
    src = path.read_text(encoding="utf-8")
    count = src.count(old)
    if count != 1:
        raise SystemExit(f"Layout category patch failed: {label}; expected 1 exact anchor, found {count} in {rel}")
    path.write_text(src.replace(old, new, 1), encoding="utf-8")
    print(f"PASS: {label}")

replace_once(
    "data/Models.kt",
    '''    val content: String = "",
    // 原始 HTML 片段定位；留空时沿用既有自动识别。''',
    '''    val content: String = "",
    // 页面归属：文案 / 文章；历史数据与新建版式默认归入文案。
    val category: String = "文案",
    // 原始 HTML 片段定位；留空时沿用既有自动识别。''',
    "LayoutItem gains persistent 文案/文章 category"
)

replace_once(
    "data/Store.kt",
    '''        var layout = fill(raw.layout, "layout", { it.id }, { x, i -> x.copy(id = i) })
            .map { it.copy(name = it.name ?: "", content = it.content ?: "") }''',
    '''        var layout = fill(raw.layout, "layout", { it.id }, { x, i -> x.copy(id = i) })
            .map { it.copy(name = it.name ?: "", content = it.content ?: "", category = if (it.category == "文章") "文章" else "文案") }''',
    "legacy layouts normalize to 文案 while preserving 文章"
)

replace_once(
    "ui/MyScreens.kt",
    '''        var name by remember(l.id) { mutableStateOf(l.name) }
        var content by remember(l.id) { mutableStateOf(l.content) }''',
    '''        var name by remember(l.id) { mutableStateOf(l.name) }
        var category by remember(l.id) { mutableStateOf(if (l.category == "文章") "文章" else "文案") }
        var content by remember(l.id) { mutableStateOf(l.content) }''',
    "版式编辑状态绑定分类"
)
replace_once(
    "ui/MyScreens.kt",
    '''            name = name.ifEmpty { "未命名配置" }, content = content,
            textPosition = textPosition, imagePosition = imagePosition, emojiPosition = emojiPosition,''',
    '''            name = name.ifEmpty { "未命名配置" }, content = content, category = category,
            textPosition = textPosition, imagePosition = imagePosition, emojiPosition = emojiPosition,''',
    "save category together with layout data"
)
replace_once(
    "ui/MyScreens.kt",
    '''            Text("配置名称", color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Field("配置名称", name, { name = it })
            Field("模板代码（HTML）", content, { content = it }, 10)''',
    '''            Text("配置名称", color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Field("配置名称", name, { name = it })
            Text("版式分类", color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip("文案", category == "文案", dark = false) { category = "文案" }
                ThemeChip("文章", category == "文章", dark = false) { category = "文章" }
            }
            Field("模板代码（HTML）", content, { content = it }, 10)''',
    "版式管理增加文案/文章分类选择"
)

replace_once(
    "ui/LayoutScreen.kt",
    '''    val list = vm.data.layout
    if (list.isEmpty()) return EmptyTip("暂无版式数据，请导入数据")
    val selectedId = vm.ui.layoutId''',
    '''    // 排版页只展示归类为「文案」的版式；「文章」先保存分类，页面归属待后续确定。
    val list = vm.data.layout.filter { it.category != "文章" }
    if (list.isEmpty()) return EmptyTip("暂无文案版式，请到【我的】-版式管理中添加")
    val selectedId = vm.ui.layoutId?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id''',
    "排版页仅展示文案版式并处理选择回退"
)

replace_once(
    "ui/AppViewModel.kt",
    '''    fun saveLayout(x: LayoutItem) = updateData { d ->
        // ID 不同但名称相同，也按同一版式处理；整体替换模板与全部配置。
        val byId = d.layout.indexOfFirst { it.id == x.id }
        val byName = if (x.name.isNotBlank()) d.layout.indexOfFirst { it.name.trim() == x.name.trim() } else -1
        val i = if (byId >= 0) byId else byName
        if (i >= 0) {
            val old = d.layout[i]
            val replacement = x.copy(id = old.id)
            d.copy(layout = d.layout.toMutableList().also { it[i] = replacement })
        } else d.copy(layout = d.layout + x)
    }''',
    '''    fun saveLayout(x: LayoutItem) {
        // ID 不同但名称相同，也按同一版式处理；整体替换模板与全部配置。
        updateData { d ->
            val byId = d.layout.indexOfFirst { it.id == x.id }
            val byName = if (x.name.isNotBlank()) d.layout.indexOfFirst { it.name.trim() == x.name.trim() } else -1
            val i = if (byId >= 0) byId else byName
            if (i >= 0) {
                val old = d.layout[i]
                val replacement = x.copy(id = old.id)
                d.copy(layout = d.layout.toMutableList().also { it[i] = replacement })
            } else d.copy(layout = d.layout + x)
        }
        // 当前选中的版式被改为「文章」时，自动切回第一条可用于排版页的文案版式。
        if (x.category == "文章" && ui.layoutId == x.id) {
            data.layout.firstOrNull { it.category != "文章" }?.let { selectLayout(it.id) }
        }
    }''',
    "switch selected layout away when it becomes 文章"
)

models = (java / "data/Models.kt").read_text(encoding="utf-8")
store = (java / "data/Store.kt").read_text(encoding="utf-8")
my = (java / "ui/MyScreens.kt").read_text(encoding="utf-8")
picker = (java / "ui/LayoutScreen.kt").read_text(encoding="utf-8")
vm = (java / "ui/AppViewModel.kt").read_text(encoding="utf-8")
checks = {
    "model field": 'val category: String = "文案"' in models,
    "store migration": 'category = if (it.category == "文章") "文章" else "文案"' in store,
    "editor selector": 'ThemeChip("文章", category == "文章"' in my and 'ThemeChip("文案", category == "文案"' in my,
    "save binding": 'content = content, category = category' in my,
    "排版页 filter": 'vm.data.layout.filter { it.category != "文章" }' in picker,
    "selection fallback": 'data.layout.firstOrNull { it.category != "文章" }' in vm,
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": verify " + name)
if not all(checks.values()):
    raise SystemExit("Layout category wiring verification failed")
print("All layout category patch checks passed.")
