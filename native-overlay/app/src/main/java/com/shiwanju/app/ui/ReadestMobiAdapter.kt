package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.text.Html
import com.localreader.lib.mobi.KF6Book
import com.localreader.lib.mobi.KF8Book
import com.localreader.lib.mobi.MobiBook
import com.localreader.lib.mobi.MobiReader
import com.localreader.lib.mobi.entities.TOC

/**
 * Reflow adapter for legacy MOBI and KF8/AZW3 files.
 * The parser source is MIT-licensed; see the adjacent mobi/LICENSE file.
 */
internal object ReadestMobiAdapter {
    fun read(context: Context, uri: Uri): String {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("无法打开 MOBI/AZW 文件。")
        val book = try {
            MobiReader().readMobi(descriptor)
        } catch (failure: Throwable) {
            runCatching { descriptor.close() }
            throw failure
        }
        return try {
            require(book.palmdoc.encryption == 0) {
                "该 MOBI/AZW 文件受 DRM 或密码保护，当前无法读取。"
            }
            val sectionCount = when (book) {
                is KF8Book -> book.sections.size
                is KF6Book -> book.sections.size
                else -> 0
            }
            require(sectionCount > 0) {
                "MOBI/AZW 文件中没有可读取的正文分段。"
            }

            // KF6 NCX targets are absolute byte offsets in the decompressed
            // text stream. Split at those original positions instead of
            // collapsing every target in a page-break section into one title.
            if (book is KF6Book) {
                return readKf6WithPositionedToc(book)
            }

            return readKf8WithPositionedToc(book as KF8Book)
        } finally {
            book.close()
        }
    }


    /**
     * Read only the cover explicitly declared by MOBI EXTH metadata.
     * Do not guess from arbitrary resource records: those commonly contain
     * chapter illustrations, fonts, navigation icons, or thumbnails.
     */
    fun readMetadata(context: Context, uri: Uri): ReadestImportParser.EpubMetadata {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("无法打开 MOBI/AZW 文件。")
        val book = try {
            MobiReader().readMobi(descriptor)
        } catch (failure: Throwable) {
            runCatching { descriptor.close() }
            throw failure
        }
        return try {
            val metadata = book.metadata
            val rawCover = runCatching { book.getCover() }.getOrNull()
            val coverPath = rawCover
                ?.takeIf { it.size in 1..(12 * 1024 * 1024) }
                ?.let { bytes ->
                    val options = android.graphics.BitmapFactory.Options().apply {
                        inJustDecodeBounds = true
                    }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    if (options.outWidth <= 0 || options.outHeight <= 0 ||
                        options.outWidth.toLong() * options.outHeight > 40_000_000L ||
                        options.outMimeType !in setOf("image/jpeg", "image/png", "image/gif", "image/webp")) {
                        ""
                    } else {
                        val extension = when (options.outMimeType) {
                            "image/jpeg" -> "jpg"
                            "image/png" -> "png"
                            "image/gif" -> "gif"
                            else -> "webp"
                        }
                        val digest = java.security.MessageDigest.getInstance("SHA-256")
                            .digest(uri.toString().toByteArray(Charsets.UTF_8))
                            .take(12).joinToString("") { "%02x".format(it) }
                        val directory = java.io.File(context.filesDir, "readest_covers").apply { mkdirs() }
                        val target = java.io.File(directory, "$digest.$extension")
                        if (!target.exists() || target.length() != bytes.size.toLong()) {
                            target.writeBytes(bytes)
                        }
                        target.absolutePath
                    }
                }.orEmpty()
            ReadestImportParser.EpubMetadata(
                title = metadata.title.trim(),
                author = metadata.author.joinToString(", ").trim(),
                coverPath = coverPath
            )
        } finally {
            book.close()
        }
    }

    private data class Kf8TocTarget(
        val href: String,
        val sectionIndex: Int,
        val fid: Int,
        val offset: Int,
        val level: Int,
        val label: String,
        val order: Int
    )

    /**
     * KF8 NCX destinations are fragment-relative (fid + byte offset), not
     * section-relative. Keep those coordinates until the body has been split;
     * grouping by section alone loses every nested target after the first one.
     */
    private fun readKf8WithPositionedToc(book: KF8Book): String {
        val targets = mutableListOf<Kf8TocTarget>()
        var order = 0
        fun collect(items: List<TOC>?, depth: Int) {
            items.orEmpty().forEach { item ->
                val label = item.label.trim().replace(Regex("\\s+"), " ")
                val pos = book.parsePosURI(item.href)
                val sectionIndex = book.getSectionByHref(item.href)?.index
                if (label.isNotBlank() && pos != null && sectionIndex != null) {
                    targets += Kf8TocTarget(
                        item.href, sectionIndex, pos.fid, pos.offset,
                        depth.coerceIn(1, 6), label, order++
                    )
                }
                collect(item.subitems, depth + 1)
            }
        }
        collect(book.toc, 1)

        val ordered = targets
            .distinctBy { Triple(it.fid, it.offset, it.label.lowercase()) }
            .sortedWith(compareBy<Kf8TocTarget> { it.fid }.thenBy { it.offset }.thenBy { it.order })

        if (ordered.isEmpty()) {
            return buildString {
                book.sections.forEach { section ->
                    val html = runCatching { book.getSectionText(section) }.getOrDefault("")
                    if (html.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(html)
                    }
                }
            }
        }

        return buildString {
            book.sections.forEach { section ->
                val sectionTargets = ordered.filter { it.sectionIndex == section.index }
                if (sectionTargets.isEmpty()) {
                    val html = runCatching { book.getSectionText(section) }.getOrDefault("")
                    if (html.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(html)
                    }
                    return@forEach
                }

                val first = sectionTargets.first()
                if (section.href.isNotBlank() && section.href != first.href) {
                    val prefix = runCatching {
                        book.getTextByHref(section.href, first.href)
                    }.getOrDefault("")
                    if (prefix.isNotBlank()) append(prefix)
                }

                sectionTargets.forEach { target ->
                    val globalIndex = ordered.indexOf(target)
                    val next = ordered.getOrNull(globalIndex + 1)
                    val nextHref = next?.href ?: kf8SectionEndHref(section)
                    val content = if (nextHref.isNullOrBlank()) {
                        // A section without a usable fragment-end sentinel is
                        // safer as its original reconstructed HTML than as a
                        // truncated partial chapter.
                        if (target == sectionTargets.last()) {
                            runCatching { book.getSectionText(section) }.getOrDefault("")
                        } else ""
                    } else {
                        runCatching { book.getTextByHref(target.href, nextHref) }.getOrDefault("")
                    }
                    if (content.isBlank()) return@forEach

                    val normalizedLabel = normalizeHeadingText(target.label)
                    val alreadyPresent = semanticHeadingTexts(content).any {
                        it.equals(normalizedLabel, ignoreCase = true)
                    }
                    append("\n\n").append(tocMarker(target.level, target.label, target.href)).append("\n")
                    if (!alreadyPresent) {
                        if (isNotEmpty()) append("\n")
                        append("<h${target.level}>${escapeHtml(target.label)}</h${target.level}>\n")
                    }
                    append(content)
                    append("\n")
                }
            }
        }.also {
            require(it.isNotBlank()) { "AZW3 文件中没有可读取的正文内容。" }
        }
    }

    private fun kf8SectionEndHref(section: com.localreader.lib.mobi.entities.KF8Section): String? {
        val last = section.frags.lastOrNull() ?: return null
        val fid = last.index.toString(32).uppercase(java.util.Locale.ROOT).padStart(4, '0')
        val offset = last.length.toString(32).uppercase(java.util.Locale.ROOT).padStart(10, '0')
        return "kindle:pos:fid:$fid:off:$offset"
    }

    private data class PositionedToc(
        val position: Int,
        val level: Int,
        val label: String,
        val sourceHref: String,
        val order: Int
    )

    private fun readKf6WithPositionedToc(book: KF6Book): String {
        val entries = mutableListOf<PositionedToc>()
        var order = 0
        fun collect(items: List<TOC>?, depth: Int) {
            items.orEmpty().forEach { item ->
                val label = item.label.trim().replace(Regex("\\s+"), " ")
                val position = book.getTocPosition(item.href)
                if (label.isNotBlank() && position != null) {
                    entries += PositionedToc(position, depth.coerceIn(1, 6), label, item.href, order++)
                }
                collect(item.subitems, depth + 1)
            }
        }
        collect(book.toc, 1)

        val totalLength = book.sections.lastOrNull()?.end ?: 0
        val targets = entries
            .filter { it.position in 0 until totalLength }
            .distinctBy { it.position to it.label.lowercase() }
            .sortedWith(compareBy<PositionedToc> { it.position }.thenBy { it.order })

        if (targets.isEmpty()) {
            return buildString {
                book.sections.forEach { section ->
                    val content = runCatching { book.getSectionText(section) }.getOrDefault("")
                    if (content.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(content)
                    }
                }
            }
        }

        return buildString {
            // Keep any front matter before the first NCX destination.
            if (targets.first().position > 0) {
                append(book.getTextRange(0, targets.first().position))
            }
            targets.forEachIndexed { index, target ->
                val nextPosition = targets.getOrNull(index + 1)?.position ?: totalLength
                if (nextPosition <= target.position) return@forEachIndexed
                val content = runCatching {
                    book.getTextRange(target.position, nextPosition)
                }.getOrDefault("")
                if (content.isBlank()) return@forEachIndexed

                val normalizedLabel = normalizeHeadingText(target.label)
                val alreadyPresent = semanticHeadingTexts(content).any {
                    it.equals(normalizedLabel, ignoreCase = true)
                }
                append("\n\n").append(tocMarker(target.level, target.label, target.sourceHref)).append("\n")
                if (!alreadyPresent) {
                    if (isNotEmpty()) append("\n")
                    append("<h${target.level}>${escapeHtml(target.label)}</h${target.level}>\n")
                }
                append(content)
                append("\n")
            }
        }.also {
            require(it.isNotBlank()) { "MOBI 文件中没有可读取的正文内容。" }
        }
    }

    private fun tocMarker(level: Int, label: String, sourceHref: String): String =
        "<p>[[READest_TOC:${level.coerceIn(1, 6)}|${Uri.encode(sourceHref, "")}|${Uri.encode(label, "")}]]</p>"

    private fun semanticHeadingTexts(html: String): Set<String> =
        Regex("(?is)<h([1-6])\\b[^>]*>(.*?)</h\\1>")
            .findAll(html)
            .map { normalizeHeadingText(it.groupValues[2]) }
            .filter(String::isNotBlank)
            .toSet()

    private fun normalizeHeadingText(value: String): String {
        // NCX labels and XHTML headings frequently use numeric, named, or
        // nested inline entities. Comparing their raw markup caused the adapter
        // to prepend a duplicate chapter title even when the visible heading
        // was already present in the section.
        val decoded = if (Build.VERSION.SDK_INT >= 24) {
            Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            @Suppress("DEPRECATION")
            Html.fromHtml(value).toString()
        }
        return decoded
            .replace(Regex("(?is)<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
