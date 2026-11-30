package com.shiwanju.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private val homeHeroImages = listOf(
    "https://upload.wikimedia.org/wikipedia/commons/e/e1/Fractal_canopy1.gif",
    "https://upload.wikimedia.org/wikipedia/commons/3/34/Parallax_scrolling_example_scene.gif",
    "https://upload.wikimedia.org/wikipedia/commons/3/36/2017-solar-eclipse-st-joseph-clouds-animated.gif"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHubScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val gifLoader = remember(context) { ImageLoader.Builder(context).components { add(GifDecoder.Factory()) }.build() }
    val pager = rememberPagerState(pageCount = { homeHeroImages.size })
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    LaunchedEffect(pager) {
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % homeHeroImages.size)
        }
    }
    Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {
        Box(Modifier.fillMaxWidth().height(212.dp + topInset)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(model = homeHeroImages[page], contentDescription = null, imageLoader = gifLoader, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .38f), Color.Transparent, AppColors.MyBg))))
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(homeHeroImages.size) { index ->
                    Box(Modifier.size(if (pager.currentPage == index) 16.dp else 5.dp, 5.dp).clip(RoundedCornerShape(8.dp)).background(if (pager.currentPage == index) Color.White else Color.White.copy(alpha = .55f)))
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeImageCard("文案页", homeHeroImages[1], gifLoader, Modifier.weight(1f).height(126.dp)) { onNavigate("layout") }
                HomeImageCard("文章页", homeHeroImages[2], gifLoader, Modifier.weight(1f).height(126.dp)) { onNavigate("xingtu_article_editor_v4") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeImageCard("拾万句", homeHeroImages[0], gifLoader, Modifier.weight(1f).height(82.dp)) { onNavigate("my:official") }
                HomeImageCard("文案记录", homeHeroImages[1], gifLoader, Modifier.weight(1f).height(82.dp)) { onNavigate("my:texts") }
                HomeImageCard("版式", homeHeroImages[2], gifLoader, Modifier.weight(1f).height(82.dp)) { onNavigate("my:layouts") }
                HomeImageCard("更多", homeHeroImages[0], gifLoader, Modifier.weight(1f).height(82.dp)) { onNavigate("my:more") }
            }
            Text("工具入口", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val toolNames = listOf("图片工具", "文字工具", "配色", "裁剪", "装饰", "图层", "模板", "其他")
            toolNames.chunked(4).forEachIndexed { rowIndex, names ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { index, name ->
                        HomeImageCard(name, homeHeroImages[(rowIndex * 4 + index) % homeHeroImages.size], gifLoader, Modifier.weight(1f).height(72.dp)) { /* 暂为无跳转占位 */ }
                    }
                }
            }
            Text("推荐内容", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeImageCard("灵感排版", homeHeroImages[1], gifLoader, Modifier.weight(1f).height(112.dp)) { }
                HomeImageCard("图文设计", homeHeroImages[2], gifLoader, Modifier.weight(1f).height(112.dp)) { }
            }
        }
        Row(Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeBottomItem("首页", true, Modifier.weight(1f)) { }
            HomeBottomItem("文案页", false, Modifier.weight(1f)) { onNavigate("layout") }
            HomeBottomItem("文章页", false, Modifier.weight(1f)) { onNavigate("xingtu_article_editor_v4") }
            HomeBottomItem("我的", false, Modifier.weight(1f)) { onNavigate("my") }
        }
    }
}

@Composable
private fun HomeImageCard(title: String, image: String, imageLoader: ImageLoader, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        AsyncImage(model = image, contentDescription = title, imageLoader = imageLoader, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .58f)))))
        Text(title, Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 9.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeBottomItem(title: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.fillMaxHeight().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(title, color = if (selected) AppColors.Theme else AppColors.MyDim, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
