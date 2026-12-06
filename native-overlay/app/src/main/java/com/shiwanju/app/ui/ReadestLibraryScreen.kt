package com.shiwanju.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReadestLibraryScreen(
    books: List<ReadestBook>,
    onImport: () -> Unit,
    onOpen: (ReadestBook) -> Unit,
    onRemove: (ReadestBook) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var gridMode by remember { mutableStateOf(true) }
    var sortMode by remember { mutableStateOf("最近阅读") }
    var sortMenu by remember { mutableStateOf(false) }
    var headerMenu by remember { mutableStateOf(false) }
    var shelfFilter by remember { mutableStateOf("全部") }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingRemoval by remember { mutableStateOf<List<ReadestBook>>(emptyList()) }
    var itemMenuBook by remember { mutableStateOf<ReadestBook?>(null) }
    val selectionMode = selectedUris.isNotEmpty()

    val filtered = remember(books, query, sortMode, shelfFilter) {
        books.filter { book ->
            val normalizedQuery = query.trim()
            val matchesQuery = normalizedQuery.isBlank() ||
                book.title.contains(normalizedQuery, ignoreCase = true) ||
                book.format.contains(normalizedQuery, ignoreCase = true)
            val normalizedFormat = book.format.substringAfterLast('/').substringAfterLast('.').uppercase()
            val matchesShelf = when (shelfFilter) {
                "最近阅读" -> book.lastOpenedAt > 0L
                "Markdown" -> normalizedFormat == "MD" || normalizedFormat == "MARKDOWN"
                "TXT" -> normalizedFormat == "TXT"
                "EPUB" -> normalizedFormat == "EPUB"
                "PDF" -> normalizedFormat == "PDF"
                else -> true
            }
            matchesQuery && matchesShelf
        }.let { matching ->
            when (sortMode) {
                "最近添加" -> matching.sortedByDescending { it.addedAt }
                "书名 A–Z" -> matching.sortedBy { it.title.trim().lowercase() }
                else -> matching.sortedWith(
                    compareByDescending<ReadestBook> {
                        it.lastOpenedAt.takeIf { time -> time > 0L } ?: it.addedAt
                    }
                )
            }
        }
    }
    val recent = remember(books) {
        books.filter { it.lastOpenedAt > 0L }.sortedByDescending { it.lastOpenedAt }.take(10)
    }
    val selectedBooks = remember(books, selectedUris) { books.filter { it.uri in selectedUris } }
    val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.uri in selectedUris }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedUris = emptySet() }) {
                    Icon(Icons.Outlined.Close, contentDescription = "退出多选")
                }
                Column(Modifier.weight(1f)) {
                    Text("已选择 ${selectedUris.size} 本", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("长按书籍可继续选择", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = {
                    selectedUris = if (allFilteredSelected) selectedUris - filtered.map { it.uri }.toSet()
                    else selectedUris + filtered.map { it.uri }
                }) { Text(if (allFilteredSelected) "取消全选" else "全选") }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("书库", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp)
                    Text("${books.size} 本藏书", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { searchExpanded = !searchExpanded; if (!searchExpanded) query = "" }) {
                    Icon(if (searchExpanded) Icons.Outlined.SearchOff else Icons.Outlined.Search, contentDescription = "搜索书库")
                }
                IconButton(onClick = { gridMode = !gridMode }) {
                    Icon(if (gridMode) Icons.Outlined.ViewList else Icons.Outlined.GridView, contentDescription = "切换视图")
                }
                Box {
                    IconButton(onClick = { headerMenu = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "书库选项")
                    }
                    DropdownMenu(expanded = headerMenu, onDismissRequest = { headerMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("选择书籍") },
                            leadingIcon = { Icon(Icons.Outlined.Checklist, null) },
                            onClick = { headerMenu = false; if (filtered.isNotEmpty()) selectedUris = setOf(filtered.first().uri) }
                        )
                        DropdownMenuItem(
                            text = { Text("当前：$sortMode") },
                            leadingIcon = { Icon(Icons.Outlined.Sort, null) },
                            onClick = { headerMenu = false; sortMenu = true }
                        )
                        DropdownMenuItem(
                            text = { Text("导入本地文档") },
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                            onClick = { headerMenu = false; onImport() }
                        )
                    }
                }
                IconButton(onClick = onImport) {
                    Icon(Icons.Outlined.Add, contentDescription = "导入书籍", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (searchExpanded) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(50.dp),
                    placeholder = { Text("搜索书名或格式", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(19.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, "清除搜索", modifier = Modifier.size(18.dp))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 7.dp),
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("全部", "最近阅读", "Markdown", "TXT", "EPUB", "PDF")) { filter ->
                    FilterChip(
                        selected = shelfFilter == filter,
                        onClick = { shelfFilter = filter },
                        label = { Text(filter, fontSize = 11.sp) },
                        modifier = Modifier.height(34.dp),
                        shape = RoundedCornerShape(18.dp)
                    )
                }
            }
        }

        if (recent.isNotEmpty() && query.isBlank() && shelfFilter == "全部" && !selectionMode) {
            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("最近阅读", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${recent.size} 本", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    items(recent, key = { "recent:${it.uri}" }) { book ->
                        Column(
                            Modifier.width(88.dp)
                                .combinedClickable(onClick = { onOpen(book) }, onLongClick = { selectedUris = selectedUris + book.uri })
                        ) {
                            ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(0.69f))
                            Text(book.title, Modifier.fillMaxWidth().padding(top = 6.dp), fontSize = 11.sp,
                                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 18.dp).padding(top = 13.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
            }
        }

        if (filtered.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 18.dp, top = 5.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (shelfFilter == "全部") "全部书籍" else shelfFilter,
                    Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text("${filtered.size} 本", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (filtered.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp))
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.MenuBook, null, modifier = Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .65f))
                Spacer(Modifier.height(15.dp))
                Text(if (books.isEmpty()) "书库还是空的" else "没有找到相关书籍", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (books.isEmpty()) "从设备导入 EPUB、PDF、TXT 或 Markdown 文档。" else "试试其他关键词或切换书籍分类。",
                    Modifier.padding(top = 7.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                )
                if (books.isEmpty()) {
                    Spacer(Modifier.height(17.dp))
                    FilledTonalButton(onClick = onImport) {
                        Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("导入书籍")
                    }
                }
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalArrangement = Arrangement.spacedBy(19.dp)
            ) {
                gridItems(filtered, key = { it.uri }) { book ->
                    ReadestGridBookItem(
                        book = book,
                        selected = book.uri in selectedUris,
                        selectionMode = selectionMode,
                        onClick = { if (selectionMode) selectedUris = if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri else onOpen(book) },
                        onLongClick = { selectedUris = selectedUris + book.uri },
                        onMenu = { itemMenuBook = book }
                    )
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(filtered, key = { it.uri }) { book ->
                    ReadestListBookItem(
                        book = book,
                        selected = book.uri in selectedUris,
                        selectionMode = selectionMode,
                        onClick = { if (selectionMode) selectedUris = if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri else onOpen(book) },
                        onLongClick = { selectedUris = selectedUris + book.uri },
                        onMenu = { itemMenuBook = book }
                    )
                }
            }
        }

        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selectedUris.size} 本已选择", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                TextButton(enabled = selectedBooks.size == 1, onClick = { selectedBooks.firstOrNull()?.let(onOpen) }) {
                    Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp)); Text("打开")
                }
                TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { pendingRemoval = selectedBooks }) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp)); Text("移除")
                }
            }
        }
    }

    itemMenuBook?.let { book ->
        var expanded by remember(book.uri) { mutableStateOf(true) }
        if (expanded) {
            AlertDialog(
                onDismissRequest = { expanded = false; itemMenuBook = null },
                title = { Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${book.format} · 本地文档", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        TextButton(onClick = { expanded = false; itemMenuBook = null; onOpen(book) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.MenuBook, null); Spacer(Modifier.width(8.dp)); Text("打开 / 继续阅读")
                        }
                        TextButton(onClick = { expanded = false; itemMenuBook = null; selectedUris = selectedUris + book.uri }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.CheckCircleOutline, null); Spacer(Modifier.width(8.dp)); Text("加入多选")
                        }
                        TextButton(onClick = { expanded = false; itemMenuBook = null; pendingRemoval = listOf(book) },
                            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(8.dp)); Text("从书库移除")
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { expanded = false; itemMenuBook = null }) { Text("关闭") } }
            )
        }
    }

    if (pendingRemoval.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingRemoval = emptyList() },
            title = { Text(if (pendingRemoval.size == 1) "移除这本书？" else "批量移除书籍？") },
            text = {
                Text(
                    if (pendingRemoval.size == 1) "“${pendingRemoval.first().title}”将从 Readest 书库中移除。原始文件不会从设备删除。"
                    else "将从 Readest 书库中移除 ${pendingRemoval.size} 本书。原始文件不会从设备删除。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval.forEach(onRemove)
                    selectedUris = selectedUris - pendingRemoval.map { it.uri }.toSet()
                    pendingRemoval = emptyList()
                }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("确认移除") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = emptyList() }) { Text("取消") } }
        )
    }

    if (sortMenu) {
        AlertDialog(
            onDismissRequest = { sortMenu = false },
            title = { Text("排序方式") },
            text = {
                Column {
                    ReadestSortOption("最近阅读", sortMode == "最近阅读") { sortMode = "最近阅读"; sortMenu = false }
                    ReadestSortOption("最近添加", sortMode == "最近添加") { sortMode = "最近添加"; sortMenu = false }
                    ReadestSortOption("书名 A–Z", sortMode == "书名 A–Z") { sortMode = "书名 A–Z"; sortMenu = false }
                }
            },
            confirmButton = { TextButton(onClick = { sortMenu = false }) { Text("完成") } }
        )
    }
}

@Composable
private fun ReadestSortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        if (selected) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadestGridBookItem(
    book: ReadestBook,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenu: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box {
            ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(0.69f), selected)
            if (!selectionMode) {
                IconButton(onClick = onMenu, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(30.dp)) {
                    Icon(Icons.Outlined.MoreVert, "书籍操作", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Text(book.title, Modifier.fillMaxWidth().padding(top = 7.dp), fontSize = 12.sp,
            fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
        Text(book.format, Modifier.padding(top = 3.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadestListBookItem(
    book: ReadestBook,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenu: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .7f) else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReadestBookCover(book, Modifier.width(55.dp).height(80.dp), selected)
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            Text("${book.format} · 本地文档", Modifier.padding(top = 5.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (book.lastOpenedAt > 0L) "最近阅读" else "尚未阅读",
                Modifier.padding(top = 7.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (!selectionMode) {
            IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, "书籍操作") }
        }
    }
}

@Composable
private fun ReadestBookCover(book: ReadestBook, modifier: Modifier = Modifier, selected: Boolean = false) {
    val cover = if (book.format.equals("TXT", true)) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier.clip(RoundedCornerShape(5.dp))
            .background(cover)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f), RoundedCornerShape(5.dp))
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary.copy(alpha = .78f)))
            Column(
                Modifier.fillMaxSize().padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("READEST", color = ink.copy(alpha = .52f), fontSize = 7.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                Text(book.title, color = ink, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 5, overflow = TextOverflow.Ellipsis)
                Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .2f)))
                    Text(book.format.uppercase(), Modifier.padding(top = 4.dp), color = ink.copy(alpha = .58f), fontSize = 7.sp)
                }
            }
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = .18f)),
                contentAlignment = Alignment.TopEnd) {
                Surface(Modifier.padding(6.dp).size(21.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Outlined.Check, "已选择", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(3.dp))
                }
            }
        }
    }
}
