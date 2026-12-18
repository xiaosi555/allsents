package com.shiwanju.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.caverock.androidsvg.SVG
import android.net.Uri
import android.text.Html
import android.os.Build
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import org.xmlpull.v1.XmlSerializer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.zip.ZipInputStream

/**
 * Small on-device import adapters for formats that can be converted to a
 * text-flow document without a third-party engine. PDF is intentionally not
 * accepted here: PdfRenderer draws pages but does not extract selectable text.
 */
internal object ReadestImportParser {
    data class EpubMetadata(val title: String = "", val author: String = "", val coverPath: String = "")

    /**
     * Read metadata and an embedded/representative cover for supported book formats.
     * Plain-text formats without embedded artwork intentionally keep the generated shelf cover.
     */
    fun readBookMetadata(context: Context, uri: Uri, extension: String): EpubMetadata {
        return runCatching {
            when (extension.lowercase()) {
                "epub" -> readEpubMetadata(context, uri)
                "fb2" -> readFb2Metadata(context, uri, readUriBytes(context, uri))
                "fbz" -> readFb2Metadata(context, uri, findFb2Entry(unzip(readUriBytes(context, uri))))
                "cbz" -> {
                    val files = unzip(readUriBytes(context, uri))
                    val cover = files.keys.filter { isBookImage(it) }
                        .sortedWith(compareBy<String>({ !it.substringAfterLast('/').contains(Regex("(?i)cover|front")) }, { naturalFileOrder(it) }))
                        .firstOrNull()?.let { path -> cacheBookCover(context, uri, path, files[path]!!) }.orEmpty()
                    EpubMetadata(coverPath = cover)
                }
                "docx" -> readDocxMetadata(context, uri)
                "pdf" -> EpubMetadata(coverPath = renderPdfCover(context, uri))
                "html", "htm", "xhtml" -> readHtmlMetadata(context, uri, readUriBytes(context, uri))
                "mht", "mhtml" -> readMhtMetadata(context, uri, readUriBytes(context, uri))
                "rtf" -> readRtfMetadata(context, uri, readUriBytes(context, uri))
                "mobi", "azw", "azw3", "prc" -> ReadestMobiAdapter.readMetadata(context, uri)
                else -> EpubMetadata()
            }
        }.getOrDefault(EpubMetadata())
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use {
            readBoundedBytes(it, MAX_ARCHIVE_BYTES.toLong(), "文件超过 64 MB，无法读取封面信息。")
        } ?: error("无法读取文件。")

    private fun readFb2Metadata(context: Context, uri: Uri, bytes: ByteArray): EpubMetadata {
        var title = ""
        val authorParts = mutableListOf<String>()
        var coverId = ""
        var coverBytes: ByteArray? = null
        val xml = parser(bytes)
        var event = xml.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (xml.name.substringAfter(':').lowercase()) {
                    "book-title" -> if (title.isBlank()) title = runCatching { xml.nextText().trim() }.getOrDefault("")
                    "first-name", "middle-name", "last-name", "nickname" -> {
                        val value = runCatching { xml.nextText().trim() }.getOrDefault("")
                        if (value.isNotBlank()) authorParts += value
                    }
                    "image" -> if (coverId.isBlank()) {
                        coverId = (xml.getAttributeValue("http://www.w3.org/1999/xlink", "href")
                            ?: xml.getAttributeValue(null, "href")).orEmpty().removePrefix("#")
                    }
                    "binary" -> {
                        val id = xml.getAttributeValue(null, "id").orEmpty()
                        if (id.isNotBlank() && id == coverId) {
                            val encoded = runCatching { xml.nextText().filterNot(Char::isWhitespace) }.getOrDefault("")
                            coverBytes = runCatching { android.util.Base64.decode(encoded, android.util.Base64.DEFAULT) }.getOrNull()
                        }
                    }
                }
            }
            event = xml.next()
        }
        val path = coverBytes?.takeIf { isSafeEpubImage("cover.jpg", it) }
            ?.let { cacheBookCover(context, Uri.parse("fb2:${title.hashCode()}"), "cover.jpg", it) }.orEmpty()
        return EpubMetadata(title, authorParts.distinct().joinToString(" "), path)
    }

    private fun readDocxMetadata(context: Context, uri: Uri): EpubMetadata {
        val files = unzip(readUriBytes(context, uri))
        val core = files["docProps/core.xml"]?.toString(Charsets.UTF_8).orEmpty()
        fun tagValue(name: String): String = Regex("<(?:\\w+:)?$name\\b[^>]*>(.*?)</(?:\\w+:)?$name\\s*>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(core)?.groupValues?.getOrNull(1)?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
        val title = tagValue("title")
        val author = tagValue("creator")
        // Prefer the package's explicit document thumbnail. If absent, only
        // accept media explicitly named as a cover/front page; never use an
        // arbitrary inline illustration as the book cover.
        val thumbnailEntry = listOf(
            "docProps/thumbnail.jpeg", "docProps/thumbnail.jpg",
            "docProps/thumbnail.png", "docProps/thumbnail.webp"
        ).firstOrNull { files.containsKey(it) }
        val namedCoverEntry = files.keys
            .filter { it.startsWith("word/media/", true) && isBookImage(it) }
            .filter { it.substringAfterLast('/').contains(Regex("(?i)cover|front")) }
            .sortedBy { naturalFileOrder(it) }
            .firstOrNull()
        val coverEntry = thumbnailEntry ?: namedCoverEntry
        val cover = coverEntry?.let { cacheBookCover(context, uri, it, files[it]!!) }.orEmpty()
        return EpubMetadata(title, author, cover)
    }


    private fun readHtmlMetadata(context: Context, uri: Uri, bytes: ByteArray): EpubMetadata {
        val html = decodeText(bytes)
        fun meta(vararg selectors: Regex): String {
            selectors.forEach { pattern ->
                pattern.find(html)?.groupValues?.getOrNull(1)?.let { value ->
                    if (value.isNotBlank()) return Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString().trim()
                }
            }
            return ""
        }
        val title = Regex("""(?is)<title\b[^>]*>(.*?)</title>""").find(html)
            ?.groupValues?.getOrNull(1)?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() }.orEmpty()
        val author = meta(
            Regex("""(?is)<meta\b[^>]*name\s*=\s*['"]author['"][^>]*content\s*=\s*['"]([^'"]+)"""),
            Regex("""(?is)<meta\b[^>]*content\s*=\s*['"]([^'"]+)['"][^>]*name\s*=\s*['"]author""")
        )
        val coverRef = meta(
            Regex("""(?is)<meta\b[^>]*(?:property|name)\s*=\s*['"](?:og:image|twitter:image|cover)['"][^>]*content\s*=\s*['"]([^'"]+)"""),
            Regex("""(?is)<meta\b[^>]*content\s*=\s*['"]([^'"]+)['"][^>]*(?:property|name)\s*=\s*['"](?:og:image|twitter:image|cover)"""),
            Regex("""(?is)<link\b[^>]*rel\s*=\s*['"]image_src['"][^>]*href\s*=\s*['"]([^'"]+)""")
        )
        val dataUri = coverRef.takeIf { it.startsWith("data:image/", true) }
        val coverBytes = dataUri?.let { value ->
            val comma = value.indexOf(',')
            if (comma < 0) null else runCatching {
                val header = value.substring(0, comma)
                val payload = value.substring(comma + 1)
                if (";base64" in header.lowercase()) android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
                else java.net.URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.ISO_8859_1)
            }.getOrNull()
        }
        val cover = coverBytes?.takeIf { isSafeEpubImage("cover.jpg", it) }
            ?.let { cacheBookCover(context, uri, "html-cover", it) }.orEmpty()
        return EpubMetadata(title, author, cover)
    }

    private fun readMhtMetadata(context: Context, uri: Uri, bytes: ByteArray): EpubMetadata {
        val source = bytes.toString(Charsets.ISO_8859_1)
        val boundary = Regex("""(?im)^Content-Type:\s*multipart/[^;]+;[^\r\n]*boundary\s*=\s*['"]?([^'";\r\n]+)""")
            .find(source)?.groupValues?.getOrNull(1) ?: return readHtmlMetadata(context, uri, bytes)
        val parts = source.substringAfter("\r\n\r\n", source.substringAfter("\n\n", ""))
            .split("--$boundary")
        data class MimePart(val headers: String, val body: String, val location: String, val contentId: String, val type: String)
        val parsed = parts.mapNotNull { raw ->
            val splitAt = raw.indexOf("\r\n\r\n").takeIf { it >= 0 } ?: raw.indexOf("\n\n")
            if (splitAt < 0) return@mapNotNull null
            val headers = raw.substring(0, splitAt)
            val body = raw.substring(splitAt + if (raw.startsWith("\r\n\r\n", splitAt)) 4 else 2)
                .trimEnd('\r', '\n', '-', ' ')
            val type = Regex("""(?im)^Content-Type:\s*([^;\r\n]+)""").find(headers)?.groupValues?.get(1)?.trim().orEmpty()
            val location = Regex("""(?im)^Content-Location:\s*([^\r\n]+)""").find(headers)?.groupValues?.get(1)?.trim().orEmpty()
            val cid = Regex("""(?im)^Content-ID:\s*<?([^>\r\n]+)>?""").find(headers)?.groupValues?.get(1)?.trim().orEmpty()
            MimePart(headers, body, location, cid, type)
        }
        fun decode(part: MimePart): ByteArray? = runCatching {
            when {
                Regex("""(?im)^Content-Transfer-Encoding:\s*base64""").containsMatchIn(part.headers) ->
                    android.util.Base64.decode(part.body.filterNot(Char::isWhitespace), android.util.Base64.DEFAULT)
                Regex("""(?im)^Content-Transfer-Encoding:\s*quoted-printable""").containsMatchIn(part.headers) ->
                    decodeQuotedPrintable(part.body)
                else -> part.body.toByteArray(Charsets.ISO_8859_1)
            }
        }.getOrNull()
        val htmlPart = parsed.firstOrNull { it.type.contains("html", true) }
        // MHTML parts may declare a legacy charset (for example GBK or Windows-1252).
        // Decode using the MIME header first; otherwise fall back to the HTML byte
        // detector so non-UTF-8 book metadata is not silently corrupted.
        val htmlCharsetName = htmlPart?.headers?.let { headers ->
            Regex("""(?i)charset\\s*=\\s*["']?([^;"'\\s]+)""")
                .find(headers)?.groupValues?.getOrNull(1)
        }
        val html = htmlPart?.let { part ->
            decode(part)?.let { content ->
                val declared = runCatching {
                    htmlCharsetName?.let { java.nio.charset.Charset.forName(it) }
                }.getOrNull()
                if (declared != null) String(content, declared) else decodeText(content)
            }
        }.orEmpty()
        val htmlMetadata = if (html.isNotBlank()) readHtmlMetadata(context, uri, html.toByteArray(Charsets.UTF_8)) else EpubMetadata()
        val coverRef = Regex("""(?is)<meta\b[^>]*(?:property|name)\s*=\s*['"](?:og:image|twitter:image|cover)['"][^>]*content\s*=\s*['"]([^'"]+)""").find(html)
            ?.groupValues?.getOrNull(1)
            ?: Regex("""(?is)<img\b[^>]*(?:id|class)\s*=\s*['"][^'"]*(?:cover|front)[^'"]*['"][^>]*src\s*=\s*['"]([^'"]+)""").find(html)
                ?.groupValues?.getOrNull(1)
        val selected = if (!coverRef.isNullOrBlank()) {
            val normalized = coverRef.removePrefix("cid:").trim('<', '>')
            parsed.firstOrNull { part ->
                part.contentId.equals(normalized, true) ||
                    part.location.equals(coverRef, true) ||
                    part.location.substringAfterLast('/').equals(coverRef.substringAfterLast('/'), true)
            }
        } else {
            parsed.firstOrNull { part ->
                val name = (part.location + " " + part.headers).lowercase()
                part.type.startsWith("image/") && Regex("""(^|[/\\\\\s;])(?:cover|front)(?:[-_.\s]|$)""").containsMatchIn(name)
            }
        }
        val cover = selected?.takeIf { it.type.startsWith("image/") }?.let { part ->
            decode(part)?.takeIf { isSafeEpubImage(part.location.ifBlank { "cover.jpg" }, it) }
                ?.let { cacheBookCover(context, uri, part.location.ifBlank { "mht-cover" }, it) }
        }.orEmpty()
        return EpubMetadata(htmlMetadata.title, htmlMetadata.author, cover)
    }

    private fun decodeQuotedPrintable(value: String): ByteArray {
        val normalized = value.replace(Regex("=\\r?\\n"), "")
        val output = ByteArrayOutputStream()
        var index = 0
        while (index < normalized.length) {
            if (normalized[index] == '=' && index + 2 < normalized.length) {
                val hex = normalized.substring(index + 1, index + 3)
                val decoded = hex.toIntOrNull(16)
                if (decoded != null) {
                    output.write(decoded)
                    index += 3
                    continue
                }
            }
            output.write(normalized[index].code and 0xff)
            index++
        }
        return output.toByteArray()
    }

    private fun readRtfMetadata(context: Context, uri: Uri, bytes: ByteArray): EpubMetadata {
        val rtf = bytes.toString(Charsets.ISO_8859_1)
        fun info(name: String): String {
            val match = Regex("(?is)\\\\$name\\s+((?:\\\\'..|\\\\[a-z]+-?\\d* ?|[^{}\\\\])+)")
                .find(rtf)?.groupValues?.getOrNull(1).orEmpty()
            return match.replace(Regex("\\\\'[0-9a-fA-F]{2}")) { it.value.substring(2).toInt(16).toChar().toString() }
                .replace(Regex("\\\\[a-z]+-?\\d* ?"), "")
                .replace(Regex("[{}]"), "").trim()
        }
        // RTF does not define a universal cover-image field. Do not promote an
        // arbitrary \pict illustration to a book cover.
        return EpubMetadata(info("title"), info("author"), "")
    }

    private fun renderPdfCover(context: Context, uri: Uri): String {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return ""
        descriptor.use { fd ->
            android.graphics.pdf.PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount == 0) return ""
                renderer.openPage(0).use { page ->
                    val width = 520
                    val height = (width.toFloat() * page.height / page.width).toInt().coerceIn(520, 900)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val output = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                    bitmap.recycle()
                    return cacheBookCover(context, uri, "first-page.png", output.toByteArray())
                }
            }
        }
    }

    private fun isBookImage(path: String): Boolean =
        path.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    private fun naturalFileOrder(path: String): String =
        path.lowercase().replace(Regex("\\d+")) { match -> match.value.padStart(12, '0') }

    private fun cacheBookCover(context: Context, uri: Uri, entryName: String, bytes: ByteArray): String {
        if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) return ""
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest((uri.toString() + "|" + entryName).toByteArray(Charsets.UTF_8))
            .take(12).joinToString("") { "%02x".format(it) }
        val ext = if (entryName.endsWith(".png", true) || entryName.endsWith(".webp", true)) {
            entryName.substringAfterLast('.').lowercase()
        } else if (entryName.endsWith(".jpg", true) || entryName.endsWith(".jpeg", true)) "jpg" else "png"
        val directory = java.io.File(context.filesDir, "readest_covers").apply { mkdirs() }
        val target = java.io.File(directory, "$digest.$ext")
        if (!target.exists() || target.length() != bytes.size.toLong()) target.writeBytes(bytes)
        return target.absolutePath
    }

    private fun stagedEpubArchive(context: Context, uri: Uri): java.io.File {
        val sourceVersion = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE, android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null, null, null
            )?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (cursor.moveToFirst()) {
                    "${if (sizeIndex >= 0) cursor.getLong(sizeIndex) else -1L}:" +
                        "${if (modifiedIndex >= 0) cursor.getLong(modifiedIndex) else -1L}"
                } else null
            }
        }.getOrNull()
        val version = sourceVersion?.takeIf { it != "-1:-1" } ?: "uncached:${System.nanoTime()}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("${uri}:${version}".toByteArray(Charsets.UTF_8))
            .take(16).joinToString("") { "%02x".format(it) }
        val directory = java.io.File(context.cacheDir, "readest_epub_archives")
        if (!directory.exists()) check(directory.mkdirs()) { "无法创建 EPUB 缓存目录。" }
        val target = java.io.File(directory, "$digest.epub")
        if (target.isFile && target.length() in 1..MAX_ARCHIVE_BYTES.toLong()) return target

        val temporary = java.io.File(directory, "$digest.tmp")
        temporary.delete()
        try {
            val input = context.contentResolver.openInputStream(uri) ?: error("无法打开 EPUB 文件。")
            input.use { source ->
                java.io.FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_ARCHIVE_BYTES.toLong()) {
                            "EPUB 文件超过 64 MB，已停止读取以保护设备内存。"
                        }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(temporary.isFile && temporary.length() > 0L) { "EPUB 文件为空或无法读取。" }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) { "无法保存 EPUB 缓存。" }
            return target
        } finally {
            temporary.delete()
        }
    }

    private fun readEpubArchiveEntries(context: Context, uri: Uri, chapterRange: IntRange? = null): Map<String, ByteArray> {
        // Stage the compressed archive once, then inflate only the package document,
        // spine chapters, navigation files and resources actually referenced by those
        // chapters. The old implementation inflated every manifest item, including
        // unused full-size artwork and fonts, before the first page could be shown.
        val staged = stagedEpubArchive(context, uri)
        try {
            java.util.zip.ZipFile(staged).use { archive ->
                val entriesByPath = linkedMapOf<String, java.util.zip.ZipEntry>()
                val enumeration = archive.entries()
                while (enumeration.hasMoreElements()) {
                    val entry = enumeration.nextElement()
                    if (!entry.isDirectory) {
                        entriesByPath[entry.name.replace('\\', '/').trimStart('/').lowercase()] = entry
                    }
                }
                fun entryBytes(path: String, limit: Long = MAX_ARCHIVE_BYTES.toLong()): ByteArray? {
                    val normalized = path.replace('\\', '/').trimStart('/').lowercase()
                    val entry = entriesByPath[normalized] ?: return null
                    return archive.getInputStream(entry).use { stream ->
                        readBoundedBytes(stream, limit, "EPUB 解压资源过大，已停止读取以保护设备内存。")
                    }
                }

                val container = entryBytes("META-INF/container.xml", 2 * 1024 * 1024L)
                    ?: error("EPUB 缺少 container.xml，文件可能已损坏。")
                val containerParser = parser(container)
                val rootfiles = mutableListOf<Pair<String, String>>()
                var event = containerParser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && containerParser.name.substringAfter(':') == "rootfile") {
                        val fullPath = containerParser.getAttributeValue(null, "full-path").orEmpty()
                        val media = containerParser.getAttributeValue(null, "media-type").orEmpty()
                        if (fullPath.isNotBlank()) rootfiles += fullPath to media
                    }
                    event = containerParser.next()
                }
                val rawPackagePath = rootfiles.firstOrNull {
                    it.second.equals("application/oebps-package+xml", true)
                }?.first ?: rootfiles.firstOrNull()?.first
                    ?: error("EPUB 未找到书籍目录文件。")
                val packagePath = normalizeEpubPath(decodeEpubUriPath(rawPackagePath))
                val opf = entryBytes(packagePath, 8 * 1024 * 1024L)
                    ?: error("EPUB 书籍目录文件缺失：$packagePath")

                val manifest = linkedMapOf<String, Pair<String, String>>()
                val spineIds = mutableListOf<String>()
                val navigationPaths = linkedSetOf<String>()
                val packageParser = parser(opf)
                event = packageParser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (packageParser.name.substringAfter(':').lowercase()) {
                            "item" -> {
                                val id = packageParser.getAttributeValue(null, "id").orEmpty()
                                val href = packageParser.getAttributeValue(null, "href").orEmpty()
                                val media = packageParser.getAttributeValue(null, "media-type").orEmpty()
                                val properties = packageParser.getAttributeValue(null, "properties").orEmpty()
                                if (id.isNotBlank() && href.isNotBlank()) {
                                    val resolved = resolveEpubHref(packagePath, href)
                                    manifest[id] = resolved to media
                                    if (properties.split(Regex("\\s+")).contains("nav") ||
                                        media.equals("application/x-dtbncx+xml", true)
                                    ) navigationPaths += resolved
                                }
                            }
                            "itemref" -> packageParser.getAttributeValue(null, "idref")
                                ?.takeIf(String::isNotBlank)?.let(spineIds::add)
                        }
                    }
                    event = packageParser.next()
                }

                val chapterPaths = spineIds.mapNotNull { manifest[it] }
                    .filter { (path, media) ->
                        media.contains("html", true) || path.endsWith(".xhtml", true) ||
                            path.endsWith(".html", true) || path.endsWith(".htm", true)
                    }
                    .map { it.first }
                require(chapterPaths.isNotEmpty()) { "EPUB 没有可读取的章节正文。" }

                val selectedChapterPaths = if (chapterRange == null) chapterPaths else chapterPaths.slice(chapterRange)
                require(selectedChapterPaths.isNotEmpty()) { "EPUB 章节范围无效或没有可读取的章节。" }
                val files = linkedMapOf<String, ByteArray>()
                var totalExpanded = 0L
                fun addEntry(path: String, limit: Long = MAX_ARCHIVE_BYTES.toLong()): ByteArray? {
                    val normalized = normalizeEpubPath(path)
                    if (normalized.isBlank()) return null
                    files[normalized]?.let { return it }
                    val remaining = (MAX_ARCHIVE_BYTES.toLong() - totalExpanded).coerceAtLeast(0L)
                    if (remaining <= 0L) error("EPUB 解压后超过 64 MB，已停止读取以保护设备内存。")
                    val bytes = entryBytes(normalized, minOf(limit, remaining)) ?: return null
                    totalExpanded += bytes.size
                    files[normalized] = bytes
                    return bytes
                }

                addEntry("META-INF/container.xml", 2 * 1024 * 1024L)
                addEntry(packagePath, 8 * 1024 * 1024L)
                navigationPaths.forEach { addEntry(it, 8 * 1024 * 1024L) }

                val styleQueue = java.util.ArrayDeque<String>()
                val queuedStyles = linkedSetOf<String>()
                val assetExtensions = setOf(
                    "jpg", "jpeg", "png", "gif", "webp", "avif", "svg",
                    "ttf", "otf", "ttc", "woff", "woff2", "css"
                )
                fun resolveReference(sourcePath: String, rawReference: String): String? {
                    val reference = rawReference.trim().substringBefore('#').substringBefore('?')
                    if (reference.isBlank() || reference.startsWith("#") ||
                        reference.startsWith("data:", true) || reference.startsWith("http:", true) ||
                        reference.startsWith("https:", true) || reference.startsWith("file:", true) ||
                        reference.startsWith("//")
                    ) return null
                    val resolved = resolveEpubHref(sourcePath, reference)
                    val extension = resolved.substringAfterLast('.', "").lowercase()
                    return resolved.takeIf { extension in assetExtensions }
                }
                fun collectReferences(sourcePath: String, source: String) {
                    // Stylesheets are discovered from link elements; image/font
                    // dependencies are discovered from XHTML attributes and CSS url().
                    Regex("(?is)<link\\b([^>]+)>").findAll(source).forEach { match ->
                        val attributes = match.groupValues[1]
                        val rel = Regex("(?i)rel\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                            .find(attributes)?.groupValues?.get(1).orEmpty()
                        val href = Regex("(?i)href\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                            .find(attributes)?.groupValues?.get(1)
                        if (rel.split(Regex("\\s+")).any { it.equals("stylesheet", true) } && !href.isNullOrBlank()) {
                            resolveReference(sourcePath, href)?.let { cssPath ->
                                if (cssPath.endsWith(".css", true) && queuedStyles.add(cssPath)) {
                                    styleQueue.addLast(cssPath)
                                }
                            }
                        }
                    }
                    Regex("(?is)(?:src|href|xlink:href|poster|data)\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                        .findAll(source).forEach { match ->
                            resolveReference(sourcePath, match.groupValues[1])?.let { asset ->
                                if (asset.endsWith(".css", true)) {
                                    if (queuedStyles.add(asset)) styleQueue.addLast(asset)
                                } else addEntry(asset, 8 * 1024 * 1024L)
                            }
                        }
                    Regex("(?is)url\\(\\s*['\\\"]?([^)'\\\"\\s]+)")
                        .findAll(source).forEach { match ->
                            resolveReference(sourcePath, match.groupValues[1])?.let { asset ->
                                if (asset.endsWith(".css", true)) {
                                    if (queuedStyles.add(asset)) styleQueue.addLast(asset)
                                } else addEntry(asset, 8 * 1024 * 1024L)
                            }
                        }
                }

                selectedChapterPaths.forEach { chapterPath ->
                    val chapter = addEntry(chapterPath, 12 * 1024 * 1024L)
                        ?: error("EPUB 章节文件缺失：$chapterPath")
                    collectReferences(chapterPath, chapter.toString(Charsets.UTF_8))
                }
                while (styleQueue.isNotEmpty()) {
                    val cssPath = styleQueue.removeFirst()
                    val css = addEntry(cssPath, 4 * 1024 * 1024L) ?: continue
                    collectReferences(cssPath, css.toString(Charsets.UTF_8))
                }

                require(files.containsKey("META-INF/container.xml") && files.containsKey(packagePath)) {
                    "EPUB 目录文件不完整，无法读取。"
                }
                return files
            }
        } finally {
            // Keep the validated archive in the app cache. First-chapter preview,
            // full-document fallback and subsequent chapter reads can reuse this
            // single staged copy instead of reopening the content-provider stream.
        }
    }

    fun readEpubMetadata(context: Context, uri: Uri): EpubMetadata {
        // Metadata import must not inflate every chapter, image, font and stylesheet
        // just to obtain a title and cover. Stream only container.xml, the OPF package,
        // and the selected cover entry; the full archive is decoded only when the
        // reader actually opens the book.
        val container = readZipEntry(context, uri, "META-INF/container.xml", 2 * 1024 * 1024)
            ?: return EpubMetadata()
        val cp = parser(container)
        val rootfiles = mutableListOf<Pair<String, String>>()
        var event = cp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && cp.name.substringAfter(':') == "rootfile") {
                val fullPath = cp.getAttributeValue(null, "full-path").orEmpty()
                val media = cp.getAttributeValue(null, "media-type").orEmpty()
                if (fullPath.isNotBlank()) rootfiles += fullPath to media
            }
            event = cp.next()
        }
        val rawPath = rootfiles.firstOrNull { it.second.equals("application/oebps-package+xml", true) }?.first
            ?: rootfiles.firstOrNull()?.first ?: return EpubMetadata()
        val packagePath = normalizeEpubPath(decodeEpubUriPath(rawPath))
        val opf = readZipEntry(context, uri, packagePath, 8 * 1024 * 1024)
            ?: return EpubMetadata()

        val manifest = linkedMapOf<String, Pair<String, String>>()
        var legacyCoverId = ""
        var title = ""
        var author = ""
        val pp = parser(opf)
        event = pp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (pp.name.substringAfter(':').lowercase()) {
                    "title" -> if (title.isBlank()) title = pp.nextText().trim()
                    "creator" -> if (author.isBlank()) author = pp.nextText().trim()
                    "item" -> {
                        val id = pp.getAttributeValue(null, "id").orEmpty()
                        val href = pp.getAttributeValue(null, "href").orEmpty()
                        val media = pp.getAttributeValue(null, "media-type").orEmpty()
                        val properties = pp.getAttributeValue(null, "properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            manifest[id] = resolveEpubHref(packagePath, href) to media
                            if ("cover-image" in properties.split(Regex("\\s+"))) legacyCoverId = id
                        }
                    }
                    "meta" -> if (pp.getAttributeValue(null, "name").equals("cover", true)) {
                        legacyCoverId = pp.getAttributeValue(null, "content").orEmpty()
                    }
                }
            }
            event = pp.next()
        }

        val coverEntry = manifest[legacyCoverId]
        val coverPath = coverEntry?.let { (path, media) ->
            if (!media.startsWith("image/", true)) return@let ""
            val imageBytes = readZipEntry(context, uri, path, 16 * 1024 * 1024)
                ?: return@let ""
            if (!isSafeEpubImage(path, imageBytes)) return@let ""
            val ext = path.substringAfterLast('.', "img").lowercase()
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(uri.toString().toByteArray(Charsets.UTF_8))
                .take(12).joinToString("") { "%02x".format(it) }
            val directory = java.io.File(context.filesDir, "readest_covers").apply { mkdirs() }
            val target = java.io.File(directory, "$digest.$ext")
            if (!target.exists() || target.length() != imageBytes.size.toLong()) target.writeBytes(imageBytes)
            target.absolutePath
        }.orEmpty()
        return EpubMetadata(title, author, coverPath)
    }

    private fun readZipEntry(
        context: Context,
        uri: Uri,
        requestedPath: String,
        maxEntryBytes: Int
    ): ByteArray? {
        val normalizedTarget = requestedPath.replace('\\', '/').trimStart('/')
        val input = context.contentResolver.openInputStream(uri) ?: error("无法读取 EPUB 文件。")
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.replace('\\', '/').trimStart('/') == normalizedTarget) {
                    return readBoundedBytes(
                        zip,
                        maxEntryBytes.toLong(),
                        "EPUB 元数据条目过大，已停止读取以保护设备内存。"
                    )
                }
                zip.closeEntry()
            }
        }
        return null
    }

    private data class EpubNavigationTarget(
        val fragment: String,
        val title: String,
        val level: Int,
        val sourceHref: String
    )

    private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024

    fun detectZipFormat(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri) ?: error("无法打开 ZIP 文件。")
        val names = mutableListOf<String>()
        var expanded = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    names += entry.name.replace('\\', '/')
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        expanded += count
                        require(expanded <= MAX_ARCHIVE_BYTES) { "ZIP 解压内容超过 64 MB，已停止识别。" }
                    }
                }
                zip.closeEntry()
            }
        }
        require(names.isNotEmpty()) { "ZIP 文件为空或已损坏。" }
        return when {
            names.any { it.equals("META-INF/container.xml", true) } -> "epub"
            names.any { it.endsWith(".fb2", true) } -> "fbz"
            names.any { it.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "avif") } -> "cbz"
            else -> error("ZIP 中没有识别到 EPUB、FB2 或漫画图片。")
        }
    }

    /**
     * Decode only the first EPUB spine chapter for an immediate first-paint preview.
     * The full document is loaded separately and remains the authoritative source.
     */
    fun readEpubFirstChapter(context: Context, uri: Uri): String =
        readEpubChapter(context, uri, 0)

    /**
     * Decode a single EPUB spine chapter while retaining the package/navigation
     * metadata and only the assets referenced by that chapter.
     */
    fun readEpubChapter(context: Context, uri: Uri, chapterIndex: Int): String {
        require(chapterIndex >= 0) { "EPUB 章节索引不能小于零。" }
        val entries = readEpubArchiveEntries(context, uri, chapterIndex..chapterIndex)
        return epubToText(context, entries)
    }

    fun read(context: Context, uri: Uri, extension: String): String {
        val normalizedExtension = extension.lowercase()
        // MOBI/AZW is streamed through ParcelFileDescriptor; do not duplicate the
        // complete book in memory before the record parser reads it.
        val bytes = if (normalizedExtension in setOf("mobi", "azw", "azw3", "prc", "epub")) {
            // MOBI is record-streamed and EPUB is read through ZipFile below;
            // neither needs a second full archive ByteArray in memory.
            ByteArray(0)
        } else {
            context.contentResolver.openInputStream(uri)?.use {
                readBoundedBytes(it, MAX_ARCHIVE_BYTES.toLong(), "文件超过 64 MB，已停止导入以保护设备内存。")
            } ?: error("无法打开文件，请重新选择。")
        }
        val text = when (normalizedExtension) {
            "txt" -> plainTextToMarkdown(decodeText(bytes))
            "md", "markdown" -> decodeText(bytes)
            "html", "htm", "xhtml" -> htmlToText(decodeText(bytes))
            "mht", "mhtml" -> mhtmlToText(decodeText(bytes))
            "rtf" -> rtfToText(decodeText(bytes))
            "docx" -> docxToText(unzip(bytes))
            "epub" -> epubToText(context, readEpubArchiveEntries(context, uri))
            "fb2" -> fb2ToText(bytes)
            "fbz" -> fb2ToText(findFb2Entry(unzip(bytes)))
            "zip" -> zipToText(context, unzip(bytes))
            "pdf" -> error("PDF 需要独立的固定版式页面渲染器，当前阅读页尚未接入，暂不能导入阅读。")
            "mobi", "azw", "azw3", "prc" -> htmlToText(ReadestMobiAdapter.read(context, uri))
            "cbz" -> error("已识别为漫画压缩包，但图片分页阅读器尚未接入，暂不能导入阅读。")
            else -> error("暂不支持 .$extension 格式。")
        }
        val normalized = normalizeImportedDocument(text)
        require(normalized.isNotBlank()) { "未能从文件中提取正文，请检查文件是否损坏或是否为受保护文档。" }
        return normalized
    }


    /**
     * Reuse an already-read Markdown/HTML source when the original-format
     * renderer is enabled, avoiding a second provider stream read on open.
     */
    fun readTextSource(source: String, extension: String): String {
        val text = when (extension.lowercase()) {
            "md", "markdown" -> source
            "html", "htm", "xhtml" -> htmlToText(source)
            else -> error("不支持从原始文本读取 .$extension 格式。")
        }
        return normalizeImportedDocument(text).also {
            require(it.isNotBlank()) { "未能从文件中提取正文。" }
        }
    }

    /** Read the source bytes without passing them through the reflow conversion pipeline. */
    fun readOriginalSource(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            readBoundedBytes(it, MAX_ARCHIVE_BYTES.toLong(), "文件超过 64 MB，无法打开原版阅读。")
        } ?: error("无法读取原始文档。")
        return decodeText(bytes).also { source ->
            require(source.isNotBlank()) { "原始文档内容为空。" }
        }
    }

    /** Read untouched HTML/XHTML markup for the browser renderer. */
    fun readOriginalHtml(context: Context, uri: Uri): String = readOriginalSource(context, uri)

    /**
     * Shared final cleanup for every reflowable import format.
     *
     * Format adapters are responsible for semantic extraction (headings,
     * paragraphs, lists and tables); this pass only normalizes transport-level
     * whitespace so EPUB/HTML/FB2/DOCX/RTF/TXT do not carry different kinds
     * of invisible spacing into the same reader renderer. Fenced code is
     * deliberately preserved byte-for-character apart from line endings.
     */
    private fun normalizeImportedDocument(source: String): String {
        val lines = source
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
        val output = ArrayList<String>(lines.size)
        var inFence = false
        var blankRun = 0

        for (rawLine in lines) {
            val trimmed = rawLine.trimStart()
            val isFence = trimmed.startsWith(96.toChar().toString().repeat(3)) || trimmed.startsWith("~~~")
            if (isFence) {
                inFence = !inFence
                blankRun = 0
                output += rawLine.trimEnd()
                continue
            }
            if (inFence) {
                output += rawLine
                continue
            }

            val line = rawLine
                .replace('\u00A0', ' ')
                .replace("\u200B", "")
                .replace("\uFEFF", "")
                .replace('\t', ' ')
                .filter { it >= ' ' }

            if (line.isBlank()) {
                blankRun++
                if (blankRun <= 2) output += ""
            } else {
                blankRun = 0
                output += line.trim()
            }
        }
        return output.joinToString("\n").trim()
    }

    private fun findFb2Entry(entries: Map<String, ByteArray>): ByteArray {
        val entry = entries.entries.firstOrNull { it.key.substringAfterLast('/').endsWith(".fb2", true) }
            ?: error("FBZ 压缩包中没有找到 FB2 正文文件。")
        return entry.value
    }

    private fun zipToText(context: Context, entries: Map<String, ByteArray>): String {
        val names = entries.keys
        val fb2 = names.firstOrNull { it.endsWith(".fb2", true) }
        if (fb2 != null) return fb2ToText(entries.getValue(fb2))
        if (names.any { it.equals("META-INF/container.xml", true) }) return epubToText(context, entries)
        val images = entries.filterKeys {
            it.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "avif")
        }
        if (images.isNotEmpty()) error("ZIP 已识别为包含 ${images.size} 张图片的漫画/图片压缩包；图片分页阅读器尚未接入。")
        error("无法识别 ZIP 内容：未找到 EPUB 目录、FB2 正文或图片文件。")
    }

    private fun fb2ToText(bytes: ByteArray): String {
        val p = parser(bytes)
        val out = StringBuilder()
        val ignored = setOf("description", "title-info", "document-info", "publish-info", "binary")
        var skipDepth = 0
        var sectionDepth = 0
        var inSectionTitle = false
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = p.name.substringAfter(':').lowercase()
                    if (tag in ignored) skipDepth++
                    if (skipDepth == 0) when (tag) {
                        "section" -> sectionDepth++
                        "title" -> {
                            inSectionTitle = true
                            if (out.isNotEmpty() && !out.endsWith("\n\n")) out.append("\n\n")
                            out.append("#".repeat(sectionDepth.coerceIn(1, 6))).append(' ')
                        }
                        "p" -> if (!inSectionTitle && out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
                        "subtitle", "text-author", "date", "v", "empty-line" ->
                            if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (skipDepth == 0) out.append(p.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    val tag = p.name.substringAfter(':').lowercase()
                    if (skipDepth == 0 && tag in setOf("p", "subtitle", "title", "text-author", "date", "v", "stanza")) {
                        out.append("\n\n")
                    }
                    if (skipDepth == 0 && tag == "title") inSectionTitle = false
                    if (skipDepth == 0 && tag == "section") sectionDepth = (sectionDepth - 1).coerceAtLeast(0)
                    if (tag in ignored && skipDepth > 0) skipDepth--
                }
            }
            event = p.next()
        }
        return out.toString().replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private fun mhtmlToText(source: String): String {
        val boundary = Regex("(?im)^--([^\r\n]+)").find(source)?.groupValues?.get(1)
        val parts = if (boundary == null) listOf(source) else source.split("--$boundary")
        val htmlPart = parts.firstOrNull { Regex("(?im)^Content-Type:\\s*text/html").containsMatchIn(it) }
            ?: parts.firstOrNull { it.contains("<html", true) || it.contains("<!doctype", true) }
            ?: error("MHTML 文件中没有找到 HTML 正文部分。")
        val headersEnd = htmlPart.indexOf("\r\n\r\n").takeIf { it >= 0 }
            ?: htmlPart.indexOf("\n\n").takeIf { it >= 0 }
        val headers = if (headersEnd == null) "" else htmlPart.substring(0, headersEnd)
        var payload = if (headersEnd == null) htmlPart else htmlPart.substring(headersEnd + if (htmlPart.startsWith("\r\n", headersEnd)) 4 else 2)
        val charsetName = Regex("(?i)charset\\s*=\\s*[\"']?([^;\"'\\s]+)").find(headers)?.groupValues?.get(1)
        payload = when {
            Regex("(?im)^Content-Transfer-Encoding:\\s*base64").containsMatchIn(headers) ->
                runCatching { String(android.util.Base64.decode(payload.filterNot(Char::isWhitespace), android.util.Base64.DEFAULT), charsetName?.let { java.nio.charset.Charset.forName(it) } ?: Charsets.UTF_8) }.getOrDefault(payload)
            Regex("(?im)^Content-Transfer-Encoding:\\s*quoted-printable").containsMatchIn(headers) ->
                decodeQuotedPrintable(payload, charsetName)
            else -> payload
        }
        return htmlToText(payload)
    }

    private fun decodeQuotedPrintable(value: String, charsetName: String?): String {
        val normalized = value.replace("=\r\n", "").replace("=\n", "")
        val bytes = ByteArrayOutputStream()
        var i = 0
        while (i < normalized.length) {
            if (normalized[i] == '=' && i + 2 < normalized.length) {
                val hex = normalized.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) { bytes.write(hex); i += 3; continue }
            }
            bytes.write(normalized[i].toString().toByteArray(Charsets.ISO_8859_1)); i++
        }
        val charset = runCatching { charsetName?.let { java.nio.charset.Charset.forName(it) } }.getOrNull() ?: Charsets.UTF_8
        return String(bytes.toByteArray(), charset)
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8.removePrefix("\uFEFF")
        return runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }
            .getOrDefault(utf8)
    }

    /**
     * Plain-text books have no semantic heading tags. Detect only strong,
     * standalone chapter-title patterns and preserve all other lines as prose.
     * This gives TXT the same Markdown document contract as EPUB/MOBI/HTML
     * without turning ordinary numbered sentences into false TOC entries.
     */
    private fun plainTextToMarkdown(source: String): String {
        val normalized = source
            .replace('\u00A0', ' ')
            .replace(Regex("[ \t]+\n"), "\n")
            .replace(Regex("\n[ \t]+"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (normalized.isBlank()) return normalized

        val volumePattern = Regex(
            "^(?:卷\\s*[一二三四五六七八九十百千万零〇两0-9]+|第\\s*[一二三四五六七八九十百千万零〇两0-9]+\\s*(?:卷|部)|(?:序章|楔子|前言|后记|引子|番外))(?:[：:、.．\\s].*)?$"
        )
        val chapterPattern = Regex(
            "^(?:第\\s*[一二三四五六七八九十百千万零〇两0-9]+\\s*[章节回集篇]|Chapter\\s+\\d+[A-Za-z]?|CHAPTER\\s+\\d+[A-Za-z]?|(?:序|终)章)(?:[：:、.．\\s].*)?$",
            RegexOption.IGNORE_CASE
        )
        val partPattern = Regex(
            "^(?:Part\\s+[IVXLCDM0-9]+|BOOK\\s+[IVXLCDM0-9]+)(?:[：:、.．\\s].*)?$",
            RegexOption.IGNORE_CASE
        )
        val lines = normalized.split('\n')
        val output = StringBuilder(normalized.length + 64)
        lines.forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) {
                while (output.endsWith("\n\n\n")) output.setLength(output.length - 1)
                if (output.isNotEmpty() && !output.endsWith("\n\n")) output.append("\n\n")
                return@forEachIndexed
            }
            val isVolume = volumePattern.matches(line)
            val isChapter = chapterPattern.matches(line) || partPattern.matches(line)
            if (isVolume || isChapter) {
                while (output.endsWith("\n")) output.setLength(output.length - 1)
                if (output.isNotEmpty()) output.append("\n\n")
                output.append(if (isVolume) "# " else "## ").append(line)
                output.append("\n\n")
            } else {
                if (output.isNotEmpty() && !output.endsWith("\n\n") && !output.endsWith("\n")) {
                    output.append(' ')
                }
                output.append(line)
                if (index < lines.lastIndex) output.append(' ')
            }
        }
        return output.toString()
            .replace(Regex("[ \t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun htmlToText(source: String): String {
        val cleaned = source
            .replace(Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>"), "")
            // Preserve semantic heading levels before Android's HTML converter
            // flattens the markup into a Spanned string.
            .replace(Regex("(?i)<h([1-6])\\b[^>]*>")) { match ->
                "\n\n" + "#".repeat(match.groupValues[1].toInt()) + " "
            }
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|section|article|h[1-6]|li|blockquote|tr|pre)\\s*>"), "\n\n")
        val spanned = if (Build.VERSION.SDK_INT >= 24)
            Html.fromHtml(cleaned, Html.FROM_HTML_MODE_LEGACY)
        else @Suppress("DEPRECATION") Html.fromHtml(cleaned)
        return spanned.toString().replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
    }

    private fun rtfToText(source: String): String {
        val out = StringBuilder()
        val destinationStack = mutableListOf<Boolean>()
        var skipDestination = false
        var outlineLevel = 0
        var paragraphStart = 0
        var unicodeFallbackCount = 1
        var fallbackCharactersToSkip = 0
        var i = 0

        fun appendVisible(value: Char) {
            if (skipDestination) return
            if (fallbackCharactersToSkip > 0) {
                fallbackCharactersToSkip--
                return
            }
            out.append(value)
        }

        fun finishParagraph() {
            if (skipDestination) return
            if (outlineLevel in 1..6 && out.length > paragraphStart) {
                out.insert(paragraphStart, "#".repeat(outlineLevel) + " ")
            }
            out.append("\n\n")
            paragraphStart = out.length
            outlineLevel = 0
        }

        while (i < source.length) {
            when (val ch = source[i]) {
                '{' -> {
                    destinationStack += skipDestination
                    i++
                }
                '}' -> {
                    skipDestination = if (destinationStack.isNotEmpty()) {
                        destinationStack.removeAt(destinationStack.lastIndex)
                    } else false
                    i++
                }
                '\\' -> {
                    if (i + 1 >= source.length) break
                    val next = source[i + 1]
                    if (next == '\\' || next == '{' || next == '}') {
                        appendVisible(next)
                        i += 2
                    } else if (next == '\'') {
                        if (i + 3 < source.length) {
                            val hex = source.substring(i + 2, i + 4).toIntOrNull(16)
                            if (hex != null) appendVisible(hex.toChar())
                            i += 4
                        } else i += 2
                    } else if (next == '~' || next == '-' || next == '_') {
                        when (next) {
                            '~' -> appendVisible('\u00A0')
                            '-' -> appendVisible('\u00AD')
                            '_' -> appendVisible('\u2011')
                        }
                        i += 2
                    } else if (next == '*') {
                        // RTF's starred destinations are ignorable extension groups.
                        skipDestination = true
                        i += 2
                    } else {
                        val startWord = i + 1
                        var endWord = startWord
                        while (endWord < source.length && source[endWord].isLetter()) endWord++
                        val word = source.substring(startWord, endWord)
                        var numberEnd = endWord
                        if (numberEnd < source.length && source[numberEnd] == '-') numberEnd++
                        while (numberEnd < source.length && source[numberEnd].isDigit()) numberEnd++
                        val value = source.substring(endWord, numberEnd).toIntOrNull()

                        if (word in setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer", "filetbl", "listtable", "listoverridetable", "revtbl", "xmlnstbl")) {
                            skipDestination = true
                        }

                        if (!skipDestination) when (word) {
                            "par" -> finishParagraph()
                            "line" -> appendVisible('\n')
                            "tab" -> appendVisible('\t')
                            "u" -> if (value != null) {
                                // RTF stores Unicode as signed 16-bit values followed by
                                // a configurable ANSI fallback character sequence.
                                val codeUnit = if (value < 0) value + 65536 else value
                                if (fallbackCharactersToSkip == 0) out.append(codeUnit.toChar())
                                fallbackCharactersToSkip = unicodeFallbackCount
                            }
                            "uc" -> unicodeFallbackCount = (value ?: 1).coerceIn(0, 16)
                            "outlinelevel" -> outlineLevel = if (value != null && value in 0..5) value + 1 else 0
                            "emdash" -> appendVisible('\u2014')
                            "endash" -> appendVisible('\u2013')
                            "bullet" -> appendVisible('\u2022')
                            "lquote" -> appendVisible('\u2018')
                            "rquote" -> appendVisible('\u2019')
                            "ldblquote" -> appendVisible('\u201C')
                            "rdblquote" -> appendVisible('\u201D')
                        }
                        i = if (numberEnd < source.length && source[numberEnd] == ' ') numberEnd + 1 else numberEnd
                    }
                }
                else -> {
                    if (ch != '\n' && ch != '\r') appendVisible(ch)
                    i++
                }
            }
        }

        if (out.length > paragraphStart) {
            if (outlineLevel in 1..6) out.insert(paragraphStart, "#".repeat(outlineLevel) + " ")
        }
        return out.toString().replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val remaining = MAX_ARCHIVE_BYTES.toLong() - total
                    val data = readBoundedBytes(
                        zip,
                        remaining,
                        "压缩文档解压后超过 64 MB，已停止导入以保护设备内存。"
                    )
                    total += data.size
                    entries[entry.name.replace('\\', '/')] = data
                }
                zip.closeEntry()
            }
        }
        require(entries.isNotEmpty()) { "压缩文档中没有可读取的内容。" }
        return entries
    }

    /**
     * Read a stream with a hard limit before allocating the complete payload.
     * This protects both standalone documents and individual ZIP entries from
     * oversized input being materialized by readBytes().
     */
    private fun readBoundedBytes(
        input: java.io.InputStream,
        maxBytes: Long,
        errorMessage: String
    ): ByteArray {
        require(maxBytes >= 0L) { errorMessage }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { errorMessage }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parser(bytes: ByteArray): XmlPullParser =
        XmlPullParserFactory.newInstance().newPullParser().apply {
            // Let the XML parser honor the BOM and XML declaration. Forcing
            // UTF-8 rejects otherwise valid UTF-16 EPUB package/navigation files.
            setInput(ByteArrayInputStream(bytes), null)
        }

    private fun docxToText(entries: Map<String, ByteArray>): String {
        val xml = entries["word/document.xml"] ?: error("DOCX 缺少 word/document.xml，文件可能已损坏。")

        // Resolve paragraph styles through styles.xml so custom styles based on
        // Heading 1..6 and localized heading names also enter the TOC.
        data class DocxStyle(val name: String, val basedOn: String?, val outlineLevel: Int?)
        val styles = linkedMapOf<String, DocxStyle>()
        entries["word/styles.xml"]?.let { stylesXml ->
            val styleParser = parser(stylesXml)
            var styleId: String? = null
            var styleName = ""
            var basedOn: String? = null
            var outlineLevel: Int? = null
            var styleDepth = -1
            var styleEvent = styleParser.eventType
            while (styleEvent != XmlPullParser.END_DOCUMENT) {
                when (styleEvent) {
                    XmlPullParser.START_TAG -> when (styleParser.name.substringAfter(':')) {
                        "style" -> {
                            styleDepth = styleParser.depth
                            styleId = styleParser.getAttributeValue(null, "styleId")
                                ?: styleParser.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "styleId")
                            styleName = ""
                            basedOn = null
                            outlineLevel = null
                        }
                        "name" -> if (styleDepth >= 0) {
                            styleName = (styleParser.getAttributeValue(null, "val")
                                ?: styleParser.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val")).orEmpty()
                        }
                        "basedOn" -> if (styleDepth >= 0) {
                            basedOn = styleParser.getAttributeValue(null, "val")
                                ?: styleParser.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val")
                        }
                        "outlineLvl" -> if (styleDepth >= 0) {
                            outlineLevel = (styleParser.getAttributeValue(null, "val")
                                ?: styleParser.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val"))
                                ?.toIntOrNull()?.takeIf { it in 0..5 }?.plus(1)
                        }
                    }
                    XmlPullParser.END_TAG -> if (styleParser.name.substringAfter(':') == "style" &&
                        styleDepth == styleParser.depth
                    ) {
                        styleId?.let { styles[it] = DocxStyle(styleName, basedOn, outlineLevel) }
                        styleDepth = -1
                        styleId = null
                    }
                }
                styleEvent = styleParser.next()
            }
        }

        fun resolveStyleHeading(styleId: String, visited: Set<String> = emptySet()): Int? {
            if (styleId in visited) return null
            val style = styles[styleId] ?: return null
            style.outlineLevel?.let { return it }
            val normalized = style.name.lowercase().replace(Regex("[\\s_-]+"), "")
            val namedLevel = Regex("^(?:heading|标题)([1-6])$").find(normalized)
                ?.groupValues?.get(1)?.toIntOrNull()
            if (namedLevel != null) return namedLevel
            if (normalized == "title" || normalized == "标题") return 1
            return style.basedOn?.let { resolveStyleHeading(it, visited + styleId) }
        }

        val p = parser(xml)
        val out = StringBuilder()
        val paragraph = StringBuilder()
        var headingLevel = 0
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (p.name.substringAfter(':')) {
                    "p" -> { paragraph.setLength(0); headingLevel = 0 }
                    "pStyle" -> {
                        val style = (p.getAttributeValue(null, "val")
                            ?: p.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val")).orEmpty()
                        headingLevel = resolveStyleHeading(style)
                            ?: Regex("(?i)^heading([1-6])$").find(style)?.groupValues?.get(1)?.toIntOrNull()
                            ?: if (style.equals("Title", true)) 1 else headingLevel
                    }
                    "outlineLvl" -> {
                        val level = (p.getAttributeValue(null, "val")
                            ?: p.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val"))?.toIntOrNull()
                        if (level != null && level in 0..5) headingLevel = level + 1
                    }
                    "t" -> paragraph.append(p.nextText())
                    "tab" -> paragraph.append('\t')
                    "br", "cr" -> paragraph.append('\n')
                }
                XmlPullParser.END_TAG -> if (p.name.substringAfter(':') == "p") {
                    val value = paragraph.toString().trim()
                    if (value.isNotEmpty()) {
                        if (headingLevel in 1..6) out.append("#".repeat(headingLevel)).append(' ')
                        out.append(value).append("\n\n")
                    }
                }
            }
            event = p.next()
        }
        return out.toString().trim()
    }

    private fun epubToText(context: Context, entries: Map<String, ByteArray>): String {
        val files = linkedMapOf<String, ByteArray>()
        entries.forEach { (rawPath, bytes) ->
            val normalizedPath = normalizeEpubPath(rawPath)
            require(normalizedPath.isNotBlank()) { "EPUB 中存在无效的空资源路径。" }
            require(!files.containsKey(normalizedPath)) {
                "EPUB 中存在重复资源路径：$normalizedPath"
            }
            files[normalizedPath] = bytes
        }
        val container = epubFile(files, "META-INF/container.xml")
            ?: error("EPUB 缺少 container.xml，文件可能已损坏。")
        val cp = parser(container)
        val rootfiles = mutableListOf<Pair<String, String>>()
        var event = cp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && cp.name.substringAfter(':') == "rootfile") {
                val fullPath = cp.getAttributeValue(null, "full-path")?.trim().orEmpty()
                val mediaType = cp.getAttributeValue(null, "media-type")?.trim().orEmpty()
                if (fullPath.isNotEmpty()) rootfiles += fullPath to mediaType
            }
            event = cp.next()
        }
        // OCF permits more than one rootfile (for example, alternate renditions).
        // Prefer the standard package-document media type instead of blindly
        // opening the first entry, while retaining compatibility with older
        // containers that omit media-type.
        val selectedRootfile = rootfiles.firstOrNull {
            it.second.equals("application/oebps-package+xml", ignoreCase = true)
        } ?: rootfiles.firstOrNull()
        val rawPackagePath = selectedRootfile?.first
            ?: error("EPUB 未找到书籍目录文件。")
        val packagePath = normalizeEpubPath(decodeEpubUriPath(rawPackagePath))
        require(packagePath.isNotBlank()) { "EPUB 书籍目录路径无效。" }
        val opf = epubFile(files, packagePath) ?: error("EPUB 书籍目录文件缺失：$packagePath")
        val manifest = linkedMapOf<String, Pair<String, String>>()
        val spine = mutableListOf<String>()
        val pp = parser(opf)
        event = pp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) when (pp.name.substringAfter(':')) {
                "item" -> {
                    val id = pp.getAttributeValue(null, "id")
                    val href = pp.getAttributeValue(null, "href")
                    val media = pp.getAttributeValue(null, "media-type").orEmpty()
                    if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                        manifest[id] = resolveEpubHref(packagePath, href) to media
                    }
                }
                "itemref" -> pp.getAttributeValue(null, "idref")?.let { spine += it }
            }
            event = pp.next()
        }
        val chapterPaths = spine.mapNotNull { manifest[it] }
            .filter { (path, media) ->
                media.contains("html", true) || path.endsWith(".xhtml", true) ||
                    path.endsWith(".html", true) || path.endsWith(".htm", true)
            }.map { it.first }
        // Preserve OPF spine order exactly. A package may intentionally reference
        // the same XHTML resource more than once; distinct() silently drops that
        // occurrence and shifts every later reading position.
        require(chapterPaths.isNotEmpty()) { "EPUB 没有可读取的章节正文。" }

        // EPUB 3 Navigation Document and EPUB 2 NCX are both valid sources
        // for chapter labels. Feed those labels into the reader's existing
        // heading/TOC model without changing the library's document contract.
        // A broken optional NCX/nav document must not prevent otherwise
        // readable chapter XHTML from opening.
        val navigationTitles = runCatching {
            readEpubNavigationTitles(files, packagePath, manifest)
        }.getOrDefault(emptyMap())
        val chapters = chapterPaths.mapNotNull { chapterPath ->
            epubFile(files, chapterPath)?.let { raw ->
                val chapterNavigation = navigationTitles[chapterPath].orEmpty()
                // XHTML IDs are unique targets. A navigation document may
                // nevertheless list the same fragment more than once (often
                // once in a page-list and once in the TOC, or with aliases).
                // Keep the first TOC-order label deterministically instead of
                // allowing associate() to silently replace it with the last.
                val fragmentTitles = linkedMapOf<String, EpubNavigationTarget>().apply {
                    chapterNavigation.forEach { target ->
                        if (target.fragment.isNotBlank() && target.title.isNotBlank() && !containsKey(target.fragment)) {
                            put(target.fragment, target)
                        }
                    }
                }
                // Prefer the semantic XHTML/CSS converter, but fall back to
                // Android's tolerant HTML parser for legacy EPUBs whose XHTML
                // contains undeclared entities or minor XML well-formedness errors.
                val markdown = runCatching {
                    val fontFaces = runCatching {
                        readEpubFontFaces(context, chapterPath, raw, files, packagePath)
                    }.getOrDefault(emptyMap())
                    val cssRules = runCatching {
                        readEpubCssRules(chapterPath, raw, files)
                    }.getOrDefault(emptyList())
                    epubXhtmlToMarkdown(
                        context, chapterPath, raw, files, cssRules, fontFaces, fragmentTitles
                    )
                }.getOrElse {
                    htmlToText(decodeText(raw))
                }.takeIf(String::isNotBlank) ?: return@let null
                val chapterTarget = chapterNavigation.firstOrNull { it.fragment.isBlank() }
                val pathTitle = chapterTarget?.title
                val firstHeading = markdown.lineSequence().firstOrNull { it.trim().startsWith("#") }
                    ?.trim()?.trimStart('#')?.trim()
                val chapterBody = if (pathTitle.isNullOrBlank() || firstHeading.equals(pathTitle, ignoreCase = true)) {
                    markdown
                } else "# $pathTitle\n\n$markdown"
                val chapterAnchor = pathTitle?.takeIf(String::isNotBlank)?.let {
                    epubTocMarker(chapterTarget?.level ?: 1, it, chapterTarget?.sourceHref.orEmpty()) + "\n"
                }.orEmpty()
                chapterAnchor + chapterBody
            }
        }
        require(chapters.isNotEmpty()) { "EPUB 目录存在，但未能读取任何章节正文。" }
        return chapters.joinToString("\n\n---\n\n")
    }

    private fun epubTocMarker(level: Int, title: String, sourceHref: String): String {
        val encodedHref = Uri.encode(sourceHref, "")
        val encodedTitle = Uri.encode(title, "")
        return "[[READest_TOC:${level.coerceIn(1, 6)}|$encodedHref|$encodedTitle]]"
    }

    private fun readEpubNavigationTitles(
        files: Map<String, ByteArray>,
        packagePath: String,
        manifest: Map<String, Pair<String, String>>
    ): Map<String, List<EpubNavigationTarget>> {
        val result = linkedMapOf<String, MutableList<EpubNavigationTarget>>()
        val opfBytes = epubFile(files, packagePath) ?: return emptyMap()
        val opfParser = parser(opfBytes)
        val navPaths = mutableListOf<String>()
        val ncxPaths = mutableListOf<String>()
        var event = opfParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && opfParser.name.substringAfter(':') == "item") {
                val href = opfParser.getAttributeValue(null, "href")
                val media = opfParser.getAttributeValue(null, "media-type").orEmpty()
                val properties = opfParser.getAttributeValue(null, "properties").orEmpty()
                if (!href.isNullOrBlank()) {
                    val resolved = resolveEpubHref(packagePath, href)
                    if (properties.split(Regex("\\s+")).contains("nav")) navPaths += resolved
                    if (media.equals("application/x-dtbncx+xml", true)) ncxPaths += resolved
                }
            }
            event = opfParser.next()
        }

        fun addTarget(sourcePath: String, href: String?, label: String, level: Int) {
            if (href.isNullOrBlank() || label.isBlank()) return
            val rawPath = href.substringBefore('#').substringBefore('?')
            val path = resolveEpubHref(sourcePath, rawPath)
            // URI.fragment percent-decodes without treating '+' as a form-encoded space.
            val rawFragment = href.substringAfter('#', "").substringBefore('?')
            // EPUB fragments are URI-encoded identifiers, not form data:
            // Uri.decode preserves literal '+' while decoding Chinese and spaces.
            val fragment = Uri.decode(rawFragment)
            val entries = result.getOrPut(path) { mutableListOf() }
            val normalizedLevel = level.coerceIn(1, 6)
            if (entries.none { it.fragment == fragment && it.title.equals(label, true) }) {
                entries += EpubNavigationTarget(fragment, label, normalizedLevel, href)
            }
        }

        navPaths.forEach { navPath ->
            val bytes = epubFile(files, navPath) ?: return@forEach
            val p = parser(bytes)
            var insideToc = false
            var tocDepth = 0
            var anchorDepth = -1
            val listItemDepths = mutableListOf<Int>()
            var anchorLevel = 1
            var anchorHref: String? = null
            val anchorLabel = StringBuilder()
            var navEvent = p.eventType
            while (navEvent != XmlPullParser.END_DOCUMENT) {
                when (navEvent) {
                    XmlPullParser.START_TAG -> when (p.name.substringAfter(':').lowercase()) {
                        "nav" -> {
                            val type = p.getAttributeValue("http://www.idpf.org/2007/ops", "type")
                                ?: p.getAttributeValue(null, "epub:type").orEmpty()
                            if (type.split(Regex("\\s+")).contains("toc")) {
                                insideToc = true
                                tocDepth = p.depth
                            }
                        }
                        "li" -> if (insideToc) listItemDepths += p.depth
                        "a" -> if (insideToc && anchorDepth < 0) {
                            anchorDepth = p.depth
                            anchorLevel = listItemDepths.size.coerceIn(1, 6)
                            anchorHref = p.getAttributeValue(null, "href")
                            anchorLabel.setLength(0)
                        }
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (anchorDepth >= 0) {
                        anchorLabel.append(p.text.orEmpty())
                    }
                    XmlPullParser.END_TAG -> when (p.name.substringAfter(':').lowercase()) {
                        "a" -> if (anchorDepth == p.depth) {
                            addTarget(navPath, anchorHref, anchorLabel.toString().replace(Regex("\\s+"), " ").trim(), anchorLevel)
                            anchorDepth = -1
                            anchorHref = null
                            anchorLabel.setLength(0)
                        }
                        "li" -> if (insideToc && listItemDepths.isNotEmpty() && listItemDepths.last() == p.depth) {
                            listItemDepths.removeAt(listItemDepths.lastIndex)
                        }
                        "nav" -> if (insideToc && p.depth == tocDepth) {
                            insideToc = false
                            listItemDepths.clear()
                            anchorDepth = -1
                            anchorHref = null
                            anchorLabel.setLength(0)
                        }
                    }
                }
                navEvent = p.next()
            }
        }

        ncxPaths.forEach { ncxPath ->
            val bytes = epubFile(files, ncxPath) ?: return@forEach
            val p = parser(bytes)
            val pointStack = mutableListOf<Pair<String?, StringBuilder>>()
            var captureTextDepth = -1
            var ncxEvent = p.eventType
            while (ncxEvent != XmlPullParser.END_DOCUMENT) {
                when (ncxEvent) {
                    XmlPullParser.START_TAG -> when (p.name.substringAfter(':').lowercase()) {
                        "navpoint" -> pointStack += null to StringBuilder()
                        "content" -> if (pointStack.isNotEmpty()) {
                            val last = pointStack.removeAt(pointStack.lastIndex)
                            pointStack += p.getAttributeValue(null, "src") to last.second
                        }
                        "text" -> if (pointStack.isNotEmpty()) {
                            captureTextDepth = p.depth
                            pointStack.last().second.setLength(0)
                        }
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (captureTextDepth >= 0 && pointStack.isNotEmpty()) {
                        pointStack.last().second.append(p.text.orEmpty())
                    }
                    XmlPullParser.END_TAG -> when (p.name.substringAfter(':').lowercase()) {
                        "text" -> if (captureTextDepth == p.depth) captureTextDepth = -1
                        "navpoint" -> if (pointStack.isNotEmpty()) {
                            val (href, label) = pointStack.removeAt(pointStack.lastIndex)
                            addTarget(ncxPath, href, label.toString().replace(Regex("\\s+"), " ").trim(), pointStack.size + 1)
                        }
                    }
                }
                ncxEvent = p.next()
            }
        }
        return result.mapValues { (_, entries) -> entries.toList() }
    }

    /**
     * ZIP entry names are technically case-sensitive, but some mobile archive
     * tools rewrite their casing while preserving internal EPUB hrefs. Prefer
     * the exact OCF path; tolerate a case-only mismatch only when it is unique,
     * so ambiguous archives never resolve to an arbitrary resource.
     */
    private fun epubFile(files: Map<String, ByteArray>, path: String): ByteArray? {
        files[path]?.let { return it }
        return files.entries
            .asSequence()
            .filter { it.key.equals(path, ignoreCase = true) }
            .take(2)
            .toList()
            .singleOrNull()
            ?.value
    }

    private fun normalizeEpubPath(path: String): String =
        path.replace('\\', '/').trimStart('/').split('/').fold(mutableListOf<String>()) { parts, item ->
            when (item) {
                "", "." -> Unit
                ".." -> {
                    require(parts.isNotEmpty()) { "EPUB 资源路径越过压缩包根目录。" }
                    parts.removeAt(parts.lastIndex)
                }
                else -> parts += item
            }
            parts
        }.joinToString("/")

    // Decode URI escapes within each segment. Decoding the whole path would
    // turn an escaped %2F into a path separator and silently change its target.
    private fun decodeEpubUriPath(path: String): String =
        path.replace('\\', '/').split('/').joinToString("/") { Uri.decode(it) }

    private fun resolveEpubHref(opfPath: String, href: String): String {
        // EPUB hrefs are URI references, but real books commonly contain
        // unescaped spaces and non-ASCII names. Resolve relative to the OPF
        // directory while preserving escaped slashes inside individual names.
        val rawPath = href.trim().substringBefore('#').substringBefore('?')
        if (rawPath.isBlank()) return normalizeEpubPath(opfPath)
        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(rawPath)) return ""
        val decodedPath = decodeEpubUriPath(rawPath)
        val combined = if (decodedPath.startsWith('/')) {
            decodedPath
        } else {
            val base = opfPath.substringBeforeLast('/', "")
            if (base.isBlank()) decodedPath else "$base/$decodedPath"
        }
        return normalizeEpubPath(combined)
    }

    /**
     * Keep XHTML semantic blocks in the Markdown representation used by the
     * reflowable reader. Image alternatives are retained until binary resources
     * are supported by the reader's content renderer.
     */
    private fun epubXhtmlToMarkdown(
        context: Context, chapterPath: String, bytes: ByteArray, files: Map<String, ByteArray>,
        cssRules: List<EpubCssRule>, fontFaces: Map<String, String>,
        navigationFragmentTitles: Map<String, EpubNavigationTarget>
    ): String {
        // Navigation IDs are sometimes placed on a wrapper (for example
        // <section id="chapter"><h1>Chapter</h1>...</section>) rather than
        // on the heading itself. Do not synthesize a second heading for that
        // wrapper: the real semantic heading will be emitted as the parser
        // reaches its h1-h6 child.
        val idsContainingSemanticHeading = mutableSetOf<String>()
        runCatching {
            val scan = parser(bytes)
            val ancestors = mutableListOf<Pair<Int, String>>()
            var scanEvent = scan.eventType
            while (scanEvent != XmlPullParser.END_DOCUMENT) {
                when (scanEvent) {
                    XmlPullParser.START_TAG -> {
                        val tag = scan.name.substringAfter(':').lowercase()
                        if (tag in setOf("h1", "h2", "h3", "h4", "h5", "h6")) {
                            ancestors.forEach { (_, ancestorId) ->
                                idsContainingSemanticHeading += ancestorId
                            }
                        }
                        val id = scan.getAttributeValue(null, "id").orEmpty()
                            .ifBlank { if (tag == "a") scan.getAttributeValue(null, "name").orEmpty() else "" }
                        if (id.isNotBlank()) ancestors += scan.depth to id
                    }
                    XmlPullParser.END_TAG -> {
                        while (ancestors.isNotEmpty() && ancestors.last().first >= scan.depth) {
                            ancestors.removeAt(ancestors.lastIndex)
                        }
                    }
                }
                scanEvent = scan.next()
            }
        }
        val p = parser(bytes)
        val out = StringBuilder()
        val lists = mutableListOf<EpubListState>()
        var inPre = false
        var inTableCell = false
        var tableRowCount = 0
        var tableColumnCount = 0
        var pendingSpace = false
        var pictureSourceSet: String? = null
        var inlineSvgIndex = 0
        val styleStack = mutableListOf<Pair<String, String>>()
        val elementStack = mutableListOf<EpubCssElement>()

        fun blockBreak() {
            pendingSpace = false
            while (out.isNotEmpty() && out.last() == ' ') out.setLength(out.length - 1)
            if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                if (out.endsWith("\n")) out.append('\n') else out.append("\n\n")
            }
        }

        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = p.name.substringAfter(':').lowercase()
                    val classes = p.getAttributeValue(null, "class").orEmpty().split(Regex("\\s+")).filter(String::isNotBlank)
                    val elementId = p.getAttributeValue(null, "id").orEmpty().ifBlank {
                        // EPUB 2 books often target legacy named anchors rather
                        // than XHTML5 id attributes.
                        if (tag == "a") p.getAttributeValue(null, "name").orEmpty() else ""
                    }
                    val fragmentEntry = navigationFragmentTitles[elementId]
                    if (fragmentEntry != null && fragmentEntry.title.isNotBlank()) {
                        // Keep the original EPUB fragment as a zero-visual source anchor.
                        // The Markdown parser consumes this marker and binds the TOC item
                        // to the first real content block following the target element.
                        blockBreak()
                        out.append(epubTocMarker(fragmentEntry.level, fragmentEntry.title, fragmentEntry.sourceHref)).append('\n')
                    }
                    val declarations = resolveEpubCssDeclarations(
                        tag, elementId, classes, elementStack, cssRules, p.getAttributeValue(null, "style").orEmpty()
                    )
                    if (tag !in setOf("script", "style", "noscript", "head", "svg", "math")) {
                        elementStack += EpubCssElement(tag, elementId, classes.toSet())
                    }
                    val wrappers = buildString {
                        if (declarations["font-weight"]?.let { it.equals("bold", true) || (it.toIntOrNull() ?: 0) >= 600 } == true || tag in setOf("b", "strong")) append("**")
                        if (declarations["font-style"]?.equals("italic", true) == true || tag in setOf("i", "em", "cite")) append("*")
                        if (declarations["text-decoration"]?.contains("underline", true) == true || tag == "u") append("__")
                    }
                    val blockTags = setOf("p", "div", "section", "article", "blockquote", "figure", "figcaption", "pre", "ul", "ol", "li", "dl", "dt", "dd", "table", "tr", "td", "th", "h1", "h2", "h3", "h4", "h5", "h6")
                    // Normalize EPUB inline typography to the same reader-controlled
                    // style used by imported Markdown. Keep semantic emphasis only;
                    // source colors and font-family declarations must not leak into
                    // the shared reading surface.
                    val inlineWeight = declarations["font-weight"]?.let { it.equals("bold", true) || (it.toIntOrNull() ?: 0) >= 600 } == true
                    val inlineItalic = declarations["font-style"]?.equals("italic", true) == true
                    val inlineDecoration = declarations["text-decoration"]?.let {
                        when { it.contains("underline", true) -> "underline"; it.contains("line-through", true) -> "line-through"; else -> "-" }
                    } ?: "-"
                    val hasInlineStyle = tag !in blockTags && (inlineWeight || inlineItalic || inlineDecoration != "-")
                    val inlineMarker = if (hasInlineStyle) {
                        val weightValue = if (inlineWeight) "bold" else "-"
                        val italicValue = if (inlineItalic) "italic" else "-"
                        "[[READest_SPAN_START:-|-|$weightValue|$italicValue|$inlineDecoration]]"
                    } else ""
                    if (wrappers.isNotEmpty() || inlineMarker.isNotEmpty()) {
                        out.append(wrappers).append(inlineMarker)
                        val inlineCloseMarker = if (inlineMarker.isNotEmpty()) "[[READest_SPAN_END]]" else ""
                        styleStack += tag to (inlineCloseMarker + wrappers.reversed())
                    }
                    val backgroundSource = epubCssImageUrl(declarations["background-image"])
                    if (backgroundSource != null && tag in setOf("body", "div", "section", "article", "figure", "aside", "p")) {
                        val backgroundPath = resolveEpubHref(chapterPath, backgroundSource)
                        val backgroundBytes = epubFile(files, backgroundPath)
                        if (backgroundBytes != null) {
                            val raster = rasterizeEpubSvgIfNeeded(backgroundPath, backgroundBytes)
                            val rasterPath = if (backgroundPath.endsWith(".svg", true)) "$backgroundPath.png" else backgroundPath
                            if (raster != null && isSafeEpubImage(rasterPath, raster)) {
                                val cached = cacheEpubAsset(context, chapterPath, rasterPath, raster)
                                blockBreak()
                                out.append("[[READest_IMAGE:").append(cached.absolutePath).append("|]]")
                                blockBreak()
                            }
                        }
                    }
                    // Deliberately do not emit source CSS font-size, line-height,
                    // margins, alignment, text color, or embedded font markers.
                    // The reader applies one MD-based typography profile to all
                    // reflowable formats; structural heading/list/table semantics
                    // and inline bold/italic/decoration remain intact.
                    when (tag) {
                        "script", "style", "noscript", "head", "math" -> p.skipSubtree()
                        "svg" -> {
                            val svgBytes = readEpubInlineSvg(p)
                            if (svgBytes != null) {
                                val svgPath = "${chapterPath}#inline-${inlineSvgIndex++}.svg"
                                val pngBytes = rasterizeEpubSvgIfNeeded(svgPath, svgBytes)
                                if (pngBytes != null && isSafeEpubImage("$svgPath.png", pngBytes)) {
                                    val cached = cacheEpubAsset(context, chapterPath, "$svgPath.png", pngBytes)
                                    blockBreak()
                                    out.append("[[READest_IMAGE:").append(cached.absolutePath).append("|]]")
                                    blockBreak()
                                }
                            }
                        }
                        "p", "div", "section", "article", "blockquote", "figure",
                        "figcaption", "pre", "ul", "ol", "li", "dl", "dd" -> blockBreak()
                        "dt" -> { blockBreak(); out.append("**") }
                        "table" -> {
                            blockBreak()
                            tableRowCount = 0
                            tableColumnCount = 0
                            inTableCell = false
                        }
                        "tr" -> {
                            if (tableRowCount == 0) blockBreak()
                            out.append("| ")
                            tableColumnCount = 0
                            inTableCell = false
                        }
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            blockBreak()
                            out.append("#".repeat(tag.drop(1).toIntOrNull() ?: 1)).append(' ')
                        }
                        "br" -> blockBreak()
                        "hr" -> { blockBreak(); out.append("---"); blockBreak() }
                        "pre" -> inPre = true
                        "ul" -> lists += EpubListState(false, 1, p.getAttributeValue(null, "type")?.let {
                            when (it.lowercase()) { "circle" -> "circle"; "square" -> "square"; else -> "disc" }
                        })
                        "ol" -> lists += EpubListState(true, p.getAttributeValue(null, "start")?.toIntOrNull() ?: 1,
                            p.getAttributeValue(null, "type")?.let {
                                when (it) { "A" -> "upper-alpha"; "a" -> "lower-alpha"; "I" -> "upper-roman"; "i" -> "lower-roman"; else -> "decimal" }
                            })
                        "li" -> {
                            blockBreak()
                            val current = lists.lastOrNull()
                            val explicitValue = p.getAttributeValue(null, "value")?.toIntOrNull()
                            if (current != null && explicitValue != null) current.nextValue = explicitValue
                            val marker = declarations["list-style-type"]?.lowercase() ?: current?.style
                            if (current?.ordered == true) {
                                val number = current.nextValue
                                val label = when (marker) {
                                    "upper-alpha" -> alphaListLabel(number).uppercase()
                                    "lower-alpha" -> alphaListLabel(number)
                                    "upper-roman" -> romanListLabel(number).uppercase()
                                    "lower-roman" -> romanListLabel(number)
                                    "none" -> ""
                                    else -> "$number."
                                }
                                if (label.isNotEmpty()) out.append(label).append(' ')
                                current.nextValue = number + 1
                            } else {
                                val bullet = when (marker) {
                                    "circle" -> "◦"
                                    "square" -> "▪"
                                    "none" -> ""
                                    else -> "•"
                                }
                                if (bullet.isNotEmpty()) out.append(bullet).append(' ')
                            }
                        }
                        "td", "th" -> {
                            if (tableColumnCount > 0) out.append(" | ")
                            tableColumnCount++
                            inTableCell = true
                        }
                        "source" -> {
                            val candidate = p.getAttributeValue(null, "srcset")
                            if (!candidate.isNullOrBlank() && p.getAttributeValue(null, "type")?.startsWith("image/") != false) {
                                pictureSourceSet = pictureSourceSet ?: candidate
                            }
                        }
                        "img" -> {
                            val source = chooseEpubSrcSet(
                                pictureSourceSet,
                                context.resources.displayMetrics.density
                            ) ?: chooseEpubSrcSet(
                                p.getAttributeValue(null, "srcset"),
                                context.resources.displayMetrics.density
                            ) ?: p.getAttributeValue(null, "src")
                                ?: p.getAttributeValue("http://www.w3.org/1999/xlink", "href")
                            pictureSourceSet = null
                            val alt = p.getAttributeValue(null, "alt")
                                ?: p.getAttributeValue(null, "aria-label").orEmpty()
                            if (!source.isNullOrBlank()) {
                                val assetPath = resolveEpubHref(chapterPath, source)
                                val asset = epubFile(files, assetPath)
                                val raster = asset?.let { rasterizeEpubSvgIfNeeded(assetPath, it) }
                                val rasterPath = if (assetPath.endsWith(".svg", true)) "$assetPath.png" else assetPath
                                if (raster != null && isSafeEpubImage(rasterPath, raster)) {
                                    val cached = cacheEpubAsset(context, chapterPath, rasterPath, raster)
                                    blockBreak()
                                    out.append("[[READest_IMAGE:").append(cached.absolutePath)
                                        .append("|").append(alt.replace("|", " ").replace("\n", " ").trim())
                                        .append("]]")
                                    blockBreak()
                                } else if (alt.isNotBlank()) {
                                    blockBreak()
                                    out.append("[图片：").append(alt.trim()).append(']')
                                    blockBreak()
                                }
                            }
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val raw = p.text.orEmpty().replace('\u00A0', ' ')
                    if (inPre) out.append(raw)
                    else {
                        val value = raw.replace(Regex("\\s+"), " ")
                        if (value.isNotBlank()) {
                            if (pendingSpace && out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
                            out.append(value)
                            pendingSpace = true
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = p.name.substringAfter(':').lowercase()
                    while (styleStack.lastOrNull()?.first == tag) out.append(styleStack.removeAt(styleStack.lastIndex).second.reversed())
                    val ancestorIndex = elementStack.indexOfLast { it.tag == tag }
                    if (ancestorIndex >= 0) elementStack.removeAt(ancestorIndex)
                    if (tag == "picture") pictureSourceSet = null
                    when (tag) {
                        "p", "div", "section", "article", "blockquote", "figure",
                        "figcaption", "li", "dl", "dt", "dd", "table", "h1", "h2", "h3", "h4", "h5", "h6" -> blockBreak()
                        "tr" -> {
                            out.append(" |")
                            out.append('\n')
                            if (tableRowCount == 0 && tableColumnCount > 0) {
                                out.append("| ")
                                repeat(tableColumnCount) { if (it > 0) out.append(" | "); out.append("---") }
                                out.append(" |\n")
                            }
                            tableRowCount++
                            inTableCell = false
                        }
                        "pre" -> { inPre = false; blockBreak() }
                        "ul", "ol" -> { if (lists.isNotEmpty()) lists.removeAt(lists.lastIndex); blockBreak() }
                        "dt" -> out.append("**")
                        "dd" -> { if (out.isNotEmpty()) out.append("  ") }
                        "td", "th" -> inTableCell = false
                    }
                }
            }
            event = p.next()
        }
        return out.toString().replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n").trim()
    }




    private fun alphaListLabel(value: Int): String {
        var n = value.coerceAtLeast(1)
        val result = StringBuilder()
        while (n > 0) {
            n--
            result.append(('a'.code + n % 26).toChar())
            n /= 26
        }
        return result.reverse().toString()
    }

    private fun romanListLabel(value: Int): String {
        var remaining = value.coerceIn(1, 3999)
        val numerals = listOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
        )
        return buildString {
            numerals.forEach { (amount, symbol) ->
                while (remaining >= amount) {
                    append(symbol)
                    remaining -= amount
                }
            }
        }
    }

    private fun epubFontScale(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        val raw = value.trim().lowercase()
        val scale = when {
            raw.endsWith("px") -> raw.removeSuffix("px").toFloatOrNull()?.div(16f)
            raw.endsWith("pt") -> raw.removeSuffix("pt").toFloatOrNull()?.div(12f)
            raw.endsWith("rem") -> raw.removeSuffix("rem").toFloatOrNull()
            raw.endsWith("em") -> raw.removeSuffix("em").toFloatOrNull()
            raw.endsWith("%") -> raw.removeSuffix("%").toFloatOrNull()?.div(100f)
            raw == "xx-small" -> .65f
            raw == "x-small" -> .75f
            raw == "small" -> .85f
            raw == "medium" -> 1f
            raw == "large" -> 1.15f
            raw == "x-large" -> 1.3f
            raw == "xx-large" -> 1.5f
            else -> raw.toFloatOrNull()
        }
        return scale?.takeIf { it in .55f..2.2f }
    }

    private fun isSafeEpubCssColor(value: String): Boolean {
        val color = value.trim().lowercase()
        return color.matches(Regex("^#[0-9a-f]{3,8}$")) ||
            color in setOf("black", "white", "red", "green", "blue", "gray", "grey", "yellow", "orange", "purple", "navy", "teal", "maroon", "silver", "lime", "aqua", "fuchsia", "olive")
    }

    private fun epubGenericFontFamily(value: String?): String? {
        val first = value?.substringBefore(',')?.trim()?.trim('"', '\'')?.lowercase() ?: return null
        return when (first) {
            "serif", "georgia", "times", "times new roman", "noto serif" -> "serif"
            "monospace", "monaco", "consolas", "courier", "courier new" -> "monospace"
            "cursive" -> "cursive"
            "sans-serif", "arial", "helvetica", "roboto", "noto sans" -> "sans-serif"
            else -> null
        }
    }

    private fun epubLineHeightScale(value: String?): Float? {
        val raw = value?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "normal" } ?: return null
        val scale = when {
            raw.endsWith("%") -> raw.dropLast(1).toFloatOrNull()?.div(100f)
            raw.endsWith("px") -> raw.dropLast(2).toFloatOrNull()?.div(16f)
            raw.endsWith("pt") -> raw.dropLast(2).toFloatOrNull()?.times(1.3333f)?.div(16f)
            raw.endsWith("em") -> raw.dropLast(2).toFloatOrNull()
            else -> raw.toFloatOrNull()
        }
        return scale?.takeIf { it in .85f..3f }
    }

    private fun epubCssSpacingDp(value: String?): Float? {
        val raw = value?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        val amount = when {
            raw.endsWith("px") -> raw.dropLast(2).toFloatOrNull()?.times(.75f)
            raw.endsWith("pt") -> raw.dropLast(2).toFloatOrNull()?.times(1.3333f)
            raw.endsWith("rem") -> raw.dropLast(3).toFloatOrNull()?.times(16f)
            raw.endsWith("em") -> raw.dropLast(2).toFloatOrNull()?.times(16f)
            raw == "0" -> 0f
            else -> raw.toFloatOrNull()
        }
        return amount?.takeIf { it in 0f..80f }
    }

    private fun parseEpubCssDeclarations(source: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        source.split(';').forEach { declaration ->
            val key = declaration.substringBefore(':', "").trim().lowercase()
            val rawValue = declaration.substringAfter(':', "").trim()
            // Resource paths in url() are case-sensitive on EPUB ZIP entries.
            val value = if (key == "background-image") rawValue else rawValue.lowercase()
            if (key.isBlank() || value.isBlank()) return@forEach
            val previous = result[key]
            // A later normal declaration must not erase an earlier !important value.
            if (previous?.endsWith("!important") == true && !value.endsWith("!important")) return@forEach
            result[key] = value
        }
        return result
    }

    private data class EpubListState(val ordered: Boolean, var nextValue: Int, val style: String?)

private data class EpubCssElement(
        val tag: String,
        val id: String,
        val classes: Set<String>
    )

    private fun epubSimpleSelectorSpecificity(selector: String): Int? {
        val match = Regex("^([a-zA-Z][a-zA-Z0-9_-]*|\\*)?((?:#[a-zA-Z0-9_-]+|\\.[a-zA-Z0-9_-]+)*)$")
            .matchEntire(selector) ?: return null
        val suffix = match.groupValues[2]
        val ids = Regex("#[a-zA-Z0-9_-]+").findAll(suffix).count()
        val classes = Regex("\\.([a-zA-Z0-9_-]+)").findAll(suffix).count()
        val type = if (match.groupValues[1].isNotBlank() && match.groupValues[1] != "*") 1 else 0
        return ids * 10000 + classes * 100 + type
    }

    private fun epubSelectorParts(selector: String): List<String>? {
        val parts = selector.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        if (parts.isEmpty() || parts.any { it.any { ch -> ch in ">+~[]:" } || epubSimpleSelectorSpecificity(it) == null }) return null
        return parts
    }

    private fun epubSelectorSpecificity(selector: String): Int? {
        val parts = epubSelectorParts(selector) ?: return null
        return parts.sumOf { epubSimpleSelectorSpecificity(it) ?: return null }
    }

    private fun epubSimpleSelectorMatches(
        selector: String,
        tag: String,
        id: String,
        classes: Set<String>
    ): Boolean {
        val match = Regex("^([a-zA-Z][a-zA-Z0-9_-]*|\\*)?((?:#[a-zA-Z0-9_-]+|\\.[a-zA-Z0-9_-]+)*)$")
            .matchEntire(selector) ?: return false
        val requiredTag = match.groupValues[1]
        if (requiredTag.isNotBlank() && requiredTag != "*" && !requiredTag.equals(tag, true)) return false
        val suffix = match.groupValues[2]
        val requiredId = Regex("#([a-zA-Z0-9_-]+)").find(suffix)?.groupValues?.get(1)
        if (requiredId != null && requiredId != id) return false
        return Regex("\\.([a-zA-Z0-9_-]+)").findAll(suffix).all { it.groupValues[1] in classes }
    }

    private fun epubSelectorMatches(
        selector: String,
        tag: String,
        id: String,
        classes: Set<String>,
        ancestors: List<EpubCssElement>
    ): Boolean {
        val parts = epubSelectorParts(selector) ?: return false
        if (!epubSimpleSelectorMatches(parts.last(), tag, id, classes)) return false
        var ancestorIndex = ancestors.lastIndex
        for (partIndex in parts.lastIndex - 1 downTo 0) {
            var found = -1
            while (ancestorIndex >= 0) {
                val candidate = ancestors[ancestorIndex]
                if (epubSimpleSelectorMatches(partIndex.let { parts[it] }, candidate.tag, candidate.id, candidate.classes)) {
                    found = ancestorIndex
                    break
                }
                ancestorIndex--
            }
            if (found < 0) return false
            ancestorIndex = found - 1
        }
        return true
    }

    private data class EpubCssRule(
        val selector: String,
        val declarations: Map<String, String>
    )

    private fun resolveEpubCssDeclarations(
        tag: String,
        id: String,
        classes: List<String>,
        ancestors: List<EpubCssElement>,
        cssRules: List<EpubCssRule>,
        inlineStyle: String
    ): Map<String, String> {
        data class Candidate(val value: String, val important: Boolean, val specificity: Int, val order: Int)
        val classSet = classes.toSet()
        val candidates = linkedMapOf<String, MutableList<Candidate>>()
        cssRules.forEachIndexed { order, rule ->
            val selector = rule.selector
            if (epubSelectorMatches(selector, tag, id, classSet, ancestors)) {
                val specificity = epubSelectorSpecificity(selector) ?: 0
                rule.declarations.forEach { (property, rawValue) ->
                    val important = rawValue.endsWith("!important")
                    val value = rawValue.removeSuffix("!important").trim()
                    candidates.getOrPut(property) { mutableListOf() }
                        .add(Candidate(value, important, specificity, order))
                }
            }
        }
        // Inline declarations have the highest normal specificity; !important
        // still participates in the same priority ordering as stylesheet rules.
        val inlineOrder = cssRules.size + 1
        parseEpubCssDeclarations(inlineStyle).forEach { (property, rawValue) ->
            val important = rawValue.endsWith("!important")
            val value = rawValue.removeSuffix("!important").trim()
            candidates.getOrPut(property) { mutableListOf() }
                .add(Candidate(value, important, 100000, inlineOrder))
        }
        return candidates.mapNotNull { (property, values) ->
            values.maxWithOrNull(
                compareBy<Candidate> { it.important }
                    .thenBy { it.specificity }
                    .thenBy { it.order }
            )?.let { property to it.value }
        }.toMap()
    }

    private fun readEpubCssRules(
        chapterPath: String,
        xhtml: ByteArray,
        files: Map<String, ByteArray>
    ): List<EpubCssRule> {
        val html = xhtml.toString(Charsets.UTF_8)
        val cssSources = mutableListOf<String>()
        // Walk style and link elements together so stylesheet order follows
        // their actual order in the XHTML document.
        Regex("(?is)<style\\b[^>]*>(.*?)</style>|<link\\b([^>]+)>").findAll(html).forEach { match ->
            val inlineCss = match.groupValues[1]
            if (inlineCss.isNotEmpty()) {
                cssSources += inlineCss
            } else {
                val attributes = match.groupValues[2]
                val rel = Regex("(?i)rel\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]").find(attributes)?.groupValues?.get(1).orEmpty()
                val href = Regex("(?i)href\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]").find(attributes)?.groupValues?.get(1)
                if (rel.split(Regex("\\s+")).any { it.equals("stylesheet", true) } && !href.isNullOrBlank()) {
                    val cssPath = resolveEpubHref(chapterPath, href)
                    epubFile(files, cssPath)?.let { cssSources += it.toString(Charsets.UTF_8) }
                }
            }
        }
        val rules = mutableListOf<EpubCssRule>()
        val supportedProperties = setOf(
            "font-weight", "font-style", "text-decoration", "text-align", "font-size",
            "line-height", "margin-top", "margin-bottom", "color", "font-family", "list-style-type", "background-image"
        )
        cssSources.forEach { css ->
            val withoutComments = css.replace(Regex("(?s)/\\*.*?\\*/"), "")
            Regex("(?s)([^{}]+)\\{([^{}]*)}").findAll(withoutComments).forEach { match ->
                val declarations = parseEpubCssDeclarations(match.groupValues[2]).filterKeys { it in supportedProperties }
                if (declarations.isNotEmpty()) {
                    match.groupValues[1].split(',').forEach { rawSelector ->
                        val selector = rawSelector.trim()
                        if (epubSelectorSpecificity(selector) != null) {
                            // Keep every selector occurrence in source order. Merging
                            // repeated selectors into a map loses the position of later
                            // rules and can produce an incorrect cascade.
                            rules += EpubCssRule(selector, declarations)
                        }
                    }
                }
            }
        }
        return rules
    }

    /**
     * Decode a WOFF 1.0 container into a standards-compliant SFNT font.
     * All offsets and expanded lengths are bounded before allocation.
     */
    private fun decodeWoff1Font(source: ByteArray): Pair<ByteArray, String>? {
        if (source.size < 44 || source[0] != 0x77.toByte() || source[1] != 0x4f.toByte() ||
            source[2] != 0x46.toByte() || source[3] != 0x46.toByte()) return null
        fun u16(offset: Int): Int {
            if (offset < 0 || offset + 2 > source.size) return -1
            return ((source[offset].toInt() and 0xff) shl 8) or (source[offset + 1].toInt() and 0xff)
        }
        fun u32(offset: Int): Long {
            if (offset < 0 || offset + 4 > source.size) return -1
            return ((source[offset].toLong() and 0xff) shl 24) or
                ((source[offset + 1].toLong() and 0xff) shl 16) or
                ((source[offset + 2].toLong() and 0xff) shl 8) or
                (source[offset + 3].toLong() and 0xff)
        }
        val declaredLength = u32(8)
        val tableCount = u16(12)
        val declaredSfntSize = u32(16)
        if (declaredLength != source.size.toLong() || tableCount !in 1..256 || u16(14) != 0 ||
            declaredSfntSize !in 12L..(24L * 1024L * 1024L)) return null
        val directoryEnd = 44L + tableCount.toLong() * 20L
        if (directoryEnd > source.size.toLong()) return null
        data class WoffTable(val tag: ByteArray, val checksum: Long, val offset: Int, val compressed: Int, val original: Int)
        val tables = ArrayList<WoffTable>(tableCount)
        var calculatedSize = 12L + tableCount.toLong() * 16L
        for (index in 0 until tableCount) {
            val entry = 44 + index * 20
            val tag = source.copyOfRange(entry, entry + 4)
            val offset = u32(entry + 4)
            val compressed = u32(entry + 8)
            val original = u32(entry + 12)
            val checksum = u32(entry + 16)
            if (offset < directoryEnd || compressed <= 0 || original <= 0 ||
                compressed > 8L * 1024L * 1024L || original > 8L * 1024L * 1024L ||
                offset + compressed > source.size.toLong() || compressed > original) return null
            calculatedSize += (original + 3L) and -4L
            if (calculatedSize > 24L * 1024L * 1024L) return null
            tables += WoffTable(tag, checksum, offset.toInt(), compressed.toInt(), original.toInt())
        }
        if (calculatedSize != declaredSfntSize) return null
        val flavor = u32(4)
        val output = java.nio.ByteBuffer.allocate(calculatedSize.toInt()).order(java.nio.ByteOrder.BIG_ENDIAN)
        output.putInt(flavor.toInt())
        output.putShort(tableCount.toShort())
        var power = 1
        var selector = 0
        while (power * 2 <= tableCount) { power *= 2; selector++ }
        val searchRange = power * 16
        output.putShort(searchRange.toShort())
        output.putShort(selector.toShort())
        output.putShort((tableCount * 16 - searchRange).toShort())
        val dataStart = 12 + tableCount * 16
        var dataOffset = dataStart
        val decodedTables = ArrayList<ByteArray>(tableCount)
        for (table in tables) {
            val packed = source.copyOfRange(table.offset, table.offset + table.compressed)
            val decoded = if (table.compressed == table.original) packed else runCatching {
                java.util.zip.InflaterInputStream(ByteArrayInputStream(packed)).use { input ->
                    val out = ByteArrayOutputStream(table.original)
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (out.size() + count > table.original) throw IllegalArgumentException("WOFF table exceeds declared size")
                        out.write(buffer, 0, count)
                    }
                    out.toByteArray()
                }
            }.getOrNull() ?: return null
            if (decoded.size != table.original) return null
            output.put(table.tag)
            output.putInt(table.checksum.toInt())
            output.putInt(dataOffset)
            output.putInt(table.original)
            decodedTables += decoded
            dataOffset += (decoded.size + 3) and -4
        }
        decodedTables.forEach { table ->
            output.put(table)
            repeat((4 - table.size % 4) % 4) { output.put(0) }
        }
        val extension = if (flavor == 0x4f54544fL) "otf" else "ttf"
        return output.array() to extension
    }

    /**
     * Resolve embedded EPUB fonts. WOFF 1.0 is expanded to SFNT locally;
     * WOFF2 remains unsupported until a compatible decoder is bundled.
     */
    private fun readEpubFontFaces(
        context: Context, chapterPath: String, xhtml: ByteArray, files: Map<String, ByteArray>,
        packagePath: String
    ): Map<String, String> {
        val cssSources = mutableListOf<Pair<String, String>>()
        val html = xhtml.toString(Charsets.UTF_8)
        Regex("(?is)<style[^>]*>(.*?)</style>").findAll(html).forEach { cssSources += chapterPath to it.groupValues[1] }
        Regex("(?is)<link\\b([^>]+)>").findAll(html).forEach { match ->
            val attrs = match.groupValues[1]
            val rel = Regex("(?i)rel\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]").find(attrs)?.groupValues?.get(1).orEmpty()
            val href = Regex("(?i)href\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]").find(attrs)?.groupValues?.get(1)
            if (rel.split(Regex("\\s+")).any { it.equals("stylesheet", true) } && !href.isNullOrBlank()) {
                val cssPath = resolveEpubHref(chapterPath, href)
                epubFile(files, cssPath)?.let { css -> cssSources += cssPath to css.toString(Charsets.UTF_8) }
            }
        }
        val result = linkedMapOf<String, String>()
        var totalBytes = 0L
        cssSources.forEach { (cssPath, source) ->
            val clean = source.replace(Regex("(?s)/\\*.*?\\*/"), "")
            Regex("(?is)@font-face\\s*\\{([^{}]*)\\}").findAll(clean).forEach faceLoop@{ face ->
                val body = face.groupValues[1]
                val family = Regex("(?i)font-family\\s*:\\s*(['\\\"]?)([^;'\\\"]+)\\1")
                    .find(body)?.groupValues?.get(2)?.trim()?.removeSurrounding("\"")?.removeSurrounding("'") ?: return@faceLoop
                val urls = Regex("(?i)url\\(\\s*['\\\"]?([^)'\"\\s]+)").findAll(body)
                    .map { it.groupValues[1] }.toList()
                val assetPath = urls.asSequence()
                    .filterNot { url -> url.startsWith("data:", true) || url.startsWith("http:", true) ||
                        url.startsWith("https:", true) || url.startsWith("file:", true) || url.startsWith("//") }
                    .map { resolveEpubHref(cssPath, it) }
                    .firstOrNull { candidate ->
                        candidate.substringAfterLast('.', "").lowercase() in setOf("ttf", "otf", "ttc", "woff")
                    } ?: return@faceLoop
                val sourceBytes = epubFile(files, assetPath) ?: return@faceLoop
                if (sourceBytes.size !in 1..(8 * 1024 * 1024)) return@faceLoop
                totalBytes += sourceBytes.size
                if (totalBytes > 24L * 1024L * 1024L) return@faceLoop
                val decoded = if (assetPath.endsWith(".woff", true)) {
                    decodeWoff1Font(sourceBytes) ?: return@faceLoop
                } else {
                    sourceBytes to assetPath.substringAfterLast('.', "ttf").lowercase()
                }
                val fontBytes = deobfuscateEpubFont(assetPath, decoded.first, packagePath, files)
                    ?: return@faceLoop
                val cachePath = assetPath.substringBeforeLast('.', assetPath) + "." + decoded.second
                result[family.lowercase()] = cacheEpubFontAsset(context, cachePath, fontBytes).absolutePath
            }
        }
        return result
    }

    /**
     * Decode the two standard EPUB font-obfuscation schemes. Unknown encryption
     * algorithms are rejected rather than writing encrypted bytes as a font.
     */
    private fun deobfuscateEpubFont(
        assetPath: String,
        source: ByteArray,
        packagePath: String,
        files: Map<String, ByteArray>
    ): ByteArray? {
        val encryptionBytes = epubFile(files, "META-INF/encryption.xml") ?: return source

        val opfBytes = epubFile(files, packagePath) ?: return null
        val opfParser = parser(opfBytes)
        var uniqueIdRef: String? = null
        var identifier: String? = null
        var captureIdentifier = false
        var event = opfParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (opfParser.name.substringAfter(':') == "package") {
                        uniqueIdRef = opfParser.getAttributeValue(null, "unique-identifier")
                    } else if (opfParser.name.substringAfter(':') == "identifier" &&
                        opfParser.getAttributeValue(null, "id") == uniqueIdRef
                    ) {
                        captureIdentifier = true
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (captureIdentifier) {
                    identifier = (identifier.orEmpty() + opfParser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> if (opfParser.name.substringAfter(':') == "identifier") {
                    captureIdentifier = false
                }
            }
            event = opfParser.next()
        }
        val rawIdentifier = identifier?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        val encryptionParser = parser(encryptionBytes)
        var algorithm: String? = null
        var encryptedPath: String? = null
        event = encryptionParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (encryptionParser.name.substringAfter(':')) {
                    "EncryptionMethod" -> algorithm = encryptionParser.getAttributeValue(null, "Algorithm")
                    "CipherReference" -> {
                        val href = encryptionParser.getAttributeValue(null, "URI")
                        if (!href.isNullOrBlank()) {
                            encryptedPath = normalizeEpubPath(resolveEpubHref("META-INF/encryption.xml", href))
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (encryptionParser.name.substringAfter(':') == "EncryptedData") {
                    if (encryptedPath == assetPath) break
                    algorithm = null
                    encryptedPath = null
                }
            }
            event = encryptionParser.next()
        }
        if (encryptedPath != assetPath) return source

        val key = when (algorithm) {
            "http://www.idpf.org/2008/embedding" -> {
                val normalized = rawIdentifier.filterNot(Char::isWhitespace)
                java.security.MessageDigest.getInstance("SHA-1")
                    .digest(normalized.toByteArray(Charsets.UTF_8))
            }
            "http://ns.adobe.com/pdf/enc#RC" -> {
                val uuid = rawIdentifier.substringAfterLast(':')
                    .replace("urn:uuid:", "", true)
                    .replace("-", "")
                    .replace("{", "").replace("}", "")
                if (uuid.length != 32 || !uuid.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
                ByteArray(16) { index -> uuid.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
            }
            else -> return null
        }
        val result = source.copyOf()
        val prefixLength = when (algorithm) {
            "http://www.idpf.org/2008/embedding" -> minOf(1040, result.size)
            else -> minOf(1024, result.size)
        }
        for (index in 0 until prefixLength) {
            result[index] = (result[index].toInt() xor key[index % key.size].toInt()).toByte()
        }
        return result
    }

    private fun epubEmbeddedFontPath(cssFamily: String?, fontFaces: Map<String, String>): String? {
        val family = cssFamily?.substringBefore(',')?.trim()?.removeSurrounding("\"")?.removeSurrounding("'")?.lowercase()
            ?: return null
        return fontFaces[family]
    }

    private fun cacheEpubFontAsset(context: Context, assetPath: String, bytes: ByteArray): java.io.File {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .take(12).joinToString("") { "%02x".format(it) }
        val extension = assetPath.substringAfterLast('.', "ttf").lowercase()
        val directory = java.io.File(context.cacheDir, "readest_epub_fonts").apply { mkdirs() }
        val target = java.io.File(directory, "$digest.$extension")
        if (!target.exists() || target.length() != bytes.size.toLong()) target.writeBytes(bytes)
        return target
    }

    private fun epubCssImageUrl(value: String?): String? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (raw.equals("none", true)) return null
        val match = Regex("""(?is)^url\(\s*(['"]?)(.*?)\1\s*\)$""").matchEntire(raw) ?: return null
        val url = match.groupValues[2].trim()
        if (url.isBlank() || url.startsWith("#") || url.startsWith("data:", true) ||
            url.startsWith("http:", true) || url.startsWith("https:", true) ||
            url.startsWith("file:", true) || url.startsWith("//")) return null
        return url.substringBefore('#').substringBefore('?').takeIf { it.isNotBlank() }
    }

    private fun chooseEpubSrcSet(srcset: String?, density: Float): String? {
        if (srcset.isNullOrBlank()) return null
        data class Candidate(val url: String, val value: Float, val width: Boolean)
        val candidates = srcset.split(',').mapNotNull { item ->
            val parts = item.trim().split(Regex("\\s+"), limit = 2)
            val url = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (url.startsWith("data:", true) || url.startsWith("http:", true) ||
                url.startsWith("https:", true) || url.startsWith("file:", true)) return@mapNotNull null
            val descriptor = parts.getOrNull(1)?.trim().orEmpty()
            when {
                descriptor.endsWith("x", true) -> descriptor.dropLast(1).toFloatOrNull()
                    ?.takeIf { it > 0f }?.let { Candidate(url, it, false) }
                descriptor.endsWith("w", true) -> descriptor.dropLast(1).toFloatOrNull()
                    ?.takeIf { it > 0f }?.let { Candidate(url, it, true) }
                descriptor.isBlank() -> Candidate(url, 1f, false)
                else -> null
            }
        }
        if (candidates.isEmpty()) return null
        val densityCandidates = candidates.filterNot { it.width }
        if (densityCandidates.isNotEmpty()) {
            return densityCandidates.filter { it.value >= density }
                .minByOrNull { it.value }?.url
                ?: densityCandidates.maxByOrNull { it.value }?.url
        }
        val widthCandidates = candidates.filter { it.width }
        val targetWidth = 420f * density
        return widthCandidates.filter { it.value >= targetWidth }
            .minByOrNull { it.value }?.url
            ?: widthCandidates.maxByOrNull { it.value }?.url
    }

    /**
     * Serialize the current inline SVG element and consume its complete subtree.
     * Namespace declarations and attributes are retained for gradients and symbols.
     */
    private fun readEpubInlineSvg(parser: XmlPullParser): ByteArray? {
        if (parser.eventType != XmlPullParser.START_TAG) return null
        return runCatching {
            val writer = java.io.StringWriter()
            val serializer: XmlSerializer = android.util.Xml.newSerializer()
            serializer.setOutput(writer)
            var depth = 0
            var finished = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && !finished) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        depth++
                        val namespaceStart = parser.getNamespaceCount(parser.depth - 1)
                        val namespaceEnd = parser.getNamespaceCount(parser.depth)
                        for (index in namespaceStart until namespaceEnd) {
                            serializer.setPrefix(parser.getNamespacePrefix(index).orEmpty(), parser.getNamespaceUri(index))
                        }
                        serializer.startTag(parser.namespace, parser.name)
                        for (index in 0 until parser.attributeCount) {
                            serializer.attribute(
                                parser.getAttributeNamespace(index),
                                parser.getAttributeName(index),
                                parser.getAttributeValue(index)
                            )
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        serializer.endTag(parser.namespace, parser.name)
                        depth--
                        if (depth == 0) finished = true
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> serializer.text(parser.text.orEmpty())
                }
                event = parser.next()
            }
            serializer.endDocument()
            writer.toString().toByteArray(Charsets.UTF_8).takeIf { it.size in 1..(2 * 1024 * 1024) }
        }.getOrNull()
    }

    /**
     * Rasterize packaged SVG artwork locally. SVG scripts, foreignObject, external
     * links and external CSS URLs are rejected before AndroidSVG sees the document.
     * The reader receives an ordinary cached PNG, so no WebView or remote fetch is used.
     */
    private fun rasterizeEpubSvgIfNeeded(path: String, bytes: ByteArray): ByteArray? {
        if (!path.endsWith(".svg", true)) return bytes
        if (bytes.size !in 1..(2 * 1024 * 1024)) return null
        val source = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return null
        if (Regex("(?is)<!DOCTYPE|<!ENTITY|<\\s*foreignObject\\b").containsMatchIn(source)) return null
        val sanitized = source
            .replace(Regex("(?is)<\\s*script\\b[^>]*>.*?<\\s*/\\s*script\\s*>"), "")
            .replace(Regex("(?is)\\s+on[a-z0-9_-]+\\s*=\\s*(['\"]).*?\\1"), "")
            .replace(Regex("(?is)\\s+(?:href|xlink:href)\\s*=\\s*(['\"])(?!#|data:image/).*?\\1"), "")
        if (Regex("(?is)@import|url\\(\\s*(['\"]?)(?:https?:|file:|//|data:).*?\\)").containsMatchIn(sanitized)) return null
        return runCatching {
            val picture = SVG.getFromString(sanitized).renderToPicture()
            val width = picture.width.coerceIn(1, 2048)
            val height = picture.height.coerceIn(1, 2048)
            require(width.toLong() * height <= 4_194_304L)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawPicture(picture)
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
            output.toByteArray().takeIf { it.size in 1..(12 * 1024 * 1024) }
        }.getOrNull()
    }

    private fun isSafeEpubImage(path: String, bytes: ByteArray): Boolean {
        val extension = path.substringAfterLast('.', "").lowercase()
        if (extension !in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")) return false
        return bytes.size in 1..(12 * 1024 * 1024)
    }

    private fun cacheEpubAsset(context: Context, chapterPath: String, assetPath: String, bytes: ByteArray): java.io.File {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest((chapterPath + "|" + assetPath).toByteArray(Charsets.UTF_8))
            .take(12).joinToString("") { "%02x".format(it) }
        val extension = assetPath.substringAfterLast('.', "img").lowercase()
        val directory = java.io.File(context.cacheDir, "readest_epub_assets").apply { mkdirs() }
        val target = java.io.File(directory, "$digest.$extension")
        if (!target.exists() || target.length() != bytes.size.toLong()) target.writeBytes(bytes)
        return target
    }

    private fun XmlPullParser.skipSubtree() {
        if (eventType != XmlPullParser.START_TAG) return
        var depth = 1
        while (depth > 0) {
            when (next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }
}
