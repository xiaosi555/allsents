package com.shiwanju.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    onTabChange: (ReadestSideTab) -> Unit,
    onClose: () -> Unit,
    onJump: (Int) -> Unit,
    onDeleteBookmark: (ReadestBookmark) -> Unit
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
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
                    if (headings.isEmpty()) {
                        ReadestSideEmpty("当前文档没有可用目录", "识别到 Markdown 标题后会显示在这里")
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                            itemsIndexed(headings) { _, item ->
                                val (line, level, heading) = item
                                Row(Modifier.fillMaxWidth().clickable { onJump(line) }.padding(start = (16 + (level - 1) * 14).dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(heading, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (level == 1) FontWeight.SemiBold else FontWeight.Normal)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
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
                            itemsIndexed(bookmarks) { _, item ->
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

@Composable
private fun ReadestSideEmpty(title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}
