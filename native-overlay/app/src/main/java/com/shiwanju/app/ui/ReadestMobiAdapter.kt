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

            val chapterLabels = linkedMapOf<Int, MutableList<Pair<Int, String>>>()
            fun collectToc(items: List<TOC>?, depth: Int) {
                items.orEmpty().forEach { item ->
                    val label = item.label.trim().replace(Regex("\\s+"), " ")
                    val sectionIndex = (book as KF8Book).getSectionByHref(item.href)?.index
                    if (label.isNotBlank() && sectionIndex != null && sectionIndex in 0 until sectionCount) {
                        val labels = chapterLabels.getOrPut(sectionIndex) { mutableListOf() }
                        if (labels.none { it.second.equals(label, ignoreCase = true) }) {
                            labels += depth.coerceIn(1, 6) to label
                        }
                    }
                    collectToc(item.subitems, depth + 1)
                }
            }
            collectToc(book.toc, 1)

            buildString {
                for (index in 0 until sectionCount) {
                    val section = try {
                        (book as KF8Book).getSectionText(book.sections[index])
                    } catch (_: Exception) {
                        ""
                    }
                    if (section.isBlank()) continue
                    val labels = chapterLabels[index].orEmpty()
                    val existingHeadings = semanticHeadingTexts(section)
                    val canonical = labels.firstOrNull { (_, label) ->
                        existingHeadings.any { it.equals(normalizeHeadingText(label), ignoreCase = true) }
                    } ?: labels.minByOrNull { it.first }
                    val heading = canonical?.let { (level, label) ->
                        if (existingHeadings.any {
                                it.equals(normalizeHeadingText(label), ignoreCase = true)
                            }) "" else "<h$level>${escapeHtml(label)}</h$level>"
                    }.orEmpty()
                    if (isNotEmpty()) append("\\n\\n")
                    if (heading.isNotBlank()) append(heading).append('\\n')
                    append(section)
                }
            }.also {
                require(it.isNotBlank()) { "MOBI/AZW 文件中没有可读取的正文内容。" }
            }
        } finally {
            book.close()
        }
    }

    private data class PositionedToc(
        val position: Int,
        val level: Int,
        val label: String,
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
                    entries += PositionedToc(position, depth.coerceIn(1, 6), label, order++)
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
                        if (isNotEmpty()) append("\\n\\n")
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
                if (!alreadyPresent) {
                    if (isNotEmpty()) append("\\n")
                    append("<h${target.level}>${escapeHtml(target.label)}</h${target.level}>\\n")
                }
                append(content)
                append("\\n")
            }
        }.also {
            require(it.isNotBlank()) { "MOBI 文件中没有可读取的正文内容。" }
        }
    }

    private fun semanticHeadingTexts(html: String): Set<String> =
        Regex("(?is)<h([1-6])\\\\b[^>]*>(.*?)</h\\\\1>")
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
