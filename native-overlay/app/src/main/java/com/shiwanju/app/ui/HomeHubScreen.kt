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
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.Brush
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
    val banners = remember { listOf(R.drawable.home_banner_1, R.drawable.home_banner_2, R.drawable.home_banner_3) }
    val pager = rememberPagerState(pageCount = { banners.size })
    val layoutListState = rememberLazyListState(
        initialFirstVisibleItemIndex = vm.homeLayoutScrollIndex,
        initialFirstVisibleItemScrollOffset = vm.homeLayoutScrollOffset
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    LaunchedEffect(Unit) { preloadOfficialAccountImages(context.applicationContext) }
    LaunchedEffect(pager) {
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % banners.size)
        }
    }
    LaunchedEffect(layoutListState) {
        snapshotFlow { layoutListState.firstVisibleItemIndex to layoutListState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                vm.homeLayoutScrollIndex = index
                vm.homeLayoutScrollOffset = offset
            }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            // 轮播图与首排入口作为同一视觉区：渐变在底层，入口卡片绘制在渐变上方。
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(278.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.54f to Color.Transparent,
                                    0.72f to AppColors.MyBg.copy(alpha = 0.72f),
                                    1.00f to AppColors.MyBg
                                )
                            )
                        )
                )
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(214.dp + topInset)) {
                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                            Image(
                                painter = painterResource(banners[page]),
                                contentDescription = "首页轮播图",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        // 左上搜索胶囊：独立叠放在图片上，不参与图片底部渐变。
                        Row(
                            Modifier.align(Alignment.TopStart)
                                .padding(start = 16.dp, top = topInset + 38.dp)
                                .width(108.dp).height(32.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF777D83).copy(alpha = 0.58f))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = Color.White,
                                modifier = Modifier.size(17.dp))
                            Text("搜索", color = Color.White.copy(alpha = 0.94f), fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        // 原图为左下方短轨道 + 白色滑块，不使用居中圆点。
                        Box(
                            Modifier.align(Alignment.BottomStart)
                                .padding(start = 16.dp, bottom = 9.dp)
                                .width(42.dp).height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.34f))
                        ) {
                            Box(
                                Modifier.align(Alignment.CenterStart)
                                    .offset(x = (pager.currentPage * 11).dp)
                                    .width(9.dp).height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                            )
                        }
                    }

                    // 首排入口保持现有文案页/文章页功能和卡片样式。
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HomePrimaryEntry("文章页", Icons.Outlined.Article,
                            Modifier.weight(1f).height(HOME_ENTRY_HEIGHT.dp)) {
                            onNavigate("xingtu_article_editor_v4")
                        }
                        HomePrimaryEntry("文案页", Icons.Outlined.Create,
                            Modifier.weight(1f).height(HOME_ENTRY_HEIGHT.dp)) {
                            onNavigate("layout")
                        }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                    Modifier.width(cardWidth).clip(RoundedCornerShape(6.dp)).clickable {
                                        vm.homeLayoutScrollIndex = layoutListState.firstVisibleItemIndex
                                        vm.homeLayoutScrollOffset = layoutListState.firstVisibleItemScrollOffset
                                        vm.selectLayout(layout.id)
                                        onNavigate("layout")
                                    }
                                ) {
                                    coil.compose.AsyncImage(
                                        model = homeLayoutPreviewImage(layout.name),
                                        contentDescription = layout.name,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(6.dp)).background(AppColors.Field),
                                        contentScale = ContentScale.Crop
                                    )
                                    Text(layout.name, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                        color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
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
