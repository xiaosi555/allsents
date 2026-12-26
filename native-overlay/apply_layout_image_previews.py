#!/usr/bin/env python3
"""Package local image thumbnails for 我的-版式; never render templates or fetch card images at runtime."""
from pathlib import Path
from urllib.request import Request, urlopen
import re

root = Path(__file__).resolve().parents[1]
project = root / "source/ShiWanJu-Android/app/src/main"
target = project / "java/com/shiwanju/app/ui/MyScreens.kt"
source = target.read_text(encoding="utf-8")

# Build-time optimized copies. At runtime all cards are read from APK resources.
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
    valid = (
        data.startswith(b"\xff\xd8\xff")
        or (data.startswith(b"RIFF") and data[8:12] == b"WEBP")
        or data.startswith(b"\x89PNG\r\n\x1a\n")
    )
    if not valid:
        raise SystemExit(f"Invalid image response for {filename}; content-type={content_type!r}")
    (drawable / filename).write_bytes(data)
    print(f"Installed local layout thumbnail {filename}: {len(data)} bytes")

helper = r'''/** 我的-版式统一使用 APK 内置图片；不对模板进行实时渲染。 */
private fun myLayoutPreviewResource(name: String): Int {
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

old_block = r'''                    val hasStaticCover = kind in setOf("moments", "sentence", "card", "duan", "douyin")
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable { edit = l; isNew = false }) {
                        val imageModifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(6.dp)).background(AppColors.Field)
                        if (hasStaticCover) {
                            coil.compose.AsyncImage(
                                model = homeLayoutPreviewImage(l.name),
                                contentDescription = l.name,
                                modifier = imageModifier,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            RenderedLayoutPreview(vm, l, imageModifier)
                        }
                        Text(l.name, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                            color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }'''
new_block = r'''                    Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable { edit = l; isNew = false }) {
                        val imageModifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(6.dp)).background(AppColors.Field)
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = myLayoutPreviewResource(l.name)),
                            contentDescription = l.name,
                            modifier = imageModifier,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Text(l.name, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                            color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }'''
if source.count(old_block) != 1:
    raise SystemExit(f"Expected one 我的-版式 image/render block, found {source.count(old_block)}")
source = source.replace(old_block, new_block, 1)

# Replace any stale helper copy to keep the installer idempotent.
source = re.sub(
    r'/\*\* 我的-版式统一使用 APK 内置图片；不对模板进行实时渲染。 \*/\nprivate fun myLayoutPreviewResource\(name: String\): Int \{.*?\n\}\n\n',
    '',
    source,
    count=1,
    flags=re.S,
)
# Add helper before the first top-level composable/function, after package/import declarations.
insert_at = source.find("\n@Composable")
if insert_at < 0:
    raise SystemExit("Could not find a composable insertion point in MyScreens.kt")
source = source[:insert_at] + "\n\n" + helper + source[insert_at:]

# Verify the exact 3-column image-card behavior and eliminate runtime image/network/render paths.
checks = {
    "3-column grid retained": "vm.data.layout.chunked(3)" in source,
    "2:3 portrait ratio retained": ".aspectRatio(2f / 3f)" in new_block,
    "local APK resource painter": "painterResource(id = myLayoutPreviewResource(l.name))" in source,
    "all card types use images": "RenderedLayoutPreview(vm, l, imageModifier)" not in source,
    "no remote AsyncImage in My layout card": "homeLayoutPreviewImage(l.name)" not in source,
    "card selection/edit retained": "clickable { edit = l; isNew = false }" in source,
}
for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + label)
if not all(checks.values()):
    raise SystemExit("我的-版式 local image verification failed")
for name in assets:
    if not (drawable / name).is_file():
        raise SystemExit("Missing packaged layout thumbnail: " + name)

target.write_text(source, encoding="utf-8")
print("PASS: 我的-版式 now uses local 2:3 images for every card; no runtime network loading or template rendering.")
