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

            // The bundled MOBI parser already decodes the native NCX tree.
            // Convert its hrefs to section indices so the reader receives real
            // chapter headings instead of a single unstructured HTML stream.
            // Several NCX entries can resolve to the same MOBI/KF8 section.
            // Emitting all of them at the section start creates stacked,
            // misleading chapter headings. Keep one canonical entry per section:
            // the shallowest (highest-level) entry wins; source order breaks ties.
            val chapterLabels = linkedMapOf<Int, MutableList<Pair<Int, String>>>()
            fun collectToc(items: List<TOC>?, depth: Int) {
                items.orEmpty().forEach { item ->
                    val label = item.label.trim().replace(Regex("\\s+"), " ")
                    val sectionIndex = when (book) {
                        is KF8Book -> book.getSectionByHref(item.href)?.index
                        is KF6Book -> book.getSectionByHref(item.href)?.index
                        else -> null
                    }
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
                    // Decode one section at a time. Holding every expanded HTML
                    // section in a List and then joining it caused large books
                    // to spike memory before Compose even received the text.
                    // A malformed fragment in one KF8 section must not blank
                    // the entire book. Keep valid sections readable and let the
                    // final empty-body check report files with no usable content.
                    val section = try {
                        when (book) {
                            is KF8Book -> book.getSectionText(book.sections[index])
                            is KF6Book -> book.getSectionText(book.sections[index])
                            else -> ""
                        }
                    } catch (failure: Exception) {
                        ""
                    }
                    if (section.isBlank()) continue
                    // Several TOC targets may point into the same MOBI/KF8
                    // section. Prefer a label that matches a real XHTML heading
                    // anywhere in that section; only synthesize the shallowest
                    // TOC label when none of the targets has a matching heading.
                    // This prevents a broad parent label from being prepended
                    // above a real nested chapter heading.
                    val existingHeadings = Regex("(?is)<h([1-6])\\b[^>]*>(.*?)</h\\1>")
                        .findAll(section)
                        .map { normalizeHeadingText(it.groupValues[2]) }
                        .filter(String::isNotBlank)
                        .toSet()
                    val labels = chapterLabels[index].orEmpty()
                    val canonical = labels.firstOrNull { (_, label) ->
                        existingHeadings.any { it.equals(normalizeHeadingText(label), ignoreCase = true) }
                    } ?: labels.minByOrNull { it.first }
                    val heading = canonical?.let { (level, label) ->
                        val alreadyPresent = existingHeadings.any {
                            it.equals(normalizeHeadingText(label), ignoreCase = true)
                        }
                        if (alreadyPresent) "" else "<h$level>${escapeHtml(label)}</h$level>"
                    }.orEmpty()
                    if (isNotEmpty()) append("\n\n")
                    if (heading.isNotBlank()) {
                        append(heading)
                        append('\n')
                    }
                    append(section)
                }
            }.also {
                require(it.isNotBlank()) { "MOBI/AZW 文件中没有可读取的正文内容。" }
            }
        } finally {
            book.close()
        }
    }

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
