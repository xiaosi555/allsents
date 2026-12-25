package com.shiwanju.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class ConversionTool(
    val id: String,
    val title: String,
    val input: String,
    val output: String,
    val icon: String
)

private data class ConversionCategory(
    val title: String,
    val tools: List<ConversionTool>
)

private fun conversionInputExtensions(input: String): Set<String> = when (input) {
    "PDF" -> setOf("pdf")
    "DOCX" -> setOf("docx", "docm", "dotx", "dotm")
    "XLSX" -> setOf("xlsx", "xlsm", "xltx", "xltm")
    "PPTX" -> setOf("pptx", "pptm", "ppsx", "ppsm", "potx", "potm")
    "TXT" -> setOf("txt")
    "CSV" -> setOf("csv")
    "HTML" -> setOf("html", "htm", "xhtml")
    "JSON" -> setOf("json")
    "XML" -> setOf("xml")
    else -> emptySet()
}

private fun conversionInputMimeTypes(input: String): Array<String> = when (input) {
    "PDF" -> arrayOf("application/pdf")
    // Office files are ZIP-based OOXML packages. Some DocumentsProvider implementations
    // report them as application/zip or application/octet-stream instead of the official
    // Office MIME type. Use a broad picker filter and enforce the real extension below.
    "DOCX", "XLSX", "PPTX" -> arrayOf("*/*")
    "TXT" -> arrayOf("text/plain", "application/octet-stream")
    "CSV" -> arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")
    "HTML" -> arrayOf("text/html", "application/xhtml+xml", "application/octet-stream")
    "JSON" -> arrayOf("application/json", "text/json", "text/plain", "application/octet-stream")
    "XML" -> arrayOf("application/xml", "text/xml", "text/plain", "application/octet-stream")
    else -> arrayOf("*/*")
}

private fun conversionInputFileMatches(
    context: android.content.Context,
    uri: android.net.Uri,
    displayName: String,
    input: String
): Boolean {
    val allowedExtensions = conversionInputExtensions(input)
    val extension = displayName.substringAfterLast('.', "").lowercase()
    if (extension in allowedExtensions) return true

    val mime = context.contentResolver.getType(uri)?.substringBefore(';')?.trim()?.lowercase().orEmpty()
    val acceptedMimes = when (input) {
        "PDF" -> setOf("application/pdf")
        "DOCX" -> setOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        "XLSX" -> setOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        "PPTX" -> setOf("application/vnd.openxmlformats-officedocument.presentationml.presentation")
        "TXT" -> setOf("text/plain")
        "CSV" -> setOf("text/csv", "text/comma-separated-values", "application/csv")
        "HTML" -> setOf("text/html", "application/xhtml+xml")
        "JSON" -> setOf("application/json", "text/json")
        "XML" -> setOf("application/xml", "text/xml")
        else -> emptySet()
    }
    if (mime in acceptedMimes) return true

    // Some document providers omit the extension and report OOXML as ZIP or octet-stream.
    // Inspect only ZIP entry names to distinguish DOCX/XLSX/PPTX without loading the whole file.
    val expectedEntry = when (input) {
        "DOCX" -> "word/document.xml"
        "XLSX" -> "xl/workbook.xml"
        "PPTX" -> "ppt/presentation.xml"
        else -> null
    } ?: return false
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { source ->
            java.util.zip.ZipInputStream(source).use { zip ->
                var found = false
                var checked = 0
                while (!found && checked < 256) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name == expectedEntry) found = true
                    zip.closeEntry()
                    checked++
                }
                found
            }
        } ?: false
    }.getOrDefault(false)
}

private val conversionCategories = listOf(
    ConversionCategory(
        "PDF 转换",
        listOf(
            ConversionTool("pdf_word", "PDF 转 Word", "PDF", "DOCX", "convert-word"),
            ConversionTool("pdf_excel", "PDF 转 Excel", "PDF", "XLSX", "convert-excel"),
            ConversionTool("pdf_image", "PDF 转图片", "PDF", "PNG/JPG ZIP", "convert-pdf-image"),
            ConversionTool("pdf_md", "PDF 转 MD", "PDF", "MD", "convert-markdown"),
            ConversionTool("pdf_manage", "PDF 页面管理", "PDF", "排序 / 拆分 / 合并", "manage-pdf")
        )
    ),
    ConversionCategory(
        "Office 与文本转换",
        listOf(
            ConversionTool("word_pdf", "Word 转 PDF", "DOCX", "PDF", "convert-pdf"),
            ConversionTool("excel_pdf", "Excel 转 PDF", "XLSX", "PDF", "convert-pdf"),
            ConversionTool("ppt_pdf", "PPT 转 PDF", "PPTX", "PDF", "convert-pdf"),
            ConversionTool("word_md", "Word 转 MD", "DOCX", "MD", "convert-markdown"),
            ConversionTool("excel_md", "Excel 转 MD", "XLSX", "MD", "convert-markdown"),
            ConversionTool("ppt_md", "PPT 转 MD", "PPTX", "MD", "convert-markdown"),
            ConversionTool("txt_md", "TXT 转 MD", "TXT", "MD", "convert-text"),
            ConversionTool("csv_md", "CSV 转 MD", "CSV", "MD", "convert-csv"),
            ConversionTool("html_md", "HTML 转 MD", "HTML", "MD", "convert-html"),
            ConversionTool("json_md", "JSON 代码转 MD", "JSON", "代码块 MD", "convert-json"),
            ConversionTool("xml_md", "XML 代码转 MD", "XML", "代码块 MD", "convert-xml")
        )
    ),
    ConversionCategory(
        "其他格式转换",
        listOf(
            ConversionTool("image_pdf", "图片转 PDF", "PNG / JPG", "PDF", "convert-image-pdf"),
            ConversionTool("word_txt", "Word 转 TXT", "DOCX", "TXT", "convert-word-text")
        )
    )
)

@Composable
fun ConversionHubScreen(onOpenTool: (String) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val logoMask = androidx.compose.ui.graphics.ImageBitmap.imageResource(com.shiwanju.app.R.drawable.app_logo)
            val logoColor = MaterialTheme.colorScheme.primary
            Canvas(
                Modifier.size(34.dp)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            ) {
                drawCircle(logoColor, radius = size.minDimension * 0.43f)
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
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "文件转换",
                    color = AppColors.MyText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "轻松转换，灵活使用",
                    color = AppColors.MyText.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            conversionCategories.forEachIndexed { categoryIndex, category ->
                item(key = category.title) {
                    Column {
                        Text(
                            category.title,
                            color = AppColors.MyText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(12.dp))
                        category.tools.chunked(4).forEachIndexed { rowIndex, rowTools ->
                            if (rowIndex > 0) Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowTools.forEach { tool ->
                                    ConversionToolCard(tool, Modifier.weight(1f)) { onOpenTool(tool.id) }
                                }
                                repeat(4 - rowTools.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (categoryIndex < conversionCategories.lastIndex) {
                            Spacer(Modifier.height(18.dp))
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(1.dp)
                                    .background(AppColors.MyText.copy(alpha = 0.12f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversionToolCard(tool: ConversionTool, modifier: Modifier = Modifier, onClick: () -> Unit ) {
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val iconColor = if (dark) Color.White else Color.Black
    val iconBackground = if (dark) Color(0xFF303030) else Color(0xFFE9E9E9)
    Column(
        modifier = modifier.height(96.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Keep the symbol itself clean: no document-shaped tile or nested frame.
        // The larger soft circle is the only visual backing for the functional icon.
        Box(
            modifier = Modifier
                .size(60.dp)
                .background(
                    color = iconBackground,
                    shape = androidx.compose.foundation.shape.CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            ConversionFormatPair(tool.input, tool.output, iconColor, iconBackground, Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tool.title,
            color = iconColor.copy(alpha = 0.68f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 13.sp
        )
    }
}

// Filled file-type glyphs: visual references to native format identities, not official logo assets.
@Composable
private fun ConversionFormatPair(input: String, output: String, foreground: Color, backing: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 28f
        val native = drawContext.canvas.nativeCanvas
        native.save()
        native.scale(unit, unit)
        fun glyph(raw: String, x: Float, y: Float, w: Float, h: Float) {
            val format = raw.uppercase()
            val shape = when {
                format.contains("DOC") -> "M1 2 H5 L7 15 H9 L12 5 L15 15 H17 L20 2 H16 L14 10 L12 2 H10 L8 10 L6 2 Z"
                format.contains("XLS") -> "M2 2 H7 L11 8 L15 2 H20 L14 11 L20 18 H15 L11 13 L7 18 H2 L8 11 Z"
                format.contains("PPT") -> "M3 2 H12 C23 2 23 13 12 13 H8 V18 H3 Z M8 6 V9 H12 C15 9 15 6 12 6 Z"
                format.contains("PDF") || format.contains("排序") -> "M10 1 C6 1 7 7 9 12 C4 13 0 15 1 18 C2 21 6 18 10 13 C15 12 19 12 19 15 C19 18 15 17 11 13 C15 12 18 12 19 14 C20 17 17 17 14 15 C8 15 3 20 1 18 C-1 16 5 13 10 12 C8 7 8 3 10 1 Z"
                format.contains("PNG") || format.contains("JPG") -> "M1 16 L7 8 L11 12 L15 5 L21 16 Z M5 2 A2 2 0 1 1 4.99 2 Z"
                format.contains("MD") -> "M1 17 V3 H4 L8 9 L12 3 H15 V12 H12 V8 L8 14 L4 8 V17 Z M16 13 H18 V4 H21 V13 H23 L19.5 18 Z"
                format.contains("JSON") -> "M8 1 C3 1 5 6 2 7 V10 C5 11 3 16 8 16 V13 C6 13 7 10 5 9 C7 8 6 4 8 4 Z M12 1 C17 1 15 6 18 7 V10 C15 11 17 16 12 16 V13 C14 13 13 10 15 9 C13 8 14 4 12 4 Z"
                format.contains("XML") -> "M8 2 L1 9 L8 16 L10 14 L5 9 L10 4 Z M14 2 L21 9 L14 16 L12 14 L17 9 L12 4 Z"
                format.contains("HTML") -> "M1 2 H5 V8 H11 V2 H15 V18 H11 V12 H5 V18 H1 Z"
                format.contains("CSV") -> "M1 2 H19 V6 H5 V8 H15 V12 H5 V14 H19 V18 H1 Z"
                else -> "M1 2 H19 V6 H12 V18 H8 V6 H1 Z"
            }
            val path = android.util.PathParser.createPathFromPathData(shape)
            val bounds = android.graphics.RectF()
            path.computeBounds(bounds, true)
            if (bounds.width() <= 0f || bounds.height() <= 0f) return
            val scale = minOf(w / bounds.width(), h / bounds.height())
            native.save()
            native.translate(x + (w - bounds.width() * scale) / 2f, y + (h - bounds.height() * scale) / 2f)
            native.scale(scale, scale)
            native.translate(-bounds.left, -bounds.top)
            native.drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = foreground.toArgb()
                style = android.graphics.Paint.Style.FILL
            })
            native.restore()
        }
        // Separate horizontal bounds preserve both complete glyphs; only their vertical
        // silhouettes overlap. No background patch erases either format.
        glyph(input, 0.5f, 1.5f, 16f, 21f)
        glyph(output, 17.5f, 14.5f, 10f, 12f)
        native.restore()
    }
}

private object ConversionPreviewCache {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    fun get(key: String): Bitmap? = synchronized(cache) { cache.get(key) }
    fun put(key: String, bitmap: Bitmap?) {
        if (bitmap != null) synchronized(cache) { cache.put(key, bitmap) }
    }
}

private fun previewCacheVersion(context: android.content.Context, uri: android.net.Uri): String {
    fun column(name: String): String = runCatching {
        context.contentResolver.query(uri, arrayOf(name), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0).toString() else ""
        }.orEmpty()
    }.getOrDefault("")
    return "${column(android.provider.OpenableColumns.SIZE)}:${column(DocumentsContract.Document.COLUMN_LAST_MODIFIED)}"
}

private fun pdfPagePreview(context: android.content.Context, uri: android.net.Uri, index: Int): Bitmap? {
    val key = "pdf:$uri:${previewCacheVersion(context, uri)}:$index"
    ConversionPreviewCache.get(key)?.let { return it }
    val result = context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
        android.graphics.pdf.PdfRenderer(fd).use { renderer ->
            if (index !in 0 until renderer.pageCount) null else renderer.openPage(index).use { page ->
                val scale = 240f / maxOf(page.width, page.height)
                Bitmap.createBitmap(maxOf(1, (page.width * scale).toInt()), maxOf(1, (page.height * scale).toInt()), Bitmap.Config.ARGB_8888).also { bitmap ->
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }
    ConversionPreviewCache.put(key, result)
    return result
}

@Composable
private fun PdfPagePreview(uri: android.net.Uri, page: Int, modifier: Modifier = Modifier, rotation: Int = 0) {
    val context = LocalContext.current
    var bitmap by remember(uri, page) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(uri, page) { mutableStateOf(true) }
    LaunchedEffect(uri, page) {
        bitmap = withContext(Dispatchers.IO) { runCatching { pdfPagePreview(context, uri, page) }.getOrNull() }
        loading = false
    }
    val image = remember(bitmap, rotation) {
        bitmap?.let { source ->
            if (rotation % 360 == 0) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
        }
    }
    Box(modifier.background(Color(0xFFE8E8E8), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
        if (image != null) Image(image.asImageBitmap(), "第 ${page + 1} 页预览", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else Text("预览失败", color = Color.DarkGray, fontSize = 10.sp)
    }
}

private fun positionedSlidePreview(context: android.content.Context, uri: android.net.Uri): Bitmap? {
    val slide = runCatching { ConversionEngine.firstSlidePreview(context, uri) }.getOrNull() ?: return null
    val bitmap = Bitmap.createBitmap(424, 300, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(slide.backgroundColor)
    val canvas = android.graphics.Canvas(bitmap)
    val scale = minOf(424f / slide.width, 300f / slide.height)
    val ox = (424f - slide.width * scale) / 2f
    val oy = (300f - slide.height * scale) / 2f
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    for (item in slide.items) {
        val left = ox + item.x * scale
        val top = oy + item.y * scale
        val right = left + item.width * scale
        val bottom = top + item.height * scale
        canvas.save()
        canvas.clipRect(left, top, right, bottom)
        val bytes = item.image
        if (bytes != null) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (sample < 1024 && (bounds.outWidth / sample > right - left || bounds.outHeight / sample > bottom - top)) sample *= 2
            val image = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull()
            if (image != null) {
                val fit = minOf((right-left)/image.width, (bottom-top)/image.height)
                val w = image.width * fit
                val h = image.height * fit
                canvas.drawBitmap(image, null, android.graphics.RectF(left+(right-left-w)/2, top+(bottom-top-h)/2, left+(right-left+w)/2, top+(bottom-top+h)/2), paint)
                image.recycle()
            }
        }
        if (item.text.isNotEmpty()) {
            val pad = 3f
            val available = (right-left-pad*2).toInt().coerceAtLeast(1)
            val size = ((bottom-top)/5f).coerceIn(8f, 20f)
            val textPaint = android.text.TextPaint(paint).apply { color = android.graphics.Color.DKGRAY; textSize = size }
            val layout = android.text.StaticLayout.Builder.obtain(item.text, 0, item.text.length, textPaint, available)
                .setMaxLines(((bottom-top-pad*2)/(size*1.2f)).toInt().coerceAtLeast(1))
                .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
            canvas.translate(left+pad, top+pad)
            layout.draw(canvas)
        }
        canvas.restore()
    }
    return bitmap
}

private fun officePagePreview(context: android.content.Context, uri: android.net.Uri, extension: String): Bitmap? {
    if (extension == "pptx") positionedSlidePreview(context, uri)?.let { return it }
    val blocks = ConversionEngine.officePreviewBlocks(context, uri, extension)
    val sheetGeometry = if (extension == "xlsx") runCatching { ConversionEngine.firstSheetGeometry(context, uri) }.getOrNull() else null
    val wordGeometry = if (extension == "docx") runCatching { ConversionEngine.firstWordPageGeometry(context, uri) }.getOrNull() else null
    val pageWidth: Int
    val pageHeight: Int
    if (wordGeometry != null) {
        val ratio = (wordGeometry.widthTwips / wordGeometry.heightTwips).coerceIn(0.45f, 2.2f)
        pageHeight = if (ratio < 1f) 424 else (424f / ratio).toInt().coerceAtLeast(220)
        pageWidth = (pageHeight * ratio).toInt().coerceAtLeast(220)
    } else {
        pageWidth = if (extension == "pptx" || extension == "xlsx") 424 else 300
        pageHeight = if (extension == "pptx" || extension == "xlsx") 300 else 424
    }
    val scale = if (wordGeometry != null) pageHeight / wordGeometry.heightTwips else 1f
    val margin = if (extension == "xlsx") 12f else if (wordGeometry != null) wordGeometry.leftTwips * scale else 20f
    val topMargin = if (wordGeometry != null) wordGeometry.topTwips * scale else margin
    val rightMargin = if (wordGeometry != null) wordGeometry.rightTwips * scale else margin
    val bottomMargin = if (wordGeometry != null) wordGeometry.bottomTwips * scale else margin
    val contentWidth = (pageWidth - margin - rightMargin).toInt().coerceAtLeast(1)
    val bottom = pageHeight - bottomMargin
    val bitmap = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(android.graphics.Color.WHITE)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.clipRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat())
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
        color = android.graphics.Color.DKGRAY
        textSize = 13f
    }
    var y = topMargin
    fun line(value: String, size: Float = 13f) {
        if (y >= bottom) return
        paint.textSize = size
        val clean = value.replace(Regex("<[^>]+>"), "").trim()
        if (clean.isEmpty()) return
        val layout = android.text.StaticLayout.Builder.obtain(clean, 0, clean.length,
            android.text.TextPaint(paint), contentWidth)
            .setMaxLines(minOf(8, ((bottom - y) / (size * 1.2f)).toInt().coerceAtLeast(1)))
            .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        canvas.save()
        canvas.translate(margin, y)
        canvas.clipRect(0f, 0f, contentWidth.toFloat(), (bottom - y).coerceAtLeast(0f))
        layout.draw(canvas)
        canvas.restore()
        y += layout.height + 5f
    }
    for (block in blocks) {
        if (y > bottom - 10f) break
        when (block) {
            is DocumentBlock.Heading -> {
                if (extension != "pptx" || !block.text.matches(Regex("幻灯片 \\d+"))) line(block.text, 17f)
            }
            is DocumentBlock.Paragraph -> line(block.text)
            is DocumentBlock.ListItem -> line("• " + block.text)
            is DocumentBlock.Table -> {
                val rows = block.rows.take(16)
                val columns = rows.maxOfOrNull { it.size.coerceAtMost(if (extension == "xlsx") 10 else 5) } ?: 0
                if (columns > 0) {
                    val widths = (0 until columns).map { i -> sheetGeometry?.columns?.getOrNull(i)?.let { if (it == 0f) 0f else it * 7f + 5f } ?: 40f }
                    val totalWidth = widths.sum().coerceAtLeast(1f)
                    val totalHeight = rows.indices.sumOf { i ->
                        ((sheetGeometry?.rows?.getOrNull(i) ?: 15f) * 4f / 3f).toDouble()
                    }.toFloat().coerceAtLeast(1f)
                    val factor = if (sheetGeometry != null) {
                        minOf(contentWidth / totalWidth, (bottom - y) / totalHeight)
                    } else {
                        1f
                    }
                    val colOffsets = FloatArray(columns + 1)
                    val rowOffsets = FloatArray(rows.size + 1)
                    for (i in 0 until columns) colOffsets[i+1] = colOffsets[i] + if (sheetGeometry != null) widths[i] * factor else contentWidth.toFloat() / columns
                    for (i in rows.indices) rowOffsets[i+1] = rowOffsets[i] + if (sheetGeometry != null) (sheetGeometry.rows.getOrNull(i) ?: 15f) * 4f / 3f * factor else 23f
                    val grid = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.LTGRAY
                        style = android.graphics.Paint.Style.STROKE
                    }
                    val top = y
                    for (row in rows.indices) {
                        if (top + rowOffsets[row + 1] > bottom) break
                        for (column in 0 until columns) {
                            val covering = block.mergedCells.firstOrNull {
                                row >= it.row && row < it.row + it.rowSpan &&
                                    column >= it.column && column < it.column + it.columnSpan
                            }
                            if (covering != null && (covering.row != row || covering.column != column)) continue
                            val spanX = (covering?.columnSpan ?: 1).coerceAtLeast(1).coerceAtMost(columns - column)
                            val spanY = (covering?.rowSpan ?: 1).coerceAtLeast(1).coerceAtMost(rows.size - row)
                            val left = margin + colOffsets[column]
                            val cellTop = top + rowOffsets[row]
                            val right = margin + colOffsets[column + spanX]
                            val cellBottom = minOf(bottom, top + rowOffsets[row + spanY])
                            if (right <= left) continue
                            if (cellBottom <= cellTop) continue
                            canvas.drawRect(left, cellTop, right, cellBottom, grid)
                            val value = rows[row].getOrNull(column).orEmpty().replace(Regex("<[^>]+>"), "").trim()
                            if (value.isNotEmpty()) {
                                paint.textSize = 10f
                                paint.color = android.graphics.Color.DKGRAY
                                val layout = android.text.StaticLayout.Builder.obtain(value, 0, value.length,
                                    android.text.TextPaint(paint), (right - left - 6).toInt().coerceAtLeast(1))
                                    .setMaxLines(((cellBottom - cellTop - 4) / 12).toInt().coerceAtLeast(1))
                                    .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
                                canvas.save()
                                canvas.translate(left + 3, cellTop + 2)
                                canvas.clipRect(0f, 0f, (right - left - 6).coerceAtLeast(1f), (cellBottom - cellTop - 4).coerceAtLeast(1f))
                                layout.draw(canvas)
                                canvas.restore()
                            }
                        }
                    }
                    y = minOf(bottom, top + rowOffsets.last()) + 6f
                }
            }
            is DocumentBlock.Image -> {
                val bytes = block.bytes
                if (bytes != null) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
                    var sample = 1
                    while (sample < 1024 && (bounds.outWidth / sample > contentWidth || bounds.outHeight / sample > 180)) sample *= 2
                    val image = if (bounds.outWidth > 0 && bounds.outHeight > 0) runCatching {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    }.getOrNull() else null
                    if (image != null) {
                        val scale = minOf(contentWidth.toFloat() / image.width, 160f / image.height, (bottom - y).coerceAtLeast(0f) / image.height, 1f)
                        val w = image.width * scale
                        val h = image.height * scale
                        canvas.drawBitmap(image, null, android.graphics.RectF(margin, y, margin + w, y + h), android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG))
                        y += h + 6f
                        image.recycle()
                    }
                }
            }
            is DocumentBlock.Code -> line(block.text)
            is DocumentBlock.Link -> line(block.text)
            is DocumentBlock.PageBreak -> break
        }
    }
    return bitmap
}

private fun previewExtension(context: android.content.Context, uri: android.net.Uri, name: String): String {
    val extension = name.substringAfterLast('.', "").lowercase()
    val header = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArray(16)
            var count = 0
            while (count < bytes.size) {
                val n = input.read(bytes, count, bytes.size - count)
                if (n <= 0) break
                count += n
            }
            if (count > 0) bytes.copyOf(count) else byteArrayOf()
        }
    }.getOrNull() ?: byteArrayOf()
    fun starts(vararg signature: Int) = header.size >= signature.size &&
        signature.indices.all { (header[it].toInt() and 255) == signature[it] }
    if (starts(37, 80, 68, 70, 45)) return "pdf"
    if (starts(137, 80, 78, 71)) return "png"
    if (starts(255, 216, 255)) return "jpg"
    if (starts(71, 73, 70, 56)) return "gif"
    if (starts(66, 77)) return "bmp"
    if (starts(82, 73, 70, 70) && header.size >= 12 &&
        String(header, 8, 4, Charsets.US_ASCII) == "WEBP") return "webp"
    if (starts(80, 75, 3, 4) && extension in setOf("docx", "xlsx", "pptx", "epub")) return extension
    if (extension in setOf("pdf", "png", "jpg", "jpeg", "webp", "gif", "bmp")) return ""
    val mime = context.contentResolver.getType(uri)?.substringBefore(';')?.trim()?.lowercase().orEmpty()
    if (extension in setOf("txt", "md", "csv", "html", "json", "xml") && (mime.isBlank() || mime == "application/octet-stream" || mime.startsWith("text/") || mime in setOf("application/json", "application/xml", "application/xhtml+xml"))) return extension
    return when {
        mime == "application/pdf" -> "pdf"
        mime in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp") -> mime.substringAfter('/')
        mime == "text/plain" -> "txt"
        mime in setOf("text/html", "application/xhtml+xml") -> "html"
        mime in setOf("text/csv", "application/csv", "text/comma-separated-values") -> "csv"
        mime == "text/markdown" -> "md"
        mime in setOf("application/json", "text/json") -> "json"
        mime in setOf("application/xml", "text/xml") -> "xml"
        mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
        mime == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
        mime == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
        mime == "application/epub+zip" -> "epub"
        else -> extension
    }
}

private fun epubCoverPreview(context: android.content.Context, uri: android.net.Uri): Bitmap? {
    val candidates = mutableListOf<Pair<String, ByteArray>>()
    var total = 0L
    context.contentResolver.openInputStream(uri)?.use { input ->
        java.util.zip.ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null && count++ < 2048 && total < 64L * 1024 * 1024) {
                val path = entry.name.lowercase()
                if (entry.isDirectory || !path.matches(Regex(".*\\.(png|jpe?g|webp)")) || (!path.contains("cover") && !path.contains("front"))) {
                    zip.closeEntry(); entry = zip.nextEntry; continue
                }
                if (!entry.isDirectory && path.matches(Regex(".*\\.(png|jpe?g|webp)")) && (path.contains("cover") || path.contains("front"))) {
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var oversized = false
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > 64L * 1024 * 1024) return@use
                        if (!oversized && output.size() + n <= 8 * 1024 * 1024) output.write(buffer, 0, n) else oversized = true
                    }
                    if (!oversized && output.size() > 0) candidates.add(path to output.toByteArray())
                }
                zip.closeEntry(); entry = zip.nextEntry
            }
        }
    }
    for ((_, bytes) in candidates.sortedByDescending { it.first.substringAfterLast("/").contains("cover") }) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) continue
        var sample = 1
        while (sample < 1024 && maxOf(bounds.outWidth, bounds.outHeight) / sample > 600) sample *= 2
        val image = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull()
        if (image != null) return image
    }
    return null
}

private fun firstPagePreview(context: android.content.Context, uri: android.net.Uri, name: String): Bitmap? {
    val version = previewCacheVersion(context, uri)
    val key = "first:$uri:$name:$version"
    ConversionPreviewCache.get(key)?.let { return it }
    val ext = previewExtension(context, uri, name)
    val result = renderFirstPagePreview(context, uri, ext)
    if (version != ":" && previewCacheVersion(context, uri) == version) ConversionPreviewCache.put(key, result)
    return result
}

private fun drawCsvPreview(canvas: android.graphics.Canvas, source: String) {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0
    while (index < source.length && rows.size < 14) {
        val c = source[index]
        when {
            c == '"' && quoted && index + 1 < source.length && source[index + 1] == '"' -> { field.append('"'); index++ }
            c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
            c == ',' && !quoted -> { if (row.size < 8) row.add(field.toString()); field.clear() }
            (c == '\n' || c == '\r') && !quoted -> {
                if (row.size < 8) row.add(field.toString())
                field.clear(); rows.add(row); row = mutableListOf()
                if (c == '\r' && index + 1 < source.length && source[index + 1] == '\n') index++
            }
            else -> if (field.length < 500) field.append(c)
        }
        index++
    }
    if (rows.size < 14 && (field.isNotEmpty() || row.isNotEmpty())) { if (row.size < 8) row.add(field.toString()); rows.add(row) }
    val columns = rows.maxOfOrNull { it.size } ?: 0
    if (columns == 0) return
    val width = 186f / columns
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 8f }
    val border = android.graphics.Paint().apply { color = android.graphics.Color.LTGRAY; style = android.graphics.Paint.Style.STROKE }
    rows.forEachIndexed { r, cells ->
        for (c in 0 until columns) {
            val left = 12f + c * width
            val top = 12f + r * 19f
            if (r == 0) canvas.drawRect(left, top, left + width, top + 19f, android.graphics.Paint().apply { color = android.graphics.Color.rgb(235, 235, 235) })
            canvas.drawRect(left, top, left + width, top + 19f, border)
            val value = cells.getOrNull(c).orEmpty().replace('\n', ' ')
            val layout = android.text.StaticLayout.Builder.obtain(value, 0, value.length, android.text.TextPaint(paint), (width - 4).toInt().coerceAtLeast(1)).setMaxLines(1).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
            canvas.save(); canvas.translate(left + 2, top + 4); canvas.clipRect(0f, 0f, width - 4, 14f); layout.draw(canvas); canvas.restore()
        }
    }
}

private fun drawMarkdownPreview(canvas: android.graphics.Canvas, source: String) {
    var y = 12f
    var code = false
    for (raw in source.lines()) {
        if (y >= 280f) break
        val line = raw.trim()
        if (line.startsWith("```")) { code = !code; continue }
        if (line.isEmpty()) { y += 5f; continue }
        val level = if (!code) line.takeWhile { it == '#' }.length else 0
        val heading = level in 1..6 && line.getOrNull(level) == ' '
        val size = if (heading) (15f - level).coerceAtLeast(10f) else 9f
        val value = if (heading) line.drop(level + 1) else line.removePrefix("> ").replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            textSize = size
            typeface = if (code) android.graphics.Typeface.MONOSPACE else if (heading) android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) else android.graphics.Typeface.DEFAULT
        }
        val layout = android.text.StaticLayout.Builder.obtain(value, 0, value.length, paint, 186).setMaxLines(8).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        canvas.save(); canvas.translate(12f, y); canvas.clipRect(0f, 0f, 186f, 280f - y); layout.draw(canvas); canvas.restore()
        y += layout.height + if (heading) 6f else 3f
    }
}

private fun renderFirstPagePreview(context: android.content.Context, uri: android.net.Uri, ext: String): Bitmap? {
    if (ext == "pdf") {
        return pdfPagePreview(context, uri, 0)
    }
    if (ext in setOf("png","jpg","jpeg","webp","gif","bmp")) return conversionThumbnail(context, uri, 300)
    if (ext in setOf("docx", "xlsx", "pptx")) return officePagePreview(context, uri, ext)
    if (ext == "epub") return epubCoverPreview(context, uri)
    if (ext !in setOf("txt","md","csv","html","json","xml")) return null
    val text = context.contentResolver.openInputStream(uri)?.use { input ->
        val buffered = java.io.BufferedInputStream(input)
        buffered.mark(4)
        val prefix = ByteArray(4)
        val count = buffered.read(prefix)
        buffered.reset()
        val charset = when {
            count >= 4 && prefix[0] == 0.toByte() && prefix[1] == 0.toByte() && prefix[2] == 0xFE.toByte() && prefix[3] == 0xFF.toByte() -> java.nio.charset.Charset.forName("UTF-32BE")
            count >= 4 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xFE.toByte() && prefix[2] == 0.toByte() && prefix[3] == 0.toByte() -> java.nio.charset.Charset.forName("UTF-32LE")
            count >= 2 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xFE.toByte() -> Charsets.UTF_16LE
            count >= 2 && prefix[0] == 0xFE.toByte() && prefix[1] == 0xFF.toByte() -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        buffered.reader(charset).use { reader ->
            val buffer = CharArray(1600)
            val count = reader.read(buffer)
            if (count > 0) String(buffer, 0, count).removePrefix("\uFEFF") else ""
        }
    } ?: return null
    return Bitmap.createBitmap(210, 297, Bitmap.Config.ARGB_8888).also { bitmap ->
        bitmap.eraseColor(android.graphics.Color.WHITE)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 9f }
        val previewText = if (ext == "html") {
            val visible = text.replace(Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>"), "")
            android.text.Html.fromHtml(visible, android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim()
        } else text
        if (ext == "csv") { drawCsvPreview(canvas, previewText); return@also }
        if (ext == "md") { drawMarkdownPreview(canvas, previewText); return@also }
        val layout = android.text.StaticLayout.Builder.obtain(previewText, 0, previewText.length, android.text.TextPaint(paint), 186).setMaxLines(25).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        canvas.save(); canvas.translate(12f, 12f); layout.draw(canvas); canvas.restore()
    }
}

@Composable
private fun ConversionFilePreview(uri: android.net.Uri, name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(uri, name) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(uri, name) { mutableStateOf(true) }
    var failureLabel by remember(uri, name) { mutableStateOf("预览失败") }
    LaunchedEffect(uri, name) {
        loading = true
        bitmap = null
        failureLabel = "预览失败"
        val result = withContext(Dispatchers.IO) { runCatching {
            val size = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
            }.getOrNull()
            if (size == 0L) return@runCatching Pair(null, "空文件，无法预览")
            val ext = previewExtension(context, uri, name)
            val supported = ext in setOf("pdf","png","jpg","jpeg","webp","gif","bmp","docx","xlsx","pptx","epub","txt","md","csv","html","json","xml")
            if (!supported) Pair(null, "暂不支持预览") else Pair(firstPagePreview(context, uri, name), if (ext == "epub") "未找到可预览封面" else "预览失败")
        }.getOrElse { error ->
            Pair(null, when (error) {
                is SecurityException -> "没有文件读取权限"
                is java.io.FileNotFoundException -> "文件不存在或已被移除"
                is java.io.IOException -> "文件读取失败"
                else -> "预览失败或文件已损坏"
            })
        } }
        bitmap = result.first
        failureLabel = result.second
        loading = false
    }
    Box(modifier.background(Color(0xFFE8E8E8), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) Image(image.asImageBitmap(), "文件第一页预览", Modifier.fillMaxSize().background(Color.White), contentScale = ContentScale.Fit)
        else if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else Text(failureLabel, color = Color.DarkGray, fontSize = 9.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun ConversionTaskScreen(taskId: String, onBack: () -> Unit) {
    if (taskId == "pdf_manage") { PdfPageManagerScreen(onBack); return }
    val context = LocalContext.current
    val task = remember(taskId) {
        conversionCategories.flatMap { it.tools }.firstOrNull { it.id == taskId }
    }
    var selectedFile by remember(taskId) { mutableStateOf<String?>(null) }
    var selectedFileSize by remember(taskId) { mutableStateOf<Long?>(null) }
    var selectedFileMime by remember(taskId) { mutableStateOf<String?>(null) }
    var selectedUri by remember(taskId) { mutableStateOf<android.net.Uri?>(null) }
    var selectedImages by remember(taskId) { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var imageNames by remember(taskId) { mutableStateOf<List<String>>(emptyList()) }
    var imagePickerVisible by remember(taskId) { mutableStateOf(false) }
    var imagePickerReplaceMode by remember(taskId) { mutableStateOf(false) }
    var pdfImageFormat by remember(taskId) { mutableStateOf("png") }
    var busy by remember(taskId) { mutableStateOf(false) }
    var message by remember(taskId) { mutableStateOf<String?>(null) }
    var pendingOutput by remember(taskId) { mutableStateOf<ConversionOutput?>(null) }
    var savedOutputUri by remember(taskId) { mutableStateOf<android.net.Uri?>(null) }
    var savedFolderHint by remember(taskId) { mutableStateOf<String?>(null) }
    var savedOutputName by remember(taskId) { mutableStateOf<String?>(null) }
    var savedOutputSize by remember(taskId) { mutableLongStateOf(0L) }
    var savedOutputMime by remember(taskId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun clearResultForNewInput() {
        pendingOutput?.file?.let { runCatching { it.delete() } }
        pendingOutput = null
        savedOutputUri = null
        savedFolderHint = null
        savedOutputName = null
        savedOutputSize = 0L
        savedOutputMime = null
        message = null
    }
    val outputMime = when (taskId) {
        "pdf_word" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pdf_excel" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pdf_image" -> "application/zip"
        "pdf_md", "word_md", "excel_md", "ppt_md", "txt_md", "csv_md", "html_md", "json_md", "xml_md" -> "application/octet-stream"
        "word_txt" -> "text/plain"
        else -> "application/pdf"
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(outputMime)) { destination ->
        val output = pendingOutput
        if (output != null) {
            if (destination == null) {
                message = "已取消保存，转换结果仍保留，可重新选择保存位置"
            } else {
                runCatching {
                    context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } } ?: error("无法创建目标文件")
                }.onSuccess {
                    savedOutputUri = destination
                    savedFolderHint = conversionReadableFolder(context, destination)
                    savedOutputName = output.displayName
                    savedOutputSize = output.file.length()
                    savedOutputMime = output.mimeType
                    pendingOutput = null
                    runCatching { output.file.delete() }
                    message = "导出成功"
                }.onFailure {
                    savedOutputUri = null
                    savedFolderHint = null
                    savedOutputName = null
                    savedOutputSize = 0L
                    savedOutputMime = null
                    message = "保存失败，转换结果已保留，可重新选择位置：" + (it.message ?: "未知错误")
                }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var pickedName: String? = null
            var pickedSize: Long? = null
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    pickedName = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                    pickedSize = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                }
            }
            val displayName = pickedName ?: uri.lastPathSegment ?: "已选中文件"
            val inputType = task?.input.orEmpty()
            if (!conversionInputFileMatches(context, uri, displayName, inputType)) {
                val allowedExtensions = conversionInputExtensions(inputType)
                message = "无法确认文件格式，请选择有效的 " + allowedExtensions.joinToString(", ") { ".$it" } + " 文件"
            } else {
                clearResultForNewInput()
                selectedUri = uri
                selectedFile = displayName
                selectedFileSize = pickedSize
                selectedFileMime = context.contentResolver.getType(uri)
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                message = null
            }
        } else {
            // Keep the previous selection and result when the picker is cancelled.
        }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(appLineIconVector("back"), contentDescription = "返回", tint = AppColors.MyText,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Text(task?.title ?: "文件转换", Modifier.padding(start = 18.dp), color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (savedOutputUri == null && pendingOutput == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("待转换文件", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); if (taskId == "image_pdf") Text("最多 50 张", color = AppColors.MyText.copy(alpha = 0.48f), fontSize = 11.sp) }
            if (taskId == "pdf_image") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("图片格式", color = AppColors.MyText, fontSize = 13.sp)
                    androidx.compose.material3.FilterChip(
                        selected = pdfImageFormat == "png",
                        onClick = { pdfImageFormat = "png" },
                        label = { Text("PNG") },
                        enabled = !busy
                    )
                    androidx.compose.material3.FilterChip(
                        selected = pdfImageFormat == "jpg",
                        onClick = { pdfImageFormat = "jpg" },
                        label = { Text("JPG") },
                        enabled = !busy
                    )
                    Spacer(Modifier.weight(1f))
                    Text("按页打包 ZIP", color = AppColors.MyText.copy(alpha = 0.52f), fontSize = 11.sp)
                }
            }
            if (taskId == "image_pdf" || selectedUri == null) {
                Card(
                    modifier = Modifier.fillMaxWidth().height(116.dp).clickable(
                        enabled = !busy && (taskId != "image_pdf" || selectedImages.size < 50)
                    ) {
                        if (taskId == "image_pdf") {
                            imagePickerReplaceMode = false
                            imagePickerVisible = true
                        } else {
                            val mimeTypes = conversionInputMimeTypes(task?.input.orEmpty())
                            filePicker.launch(mimeTypes)
                        }
                    },
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(appLineIconVector(if (taskId == "image_pdf") "file-image" else "upload"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (taskId == "image_pdf" && selectedImages.size >= 50) "已达到 50 张上限"
                            else if (taskId == "image_pdf") "点击选择图片" else "点击选择文件",
                            color = AppColors.MyText, fontSize = 14.sp, fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (taskId == "image_pdf") "支持多选，确认后可调整图片顺序" else "支持从设备文件中选择",
                            color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 11.sp
                        )
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        selectedUri?.let { ConversionFilePreview(it, selectedFile.orEmpty(), Modifier.size(44.dp, 58.dp)) }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(selectedFile ?: "已选中文件", color = AppColors.MyText, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val sizeLabel = selectedFileSize?.let { bytes ->
                                when {
                                    bytes >= 1024L * 1024L -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
                                    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
                                    else -> "$bytes B"
                                }
                            } ?: "大小未知"
                            Text(sizeLabel, color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.TextButton(
                                enabled = !busy,
                                onClick = {
                                val mimeTypes = conversionInputMimeTypes(task?.input.orEmpty())
                                filePicker.launch(mimeTypes)
                            }) { Text("替换", fontSize = 12.sp) }
                            androidx.compose.material3.TextButton(
                                enabled = !busy,
                                onClick = {
                                    clearResultForNewInput()
                                    selectedUri = null
                                    selectedFile = null
                                    selectedFileSize = null
                                    selectedFileMime = null
                                }
                            ) { Text("移除", fontSize = 12.sp) }
                        }
                    }
                }
            }

            if (taskId == "image_pdf" && selectedImages.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("图片列表", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${selectedImages.size}/50 · 长按拖动排序", color = AppColors.MyText.copy(alpha = 0.5f), fontSize = 11.sp)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedImages.size, key = { selectedImages[it].toString() }) { index ->
                        val imageUri = selectedImages[index]
                        var previewBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
                        var dragDistance by remember(imageUri) { mutableFloatStateOf(0f) }
                        LaunchedEffect(imageUri) {
                            previewBitmap = withContext(Dispatchers.IO) {
                                runCatching { conversionThumbnail(context, imageUri, 240) }.getOrNull()
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = AppColors.MyCard), shape = RoundedCornerShape(12.dp)) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .pointerInput(imageUri, index, selectedImages.size, busy) {
                                        if (!busy) detectDragGesturesAfterLongPress(
                                            onDragStart = { dragDistance = 0f },
                                            onDrag = { change, amount -> change.consume(); dragDistance += amount.y },
                                            onDragEnd = {
                                                val steps = (dragDistance / 76.dp.toPx()).toInt()
                                                val target = (index + steps).coerceIn(0, selectedImages.lastIndex)
                                                if (target != index) {
                                                    selectedImages = selectedImages.toMutableList().also { val v = it.removeAt(index); it.add(target, v) }
                                                    imageNames = imageNames.toMutableList().also { val v = it.removeAt(index); it.add(target, v) }
                                                }
                                                dragDistance = 0f
                                            },
                                            onDragCancel = { dragDistance = 0f }
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${index + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                if (previewBitmap != null) {
                                    Image(
                                        bitmap = previewBitmap!!.asImageBitmap(),
                                        contentDescription = imageNames.getOrNull(index) ?: "图片预览",
                                        modifier = Modifier.padding(start = 10.dp).size(58.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(Modifier.padding(start = 10.dp).size(58.dp).background(AppColors.Field, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                        Icon(appLineIconVector("file-image"), contentDescription = null, tint = AppColors.MyText.copy(alpha = 0.5f))
                                    }
                                }
                                Text(imageNames.getOrNull(index) ?: "图片 ${index + 1}", Modifier.weight(1f).padding(start = 10.dp), color = AppColors.MyText, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                Icon(appLineIconVector("grip"), contentDescription = "长按拖动排序", tint = AppColors.MyText.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                                androidx.compose.material3.IconButton(
                                    enabled = !busy,
                                    onClick = {
                                        clearResultForNewInput()
                                        selectedImages = selectedImages.toMutableList().also { it.removeAt(index) }
                                        imageNames = imageNames.toMutableList().also { it.removeAt(index) }
                                    }
                                ) { Icon(appLineIconVector("close"), contentDescription = "移除", tint = AppColors.MyText) }
                            }
                        }
                    }
                }
                androidx.compose.material3.TextButton(
                    onClick = { imagePickerReplaceMode = false; imagePickerVisible = true },
                    enabled = !busy && selectedImages.size < 50
                ) { Text(if (selectedImages.size < 50) "继续添加图片" else "已达到 50 张上限") }
            }


            }

            if (savedOutputUri != null && savedOutputName != null && savedFolderHint != null) {
                ConversionResultCard(
                    fileName = savedOutputName!!,
                    fileSize = savedOutputSize,
                    locationHint = savedFolderHint!!,
                    onOpen = {
                        runCatching {
                            val open = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(savedOutputUri, savedOutputMime ?: outputMime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(open, "选择打开文件的软件"))
                        }.onFailure { message = "无法打开文件：" + (it.message ?: "没有可用的软件") }
                    },
                    onShare = {
                        runCatching {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = savedOutputMime ?: outputMime
                                putExtra(Intent.EXTRA_STREAM, savedOutputUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "分享转换后的文件"))
                        }.onFailure { message = "无法分享文件：" + (it.message ?: "未知错误") }
                    },
                    onAgain = {
                        if (taskId == "image_pdf") {
                            imagePickerReplaceMode = true
                            imagePickerVisible = true
                        } else {
                            val mimeTypes = conversionInputMimeTypes(task?.input.orEmpty())
                            filePicker.launch(mimeTypes)
                        }
                    }
                )
            } 
            if (savedOutputUri == null && pendingOutput != null) {
                ConversionPendingSaveCard(
                    fileName = pendingOutput!!.displayName,
                    fileSize = pendingOutput!!.file.length(),
                    message = message ?: "转换已完成，请选择保存位置",
                    onSave = { pendingOutput?.let { saveLauncher.launch(it.displayName) } }
                )
            } else if (savedOutputUri == null && message != null) {
                ConversionStatusCard(message = message!!, busy = busy)
            }
        }
        Box(
            Modifier.fillMaxWidth().background(AppColors.MyBg).padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
                Button(
                    onClick = {
                        if (busy) return@Button
                        if (savedOutputUri != null || pendingOutput != null) {
                            if (taskId == "image_pdf") {
                                imagePickerReplaceMode = true
                                imagePickerVisible = true
                            } else {
                                val mimeTypes = conversionInputMimeTypes(task?.input.orEmpty())
                                filePicker.launch(mimeTypes)
                            }
                            return@Button
                        }
                        val uri = selectedUri
                        if ((taskId == "image_pdf" && selectedImages.isEmpty()) || (taskId != "image_pdf" && uri == null) || busy) {
                            message = "请先选择需要转换的文件"
                        } else {
                            scope.launch {
                                busy = true
                                message = "正在转换，请稍候…"
                                try {
                                    val output = withContext(Dispatchers.IO) {
                                        if (taskId == "image_pdf") ConversionEngine.imagesToPdf(context, selectedImages)
                                        else ConversionEngine.convert(context, uri!!, taskId, pdfImageFormat)
                                    }
                                    pendingOutput = output
                                    message = "转换完成，选择保存位置"
                                    saveLauncher.launch(output.displayName)
                                } catch (error: Throwable) {
                                    message = "转换失败：" + (error.message ?: "文件格式不受支持")
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    enabled = !busy && (savedOutputUri != null || pendingOutput != null || (if (taskId == "image_pdf") selectedImages.isNotEmpty() else selectedUri != null)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (busy) CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    ) else Text(
                        if (savedOutputUri != null || pendingOutput != null) "再次转换" else "开始转换",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
        }
    }
    if (imagePickerVisible) {
        SharedPhotoPickerScreen(
            onPick = { uri ->
                clearResultForNewInput()
                val base = if (imagePickerReplaceMode) emptyList() else selectedImages
                val merged = (base + uri).distinct().take(50)
                selectedImages = merged
                imageNames = merged.mapIndexed { index, item -> conversionImageName(context, item, index + 1) }
                imagePickerReplaceMode = false
                imagePickerVisible = false
            },
            onPickMany = { picked ->
                clearResultForNewInput()
                val base = if (imagePickerReplaceMode) emptyList() else selectedImages
                val distinctPicked = picked.distinct()
                val merged = (base + distinctPicked).distinct().take(50)
                selectedImages = merged
                imageNames = merged.mapIndexed { index, uri -> conversionImageName(context, uri, index + 1) }
                imagePickerReplaceMode = false
                imagePickerVisible = false
                if (distinctPicked.size > 50 - base.size) {
                    message = "最多选择 50 张，已添加前 " + (50 - base.size) + " 张"
                }
            },
            onClose = { imagePickerVisible = false; imagePickerReplaceMode = false },
            limit = if (imagePickerReplaceMode) 50 else 50 - selectedImages.size
        )
    }
}

@Composable
private fun ConversionResultCard(
    fileName: String,
    fileSize: Long,
    locationHint: String,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onAgain: () -> Unit
) {
    val sizeLabel = when {
        fileSize >= 1024L * 1024L -> String.format("%.2f MB", fileSize / (1024.0 * 1024.0))
        fileSize >= 1024L -> String.format("%.1f KB", fileSize / 1024.0)
        else -> "$fileSize B"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                fileName,
                color = AppColors.MyText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.size(18.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            appLineIconVector("check"),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text("转换完成", color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp)
                }
                Text("·", color = AppColors.MyText.copy(alpha = 0.38f), fontSize = 11.sp)
                Text(sizeLabel, color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp, maxLines = 1)
                Text("·", color = AppColors.MyText.copy(alpha = 0.38f), fontSize = 11.sp)
                Text(
                    locationHint,
                    modifier = Modifier.weight(1f).clickable(onClick = onOpen),
                    color = AppColors.MyText.copy(alpha = 0.58f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                androidx.compose.material3.TextButton(onClick = onOpen) {
                    Text("打开文件", fontSize = 12.sp)
                }
                androidx.compose.material3.TextButton(onClick = onShare) {
                    Text("分享", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ConversionPendingSaveCard(
    fileName: String,
    fileSize: Long,
    message: String,
    onSave: () -> Unit
) {
    val sizeLabel = when {
        fileSize >= 1024L * 1024L -> String.format("%.2f MB", fileSize / (1024.0 * 1024.0))
        fileSize >= 1024L -> String.format("%.1f KB", fileSize / 1024.0)
        else -> "$fileSize B"
    }
    val saveFailed = message.startsWith("保存失败")
    val saveCancelled = message.startsWith("已取消保存")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                if (saveFailed) "保存未完成" else if (saveCancelled) "等待保存" else "转换已完成",
                color = if (saveFailed) MaterialTheme.colorScheme.error else AppColors.MyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                fileName,
                color = AppColors.MyText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text("$sizeLabel · 尚未保存", color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 11.sp)
            if (saveFailed) {
                Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("选择保存位置", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ConversionStatusCard(message: String, busy: Boolean) {
    val isError = message.startsWith("转换失败") || message.startsWith("保存失败") || message.startsWith("读取失败")
    val isSuccess = message.contains("成功")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    appLineIconVector(if (busy) "loader" else if (isError) "alert-circle" else if (isSuccess) "check-circle" else "info"),
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Text(message, Modifier.padding(start = 9.dp), color = AppColors.MyText, fontSize = 12.sp)
            }
            if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private fun conversionImageName(context: android.content.Context, uri: android.net.Uri, index: Int): String =
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else "图片 $index"
    } ?: "图片 $index"

@Composable
fun PdfPageManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    var uris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    var activePdfIndex by remember { mutableIntStateOf(0) }
    var pageOrder by remember { mutableStateOf<List<Int>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var pageCount by remember { mutableStateOf(0) }
    var pageCellWidthPx by remember { mutableIntStateOf(0) }
    var pageRowHeightPx by remember { mutableIntStateOf(0) }
    val pageListState = rememberLazyListState()
    var pageViewportHeight by remember { mutableIntStateOf(0) }
    var draggingPage by remember { mutableIntStateOf(-1) }
    var dragTargetSlot by remember { mutableIntStateOf(-1) }
    val pageCellRootY = remember { mutableMapOf<Int, Float>() }
    val pageCellRootX = remember { mutableMapOf<Int, Float>() }
    var pageListRootX by remember { mutableFloatStateOf(0f) }
    var dragPreviewPage by remember { mutableIntStateOf(-1) }
    var dragPreviewX by remember { mutableFloatStateOf(0f) }
    var dragPreviewY by remember { mutableFloatStateOf(0f) }
    var dragOriginX by remember { mutableFloatStateOf(0f) }
    var dragOriginY by remember { mutableFloatStateOf(0f) }
    var dragScrollPx by remember { mutableFloatStateOf(0f) }
    var dragDx by remember { mutableFloatStateOf(0f) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var dragOriginSlot by remember { mutableIntStateOf(-1) }
    fun updateDragTarget() {
        if (dragOriginSlot < 0 || dragTargetSlot !in pageOrder.indices || pageOrder.isEmpty()) return
        val width = (pageCellWidthPx + with(density) { 8.dp.toPx() }).coerceAtLeast(1f)
        val height = (pageRowHeightPx + with(density) { 10.dp.toPx() }).coerceAtLeast(1f)
        val row = dragOriginSlot / 3 + kotlin.math.round((dragDy + dragScrollPx) / height).toInt()
        val col = (dragOriginSlot % 3 + kotlin.math.round(dragDx / width).toInt()).coerceIn(0, 2)
        val desired = (row * 3 + col).coerceIn(0, pageOrder.lastIndex)
        if (desired != dragTargetSlot) {
            pageOrder = pageOrder.toMutableList().also { it.add(desired, it.removeAt(dragTargetSlot)) }
            dragTargetSlot = desired
        }
    }
    val currentPageOrder by rememberUpdatedState(pageOrder)
    var pageListRootY by remember { mutableFloatStateOf(0f) }
    var dragScrollDirection by remember { mutableIntStateOf(0) }
    LaunchedEffect(draggingPage, dragScrollDirection) {
        while (draggingPage >= 0 && dragScrollDirection != 0) {
            val consumed = pageListState.scrollBy(dragScrollDirection * 12f)
            dragScrollPx += consumed
            if (consumed != 0f) updateDragTarget()
            kotlinx.coroutines.delay(16)
        }
    }
    var previewRotation by remember { mutableIntStateOf(0) }
    var previewPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ConversionOutput?>(null) }
    var savedPdfUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var savedPdfName by remember { mutableStateOf<String?>(null) }
    var savedPdfSize by remember { mutableLongStateOf(0L) }
    var savedPdfFolder by remember { mutableStateOf<String?>(null) }
    var savedPdfMime by remember { mutableStateOf("application/pdf") }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess {
                savedPdfUri = destination
                savedPdfName = output.file.name
                savedPdfSize = output.file.length()
                savedPdfFolder = conversionReadableFolder(context, destination)
                savedPdfMime = "application/pdf"
                message = "PDF 已保存"
            }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pending = null
        previewRotation = 0; previewPages = emptySet()
    }
    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess {
                savedPdfUri = destination
                savedPdfName = output.file.name
                savedPdfSize = output.file.length()
                savedPdfFolder = conversionReadableFolder(context, destination)
                savedPdfMime = "application/zip"
                message = "拆分文件已保存"
            }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pending = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        uris = picked
        activePdfIndex = 0
        names = picked.mapIndexed { index, uri ->
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else "PDF " + (index + 1)
            } ?: "PDF " + (index + 1)
        }
        selected = emptySet(); pageOrder = emptyList(); pageCount = 0; previewRotation = 0; previewPages = emptySet(); message = null
        draggingPage = -1; dragTargetSlot = -1; dragPreviewPage = -1; dragScrollDirection = 0; dragOriginSlot = -1; pageCellRootX.clear(); pageCellRootY.clear()
        picked.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        picked.firstOrNull()?.let { uri ->
            scope.launch {
                busy = true
                try {
                    pageCount = withContext(Dispatchers.IO) { ConversionEngine.pdfPageCount(context, uri) }
                    pageOrder = (0 until pageCount).toList()
                    message = "首个文件共 " + pageCount + " 页；选择多个文件可进行合并。"
                } catch (error: Throwable) {
                    message = "读取失败：" + (error.message ?: "文件不是有效 PDF")
                } finally { busy = false }
            }
        }
    }

    fun execute(action: String, rotationDegrees: Int = 90) {
        if (uris.isEmpty() || busy) { message = "请先选择 PDF 文件"; return }
        if (action != "merge" && pageCount == 0) { message = "尚未读取页面"; return }
        if (action in listOf("extract", "delete", "rotate", "split") && selected.isEmpty()) {
            message = "请先勾选页面"; return
        }
        if (action == "rotate") { previewPages = selected.toSet(); previewRotation = rotationDegrees }
        scope.launch {
            busy = true; message = "正在处理 PDF…"
            try {
                val output = withContext(Dispatchers.IO) {
                    ConversionEngine.managePdf(context, if (action == "merge") uris else listOf(uris[activePdfIndex]), pageOrder, selected, action, rotationDegrees)
                }
                pending = output
                if (action == "split") saveZip.launch(output.file.name) else savePdf.launch(output.file.name)
                message = "处理完成，请选择保存位置"
            } catch (error: Throwable) {
                if (action == "rotate") { previewRotation = 0; previewPages = emptySet() }
                message = "处理失败：" + (error.message ?: "PDF 操作失败")
            } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(appLineIconVector("back"), contentDescription = "返回", tint = AppColors.MyText,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Text("PDF 页面管理", Modifier.padding(start = 18.dp), color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().onSizeChanged { pageViewportHeight = it.height }.onGloballyPositioned { pageListRootY = it.positionInRoot().y; pageListRootX = it.positionInRoot().x }, state = pageListState, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (uris.isNotEmpty()) {
                items(uris.size, key = { uris[it].toString() }) { index ->
                    Row(Modifier.fillMaxWidth().clickable(enabled = !busy && activePdfIndex != index) {
                        activePdfIndex = index
                        selected = emptySet(); pageOrder = emptyList(); pageCount = 0; previewRotation = 0; previewPages = emptySet()
                        val uri = uris[index]
                        scope.launch {
                            busy = true
                            try {
                                pageCount = withContext(Dispatchers.IO) { ConversionEngine.pdfPageCount(context, uri) }
                                pageOrder = (0 until pageCount).toList()
                                message = null
                            } catch (error: Throwable) { message = "读取失败：" + (error.message ?: "文件不是有效 PDF") }
                            finally { busy = false }
                        }
                    }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ConversionFilePreview(uris[index], names.getOrElse(index) { "PDF" }, Modifier.size(48.dp, 64.dp))
                        Text(names.getOrElse(index) { "PDF" } + if (activePdfIndex == index) " · 当前编辑" else "", Modifier.padding(start = 12.dp), color = if (activePdfIndex == index) MaterialTheme.colorScheme.primary else AppColors.MyText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().clickable { picker.launch(arrayOf("application/pdf")) },
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(appLineIconVector("upload"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(if (uris.isEmpty()) "选择一个或多个 PDF 文件" else "已选择 " + uris.size + " 个文件", color = AppColors.MyText, fontWeight = FontWeight.SemiBold)
                            Text(if (names.isEmpty()) "多选文件可按选择顺序合并" else names.joinToString("、"), color = AppColors.MyText.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("更换", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }
            }
            item { Text(if (pageCount > 0) "页面顺序 · 共 " + pageCount + " 页 · 已选 " + selected.size + " 页" else "页面列表", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            if (pageOrder.isEmpty()) {
                item { Text("选择 PDF 后，可在此调整页面顺序并选择需要处理的页面。", color = AppColors.MyText.copy(alpha = 0.6f), fontSize = 13.sp) }
            } else {
                items((pageOrder.size + 2) / 3) { rowIndex ->
                    Row(Modifier.fillMaxWidth().onSizeChanged { pageRowHeightPx = it.height }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (column in 0..2) {
                            val position = rowIndex * 3 + column
                            val pageIndex = pageOrder.getOrNull(position)
                            if (pageIndex == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                Card(
                                    modifier = Modifier.weight(1f).onSizeChanged { pageCellWidthPx = it.width }.onGloballyPositioned { coordinates -> pageCellRootY[position] = coordinates.positionInRoot().y; pageCellRootX[position] = coordinates.positionInRoot().x }.pointerInput(position) {
                                        var origin = 0
                                        var target = 0
                                        var dx = 0f
                                        var dy = 0f
                                        var pointerStartY = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { start ->
                                                pointerStartY = (pageCellRootY[position] ?: 0f) + start.y - pageListRootY
                                                origin = position
                                                target = position
                                                dragOriginSlot = position; dragDx = 0f; dragDy = 0f
                                                draggingPage = position
                                                dragTargetSlot = position
                                                dragPreviewPage = currentPageOrder.getOrElse(position) { pageIndex }
                                                dragOriginX = (pageCellRootX[position] ?: 0f) - pageListRootX
                                                dragOriginY = (pageCellRootY[position] ?: 0f) - pageListRootY
                                                dragPreviewX = dragOriginX
                                                dragPreviewY = dragOriginY
                                                dragScrollPx = 0f
                                                dx = 0f
                                                dy = 0f
                                            },
                                            onDragEnd = { dx = 0f; dy = 0f; draggingPage = -1; dragScrollDirection = 0; dragPreviewPage = -1; dragTargetSlot = -1; dragOriginSlot = -1 },
                                            onDragCancel = { dx = 0f; dy = 0f; draggingPage = -1; dragScrollDirection = 0; dragPreviewPage = -1; dragTargetSlot = -1 },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dx += amount.x
                                                dy += amount.y
                                                dragDx = dx; dragDy = dy
                                                dragPreviewX = dragOriginX + dx
                                                dragPreviewY = dragOriginY + dy
                                                val pointerY = pointerStartY + dy
                                                dragScrollDirection = when {
                                                    pointerY < 64.dp.toPx() -> -1
                                                    pointerY > pageViewportHeight - 64.dp.toPx() -> 1
                                                    else -> 0
                                                }
                                                updateDragTarget()
                                                target = dragTargetSlot
                                            }
                                        )
                                    }.clickable {
                                        selected = if (pageIndex in selected) selected - pageIndex else selected + pageIndex
                                    },
                                    colors = CardDefaults.cardColors(containerColor = if (dragTargetSlot == position) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else AppColors.MyCard),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (draggingPage >= 0 && pageIndex == dragPreviewPage) {
                                            Box(Modifier.fillMaxWidth().height(128.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                                                Text("放置到此", color = AppColors.MyText, fontSize = 11.sp)
                                            }
                                        } else uris.getOrNull(activePdfIndex)?.let { uri ->
                                            PdfPagePreview(uri, pageIndex, Modifier.fillMaxWidth().height(128.dp), if (pageIndex in previewPages) previewRotation else 0)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = pageIndex in selected,
                                                onCheckedChange = { checked -> selected = if (checked) selected + pageIndex else selected - pageIndex },
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Text("第 ${pageIndex + 1} 页", color = AppColors.MyText, fontSize = 11.sp)
                                        }
                                        Text("位置 ${position + 1}", color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 10.sp)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            androidx.compose.material3.TextButton(contentPadding = PaddingValues(0.dp), onClick = {
                                                if (position > 0) pageOrder = pageOrder.toMutableList().also { list ->
                                                    val tmp = list[position - 1]; list[position - 1] = list[position]; list[position] = tmp
                                                }
                                            }, enabled = position > 0) { Text("↑") }
                                            androidx.compose.material3.TextButton(contentPadding = PaddingValues(0.dp), onClick = {
                                                if (position < pageOrder.lastIndex) pageOrder = pageOrder.toMutableList().also { list ->
                                                    val tmp = list[position + 1]; list[position + 1] = list[position]; list[position] = tmp
                                                }
                                            }, enabled = position < pageOrder.lastIndex) { Text("↓") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.TextButton(onClick = { selected = pageOrder.toSet() }, enabled = pageOrder.isNotEmpty()) { Text("全选") }
                    androidx.compose.material3.TextButton(onClick = { selected = emptySet() }, enabled = selected.isNotEmpty()) { Text("清空") }
                    androidx.compose.material3.TextButton(onClick = { selected = pageOrder.filterNot { it in selected }.toSet() }, enabled = pageOrder.isNotEmpty()) { Text("反选") }
                    androidx.compose.material3.TextButton(onClick = { pageOrder = pageOrder.sorted() }, enabled = pageOrder.isNotEmpty()) { Text("恢复原序") }
                }
            }
            item {
                Text("页面操作", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { execute("reorder") }, enabled = uris.isNotEmpty() && pageOrder.isNotEmpty() && !busy, modifier = Modifier.fillMaxWidth()) { Text("按当前顺序导出") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { execute("extract") }, enabled = uris.size == 1 && selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("提取选中页") }
                        Button(onClick = { execute("delete") }, enabled = uris.size == 1 && selected.isNotEmpty() && selected.size < pageCount && !busy, modifier = Modifier.weight(1f)) { Text("删除选中页") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { execute("rotate", 90) }, enabled = uris.size == 1 && selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("右转90°") }
                        Button(onClick = { execute("rotate", 270) }, enabled = selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("左转90°") }
                        Button(onClick = { execute("rotate", 180) }, enabled = selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("180°") }
                    }
                    Button(onClick = { execute("split") }, enabled = uris.size == 1 && selected.isNotEmpty() && !busy, modifier = Modifier.fillMaxWidth()) { Text("拆分为单页") }
                    Button(onClick = { execute("merge") }, enabled = uris.size > 1 && !busy, modifier = Modifier.fillMaxWidth()) { Text("按文件选择顺序合并") }
                }
            }
            if (savedPdfUri != null && savedPdfName != null && savedPdfFolder != null) {
                item {
                    ConversionResultCard(
                        fileName = savedPdfName!!,
                        fileSize = savedPdfSize,
                        locationHint = savedPdfFolder!!,
                        onOpen = {
                            runCatching {
                                val open = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(savedPdfUri, savedPdfMime)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(open, "选择打开文件的软件"))
                            }.onFailure { message = "无法打开文件：" + (it.message ?: "没有可用的软件") }
                        },
                        onShare = {
                            runCatching {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = savedPdfMime
                                    putExtra(Intent.EXTRA_STREAM, savedPdfUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "分享处理后的文件"))
                            }.onFailure { message = "无法分享文件：" + (it.message ?: "未知错误") }
                        },
                        onAgain = {
                            savedPdfUri = null
                            savedPdfName = null
                            savedPdfSize = 0L
                            savedPdfFolder = null
                            message = null
                        }
                    )
                }
            }
            if (busy) item { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) }
            message?.let { status -> item { Text(status, color = AppColors.MyText.copy(alpha = 0.75f), fontSize = 12.sp) } }
        }
        if (dragPreviewPage >= 0 && uris.isNotEmpty()) {
            Card(
                modifier = Modifier.width(with(androidx.compose.ui.platform.LocalDensity.current) { pageCellWidthPx.toDp() }).offset {
                    androidx.compose.ui.unit.IntOffset(dragPreviewX.toInt(), dragPreviewY.toInt())
                },
                colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PdfPagePreview(uris[activePdfIndex], dragPreviewPage, Modifier.fillMaxWidth().height(128.dp), if (dragPreviewPage in previewPages) previewRotation else 0)
                    Text("第 ${dragPreviewPage + 1} 页", color = AppColors.MyText, fontSize = 11.sp)
                }
            }
        }
        }
    }
}

private fun conversionReadableFolder(context: android.content.Context, uri: android.net.Uri): String {
    val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
    val parentId = documentId.substringBeforeLast('/', missingDelimiterValue = documentId)
    if (parentId.startsWith("primary:")) return "/storage/emulated/0/" + parentId.removePrefix("primary:")
    // Non-primary document providers expose opaque document IDs, not filesystem paths.
    // Do not present those IDs as if they were real Android storage paths.
    return "已选择的保存位置"
}

private fun conversionThumbnail(
    context: android.content.Context,
    uri: android.net.Uri,
    targetSize: Int
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val limit = targetSize.coerceIn(1, 1024) * 2
    var sample = 1
    while (sample < 1 shl 30 && (bounds.outWidth / sample > limit || bounds.outHeight / sample > limit)) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = if (bounds.outMimeType in setOf("image/png", "image/webp", "image/gif")) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    if (android.os.Build.VERSION.SDK_INT < 24) return decoded
    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: return decoded
    val matrix = android.graphics.Matrix()
    when (orientation) {
        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        android.media.ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        android.media.ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return decoded
    }
    val corrected = runCatching { Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true) }.getOrNull() ?: return decoded
    if (corrected !== decoded) decoded.recycle()
    return corrected
}
