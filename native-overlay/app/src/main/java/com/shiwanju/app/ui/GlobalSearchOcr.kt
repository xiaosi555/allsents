package com.shiwanju.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Lightweight on-device OCR for image-only reading documents.
 * The Chinese model is delivered by Google Play services, not bundled in the APK.
 */
internal object GlobalSearchOcr {
    private const val MAX_CACHE_BYTES = 16L * 1024L * 1024L
    private const val MAX_PDF_PAGES = 500
    private const val MAX_CBZ_PAGES = 240
    private const val MAX_IMAGE_ENTRY_BYTES = 12 * 1024 * 1024

    fun readPdfSearchContent(context: Context, uri: Uri): String? =
        cached(context, uri, "pdf-pages-v1") { extractPdf(context, uri) }

    fun readCbzSearchContent(context: Context, uri: Uri): String? =
        cached(context, uri, "cbz-pages-v1") { extractCbz(context, uri) }

    /**
     * OCR the locally stored images currently present on the Xingtu canvas.
     * Only app-owned files are opened; remote/data/content URLs are ignored.
     * Per-image cache keys include file size and modification time.
     */
    fun readCanvasSearchContent(context: Context, html: String): String {
        val names = Regex("""<img\b[^>]*\bsrc\s*=\s*["']https?://xingtu\.local/assets/([A-Za-z0-9_.-]{1,120})["'][^>]*>""", RegexOption.IGNORE_CASE)
            .findAll(html).map { it.groupValues[1] }.distinct().take(24).toList()
        if (names.isEmpty()) return ""
        val root = File(context.filesDir, "xingtu_v4_media").canonicalFile
        val recognizer = newRecognizer()
        var totalImageBytes = 0L
        return try {
            buildString {
                names.forEachIndexed { index, name ->
                    val file = File(root, name).canonicalFile
                    if (!file.path.startsWith(root.path + File.separator) || !file.isFile ||
                        file.length() !in 1..(12L * 1024L * 1024L) ||
                        totalImageBytes + file.length() > 48L * 1024L * 1024L) return@forEachIndexed
                    totalImageBytes += file.length()
                    val version = "${file.length()}:${file.lastModified()}"
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                        .digest("canvas-image:${file.absolutePath}:${version}".toByteArray(Charsets.UTF_8))
                        .take(16).joinToString("") { "%02x".format(it) }
                    val cacheDir = File(context.cacheDir, "global_search_ocr").apply { mkdirs() }
                    val cacheFile = File(cacheDir, "img-$digest.txt")
                    val recognized = if (cacheFile.isFile && cacheFile.length() <= 256 * 1024L) {
                        runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
                    } else {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) "" else {
                            var sample = 1
                            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
                            val bitmap = BitmapFactory.decodeFile(file.absolutePath,
                                BitmapFactory.Options().apply { inSampleSize = sample })
                            if (bitmap == null) "" else try {
                                recognize(recognizer, bitmap).take(12000)
                            } finally {
                                bitmap.recycle()
                            }
                        }.also { text ->
                            if (text.isNotBlank() && text.toByteArray(Charsets.UTF_8).size <= 256 * 1024) {
                                runCatching { cacheFile.writeText(text, Charsets.UTF_8); trimOcrCache(cacheDir) }
                            }
                        }
                    }
                    if (recognized.isNotBlank()) {
                        append("\u001eIMAGE:").append(index).append("\u001e")
                        append(recognized).append('\n')
                    }
                }
            }.take(256 * 1024)
        } catch (_: Exception) {
            ""
        } finally {
            recognizer.close()
        }
    }

    private fun cached(context: Context, uri: Uri, kind: String, extract: () -> String?): String? {
        val key = runCatching {
            val version = context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null, null, null
            )?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (cursor.moveToFirst()) {
                    "${if (sizeIndex >= 0) cursor.getLong(sizeIndex) else -1L}:${if (modifiedIndex >= 0) cursor.getLong(modifiedIndex) else -1L}"
                } else "unknown"
            } ?: "unknown"
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest("${uri}|${kind}|${version}".toByteArray(Charsets.UTF_8))
                .take(16).joinToString("") { "%02x".format(it) }
            digest
        }.getOrNull() ?: return null
        val dir = File(context.cacheDir, "global_search_ocr").apply { mkdirs() }
        val file = File(dir, "$key.txt")
        if (file.isFile && file.length() <= MAX_CACHE_BYTES) {
            return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        }
        val text = extract() ?: return null
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= MAX_CACHE_BYTES) {
            runCatching { file.writeBytes(bytes); trimOcrCache(dir) }
        }
        return text
    }

    private fun newRecognizer() =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    private fun trimOcrCache(directory: File) {
        val files = directory.listFiles()?.filter { it.isFile }.orEmpty()
            .sortedBy { it.lastModified() }
        var total = files.sumOf { it.length() }
        files.forEach { file ->
            if (total <= MAX_CACHE_BYTES) return
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun recognize(recognizer: com.google.mlkit.vision.text.TextRecognizer, bitmap: Bitmap): String =
        Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0))).text

    private fun extractPdf(context: Context, uri: Uri): String? {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        val recognizer = newRecognizer()
        return try {
            descriptor.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    buildString {
                        val pages = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                        for (index in 0 until pages) {
                            append("\u001ePAGE:").append(index).append("\u001e")
                            renderer.openPage(index).use { page ->
                                val nativeText = if (Build.VERSION.SDK_INT >= 35) {
                                    page.textContents.joinToString("\n") { it.text }.trim()
                                } else ""
                                if (nativeText.length >= 24) {
                                    append(nativeText).append('\n')
                                } else {
                                    val scale = minOf(2f, 1800f / maxOf(page.width, page.height).toFloat())
                                        .coerceAtLeast(0.5f)
                                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    try {
                                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        append(recognize(recognizer, bitmap)).append('\n')
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            }
                            if (length >= (MAX_CACHE_BYTES / 3).toInt()) break
                        }
                    }
                }
            }
        } catch (_: Exception) {
            null // Model may still be downloading; don't cache a failed first attempt.
        } finally {
            recognizer.close()
        }
    }

    private fun extractCbz(context: Context, uri: Uri): String? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val recognizer = newRecognizer()
        return try {
            input.use { stream ->
                ZipInputStream(stream).use { zip ->
                    buildString {
                        var pageCount = 0
                        while (pageCount < MAX_CBZ_PAGES) {
                            val entry = zip.nextEntry ?: break
                            val name = entry.name.lowercase()
                            val isImage = !entry.isDirectory &&
                                (name.endsWith(".jpg") || name.endsWith(".jpeg") ||
                                 name.endsWith(".png") || name.endsWith(".webp") ||
                                 name.endsWith(".bmp"))
                            if (isImage) {
                                append("\u001ePAGE:").append(pageCount).append("\u001e")
                                val bytes = readEntryBounded(zip, MAX_IMAGE_ENTRY_BYTES)
                                if (bytes != null) {
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                                    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                                    var sample = 1
                                    while (maxSide > 1800 * sample) sample *= 2
                                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                                    if (bitmap != null) {
                                        try {
                                            append(recognize(recognizer, bitmap)).append('\n')
                                        } finally {
                                            bitmap.recycle()
                                        }
                                    }
                                }
                                pageCount++
                                if (length >= (MAX_CACHE_BYTES / 3).toInt()) break
                            }
                            zip.closeEntry()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            null // Keep failed/unavailable OCR out of cache so a later retry can work.
        } finally {
            recognizer.close()
        }
    }

    private fun readEntryBounded(zip: ZipInputStream, limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) return null
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
