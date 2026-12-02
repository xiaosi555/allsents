#!/usr/bin/env python3
"""Force the 排版页 layout selector to use the supplied static image URLs.

This runs after apply_patches.py and apply_layout_categories.py, so it replaces
whatever intermediate LayoutPanel implementation those earlier overlays produced.
It deliberately leaves RenderedLayoutPreview available for the management editor
and PreviewWebView available for the actual canvas.
"""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
target = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/LayoutScreen.kt"
source = target.read_text(encoding="utf-8")

helper = r'''/** 版式选择卡片只加载静态图片；名称支持简称、完整名称及扩展描述。 */
private fun layoutPreviewImage(name: String): String {
    val n = name.trim().lowercase()
    return when {
        "朋友圈" in n || "moments" in n -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/qocnqmlhhcuk8qvugygd.jpg"
        "文字断句" in n || "断句" in n || "sentence" in n -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/iiitmaboj05r8xdgvvzg.jpg"
        "卡片" in n || "card" in n -> "https://res.cloudinary.com/divete82s/image/upload/v1796183540/fdiy8i3uvlxeurcwkoow.jpg"
        "断章" in n || "序引" in n || "duan" in n -> "https://res.cloudinary.com/divete82s/image/upload/v1796183537/uumus3nj4xubvqcfldqh.jpg"
        "抖音" in n || "douyin" in n -> "https://res.cloudinary.com/divete82s/image/upload/v1796183539/pih1gxxnase8d9pxz0vq.jpg"
        else -> "https://res.cloudinary.com/divete82s/image/upload/v1796194883/njufrpbsnwm7na4jxgbv.jpg"
    }
}
'''

panel = r'''@Composable\nprivate fun LayoutPanel(vm: AppViewModel) {
    // 管理页是唯一数据来源；文章分类暂不进入排版页。
    val list = vm.data.layout.filter { it.category != "文章" }
    if (list.isEmpty()) return EmptyTip("暂无文案版式，请到【我的】-版式管理中添加")
    val selectedId = vm.data.layout.getOrNull(vm.layoutIndex)?.id
    LazyRow(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(list.size) { i ->
            val layout = list[i]
            val selected = layout.id == selectedId
            Column(
                Modifier.width(88.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(2.dp, if (selected) AppColors.Theme else Color.Transparent, RoundedCornerShape(9.dp))
                    .clickable { vm.selectLayout(layout.id) }
            ) {
                AsyncImage(
                    model = layoutPreviewImage(layout.name),
                    contentDescription = layout.name,
                    modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(AppColors.Field),
                    contentScale = ContentScale.Crop
                )
                Text(
                    shortName(layout.name),
                    Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 6.dp),
                    color = if (selected) AppColors.Theme else AppColors.TextMain,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}'''

start_marker = "private fun LayoutPanel(vm: AppViewModel) {"
if source.count(start_marker) != 1:
    raise SystemExit(f"Expected exactly one LayoutPanel declaration, found {source.count(start_marker)}")

start = source.index(start_marker)
depth = 0
end = None
in_string = False
escaped = False
for i in range(start, len(source)):
    ch = source[i]
    if in_string:
        if escaped:
            escaped = False
        elif ch == "\\":
            escaped = True
        elif ch == '"':
            in_string = False
        continue
    if ch == '"':
        in_string = True
        continue
    if ch == "{":
        depth += 1
    elif ch == "}":
        depth -= 1
        if depth == 0:
            end = i + 1
            break
if end is None:
    raise SystemExit("Could not locate the end of LayoutPanel")

# Remove a previous copy of the helper, then insert the canonical helper and panel.
import re
source = re.sub(
    r'/\*\* 版式选择卡片只加载静态图片；名称支持简称、完整名称及扩展描述。 \*/\nprivate fun layoutPreviewImage\(name: String\): String \{.*?\n\}\n\n',
    '',
    source,
    count=1,
    flags=re.S
)
# Recalculate the function range after helper removal.
start = source.index(start_marker)
depth = 0
in_string = False
escaped = False
end = None
for i in range(start, len(source)):
    ch = source[i]
    if in_string:
        if escaped:
            escaped = False
        elif ch == "\\\\":
            escaped = True
        elif ch == '"':
            in_string = False
        continue
    if ch == '"':
        in_string = True
    elif ch == "{":
        depth += 1
    elif ch == "}":
        depth -= 1
        if depth == 0:
            end = i + 1
            break
if end is None:
    raise SystemExit("Could not locate LayoutPanel after helper cleanup")

source = source[:start] + panel + source[end:]
source = source[:start] + helper + "\n" + source[start:]

panel_start = source.index(start_marker)
panel_depth = 0
panel_end = None
for i in range(panel_start, len(source)):
    if source[i] == "{":
        panel_depth += 1
    elif source[i] == "}":
        panel_depth -= 1
        if panel_depth == 0:
            panel_end = i + 1
            break
panel_source = source[panel_start:panel_end]
required = [
    "AsyncImage(",
    "layoutPreviewImage(layout.name)",
    'it.category != "文章"',
    "vm.selectLayout(layout.id)",
]
for token in required:
    if token not in panel_source:
        raise SystemExit(f"LayoutPanel verification failed: missing {token}")
if "RenderedLayoutPreview" in panel_source or "PreviewWebView" in panel_source:
    raise SystemExit("LayoutPanel must not render HTML/WebView previews")
for url in [
    "qocnqmlhhcuk8qvugygd.jpg",
    "iiitmaboj05r8xdgvvzg.jpg",
    "fdiy8i3uvlxeurcwkoow.jpg",
    "uumus3nj4xubvqcfldqh.jpg",
    "pih1gxxnase8d9pxz0vq.jpg",
    "njufrpbsnwm7na4jxgbv.jpg",
]:
    if url not in source:
        raise SystemExit(f"Missing preview URL: {url}")

target.write_text(source, encoding="utf-8")
print("PASS: LayoutPanel is image-only, supports all five name families and default image.")
print("PASS: dynamic management data, category filter, selection and click-to-apply are preserved.")
