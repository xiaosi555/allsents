#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
target = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/LayoutScreen.kt"
source = target.read_text(encoding="utf-8")

old_thumb = '''/** 版式缩略图：按版式名称关键词匹配，未匹配则按顺序循环 */
private data class Thumb(val key: String, val color: Color, val bg: String)
private val THUMBS = listOf(
    Thumb("朋友圈", Color(0xFFCCFF00), "https://res.cloudinary.com/divete82s/image/upload/v1755071564/n2tnqdbb0dcvke4yhp3u.jpg"),
    Thumb("断章序引", Color(0xFFFF9900), "https://res.cloudinary.com/divete82s/image/upload/v1755068174/jxgekpcgycjbtncqxfwd.jpg"),
    Thumb("文字断句", Color(0xFF00FFFF), "https://res.cloudinary.com/divete82s/image/upload/v1755068146/uohviy9z57ae7guqovyf.jpg"),
    Thumb("卡片", Color(0xFFFF6699), "https://res.cloudinary.com/divete82s/image/upload/v1755068144/ybk7no0znhgdlmgcr1pv.jpg")
)
private fun thumbFor(name: String, index: Int) = THUMBS.firstOrNull { name.contains(it.key) } ?: THUMBS[index % THUMBS.size]
'''
new_thumb = '''/** 排版页版式缩略图：使用对应的静态预览图片，不再为选择栏创建 WebView 渲染。 */
private fun layoutPreviewImage(name: String): String = when {
    name.contains("朋友圈") -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/qocnqmlhhcuk8qvugygd.jpg"
    name.contains("文字断句") -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/iiitmaboj05r8xdgvvzg.jpg"
    name.contains("卡片") -> "https://res.cloudinary.com/divete82s/image/upload/v1796183540/fdiy8i3uvlxeurcwkoow.jpg"
    name.contains("断章序引") -> "https://res.cloudinary.com/divete82s/image/upload/v1796183537/uumus3nj4xubvqcfldqh.jpg"
    name.contains("抖音") -> "https://res.cloudinary.com/divete82s/image/upload/v1796183539/pih1gxxnase8d9pxz0vq.jpg"
    else -> "https://res.cloudinary.com/divete82s/image/upload/v1796194883/njufrpbsnwm7na4jxgbv.jpg"
}
'''
if source.count(old_thumb) != 1:
    raise SystemExit(f"thumbnail mapping anchor expected once, found {source.count(old_thumb)}")
source = source.replace(old_thumb, new_thumb, 1)

old_preview = '''                Column(Modifier.fillMaxWidth()) {
                    RenderedLayoutPreview(vm, l, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                    Text(shortName(l.name), Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp), color = if (selected) AppColors.Theme else AppColors.TextMain, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
'''
new_preview = '''                Column(Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = layoutPreviewImage(l.name),
                        contentDescription = l.name,
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Color(0xFF242424)),
                        contentScale = ContentScale.Crop
                    )
                    Text(shortName(l.name), Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp), color = if (selected) AppColors.Theme else AppColors.TextMain, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
'''
if source.count(old_preview) != 1:
    raise SystemExit(f"layout panel preview anchor expected once, found {source.count(old_preview)}")
source = source.replace(old_preview, new_preview, 1)
source = source.replace(
    "// 所有卡片都属于同一种「文字断句版」软件版式；卡片数量严格跟随导入数据条数。",
    "// 版式卡片直接读取管理页的现有数据；数量严格跟随 vm.data.layout，新增和删除自动同步。"
)
target.write_text(source, encoding="utf-8")
print("OK: LayoutPanel uses the five named preview images and the default image for other layouts.")
