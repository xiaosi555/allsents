package com.shiwanju.app.ui

/**
 * Converts normalized Markdown-like import text into semantic Readest blocks.
 * Kept independent from Compose so format adapters and pagination can share it.
 */
private object ReadestMarkdownPatterns {
    val toc = Regex("^\\[\\[READest_TOC:[1-6]\\|.*]]$")
    val align = Regex("^\\[\\[READest_ALIGN:(left|right|center|justify)]]$")
    val font = Regex("^\\[\\[READest_FONT:[0-9.]+]]$")
    val layout = Regex("^\\[\\[READest_LAYOUT:[0-9.]+\\|[0-9.]+\\|[0-9.]+]]$")
    val color = Regex("^\\[\\[READest_COLOR:(#[0-9a-fA-F]{3,8}|[a-zA-Z]+)]]$")
    val family = Regex("^\\[\\[READest_FAMILY:(serif|sans-serif|monospace|cursive)]]$")
    val fontFile = Regex("^\\[\\[READest_FONT_FILE:[A-Za-z0-9_./-]+]]$")
    val image = Regex("^\\[\\[READest_IMAGE:(.+?)\\|(.*?)]]$")
    val tableSeparator = Regex("\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)+\\|?")
    val bullet = Regex("^[-*+]\\s+")
    val numbered = Regex("^\\d+[.)]\\s+")
    val task = Regex("^\\[([ xX])\\]\\s*(.*)$")
    val numberedParts = Regex("^(\\d+)[.)]\\s+(.*)$")
    val bulletPrefix = Regex("^[-*+]\\s+")
    val setextH1 = Regex("={3,}")
    val setextH2 = Regex("-{3,}")
}

internal fun readestParseMarkdown(lines: List<String>): List<ReadestMarkdownBlock> {
    val result = mutableListOf<ReadestMarkdownBlock>()
    var index = 0
    var pendingTextAlign: String? = null
    var pendingFontScale = 1f
    var pendingLineHeightScale = 1f
    var pendingMarginTopDp = 0f
    var pendingMarginBottomDp = 0f
    var pendingTextColor: String? = null
    var pendingFontFamilyName: String? = null
    var pendingFontFilePath: String? = null
    val fence = 96.toChar().toString().repeat(3)
    while (index < lines.size) {
        val value = lines[index].trim()
        if (value.isBlank()) { index++; continue }
        // Source anchors are invisible navigation metadata, not document paragraphs.
        if (ReadestMarkdownPatterns.toc.matches(value)) {
            index++
            continue
        }
        val alignMatch = ReadestMarkdownPatterns.align.matchEntire(value)
        if (alignMatch != null) { pendingTextAlign = alignMatch.groupValues[1]; index++; continue }
        // Reader typography is authoritative for all reflowable formats.
        // Ignore source-book font-size, line-height and margin metadata,
        // including markers already stored by older imports.
        if (ReadestMarkdownPatterns.font.matches(value) ||
            ReadestMarkdownPatterns.layout.matches(value)
        ) {
            index++
            continue
        }
        val colorMatch = ReadestMarkdownPatterns.color.matchEntire(value)
        if (colorMatch != null) { pendingTextColor = colorMatch.groupValues[1]; index++; continue }
        // The reader-selected font is used for all formats; skip embedded
        // EPUB font-family markers instead of allowing source books to override it.
        if (ReadestMarkdownPatterns.family.matches(value) ||
            ReadestMarkdownPatterns.fontFile.matches(value)
        ) {
            index++
            continue
        }
        val imageMatch = ReadestMarkdownPatterns.image.matchEntire(value)
        if (imageMatch != null) {
            result += ReadestMarkdownBlock(index, ReadestBlockType.IMAGE, imageMatch.groupValues[2], imagePath = imageMatch.groupValues[1])
            index++
            continue
        }
        if (value.startsWith(fence) || value.startsWith("~~~")) {
            val marker = value.take(3); val startLine = index; val code = mutableListOf<String>(); index++
            while (index < lines.size && !lines[index].trim().startsWith(marker)) { code += lines[index]; index++ }
            if (index < lines.size) index++
            result += ReadestMarkdownBlock(startLine, ReadestBlockType.CODE, code.joinToString("\n")); continue
        }
        if (value == "---" || value == "***" || value == "___") {
            result += ReadestMarkdownBlock(index, ReadestBlockType.RULE); index++; continue
        }
        val headingLevel = value.takeWhile { it == '#' }.length
        if (headingLevel in 1..6 && value.length > headingLevel) {
            result += ReadestMarkdownBlock(index, ReadestBlockType.HEADING, value.drop(headingLevel).trim(), headingLevel, textAlign = pendingTextAlign, fontScale = pendingFontScale, lineHeightScale = pendingLineHeightScale, marginTopDp = pendingMarginTopDp, marginBottomDp = pendingMarginBottomDp, textColor = pendingTextColor, fontFamilyName = pendingFontFamilyName, fontFilePath = pendingFontFilePath); pendingTextAlign = null; pendingFontScale = 1f; pendingLineHeightScale = 1f; pendingMarginTopDp = 0f; pendingMarginBottomDp = 0f; pendingTextColor = null; pendingFontFamilyName = null; pendingFontFilePath = null; index++; continue
        }
        // Markdown setext headings are semantic TOC entries too.
        if (index + 1 < lines.size) {
            val underline = lines[index + 1].trim()
            val setextLevel = when {
                ReadestMarkdownPatterns.setextH1.matches(underline) -> 1
                ReadestMarkdownPatterns.setextH2.matches(underline) -> 2
                else -> 0
            }
            if (setextLevel > 0 && value.isNotBlank()) {
                result += ReadestMarkdownBlock(index, ReadestBlockType.HEADING, value, setextLevel)
                index += 2
                continue
            }
        }
        if (value.startsWith("|") && index + 1 < lines.size &&
            ReadestMarkdownPatterns.tableSeparator.matches(lines[index + 1].trim())) {
            val startLine = index; val rows = mutableListOf<List<String>>()
            rows += value.trim('|').split('|').map { it.trim() }; index += 2
            while (index < lines.size && lines[index].trim().startsWith("|")) {
                rows += lines[index].trim().trim('|').split('|').map { it.trim() }; index++
            }
            result += ReadestMarkdownBlock(startLine, ReadestBlockType.TABLE, rows = rows); continue
        }
        when {
            value.startsWith(">") -> {
                val startLine = index
                val quote = mutableListOf<String>()
                while (index < lines.size && lines[index].trimStart().startsWith(">")) {
                    quote += lines[index].trimStart().removePrefix(">").trim()
                    index++
                }
                result += ReadestMarkdownBlock(startLine, ReadestBlockType.QUOTE, quote.joinToString("\n"))
            }
            ReadestMarkdownPatterns.bullet.containsMatchIn(value) -> {
                val raw = lines[index]
                val indent = raw.takeWhile { it == ' ' || it == '\t' }.fold(0) { total: Int, character: Char -> total + if (character == '\t') 4 else 1 }
                val content = raw.trim().replaceFirst(ReadestMarkdownPatterns.bulletPrefix, "")
                val task = ReadestMarkdownPatterns.task.find(content)
                val display = if (task != null) {
                    (if (task.groupValues[1].equals("x", true)) "☑ " else "☐ ") + task.groupValues[2]
                } else content
                result += ReadestMarkdownBlock(index, ReadestBlockType.BULLET, display, depth = indent / 2)
                index++
            }
            ReadestMarkdownPatterns.numbered.containsMatchIn(value) -> {
                val raw = lines[index]
                val indent = raw.takeWhile { it == ' ' || it == '\t' }.fold(0) { total: Int, character: Char -> total + if (character == '\t') 4 else 1 }
                val match = ReadestMarkdownPatterns.numberedParts.find(value)
                result += ReadestMarkdownBlock(
                    index, ReadestBlockType.NUMBERED,
                    match?.groupValues?.get(2) ?: value,
                    match?.groupValues?.get(1)?.toIntOrNull() ?: 1,
                    depth = indent / 2
                )
                index++
            }
            else -> {
                val startLine = index
                val paragraph = mutableListOf<String>()
                while (index < lines.size && lines[index].isNotBlank()) {
                    val next = lines[index].trim()
                    if (next.startsWith("#") || next.startsWith(">") || next.startsWith(fence) || next.startsWith("~~~") ||
                        next.startsWith("|") || next == "---" || ReadestMarkdownPatterns.bullet.containsMatchIn(next) ||
                        ReadestMarkdownPatterns.numbered.containsMatchIn(next)) break
                    paragraph += next
                    index++
                }
                if (paragraph.isEmpty()) { paragraph += value; index++ }
                result += ReadestMarkdownBlock(startLine, ReadestBlockType.PARAGRAPH, paragraph.joinToString(" "), textAlign = pendingTextAlign, fontScale = pendingFontScale, lineHeightScale = pendingLineHeightScale, marginTopDp = pendingMarginTopDp, marginBottomDp = pendingMarginBottomDp, textColor = pendingTextColor, fontFamilyName = pendingFontFamilyName, fontFilePath = pendingFontFilePath)
                pendingTextAlign = null
                pendingFontScale = 1f
                pendingLineHeightScale = 1f
                pendingMarginTopDp = 0f
                pendingMarginBottomDp = 0f
                pendingTextColor = null
                pendingFontFamilyName = null
                pendingFontFilePath = null
            }
        }
    }
    return result
}

/**
 * Split a source document at Markdown-safe paragraph boundaries. A chunk never
 * ends inside a fenced code block or immediately after a Readest metadata marker,
 * so each chunk can be parsed independently while source-line anchors stay stable.
 */
internal fun readestMarkdownChunkRanges(
    lines: List<String>,
    maxChunkLines: Int = 700
): List<IntRange> {
    if (lines.isEmpty()) return emptyList()
    val targetSize = maxChunkLines.coerceAtLeast(100)
    val safeEnds = BooleanArray(lines.size + 1)
    var inFence = false
    var fenceMarker = ""
    for (index in lines.indices) {
        val trimmed = lines[index].trim()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val marker = trimmed.take(3)
            if (!inFence) { inFence = true; fenceMarker = marker }
            else if (marker == fenceMarker) { inFence = false; fenceMarker = "" }
        }
        if (trimmed.isBlank() && !inFence) {
            var previous = index - 1
            while (previous >= 0 && lines[previous].isBlank()) previous--
            val previousLine = lines.getOrNull(previous)?.trim().orEmpty()
            if (!previousLine.startsWith("[[READest_")) safeEnds[index + 1] = true
        }
    }
    safeEnds[lines.size] = true
    val ranges = ArrayList<IntRange>()
    var start = 0
    while (start < lines.size) {
        val ideal = (start + targetSize).coerceAtMost(lines.size)
        var endExclusive = -1
        val lower = (start + targetSize / 2).coerceAtMost(ideal)
        for (candidate in ideal downTo lower) {
            if (safeEnds[candidate]) { endExclusive = candidate; break }
        }
        if (endExclusive < 0) {
            // A long code fence or unbroken paragraph may exceed the target.
            // Keep it intact rather than splitting syntax across parser chunks.
            for (candidate in (ideal + 1)..lines.size) {
                if (safeEnds[candidate]) { endExclusive = candidate; break }
            }
        }
        if (endExclusive <= start) endExclusive = lines.size
        ranges += start until endExclusive
        start = endExclusive
    }
    return ranges
}
