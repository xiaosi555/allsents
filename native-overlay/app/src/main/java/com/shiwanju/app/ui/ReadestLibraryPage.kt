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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private data class ReadestBook(val uri: String, val title: String, val format: String, val addedAt: Long)
private fun readestPrefs(context: Context) = context.getSharedPreferences("readest_library_v1", Context.MODE_PRIVATE)
private fun readestLoadBooks(context: Context): List<ReadestBook> = runCatching {
    val array = JSONArray(readestPrefs(context).getString("books", "[]") ?: "[]")
    (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val uri = item.optString("uri")
        if (uri.isBlank()) null else ReadestBook(uri, item.optString("title", "未命名文档"), item.optString("format", "MD"), item.optLong("addedAt"))
    }
}.getOrDefault(emptyList())
private fun readestSaveBooks(context: Context, books: List<ReadestBook>) {
    val array = JSONArray()
    books.forEach { array.put(JSONObject().put("uri", it.uri).put("title", it.title).put("format", it.format).put("addedAt", it.addedAt)) }
    readestPrefs(context).edit().putString("books", array.toString()).apply()
}

/** Independent Readest entry. It owns separate storage and never calls legacy Reader pages. */
@Composable
fun ReadestLibraryPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var books by remember { mutableStateOf(readestLoadBooks(context)) }
    var selected by remember { mutableStateOf<ReadestBook?>(null) }
    var query by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf("") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: (uri.lastPathSegment ?: "未命名文档")
            val ext = name.substringAfterLast('.', "").lowercase()
            require(ext in setOf("md", "markdown", "txt")) { "当前阶段支持 Markdown 和 TXT；EPUB/PDF 尚未接入" }
            books = (books.filterNot { it.uri == uri.toString() } + ReadestBook(uri.toString(), name.substringBeforeLast('.', name), if (ext == "txt") "TXT" else "MD", System.currentTimeMillis())).sortedByDescending { it.addedAt }
            readestSaveBooks(context, books)
            importError = ""
        }.onFailure { importError = it.message ?: "导入失败" }
    }
    BackHandler(enabled = selected != null) { selected = null }
    BackHandler(enabled = selected == null) { onBack() }

    if (selected != null) {
        val book = selected!!
        var body by remember(book.uri) { mutableStateOf<String?>(null) }
        var loadError by remember(book.uri) { mutableStateOf("") }
        var fontSize by remember(book.uri) { mutableFloatStateOf(18f) }
        var dark by remember(book.uri) { mutableStateOf(false) }
        LaunchedEffect(book.uri) {
            body = null
            runCatching { context.contentResolver.openInputStream(Uri.parse(book.uri))?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("无法读取文档") }
                .onSuccess { body = it }.onFailure { loadError = it.message ?: "读取失败" }
        }
        if (body == null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                if (loadError.isBlank()) CircularProgressIndicator() else Text(loadError, color = MaterialTheme.colorScheme.error)
            }
        } else {
            val bg = if (dark) Color(0xFF17191D) else Color(0xFFFAF9F6)
            val fg = if (dark) Color(0xFFE8E8E8) else Color(0xFF252525)
            Column(Modifier.fillMaxSize().background(bg).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = null }) { Icon(Icons.Outlined.ArrowBack, "返回", tint = fg) }
                    Text(book.title, Modifier.weight(1f), color = fg, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { fontSize = (fontSize - 1f).coerceAtLeast(12f) }) { Icon(Icons.Outlined.Remove, "缩小", tint = fg) }
                    IconButton(onClick = { fontSize = (fontSize + 1f).coerceAtMost(32f) }) { Icon(Icons.Outlined.Add, "放大", tint = fg) }
                    IconButton(onClick = { dark = !dark }) { Icon(Icons.Outlined.DarkMode, "切换主题", tint = fg) }
                }
                HorizontalDivider(color = fg.copy(alpha = .12f))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 26.dp, vertical = 30.dp)) {
                    item { Text(book.title, color = fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp, modifier = Modifier.padding(bottom = 28.dp)) }
                    items(body!!.lines()) { line ->
                        if (line.isBlank()) Spacer(Modifier.height(12.dp))
                        else Text(line.trimStart('#', ' ', '-', '*'), color = fg, fontSize = fontSize.sp, lineHeight = (fontSize * 1.75f).sp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Readest · " + book.format, color = fg.copy(alpha = .55f), fontSize = 11.sp)
                    Text("基础阅读界面", color = fg.copy(alpha = .55f), fontSize = 11.sp)
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回") }
            Text("Readest", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) { Icon(Icons.Outlined.Add, "导入书籍") }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), placeholder = { Text("搜索书籍") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("书库", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("${books.size} 本 · 独立于旧版 Reader", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) { Icon(Icons.Outlined.FileOpen, null); Spacer(Modifier.width(6.dp)); Text("导入") }
        }
        if (importError.isNotBlank()) Text(importError, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error)
        val visible = books.filter { it.title.contains(query, true) }
        if (visible.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f), RoundedCornerShape(24.dp)).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.MenuBook, null, modifier = Modifier.size(58.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text(if (query.isBlank()) "开始建立你的书库" else "没有找到书籍", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("导入 Markdown 或 TXT 文档，进入独立的 Readest 阅读界面。", Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) { Text("导入文档") }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.uri }) { book ->
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).clickable { selected = book }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(book.format + " · 本地文档", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
