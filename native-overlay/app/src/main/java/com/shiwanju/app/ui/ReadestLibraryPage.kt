package com.shiwanju.app.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun ReadestLibraryPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var books by remember { mutableStateOf(ReadestLocalStore.loadBooks(context)) }
    var selectedBook by remember { mutableStateOf<ReadestBook?>(null) }
    var body by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf("") }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: (uri.lastPathSegment ?: "未命名文档")
            val extension = displayName.substringAfterLast('.', "").lowercase()
            require(extension in setOf("md", "markdown", "txt")) {
                "当前版本支持 Markdown 和 TXT；EPUB/PDF 阅读引擎尚未接入。"
            }
            val book = ReadestBook(
                uri.toString(), displayName.substringBeforeLast('.', displayName),
                if (extension == "txt") "TXT" else "MD", System.currentTimeMillis()
            )
            books = (books.filterNot { it.uri == book.uri } + book).sortedByDescending { it.addedAt }
            ReadestLocalStore.saveBooks(context, books)
            importError = ""
        }.onFailure { importError = it.message ?: "导入失败" }
    }

    BackHandler(enabled = selectedBook == null) { onBack() }
    BackHandler(enabled = selectedBook != null) { selectedBook = null }

    val currentBook = selectedBook
    LaunchedEffect(currentBook?.uri) {
        body = null
        loadError = ""
        if (currentBook != null) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(currentBook.uri))
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("无法读取该文档")
            }.onSuccess { body = it }.onFailure { loadError = it.message ?: "文档读取失败" }
        }
    }

    if (currentBook != null) {
        val content = body
        if (content == null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                if (loadError.isBlank()) CircularProgressIndicator()
                else Text(loadError, color = MaterialTheme.colorScheme.error)
            }
        } else {
            ReadestReaderScreen(
                bookTitle = currentBook.title,
                bookContent = content,
                bookUri = currentBook.uri,
                onBack = { selectedBook = null }
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        ReadestLibraryScreen(
            books = books,
            onImport = { importer.launch(arrayOf("*/*")) },
            onOpen = { book ->
                selectedBook = book
                ReadestLocalStore.markOpened(context, book.uri)
                books = ReadestLocalStore.loadBooks(context)
            },
            onRemove = { book ->
                ReadestLocalStore.removeBook(context, book.uri)
                books = ReadestLocalStore.loadBooks(context)
            }
        )
        if (importError.isNotBlank()) {
            Text(importError, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.error)
        }
    }
}
