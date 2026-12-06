package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    onBack: () -> Unit,
    onAddBookmark: () -> Unit,
    onSearch: () -> Unit,
    onOpenToc: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = contentColor) }
        Text(
            title, Modifier.weight(1f), color = contentColor, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onAddBookmark) { Icon(Icons.Outlined.BookmarkAdd, "添加书签", tint = contentColor) }
        IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, "搜索", tint = contentColor) }
        IconButton(onClick = onOpenToc) { Icon(Icons.Outlined.FormatListBulleted, "目录", tint = contentColor) }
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
    Row(
        Modifier.fillMaxWidth().height(58.dp)
            .background(MaterialTheme.colorScheme.surface).navigationBarsPadding(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReadestFooterItem(Icons.Outlined.FormatListBulleted, "目录", selectedPanel == ReadestPanel.TOC, onToc)
        ReadestFooterItem(Icons.Outlined.Palette, "颜色", selectedPanel == ReadestPanel.THEME, onColor)
        ReadestFooterItem(Icons.Outlined.Tune, "进度", selectedPanel == ReadestPanel.PROGRESS, onProgress)
        ReadestFooterItem(Icons.Outlined.TextFields, "字体", selectedPanel == ReadestPanel.FONT, onFont)
        ReadestFooterItem(Icons.Outlined.PlayArrow, "朗读", selectedPanel == ReadestPanel.SPEAK, onSpeak)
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
        Icon(icon, contentDescription = label, modifier = Modifier.size(21.dp), tint = tint)
        Text(label, fontSize = 10.sp, color = tint)
    }
}
