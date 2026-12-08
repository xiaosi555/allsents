package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import android.text.Html
import android.os.Build
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.zip.ZipInputStream

/**
 * Small on-device import adapters for formats that can be converted to a
 * text-flow document without a third-party engine. PDF is intentionally not
 * accepted here: PdfRenderer draws pages but does not extract selectable text.
 */
internal object ReadestImportParser {
    private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024

    fun read(context: Context, uri: Uri, extension: String): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("无法打开文件，请重新选择。")
        val text = when (extension.lowercase()) {
            "txt", "md", "markdown" -> decodeText(bytes)
            "html", "htm" -> htmlToText(decodeText(bytes))
            "rtf" -> rtfToText(decodeText(bytes))
            "docx" -> docxToText(unzip(bytes))
            "epub" -> epubToText(unzip(bytes))
            "pdf" -> error("PDF 文件目前尚未接入文本提取与分页引擎，暂不能导入阅读。")
            "mobi", "azw", "azw3", "fb2", "fbz", "cbz", "zip" ->
                error("该格式尚未接入对应解析器，暂不能导入阅读。")
            else -> error("暂不支持 .$extension 格式。")
        }.replace("\r\n", "\n").replace('\r', '\n').trim()
        require(text.isNotBlank()) { "未能从文件中提取正文，请检查文件是否损坏或是否为受保护文档。" }
        return text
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

    private fun htmlToText(source: String): String {
        val cleaned = source
            .replace(Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>"), "")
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
        var depth = 0
        var skipDestination = false
        var i = 0
        while (i < source.length) {
            when (val ch = source[i]) {
                '{' -> { depth++; i++ }
                '}' -> { depth = (depth - 1).coerceAtLeast(0); if (depth == 0) skipDestination = false; i++ }
                '\\' -> {
                    if (i + 1 >= source.length) break
                    val next = source[i + 1]
                    if (next == '\\' || next == '{' || next == '}') {
                        if (!skipDestination) out.append(next)
                        i += 2
                    } else if (next == '\'') {
                        if (i + 3 < source.length) {
                            val hex = source.substring(i + 2, i + 4).toIntOrNull(16)
                            if (!skipDestination && hex != null) out.append(hex.toChar())
                            i += 4
                        } else i += 2
                    } else {
                        val start = i + 1
                        var end = start
                        while (end < source.length && source[end].isLetter()) end++
                        val word = source.substring(start, end)
                        var numberEnd = end
                        if (numberEnd < source.length && source[numberEnd] == '-') numberEnd++
                        while (numberEnd < source.length && source[numberEnd].isDigit()) numberEnd++
                        val value = source.substring(end, numberEnd).toIntOrNull()
                        if (word in setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "object")) skipDestination = true
                        if (!skipDestination) when (word) {
                            "par", "line" -> out.append("\n")
                            "tab" -> out.append('\t')
                            "u" -> if (value != null) out.append(value.toChar())
                        }
                        i = if (numberEnd < source.length && source[numberEnd] == ' ') numberEnd + 1 else numberEnd
                    }
                }
                else -> { if (!skipDestination && ch != '\n' && ch != '\r') out.append(ch); i++ }
            }
        }
        return out.toString().replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n")
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val data = zip.readBytes()
                    total += data.size
                    require(total <= MAX_ARCHIVE_BYTES) { "压缩文档解压后超过 64 MB，已停止导入以保护设备内存。" }
                    entries[entry.name.replace('\\', '/')] = data
                }
                zip.closeEntry()
            }
        }
        require(entries.isNotEmpty()) { "压缩文档中没有可读取的内容。" }
        return entries
    }

    private fun parser(bytes: ByteArray): XmlPullParser =
        XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    private fun docxToText(entries: Map<String, ByteArray>): String {
        val xml = entries["word/document.xml"] ?: error("DOCX 缺少 word/document.xml，文件可能已损坏。")
        val p = parser(xml)
        val out = StringBuilder()
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (p.name) {
                    "t" -> out.append(p.nextText())
                    "tab" -> out.append('\t')
                    "br", "cr" -> out.append('\n')
                }
            } else if (event == XmlPullParser.END_TAG && p.name == "p") out.append("\n\n")
            event = p.eventType.let { if (it == XmlPullParser.START_TAG && p.name == "t") p.next() else p.next() }
        }
        return out.toString()
    }

    private fun epubToText(entries: Map<String, ByteArray>): String {
        val container = entries["META-INF/container.xml"] ?: error("EPUB 缺少 container.xml，文件可能已损坏。")
        val cp = parser(container)
        var opfPath: String? = null
        var event = cp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && cp.name == "rootfile") {
                opfPath = cp.getAttributeValue(null, "full-path")
                if (!opfPath.isNullOrBlank()) break
            }
            event = cp.next()
        }
        val packagePath = opfPath ?: error("EPUB 未找到书籍目录文件。")
        val opf = entries[packagePath] ?: error("EPUB 书籍目录文件缺失。")
        val base = packagePath.substringBeforeLast('/', "")
        val manifest = linkedMapOf<String, String>()
        val spine = mutableListOf<String>()
        val pp = parser(opf)
        event = pp.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) when (pp.name) {
                "item" -> {
                    val id = pp.getAttributeValue(null, "id")
                    val href = pp.getAttributeValue(null, "href")
                    val media = pp.getAttributeValue(null, "media-type") ?: ""
                    if (!id.isNullOrBlank() && !href.isNullOrBlank() &&
                        (media.contains("html") || href.endsWith(".xhtml", true) || href.endsWith(".html", true))) {
                        val resolved = URI("file:///$base/").resolve(href).path.trimStart('/')
                        manifest[id] = resolved
                    }
                }
                "itemref" -> pp.getAttributeValue(null, "idref")?.let { spine += it }
            }
            event = pp.next()
        }
        val chapterPaths = spine.mapNotNull { manifest[it] }.distinct()
        require(chapterPaths.isNotEmpty()) { "EPUB 没有可读取的章节正文。" }
        return chapterPaths.mapNotNull { path ->
            entries[path]?.let { htmlToText(decodeText(it)) }
        }.filter { it.isNotBlank() }.joinToString("\n\n")
    }
}
