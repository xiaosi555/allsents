package com.shiwanju.app.ui

import com.shiwanju.app.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlin.math.floor

private const val HOME_ENTRY_HEIGHT = 72

/** 24x24 stroke-only homepage icon set; artwork stays within the 3..21 safe area. */
private val homeLinePaths = mapOf(
    "search" to listOf("M10.8 4.5a6.3 6.3 0 1 0 0 12.6a6.3 6.3 0 0 0 0-12.6Z", "M15.4 15.4L20.5 20.5"),
    "text" to listOf("M4 6V4.5H20V6", "M12 4.5V20", "M8 20H16"),
    "article" to listOf("M5 3.5H16L19.5 7V20.5H5Z", "M16 3.5V7H19.5", "M8 11H16", "M8 14.5H16", "M8 18H13"),
    "edit" to listOf("M4 5H13", "M4 9H11", "M4 13H10", "M4 17H9", "M14.5 15.5L19.8 10.2L21 11.4L15.7 16.7L13.5 17.5Z"),
    "book" to listOf("M12 6.2C9.4 4.6 6.5 4.4 3.5 5.5V19C6.5 17.9 9.4 18.1 12 19.7", "M12 6.2C14.6 4.6 17.5 4.4 20.5 5.5V19C17.5 17.9 14.6 18.1 12 19.7", "M12 6.2V19.7"),
    "swap" to listOf("M4 8H19", "M15.5 4.5L19 8L15.5 11.5", "M20 16H5", "M8.5 12.5L5 16L8.5 19.5"),
    "photo" to listOf("M4 7H16V19H4Z", "M8 7V4H20V16H16", "M6.5 16L9.5 12.5L12 15L14 13L16 15"),
    "quilt" to listOf("M4 4H20V20H4Z", "M12 4V20", "M4 12H20", "M8 4V12", "M16 12V20"),
    "apps" to listOf("M4 4H9V9H4Z", "M15 4H20V9H15Z", "M4 15H9V20H4Z", "M15 15H20V20H15Z"),
    "sparkle" to listOf("M12 3.5L13.8 9.2L19.5 11L13.8 12.8L12 18.5L10.2 12.8L4.5 11L10.2 9.2Z"),
    "layers" to listOf("M12 4L20 8L12 12L4 8Z", "M4 12L12 16L20 12", "M4 16L12 20L20 16"),
    "dashboard" to listOf("M4 4H20V20H4Z", "M4 10H20", "M10 4V20", "M15 10V20"),
    "more" to listOf("M5 12H5.1", "M12 12H12.1", "M19 12H19.1"),
    "house" to listOf("M3.5 11L12 4L20.5 11", "M5.5 9.5V20H18.5V9.5", "M9.5 20V14H14.5V20"),
    "account" to listOf("M12 12A4 4 0 1 0 12 4A4 4 0 0 0 12 12Z", "M4.5 20C5.2 16.7 8 15 12 15C16 15 18.8 16.7 19.5 20"),
    "wechat" to listOf("M10.5 14.5C6.6 14.5 3.5 12.2 3.5 9.3C3.5 6.4 6.6 4.2 10.5 4.2C14.4 4.2 17.5 6.4 17.5 9.3", "M13.5 19.5C17.4 19.5 20.5 17.4 20.5 14.7C20.5 12 17.4 9.8 13.5 9.8C9.6 9.8 6.5 12 6.5 14.7C6.5 16.1 7.5 17.4 9 18.2L8.5 20Z")
)

private fun homeLineIcon(name: String): ImageVector {
    val paths = homeLinePaths[name] ?: homeLinePaths.getValue("more")
    return ImageVector.Builder(name = "HomeLine_" + name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        paths.forEach { data ->
            addPath(pathData = PathParser().parsePathString(data).toNodes(), fill = SolidColor(Color.Transparent), stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()
}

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
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    // App launch is routed to HomeHubScreen; start image preloading immediately in background.
    LaunchedEffect(Unit) {
        preloadOfficialAccountImages(context.applicationContext)
    }

    LaunchedEffect(pager) {
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % banners.size, animationSpec = tween(durationMillis = 800))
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

    // Keep the hero compact: the banner should not push both entry rows too far down.
    // The image itself remains full-width and extends behind the first row via `overlap`.
    // Reference screenshot dimensions are pixels, not dp; use a compact dp-scaled hero.
    // Keep the carousel around 30% of the app window, with a firm cap to prevent tall screens expanding it.
    val bannerHeight = (screenHeight * 0.30f).coerceIn(200.dp, 300.dp) + topInset
    // Entry cards overlap the carousel only slightly, matching the reference composition.
    val overlap = 16.dp
    // Each banner owns a preset theme; pager progress interpolates both entry rows together.
    val themeColors = remember {
        listOf(
            Color(0xFF40549A), Color(0xFFAD5273), Color(0xFF347E78)
        )
    }
    val pagePosition = pager.currentPage + pager.currentPageOffsetFraction
    val basePage = floor(pagePosition).toInt()
    val fraction = (pagePosition - basePage).coerceIn(0f, 1f)
    val fromColor = themeColors[((basePage % themeColors.size) + themeColors.size) % themeColors.size]
    val toColor = themeColors[(((basePage + 1) % themeColors.size) + themeColors.size) % themeColors.size]
    val activeTheme = lerp(fromColor, toColor, fraction)
    // Keep the lower card gradient tied to the active theme instead of a fixed blue tint.
    val cardEnd = lerp(activeTheme, Color.Black, 0.18f)

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // 首页内容整体滚动；底部导航继续固定。轮播图、渐变与第一排入口采用叠层布局。
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .height(bannerHeight + 84.dp + 12.dp + 76.dp - overlap)
            ) {
                // 底层轮播图片延伸到第一排卡片背后，避免图片与功能区被硬性切开。
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(bannerHeight + overlap)) { page ->
                    Image(
                        painter = painterResource(banners[page]),
                        contentDescription = "首页轮播图",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                // 渐变覆盖图片下部，并延伸至第一排卡片背后；不遮挡前景交互。
                Box(
                    Modifier.fillMaxWidth()
                        .height(bannerHeight + 56.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.68f to Color(0xCC000000),
                                0.88f to Color(0xF5000000),
                                1f to Color(0xFF000000)
                            )
                        )
                )

                // Fixed search overlay stays in place while the banner artwork changes.
                Row(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 16.dp, top = topInset + 92.dp)
                        .width(210.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White.copy(alpha = 0.28f))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(homeLineIcon("search"), contentDescription = "搜索", tint = Color.White,
                        modifier = Modifier.size(25.dp))
                    Text("搜索文案、版式", color = Color.White.copy(alpha = 0.92f), fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                // 分页器靠左放置在轮播区下沿，支持点击与手势滑动。
                Row(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 16.dp)
                        .offset(y = bannerHeight - 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    banners.indices.forEach { index ->
                        Box(
                            Modifier.width(if (pager.currentPage == index) 26.dp else 10.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = if (pager.currentPage == index) 1f else .48f))
                                .clickable { scope.launch { pager.animateScrollToPage(index, animationSpec = tween(durationMillis = 800)) } }
                        )
                    }
                }

                // 功能卡片位于渐变层上方；第一排84dp、第二排76dp，控制整体首屏高度。
                Column(
                    Modifier.fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = bannerHeight - overlap, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomePrimaryEntry(
                            "文案页", homeLineIcon("text"),
                            Modifier.weight(1f).height(84.dp), activeTheme, cardEnd
                        ) { onNavigate("layout") }
                        HomePrimaryEntry(
                            "文章页", homeLineIcon("article"),
                            Modifier.weight(1f).height(84.dp), activeTheme, cardEnd
                        ) { onNavigate("xingtu_article_editor_v4") }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeSecondaryEntry("拾万句", homeLineIcon("wechat"), Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("my:official") }
                        HomeSecondaryEntry("文案", homeLineIcon("note"), Modifier.weight(1f), activeTheme, cardEnd) { }
                        HomeSecondaryEntry("阅读", homeLineIcon("book"), Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("readest_library") }
                        HomeSecondaryEntry("转换", homeLineIcon("swap"), Modifier.weight(1f), activeTheme, cardEnd) { }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val copyLayouts = vm.data.layout.filter { it.category == "文案" }
                Spacer(Modifier.height(8.dp))

                val toolItems: List<Pair<String, ImageVector>> = listOf(
                    "图片工具" to homeLineIcon("photo"), "文案记录" to homeLineIcon("note"),
                    "版式" to homeLineIcon("quilt"), "更多" to homeLineIcon("apps"),
                    "装饰" to homeLineIcon("sparkle"), "图层" to homeLineIcon("layers"),
                    "版式" to homeLineIcon("dashboard"), "其他" to homeLineIcon("more")
                )
                toolItems.chunked(4).forEachIndexed { rowIndex, items ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEachIndexed { itemIndex, (label, icon) ->
                            when {
                                rowIndex == 0 && itemIndex == 0 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f))
                                rowIndex == 0 && itemIndex == 1 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:texts") }
                                rowIndex == 0 && itemIndex == 2 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:layouts") }
                                rowIndex == 0 && itemIndex == 3 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:more") }
                                else -> HomeToolEntry(label, icon, Modifier.weight(1f))
                            }
                        }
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
                                    Text(
                                        layout.name,
                                        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                        color = AppColors.MyText, fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium, maxLines = 1,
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
            HomeBottomItem("首页", homeLineIcon("house"), homeLineIcon("house-selected"), true, Modifier.weight(1f)) { }
            HomeBottomItem("我的", homeLineIcon("account"), homeLineIcon("account-selected"), false, Modifier.weight(1f)) { onNavigate("my") }
        }
    }
}

@Composable
private fun HomePrimaryEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier,
    startColor: Color, endColor: Color, onClick: () -> Unit
) {
    Box(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .clickable(onClick = onClick)
    ) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(34.dp))
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun HomeSecondaryEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier,
    startColor: Color, endColor: Color, onClick: () -> Unit
) {
    Column(
        modifier.height(76.dp).clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeToolEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null
) {
    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp))
        .clickable { onClick?.invoke() },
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
private fun HomeBottomItem(title: String, icon: ImageVector, selectedIcon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(if (selected) selectedIcon else icon, contentDescription = title, tint = if (selected) AppColors.Theme else AppColors.MyDim,
            modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(2.dp))
        Text(title, color = if (selected) AppColors.Theme else AppColors.MyDim, fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
