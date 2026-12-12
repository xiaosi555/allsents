package com.shiwanju.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

private enum class QuoteSection { DISCOVER, FAVORITES }

private data class QuoteCardItem(
    val id: String,
    val tag: String,
    val text: String,
    val author: String,
    val source: String,
    val order: Long
)

private val QuoteCardPalette = listOf(
    Color(0xFFF1F3F2), Color(0xFFF3F0EB), Color(0xFFEFF2F5),
    Color(0xFFF4F0F1), Color(0xFFF1F0E9), Color(0xFFEEF2EF)
)

private fun quoteEntries(raw: String): List<String> {
    val normalized = raw.replace("\\r\\n", "\\n").replace('\\r', '\\n').trim()
    if (normalized.isBlank()) return emptyList()
    val blocks = if (normalized.contains("\\n\\n")) {
        normalized.split(Regex("\\n(?:[ \\t]*\\n)+"))
    } else {
        normalized.lines()
    }
    return blocks.map { block ->
        block.lines().map(String::trim).filter(String::isNotBlank).joinToString("\\n")
    }.filter(String::isNotBlank)
}

private fun parseQuoteCard(id: String, tag: String, raw: String, order: Long): QuoteCardItem {
    val lines = raw.lines().map(String::trim).filter(String::isNotBlank)
    var author = ""
    var source = ""
    val body = mutableListOf<String>()
    lines.forEach { line ->
        when {
            line.startsWith("作者：") || line.startsWith("作者:") ->
                author = line.substringAfter(if ("：" in line) "：" else ":").trim()
            line.startsWith("出处：") || line.startsWith("出处:") ||
                line.startsWith("来源：") || line.startsWith("来源:") ->
                source = line.substringAfter(if ("：" in line) "：" else ":").trim()
            (line.startsWith("——") || line.startsWith("—")) && author.isBlank() ->
                author = line.trimStart('—', ' ', '　')
            else -> body += line
        }
    }
    return QuoteCardItem(
        id = id,
        tag = tag,
        text = body.joinToString("\\n").ifBlank { raw.trim() },
        author = author.ifBlank { "佚名" },
        source = source,
        order = order
    )
}

private fun quoteShareText(item: QuoteCardItem): String = buildString {
    append(item.text)
    append("\\n——")
    append(item.author)
    if (item.source.isNotBlank()) {
        append("\\n出处：")
        append(item.source)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuoteCardsPage(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("quote_card_interactions", Context.MODE_PRIVATE) }
    var favoriteIds by remember {
        mutableStateOf(prefs.getStringSet("favorite_ids", emptySet())?.toSet().orEmpty())
    }
    var section by remember { mutableStateOf(QuoteSection.DISCOVER) }
    var selectedTag by remember { mutableStateOf("全部") }
    var searchText by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val entries = remember(vm.data.files.text) {
        var order = 0L
        vm.data.files.text.flatMap { module ->
            val tag = module.category.ifBlank { module.name.ifBlank { "未分类" } }
            quoteEntries(module.content).mapIndexed { index, raw ->
                parseQuoteCard(module.id + ":" + index, tag, raw, order++)
            }
        }.sortedByDescending { it.order }
    }
    val tags = remember(entries) {
        listOf("全部") + entries.map { it.tag }.distinct().filter(String::isNotBlank)
    }
    val filtered = remember(entries, section, selectedTag, searchText, favoriteIds, refreshKey) {
        val keyword = searchText.trim().lowercase(Locale.ROOT)
        entries.filter { item ->
            val matchesFavorite = section != QuoteSection.FAVORITES || item.id in favoriteIds
            val matchesTag = selectedTag == "全部" || item.tag == selectedTag
            val matchesSearch = keyword.isBlank() ||
                item.text.lowercase(Locale.ROOT).contains(keyword) ||
                item.author.lowercase(Locale.ROOT).contains(keyword) ||
                item.source.lowercase(Locale.ROOT).contains(keyword) ||
                item.tag.lowercase(Locale.ROOT).contains(keyword)
            matchesFavorite && matchesTag && matchesSearch
        }
    }
    val pagerState = rememberPagerState(pageCount = { filtered.size.coerceAtLeast(1) })
    val activeItem = filtered.getOrNull(pagerState.currentPage)
    val activeFavorite = activeItem?.id?.let { it in favoriteIds } == true

    LaunchedEffect(section, selectedTag, searchText, favoriteIds) {
        pagerState.scrollToPage(0)
    }
    BackHandler { onBack() }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().padding(horizontal = 20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLineIcon(
                "back", "返回",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack)
            )
            Text(
                "文案",
                Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            AppLineIcon(
                "edit", "管理文案",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp).clickable { vm.navigateScreen("my:texts") }
            )
        }

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            singleLine = true,
            placeholder = { Text("搜索文案、作者或出处", fontSize = 14.sp) },
            leadingIcon = {
                AppLineIcon("search", "搜索", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
            },
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    AppLineIcon(
                        "close", "清除",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { searchText = "" },
                        size = 18.dp
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.outline,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            listOf("发现" to QuoteSection.DISCOVER, "我的收藏" to QuoteSection.FAVORITES).forEach { pair ->
                val selected = section == pair.second
                Column(
                    Modifier.clickable {
                        section = pair.second
                        selectedTag = "全部"
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        pair.first,
                        color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(7.dp))
                    Box(
                        Modifier.width(20.dp).height(2.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                filtered.size.toString() + " 条",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }

        if (tags.size > 1) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.forEach { tag ->
                    val selected = selectedTag == tag
                    Box(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { selectedTag = tag }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            tag,
                            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppLineIcon("note", tint = MaterialTheme.colorScheme.outline, size = 34.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (section == QuoteSection.FAVORITES) "还没有收藏的文案" else "暂无匹配的文案",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                    if (entries.isEmpty()) {
                        Text(
                            "可从右上角进入文案记录添加内容",
                            color = MaterialTheme.colorScheme.outline,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                pageSpacing = 14.dp
            ) { page ->
                val item = filtered[page]
                val cardColor = if (MaterialTheme.colorScheme.background.luminance() < 0.35f) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    QuoteCardPalette[(item.id.hashCode().ushr(1)) % QuoteCardPalette.size]
                }
                Column(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(cardColor)
                        .padding(horizontal = 26.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        item.tag,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "“",
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        fontSize = 58.sp,
                        lineHeight = 58.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val quoteSize = when {
                        item.text.length > 150 -> 18.sp
                        item.text.length > 90 -> 20.sp
                        item.text.length > 45 -> 23.sp
                        else -> 27.sp
                    }
                    Text(
                        item.text,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = quoteSize,
                        lineHeight = quoteSize * 1.55f,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                    Spacer(Modifier.height(22.dp))
                    Text(
                        item.author,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    if (item.source.isNotBlank()) {
                        Text(
                            item.source,
                            color = MaterialTheme.colorScheme.outline,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 7.dp)
                        )
                    }
                }
            }

            Text(
                (pagerState.currentPage + 1).toString() + " / " + filtered.size,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 10.dp)
            )

            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    Modifier.clickable {
                        val item = activeItem ?: return@clickable
                        val updated = favoriteIds.toMutableSet()
                        if (item.id in updated) updated.remove(item.id) else updated.add(item.id)
                        favoriteIds = updated
                        prefs.edit().putStringSet("favorite_ids", updated.toSet()).apply()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLineIcon(
                        "heart", "收藏",
                        tint = if (activeFavorite) Color(0xFFE45B68) else MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 24.dp
                    )
                    Text(
                        if (activeFavorite) "已收藏" else "收藏",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
                Column(
                    Modifier.clickable {
                        val item = activeItem ?: return@clickable
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("文案", quoteShareText(item)))
                        vm.message = "已复制"
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLineIcon("article", "复制", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 24.dp)
                    Text("复制", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
                Column(
                    Modifier.clickable {
                        val item = activeItem ?: return@clickable
                        val shareIntent = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, quoteShareText(item))
                        context.startActivity(Intent.createChooser(shareIntent, "分享文案"))
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLineIcon("share", "分享", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 24.dp)
                    Text("分享", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
                Column(
                    Modifier.clickable {
                        if (filtered.isNotEmpty()) {
                            val next = (0 until filtered.size).filter { it != pagerState.currentPage }.randomOrNull()
                                ?: pagerState.currentPage
                            scope.launch { pagerState.animateScrollToPage(next) }
                        }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLineIcon("refresh", "随机", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 24.dp)
                    Text("随机", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
        }
    }
}
