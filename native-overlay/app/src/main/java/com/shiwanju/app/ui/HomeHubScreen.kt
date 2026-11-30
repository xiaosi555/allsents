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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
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
    val gifLoader = remember(context) {
        ImageLoader.Builder(context).components { add(GifDecoder.Factory()) }.build()
    }
    val pager = rememberPagerState(pageCount = { homeHeroImages.size })
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    LaunchedEffect(pager) {
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % homeHeroImages.size)
        }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {
        // 仅顶部轮播和推荐内容使用图片；功能入口不再依赖网络图片。
        Box(Modifier.fillMaxWidth().height(212.dp + topInset)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = homeHeroImages[page],
                    contentDescription = "首页轮播",
                    imageLoader = gifLoader,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = .42f), Color.Transparent, AppColors.MyBg)
                    )
                )
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(homeHeroImages.size) { index ->
                    Box(
                        Modifier.size(if (pager.currentPage == index) 16.dp else 5.dp, 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (pager.currentPage == index) Color.White else Color.White.copy(alpha = .55f))
                    )
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 第一排：两个横向大入口，图标在左、文字在右。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomePrimaryEntry(
                    title = "文案页",
                    icon = Icons.Outlined.Create,
                    background = Color(0xFF24292E),
                    foreground = Color.White,
                    modifier = Modifier.weight(1f).height(104.dp)
                ) { onNavigate("layout") }
                HomePrimaryEntry(
                    title = "文章页",
                    icon = Icons.Outlined.Article,
                    background = Color(0xFFC5F34D),
                    foreground = Color(0xFF202A12),
                    modifier = Modifier.weight(1f).height(104.dp)
                ) { onNavigate("xingtu_article_editor_v4") }
            }

            // 第二排：四个小卡片，图标在上、文字在下。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSecondaryEntry("拾万句", Icons.Outlined.Book, Color(0xFFEAF3DA), Modifier.weight(1f)) {
                    onNavigate("my:official")
                }
                HomeSecondaryEntry("文案记录", Icons.Outlined.Create, Color(0xFFE8EEF8), Modifier.weight(1f)) {
                    onNavigate("my:texts")
                }
                HomeSecondaryEntry("版式", Icons.Outlined.ViewQuilt, Color(0xFFF4EBDD), Modifier.weight(1f)) {
                    onNavigate("my:layouts")
                }
                HomeSecondaryEntry("更多", Icons.Outlined.Apps, Color(0xFFEDEBF4), Modifier.weight(1f)) {
                    onNavigate("my:more")
                }
            }

            Text("工具入口", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val toolItems = listOf(
                "图片工具" to Icons.Outlined.Image,
                "文字工具" to Icons.Outlined.TextFields,
                "配色" to Icons.Outlined.Palette,
                "裁剪" to Icons.Outlined.Crop,
                "装饰" to Icons.Outlined.AutoAwesome,
                "图层" to Icons.Outlined.Layers,
                "版式" to Icons.Outlined.Dashboard,
                "其他" to Icons.Outlined.MoreHoriz
            )
            toolItems.chunked(4).forEach { items ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { (label, icon) ->
                        HomeToolEntry(label, icon, Modifier.weight(1f))
                    }
                }
            }

            Text("推荐内容", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeRecommendationCard("灵感排版", homeHeroImages[1], gifLoader, Modifier.weight(1f))
                HomeRecommendationCard("图文设计", homeHeroImages[2], gifLoader, Modifier.weight(1f))
            }
        }

        // 固定底部导航；不改变原有页面的底部导航实现。
        Row(
            Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeBottomItem("首页", Icons.Outlined.Home, true, Modifier.weight(1f)) { }
            HomeBottomItem("文案页", Icons.Outlined.Create, false, Modifier.weight(1f)) { onNavigate("layout") }
            HomeBottomItem("文章页", Icons.Outlined.Article, false, Modifier.weight(1f)) { onNavigate("xingtu_article_editor_v4") }
            HomeBottomItem("我的", Icons.Outlined.PersonOutline, false, Modifier.weight(1f)) { onNavigate("my") }
        }
    }
}

@Composable
private fun HomePrimaryEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(background).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = title, tint = foreground, modifier = Modifier.size(31.dp))
        Text(title, color = foreground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeSecondaryEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(background).clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = Color(0xFF344A1D), modifier = Modifier.size(27.dp))
        Spacer(Modifier.height(7.dp))
        Text(title, color = Color(0xFF344A1D), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeToolEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.height(72.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = Color(0xFF30363B), modifier = Modifier.size(27.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeRecommendationCard(title: String, image: String, imageLoader: ImageLoader, modifier: Modifier = Modifier) {
    Box(modifier.height(112.dp).clip(RoundedCornerShape(12.dp))) {
        AsyncImage(model = image, contentDescription = title, imageLoader = imageLoader, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .58f)))))
        Text(title, Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 9.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeBottomItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = if (selected) AppColors.Theme else AppColors.MyDim, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(2.dp))
        Text(title, color = if (selected) AppColors.Theme else AppColors.MyDim, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
