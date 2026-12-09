package com.shiwanju.app.ui

/**
 * Format-neutral block types consumed by the Readest reflowable document renderer.
 * Parsing and rendering may evolve independently while retaining source line anchors.
 */
internal enum class ReadestBlockType {
    PARAGRAPH, HEADING, QUOTE, BULLET, NUMBERED, CODE, RULE, TABLE, IMAGE
}

/**
 * A normalized semantic block produced from Markdown-like imported content.
 *
 * [line] is the source line anchor used by pagination and navigation. The model
 * deliberately contains no Compose types so it can be reused by import and
 * pagination code without depending on the UI layer.
 */
internal data class ReadestMarkdownBlock(
    val line: Int,
    val type: ReadestBlockType,
    val text: String = "",
    val level: Int = 0,
    val rows: List<List<String>> = emptyList(),
    val depth: Int = 0,
    val imagePath: String? = null,
    val textAlign: String? = null,
    val fontScale: Float = 1f,
    val lineHeightScale: Float = 1f,
    val marginTopDp: Float = 0f,
    val marginBottomDp: Float = 0f,
    val textColor: String? = null,
    val fontFamilyName: String? = null,
    val fontFilePath: String? = null
)
