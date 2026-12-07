package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.LinearProgressIndicator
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
    title: String, contentColor: Color, backgroundColor: Color, isBookmarked: Boolean,
    onBack: () -> Unit, onToggleBookmark: () -> Unit, onSearch: () -> Unit, onOpenToc: () -> Unit,
    onOpenAnnotations: () -> Unit, onOpenBookmarks: () -> Unit, onOpenFont: () -> Unit,
    onOpenTheme: () -> Unit, onShowInfo: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(56.dp).background(backgroundColor).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = "返回书库", tint = contentColor)
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Text(title, Modifier.fillMaxWidth().clickable(onClick = onShowInfo).padding(horizontal = 5.dp),
                color = contentColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        IconButton(onClick = onToggleBookmark, modifier = Modifier.size(40.dp)) {
            Icon(if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (isBookmarked) "移除书签" else "添加书签", tint = contentColor)
        }
        IconButton(onClick = onOpenAnnotations, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Outlined.NoteAlt, contentDescription = "标注", tint = contentColor)
        }
        IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Outlined.Search, contentDescription = "搜索正文", tint = contentColor)
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多阅读操作", tint = contentColor)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(text = { Text("目录") }, leadingIcon = { Icon(Icons.Outlined.FormatListBulleted, null) }, onClick = { menuExpanded = false; onOpenToc() })
                DropdownMenuItem(text = { Text("搜索正文") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, onClick = { menuExpanded = false; onSearch() })
                DropdownMenuItem(text = { Text(if (isBookmarked) "移除当前位置书签" else "添加当前位置书签") },
                    leadingIcon = { Icon(if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, null) },
                    onClick = { menuExpanded = false; onToggleBookmark() })
                DropdownMenuItem(text = { Text("标注") }, leadingIcon = { Icon(Icons.Outlined.NoteAlt, null) }, onClick = { menuExpanded = false; onOpenAnnotations() })
                DropdownMenuItem(text = { Text("书签列表") }, leadingIcon = { Icon(Icons.Outlined.BookmarkBorder, null) }, onClick = { menuExpanded = false; onOpenBookmarks() })
                DropdownMenuItem(text = { Text("字体与排版") }, leadingIcon = { Icon(Icons.Outlined.TextFields, null) }, onClick = { menuExpanded = false; onOpenFont() })
                DropdownMenuItem(text = { Text("阅读主题") }, leadingIcon = { Icon(Icons.Outlined.Palette, null) }, onClick = { menuExpanded = false; onOpenTheme() })
                DropdownMenuItem(text = { Text("文档信息") }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = { menuExpanded = false; onShowInfo() })
            }
        }
    }
}

@Composable
internal fun ReadestMobileFooterBar(
    selectedPanel: ReadestPanel,
    backgroundColor: Color,
    contentColor: Color,
    onToc: () -> Unit,
    onColor: () -> Unit,
    onProgress: () -> Unit,
    onFont: () -> Unit,
    onSpeak: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(backgroundColor)
    ) {
        androidx.compose.material3.HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp).height(54.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            ReadestFooterItem(Icons.Outlined.FormatListBulleted, "目录", selectedPanel == ReadestPanel.TOC, contentColor, onToc)
            ReadestFooterItem(Icons.Outlined.Palette, "颜色", selectedPanel == ReadestPanel.THEME, contentColor, onColor)
            ReadestFooterItem(Icons.Outlined.Tune, "进度", selectedPanel == ReadestPanel.PROGRESS, contentColor, onProgress)
            ReadestFooterItem(Icons.Outlined.TextFields, "字体", selectedPanel == ReadestPanel.FONT, contentColor, onFont)
            ReadestFooterItem(Icons.Outlined.Headphones, "朗读", selectedPanel == ReadestPanel.SPEAK, contentColor, onSpeak)
        }
    }
}

@Composable
private fun RowScope.ReadestFooterItem(icon: ImageVector, label: String, selected: Boolean, contentColor: Color, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = .72f)
    Column(
        Modifier.weight(1f).fillMaxHeight()
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .075f) else Color.Transparent,
                androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(34.dp).background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .14f) else Color.Transparent,
                androidx.compose.foundation.shape.CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(23.dp), tint = tint)
        }
        Box(
            Modifier.padding(top = 2.dp)
                .width(if (selected) 18.dp else 0.dp)
                .height(2.dp)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
                )
        )
    }
}


@Composable
internal fun ReadestReadingProgressBand(
    progress: Float,
    remainingMinutes: Int,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val fraction = progress.coerceIn(0f, 1f)
    Column(
        Modifier.fillMaxWidth()
            .background(backgroundColor.copy(alpha = .97f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "阅读进度 ${(fraction * 100).toInt()}%",
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                if (remainingMinutes > 0) "剩余约 $remainingMinutes 分钟" else "即将读完",
                color = contentColor.copy(alpha = .68f),
                fontSize = 10.sp
            )
        }
        LinearProgressIndicator(
            progress = fraction,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = contentColor.copy(alpha = .12f)
        )
    }
}

@Composable
internal fun ReadestPageStatusBar(
    modifier: Modifier = Modifier,
    currentPage: Int,
    totalPages: Int,
    backgroundColor: Color,
    contentColor: Color
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val batteryPercent = remember(context) {
        val battery = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
    }
    var clock by remember { androidx.compose.runtime.mutableStateOf(java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            clock = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            kotlinx.coroutines.delay(30_000)
        }
    }
    Row(
        // Readest's page footer floats on the page margin; it is not a separate
        // full-width bar with its own painted background.
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(clock, color = contentColor.copy(alpha = .72f), fontSize = 12.sp, fontWeight = FontWeight.Light)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(25.dp).height(12.dp)
                    .background(Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                    .border(1.dp, contentColor.copy(alpha = .72f), androidx.compose.foundation.shape.RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxSize().padding(1.dp)
                        .background(contentColor.copy(alpha = .08f), androidx.compose.foundation.shape.RoundedCornerShape(1.dp)))
                    Box(Modifier.fillMaxHeight().fillMaxWidth(batteryPercent / 100f)
                        .padding(1.dp).align(Alignment.CenterStart)
                        .background(contentColor.copy(alpha = .30f), androidx.compose.foundation.shape.RoundedCornerShape(1.dp)))
                    Text("$batteryPercent", color = contentColor, fontSize = 7.sp, fontWeight = FontWeight.Medium)
                }
                Box(Modifier.width(2.dp).height(5.dp)
                    .background(contentColor.copy(alpha = .72f), androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)))
            }
        }
        Text(
            "$currentPage / $totalPages",
            color = contentColor.copy(alpha = .72f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Light
        )
    }
}
