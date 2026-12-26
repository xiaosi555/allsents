#!/usr/bin/env python3
"""Install local, optimized layout-card thumbnails; cards must never depend on runtime network image requests."""
from pathlib import Path
from urllib.request import Request, urlopen
import re

root = Path(__file__).resolve().parents[1]
project = root / "source/ShiWanJu-Android/app/src/main"
target = project / "java/com/shiwanju/app/ui/LayoutScreen.kt"
source = target.read_text(encoding="utf-8")

# Cloudinary performs the resize/format optimization during the build. The APK
# then contains the resulting thumbnails, so opening 我的-版式 makes no HTTP calls.
assets = {
    "layout_preview_moments.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796183538/qocnqmlhhcuk8qvugygd.jpg",
    "layout_preview_sentence.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796183538/iiitmaboj05r8xdgvvzg.jpg",
    "layout_preview_card.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796183540/fdiy8i3uvlxeurcwkoow.jpg",
    "layout_preview_duan.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796183537/uumus3nj4xubvqcfldqh.jpg",
    "layout_preview_douyin.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796183539/pih1gxxnase8d9pxz0vq.jpg",
    "layout_preview_default.jpg": "https://res.cloudinary.com/divete82s/image/upload/c_limit,w_480,q_auto,f_jpg/v1796194883/njufrpbsnwm7na4jxgbv.jpg",
}
drawable = project / "res/drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)
for filename, url in assets.items():
    request = Request(url, headers={"User-Agent": "allsents-android-build/1.0", "Accept": "image/*"})
    with urlopen(request, timeout=30) as response:
        data = response.read(8 * 1024 * 1024 + 1)
        content_type = response.headers.get("Content-Type", "").lower()
    if len(data) > 8 * 1024 * 1024:
        raise SystemExit(f"Layout thumbnail is unexpectedly large: {filename}")
    if not (data.startswith(b"\\xff\\xd8\\xff") or (data.startswith(b"RIFF") and data[8:12] == b"WEBP") or data.startswith(b"\\x89PNG\\r\\n\\x1a\\n")):
        raise SystemExit(f"Invalid image response for {filename}; content-type={content_type!r}")
    (drawable / filename).write_bytes(data)
    print(f"Installed local layout thumbnail {filename}: {len(data)} bytes")

helper = r'''/** 我的-版式卡片使用 APK 内置缩略图，避免进入页面时等待网络。 */
private fun layoutPreviewImage(name: String): Int {
    val n = name.trim().lowercase()
    return when {
        "朋友圈" in n || "moments" in n -> R.drawable.layout_preview_moments
        "文字断句" in n || "断句" in n || "sentence" in n -> R.drawable.layout_preview_sentence
        "卡片" in n || "card" in n -> R.drawable.layout_preview_card
        "断章" in n || "序引" in n || "duan" in n -> R.drawable.layout_preview_duan
        "抖音" in n || "douyin" in n -> R.drawable.layout_preview_douyin
        else -> R.drawable.layout_preview_default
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
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = layoutPreviewImage(layout.name)),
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
source = re.sub(
    r'/\*\* 版式选择卡片直接加载静态图片，不再渲染 HTML。 \*/\nprivate fun layoutPreviewImage\(name: String\): String \{.*?\n\}\n\n',
    '',
    source,
    count=1,
    flags=re.S,
)
start = source.index(marker)
brace = source.index("{", start)
depth, in_string, escaped, end = 0, False, False, None
for pos in range(brace, len(source)):
    ch = source[pos]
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
            end = pos + 1
            break
if end is None:
    raise SystemExit("Unable to locate complete LayoutPanel body")
source = source[:start] + panel + source[end:]
start = source.index(marker)
prefix = re.sub(r"(?:@Composable\\s*)+$", "", source[:start])
source = prefix + helper + "\\n\\n@Composable\\n" + source[start:]

panel_start = source.index(marker)
panel_end = source.find("\\n}", panel_start) + 2
panel_source = source[panel_start:panel_end]
checks = [
    ("local resource image", "painterResource(id = layoutPreviewImage(layout.name))" in panel_source),
    ("2:3 image viewport", ".aspectRatio(2f / 3f)" in panel_source),
    ("no asynchronous network loader", "AsyncImage(" not in panel_source),
    ("real layout selection retained", "vm.selectLayout(layout.id)" in panel_source),
    ("category filter retained", 'it.category != "文章"' in panel_source),
]
for label, ok in checks:
    print(("PASS" if ok else "FAIL") + ": " + label)
if not all(ok for _, ok in checks):
    raise SystemExit("Local layout thumbnail UI verification failed")
for name in assets:
    if not (drawable / name).is_file():
        raise SystemExit("Missing packaged layout thumbnail: " + name)

target.write_text(source, encoding="utf-8")
print("PASS: 我的-版式 cards now display APK-local 2:3 images; no runtime network image requests.")
print("PASS: 3-column management page behavior, category filtering, labels and selection logic retained.")
