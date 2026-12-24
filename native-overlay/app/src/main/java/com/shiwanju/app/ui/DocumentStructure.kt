package com.shiwanju.app.ui

/**
 * Shared, format-neutral document representation.
 *
 * Parsers preserve semantic structure here; exporters decide how to render it.
 */
data class StructuredDocument(
    val title: String,
    val sourceFormat: String,
    val blocks: List<DocumentBlock>,
    val pageCount: Int? = null,
    val properties: Map<String, String> = emptyMap()
)

sealed class DocumentBlock {
    abstract val page: Int?

    data class Heading(
        val text: String,
        val level: Int = 1,
        override val page: Int? = null
    ) : DocumentBlock()

    data class Paragraph(
        val text: String,
        val style: String? = null,
        override val page: Int? = null
    ) : DocumentBlock()

    data class ListItem(
        val text: String,
        val level: Int = 0,
        val ordered: Boolean = false,
        override val page: Int? = null
    ) : DocumentBlock()

    data class Table(
        val rows: List<List<String>>,
        val headerRow: Boolean = false,
        val mergedCells: List<TableMerge> = emptyList(),
        override val page: Int? = null
    ) : DocumentBlock()

    data class TableMerge(
        val row: Int,
        val column: Int,
        val rowSpan: Int,
        val columnSpan: Int
    )

    data class Image(
        val altText: String = "图片",
        val mediaType: String? = null,
        val bytes: ByteArray? = null,
        override val page: Int? = null
    ) : DocumentBlock()

    data class Link(
        val text: String,
        val target: String,
        override val page: Int? = null
    ) : DocumentBlock()

    data class Code(val text: String, val language: String = "", override val page: Int? = null) : DocumentBlock()

    data class PageBreak(override val page: Int? = null) : DocumentBlock()
}

object DocumentMarkdownWriter {
    fun write(document: StructuredDocument): String = buildString {
        append("# ").append(document.title.ifBlank { "未命名文档" }).append("\n\n")
        var imageIndex = 0
        document.blocks.forEachIndexed { index, block ->
            when (block) {
                is DocumentBlock.Heading -> {
                    append("#".repeat(block.level.coerceIn(1, 6)))
                    append(' ').append(block.text.trim()).append("\n\n")
                }
                is DocumentBlock.Paragraph -> {
                    if (block.text.isNotBlank()) append(block.text.trim()).append("\n\n")
                }
                is DocumentBlock.ListItem -> {
                    append("  ".repeat(block.level.coerceIn(0, 8)))
                    append(if (block.ordered) "1. " else "- ")
                    append(block.text.trim()).append('\n')
                    if (index == document.blocks.lastIndex || document.blocks.getOrNull(index + 1) !is DocumentBlock.ListItem) append('\n')
                }
                is DocumentBlock.Table -> appendTable(block)
                is DocumentBlock.Image -> {
                    imageIndex++
                    val alt = block.altText.replace("[", "\\[").replace("]", "\\]")
                    if (block.bytes != null && block.bytes.isNotEmpty()) {
                        append("![").append(alt).append("](images/image_")
                            .append(imageIndex.toString().padStart(3, '0'))
                            .append(".").append(imageExtension(block.mediaType)).append(")\n\n")
                    } else {
                        append("**[图片资源缺失：").append(block.altText.replace("]", "）")).append("]**\n\n")
                    }
                }
                is DocumentBlock.Link -> {
                    append('[').append(block.text.replace("]", "\\]")).append("](")
                    append(block.target.replace("(", "%28").replace(")", "%29")).append(")\n\n")
                }
                is DocumentBlock.Code -> {
                    val fenceLength = maxOf(3, longestBacktickRun(block.text) + 1)
                    val fence = "`".repeat(fenceLength)
                    append(fence).append(block.language).append('\n')
                    append(block.text)
                    if (!block.text.endsWith('\n')) append('\n')
                    append(fence).append("\n\n")
                }
                is DocumentBlock.PageBreak -> append("\n---\n\n")
            }
        }
    }.trimEnd() + "\n"

    private fun imageExtension(mediaType: String?): String = when (mediaType?.lowercase()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/bmp" -> "bmp"
        else -> "png"
    }

    private fun longestBacktickRun(value: String): Int {
        var longest = 0
        var current = 0
        value.forEach { char ->
            if (char == '`') {
                current++
                if (current > longest) longest = current
            } else {
                current = 0
            }
        }
        return longest
    }

    private fun markdownInlineToHtml(value: String): String {
        var html = escapeHtml(value)
        html = html.replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
        html = html.replace(Regex("~~(.+?)~~"), "<del>$1</del>")
        html = html.replace(Regex("\\*(.+?)\\*"), "<em>$1</em>")
        html = html.replace(Regex("&lt;u&gt;(.+?)&lt;/u&gt;"), "<u>$1</u>")
        html = html.replace(
            Regex("\\[([^\\]]+)]\\((https?://[^\\s)]+)\\)"),
            "<a href=\"$2\">$1</a>"
        )
        return html
    }

    private fun StringBuilder.appendTable(table: DocumentBlock.Table) {
        val rows = table.rows.filter { it.isNotEmpty() }
        if (rows.isEmpty()) return
        val columns = rows.maxOfOrNull { it.size } ?: return

        if (table.mergedCells.isNotEmpty()) {
            // Markdown pipe tables cannot represent merged cells. Emit semantic HTML
            // so row/column spans survive instead of flattening or duplicating values.
            val anchors = mutableMapOf<Pair<Int, Int>, DocumentBlock.TableMerge>()
            val covered = mutableSetOf<Pair<Int, Int>>()
            table.mergedCells.forEach { merge ->
                val row = merge.row
                val column = merge.column
                if (row !in rows.indices || column !in 0 until columns) return@forEach
                val rowSpan = merge.rowSpan.coerceAtLeast(1).coerceAtMost(rows.size - row)
                val columnSpan = merge.columnSpan.coerceAtLeast(1).coerceAtMost(columns - column)
                val normalized = merge.copy(rowSpan = rowSpan, columnSpan = columnSpan)
                val anchor = row to column
                if (anchor in covered || anchors.containsKey(anchor)) return@forEach
                anchors[anchor] = normalized
                for (r in row until row + rowSpan) {
                    for (c in column until column + columnSpan) {
                        if (r != row || c != column) covered.add(r to c)
                    }
                }
            }
            append("<table>\n")
            rows.forEachIndexed { rowIndex, row ->
                append("<tr>")
                for (column in 0 until columns) {
                    val coordinate = rowIndex to column
                    if (coordinate in covered) continue
                    val merge = anchors[coordinate]
                    val tag = if (table.headerRow && rowIndex == 0) "th" else "td"
                    append("<").append(tag)
                    if (merge != null && merge.rowSpan > 1) append(" rowspan=\"").append(merge.rowSpan).append("\"")
                    if (merge != null && merge.columnSpan > 1) append(" colspan=\"").append(merge.columnSpan).append("\"")
                    append(">")
                    append(markdownInlineToHtml(row.getOrNull(column).orEmpty()))
                    append("</").append(tag).append(">")
                }
                append("</tr>\n")
            }
            append("</table>\n\n")
            return
        }

        if (!table.headerRow) {
            // Markdown pipe tables always interpret the first row as a header.
            // Use a simple HTML table when the source explicitly has no header row.
            append("<table>\n<tbody>\n")
            rows.forEach { row ->
                append("<tr>")
                (0 until columns).forEach { column ->
                    append("<td>").append(markdownInlineToHtml(row.getOrNull(column).orEmpty())).append("</td>")
                }
                append("</tr>\n")
            }
            append("</tbody>\n</table>\n\n")
            return
        }

        rows.forEachIndexed { rowIndex, row ->
            append("| ")
            (0 until columns).forEach { column ->
                if (column > 0) append(" | ")
                append(row.getOrNull(column).orEmpty().replace("|", "\\|").replace("\n", "<br>"))
            }
            append(" |\n")
            if (rowIndex == 0) {
                append("|")
                repeat(columns) { append(" --- |") }
                append("\n")
            }
        }
        append('\n')
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
