package com.shiwanju.app.ui

import com.shiwanju.app.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

private const val HOME_ENTRY_HEIGHT = 72

private fun homeLayoutPreviewImage(name: String): String {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHubScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    // Bundled drawable resources: carousel and recommendations work offline.
    val banners = remember { listOf(R.drawable.home_banner_1, R.drawable.home_banner_2, R.drawable.home_banner_3) }
    val pager = rememberPagerState(pageCount = { banners.size })
    val layoutListState = rememberLazyListState(
        initialFirstVisibleItemIndex = vm.homeLayoutScrollIndex,
        initialFirstVisibleItemScrollOffset = vm.homeLayoutScrollOffset
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    // App launch is routed to HomeHubScreen; start image preloading immediately in background.
    LaunchedEffect(Unit) {
        preloadOfficialAccountImages(context.applicationContext)
    }

    LaunchedEffect(pager) {
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % banners.size)
        }
    }

    // Keep the horizontal copy-layout carousel position when navigating away and back.
    LaunchedEffect(layoutListState) {
        snapshotFlow { layoutListState.firstVisibleItemIndex to layoutListState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                vm.homeLayoutScrollIndex = index
                vm.homeLayoutScrollOffset = offset
            }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {
        // 顶部轮播图与主页全部内容共用同一个纵向滚动区域；底部导航保持固定。
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
        ) {
        Box(Modifier.fillMaxWidth().height(190.dp + topInset)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Image(painter = painterResource(banners[page]), contentDescription = "首页轮播图",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                banners.indices.forEach { index ->
                    Box(Modifier.size(if (pager.currentPage == index) 16.dp else 5.dp, 5.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = if (pager.currentPage == index) 1f else .58f))
                        .clickable { scope.launch { pager.animateScrollToPage(index) } })
                }
            }
        }

        Column(Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 第一排：图标与文字作为整体，在入口卡片中水平、垂直居中。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomePrimaryEntry("文章页", Icons.Outlined.Article, Modifier.weight(1f).height(HOME_ENTRY_HEIGHT.dp)) {
                    onNavigate("xingtu_article_editor_v4")
                }
                HomePrimaryEntry("文案页", Icons.Outlined.Create, Modifier.weight(1f).height(HOME_ENTRY_HEIGHT.dp)) {
                    onNavigate("layout")
                }
            }

            // 第二排：四列图标在上、文字在下；高度与第一排相同。
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSecondaryEntry("拾万句", Icons.Outlined.Book, Modifier.weight(1f)) { onNavigate("my:official") }
                HomeSecondaryEntry("文案记录", Icons.Outlined.Create, Modifier.weight(1f)) { onNavigate("my:texts") }
                HomeSecondaryEntry("版式", Icons.Outlined.ViewQuilt, Modifier.weight(1f)) { onNavigate("my:layouts") }
                HomeSecondaryEntry("更多", Icons.Outlined.Apps, Modifier.weight(1f)) { onNavigate("my:more") }
            }

            val copyLayouts = vm.data.layout.filter { it.category == "文案" }
            Spacer(Modifier.height(8.dp))

            val toolItems: List<Pair<String, ImageVector>> = listOf(
                "图片工具" to Icons.Outlined.PhotoLibrary, "文字工具" to Icons.Outlined.TextFields,
                "配色" to Icons.Outlined.Palette, "裁剪" to Icons.Outlined.Crop,
                "装饰" to Icons.Outlined.AutoAwesome, "图层" to Icons.Outlined.Layers,
                "版式" to Icons.Outlined.Dashboard, "其他" to Icons.Outlined.MoreHoriz
            )
            toolItems.chunked(4).forEach { items ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { (label, icon) -> HomeToolEntry(label, icon, Modifier.weight(1f)) }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("文案版式", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (copyLayouts.isNotEmpty()) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cardWidth = (maxWidth - 32.dp) / 3.5f
                    LazyRow(
                        state = layoutListState,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(end = 1.dp)
                    ) {
                        items(copyLayouts.size) { index ->
                            val layout = copyLayouts[index]
                            Column(
                                Modifier.width(cardWidth)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        // Persist immediately as well as through snapshotFlow, avoiding a tap-after-swipe race.
                                        vm.homeLayoutScrollIndex = layoutListState.firstVisibleItemIndex
                                        vm.homeLayoutScrollOffset = layoutListState.firstVisibleItemScrollOffset
                                        vm.selectLayout(layout.id)
                                        onNavigate("layout")
                                    }
                            ) {
                                coil.compose.AsyncImage(
                                    model = homeLayoutPreviewImage(layout.name),
                                    contentDescription = layout.name,
                                    modifier = Modifier.fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AppColors.Field),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    layout.name,
                                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                    color = AppColors.MyText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        Row(Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(54.dp),
            verticalAlignment = Alignment.CenterVertically) {
            HomeBottomItem("首页", Icons.Outlined.Home, true, Modifier.weight(1f)) { }
            HomeBottomItem("我的", Icons.Outlined.PersonOutline, false, Modifier.weight(1f)) { onNavigate("my") }
        }
    }
}

@Composable
private fun HomePrimaryEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(AppColors.MyCard).clickable(onClick = onClick)) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = title, tint = AppColors.MyText, modifier = Modifier.size(25.dp))
            Text(title, color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun HomeSecondaryEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.height(HOME_ENTRY_HEIGHT.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.MyCard)
        .clickable(onClick = onClick).padding(vertical = 7.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = AppColors.MyText, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = AppColors.MyText, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeRecommendationCard(title: String, imageRes: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        Image(painter = painterResource(imageRes), contentDescription = title, modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop)
        Text(title, Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 9.dp),
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeBottomItem(title: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = if (selected) AppColors.Theme else AppColors.MyDim,
            modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(2.dp))
        Text(title, color = if (selected) AppColors.Theme else AppColors.MyDim, fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
