package com.shiwanju.app.ui

/**
 * Lightweight source index for large reflowable documents.
 *
 * Blocks remain in source order, but lookups first locate a bounded chunk and
 * then search only inside that chunk. This is the first layer of the reader's
 * chunked document engine; rendering virtualization is wired in subsequent
 * steps so selection, TOC anchors and persisted positions can keep using the
 * same source-line coordinates.
 */
internal class ReadestDocumentChunkIndex(
    private val blocks: List<ReadestMarkdownBlock>,
    chunkSizeChars: Int = DEFAULT_CHUNK_SIZE_CHARS,
    chunkThresholdChars: Int = DEFAULT_CHUNK_THRESHOLD_CHARS
) {
    internal data class Chunk(
        val firstBlockIndex: Int,
        val endBlockIndexExclusive: Int,
        val firstSourceLine: Int,
        val lastSourceLine: Int,
        val estimatedChars: Int
    )

    val chunks: List<Chunk>

    init {
        val safeChunkSize = chunkSizeChars.coerceAtLeast(1)
        val totalChars = blocks.sumOf(::estimateBlockChars)
        if (blocks.isEmpty()) {
            chunks = emptyList()
        } else if (totalChars <= chunkThresholdChars.coerceAtLeast(0)) {
            chunks = listOf(
                Chunk(0, blocks.size, blocks.first().line, blocks.last().line, totalChars)
            )
        } else {
            val built = ArrayList<Chunk>()
            var start = 0
            var weight = 0
            for (index in blocks.indices) {
                val blockWeight = estimateBlockChars(blocks[index])
                if (index > start && weight + blockWeight > safeChunkSize) {
                    built += Chunk(
                        start, index, blocks[start].line, blocks[index - 1].line, weight
                    )
                    start = index
                    weight = 0
                }
                weight += blockWeight
            }
            if (start < blocks.size) {
                built += Chunk(
                    start, blocks.size, blocks[start].line, blocks.last().line, weight
                )
            }
            chunks = built
        }
    }

    fun findBlockAtLine(sourceLine: Int): ReadestMarkdownBlock? {
        val chunk = findChunk(sourceLine) ?: return null
        val index = lowerBoundBlock(chunk.firstBlockIndex, chunk.endBlockIndexExclusive, sourceLine)
        return blocks.getOrNull(index)?.takeIf { it.line == sourceLine }
    }

    fun findBlockAtOrAfter(sourceLine: Int): ReadestMarkdownBlock? {
        val chunk = findChunk(sourceLine) ?: return null
        val index = lowerBoundBlock(chunk.firstBlockIndex, chunk.endBlockIndexExclusive, sourceLine)
        return blocks.getOrNull(index)
            ?: blocks.getOrNull(chunk.endBlockIndexExclusive)
    }

    fun findBlockIndexAtOrAfter(sourceLine: Int): Int {
        val chunk = findChunk(sourceLine) ?: return -1
        return lowerBoundBlock(chunk.firstBlockIndex, chunk.endBlockIndexExclusive, sourceLine)
            .takeIf { it < blocks.size } ?: -1
    }

    private fun findChunk(sourceLine: Int): Chunk? {
        if (chunks.isEmpty()) return null
        var low = 0
        var high = chunks.lastIndex
        while (low <= high) {
            val middle = (low + high) ushr 1
            val chunk = chunks[middle]
            when {
                sourceLine < chunk.firstSourceLine -> high = middle - 1
                sourceLine > chunk.lastSourceLine -> low = middle + 1
                else -> return chunk
            }
        }
        return chunks.getOrNull(low.coerceAtMost(chunks.lastIndex))
    }

    private fun lowerBoundBlock(start: Int, end: Int, sourceLine: Int): Int {
        var low = start
        var high = end
        while (low < high) {
            val middle = (low + high) ushr 1
            if (blocks[middle].line < sourceLine) low = middle + 1 else high = middle
        }
        return low
    }

    private fun estimateBlockChars(block: ReadestMarkdownBlock): Int {
        val textChars = block.text.length
        val tableChars = block.rows.sumOf { row -> row.sumOf { it.length } }
        return (textChars + tableChars + 64).coerceAtLeast(1)
    }

    private companion object {
        const val DEFAULT_CHUNK_THRESHOLD_CHARS = 512 * 1024
        const val DEFAULT_CHUNK_SIZE_CHARS = 256 * 1024
    }
}
