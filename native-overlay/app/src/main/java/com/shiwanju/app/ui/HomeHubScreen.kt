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
            // Material Symbols: text_snippet (filled), matched to the supplied rounded text-card silhouette.
            "M5 21q-.825 0-1.412-.587T3 19V5q0-.825.588-1.412T5 3h10l6 6v10q0 .825-.587 1.413T19 21zm2-4h10v-2H7zm0-4h10v-2H7zm0-4h7V7H7z"
        )
        "article-page" -> listOf(
            // Material Symbols: article (filled), with real negative-space text lines.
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
            // Material Icons: swap_horiz (filled), a clean bidirectional conversion mark.
            "M6.99 11 3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99-4v3H10v2h7.01v3L21 9z"
        )
    }
}
