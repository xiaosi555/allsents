package com.shiwanju.app.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
fun ReadestLibraryPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var books by remember { mutableStateOf(ReadestLocalStore.loadBooks(context)) }
    var selectedBook by remember { mutableStateOf<ReadestBook?>(null) }
    var requestedPosition by remember { mutableStateOf<Int?>(null) }
    var requestedPage by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("readest_library", android.content.Context.MODE_PRIVATE)
        val requestedUri = prefs.getString("open_book_uri", null)
        if (!requestedUri.isNullOrBlank()) {
            selectedBook = books.firstOrNull { it.uri == requestedUri }
            requestedPosition = if (selectedBook != null) prefs.getInt("open_book_position", -1).takeIf { it >= 0 } else null
            requestedPage = if (selectedBook != null) prefs.getInt("open_book_page", -1).takeIf { it >= 0 } else null
            prefs.edit().remove("open_book_uri").remove("open_book_position").remove("open_book_page").apply()
        }
    }
    var showOfficialPage by remember { mutableStateOf(false) }
    var body by remember { mutableStateOf<String?>(null) }
    var originalHtml by remember { mutableStateOf<String?>(null) }
    var originalFormat by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf("") }

    val importScope = rememberCoroutineScope()
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            importScope.launch {
                val (imported, failures) = withContext(Dispatchers.IO) {
                    val imported = mutableListOf<ReadestBook>()
                    val failures = mutableListOf<String>()
                    uris.forEach { uri ->
                        runCatching {
                            runCatching {
                                context.contentResolver.takePersistableUriPermission(
                                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                            val displayName = context.contentResolver.query(
                                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                            )?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            } ?: (uri.lastPathSegment ?: "未命名文档")
                            val supportedExtensions = setOf(
                                "md", "markdown", "txt", "html", "htm", "xhtml", "mht", "mhtml",
                                "epub", "epub3", "docx", "rtf", "fb2", "fbz", "mobi", "azw", "azw3", "prc", "pdf", "cbz", "zip"
                            )
                            // Providers may expose a missing/generic extension. Prefer a
                            // recognized filename extension, then fall back to MIME type.
                            // Strip duplicate-download suffixes such as "book.epub (1)".
                            val fileExtension = displayName
                                .replace(Regex("(?i)\\s*\\(\\d+\\)$"), "")
                                .substringAfterLast('.', "")
                                .lowercase()
                            val mimeExtension = when (context.contentResolver.getType(uri)?.substringBefore(';')?.trim()?.lowercase()) {
                                "text/html", "application/xhtml+xml" -> "html"
                                "text/markdown" -> "markdown"
                                "application/epub+zip", "application/x-epub+zip" -> "epub"
                                "application/x-markdown", "text/x-markdown" -> "markdown"
                                "message/rfc822", "application/x-mimearchive" -> "mhtml"
                                "application/rtf", "text/rtf" -> "rtf"
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
                                "text/plain" -> "txt"
                                "application/x-fictionbook+xml" -> "fb2"
                                "application/x-zip-compressed-fb2" -> "fbz"
                                "application/vnd.comicbook+zip", "application/x-cbz" -> "cbz"
                                "application/pdf" -> "pdf"
                                "application/x-mobipocket-ebook" -> "mobi"
                                "application/vnd.amazon.ebook" -> "azw"
                                "application/vnd.amazon.mobi8-ebook", "application/x-mobi8-ebook" -> "azw3"
                                "application/zip", "application/x-zip-compressed" -> "zip"
                                else -> ""
                            }
                            val extension = fileExtension.takeIf { it in supportedExtensions } ?: mimeExtension
                            val resolvedExtension = when {
                                extension == "zip" -> ReadestImportParser.detectZipFormat(context, uri)
                                extension == "epub3" -> "epub"
                                // Some cloud/document providers return application/octet-stream
                                // and omit the filename suffix. Recover EPUB/FBZ/CBZ from the
                                // ZIP container instead of rejecting a valid selected book.
                                extension.isBlank() -> runCatching {
                                    ReadestImportParser.detectZipFormat(context, uri)
                                }.getOrDefault("")
                                else -> extension
                            }
                            require(resolvedExtension in supportedExtensions - "zip") {
                                "$displayName：支持 TXT、Markdown、HTML/MHT、EPUB、DOCX、RTF、FB2/FBZ、MOBI/AZW/AZW3、PDF、CBZ。"
                            }
                            val cleanDisplayName = displayName.replace(Regex("(?i)\\s*\\(\\d+\\)$"), "")
                            val bookMetadata = ReadestImportParser.readBookMetadata(context, uri, resolvedExtension)
                            imported += ReadestBook(
                                uri = uri.toString(),
                                title = bookMetadata.title.ifBlank { cleanDisplayName.substringBeforeLast('.', cleanDisplayName) },
                                format = resolvedExtension.uppercase(),
                                addedAt = System.currentTimeMillis() + imported.size,
                                author = bookMetadata.author,
                                coverPath = bookMetadata.coverPath
                            )
                        }.onFailure { failures += it.message ?: "文件导入失败" }
                    }
                    imported to failures
                }
                if (imported.isNotEmpty()) {
                    val existing = books.filterNot { old -> imported.any { it.uri == old.uri } }
                    books = (existing + imported).sortedByDescending { it.addedAt }
                    ReadestLocalStore.saveBooks(context, books)
                }
                importError = when {
                    failures.isEmpty() -> ""
                    imported.isEmpty() -> failures.take(3).joinToString("\n")
                    else -> "已导入 ${imported.size} 个文件；另有 ${failures.size} 个文件未导入。\n" + failures.take(2).joinToString("\n")
                }
            }
        }
    }

    BackHandler(enabled = selectedBook == null && !showOfficialPage) { onBack() }
    BackHandler(enabled = selectedBook != null) { selectedBook = null }

    if (showOfficialPage && selectedBook == null) {
        OfficialAccountPage(onBack = { showOfficialPage = false })
        return
    }

    val currentBook = selectedBook
    LaunchedEffect(currentBook?.uri) {
        body = null
        originalHtml = null
        originalFormat = null
        loadError = ""
        if (currentBook != null && currentBook.format !in setOf("PDF", "CBZ")) {
            // EPUB first-paint path: show the first spine chapter as soon as it
            // has been decoded, then continue with the complete document off the
            // UI thread. Other formats keep their existing single-pass loader.
            if (currentBook.format.equals("EPUB", ignoreCase = true)) {
                val preview = runCatching {
                    withContext(Dispatchers.IO) {
                        ReadestDocumentLoader.openInitial(
                            context,
                            Uri.parse(currentBook.uri),
                            currentBook.format
                        )
                    }
                }.getOrNull()
                if (preview != null) body = preview.readingContent
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    ReadestDocumentLoader.open(
                        context,
                        Uri.parse(currentBook.uri),
                        currentBook.format
                    )
                }
            }.onSuccess { document ->
                body = document.readingContent
                originalHtml = document.originalHtml
                originalFormat = document.originalFormat
            }.onFailure { loadError = it.message ?: "文档读取失败" }
        }
    }

    if (currentBook != null) {
        // Keep the opening/loading surface on the exact same saved reading theme
        // as the reader itself; MaterialTheme's app-level default may be black.
        val loadingPalette = readestThemePalette(
            normalizeReadestTheme(ReadestLocalStore.theme(context, currentBook.uri)),
            isSystemInDarkTheme()
        )
        if (currentBook.format in setOf("PDF", "CBZ")) {
            ReadestFixedLayoutScreen(title = currentBook.title, uri = currentBook.uri, format = currentBook.format, initialPage = requestedPage, onBack = { selectedBook = null; requestedPosition = null; requestedPage = null })
            return
        }
        val content = body
        if (content == null) {
            Box(
                Modifier.fillMaxSize().background(loadingPalette.background),
                contentAlignment = Alignment.Center
            ) {
                if (loadError.isBlank()) {
                    CircularProgressIndicator(color = loadingPalette.accent)
                } else {
                    Text(loadError, color = loadingPalette.foreground)
                }
            }
        } else {
            ReadestReaderScreen(
                bookTitle = currentBook.title,
                bookContent = content,
                bookUri = currentBook.uri,
                bookFormat = currentBook.format,
                bookAuthor = currentBook.author,
                bookCoverPath = currentBook.coverPath,
                originalHtml = originalHtml,
                originalFormat = originalFormat,
                initialPosition = requestedPosition,
                onBack = { selectedBook = null; requestedPosition = null; requestedPage = null }
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        ReadestLibraryScreen(
            books = books,
            onImport = { importer.launch(arrayOf("*/*")) },
            onOpen = { book ->
                requestedPosition = null
                requestedPage = null
                selectedBook = book
                ReadestLocalStore.markOpened(context, book.uri)
                books = ReadestLocalStore.loadBooks(context)
            },
            onRemove = { book ->
                ReadestLocalStore.removeBook(context, book.uri)
                books = ReadestLocalStore.loadBooks(context)
            },
            onUpdateBooks = { updated ->
                ReadestLocalStore.saveBooks(context, updated)
                books = ReadestLocalStore.loadBooks(context)
            },
            onOpenOfficial = { showOfficialPage = true }
        )
        if (importError.isNotBlank()) {
            Text(importError, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.error)
        }
    }
}
