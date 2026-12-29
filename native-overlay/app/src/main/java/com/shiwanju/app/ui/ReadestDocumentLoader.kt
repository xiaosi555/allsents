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
     * Fast first-paint path for EPUB: decode the first spine chapter only.
     * ReadestLibraryPage follows this with [open] in the background, so the
     * complete document still replaces this preview before normal use continues.
     */
    fun openInitial(context: Context, uri: Uri, format: String): ReadestLoadedDocument? {
        val normalizedFormat = normalizeFormat(format)
        if (normalizedFormat == "epub") {
            val cacheBase = documentCacheBase(context, uri, normalizedFormat)
            val fullTextCache = java.io.File(cacheBase.parentFile, cacheBase.name + ".text")
            // A warm full-document cache is already faster than rebuilding a
            // one-chapter preview; let the normal cache path handle that case.
            if (fullTextCache.isFile && fullTextCache.length() <= MAX_CACHED_TEXT_BYTES) return null
            return ReadestLoadedDocument(
                readingContent = ReadestImportParser.readEpubFirstChapter(context, uri)
            )
        }
        return null
    }

    /**
     * Reads one EPUB spine chapter without converting the remaining chapters.
     * The parser reuses the staged archive cache across chapter requests.
     */
    fun openEpubChapter(context: Context, uri: Uri, chapterIndex: Int): String {
        return ReadestImportParser.readEpubChapter(context, uri, chapterIndex)
    }

    /**
     * Opens a document through its format adapter. MD and HTML retain a
     * separate source-rendered view; all other supported formats use the
     * existing format-specific extraction/conversion adapter.
     *
     * The source file is never rewritten. Original mode is offered only when
     * this loader has produced a real renderer payload for that format.
     */
    fun open(context: Context, uri: Uri, format: String): ReadestLoadedDocument {
        val normalizedFormat = normalizeFormat(format)
        require(normalizedFormat.isNotBlank()) { "无法识别文档格式。" }

        val originalFormat = when (normalizedFormat) {
            "html", "htm", "xhtml" -> "HTML"
            "md", "markdown" -> "MD"
            else -> null
        }
        val cacheBase = documentCacheBase(context, uri, normalizedFormat)
        val readingCache = java.io.File(cacheBase.parentFile, cacheBase.name + ".text")
        val originalCache = java.io.File(cacheBase.parentFile, cacheBase.name + ".source")
        val cacheable = normalizedFormat !in setOf("pdf", "cbz")

        // The initial decode still runs once, but reopening an unchanged book no
        // longer repeats archive inflation, MOBI record decoding or HTML cleanup.
        if (cacheable && readingCache.isFile &&
            readingCache.length() <= MAX_CACHED_TEXT_BYTES &&
            (originalFormat == null || originalCache.isFile &&
                originalCache.length() <= MAX_CACHED_SOURCE_BYTES)
        ) {
            val readingContent = readingCache.readText(Charsets.UTF_8)
            val originalSource = if (originalFormat != null) originalCache.readText(Charsets.UTF_8) else null
            val originalHtml = when (normalizedFormat) {
                "html", "htm", "xhtml" -> originalSource
                "md", "markdown" -> originalSource?.let(::renderReadestMarkdownHtml)
                else -> null
            }
            return ReadestLoadedDocument(readingContent, originalHtml, originalFormat)
        }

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

        if (cacheable && readingContent.toByteArray(Charsets.UTF_8).size <= MAX_CACHED_TEXT_BYTES &&
            (originalSource == null || originalSource.toByteArray(Charsets.UTF_8).size <= MAX_CACHED_SOURCE_BYTES)
        ) {
            runCatching {
                cacheBase.parentFile?.mkdirs()
                writeCacheAtomically(readingCache, readingContent)
                if (originalSource != null) writeCacheAtomically(originalCache, originalSource)
            }
        }

        return ReadestLoadedDocument(readingContent, originalHtml, originalFormat)
    }

    private fun normalizeFormat(format: String): String {
        val extension = format.trim().removePrefix(".").lowercase()
        return when (extension) {
            "epub3" -> "epub"
            else -> extension
        }
    }

    private fun documentCacheBase(context: Context, uri: Uri, format: String): java.io.File {
        val sourceVersion = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE, android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null, null, null
            )?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (cursor.moveToFirst()) {
                    "${if (sizeIndex >= 0) cursor.getLong(sizeIndex) else -1L}:" +
                        "${if (modifiedIndex >= 0) cursor.getLong(modifiedIndex) else -1L}"
                } else "unknown"
            } ?: "unknown"
        }.getOrDefault("unknown")
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("${uri}|${format}|${sourceVersion}".toByteArray(Charsets.UTF_8))
            .take(16).joinToString("") { "%02x".format(it) }
        return java.io.File(context.cacheDir, "readest_documents/$digest")
    }

    private fun writeCacheAtomically(target: java.io.File, content: String) {
        val temporary = java.io.File(target.parentFile, target.name + ".tmp")
        temporary.writeText(content, Charsets.UTF_8)
        if (target.exists()) target.delete()
        check(temporary.renameTo(target)) { "无法保存阅读缓存。" }
    }

    private const val MAX_CACHED_TEXT_BYTES = 16L * 1024 * 1024
    private const val MAX_CACHED_SOURCE_BYTES = 8L * 1024 * 1024
}
