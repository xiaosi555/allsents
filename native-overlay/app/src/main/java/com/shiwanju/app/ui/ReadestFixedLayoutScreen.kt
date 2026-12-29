package com.shiwanju.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

private const val CBZ_MAX_EXPANDED_BYTES = 96L * 1024L * 1024L
private const val CBZ_MAX_PAGES = 1000
private val CBZ_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif")

private data class FixedPageResult(
    val bitmap: Bitmap,
    val pageCount: Int,
    val cbzEntries: List<String>? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadestFixedLayoutScreen(
    title: String,
    uri: String,
    format: String,
    initialPage: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.readestHostActivity() }
    val readerWindow = activity?.window
    val systemBarsController = remember(readerWindow) {
        readerWindow?.let { WindowInsetsControllerCompat(it, it.decorView) }
    }
    val oldStatusBarColor = remember(readerWindow) { readerWindow?.statusBarColor }
    val oldNavigationBarColor = remember(readerWindow) { readerWindow?.navigationBarColor }
    val oldLightStatusIcons = remember(systemBarsController) { systemBarsController?.isAppearanceLightStatusBars }
    val oldLightNavigationIcons = remember(systemBarsController) { systemBarsController?.isAppearanceLightNavigationBars }
    val dark = isSystemInDarkTheme()
    val readerTheme = remember(uri) { normalizeReadestTheme(ReadestLocalStore.theme(context, uri)) }
    val palette = readestThemePalette(readerTheme, dark)
    val pageBackground = palette.background
    val pageForeground = palette.foreground
    val chromeBackground = remember(pageBackground, dark) {
        readestChromeSurfaceColor(pageBackground, dark)
    }
    SideEffect {
        readerWindow?.statusBarColor = chromeBackground.toArgb()
        readerWindow?.navigationBarColor = chromeBackground.toArgb()
        val lightIcons = chromeBackground.luminance() > .5f
        systemBarsController?.isAppearanceLightStatusBars = lightIcons
        systemBarsController?.isAppearanceLightNavigationBars = lightIcons
    }
    DisposableEffect(readerWindow) {
        onDispose {
            if (readerWindow != null) {
                oldStatusBarColor?.let { readerWindow.statusBarColor = it }
                oldNavigationBarColor?.let { readerWindow.navigationBarColor = it }
                oldLightStatusIcons?.let { systemBarsController?.isAppearanceLightStatusBars = it }
                oldLightNavigationIcons?.let { systemBarsController?.isAppearanceLightNavigationBars = it }
            }
        }
    }
    var page by remember(uri) { mutableIntStateOf(initialPage?.coerceAtLeast(0) ?: 0) }
    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(uri) { mutableStateOf("") }
    var drag by remember { mutableFloatStateOf(0f) }
    var seekPage by remember { mutableFloatStateOf(0f) }
    var zoom by remember(uri) { mutableFloatStateOf(1f) }
    var offsetX by remember(uri) { mutableFloatStateOf(0f) }
    var offsetY by remember(uri) { mutableFloatStateOf(0f) }
    val zoomState = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 5f)
        if (zoom <= 1f) {
            offsetX = 0f
            offsetY = 0f
        } else {
            offsetX += panChange.x
            offsetY += panChange.y
        }
    }
    var cbzEntries by remember(uri) { mutableStateOf<List<String>?>(null) }
    var showPageIndex by remember(uri) { mutableStateOf(false) }

    // PDF/CBZ pages allocate native bitmaps. Release the previous page as soon
    // as it leaves composition so repeated page turns do not retain old images.
    DisposableEffect(bitmap) {
        val renderedBitmap = bitmap
        onDispose {
            if (renderedBitmap != null && !renderedBitmap.isRecycled) {
                renderedBitmap.recycle()
            }
        }
    }

    LaunchedEffect(page) { seekPage = page.toFloat() }
    LaunchedEffect(page) {
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
    }

    LaunchedEffect(uri, format, page) {
        bitmap = null
        loadError = ""
        runCatching {
            withContext(Dispatchers.IO) {
                if (format.equals("PDF", true)) {
                    val descriptor = context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")
                        ?: error("无法打开 PDF 文件。")
                    descriptor.use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            require(renderer.pageCount > 0) { "PDF 没有页面。" }
                            val count = renderer.pageCount
                            val target = page.coerceIn(0, count - 1)
                            val rendered = renderer.openPage(target).use { pdfPage ->
                                val scale = (1800f / pdfPage.width).coerceAtMost(2.5f)
                                val width = (pdfPage.width * scale).toInt().coerceAtLeast(1)
                                val height = (pdfPage.height * scale).toInt().coerceAtLeast(1)
                                val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                pdfPage.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                image
                            }
                            FixedPageResult(rendered, count)
                        }
                    }
                } else {
                    loadCbzPage(context, Uri.parse(uri), page, cbzEntries)
                }
            }
        }.onSuccess {
            pageCount = it.pageCount
            if (it.cbzEntries != null) cbzEntries = it.cbzEntries
            bitmap = it.bitmap
        }.onFailure {
            loadError = it.message ?: "页面加载失败。"
        }
    }

    Scaffold(
        containerColor = pageBackground,
        contentColor = pageForeground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = chromeBackground,
                    titleContentColor = pageForeground,
                    navigationIconContentColor = pageForeground,
                    actionIconContentColor = pageForeground
                ),
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showPageIndex = true }, enabled = pageCount > 0) {
                        Icon(Icons.Outlined.MenuBook, contentDescription = "页面目录")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = chromeBackground,
                contentColor = pageForeground,
                tonalElevation = 0.dp
            ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "上一页")
                    }
                    Text(
                        if (pageCount > 0) "${page + 1} / $pageCount" else "正在读取页面",
                        color = pageForeground
                    )
                    IconButton(
                        onClick = { page = (page + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0)) },
                        enabled = pageCount > 0 && page < pageCount - 1
                    ) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "下一页")
                    }
                }
                if (pageCount > 1) {
                    Slider(
                        value = seekPage.coerceIn(0f, (pageCount - 1).toFloat()),
                        onValueChange = { seekPage = it },
                        onValueChangeFinished = { page = seekPage.roundToInt().coerceIn(0, pageCount - 1) },
                        valueRange = 0f..(pageCount - 1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = pageForeground,
                            activeTrackColor = pageForeground,
                            inactiveTrackColor = pageForeground.copy(alpha = .24f)
                        )
                    )
                }
            }
            }
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).background(pageBackground)
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = offsetX
                    translationY = offsetY
                }
                .transformable(zoomState)
                .pointerInput(page, pageCount, zoom) {
                    if (zoom <= 1.01f) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (drag < -65f) page = (page + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
                                if (drag > 65f) page = (page - 1).coerceAtLeast(0)
                                drag = 0f
                            },
                            onHorizontalDrag = { _, amount -> drag += amount }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                loadError.isNotBlank() -> Text(
                    loadError,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp)
                )
                bitmap != null -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "第 ${page + 1} 页",
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    contentScale = ContentScale.Fit
                )
                else -> CircularProgressIndicator(color = pageForeground)
            }
        }
    }

    if (showPageIndex) {
        AlertDialog(
            onDismissRequest = { showPageIndex = false },
            title = {
                Text(
                    if (format.equals("PDF", true)) "PDF 页面目录" else "漫画页面目录",
                    color = pageForeground
                )
            },
            text = {
                LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    items(pageCount) { pageIndex ->
                        Text(
                            text = "第 ${pageIndex + 1} 页",
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    page = pageIndex
                                    showPageIndex = false
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            color = if (pageIndex == page) pageForeground
                                else pageForeground.copy(alpha = .76f)
                        )
                        HorizontalDivider(color = pageForeground.copy(alpha = .12f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPageIndex = false }, colors = ButtonDefaults.textButtonColors(contentColor = pageForeground)) { Text("关闭") }
            },
            containerColor = chromeBackground,
            titleContentColor = pageForeground,
            textContentColor = pageForeground
        )
    }
}

/**
 * CBZ is scanned once for its page index, then only the requested image is
 * decompressed on each turn. Compressed archive bytes and all expanded images
 * are never retained together.
 */
private suspend fun loadCbzPage(
    context: Context,
    uri: Uri,
    requestedPage: Int,
    cachedEntries: List<String>?
): FixedPageResult {
    val names = cachedEntries ?: scanCbzEntries(context, uri)
    require(names.isNotEmpty()) { "CBZ 中没有可显示的图片。" }
    val index = requestedPage.coerceIn(0, names.lastIndex)
    val targetName = names[index]
    val imageBytes = context.contentResolver.openInputStream(uri)?.use { input ->
        ZipInputStream(input).use { zip ->
            var found: ByteArray? = null
            val buffer = ByteArray(16 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name == targetName) {
                    val output = ByteArrayOutputStream()
                    var total = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = zip.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= CBZ_MAX_EXPANDED_BYTES) {
                            "漫画单页图片超过 96 MB，已停止解码以保护设备内存。"
                        }
                        output.write(buffer, 0, read)
                    }
                    found = output.toByteArray()
                    break
                }
                zip.closeEntry()
            }
            found
        }
    } ?: error("无法读取 CBZ 文件。")
    val bytes = imageBytes ?: error("压缩包中找不到当前漫画页：$targetName")
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val sample = calculateSampleSize(bounds.outWidth, bounds.outHeight, 4096)
    val bitmap = BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: error("第 ${index + 1} 页图片无法解码。")
    return FixedPageResult(bitmap, names.size, names)
}

/** First pass stores only image paths, while bounding total expanded ZIP data. */
private suspend fun scanCbzEntries(context: Context, uri: Uri): List<String> {
    val names = mutableListOf<String>()
    val buffer = ByteArray(16 * 1024)
    var expandedBytes = 0L
    context.contentResolver.openInputStream(uri)?.use { input ->
        ZipInputStream(input).use { zip ->
            while (true) {
                coroutineContext.ensureActive()
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory &&
                    entry.name.substringAfterLast('.', "").lowercase() in CBZ_IMAGE_EXTENSIONS
                ) {
                    require(names.size < CBZ_MAX_PAGES) {
                        "漫画图片页数过多，暂不支持超过 $CBZ_MAX_PAGES 页的压缩包。"
                    }
                    names += entry.name
                }
                while (true) {
                    coroutineContext.ensureActive()
                    val read = zip.read(buffer)
                    if (read < 0) break
                    expandedBytes += read
                    require(expandedBytes <= CBZ_MAX_EXPANDED_BYTES) {
                        "CBZ 解压数据超过 96 MB，已停止打开以保护设备内存。"
                    }
                }
                zip.closeEntry()
            }
        }
    } ?: error("无法读取 CBZ 文件。")
    return names.sortedWith(Comparator(::compareNaturalFileNames))
}

private fun calculateSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / sample > maxDimension || height / sample > maxDimension) {
        sample *= 2
    }
    return sample
}

/** Numeric-aware ordering keeps 2.jpg before 10.jpg. */
private fun compareNaturalFileNames(left: String, right: String): Int {
    var i = 0
    var j = 0
    while (i < left.length && j < right.length) {
        val leftDigit = left[i].isDigit()
        val rightDigit = right[j].isDigit()
        if (leftDigit && rightDigit) {
            var leftEnd = i
            var rightEnd = j
            while (leftEnd < left.length && left[leftEnd].isDigit()) leftEnd++
            while (rightEnd < right.length && right[rightEnd].isDigit()) rightEnd++
            var leftSignificant = i
            var rightSignificant = j
            while (leftSignificant < leftEnd - 1 && left[leftSignificant] == '0') leftSignificant++
            while (rightSignificant < rightEnd - 1 && right[rightSignificant] == '0') rightSignificant++
            val leftLength = leftEnd - leftSignificant
            val rightLength = rightEnd - rightSignificant
            if (leftLength != rightLength) return leftLength.compareTo(rightLength)
            val numberCompare = left.substring(leftSignificant, leftEnd)
                .compareTo(right.substring(rightSignificant, rightEnd))
            if (numberCompare != 0) return numberCompare
            val fullLengthCompare = (leftEnd - i).compareTo(rightEnd - j)
            if (fullLengthCompare != 0) return fullLengthCompare
            i = leftEnd
            j = rightEnd
        } else {
            val charCompare = left[i].lowercaseChar().compareTo(right[j].lowercaseChar())
            if (charCompare != 0) return charCompare
            i++
            j++
        }
    }
    return (left.length - i).compareTo(right.length - j)
}


private fun Context.readestHostActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
