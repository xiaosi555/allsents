#!/usr/bin/env python3
"""排版页版式卡片直接加载静态图片，不再执行 HTML/Compose 内容预览。"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
target = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/LayoutScreen.kt"
source = target.read_text(encoding="utf-8")

helper = r'''/** 版式选择卡片直接加载静态图片，不再渲染 HTML。 */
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

panel = '''@Composable
private fun LayoutPanel(vm: AppViewModel) {
    // 只读取版式管理中的真实数据；文章分类不在排版页展示。
    val list = vm.data.layout.filter { it.category != "文章" }
    if (list.isEmpty()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("暂无版式", color = AppColors.TextMain, fontSize = 14.sp)
            Text("添加版式后即可使用", color = AppColors.MyDim, fontSize = 12.sp)
        }
        return
    }
    val selectedId = vm.ui.layoutId?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
    val layoutState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(selectedId, list.size) {
        val index = list.indexOfFirst { it.id == selectedId }
        if (index >= 0) layoutState.scrollToItem(index)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 可视区域显示 4 张完整卡片和第 5 张约半张；宽度随屏幕自适应。
        val cardWidth = (maxWidth - 64.dp) / 4.5f
        LazyRow(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            state = layoutState,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(count = list.size, key = { list[it].id }) { i ->
                val layout = list[i]
                val selected = layout.id == selectedId
                Column(
                    Modifier.width(cardWidth)
                        .clip(RoundedCornerShape(9.dp))
                        .border(2.dp, if (selected) AppColors.Theme else Color.Transparent, RoundedCornerShape(9.dp))
                        .clickable { vm.selectLayout(layout.id) }
                ) {
                    coil.compose.AsyncImage(
                        model = layoutPreviewImage(layout.name),
                        contentDescription = layout.name,
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).background(AppColors.Field),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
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
    }
}'''

marker = "private fun LayoutPanel(vm: AppViewModel) {"
if source.count(marker) != 1:
    raise SystemExit(f"Expected one LayoutPanel declaration, found {source.count(marker)}")

# Remove any previous helper copy so the patch remains safe to rerun.
source = re.sub(
    r'/\*\* 版式选择卡片直接加载静态图片，不再渲染 HTML。 \*/\nprivate fun layoutPreviewImage\(name: String\): String \{.*?\n\}\n\n',
    '',
    source,
    count=1,
    flags=re.S,
)

start = source.index(marker)
brace = source.index("{", start)
depth, in_string, escaped = 0, False, False
end = None
for pos in range(brace, len(source)):
    ch = source[pos]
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
    elif ch == "{":
        depth += 1
    elif ch == "}":
        depth -= 1
        if depth == 0:
            end = pos + 1
            break
if end is None:
    raise SystemExit("Unable to locate complete LayoutPanel body")

source = source[:start] + panel + source[end:]
start = source.index(marker)
# The original function already had @Composable immediately above it. Remove
# that annotation before inserting the ordinary URL helper, then let the
# replacement panel carry exactly one @Composable annotation of its own.
prefix = re.sub(r"(?:@Composable\s*)+$", "", source[:start])
source = prefix + helper + "\n\n@Composable\n" + source[start:]

panel_start = source.index(marker)
panel_end = source.find("\n}", panel_start) + 2
panel_source = source[panel_start:panel_end]
if not re.search(r"@Composable\s+private fun LayoutPanel\(vm: AppViewModel\) \{", source):
    raise SystemExit("LayoutPanel must retain its @Composable annotation")
for token in ["coil.compose.AsyncImage(", "layoutPreviewImage(layout.name)", 'it.category != "文章"', "vm.selectLayout(layout.id)"]:
    if token not in panel_source:
        raise SystemExit("Static-image selector verification failed: " + token)
if "RenderedLayoutPreview" in panel_source or "PreviewWebView" in panel_source:
    raise SystemExit("LayoutPanel must not contain HTML/WebView rendering")
for filename in ["qocnqmlhhcuk8qvugygd.jpg", "iiitmaboj05r8xdgvvzg.jpg", "fdiy8i3uvlxeurcwkoow.jpg", "uumus3nj4xubvqcfldqh.jpg", "pih1gxxnase8d9pxz0vq.jpg", "njufrpbsnwm7na4jxgbv.jpg"]:
    if filename not in source:
        raise SystemExit("Missing preview URL: " + filename)

target.write_text(source, encoding="utf-8")
print("PASS: 排版页版式预览使用静态图片 URL；不再调用 HTML/WebView 预览。")
print("PASS: 管理页真实数据、文案分类筛选、名称和点击应用逻辑保留。")
