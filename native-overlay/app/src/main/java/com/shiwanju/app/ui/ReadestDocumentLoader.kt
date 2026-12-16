package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri

/**
 * Result of opening a source document.
 *
 * The reflow reader receives a normalized text-flow representation, while
 * formats that have a native browser renderer keep a separate untouched source
 * representation. This mirrors Readest's DocumentLoader contract: format
 * detection/dispatch happens once and rendering capability is explicit.
 */
internal data class ReadestLoadedDocument(
    val readingContent: String,
    val originalHtml: String? = null,
    val originalFormat: String? = null
) {
    val canOpenOriginal: Boolean
        get() = !originalHtml.isNullOrBlank() &&
            (originalFormat == "HTML" || originalFormat == "MD")
}

internal object ReadestDocumentLoader {
    private val nativeWebFormats = setOf("html", "htm", "xhtml", "md", "markdown")

    /**
     * Opens a document through its format adapter. MD and HTML retain a
     * separate source-rendered view; all other supported formats use the
     * existing format-specific extraction/conversion adapter.
     *
     * The source file is never rewritten. Original mode is offered only when
     * this loader has produced a real renderer payload for that format.
     */
    fun open(context: Context, uri: Uri, format: String): ReadestLoadedDocument {
        val normalizedFormat = format.trim().removePrefix(".").lowercase()
        require(normalizedFormat.isNotBlank()) { "无法识别文档格式。" }

        val originalSource = if (normalizedFormat in nativeWebFormats) {
            ReadestImportParser.readOriginalSource(context, uri)
        } else {
            null
        }

        val readingContent = if (originalSource != null && normalizedFormat in nativeWebFormats) {
            ReadestImportParser.readTextSource(originalSource, normalizedFormat)
        } else {
            ReadestImportParser.read(context, uri, normalizedFormat)
        }
        val originalHtml = when (normalizedFormat) {
            "html", "htm", "xhtml" -> originalSource
            "md", "markdown" -> originalSource?.let(::renderReadestMarkdownHtml)
            else -> null
        }

        return ReadestLoadedDocument(
            readingContent = readingContent,
            originalHtml = originalHtml,
            originalFormat = when (normalizedFormat) {
                "html", "htm", "xhtml" -> "HTML"
                "md", "markdown" -> "MD"
                else -> null
            }
        )
    }
}
