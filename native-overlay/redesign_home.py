from pathlib import Path
ROOT = Path('.')
JAVA = ROOT / 'source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app'
MY, LAYOUT = JAVA / 'ui/MyScreens.kt', JAVA / 'ui/LayoutScreen.kt'
for p in (MY, LAYOUT):
    if not p.is_file(): raise SystemExit(f'Required source missing: {p}')
s = MY.read_text(encoding='utf-8').replace('else -> "我的" }', 'else -> "首页" }', 1)
start = s.find('@Composable\nprivate fun HomePage(vm: AppViewModel, go: (String) -> Unit)')
end = s.find('// ---------------------------------------------------------------------- 账号', start)
if start < 0 or end < 0: raise SystemExit('Cannot locate HomePage block')
home = r'''@Composable
private fun HomePage(vm: AppViewModel, go: (String) -> Unit) {
    val heroImages = remember { listOf(
        "https://res.cloudinary.com/divete82s/image/upload/v1755071564/n2tnqdbb0dcvke4yhp3u.jpg",
        "https://res.cloudinary.com/divete82s/image/upload/v1755068174/jxgekpcgycjbtncqxfwd.jpg",
        "https://res.cloudinary.com/divete82s/image/upload/v1755068146/uohviy9z57ae7guqovyf.jpg"
    ) }
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { heroImages.size })
    LaunchedEffect(pager) {
        while (true) {
            kotlinx.coroutines.delay(4200)
            pager.animateScrollToPage((pager.currentPage + 1) % heroImages.size)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        androidx.compose.foundation.pager.HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(172.dp), pageSpacing = 0.dp) { page ->
            AsyncImage(model = heroImages[page], contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomePictureTile("文案页", "文", Color(0xFF2C3E50), Modifier.weight(1f).height(116.dp)) { vm.screen = "layout" }
            HomePictureTile("文章页", "图", Color(0xFF5B477A), Modifier.weight(1f).height(116.dp)) { vm.screen = "xingtu_article_editor_v4" }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomePictureTile("拾万句", "拾", Color(0xFF356B62), Modifier.weight(1f).height(78.dp), true) { go("official") }
            HomePictureTile("文案记录", "文", Color(0xFF526A86), Modifier.weight(1f).height(78.dp), true) { go("texts") }
            HomePictureTile("版式", "排", Color(0xFF8A6245), Modifier.weight(1f).height(78.dp), true) { go("layouts") }
            HomePictureTile("更多", "···", Color(0xFF62626F), Modifier.weight(1f).height(78.dp), true) { go("more") }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("工具入口", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val tools = listOf("图片工具" to "图", "文字工具" to "字", "配色" to "色", "裁剪" to "裁", "装饰" to "饰", "图层" to "层", "模板" to "模", "其他" to "···")
            tools.chunked(4).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { (label, glyph) -> HomePictureTile(label, glyph, Color(0xFF454B55), Modifier.weight(1f).height(72.dp), true, null) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("推荐内容", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeRecommendation("灵感排版", heroImages[1], Modifier.weight(1f))
                HomeRecommendation("图文设计", heroImages[2], Modifier.weight(1f))
            }
        }
    }
}
@Composable
private fun HomePictureTile(title: String, glyph: String, color: Color, modifier: Modifier = Modifier, compact: Boolean = false, onClick: (() -> Unit)?) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(color).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(if (compact) 8.dp else 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(glyph, color = Color.White, fontSize = if (compact) 20.sp else 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(if (compact) 3.dp else 7.dp))
        Text(title, color = Color.White, fontSize = if (compact) 11.sp else 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
@Composable
private fun HomeRecommendation(title: String, image: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(AppColors.MyCard)) {
        AsyncImage(model = image, contentDescription = null, modifier = Modifier.fillMaxWidth().height(92.dp), contentScale = ContentScale.Crop)
        Text(title, color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp))
    }
}
'''
s = s[:start] + home + s[end:]
MY.write_text(s, encoding='utf-8')
l = LAYOUT.read_text(encoding='utf-8')
old = 'Image(painter = painterResource(R.drawable.app_logo), contentDescription = "拾万句", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp))'
new = 'Image(painter = painterResource(R.drawable.app_logo), contentDescription = "首页", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp).clickable { vm.screen = "my" })'
if old not in l: raise SystemExit('Cannot locate LayoutScreen logo entry anchor')
l = l.replace(old, new, 1).replace('(MAIN_TABS + ("my" to "我的"))', '(MAIN_TABS + ("my" to "首页"))', 1)
LAYOUT.write_text(l, encoding='utf-8')
print('Home hub patched; primary and secondary routes preserved.')
