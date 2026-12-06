package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class ReadestSideTab { TOC, ANNOTATIONS, BOOKMARKS }

@Composable
internal fun ReadestSidePanel(
    title: String,
    selectedTab: ReadestSideTab,
    headings: List<Triple<Int, Int, String>>,
    bookmarks: List<ReadestBookmark>,
    activeHeadingLine: Int?,
    onTabChange: (ReadestSideTab) -> Unit,
    onClose: () -> Unit,
    onJump: (Int) -> Unit,
    onDeleteBookmark: (ReadestBookmark) -> Unit
) {
    var tocQuery by remember(selectedTab) { mutableStateOf("") }
    var collapsedLines by remember(headings) { mutableStateOf(emptySet<Int>()) }
    val filteredHeadings = remember(headings, tocQuery, collapsedLines) {
        if (tocQuery.isNotBlank()) {
            headings.filter { it.third.contains(tocQuery.trim(), ignoreCase = true) }
        } else {
            val visible = mutableListOf<Triple<Int, Int, String>>()
            val ancestors = mutableListOf<Triple<Int, Int, String>>()
            headings.forEach { item ->
                while (ancestors.isNotEmpty() && ancestors.last().second >= item.second) ancestors.removeAt(ancestors.lastIndex)
                val hidden = ancestors.any { it.first in collapsedLines }
                if (!hidden) visible += item
                ancestors += item
            }
            visible
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(onClick = onClose)
        )
        Surface(
            modifier = Modifier.align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.88f)
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 5.dp,
            shadowElevation = 12.dp
        ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.ArrowBack, contentDescription = "返回阅读") }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("阅读导航", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                Tab(selected = selectedTab == ReadestSideTab.TOC, onClick = { onTabChange(ReadestSideTab.TOC) },
                    text = { Text("目录") }, icon = { Icon(Icons.Outlined.FormatListBulleted, null) })
                Tab(selected = selectedTab == ReadestSideTab.ANNOTATIONS, onClick = { onTabChange(ReadestSideTab.ANNOTATIONS) },
                    text = { Text("标注") }, icon = { Icon(Icons.Outlined.NoteAlt, null) })
                Tab(selected = selectedTab == ReadestSideTab.BOOKMARKS, onClick = { onTabChange(ReadestSideTab.BOOKMARKS) },
                    text = { Text("书签") }, icon = { Icon(Icons.Outlined.Bookmark, null) })
            }
            when (selectedTab) {
                ReadestSideTab.TOC -> {
                    Column(Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = tocQuery,
                            onValueChange = { tocQuery = it },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            singleLine = true,
                            placeholder = { Text("搜索目录") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (tocQuery.isNotEmpty()) {
                                    IconButton(onClick = { tocQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                                    }
                                }
                            }
                        )
                        if (headings.isEmpty()) {
                            ReadestSideEmpty("当前文档没有可用目录", "识别到 Markdown 标题后会显示在这里")
                        } else if (filteredHeadings.isEmpty()) {
                            ReadestSideEmpty("没有匹配的目录", "试试其他标题关键词")
                        } else {
                            Text(
                                if (tocQuery.isBlank()) "${headings.size} 个章节" else "找到 ${filteredHeadings.size} 个章节",
                                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
                                itemsIndexed(filteredHeadings, key = { _, item -> item.first }) { _, item ->
                                    val (line, level, heading) = item
                                    val isCurrent = line == activeHeadingLine
                                    val hasChildren = tocQuery.isBlank() && headings.any { it.first > line && it.second > level } &&
                                        headings.firstOrNull { it.first > line }?.second?.let { it > level } == true
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .background(
                                                if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f)
                                                else MaterialTheme.colorScheme.surface
                                            )
                                            .clickable { onJump(line) }
                                            .padding(
                                                start = (12 + (level - 1).coerceAtMost(5) * 14).dp,
                                                end = 12.dp,
                                                top = 11.dp,
                                                bottom = 11.dp
                                            ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (hasChildren) {
                                            IconButton(
                                                onClick = {
                                                    collapsedLines = if (line in collapsedLines) collapsedLines - line else collapsedLines + line
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    if (line in collapsedLines) Icons.Outlined.ChevronRight else Icons.Outlined.ExpandMore,
                                                    contentDescription = if (line in collapsedLines) "展开章节" else "折叠章节",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.width(30.dp))
                                        }
                                        if (isCurrent) {
                                            Box(
                                                Modifier.width(3.dp).height(22.dp)
                                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                                            )
                                            Spacer(Modifier.width(9.dp))
                                        } else {
                                            Spacer(Modifier.width(12.dp))
                                        }
                                        Text(
                                            heading,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = when {
                                                isCurrent || level == 1 -> FontWeight.SemiBold
                                                else -> FontWeight.Normal
                                            },
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isCurrent) {
                                            Spacer(Modifier.width(8.dp))
                                            Text("当前", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                                }
                            }
                        }
                    }
                }
                ReadestSideTab.ANNOTATIONS -> ReadestSideEmpty("还没有标注", "在阅读正文中选择文字后，可在这里管理高亮和笔记")
                ReadestSideTab.BOOKMARKS -> {
                    if (bookmarks.isEmpty()) {
                        ReadestSideEmpty("还没有书签", "使用阅读页顶部的书签按钮保存当前位置")
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                            itemsIndexed(bookmarks, key = { _, item -> item.createdAt }) { _, item ->
                                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable { onJump(item.position) }.padding(vertical = 9.dp)) {
                                        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("阅读位置 · ${item.position}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteBookmark(item) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除书签")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ReadestSideEmpty(title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}
