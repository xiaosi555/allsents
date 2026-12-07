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
import androidx.compose.ui.graphics.Color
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
    var sortMode by remember { mutableStateOf("最近阅读") }
    var sortMenu by remember { mutableStateOf(false) }
    var headerMenu by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingRemoval by remember { mutableStateOf<List<ReadestBook>>(emptyList()) }
    var itemMenuBook by remember { mutableStateOf<ReadestBook?>(null) }
    val selectionMode = selectedUris.isNotEmpty()

    val filtered = remember(books, query, sortMode) {
        books.filter { book ->
            query.isBlank() || book.title.contains(query.trim(), ignoreCase = true) ||
                book.format.contains(query.trim(), ignoreCase = true)
        }.let { matching ->
            when (sortMode) {
                "最近添加" -> matching.sortedByDescending { it.addedAt }
                "书名 A–Z" -> matching.sortedBy { it.title.trim().lowercase() }
                else -> matching.sortedWith(compareByDescending<ReadestBook> {
                    it.lastOpenedAt.takeIf { time -> time > 0L } ?: it.addedAt
                })
            }
        }
    }
    val selectedBooks = remember(books, selectedUris) { books.filter { it.uri in selectedUris } }
    val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.uri in selectedUris }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F5F7)).statusBarsPadding()) {
        // WeRead-inspired search header
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 8.dp).height(48.dp),
            placeholder = { Text("搜索书名或文件格式", fontSize = 14.sp, color = Color(0xFF858B95)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(21.dp), tint = Color(0xFF737B87)) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Outlined.Close, "清除搜索", modifier = Modifier.size(18.dp))
                }
            },
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFE9EBEF),
                focusedContainerColor = Color(0xFFE9EBEF),
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                unfocusedTextColor = Color(0xFF252A32),
                focusedTextColor = Color(0xFF252A32),
                cursorColor = Color(0xFF438ED8)
            )
        )

        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedUris = emptySet() }) {
                    Icon(Icons.Outlined.Close, "退出选择", tint = Color(0xFF626A75))
                }
                Text("已选择 ${selectedUris.size} 本", Modifier.weight(1f), fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold, color = Color(0xFF555D68))
                TextButton(onClick = {
                    selectedUris = if (allFilteredSelected) selectedUris - filtered.map { it.uri }.toSet()
                    else selectedUris + filtered.map { it.uri }
                }) { Text(if (allFilteredSelected) "取消全选" else "全选", color = Color(0xFF438ED8), fontSize = 15.sp) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("书架", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    color = Color(0xFF626A75), letterSpacing = (-.3).sp)
                TextButton(onClick = onImport) {
                    Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(23.dp), tint = Color(0xFF68717D))
                    Spacer(Modifier.width(4.dp))
                    Text("导入", color = Color(0xFF68717D), fontSize = 16.sp)
                }
                TextButton(onClick = {
                    if (filtered.isNotEmpty()) selectedUris = filtered.map { it.uri }.toSet()
                }) {
                    Icon(Icons.Outlined.CheckCircleOutline, null, modifier = Modifier.size(22.dp), tint = Color(0xFF68717D))
                    Spacer(Modifier.width(4.dp))
                    Text("选择", color = Color(0xFF68717D), fontSize = 16.sp)
                }
                Box {
                    IconButton(onClick = { headerMenu = true }) {
                        Icon(Icons.Outlined.MoreHoriz, "更多书架操作", tint = Color(0xFF68717D))
                    }
                    DropdownMenu(expanded = headerMenu, onDismissRequest = { headerMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("按最近阅读排序") },
                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                            onClick = { headerMenu = false; sortMode = "最近阅读" }
                        )
                        DropdownMenuItem(
                            text = { Text("按最近添加排序") },
                            leadingIcon = { Icon(Icons.Outlined.Schedule, null) },
                            onClick = { headerMenu = false; sortMode = "最近添加" }
                        )
                        DropdownMenuItem(
                            text = { Text("按书名排序") },
                            leadingIcon = { Icon(Icons.Outlined.SortByAlpha, null) },
                            onClick = { headerMenu = false; sortMode = "书名 A–Z" }
                        )
                        DropdownMenuItem(
                            text = { Text("导入本地文档") },
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                            onClick = { headerMenu = false; onImport() }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.MenuBook, null, modifier = Modifier.size(58.dp), tint = Color(0xFFB1B7C0))
                Spacer(Modifier.height(16.dp))
                Text(if (books.isEmpty()) "书架还是空的" else "没有找到相关书籍",
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF626A75))
                Text(
                    if (books.isEmpty()) "导入设备中的 Markdown 或 TXT 文档，开始阅读。"
                    else "试试其他书名或文件格式。",
                    Modifier.padding(top = 8.dp), color = Color(0xFF9299A3), fontSize = 13.sp
                )
                if (books.isEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    FilledTonalButton(onClick = onImport) {
                        Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("导入本地文档")
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (query.isBlank()) "我的书架" else "搜索结果",
                    Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF707782))
                Text("${filtered.size} 本", fontSize = 12.sp, color = Color(0xFF9AA1AA))
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                gridItems(filtered, key = { it.uri }) { book ->
                    ReadestWeReadGridBookItem(
                        book = book,
                        selected = book.uri in selectedUris,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) selectedUris =
                                if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri
                            else onOpen(book)
                        },
                        onLongClick = { selectedUris = selectedUris + book.uri },
                        onMenu = { itemMenuBook = book }
                    )
                }
            }
        }

        if (selectionMode) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFFFFFFF)).padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selectedUris.size} 本已选择", Modifier.weight(1f), fontSize = 13.sp,
                    color = Color(0xFF606873), fontWeight = FontWeight.Medium)
                TextButton(enabled = selectedBooks.size == 1, onClick = { selectedBooks.firstOrNull()?.let(onOpen) }) {
                    Icon(Icons.Outlined.MenuBook, null); Spacer(Modifier.width(4.dp)); Text("打开")
                }
                TextButton(enabled = selectedBooks.isNotEmpty(), onClick = { pendingRemoval = selectedBooks }) {
                    Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp)); Text("移除")
                }
            }
        }
    }

    itemMenuBook?.let { book ->
        AlertDialog(
            onDismissRequest = { itemMenuBook = null },
            title = { Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${book.format} · 本地文档", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    TextButton(onClick = { itemMenuBook = null; onOpen(book) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.MenuBook, null); Spacer(Modifier.width(8.dp)); Text("打开 / 继续阅读")
                    }
                    TextButton(onClick = { itemMenuBook = null; selectedUris = selectedUris + book.uri }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CheckCircleOutline, null); Spacer(Modifier.width(8.dp)); Text("加入多选")
                    }
                    TextButton(onClick = { itemMenuBook = null; pendingRemoval = listOf(book) },
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(8.dp)); Text("从书架移除")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { itemMenuBook = null }) { Text("关闭") } }
        )
    }

    if (pendingRemoval.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingRemoval = emptyList() },
            title = { Text(if (pendingRemoval.size == 1) "移除这本书？" else "批量移除书籍？") },
            text = {
                Text(if (pendingRemoval.size == 1) "“${pendingRemoval.first().title}”将从 Readest 书架移除，原始文件不会删除。"
                    else "将从 Readest 书架移除 ${pendingRemoval.size} 本书，原始文件不会删除。")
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadestWeReadGridBookItem(
    book: ReadestBook,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenu: () -> Unit
) {
    Column(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box {
            ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(0.69f), selected)
            if (!selectionMode) {
                IconButton(onClick = onMenu, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(29.dp)) {
                    Icon(Icons.Outlined.MoreVert, "书籍操作", tint = Color(0xFF68717D), modifier = Modifier.size(18.dp))
                }
            }
            if (book.lastOpenedAt > 0L) {
                Surface(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp),
                    color = Color(0xFFFFA62B), shape = RoundedCornerShape(bottomStart = 6.dp)) {
                    Text("读完", Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text(book.title, Modifier.fillMaxWidth().padding(top = 7.dp), fontSize = 13.sp,
            fontWeight = FontWeight.Medium, color = Color(0xFF252A32), maxLines = 2,
            overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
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
        Text(book.format.uppercase(), Modifier.padding(top = 4.dp), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
