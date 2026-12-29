package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

/** One geometry source for the reader and every record-library grid. */
internal const val RECORD_LIBRARY_COVER_ASPECT_RATIO = 0.69f

@Composable
internal fun RecordLibraryGrid(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalSpacing: Dp = 18.dp,
    verticalSpacing: Dp = 20.dp,
    content: LazyGridScope.() -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}

@Composable
internal fun RecordLibrarySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val searchBackground = containerColor ?: colors.surfaceVariant
    Row(
        modifier.fillMaxWidth().height(48.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(searchBackground),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = "搜索",
            tint = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 15.dp).size(21.dp)
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontSize = 15.sp),
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(placeholder, color = colors.onSurfaceVariant, fontSize = 15.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            androidx.compose.material3.IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Outlined.Close, "清除搜索", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        trailingContent()
    }
}

@Composable
internal fun RecordLibraryAddCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    icon: ImageVector = Icons.Outlined.AddCircleOutline
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().clickable(onClick = onClick),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(RECORD_LIBRARY_COVER_ASPECT_RATIO)
                .clip(RoundedCornerShape(2.dp))
                .background(containerColor)
                .border(0.6.dp, colors.outlineVariant, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = colors.onSurfaceVariant, modifier = Modifier.size(30.dp))
        }
        Text(
            title,
            Modifier.fillMaxWidth().padding(top = 7.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
        )
    }
}

@Composable
internal fun RecordLibraryEmptyState(
    imageVector: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 24.sp
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            modifier = Modifier.size(58.dp),
            tint = colors.onSurface.copy(alpha = if (colors.background.luminanceForRecordLibrary() < .5f) .30f else .24f)
        )
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = titleSize, fontWeight = FontWeight.SemiBold,
            color = colors.onSurface, textAlign = TextAlign.Center)
        Text(subtitle, Modifier.padding(top = 8.dp), color = colors.onSurfaceVariant,
            fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

private fun Color.luminanceForRecordLibrary(): Float =
    .2126f * red + .7152f * green + .0722f * blue
