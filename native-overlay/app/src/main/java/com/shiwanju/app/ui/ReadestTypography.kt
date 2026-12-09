package com.shiwanju.app.ui

/** Shared typography metrics for all reflowable Readest content. */
internal data class ReadestTypographyMetrics(
    val bodyFontSize: Float,
    val bodyLineHeight: Float,
    val paragraphGapDp: Float,
    val quoteGapDp: Float,
    val listGapDp: Float,
    val tableGapDp: Float
) {
    fun headingFontSize(level: Int): Float = when (level) {
        1 -> (bodyFontSize + 11f).coerceAtMost(38f)
        2 -> (bodyFontSize + 7f).coerceAtMost(34f)
        3 -> (bodyFontSize + 4f).coerceAtMost(30f)
        else -> (bodyFontSize + 1f).coerceAtMost(27f)
    }.coerceIn(10f, 52f)

    fun headingTopGap(level: Int): Float = if (level == 1) 26f else 19f

    companion object {
        fun from(fontSize: Float, lineSpacing: Float) = ReadestTypographyMetrics(
            bodyFontSize = fontSize,
            bodyLineHeight = fontSize * lineSpacing,
            paragraphGapDp = 10f,
            quoteGapDp = 10f,
            listGapDp = 10f,
            tableGapDp = 12f
        )
    }
}
