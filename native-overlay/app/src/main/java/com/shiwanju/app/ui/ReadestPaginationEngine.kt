package com.shiwanju.app.ui

/**
 * A measured unit in the reflowable reader.
 *
 * Text blocks provide their real rendered line boxes. Complex non-text blocks
 * (such as tables and rules) remain atomic until they expose row/cell geometry.
 */
internal data class ReadestMeasuredLine(
    val startOffset: Int,
    val endOffset: Int,
    val heightPx: Int,
    val topInBlockPx: Int = 0
)

internal data class ReadestMeasuredBlock(
    val sourceLine: Int,
    val kind: ReadestMeasuredBlockKind,
    val lines: List<ReadestMeasuredLine> = emptyList(),
    val measuredHeightPx: Int = 0
)

internal enum class ReadestMeasuredBlockKind {
    PARAGRAPH,
    HEADING,
    LIST_ITEM,
    QUOTE,
    CODE,
    TABLE,
    RULE,
    OTHER
}

internal data class ReadestBlockFragment(
    val sourceLine: Int,
    val kind: ReadestMeasuredBlockKind,
    val firstLineIndex: Int = 0,
    val endLineIndexExclusive: Int = 0,
    val startOffset: Int = 0,
    val endOffset: Int = 0,
    val heightPx: Int = 0,
    val continuesFromPreviousPage: Boolean = false,
    val continuesOnNextPage: Boolean = false,
    val oversizedAtomicBlock: Boolean = false
)

internal data class ReadestLayoutPage(
    val fragments: List<ReadestBlockFragment>,
    val usedHeightPx: Int,
    val startsAtSourceLine: Int,
    val endsAtSourceLine: Int
)

/**
 * Packs already-measured content into independent page-sized slices.
 *
 * The caller must measure with the final content width and typography before
 * calling this function. Paragraph boundaries are split only at measured line
 * boundaries; other block types are kept together. All source offsets are
 * half-open ranges so adjacent fragments cannot overlap.
 */
internal object ReadestPaginationEngine {
    fun paginate(
        blocks: List<ReadestMeasuredBlock>,
        pageHeightPx: Int,
        paragraphGapPx: Int = 0
    ): List<ReadestLayoutPage> {
        if (blocks.isEmpty()) return emptyList()
        val pageHeight = pageHeightPx.coerceAtLeast(1)
        val pages = mutableListOf<ReadestLayoutPage>()
        var fragments = mutableListOf<ReadestBlockFragment>()
        var used = 0
        var pageStartLine = blocks.first().sourceLine
        var lastSourceLine = pageStartLine

        fun flush() {
            if (fragments.isNotEmpty()) {
                pages += ReadestLayoutPage(
                    fragments = fragments.toList(),
                    usedHeightPx = used,
                    startsAtSourceLine = pageStartLine,
                    endsAtSourceLine = lastSourceLine
                )
                fragments = mutableListOf()
                used = 0
            }
        }

        blocks.forEachIndexed { blockIndex, block ->
            lastSourceLine = block.sourceLine
            if (block.lines.isNotEmpty()) {
                var lineIndex = 0
                while (lineIndex < block.lines.size) {
                    val available = (pageHeight - used).coerceAtLeast(0)
                    val gap = if (fragments.isEmpty()) 0 else paragraphGapPx.coerceAtLeast(0)
                    val roomForLines = (available - gap).coerceAtLeast(0)
                    var end = lineIndex
                    // Preserve measured top/bottom padding around text blocks.
                    // Only the first fragment receives the leading inset and only
                    // the final fragment receives the trailing inset.
                    var fragmentHeight = if (lineIndex == 0) {
                        block.lines.first().topInBlockPx.coerceAtLeast(0)
                    } else 0
                    while (end < block.lines.size) {
                        val line = block.lines[end]
                        val lineHeight = line.heightPx.coerceAtLeast(1)
                        val trailingInset = if (end == block.lines.lastIndex) {
                            (block.measuredHeightPx - line.topInBlockPx - lineHeight).coerceAtLeast(0)
                        } else 0
                        val candidateHeight = fragmentHeight + lineHeight + trailingInset
                        if (end > lineIndex && candidateHeight > roomForLines) break
                        if (end == lineIndex && candidateHeight > roomForLines && fragments.isNotEmpty()) break
                        fragmentHeight += lineHeight + trailingInset
                        end++
                        if (fragmentHeight >= roomForLines && end < block.lines.size) break
                    }

                    if (end == lineIndex) {
                        if (fragments.isNotEmpty()) {
                            // The current page has no room left. Start a fresh page
                            // and retry the same measured line there.
                            flush()
                            pageStartLine = block.sourceLine
                            continue
                        }

                        // A single rendered line can be taller than the entire
                        // viewport (for example, with extreme font/line-height
                        // settings). It cannot be split further, but it must still
                        // advance the source cursor or pagination would loop forever.
                        val oversizedLine = block.lines[lineIndex]
                        fragments += ReadestBlockFragment(
                            sourceLine = block.sourceLine,
                            kind = block.kind,
                            firstLineIndex = lineIndex,
                            endLineIndexExclusive = lineIndex + 1,
                            startOffset = oversizedLine.startOffset,
                            endOffset = oversizedLine.endOffset,
                            heightPx = oversizedLine.heightPx.coerceAtLeast(1),
                            continuesFromPreviousPage = lineIndex > 0,
                            continuesOnNextPage = lineIndex + 1 < block.lines.size,
                            oversizedAtomicBlock = true
                        )
                        used += oversizedLine.heightPx.coerceAtLeast(1)
                        lineIndex++
                        flush()
                        pageStartLine = block.sourceLine
                        continue
                    }

                    val first = block.lines[lineIndex]
                    val last = block.lines[end - 1]
                    val hasPrevious = lineIndex > 0
                    val hasNext = end < block.lines.size
                    if (hasPrevious && fragments.isEmpty()) pageStartLine = block.sourceLine
                    if (fragments.isNotEmpty()) used += gap
                    val oversizedFragment = fragmentHeight > pageHeight
                    fragments += ReadestBlockFragment(
                        sourceLine = block.sourceLine,
                        kind = block.kind,
                        firstLineIndex = lineIndex,
                        endLineIndexExclusive = end,
                        startOffset = first.startOffset,
                        endOffset = last.endOffset,
                        heightPx = fragmentHeight,
                        continuesFromPreviousPage = hasPrevious,
                        continuesOnNextPage = hasNext,
                        oversizedAtomicBlock = oversizedFragment
                    )
                    used += fragmentHeight
                    lineIndex = end
                    // A measured line (plus its required block insets) can be
                    // taller than a whole page. Keep that fragment intact and
                    // isolate it, rather than allowing following content to be
                    // packed underneath an already-overflowing fragment.
                    if (hasNext || oversizedFragment) {
                        flush()
                        pageStartLine = block.sourceLine
                    }
                }
            } else {
                val blockHeight = block.measuredHeightPx.coerceAtLeast(1)
                val gap = if (fragments.isEmpty()) 0 else paragraphGapPx.coerceAtLeast(0)
                if (fragments.isNotEmpty() && used + gap + blockHeight > pageHeight) {
                    flush()
                    pageStartLine = block.sourceLine
                }
                val oversized = blockHeight > pageHeight
                val actualGap = if (fragments.isEmpty()) 0 else gap
                used += actualGap
                fragments += ReadestBlockFragment(
                    sourceLine = block.sourceLine,
                    kind = block.kind,
                    heightPx = blockHeight,
                    oversizedAtomicBlock = oversized
                )
                used += blockHeight
                if (oversized) {
                    // Do not clip or silently split a complex block. Isolate it
                    // on its own page and let the renderer choose an explicit
                    // continuation presentation in the next implementation step.
                    flush()
                    pageStartLine = blocks.getOrNull(blockIndex + 1)?.sourceLine ?: block.sourceLine
                }
            }
        }
        flush()
        return pages
    }
}
