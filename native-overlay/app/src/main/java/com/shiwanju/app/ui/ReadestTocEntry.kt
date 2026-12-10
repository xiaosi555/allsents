package com.shiwanju.app.ui

/**
 * Stable navigation record for a heading in a reflowable Readest document.
 *
 * The first three properties intentionally mirror the former Triple shape so
 * existing navigation and panel code can keep destructuring line/level/title.
 */
internal data class ReadestTocEntry(
    val sourceLine: Int,
    val level: Int,
    val title: String,
    val blockIndex: Int,
    val sourceHref: String? = null,
    val anchorId: String = createAnchorId(sourceLine, level, title, sourceHref)
) {
    // Compatibility accessors for call sites that previously used Triple.
    val first: Int get() = sourceLine
    val second: Int get() = level
    val third: String get() = title

    companion object {
        private fun createAnchorId(line: Int, level: Int, title: String, sourceHref: String?): String {
            val normalized = title.trim().lowercase().replace(Regex("\\s+"), " ")
            val sourceIdentity = sourceHref.orEmpty()
            return "toc-" + line + "-" + level + "-" +
                (normalized + "|" + sourceIdentity).hashCode().toUInt().toString(16)
        }
    }
}
