package com.shiwanju.app.ui

internal enum class ReaderMarkdownKind { PARAGRAPH, HEADING, QUOTE, BULLET, NUMBERED, CODE, FENCE, RULE, TABLE }

internal data class ReaderMarkdownLine(
    val sourceLine: String,
    val displayText: String,
    val kind: ReaderMarkdownKind,
    val headingLevel: Int = 0,
    val quoteDepth: Int = 0,
    val listDepth: Int = 0
)

/**
 * Lightweight, dependency-free Markdown block parser for the first Reader engine.
 * It intentionally handles common block syntax while preserving a stable display
 * text stream for selection/annotation offsets. Inline markup and embedded media
 * remain future capabilities.
 */
internal fun parseReaderMarkdown(sourceLines: List<String>): List<ReaderMarkdownLine> {
    var inCode = false
    return sourceLines.map { raw ->
        val trimmed = raw.trim()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            inCode = !inCode
            ReaderMarkdownLine(raw, "", ReaderMarkdownKind.FENCE)
        } else if (inCode) {
            ReaderMarkdownLine(raw, raw, ReaderMarkdownKind.CODE)
        } else {
            val headingLevel = trimmed.takeWhile { it == '#' }.length
            when {
                headingLevel in 1..6 && trimmed.length > headingLevel ->
                    ReaderMarkdownLine(raw, trimmed.drop(headingLevel).trim(), ReaderMarkdownKind.HEADING, headingLevel)
                trimmed.matches(Regex("^(---+|___+|\\*\\*\\*+)$")) ->
                    ReaderMarkdownLine(raw, "", ReaderMarkdownKind.RULE)
                trimmed.startsWith(">") -> {
                    val depth = trimmed.takeWhile { it == '>' }.length.coerceAtLeast(1)
                    ReaderMarkdownLine(raw, trimmed.drop(depth).trimStart(), ReaderMarkdownKind.QUOTE, quoteDepth = depth)
                }
                Regex("^([-+*])\\s+").containsMatchIn(trimmed) -> {
                    val depth = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0) / 2
                    ReaderMarkdownLine(raw, "• " + trimmed.drop(2), ReaderMarkdownKind.BULLET, listDepth = depth)
                }
                Regex("^\\d+[.)]\\s+").containsMatchIn(trimmed) -> {
                    val match = Regex("^(\\d+[.)])\\s+").find(trimmed)!!
                    val depth = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0) / 2
                    ReaderMarkdownLine(raw, match.groupValues[1] + " " + trimmed.drop(match.value.length), ReaderMarkdownKind.NUMBERED, listDepth = depth)
                }
                trimmed.contains("|") && trimmed.count { it == '|' } >= 2 ->
                    ReaderMarkdownLine(raw, raw.trim(), ReaderMarkdownKind.TABLE)
                else -> ReaderMarkdownLine(raw, raw, ReaderMarkdownKind.PARAGRAPH)
            }
        }
    }
}
