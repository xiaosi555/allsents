package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import android.graphics.BitmapFactory
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer

internal enum class ReadestSideTab { TOC, ANNOTATIONS, BOOKMARKS, SEARCH }

@Composable
internal fun ReadestSidePanel(
    title: String,
    format: String,
    author: String,
    coverPath: String,
    backgroundColor: Color,
    contentColor: Color,
    selectedTab: ReadestSideTab,
    headings: List<ReadestTocEntry>,
    bookmarks: List<ReadestBookmark>,
    annotations: List<ReadestAnnotation>,
    searchLines: List<String>,
    activeHeadingLine: Int?,
    currentPosition: Int,
    maxPosition: Int,
    chapterPositions: List<Pair<String, Int>>,
    onJumpToCurrent: () -> Unit,
    onTabChange: (ReadestSideTab) -> Unit,
    onClose: () -> Unit,
    onJump: (Int) -> Unit,
    onDeleteBookmark: (ReadestBookmark) -> Unit,
    onDeleteAnnotation: (ReadestAnnotation) -> Unit,
    onEditAnnotation: (ReadestAnnotation) -> Unit,
    onJumpToLine: (Int) -> Unit
) {
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var fullTextQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf("contains") }
    var searchScope by remember { mutableStateOf("book") }
    var searchNearbyWords by remember { mutableIntStateOf(10) }
    var searchMatchCase by remember { mutableStateOf(false) }
    var searchMatchDiacritics by remember { mutableStateOf(false) }
    var collapsedSearchChapters by remember { mutableStateOf(emptySet<String>()) }
    var annotationQuery by remember { mutableStateOf("") }
    var annotationsWithNotesOnly by remember { mutableStateOf(false) }
    var excludedAnnotationKinds by remember { mutableStateOf(emptySet<String>()) }
    var excludedAnnotationColors by remember { mutableStateOf(emptySet<String>()) }
    val availableAnnotationKinds = remember(annotations) { annotations.map { it.kind }.distinct() }
    val availableAnnotationColors = remember(annotations) { annotations.map { it.color }.distinct() }
    val currentChapterRange = remember(headings, activeHeadingLine, searchLines.size) {
        if (activeHeadingLine == null || headings.isEmpty()) 0 until searchLines.size else {
            val chapterIndex = headings.indexOfLast { it.first <= activeHeadingLine }
            val start = headings.getOrNull(chapterIndex)?.first?.coerceIn(0, searchLines.size) ?: 0
            val end = headings.getOrNull(chapterIndex + 1)?.first?.coerceIn(start, searchLines.size) ?: searchLines.size
            start until end
        }
    }
    val fullTextMatches = remember(
        searchLines, fullTextQuery, searchMode, searchScope, searchNearbyWords,
        searchMatchCase, searchMatchDiacritics, currentChapterRange
    ) {
        if (fullTextQuery.isBlank()) emptyList() else {
            val rawQuery = fullTextQuery.trim()
            val query = if (searchMatchDiacritics) rawQuery else readestNormalizeSearch(rawQuery)
            val options = if (searchMatchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val pattern = runCatching {
                when (searchMode) {
                    "regex" -> Regex(query, options)
                    "whole-words" -> Regex("(?<![\\p{L}\\p{N}_])(?:${Regex.escape(query)})(?![\\p{L}\\p{N}_])", options)
                    "nearby-words" -> {
                        val terms = query.split(Regex("\\s+")).filter { it.isNotBlank() }
                        val expression = terms.joinToString("(?:[\\p{L}\\p{N}_]+[\\p{P}\\p{Z}\\s]*){0,${searchNearbyWords}}[\\p{P}\\p{Z}\\s]+") { Regex.escape(it) }
                        Regex(expression, options)
                    }
                    else -> Regex(Regex.escape(query), options)
                }
            }.getOrNull()
            if (pattern == null) emptyList() else searchLines.mapIndexedNotNull { index, sourceLine ->
                val inScope = searchScope == "book" || index in currentChapterRange
                val line = if (searchMatchDiacritics) sourceLine else readestNormalizeSearch(sourceLine)
                if (inScope && pattern.containsMatchIn(line)) index to sourceLine.trim() else null
            }
        }
    }
    val searchResultGroups = remember(fullTextMatches, headings) {
        fullTextMatches.groupBy { (line, _) ->
            headings.lastOrNull { it.first <= line }?.third ?: "正文"
        }.entries.toList()
    }
    val filteredAnnotations = remember(
        annotations, annotationQuery, annotationsWithNotesOnly,
        excludedAnnotationKinds, excludedAnnotationColors
    ) {
        annotations.filter { item ->
            (!annotationsWithNotesOnly || item.note.isNotBlank()) &&
                (excludedAnnotationKinds.isEmpty() || item.kind !in excludedAnnotationKinds) &&
                (excludedAnnotationColors.isEmpty() || item.color !in excludedAnnotationColors) &&
                (annotationQuery.isBlank() ||
                    item.excerpt.contains(annotationQuery, ignoreCase = true) ||
                    item.note.contains(annotationQuery, ignoreCase = true))
        }
    }
    val chapterTitleForPosition: (Int) -> String = { position ->
        chapterPositions.lastOrNull { it.second <= position }?.first ?: "开篇"
    }
    val annotationGroups = remember(filteredAnnotations, chapterPositions) {
        filteredAnnotations.groupBy { item -> chapterTitleForPosition(item.position) }
            .entries.sortedBy { group ->
                chapterPositions.indexOfFirst { it.first == group.key }.let { if (it < 0) Int.MAX_VALUE else it }
            }
    }
    val bookmarkGroups = remember(bookmarks, chapterPositions) {
        bookmarks.groupBy { item -> chapterTitleForPosition(item.position) }
            .entries.sortedBy { group ->
                chapterPositions.indexOfFirst { it.first == group.key }.let { if (it < 0) Int.MAX_VALUE else it }
            }
    }
    var collapsedLines by remember(headings) { mutableStateOf(emptySet<Int>()) }
    val collapsibleLines = remember(headings) {
        headings.indices.filter { index ->
            headings.drop(index + 1).firstOrNull()?.second?.let { it > headings[index].second } == true
        }.map { headings[it].first }
    }
    val allCollapsed = collapsibleLines.isNotEmpty() && collapsibleLines.all { it in collapsedLines }
    val filteredHeadings = remember(headings, collapsedLines) {
        val visible = mutableListOf<ReadestTocEntry>()
        val ancestors = mutableListOf<ReadestTocEntry>()
        headings.forEach { item ->
            while (ancestors.isNotEmpty() && ancestors.last().second >= item.second) ancestors.removeAt(ancestors.lastIndex)
            val hidden = ancestors.any { it.first in collapsedLines }
            if (!hidden) visible += item
            ancestors += item
        }
        visible
    }

    Box(Modifier.fillMaxSize().zIndex(5f)) {
        // Keep the area outside the drawer transparent: no dark scrim or black block.
        Box(Modifier.fillMaxSize().clickable(onClick = onClose))
        Surface(
            modifier = Modifier.align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .pointerInput(onClose) {
                    var dragDistance = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragDistance > 72.dp.toPx()) onClose()
                            dragDistance = 0f
                        },
                        onHorizontalDrag = { change, amount ->
                            dragDistance += amount
                            change.consume()
                        }
                    )
                },
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = backgroundColor,
            contentColor = contentColor,
            tonalElevation = 2.dp,
            shadowElevation = 16.dp
        ) {
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    primary = MaterialTheme.colorScheme.primary,
                    background = backgroundColor,
                    onBackground = contentColor,
                    surface = backgroundColor,
                    surfaceVariant = contentColor.copy(alpha = .055f).compositeOver(backgroundColor),
                    onSurface = contentColor,
                    onSurfaceVariant = contentColor.copy(alpha = .68f),
                    outlineVariant = contentColor.copy(alpha = .24f),
                    secondaryContainer = MaterialTheme.colorScheme.primary.copy(alpha = .14f),
                    onSecondaryContainer = contentColor
                )
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Mobile Readest sidebar is a full-width sheet with a centered drag handle.
                Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(38.dp).height(4.dp)
                        .background(contentColor.copy(alpha = .28f), RoundedCornerShape(4.dp)))
                }
                // Readest mobile header: back on the left, search action on the right.
                Row(
                    Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回阅读")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onTabChange(ReadestSideTab.SEARCH) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "搜索本书")
                        }
                        Box {
                            IconButton(
                                onClick = { headerMenuExpanded = true },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "目录选项")
                            }
                            DropdownMenu(
                                expanded = headerMenuExpanded,
                                onDismissRequest = { headerMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("全部展开") },
                                    leadingIcon = { Icon(Icons.Outlined.ExpandMore, null) },
                                    enabled = collapsibleLines.isNotEmpty() && allCollapsed,
                                    onClick = {
                                        collapsedLines = emptySet()
                                        headerMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("全部折叠") },
                                    leadingIcon = { Icon(Icons.Outlined.ChevronRight, null) },
                                    enabled = collapsibleLines.isNotEmpty() && !allCollapsed,
                                    onClick = {
                                        collapsedLines = collapsibleLines.toSet()
                                        headerMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("跳转到当前位置") },
                                    leadingIcon = { Icon(Icons.Outlined.MyLocation, null) },
                                    onClick = {
                                        headerMenuExpanded = false
                                        onJumpToCurrent()
                                    }
                                )
                            }
                        }
                    }
                }

                // BookCard: cover placeholder and title are kept separate from the tab content.
                Row(
                    Modifier.fillMaxWidth().height(84.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val coverBitmap = remember(coverPath) {
                        if (coverPath.isBlank()) null else runCatching {
                            BitmapFactory.decodeFile(coverPath, BitmapFactory.Options().apply { inSampleSize = 3 })?.asImageBitmap()
                        }.getOrNull()
                    }
                    Box(
                        Modifier.width(48.dp).height(64.dp)
                            .background(contentColor.copy(alpha = .10f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverBitmap != null) {
                            Image(coverBitmap, contentDescription = "书籍封面", modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Outlined.MenuBook, contentDescription = "书籍封面",
                                modifier = Modifier.size(25.dp), tint = contentColor.copy(alpha = .72f))
                        }
                    }
                    Column(
                        Modifier.weight(1f).padding(start = 14.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                        Text(
                            author.ifBlank { format.uppercase() },
                            Modifier.padding(top = 3.dp),
                            fontSize = 10.sp,
                            letterSpacing = if (author.isBlank()) .8.sp else 0.sp,
                            color = contentColor.copy(alpha = .58f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = contentColor.copy(alpha = .14f))

                // Readest content view fills the middle; three icon tabs stay anchored below.
                when (selectedTab) {
                    ReadestSideTab.TOC -> {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("目录", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                if (collapsibleLines.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            collapsedLines = if (allCollapsed) emptySet() else collapsibleLines.toSet()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(if (allCollapsed) "全部展开" else "全部折叠", fontSize = 11.sp)
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clickable(onClick = onJumpToCurrent),
                                color = contentColor.copy(alpha = .055f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.MyLocation, contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text("当前阅读位置", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(chapterPositions.lastOrNull { it.second <= currentPosition }?.first ?: "开篇",
                                            modifier = Modifier.padding(top = 2.dp), fontSize = 11.sp,
                                            color = contentColor.copy(alpha = .68f), maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        "${if (maxPosition > 0) (currentPosition.toFloat() / maxPosition * 100f).toInt().coerceIn(0, 100) else 0}%",
                                        fontSize = 11.sp, color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (headings.isEmpty()) {
                                ReadestSideEmpty("当前文档没有目录", "文档包含标题时，会自动显示章节列表")
                            } else if (filteredHeadings.isEmpty()) {
                                ReadestSideEmpty("没有匹配的章节", "尝试更换搜索关键词")
                            } else {
                                Text(
                                    "${headings.size} 个章节",
                                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                                    fontSize = 12.sp,
                                    color = contentColor.copy(alpha = .68f)
                                )
                                LazyColumn(
                                    Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp)
                                ) {
                                    itemsIndexed(filteredHeadings, key = { _, item -> item.first }) { _, item ->
                                        val (line, level, heading) = item
                                        val isCurrent = line == activeHeadingLine
                                        val hasChildren = headings.firstOrNull { it.first > line }?.second?.let { it > level } == true
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .background(
                                                    if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .58f)
                                                    else Color.Transparent
                                                )
                                                .clickable { onJump(line) }
                                                .padding(
                                                    start = (12 + (level - 1).coerceAtMost(5) * 16).dp,
                                                    end = 18.dp,
                                                    top = 12.dp,
                                                    bottom = 12.dp
                                                ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasChildren) {
                                                IconButton(
                                                    onClick = {
                                                        collapsedLines = if (line in collapsedLines) collapsedLines - line else collapsedLines + line
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        if (line in collapsedLines) Icons.Outlined.ChevronRight else Icons.Outlined.ExpandMore,
                                                        contentDescription = if (line in collapsedLines) "展开章节" else "折叠章节",
                                                        tint = contentColor.copy(alpha = .68f)
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.width(28.dp))
                                            }
                                            if (isCurrent) {
                                                Box(
                                                    Modifier.width(3.dp).height(24.dp)
                                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                                                )
                                                Spacer(Modifier.width(10.dp))
                                            } else {
                                                Spacer(Modifier.width(13.dp))
                                            }
                                            Text(
                                                heading,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = if (level == 1) 15.sp else 14.sp,
                                                fontWeight = when {
                                                    isCurrent || level == 1 -> FontWeight.SemiBold
                                                    else -> FontWeight.Normal
                                                },
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                                else contentColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ReadestSideTab.ANNOTATIONS -> {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 20.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("标注", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                Surface(shape = RoundedCornerShape(20.dp), color = contentColor.copy(alpha = .08f)) {
                                    Text("${annotations.size}", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        fontSize = 11.sp, color = contentColor.copy(alpha = .72f))
                                }
                            }
                            OutlinedTextField(
                                value = annotationQuery,
                                onValueChange = { annotationQuery = it },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                singleLine = true,
                                placeholder = { Text("搜索标注和笔记") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (annotationQuery.isNotEmpty()) IconButton(onClick = { annotationQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清除")
                                    }
                                }
                            )
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !annotationsWithNotesOnly,
                                        onClick = { annotationsWithNotesOnly = false },
                                        label = { Text("全部") }
                                    )
                                    FilterChip(
                                        selected = annotationsWithNotesOnly,
                                        onClick = { annotationsWithNotesOnly = true },
                                        label = { Text("仅笔记") }
                                    )
                                    if (annotationsWithNotesOnly || excludedAnnotationKinds.isNotEmpty() || excludedAnnotationColors.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                annotationsWithNotesOnly = false
                                                excludedAnnotationKinds = emptySet()
                                                excludedAnnotationColors = emptySet()
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) { Text("重置", fontSize = 11.sp) }
                                    }
                                }
                                if (availableAnnotationKinds.size >= 2) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("样式", fontSize = 11.sp, color = contentColor.copy(alpha = .62f))
                                        availableAnnotationKinds.forEach { kind ->
                                            val included = kind !in excludedAnnotationKinds
                                            FilterChip(
                                                selected = included,
                                                onClick = {
                                                    excludedAnnotationKinds = if (included) excludedAnnotationKinds + kind
                                                    else excludedAnnotationKinds - kind
                                                },
                                                label = { Text(kind, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                                if (availableAnnotationColors.size >= 2) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("颜色", fontSize = 11.sp, color = contentColor.copy(alpha = .62f))
                                        availableAnnotationColors.forEach { hex ->
                                            val included = hex !in excludedAnnotationColors
                                            val swatch = runCatching {
                                                Color(android.graphics.Color.parseColor(hex))
                                            }.getOrDefault(MaterialTheme.colorScheme.primary)
                                            Surface(
                                                modifier = Modifier.size(24.dp).clickable {
                                                    excludedAnnotationColors = if (included) excludedAnnotationColors + hex
                                                    else excludedAnnotationColors - hex
                                                },
                                                shape = CircleShape,
                                                color = swatch,
                                                border = BorderStroke(
                                                    if (included) 2.dp else 1.dp,
                                                    if (included) contentColor.copy(alpha = .78f)
                                                    else contentColor.copy(alpha = .28f)
                                                )
                                            ) {}
                                        }
                                    }
                                }
                            }
                            if (annotations.isEmpty()) {
                                ReadestSideEmpty("暂无摘录", "在正文段落上长按，可将该段保存到这里")
                            } else if (filteredAnnotations.isEmpty()) {
                                ReadestSideEmpty("没有匹配的标注", "尝试修改关键词或筛选条件")
                            } else {
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
                                    itemsIndexed(annotationGroups, key = { index, group -> "$index:${group.key}" }) { _, group ->
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(
                                                group.key,
                                                Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            group.value.forEach { item ->
                                        Row(
                                            Modifier.fillMaxWidth().clickable { onJump(item.position) }
                                                .padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = runCatching { Color(android.graphics.Color.parseColor(item.color)).copy(alpha = .18f) }
                                                    .getOrDefault(MaterialTheme.colorScheme.primary.copy(alpha = .12f))
                                            ) {
                                                Text(item.kind, Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                    fontSize = 9.sp,
                                                    color = runCatching { Color(android.graphics.Color.parseColor(item.color)) }
                                                        .getOrDefault(MaterialTheme.colorScheme.primary))
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.excerpt, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                                    fontSize = 12.sp, lineHeight = 18.sp)
                                                if (item.note.isNotBlank()) {
                                                    Text(item.note, Modifier.padding(top = 5.dp), maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis, fontSize = 11.sp,
                                                        color = contentColor.copy(alpha = .82f))
                                                }
                                                Text("点击返回正文位置", Modifier.padding(top = 5.dp), fontSize = 10.sp,
                                                    color = contentColor.copy(alpha = .58f))
                                            }
                                            IconButton(onClick = { onEditAnnotation(item) }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Outlined.EditNote, contentDescription = "编辑笔记", tint = contentColor.copy(alpha = .65f))
                                            }
                                            IconButton(onClick = { onDeleteAnnotation(item) }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除摘录",
                                                    tint = contentColor.copy(alpha = .65f))
                                            }
                                        }
                                        HorizontalDivider(Modifier.padding(start = 20.dp), color = contentColor.copy(alpha = .12f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ReadestSideTab.SEARCH -> {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            Text("搜索", Modifier.padding(start = 20.dp, end = 18.dp, top = 18.dp, bottom = 10.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = fullTextQuery, onValueChange = { fullTextQuery = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), singleLine = true, placeholder = { Text("搜索本书正文") }, leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) }, trailingIcon = { if (fullTextQuery.isNotEmpty()) IconButton(onClick = { fullTextQuery = "" }) { Icon(Icons.Outlined.Close, contentDescription = "清除搜索") } })
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = searchScope == "book", onClick = { searchScope = "book" }, label = { Text("全书") })
                                FilterChip(selected = searchScope == "chapter", onClick = { searchScope = "chapter" }, label = { Text("当前章节") })
                            }
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = searchMode == "contains", onClick = { searchMode = "contains" }, label = { Text("包含") })
                                FilterChip(selected = searchMode == "whole-words", onClick = { searchMode = "whole-words" }, label = { Text("整词") })
                                FilterChip(selected = searchMode == "regex", onClick = { searchMode = "regex" }, label = { Text("正则") })
                                FilterChip(selected = searchMode == "nearby-words", onClick = { searchMode = "nearby-words" }, label = { Text("附近词") })
                            }
                            if (searchMode == "nearby-words") {
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 20.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("间隔词数", fontSize = 11.sp, color = contentColor.copy(alpha = .68f))
                                    listOf(5, 10, 20, 50).forEach { count ->
                                        FilterChip(
                                            selected = searchNearbyWords == count,
                                            onClick = { searchNearbyWords = count },
                                            label = { Text(count.toString(), fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = searchMatchCase, onClick = { searchMatchCase = !searchMatchCase }, label = { Text("区分大小写") })
                                FilterChip(selected = searchMatchDiacritics, onClick = { searchMatchDiacritics = !searchMatchDiacritics }, label = { Text("区分变音符号") })
                            }
                            if (fullTextQuery.isBlank()) {
                                ReadestSideEmpty("搜索本书内容", "输入关键词，查找当前书籍正文中的匹配段落")
                            } else if (fullTextMatches.isEmpty()) {
                                ReadestSideEmpty("没有找到匹配内容", "试试更短的关键词或检查输入")
                            } else {
                                Text("${fullTextMatches.size} 条匹配结果", Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp), fontSize = 12.sp, color = contentColor.copy(alpha = .68f))
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
                                    itemsIndexed(searchResultGroups, key = { index, group -> "$index:${group.key}" }) { _, group ->
                                        Column(Modifier.fillMaxWidth()) {
                                            Row(
                                                Modifier.fillMaxWidth()
                                                    .clickable {
                                                        collapsedSearchChapters = if (group.key in collapsedSearchChapters) {
                                                            collapsedSearchChapters - group.key
                                                        } else {
                                                            collapsedSearchChapters + group.key
                                                        }
                                                    }
                                                    .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    if (group.key in collapsedSearchChapters) Icons.Outlined.ChevronRight else Icons.Outlined.ExpandMore,
                                                    contentDescription = if (group.key in collapsedSearchChapters) "展开结果" else "折叠结果",
                                                    modifier = Modifier.size(18.dp),
                                                    tint = contentColor.copy(alpha = .62f)
                                                )
                                                Text(group.key, Modifier.weight(1f).padding(start = 4.dp), fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(group.value.size.toString(), fontSize = 11.sp,
                                                    color = contentColor.copy(alpha = .58f))
                                            }
                                            if (group.key !in collapsedSearchChapters) group.value.forEach { match ->
                                                val (lineIndex, excerpt) = match
                                                Column(
                                                    Modifier.fillMaxWidth().clickable { onJumpToLine(lineIndex) }
                                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                                ) {
                                                    Text(excerpt, fontSize = 13.sp, lineHeight = 19.sp,
                                                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                                                    Text("第 ${lineIndex + 1} 行 · 点击定位",
                                                        Modifier.padding(top = 5.dp), fontSize = 10.sp,
                                                        color = contentColor.copy(alpha = .56f))
                                                }
                                                HorizontalDivider(Modifier.padding(start = 20.dp),
                                                    color = contentColor.copy(alpha = .12f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ReadestSideTab.BOOKMARKS -> {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 18.dp, top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("书签", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                Surface(shape = RoundedCornerShape(20.dp), color = contentColor.copy(alpha = .08f)) {
                                    Text("${bookmarks.size}", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.sp, color = contentColor.copy(alpha = .72f))
                                }
                            }
                            if (bookmarks.isEmpty()) {
                                ReadestSideEmpty("还没有书签", "在阅读页顶部点击书签图标，保存当前位置")
                            } else {
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
                                    itemsIndexed(bookmarkGroups, key = { index, group -> "$index:${group.key}" }) { _, group ->
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(
                                                group.key,
                                                Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            group.value.forEach { item ->
                                        Row(
                                            Modifier.fillMaxWidth().clickable { onJump(item.position) }
                                                .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(14.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                                val percent = if (maxPosition > 0) (item.position.toFloat() / maxPosition * 100f).toInt().coerceIn(0, 100) else 0
                                                Text("阅读进度 · $percent%", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (kotlin.math.abs(item.position - currentPosition) < 36) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                                    Text("当前位置", Modifier.padding(horizontal = 6.dp, vertical = 4.dp), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                }
                                            }
                                            IconButton(onClick = { onDeleteBookmark(item) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除书签")
                                            }
                                        }
                                        HorizontalDivider(Modifier.padding(start = 52.dp), color = contentColor.copy(alpha = .18f).copy(alpha = .4f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = contentColor.copy(alpha = .09f), thickness = 0.7.dp)
                Row(
                    Modifier.fillMaxWidth().height(65.dp).padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReadestSideTabButton(
                        modifier = Modifier.weight(1f),
                        selected = selectedTab == ReadestSideTab.TOC,
                        contentColor = contentColor,
                        label = "目录",
                        icon = Icons.Outlined.FormatListBulleted,
                        onClick = { onTabChange(ReadestSideTab.TOC) }
                    )
                    ReadestSideTabButton(
                        modifier = Modifier.weight(1f),
                        selected = selectedTab == ReadestSideTab.ANNOTATIONS,
                        contentColor = contentColor,
                        label = "标注",
                        icon = Icons.Outlined.NoteAlt,
                        onClick = { onTabChange(ReadestSideTab.ANNOTATIONS) }
                    )
                    ReadestSideTabButton(
                        modifier = Modifier.weight(1f),
                        selected = selectedTab == ReadestSideTab.BOOKMARKS,
                        contentColor = contentColor,
                        label = "书签",
                        icon = Icons.Outlined.BookmarkBorder,
                        onClick = { onTabChange(ReadestSideTab.BOOKMARKS) }
                    )
                }
            }
            }
        }
    }
}
}

@Composable
private fun ReadestSideTabButton(
    modifier: Modifier,
    selected: Boolean,
    contentColor: Color,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(50.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) contentColor.copy(alpha = .10f) else Color.Transparent,
        border = null
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(23.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                else contentColor.copy(alpha = .68f)
            )
        }
    }
}

@Composable
private fun ReadestSideEmpty(title: String, description: String) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(description, color = LocalContentColor.current.copy(alpha = .68f), fontSize = 13.sp)
    }
}


private fun readestNormalizeSearch(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
