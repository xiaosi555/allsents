package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private data class ReaderLocalBook(
    val uri: String,
    val title: String,
    val format: String,
    val addedAt: Long
)

private fun readerBookPrefs(context: Context) =
    context.getSharedPreferences("reader_library_v1", Context.MODE_PRIVATE)

private fun loadReaderBooks(context: Context): List<ReaderLocalBook> {
    val raw = readerBookPrefs(context).getString("books", "[]") ?: "[]"
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val uri = item.optString("uri")
            if (uri.isBlank()) null else ReaderLocalBook(
                uri = uri,
                title = item.optString("title", "未命名文档"),
                format = item.optString("format", "MD"),
                addedAt = item.optLong("addedAt")
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveReaderBooks(context: Context, books: List<ReaderLocalBook>) {
    val array = JSONArray()
    books.forEach { book ->
        array.put(JSONObject().put("uri", book.uri).put("title", book.title)
            .put("format", book.format).put("addedAt", book.addedAt))
    }
    readerBookPrefs(context).edit().putString("books", array.toString()).apply()
}

private fun displayReaderFileName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment ?: "未命名文档")
}

@Composable
fun ReaderLibraryPage(
    onBack: () -> Unit,
    onOpenMarkdown: () -> Unit,
    onOpenReadingDemo: () -> Unit
) {
    val context = LocalContext.current
    var books by remember { mutableStateOf(loadReaderBooks(context)) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var listMode by remember { mutableStateOf(false) }
    var selectedBook by remember { mutableStateOf<ReaderLocalBook?>(null) }
    var importError by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val name = displayReaderFileName(context, uri)
                val extension = name.substringAfterLast('.', "").lowercase()
                require(extension in setOf("md", "markdown", "txt")) { "当前先支持导入 .md、.markdown 和 .txt 文件" }
                val format = if (extension == "txt") "TXT" else "MD"
                val updated = books.filterNot { it.uri == uri.toString() } +
                    ReaderLocalBook(uri.toString(), name.substringBeforeLast('.', name), format, System.currentTimeMillis())
                books = updated.sortedByDescending { it.addedAt }
                saveReaderBooks(context, books)
                importError = ""
            }.onFailure {
                importError = it.message ?: "导入失败，请检查文件权限或格式"
            }
        }
    }

    BackHandler(enabled = selectedBook != null) { selectedBook = null }
    BackHandler(enabled = selectedBook == null, onBack = onBack)

    if (selectedBook != null) {
        val book = selectedBook!!
        var body by remember(book.uri) { mutableStateOf<String?>(null) }
        var loadError by remember(book.uri) { mutableStateOf("") }
        LaunchedEffect(book.uri) {
            body = null
            loadError = ""
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(book.uri))?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("无法读取该文件")
            }.onSuccess { body = it }.onFailure { loadError = it.message ?: "文件读取失败" }
        }
        if (body != null) {
            ReaderReadingPage(
                onBack = { selectedBook = null },
                bookTitle = book.title,
                bookContent = body!!,
                bookKey = book.uri
            )
        } else {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                if (loadError.isBlank()) CircularProgressIndicator()
                else {
                    Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(loadError, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { selectedBook = null }) { Text("返回书库") }
                }
            }
        }
        return
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回") }
            Text("Reader", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { searchOpen = !searchOpen; query = "" }) {
                Icon(Icons.Outlined.Search, contentDescription = "搜索书籍")
            }
            IconButton(onClick = { listMode = !listMode }) {
                Icon(if (listMode) Icons.Outlined.GridView else Icons.Outlined.ViewList, contentDescription = "切换视图")
            }
        }
        if (searchOpen) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                singleLine = true, placeholder = { Text("搜索书名") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "清除") } },
                shape = RoundedCornerShape(14.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("我的书库", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("${books.size} 本本地书籍 · MD / TXT", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { importLauncher.launch(arrayOf("text/*", "application/octet-stream")) }) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(5.dp))
                Text("导入书籍")
            }
        }
        if (importError.isNotBlank()) {
            Text(importError, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        val visibleBooks = books.filter { it.title.contains(query, ignoreCase = true) }
        if (visibleBooks.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(20.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), RoundedCornerShape(22.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(16.dp))
                Text(if (query.isBlank()) "书库还是空的" else "没有找到相关书籍", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("选择本地 .md、.markdown 或 .txt 文件，导入后即可在 Reader 中阅读。", Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { importLauncher.launch(arrayOf("text/*", "application/octet-stream")) }) { Text("选择文件导入") }
                TextButton(onClick = onOpenMarkdown) { Text("打开旧版 Markdown 管理页") }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleBooks, key = { it.uri }) { book ->
                    Row(
                        Modifier.fillMaxWidth().clickable { selectedBook = book }
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(58.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                            Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${book.format} · 本地文档", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            books = books.filterNot { it.uri == book.uri }
                            saveReaderBooks(context, books)
                        }) { Icon(Icons.Outlined.DeleteOutline, "从书库移除", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
