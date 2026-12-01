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
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// APK 内置默认轮播图，无网络依赖，首次启动和离线状态均可显示。
private val homeHeroImages = listOf(
    R.drawable.home_banner_1,
    R.drawable.home_banner_2,
    R.drawable.home_banner_3
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHubScreen(onNavigate: (String) -> Unit) {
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
        Box(Modifier.fillMaxWidth().height(184.dp + topInset)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Image(
                    painter = painterResource(homeHeroImages[page]),
                    contentDescription = "首页轮播图",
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // 第一排：两个横向大入口，图标在左、文字在右。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomePrimaryEntry(
                    title = "文案页",
                    icon = Icons.Outlined.Create,
                    background = AppColors.MyCard,
                    foreground = AppColors.MyText,
                    modifier = Modifier.weight(1f).height(70.dp)
                ) { onNavigate("layout") }
                HomePrimaryEntry(
                    title = "文章页",
                    icon = Icons.Outlined.Article,
                    background = AppColors.MyCard,
                    foreground = AppColors.MyText,
                    modifier = Modifier.weight(1f).height(70.dp)
                ) { onNavigate("xingtu_article_editor_v4") }
            }

            // 第二排：四个小卡片，图标在上、文字在下。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSecondaryEntry("拾万句", Icons.Outlined.Book, AppColors.MyCard, Modifier.weight(1f)) {
                    onNavigate("my:official")
                }
                HomeSecondaryEntry("文案记录", Icons.Outlined.Create, AppColors.MyCard, Modifier.weight(1f)) {
                    onNavigate("my:texts")
                }
                HomeSecondaryEntry("版式", Icons.Outlined.ViewQuilt, AppColors.MyCard, Modifier.weight(1f)) {
                    onNavigate("my:layouts")
                }
                HomeSecondaryEntry("更多", Icons.Outlined.Apps, AppColors.MyCard, Modifier.weight(1f)) {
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
                HomeRecommendationCard("灵感排版", homeHeroImages[1], Modifier.weight(1f))
                HomeRecommendationCard("图文设计", homeHeroImages[2], Modifier.weight(1f))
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
        modifier.clip(RoundedCornerShape(12.dp)).background(background).clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(24.dp))
        Text(title, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
        modifier.height(70.dp).clip(RoundedCornerShape(12.dp)).background(background).clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(7.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeRecommendationCard(title: String, image: Int, modifier: Modifier = Modifier) {
    Box(modifier.height(112.dp).clip(RoundedCornerShape(12.dp))) {
        Image(painter = painterResource(image), contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
