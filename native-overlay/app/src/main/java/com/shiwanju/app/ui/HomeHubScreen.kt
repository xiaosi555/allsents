package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler

import kotlinx.coroutines.withContext

import kotlinx.coroutines.Dispatchers

import coil.request.ImageRequest
import coil.request.CachePolicy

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
import android.widget.Toast

import com.shiwanju.app.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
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
        val request = ImageRequest.Builder(context.applicationContext)
            .data(imageUrl)
            .size(96)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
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



// Original supplied SVG paths, compressed to avoid adding nine runtime XML parsers.
private const val HOME_SVG_DATA = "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"
private data class HomeSvgGlyph(val bounds: FloatArray, val paths: List<Pair<Boolean, androidx.compose.ui.graphics.Path>>)
private val suppliedHomeGlyphs: Map<String, HomeSvgGlyph> by lazy {
    mapOf(
        "文案记录" to HomeSvgGlyph(floatArrayOf(0f, 0f, 1024f, 1024f), listOf(false to androidx.compose.ui.graphics.vector.PathParser().parsePathString("M903.736889 323.982222c49.038222 0 88.746667 39.822222 88.803555 88.860445v444.188444c0 49.095111-39.765333 88.860444-88.803555 88.860445H148.593778c-49.038222 0-88.803556-39.822222-88.803556-88.860445V412.842667c0-49.038222 39.822222-88.860444 88.803556-88.860445h755.143111z m-489.244445 127.544889a39.424 39.424 0 0 0 0 78.848H480.142222v131.584a39.424 39.424 0 0 0 78.848 0V530.375111h78.904889a39.480889 39.480889 0 0 0 0-78.848H414.492444z m467.057778-261.290667a44.487111 44.487111 0 0 1 0 88.803556H170.723556a44.373333 44.373333 0 0 1 0-88.803556h710.712888zM725.902222 56.888889a44.487111 44.487111 0 0 1 0 88.860444H326.200889a44.430222 44.430222 0 1 1 0-88.860444h399.758222z").toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd })),
        "版式" to HomeSvgGlyph(floatArrayOf(0f, 0f, 1024f, 1024f), listOf(false to androidx.compose.ui.graphics.vector.PathParser().parsePathString("M323.02964741 553.98023506a147.04941136 147.04941136 0 0 1 146.99011753 147.04941235v167.98023506A147.04941136 147.04941136 0 0 1 322.97035259 1016H155.04941136A147.04941136 147.04941136 0 0 1 8 868.95058864v-167.92094123a147.04941136 147.04941136 0 0 1 147.04941136-147.04941235h167.98023605z m545.98023506 0A147.04941136 147.04941136 0 0 1 1016 701.02964741v167.98023506A147.04941136 147.04941136 0 0 1 868.95058864 1016h-167.92094123a147.04941136 147.04941136 0 0 1-147.04941235-147.04941136v-167.92094123a147.04941136 147.04941136 0 0 1 147.04941235-147.04941235h167.98023506zM322.97035259 8a147.04941136 147.04941136 0 0 1 147.04941235 147.04941136v167.98023605a147.04941136 147.04941136 0 0 1-147.04941235 146.99011753H155.04941136A147.04941136 147.04941136 0 0 1 8 322.97035259V155.04941136A147.04941136 147.04941136 0 0 1 155.04941136 8h167.98023605z m546.03952988 0A147.04941136 147.04941136 0 0 1 1016 155.04941136v167.98023605a147.04941136 147.04941136 0 0 1-147.04941136 146.99011753h-167.92094123a147.04941136 147.04941136 0 0 1-147.04941235-147.04941235V155.04941136A147.04941136 147.04941136 0 0 1 701.02964741 8h167.98023506z m0 63.02964741h-168.03952988c-44.70776494 0-81.648 35.0428237-83.84188246 79.75058765l-0.11858766 4.20988247v167.98023506c0 44.76705877 35.10211753 81.70729383 79.80988247 83.90117729l4.15058765 0.11858765h168.03952988c44.76705877 0 81.648-35.10211753 83.9011763-79.80988247l0.11858864-4.15058765V154.9308237c0-44.76705877-35.10211753-81.648-79.80988247-83.90117629l-4.20988247-0.11858864z").toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd })),
        "更多" to HomeSvgGlyph(floatArrayOf(0f, 0f, 1024f, 1024f), listOf(false to androidx.compose.ui.graphics.vector.PathParser().parsePathString("M462.718554 543.9983H247.999225A247.999225 247.999225 0 0 0 0 790.717529 233.279271 233.279271 0 0 0 233.279271 1023.9968 245.439233 245.439233 0 0 0 479.9985 778.557567v-219.839313a15.99995 15.99995 0 0 0-17.279946-14.719954zM558.718254 479.9985h205.439358A259.839188 259.839188 0 0 0 1023.9968 218.879316 218.879316 218.879316 0 0 0 805.117484 0 262.39918 262.39918 0 0 0 543.9983 262.39918v199.999375a15.99995 15.99995 0 0 0 14.719954 17.599945zM797.437508 543.9983h-238.719254a15.99995 15.99995 0 0 0-15.99995 15.99995v238.719254A226.559292 226.559292 0 0 0 767.9976 1023.9968a255.9992 255.9992 0 0 0 255.9992-255.9992 226.559292 226.559292 0 0 0-226.559292-223.9993zM255.9992 0a255.9992 255.9992 0 0 0-255.9992 255.9992 223.9993 223.9993 0 0 0 223.9993 223.9993h239.039253a15.99995 15.99995 0 0 0 15.99995-15.99995V223.9993A223.9993 223.9993 0 0 0 255.9992 0z").toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd })),
        "其他" to HomeSvgGlyph(floatArrayOf(0f, 0f, 1024f, 1024f), listOf(false to androidx.compose.ui.graphics.vector.PathParser().parsePathString("M372.622222 512c0-39.822222 14.222222-73.955556 39.822222-99.555556 25.6-25.6 59.733333-39.822222 99.555556-39.822222s73.955556 14.222222 99.555556 39.822222c25.6 28.444444 39.822222 62.577778 39.822222 99.555556 0 36.977778-14.222222 71.111111-39.822222 96.711111-25.6 28.444444-59.733333 39.822222-102.4 39.822222-39.822222 0-71.111111-14.222222-99.555556-39.822222-22.755556-25.6-36.977778-56.888889-36.977778-96.711111zM0 512c0-39.822222 14.222222-73.955556 39.822222-99.555556 25.6-25.6 59.733333-39.822222 99.555556-39.822222s73.955556 14.222222 99.555555 39.822222c25.6 28.444444 39.822222 62.577778 39.822223 99.555556 0 36.977778-14.222222 71.111111-39.822223 96.711111-25.6 28.444444-59.733333 39.822222-102.4 39.822222-39.822222 0-71.111111-14.222222-99.555555-39.822222-22.755556-25.6-36.977778-56.888889-36.977778-96.711111z m745.244444 0c0-39.822222 14.222222-73.955556 39.822223-99.555556 25.6-25.6 59.733333-39.822222 99.555555-39.822222s73.955556 14.222222 99.555556 39.822222c25.6 28.444444 39.822222 62.577778 39.822222 99.555556 0 36.977778-14.222222 71.111111-39.822222 96.711111-25.6 28.444444-59.733333 39.822222-102.4 39.822222-39.822222 0-71.111111-14.222222-99.555556-39.822222-25.6-25.6-36.977778-56.888889-36.977778-96.711111z").toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }))
    )
}
private val homeSvgGlyphs: Map<String, HomeSvgGlyph> by lazy {
    val json = java.util.zip.InflaterInputStream(
        java.io.ByteArrayInputStream(android.util.Base64.decode(HOME_SVG_DATA, android.util.Base64.DEFAULT))
    ).bufferedReader().use { org.json.JSONObject(it.readText()) }
    val originalGlyphs = json.keys().asSequence().associateWith { key ->
        val item = json.getJSONArray(key)
        val bounds = item.getJSONArray(2)
        val paths = item.getJSONArray(3)
        HomeSvgGlyph(FloatArray(4) { bounds.getDouble(it).toFloat() },
            (0 until paths.length()).map { index ->
                val entry = paths.getJSONArray(index)
                (entry.getInt(0) == 1) to androidx.compose.ui.graphics.vector.PathParser().parsePathString(entry.getString(1)).toPath()
            })
    }
    val mergedGlyphs = originalGlyphs.toMutableMap()
    mergedGlyphs.putAll(suppliedHomeGlyphs)
    mergedGlyphs.toMap()
}

@Composable
private fun HomeShortcutGlyph(title: String, fallback: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    val glyph = homeSvgGlyphs[title]
    if (glyph == null) {
        Icon(fallback, contentDescription = title, tint = tint, modifier = modifier)
        return
    }
    Canvas(modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        val b = glyph.bounds
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        // Optical normalization: 75% of the common 24dp canvas, without stretching.
        val factor = size.minDimension * 0.75f / maxOf(w, h)
        val x = (size.width - w * factor) / 2f - b[0] * factor
        val y = (size.height - h * factor) / 2f - b[1] * factor
        withTransform({ translate(x, y); scale(factor, factor, androidx.compose.ui.geometry.Offset.Zero) }) {
            glyph.paths.forEach { (cutout, path) ->
                drawPath(path, tint, blendMode = if (cutout) androidx.compose.ui.graphics.BlendMode.Clear else androidx.compose.ui.graphics.BlendMode.SrcOver)
            }
        }
    }
}

/** 24x24 stroke-only homepage icon set; artwork stays within the 3..21 safe area. */
private fun homeLineIcon(name: String): ImageVector = appLineIconVector(name)

/**
 * Filled homepage shortcut icons. Kept separate from the global line icon set so
 * this visual refresh affects only the six primary homepage destinations.
 */
internal fun homeFilledIcon(name: String): ImageVector {
    val shapes = when (name) {
        "copy-page" -> listOf(
            // Material Symbols filled: text_snippet.
            "M5 21q-.825 0-1.412-.587T3 19V5q0-.825.588-1.412T5 3h10l6 6v10q0 .825-.587 1.413T19 21zm2-4h10v-2H7zm0-4h10v-2H7zm0-4h7V7H7z"
        )
        "article-page" -> listOf(
            // Material Symbols filled: article, with the text lines retained as negative space.
            "M6.925 17.025h6.875v-1.5H6.925v1.5Zm0-4.275h10.15v-1.5H6.925v1.5Zm0-4.275h10.15v-1.5H6.925v1.5Zm-2.425 12.525q-.6 0-1.05-.45t-.45-1.05v-15q0-.6.45-1.05t1.05-.45h15q.6 0 1.05.45t.45 1.05v15q0 .6-.45 1.05t-1.05.45H4.5Zm0-1.5h15v-15H4.5v15Zm0-15v15-15Z"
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
            // Material Icons filled: swap_horiz.
            "M6.99 11 3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99-4v3H10v2h7.01v3L21 9z"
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
                pathFillType = if (name in setOf("copy-page", "article-page", "swap-arrows", "wechat-bubbles", "note-card", "open-book")) androidx.compose.ui.graphics.PathFillType.EvenOdd else androidx.compose.ui.graphics.PathFillType.NonZero,
                fill = SolidColor(Color.White),
                stroke = null
            )
        }
    }.build()
}

internal fun homeLayoutPreviewImage(name: String, id: String = ""): String {
    val n = name.trim().lowercase()
    return when {
        id == "layout_moments" -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/qocnqmlhhcuk8qvugygd.jpg"
        id == "layout_sentence" -> "https://res.cloudinary.com/divete82s/image/upload/v1796183538/iiitmaboj05r8xdgvvzg.jpg"
        id == "layout_card" -> "https://res.cloudinary.com/divete82s/image/upload/v1796183540/fdiy8i3uvlxeurcwkoow.jpg"
        id == "layout_duan" -> "https://res.cloudinary.com/divete82s/image/upload/v1796183537/uumus3nj4xubvqcfldqh.jpg"
        id == "layout_douyin" -> "https://res.cloudinary.com/divete82s/image/upload/v1796183539/pih1gxxnase8d9pxz0vq.jpg"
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
    var lastHomeBackPress by remember { mutableStateOf(0L) }
    BackHandler(enabled = vm.screen == "layout") {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastHomeBackPress in 1..2000) {
            context.findHomeActivity()?.finish()
        } else {
            lastHomeBackPress = now
            Toast.makeText(context, "再按一次退出拾万句", Toast.LENGTH_SHORT).show()
        }
    }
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
    val imageLoader = remember(context) { context.imageLoader }
    val bannerAccents = remember(banners) { mutableStateOf(List(banners.size) { Color(0xFF40549A) }) }
    val topInset = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    // Do not fetch all official-account covers during homepage startup.
    // Homepage banner and layout previews get priority; article covers load when their page is opened.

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
    // The sticky header appears exactly when the content has reached its final
    // anchored position. This keeps the direct switch from introducing a layout jump.
    // Restore the original homepage sticky trigger: 120dp of vertical scrolling.
    val stickyThresholdPx = with(density) { 120.dp.roundToPx() }
    val collapseProgress = if (homeScrollState.value >= stickyThresholdPx) 1f else 0f
    SideEffect {
        context.findHomeActivity()?.window?.let { window ->
            // The expanded hero uses white icons; the sticky surface uses theme-aware contrast.
            val useDarkIcons = if (isMySection) AppColors.MyBg.luminance() > 0.5f else collapseProgress >= 0.5f && AppColors.MyBg.luminance() > 0.5f
            WindowCompat.getInsetsController(window, hostView).isAppearanceLightStatusBars = useDarkIcons
        }
    }
    // At the threshold the hero is hidden, so move the following content to
    // the bottom of the sticky bar in the same frame. As scrolling continues,
    // reduce the compensation until normal scrolling naturally takes over.
    val collapsedContentOffset = if (collapseProgress > 0f) {
        (homeHeaderHeight - 2.dp - scrollOffsetDp - (topInset + 64.dp))
            .coerceAtLeast(0.dp)
    } else 0.dp
    // Both entry rows follow the dominant color extracted from the current carousel image.
    // Keep the existing swipe interpolation so the color transition remains smooth.
    // Keep fractional interpolation precise even though the virtual page index is large.
    val pagePosition = pager.currentPage.toDouble() + pager.currentPageOffsetFraction.toDouble()
    val basePage = floor(pagePosition).toLong()
    val fraction = (pagePosition - basePage.toDouble()).toFloat().coerceIn(0f, 1f)
    val fromIndex = Math.floorMod(basePage, banners.size.toLong()).toInt()
    val toIndex = (fromIndex + 1) % banners.size
    LaunchedEffect(fromIndex, toIndex, imageLoader) {
        listOf(fromIndex, toIndex).distinct().forEach { index ->
            val extracted = extractHomeImageColor(context.applicationContext, imageLoader, banners[index])
            bannerAccents.value = bannerAccents.value.toMutableList().also { it[index] = extracted }
        }
    }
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
                        model = banners[Math.floorMod(page, banners.size)],
                        contentDescription = "首页轮播图",
                        onError = { android.util.Log.e("HomeImage", "Banner load failed: ${banners[Math.floorMod(page, banners.size)]}", it.result.throwable) },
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
                        ) { onNavigate("copy_record_home") }
                        HomePrimaryEntry(
                            "文章页", homeFilledIcon("article-page"),
                            Modifier.weight(1f).height(74.dp), activeTheme, cardEnd
                        ) { onNavigate("article_record_home") }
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
                // 首页第三排「版式」恢复原来的入口：我的 → 版式管理。
                val homeLayoutCovers = remember {
                    listOf(
                        Triple("moments", "朋友圈", "layout_moments"),
                        Triple("sentence", "文字断句", "layout_sentence"),
                        Triple("card", "卡片", "layout_card"),
                        Triple("duan", "断章", "layout_duan"),
                        Triple("douyin", "抖音", "layout_douyin"),
                        Triple("other", "版式", "")
                    )
                }
                Spacer(Modifier.height(8.dp))

                val toolItems: List<Pair<String, ImageVector>> = listOf(
                    "账号" to homeLineIcon("user"), "文案记录" to homeLineIcon("note"),
                    "版式" to homeLineIcon("quilt"), "更多" to homeLineIcon("apps"),
                    "裁剪" to homeLineIcon("crop"), "调色" to homeLineIcon("palette"),
                    "装饰" to homeLineIcon("sparkle"), "其他" to homeLineIcon("more")
                )
                toolItems.chunked(4).forEachIndexed { rowIndex, items ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEachIndexed { itemIndex, (label, icon) ->
                            when {
                                rowIndex == 0 && itemIndex == 0 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:accounts") }
                                rowIndex == 0 && itemIndex == 1 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("copy_record_home") }
                                rowIndex == 0 && itemIndex == 2 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:layouts") }
                                rowIndex == 0 && itemIndex == 3 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("my:more") }
                                rowIndex == 1 && itemIndex == 0 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("xingtu_image_editor:crop") }
                                rowIndex == 1 && itemIndex == 1 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("xingtu_image_editor:color") }
                                rowIndex == 1 && itemIndex == 2 ->
                                    HomeToolEntry(label, icon, Modifier.weight(1f)) { onNavigate("xingtu_image_editor:decoration") }
                                else -> HomeToolEntry(label, icon, Modifier.weight(1f))
                            }
                        }
                    }
                }

                val copyLayouts = vm.data.layout.filter { it.category == "文案" }
                Spacer(Modifier.height(8.dp))
                Text("文案版式", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (homeLayoutCovers.isNotEmpty()) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cardWidth = (maxWidth - 32.dp) / 3.5f
                        LazyRow(
                            state = layoutListState,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(end = 1.dp)
                        ) {
                            items(homeLayoutCovers, key = { it.first }) { cover ->
                                val layout = copyLayouts.firstOrNull { it.id == cover.third && cover.third.isNotBlank() }
                                Column(
                                    Modifier.width(cardWidth).clip(RoundedCornerShape(6.dp)).clickable {
                                        vm.homeLayoutScrollIndex = layoutListState.firstVisibleItemIndex
                                        vm.homeLayoutScrollOffset = layoutListState.firstVisibleItemScrollOffset
                                        if (layout == null) {
                                            vm.message = "版式暂未导入"
                                        } else {
                                            vm.selectLayout(layout.id)
                                            onNavigate("layout")
                                        }
                                    }
                                ) {
                                    val previewUrl = homeLayoutPreviewImage(cover.second, cover.third)
                                    val previewModifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(6.dp)).background(AppColors.Field)
                                    coil.compose.AsyncImage(
                                        model = previewUrl,
                                        contentDescription = cover.second,
                                        onError = {
                                            android.util.Log.e("HomeImage", "Layout cover image load failed: $previewUrl", it.result.throwable)
                                        },
                                        modifier = previewModifier,
                                        contentScale = ContentScale.Crop
                                    )
                                    Text(
                                        cover.second,
                                        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                        color = AppColors.MyText, fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("暂无版式", color = AppColors.MyText, fontSize = 14.sp)
                        Text("添加版式后即可使用", color = AppColors.MyDim, fontSize = 12.sp)
                    }
                }

                val homeImageRecords = RecordLibraryStore.load(context, "image")
                if (homeImageRecords.size > 5) {
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("作图记录", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("全部", color = AppColors.MyDim, fontSize = 12.sp,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onNavigate("image_record_home") }
                                .padding(horizontal = 6.dp, vertical = 4.dp))
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val recordCardWidth = (maxWidth - 32.dp) / 3.5f
                        LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(end = 1.dp)) {
                            items(homeImageRecords, key = { it.id }) { entry ->
                                Column(Modifier.width(recordCardWidth).clip(RoundedCornerShape(6.dp))
                                    .clickable { onNavigate("image_record_home:crop:" + entry.id) }) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp)).background(AppColors.Field)) {
                                        if (entry.coverPath.isNotBlank()) {
                                            coil.compose.AsyncImage(model = entry.coverPath, contentDescription = entry.title,
                                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        } else {
                                            Text(entry.preview.ifBlank { entry.title }, color = AppColors.MyDim, fontSize = 10.sp,
                                                maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
                                        }
                                    }
                                    Text(entry.title, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                                        color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                val dailyQuotePool = allDailyQuotes.ifEmpty { defaultDailyQuotes() }
                val dailyTenQuotes = remember(dailyQuotePool, dailyTenDate) {
                    val savedDate = dailyTenPrefs.getString("daily_ten_date", null)
                    val savedIds = dailyTenPrefs.getString("daily_ten_ids", null)
                        ?.lineSequence()?.filter(String::isNotBlank)?.toList().orEmpty()
                    val savedQuotes = if (savedDate == dailyTenDate) {
                        savedIds.mapNotNull { id -> dailyQuotePool.firstOrNull { it.id == id } }
                    } else emptyList()
                    val selected = if (
                        savedQuotes.size == minOf(10, dailyQuotePool.size) &&
                        savedQuotes.map { it.id }.distinct().size == savedQuotes.size
                    ) {
                        savedQuotes
                    } else {
                        dailyQuotePool.shuffled().take(10)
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
                                    modifier = Modifier.width(cardWidth).aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AppColors.MyCard)
                                        .clickable {
                                            dailyTenPrefs.edit().putString("open_quote_id", quote.id).apply()
                                            onNavigate("quote_cards")
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = quote.text,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 12.dp),
                                        color = AppColors.MyText,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        textAlign = TextAlign.Start,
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
                                    // First crop the original cover to a right-aligned 1:1 square,
                                    // then reveal only the left 2:3 portion of that square.
                                    BoxWithConstraints(
                                        Modifier.fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(6.dp))
                                    ) {
                                        AsyncImage(
                                            model = article.cover,
                                            contentDescription = article.title,
                                            modifier = Modifier
                                                .width(maxWidth * 1.5f)
                                                .fillMaxHeight()
                                                .align(Alignment.CenterStart),
                                            contentScale = ContentScale.Crop,
                                            alignment = Alignment.CenterEnd
                                        )
                                    }
                                    Text(
                                        text = article.title,
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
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
                            .clickable { onNavigate("copy_record_home") }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            HomeShortcutGlyph("文案页", homeFilledIcon("copy-page"), Color.White, Modifier.size(24.dp))
                            Text("文案页", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(activeTheme, cardEnd)))
                            .clickable { onNavigate("article_record_home") }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            HomeShortcutGlyph("文章页", homeFilledIcon("article-page"), Color.White, Modifier.size(24.dp))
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
            HomeShortcutGlyph(title, icon, Color.White, Modifier.size(26.dp))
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
                Modifier.size(26.dp)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            ) {
                drawCircle(Color.White, radius = size.minDimension * 0.43f)
                val maskSize = size.minDimension * (14.5f / 26f)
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
            HomeShortcutGlyph(title, icon, Color.White, Modifier.size(26.dp))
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
        HomeShortcutGlyph(title, icon, AppColors.MyText, Modifier.size(26.dp))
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
