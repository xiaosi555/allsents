package com.shiwanju.app.ui

/**
 * Shared, format-neutral document representation.
 *
 * Parsers should preserve semantic structure here; exporters decide whether to
 * render that structure as Markdown/text or as a paginated office document.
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
        override val page: Int? = null
    ) : DocumentBlock()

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
                is DocumentBlock.Table -> appendTable(block.rows)
                is DocumentBlock.Image -> {
                    append("**[图片：").append(block.altText.replace("]", "）")).append("]**\n\n")
                }
                is DocumentBlock.Link -> {
                    append('[').append(block.text.replace("]", "\\\\]")).append("](")
                    append(block.target.replace(")", "%29")).append(")\n\n")
                }
                is DocumentBlock.Code -> {
                    append("```").append(block.language).append('\n')
                    append(block.text).append("\n```\n\n")
                }
                is DocumentBlock.PageBreak -> append("\n---\n\n")
            }
        }
    }.trimEnd() + "\n"

    private fun StringBuilder.appendTable(rows: List<List<String>>) {
        val normalized = rows.filter { it.isNotEmpty() }
        if (normalized.isEmpty()) return
        val columns = normalized.maxOfOrNull { it.size } ?: return
        normalized.forEachIndexed { rowIndex, row ->
            append("| ")
            (0 until columns).forEach { column ->
                if (column > 0) append(" | ")
                append(row.getOrNull(column).orEmpty().replace("|", "\\\\|").replace("\n", " "))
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
}
