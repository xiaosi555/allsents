package com.shiwanju.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream
import java.io.ByteArrayInputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadestFixedLayoutScreen(
    title: String,
    uri: String,
    format: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var page by remember(uri) { mutableIntStateOf(0) }
    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(uri) { mutableStateOf("") }
    var drag by remember { mutableFloatStateOf(0f) }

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
                            pageCount = renderer.pageCount
                            val target = page.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(target).use { pdfPage ->
                                val scale = (1800f / pdfPage.width).coerceAtMost(2.5f)
                                val width = (pdfPage.width * scale).toInt().coerceAtLeast(1)
                                val height = (pdfPage.height * scale).toInt().coerceAtLeast(1)
                                val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                pdfPage.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                image
                            }
                        }
                    }
                } else {
                    val bytes = context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = it.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= 96 * 1024 * 1024) { "CBZ 解压数据超过 96 MB，已停止打开以保护设备内存。" }
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    } ?: error("无法读取 CBZ 文件。")
                    val imageEntries = mutableListOf<Pair<String, ByteArray>>()
                    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            if (!entry.isDirectory && entry.name.substringAfterLast('.').lowercase() in
                                setOf("jpg", "jpeg", "png", "webp", "gif", "avif")) {
                                require(imageEntries.size < 1000) { "漫画图片页数过多，暂不支持超过 1000 页的压缩包。" }
                                imageEntries += entry.name to zip.readBytes()
                            }
                            zip.closeEntry()
                        }
                    }
                    val sorted = imageEntries.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })
                    require(sorted.isNotEmpty()) { "CBZ 中没有可显示的图片。" }
                    pageCount = sorted.size
                    val data = sorted[page.coerceIn(0, sorted.lastIndex)].second
                    BitmapFactory.decodeByteArray(data, 0, data.size) ?: error("第 ${page + 1} 页图片无法解码。")
                }
            }
        }.onSuccess { bitmap = it }.onFailure { loadError = it.message ?: "页面加载失败。" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "上一页")
                }
                Text(if (pageCount > 0) "${page + 1} / $pageCount" else "正在读取页面")
                IconButton(onClick = { page = (page + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0)) }, enabled = pageCount > 0 && page < pageCount - 1) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "下一页")
                }
            }
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background)
                .pointerInput(page, pageCount) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (drag < -65f) page = (page + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
                            if (drag > 65f) page = (page - 1).coerceAtLeast(0)
                            drag = 0f
                        },
                        onHorizontalDrag = { _, amount -> drag += amount }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                loadError.isNotBlank() -> Text(loadError, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp))
                bitmap != null -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "第 ${page + 1} 页",
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    contentScale = ContentScale.Fit
                )
                else -> CircularProgressIndicator()
            }
        }
    }
}
