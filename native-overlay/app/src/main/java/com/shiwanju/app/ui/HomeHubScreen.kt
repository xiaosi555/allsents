package com.shiwanju.app.ui

import kotlinx.coroutines.withContext

import kotlinx.coroutines.Dispatchers

import coil.request.ImageRequest

import coil.imageLoader

import coil.ImageLoader
import coil.compose.AsyncImage

import androidx.compose.runtime.mutableStateOf

import androidx.core.graphics.drawable.toBitmap

import android.graphics.Color as AndroidColor

import android.graphics.Bitmap

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.ContextWrapper
import android.app.Activity

import com.shiwanju.app.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlin.math.floor
import java.util.Calendar

private const val HOME_ENTRY_HEIGHT = 72

private tailrec fun Context.findHomeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHomeActivity()
    else -> null
}

private val HOME_BANNER_URLS = listOf(
    "https://res.cloudinary.com/divete82s/image/upload/v1796194883/njufrpbsnwm7na4jxgbv.jpg",
    "https://res.cloudinary.com/divete82s/image/upload/v1755068045/lgub8j5qizwtflrwqhtt.jpg",
    "https://res.cloudinary.com/divete82s/image/upload/v1755072248/moay5s5wbvxawnl9ipy5.jpg",
    "https://res.cloudinary.com/divete82s/image/upload/v1755073101/um3dqh4asafab1wkkstp.jpg",
    "https://res.cloudinary.com/divete82s/image/upload/v1755074103/wi1f9pdhxae5zbgtbxfs.jpg"
)

/**
 * Samples a small decoded image and selects its most visually representative color.
 * Quantized RGB buckets keep the calculation cheap and avoid another APK dependency.
 */
private suspend fun extractHomeImageColor(
    context: Context,
    imageLoader: ImageLoader,
    imageUrl: String
): Color = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .size(96)
            .allowHardware(false)
            .build()
        val drawable = imageLoader.execute(request).drawable
            ?: return@runCatching Color(0xFF40549A)
        val bitmap = drawable.toBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        val counts = IntArray(4096)
        val redSums = LongArray(4096)
        val greenSums = LongArray(4096)
        val blueSums = LongArray(4096)
        val saturationSums = FloatArray(4096)
        val hsv = FloatArray(3)

        // Preserve the original homepage color sampling: analyze the whole banner image.
        // The gradient is independent; its sampling region must not change card colors.
        pixels.forEach { pixel ->
            if (AndroidColor.alpha(pixel) < 180) return@forEach
            val red = AndroidColor.red(pixel)
            val green = AndroidColor.green(pixel)
            val blue = AndroidColor.blue(pixel)
            AndroidColor.RGBToHSV(red, green, blue, hsv)
            if (hsv[2] < 0.10f || hsv[2] > 0.98f) return@forEach

            val bucket = ((red shr 4) shl 8) or ((green shr 4) shl 4) or (blue shr 4)
            counts[bucket]++
            redSums[bucket] += red.toLong()
            greenSums[bucket] += green.toLong()
            blueSums[bucket] += blue.toLong()
            saturationSums[bucket] += hsv[1]
        }

        var bestBucket = -1
        var bestScore = -1.0
        for (bucket in counts.indices) {
            val count = counts[bucket]
            if (count == 0) continue
            val averageSaturation = saturationSums[bucket] / count
            val score = count * (0.62 + averageSaturation * 0.85)
            if (score > bestScore) {
                bestScore = score
                bestBucket = bucket
            }
        }
        if (bestBucket < 0) return@runCatching Color(0xFF40549A)

        val count = counts[bestBucket].toLong()
        val red = (redSums[bestBucket] / count).toInt()
        val green = (greenSums[bestBucket] / count).toInt()
        val blue = (blueSums[bestBucket] / count).toInt()
        Color(AndroidColor.rgb(red, green, blue)).darkenForHomeEntryText()
    }.getOrElse { Color(0xFF40549A) }
}

private fun Color.darkenForHomeEntryText(): Color {
    fun linear(channel: Float): Float =
        if (channel <= 0.04045f) channel / 12.92f
        else Math.pow(((channel + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()

    var result = this
    repeat(12) {
        val luminance = 0.2126f * linear(result.red) +
            0.7152f * linear(result.green) + 0.0722f * linear(result.blue)
        if (luminance <= 0.18f) return result
        result = Color(result.red * 0.86f, result.green * 0.86f, result.blue * 0.86f, result.alpha)
    }
    return result
}


/** 24x24 stroke-only homepage icon set; artwork stays within the 3..21 safe area. */
private fun homeLineIcon(name: String): ImageVector = appLineIconVector(name)

/**
 * Filled homepage shortcut icons. Kept separate from the global line icon set so
 * this visual refresh affects only the six primary homepage destinations.
 */
private fun homeFilledIcon(name: String): ImageVector {
    val shapes = when (name) {
        "copy-page" -> listOf(
            "M8 2.5H17.2L21 6.4V18.8H8C7.2 18.8 6.6 18.2 6.6 17.4V3.9C6.6 3.1 7.2 2.5 8 2.5Z M16.5 4.1V7H19.4Z",
            "M5.2 5.2H14.4L18.2 9.1V20.1C18.2 20.9 17.6 21.5 16.8 21.5H5.2C4.4 21.5 3.8 20.9 3.8 20.1V6.6C3.8 5.8 4.4 5.2 5.2 5.2Z M13.7 6.8V9.7H16.6Z M6.7 12H15.3V13.4H6.7Z M6.7 15.2H15.3V16.6H6.7Z M6.7 18.4H12.8V19.8H6.7Z"
        )
        "article-page" -> listOf(
            "M4.2 3H19.8C20.5 3 21 3.5 21 4.2V19.8C21 20.5 20.5 21 19.8 21H4.2C3.5 21 3 20.5 3 19.8V4.2C3 3.5 3.5 3 4.2 3Z M5.5 5.2H18.5V7.2H5.5Z M5.5 8.8H10.8V14.8H5.5Z M12.2 8.8H18.5V10.1H12.2Z M12.2 11.4H18.5V12.7H12.2Z M12.2 14H18.5V15.3H12.2Z M5.5 16.2H18.5V17.6H5.5Z"
        )
        "wechat-bubbles" -> listOf(
            "M12 3.8C7.5 3.8 4 6.5 4 9.9C4 11.9 5.3 13.6 7.4 14.7L7 17.6L10.1 15.8C10.7 15.9 11.3 16 12 16C16.4 16 20 13.3 20 9.9C20 6.5 16.4 3.8 12 3.8Z M8 8.8A1 1 0 1 0 8 10.8A1 1 0 1 0 8 8.8Z M15 8.8A1 1 0 1 0 15 10.8A1 1 0 1 0 15 8.8Z"
        )
        "note-card" -> listOf(
            "M6 3.5H18A2 2 0 0 1 20 5.5V18.5A2 2 0 0 1 18 20.5H6A2 2 0 0 1 4 18.5V5.5A2 2 0 0 1 6 3.5Z M8 8H16V9.6H8Z M8 11.5H16V13.1H8Z M8 15H13.5V16.6H8Z"
        )
        "open-book" -> listOf(
            "M12 6.2C9.6 4.5 6.4 4.2 3.5 5.2V18.8C6.5 17.8 9.5 18.2 12 20C14.5 18.2 17.5 17.8 20.5 18.8V5.2C17.6 4.2 14.4 4.5 12 6.2Z M11.2 7.4V18.2H12.8V7.4Z"
        )
        "swap-arrows" -> listOf(
            "M4 7.2H17L13.7 3.9L15.1 2.5L20.8 8.2L15.1 13.9L13.7 12.5L17 9.2H4Z",
            "M20 16.8H7L10.3 20.1L8.9 21.5L3.2 15.8L8.9 10.1L10.3 11.5L7 14.8H20Z"
        )
        else -> listOf("M12 3L21 12L12 21L3 12Z")
    }
    return ImageVector.Builder(
        name = "HomeFilled_" + name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        shapes.forEach { data ->
            addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                pathFillType = if (name in setOf("copy-page", "article-page", "wechat-bubbles", "note-card", "open-book")) androidx.compose.ui.graphics.PathFillType.EvenOdd else androidx.compose.ui.graphics.PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                stroke = null
            )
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
    // Homepage carousel uses the five images supplied by the user.
    val banners = remember { HOME_BANNER_URLS }
    // Use a large virtual page range so the carousel can advance across the last/first
    // image boundary with the same forward animation as every other page.
    val initialBannerPage = remember(banners.size) {
        (Int.MAX_VALUE / 2 / banners.size) * banners.size
    }
    val pager = rememberPagerState(
        initialPage = initialBannerPage,
        pageCount = { Int.MAX_VALUE }
    )
    val layoutListState = rememberLazyListState(
        initialFirstVisibleItemIndex = vm.homeLayoutScrollIndex,
        initialFirstVisibleItemScrollOffset = vm.homeLayoutScrollOffset
    )
    val scope = rememberCoroutineScope()
    val isMySection = vm.screen == "my" || vm.screen.startsWith("my:")
    // MyScreen owns its nested route stack; mirror that state so every nested page hides the shared TabBar.
    val isMyChildPage = remember(vm.screen) { mutableStateOf(vm.screen.startsWith("my:")) }
    val context = LocalContext.current
    val homeOfficialArticles = remember(context) { loadOfficialArticlesForHome(context) }
    val homeScrollPrefs = remember(context) {
        context.getSharedPreferences("home_scroll_state", Context.MODE_PRIVATE)
    }
    val homeScrollState = rememberScrollState(
        initial = homeScrollPrefs.getInt("home_vertical_scroll", 0)
    )
    LaunchedEffect(homeScrollState) {
        snapshotFlow { homeScrollState.value }
            .collect { value ->
                homeScrollPrefs.edit().putInt("home_vertical_scroll", value).apply()
            }
    }
    val hostView = LocalView.current
    val density = LocalDensity.current
    val collapseProgress = (
        (homeScrollState.value - with(density) { 120.dp.roundToPx() }).toFloat() /
            with(density) { 80.dp.toPx() }
        ).coerceIn(0f, 1f)
    SideEffect {
        context.findHomeActivity()?.window?.let { window ->
            // The expanded hero uses white icons; the sticky surface switches to
            // theme-aware status-bar contrast as it fades in below the safe area.
            val useDarkIcons = if (isMySection) AppColors.MyBg.luminance() > 0.5f else collapseProgress >= 0.5f && AppColors.MyBg.luminance() > 0.5f
            WindowCompat.getInsetsController(window, hostView).isAppearanceLightStatusBars = useDarkIcons
        }
    }
    val imageLoader = remember(context) { context.imageLoader }
    val bannerAccents = remember(banners) { mutableStateOf(List(banners.size) { Color(0xFF40549A) }) }
    LaunchedEffect(banners, imageLoader) {
        banners.forEachIndexed { index, imageUrl ->
            launch {
                val extracted = extractHomeImageColor(context.applicationContext, imageLoader, imageUrl)
                bannerAccents.value = bannerAccents.value.toMutableList().also { it[index] = extracted }
            }
        }
    }
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    // App launch is routed to HomeHubScreen; start image preloading immediately in background.
    LaunchedEffect(Unit) {
        preloadOfficialAccountImages(context.applicationContext)
    }

    LaunchedEffect(pager) {
        while (true) {
            // Wait for the user gesture to settle, then give the current image a full dwell time.
            snapshotFlow { pager.isScrollInProgress }.first { scrolling -> !scrolling }
            delay(4500)
            if (!pager.isScrollInProgress) {
                // Isolate animation cancellation from the parent loop. A finger drag may
                // interrupt this animation, but automatic playback remains alive.
                val animation = launch {
                    pager.animateScrollToPage(
                        pager.currentPage + 1,
                        animationSpec = tween(durationMillis = 800)
                    )
                }
                animation.join()
            }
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
    val bannerHeight = (screenHeight * 0.30f).coerceIn(200.dp, 300.dp) + topInset - 40.dp
    // The hero and shortcut rows visually collapse while the lower homepage content
    // moves into place beneath the sticky navigation, without changing scroll state.
    val overlap = 16.dp
    val homeHeaderHeight = bannerHeight + 84.dp + 12.dp + 76.dp - overlap
    val scrollOffsetDp = with(density) { homeScrollState.value.toDp() }
    val collapsedContentOffset = (
        homeHeaderHeight + 176.dp - scrollOffsetDp - topInset - 64.dp
    ).coerceAtLeast(0.dp) * collapseProgress
    // Both entry rows follow the dominant color extracted from the current carousel image.
    // Keep the existing swipe interpolation so the color transition remains smooth.
    // Keep fractional interpolation precise even though the virtual page index is large.
    val pagePosition = pager.currentPage.toDouble() + pager.currentPageOffsetFraction.toDouble()
    val basePage = floor(pagePosition).toLong()
    val fraction = (pagePosition - basePage.toDouble()).toFloat().coerceIn(0f, 1f)
    val fromIndex = Math.floorMod(basePage, banners.size.toLong()).toInt()
    val toIndex = (fromIndex + 1) % banners.size
    val activeTheme = lerp(bannerAccents.value[fromIndex], bannerAccents.value[toIndex], fraction)
    // Keep the lower card gradient tied to the active theme instead of a fixed blue tint.
    // Reduce only the card-fill darkening so both entry rows retain the sampled theme color.
    val cardEnd = lerp(activeTheme, Color.Black, 0.06f)

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // 首页内容整体滚动；底部导航继续固定。轮播图、渐变与第一排入口采用叠层布局。
        if (isMySection) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MyScreen(vm, initialRoute = if (vm.screen.startsWith("my:")) vm.screen.substringAfter("my:") else "home", onChildRouteChanged = { isMyChildPage.value = it })
            }
        } else {
        Box(Modifier.weight(1f).fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(homeScrollState)
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .height(homeHeaderHeight)
                    .graphicsLayer { alpha = 1f - collapseProgress }
            ) {
                // 底层轮播图片延伸到第一排卡片背后，避免图片与功能区被硬性切开。
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(bannerHeight + overlap)) { page ->
                    coil.compose.AsyncImage(
                        model = banners[page % banners.size],
                        contentDescription = "首页轮播图",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                // 渐变只覆盖横幅底部 35%；前 1/3 保持透明，约 2/3 后才逐步加深。
                // 终点严格使用页面背景色，避免渐变尾部与下方内容出现色差。
                val gradientBase = AppColors.MyBg
                val gradientTint = androidx.compose.ui.graphics.lerp(activeTheme, Color.Black, 0.22f)
                val gradientStops = when (HomeGradientStyle.mode.intValue) {
                    1 -> arrayOf(
                        0f to Color.Transparent, 0.30f to Color.Transparent,
                        0.48f to gradientBase.copy(alpha = 0.012f),
                        0.64f to gradientBase.copy(alpha = 0.055f),
                        0.79f to gradientBase.copy(alpha = 0.25f),
                        0.92f to gradientBase.copy(alpha = 0.78f),
                        1f to gradientBase
                    )
                    2 -> arrayOf(
                        0f to Color.Transparent, 0.34f to Color.Transparent,
                        0.50f to gradientBase.copy(alpha = 0.008f),
                        0.66f to gradientBase.copy(alpha = 0.035f),
                        0.82f to gradientBase.copy(alpha = 0.30f),
                        0.94f to gradientBase.copy(alpha = 0.88f),
                        1f to gradientBase
                    )
                    3 -> arrayOf(
                        0f to Color.Transparent, 0.28f to Color.Transparent,
                        0.46f to gradientBase.copy(alpha = 0.018f),
                        0.64f to gradientBase.copy(alpha = 0.075f),
                        0.80f to gradientBase.copy(alpha = 0.22f),
                        0.91f to gradientBase.copy(alpha = 0.82f),
                        1f to gradientBase
                    )
                    else -> arrayOf(
                        0f to Color.Transparent, 0.32f to Color.Transparent,
                        0.49f to gradientBase.copy(alpha = 0.010f),
                        0.66f to gradientBase.copy(alpha = 0.045f),
                        0.81f to gradientBase.copy(alpha = 0.27f),
                        0.93f to gradientBase.copy(alpha = 0.84f),
                        1f to gradientBase
                    )
                }
                val tintStops = arrayOf(
                    0f to Color.Transparent,
                    0.34f to Color.Transparent,
                    0.62f to gradientTint.copy(alpha = 0.025f),
                    0.80f to gradientTint.copy(alpha = 0.11f),
                    0.92f to gradientTint.copy(alpha = 0.035f),
                    1f to Color.Transparent
                )
                Box(
                    Modifier.fillMaxWidth()
                        .align(Alignment.TopStart)
                        .offset(y = bannerHeight * 0.65f)
                        .height(bannerHeight * 0.35f + overlap)
                ) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = tintStops)))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = gradientStops)))
                }

                // 右侧圆形搜索入口：尺寸等于高度，右边距与原左边距一致。
                Box(
                    Modifier.fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(end = 16.dp, top = topInset + 12.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        Modifier.size(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            homeLineIcon("search"),
                            contentDescription = "搜索",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // 固定 40×3dp 轨道；内部白色进度块按轮播总页数等分并平滑移动。
                val indicatorSegmentWidth = 40.dp / banners.size.toFloat()
                // Include the live drag fraction so the indicator follows the finger continuously,
                // rather than jumping only after the pager settles on the next page.
                val virtualIndicatorPosition =
                    pager.currentPage.toDouble() + pager.currentPageOffsetFraction.toDouble()
                val indicatorPagePosition = (
                    ((virtualIndicatorPosition % banners.size) + banners.size) % banners.size
                ).toFloat()
                // Follow the pager's live fractional position directly. Avoid an animated
                // state here: animation adds lag while the user is dragging the banner.
                val indicatorOffset = indicatorSegmentWidth * indicatorPagePosition
                Box(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 16.dp)
                        .offset(y = bannerHeight - 26.dp)
                        .width(40.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        Modifier.offset(x = indicatorOffset)
                            .width(indicatorSegmentWidth)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }

                // 功能卡片位于渐变层上方；第一排60dp、第二排76dp，控制整体首屏高度。
                Column(
                    Modifier.fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = bannerHeight - overlap, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomePrimaryEntry(
                            "文案页", homeFilledIcon("copy-page"),
                            Modifier.weight(1f).height(74.dp), activeTheme, cardEnd
                        ) { onNavigate("layout") }
                        HomePrimaryEntry(
                            "文章页", homeFilledIcon("article-page"),
                            Modifier.weight(1f).height(74.dp), activeTheme, cardEnd
                        ) { onNavigate("xingtu_article_editor_v4") }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeSecondaryEntry("拾万句", homeFilledIcon("wechat-bubbles"), Modifier.weight(1f), activeTheme, cardEnd, emphasize = true) { onNavigate("my:official") }
                        HomeSecondaryEntry("文案", homeFilledIcon("note-card"), Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("quote_cards") }
                        HomeSecondaryEntry("阅读", homeFilledIcon("open-book"), Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("readest_library") }
                        HomeSecondaryEntry("转换", homeFilledIcon("swap-arrows"), Modifier.weight(1f), activeTheme, cardEnd) { onNavigate("conversion") }
                    }
                }
            }

            Column(
                // Lift the content edge slightly so it covers the final gradient tail without a seam.
                Modifier.fillMaxWidth()
                    .offset(y = (-12).dp - collapsedContentOffset)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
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

                // Daily ten quotes are sampled across every category/source file and kept
                // stable for the local calendar day. Clearing app data/reinstalling reshuffles.
                val dailyTenPrefs = remember(context) {
                    context.getSharedPreferences("quote_card_interactions", Context.MODE_PRIVATE)
                }
                val allDailyQuotes = remember(vm.data.files.text) {
                    var quoteOrder = 0L
                    vm.data.files.text.flatMap { module ->
                        val category = module.category.ifBlank { module.name.ifBlank { "未分类" } }
                        quoteEntries(module.content).mapIndexed { index, raw ->
                            parseQuoteCard(module.id + ":" + index, category, raw, quoteOrder++)
                        }
                    }
                }
                val dailyTenDate = remember {
                    val calendar = Calendar.getInstance()
                    "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.DAY_OF_YEAR)}"
                }
                val dailyTenQuotes = remember(allDailyQuotes, dailyTenDate) {
                    val savedDate = dailyTenPrefs.getString("daily_ten_date", null)
                    val savedIds = dailyTenPrefs.getString("daily_ten_ids", null)
                        ?.lineSequence()?.filter(String::isNotBlank)?.toList().orEmpty()
                    val savedQuotes = if (savedDate == dailyTenDate) {
                        savedIds.mapNotNull { id -> allDailyQuotes.firstOrNull { it.id == id } }
                    } else emptyList()
                    val selected = if (
                        savedQuotes.size == minOf(10, allDailyQuotes.size) &&
                        savedQuotes.map { it.id }.distinct().size == savedQuotes.size
                    ) {
                        savedQuotes
                    } else {
                        allDailyQuotes.shuffled().take(10)
                    }
                    if (savedDate != dailyTenDate || savedIds != selected.map { it.id }) {
                        dailyTenPrefs.edit()
                            .putString("daily_ten_date", dailyTenDate)
                            .putString("daily_ten_ids", selected.joinToString("\n") { it.id })
                            .apply()
                    }
                    selected
                }

                Spacer(Modifier.height(8.dp))
                Text("每日十句", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (dailyTenQuotes.isNotEmpty()) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cardWidth = (maxWidth - 32.dp) / 3.5f
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(end = 1.dp)
                        ) {
                            items(dailyTenQuotes, key = { it.id }) { quote ->
                                Box(
                                    modifier = Modifier.width(cardWidth).height(136.dp)
                                        .clip(CutCornerShape(18.dp))
                                        .background(AppColors.MyCard)
                                        .clickable {
                                            dailyTenPrefs.edit().putString("open_quote_id", quote.id).apply()
                                            onNavigate("quote_cards")
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = quote.text,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 16.dp),
                                        color = AppColors.MyText,
                                        fontSize = 12.sp,
                                        lineHeight = 19.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("拾万句", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (homeOfficialArticles.isNotEmpty()) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cardWidth = (maxWidth - 32.dp) / 3.5f
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(end = 1.dp)
                        ) {
                            items(homeOfficialArticles, key = { it.url }) { article ->
                                Column(
                                    modifier = Modifier.width(cardWidth)
                                        .clickable {
                                            val articleUri = Uri.parse(article.url)
                                            val openedInWechat = runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, articleUri)
                                                        .setPackage("com.tencent.mm")
                                                )
                                            }.isSuccess
                                            if (!openedInWechat) {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, articleUri))
                                                }
                                            }
                                        }
                                ) {
                                    AsyncImage(
                                        model = article.cover,
                                        contentDescription = article.title,
                                        modifier = Modifier.fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.CenterEnd
                                    )
                                    Text(
                                        text = article.title,
                                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                                        color = AppColors.MyText,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (collapseProgress > 0f) {
            // The sticky surface includes the status-bar backdrop, while its 64dp
            // interactive row remains entirely below the system status-bar inset.
            Box(
                Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topInset + 64.dp)
                    .background(AppColors.MyBg)
                    .graphicsLayer { alpha = collapseProgress }
            ) {
                Row(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(activeTheme, cardEnd)))
                            .clickable { onNavigate("layout") }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(homeFilledIcon("copy-page"), contentDescription = "文案页", tint = Color.White, modifier = Modifier.size(22.dp))
                            Text("文案页", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(activeTheme, cardEnd)))
                            .clickable { onNavigate("xingtu_article_editor_v4") }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(homeFilledIcon("article-page"), contentDescription = "文章页", tint = Color.White, modifier = Modifier.size(22.dp))
                            Text("文章页", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier.width(48.dp).height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(activeTheme, cardEnd)))
                            .clickable {
                                scope.launch {
                                    homeScrollState.animateScrollTo(
                                        0,
                                        animationSpec = tween(durationMillis = 520)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(homeLineIcon("chevron-down"), contentDescription = "回到顶部", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        }
        }

        // The My root page keeps the shared tab bar; My child pages do not.
        if (!vm.screen.startsWith("my:") && !(isMySection && isMyChildPage.value)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(52.dp)
        ) {
            val tabWidth = maxWidth / 2
            val indicatorWidth = 16.dp
            val indicatorOffsetTarget = (tabWidth - indicatorWidth) / 2 + tabWidth * if (isMySection) 1 else 0
            val indicatorOffset = androidx.compose.animation.core.animateDpAsState(
                targetValue = indicatorOffsetTarget,
                animationSpec = tween(durationMillis = 280),
                label = "homeTabIndicator"
            ).value

            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                HomeBottomItem("首页", !isMySection, Modifier.weight(1f)) {
                    while (vm.screen != "home" && vm.goBackScreen()) { }
                }
                HomeBottomItem("我的", isMySection, Modifier.weight(1f)) {
                    if (!isMySection) onNavigate("my")
                }
            }

            Box(
                Modifier.align(Alignment.BottomStart)
                    .offset(x = indicatorOffset, y = (-7).dp)
                    .width(indicatorWidth)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AppColors.Theme)
            )
        }
        }
    }
}

@Composable
private fun HomePrimaryEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier,
    startColor: Color, endColor: Color, onClick: () -> Unit
) {
    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)
    ) {
        Row(
            Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun HomeSecondaryEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier,
    startColor: Color, endColor: Color, emphasize: Boolean = false, onClick: () -> Unit
) {
    Column(
        modifier.height(74.dp).clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (title == "拾万句") {
            val logoMask = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.app_logo)
            Canvas(
                Modifier.size(24.dp)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            ) {
                drawCircle(Color(0xFF01CC7A))
                val maskSize = size.minDimension * (16f / 24f)
                val offset = androidx.compose.ui.geometry.Offset(
                    (size.width - maskSize) / 2f,
                    (size.height - maskSize) / 2f
                )
                drawImage(
                    image = logoMask,
                    dstOffset = androidx.compose.ui.unit.IntOffset(offset.x.toInt(), offset.y.toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(maskSize.toInt(), maskSize.toInt()),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut
                )
            }
        } else {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(if (emphasize) 28.dp else 26.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeToolEntry(
    title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null
) {
    Column(modifier.height(66.dp).clip(RoundedCornerShape(4.dp))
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
private fun HomeBottomItem(title: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxHeight().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            color = AppColors.MyText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
