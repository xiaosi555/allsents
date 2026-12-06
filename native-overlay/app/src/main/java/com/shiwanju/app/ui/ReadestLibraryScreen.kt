package com.shiwanju.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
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
    var gridMode by remember { mutableStateOf(true) }
    var sortNewest by remember { mutableStateOf(true) }
    var sortMenu by remember { mutableStateOf(false) }
    var shelfFilter by remember { mutableStateOf("全部") }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedUris.isNotEmpty()

    val filtered = remember(books, query, sortNewest, shelfFilter) {
        books.filter { book ->
            val matchesQuery = book.title.contains(query.trim(), ignoreCase = true)
            val matchesShelf = when (shelfFilter) {
                "最近阅读" -> book.lastOpenedAt > 0L
                "Markdown" -> book.format.equals("MD", ignoreCase = true)
                "TXT" -> book.format.equals("TXT", ignoreCase = true)
                else -> true
            }
            matchesQuery && matchesShelf
        }.sortedWith(if (sortNewest) compareByDescending<ReadestBook> { it.lastOpenedAt.takeIf { time -> time > 0L } ?: it.addedAt }
            else compareBy<ReadestBook> { it.title.lowercase() })
    }
    val recent = remember(books) { books.filter { it.lastOpenedAt > 0L }.sortedByDescending { it.lastOpenedAt }.take(8) }
    val selectedBooks = remember(books, selectedUris) { books.filter { it.uri in selectedUris } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedUris = emptySet() }) {
                    Icon(Icons.Outlined.Close, contentDescription = "退出多选")
                }
                Text(
                    "已选择 ${selectedUris.size} 本",
                    Modifier.weight(1f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = {
                    selectedUris = if (filtered.isNotEmpty() && filtered.all { it.uri in selectedUris }) emptySet()
                    else filtered.map { it.uri }.toSet()
                }) {
                    Text(if (filtered.isNotEmpty() && filtered.all { it.uri in selectedUris }) "取消全选" else "全选")
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(start = 20.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("书库", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text("${books.size} 本书籍", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { gridMode = !gridMode }) {
                    Icon(
                        if (gridMode) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = "切换书库视图"
                    )
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.Outlined.Sort, contentDescription = "排序")
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("最近阅读 / 添加") },
                            onClick = { sortNewest = true; sortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("按书名排序") },
                            onClick = { sortNewest = false; sortMenu = false }
                        )
                    }
                }
                IconButton(onClick = onImport) {
                    Icon(Icons.Outlined.Add, contentDescription = "导入书籍")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp).height(48.dp),
                placeholder = { Text("搜索书籍", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, "清除搜索", modifier = Modifier.size(18.dp))
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 5.dp, bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("全部", "最近阅读", "Markdown", "TXT").forEach { filter ->
                    FilterChip(
                        selected = shelfFilter == filter,
                        onClick = { shelfFilter = filter },
                        label = { Text(filter, fontSize = 11.sp) },
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
        }
        if (recent.isNotEmpty() && query.isBlank() && shelfFilter == "全部") {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
                Text("最近阅读", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { "recent:${it.uri}" }) { book ->
                        Column(
                            Modifier.width(94.dp)
                                .background(if (book.uri in selectedUris) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
                                .then(if (book.uri in selectedUris) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                                .combinedClickable(onClick = { if (selectionMode) selectedUris = if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri else onOpen(book) }, onLongClick = { selectedUris = selectedUris + book.uri })
                                .padding(5.dp)
                        ) {
                            ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(28f / 41f), selected = book.uri in selectedUris)
                            Text(book.title, Modifier.padding(top = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            }
        }
        if (filtered.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(20.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f), RoundedCornerShape(24.dp)).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.MenuBook, null, modifier = Modifier.size(58.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text(if (books.isEmpty()) "书库还是空的" else "没有找到相关书籍", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(if (books.isEmpty()) "导入本地文档，开始建立你的阅读空间。" else "调整分类或搜索关键词，再试一次。",
                    Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                if (books.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onImport) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("导入书籍") }
                }
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp), modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                gridItems(filtered, key = { it.uri }) { book ->
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (book.uri in selectedUris) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
                            .then(if (book.uri in selectedUris) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                            .combinedClickable(onClick = { if (selectionMode) selectedUris = if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri else onOpen(book) }, onLongClick = { selectedUris = selectedUris + book.uri })
                            .padding(8.dp)
                    ) {
                        ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(28f / 41f), selected = book.uri in selectedUris)
                        Text(book.title, Modifier.padding(top = 8.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(book.format, Modifier.padding(top = 3.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.uri }) { book ->
                    Row(
                        Modifier.fillMaxWidth().background(if (book.uri in selectedUris) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                            .combinedClickable(onClick = { if (selectionMode) selectedUris = if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri else onOpen(book) }, onLongClick = { selectedUris = selectedUris + book.uri }).padding(12.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReadestBookCover(book, Modifier.width(54.dp).height(79.dp), selected = book.uri in selectedUris)
                        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                            Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${book.format} · 本地文档", Modifier.padding(top = 5.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemove(book) }) { Icon(Icons.Outlined.DeleteOutline, "从书库移除") }
                    }
                }
            }
        }
        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selectedUris.size} 本已选择", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                TextButton(enabled = selectedBooks.size == 1, onClick = { selectedBooks.firstOrNull()?.let(onOpen) }) {
                    Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("打开")
                }
                TextButton(enabled = selectedBooks.isNotEmpty(), onClick = {
                    selectedBooks.forEach(onRemove)
                    selectedUris = emptySet()
                }) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("移除")
                }
            }
        }
    }
}

@Composable
private fun ReadestBookCover(
    book: ReadestBook,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val cover = if (book.format == "TXT") MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .background(cover, RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f), RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier.width(3.dp).fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = .8f), RoundedCornerShape(2.dp))
            )
            Column(
                Modifier.fillMaxSize().padding(start = 8.dp, top = 3.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("READEST  /  ${book.format}", color = ink.copy(alpha = .58f), fontSize = 7.sp, fontWeight = FontWeight.Medium)
                Text(
                    book.title,
                    color = ink,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .2f)))
            }
        }
        if (selected) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = .22f)),
                contentAlignment = Alignment.BottomEnd
            ) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = "已选择",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(6.dp).size(22.dp)
                )
            }
        }
    }
}
