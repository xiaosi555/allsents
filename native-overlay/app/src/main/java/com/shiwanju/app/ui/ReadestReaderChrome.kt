package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReadestHeaderBar(
    title: String,
    contentColor: Color,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSearch: () -> Unit,
    onOpenToc: () -> Unit,
    onOpenAnnotations: () -> Unit,
    onShowInfo: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(44.dp).background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "返回书库", tint = contentColor)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(40.dp)) {
                Icon(
                    if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isBookmarked) "移除当前位置书签" else "添加当前位置书签",
                    tint = contentColor
                )
            }
            IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = "搜索正文", tint = contentColor)
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "更多阅读操作", tint = contentColor)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("目录") },
                        leadingIcon = { Icon(Icons.Outlined.FormatListBulleted, null) },
                        onClick = { menuExpanded = false; onOpenToc() }
                    )
                    DropdownMenuItem(
                        text = { Text("标注") },
                        leadingIcon = { Icon(Icons.Outlined.NoteAlt, null) },
                        onClick = { menuExpanded = false; onOpenAnnotations() }
                    )
                    DropdownMenuItem(
                        text = { Text("文档信息") },
                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                        onClick = { menuExpanded = false; onShowInfo() }
                    )
                }
            }
        }
        Text(
            title,
            Modifier.align(Alignment.Center).fillMaxWidth(0.52f),
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ReadestMobileFooterBar(
    selectedPanel: ReadestPanel,
    onToc: () -> Unit,
    onColor: () -> Unit,
    onProgress: () -> Unit,
    onFont: () -> Unit,
    onSpeak: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
    ) {
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp).height(54.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
        ReadestFooterItem(Icons.Outlined.FormatListBulleted, "目录", selectedPanel == ReadestPanel.TOC, onToc)
        ReadestFooterItem(Icons.Outlined.Palette, "颜色", selectedPanel == ReadestPanel.THEME, onColor)
        ReadestFooterItem(Icons.Outlined.Tune, "进度", selectedPanel == ReadestPanel.PROGRESS, onProgress)
        ReadestFooterItem(Icons.Outlined.TextFields, "字体", selectedPanel == ReadestPanel.FONT, onFont)
            ReadestFooterItem(Icons.Outlined.Headphones, "朗读", selectedPanel == ReadestPanel.SPEAK, onSpeak)
        }
    }
}

@Composable
private fun RowScope.ReadestFooterItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp), tint = tint)
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            fontSize = 10.sp,
            color = tint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
