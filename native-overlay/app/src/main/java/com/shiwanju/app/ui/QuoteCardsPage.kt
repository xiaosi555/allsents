package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.activity.compose.BackHandler
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghajari.compose.lazyswipecards.LazySwipeCards
import com.shiwanju.app.R
import java.util.Calendar


private data class QuoteVisualStyle(
    val name: String,
    val darkBackground: Color, val darkCard: Color, val darkText: Color, val darkDim: Color,
    val lightBackground: Color, val lightCard: Color, val lightText: Color, val lightDim: Color
)

private val quoteVisualStyles = listOf(
    QuoteVisualStyle("主页品牌色 · 出版物",
        Color(0xFF111315), Color(0xFF1C2023), Color(0xFFF1F3F4), Color(0xFFA8B0B6),
        Color(0xFFF7F8F9), Color(0xFFFFFFFF), Color(0xFF17191B), Color(0xFF737B82)),
    QuoteVisualStyle("瑞士排版 · 极简",
        Color(0xFF101820), Color(0xFF18232D), Color(0xFFEAF0F4), Color(0xFFA5B1BC),
        Color(0xFFF4F6F8), Color(0xFFFFFFFF), Color(0xFF17212B), Color(0xFF65717D)),
    QuoteVisualStyle("暗色典藏 · 主题点缀",
        Color(0xFF11100E), Color(0xFF211E19), Color(0xFFF2EBDD), Color(0xFFB8AA91),
        Color(0xFFF5F0E6), Color(0xFFFFFCF4), Color(0xFF29251F), Color(0xFF817565))
)

private data class QuoteCardItem(
    val id: String,
    val tag: String,
    val text: String,
    val author: String,
    val source: String,
    val order: Long
)

private val QuotesAppFont = FontFamily(
    Font(R.font.glaciaiindifference_bold, FontWeight.Bold),
    Font(R.font.glaciaiindifference_regular, FontWeight.Medium),
    Font(R.font.glaciaiindifference_itallic, FontWeight.Thin)
)

private fun quoteEntries(raw: String): List<String> {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isBlank()) return emptyList()
    val blocks = if (normalized.contains("\n\n")) {
        normalized.split(Regex("\\n(?:[ \\t]*\\n)+"))
    } else {
        normalized.lines()
    }
    return blocks.map { block ->
        block.lines().map(String::trim).filter(String::isNotBlank).joinToString("\n")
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
            line.startsWith("——") || line.startsWith("—") -> {
                val attribution = line.trimStart('—', ' ', '　', '：', ':').trim()
                val looksLikeSource = attribution.contains('《') || attribution.contains('〈') ||
                    attribution.contains("出处") || attribution.contains("来源") ||
                    attribution.contains("选自") || attribution.contains("摘自")
                if (looksLikeSource) {
                    if (source.isBlank()) source = attribution
                } else if (author.isBlank()) {
                    author = attribution
                } else if (source.isBlank()) {
                    source = attribution
                }
            }
            else -> body += line
        }
    }
    return QuoteCardItem(
        id = id,
        tag = tag,
        text = body.joinToString("\\n").ifBlank { raw.trim() },
        author = author,
        source = source,
        order = order
    )
}

private fun quoteShareText(item: QuoteCardItem): String = buildString {
    append(item.text)
    if (item.author.isNotBlank()) append("\n——").append(item.author)
    if (item.source.isNotBlank()) append("\n出处：").append(item.source)
}

@Composable
private fun BoxScope.QuoteCardStyleDetails(
    styleIndex: Int,
    item: QuoteCardItem,
    secondaryText: Color,
    isDark: Boolean
) {
    val swissAccent = Color(0xFFE34B42)
    val archiveAccent = if (isDark) Color(0xFFC7A875) else Color(0xFF947443)
    when (styleIndex) {
        0 -> {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(start = 23.dp, top = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(22.dp).height(3.dp).background(AppColors.Theme))
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "QUOTE JOURNAL  /  ${item.tag.uppercase()}",
                    color = secondaryText,
                    fontFamily = QuotesAppFont,
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        1 -> {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(start = 23.dp, top = 21.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text("01", color = swissAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "SWISS TYPE / ${item.tag.uppercase()}",
                        color = secondaryText,
                        fontSize = 9.sp,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.width(34.dp).height(2.dp).background(swissAccent))
                }
            }
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
                    .width(2.dp).height(76.dp).background(swissAccent.copy(alpha = 0.8f))
            )
        }
        else -> {
            Box(
                Modifier.fillMaxSize().padding(12.dp)
                    .border(1.dp, archiveAccent.copy(alpha = 0.58f), CutCornerShape(20.dp))
            )
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(start = 25.dp, top = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(6.dp).background(archiveAccent, CutCornerShape(1.dp)))
                Spacer(Modifier.width(9.dp))
                Text(
                    "ARCHIVE  /  NO. ${(item.order + 1).toString().padStart(2, '0')}",
                    color = archiveAccent,
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun QuoteStyleHeader(styleIndex: Int, secondaryText: Color, isDark: Boolean) {
    val accent = when (styleIndex) {
        0 -> AppColors.Theme
        1 -> Color(0xFFE34B42)
        else -> if (isDark) Color(0xFFC7A875) else Color(0xFF947443)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(if (styleIndex == 1) 4.dp else 18.dp).height(if (styleIndex == 1) 18.dp else 2.dp).background(accent))
        Spacer(Modifier.width(9.dp))
        Text(
            text = when (styleIndex) {
                0 -> "ALLSENTS  /  QUOTE JOURNAL"
                1 -> "01  —  SWISS TYPOGRAPHY"
                else -> "COLLECTED WORDS  /  ARCHIVE"
            },
            color = if (styleIndex == 2) accent else secondaryText,
            fontFamily = QuotesAppFont,
            fontSize = 9.sp,
            letterSpacing = 1.25.sp,
            fontWeight = FontWeight.Bold
        )
        if (styleIndex == 1) {
            Spacer(Modifier.weight(1f))
            Text("GRID 01", color = accent, fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun QuoteAppHeartButton(isLiked: Boolean, tint: Color, onClick: () -> Unit) {
    var isAnimating by remember { mutableStateOf(false) }
    var wasLiked by remember { mutableStateOf(isLiked) }
    if (wasLiked != isLiked) {
        isAnimating = true
        wasLiked = isLiked
    }
    val scaleValue by animateFloatAsState(
        targetValue = if (isAnimating) 1.4f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
        finishedListener = { isAnimating = false }
    )
    val rotation by animateFloatAsState(
        targetValue = if (isAnimating && isLiked) 15f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f)
    )
    Image(
        painter = painterResource(if (isLiked) R.drawable.heart_filled else R.drawable.heart_unfilled),
        contentDescription = "收藏",
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(35.dp).scale(scaleValue).rotate(rotation).clickable {
            isAnimating = true
            onClick()
        }
    )
}


@Composable
private fun QuoteFavoritesPage(
    items: List<QuoteCardItem>,
    onBack: () -> Unit,
    onToggleFavorite: (QuoteCardItem) -> Unit,
    onShare: (QuoteCardItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredItems = remember(items, query) {
        if (query.isBlank()) items
        else items.filter {
            it.text.contains(query, ignoreCase = true) ||
                it.author.contains(query, ignoreCase = true) ||
                it.source.contains(query, ignoreCase = true)
        }
    }

    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                text = "Favorites",
                fontSize = 35.sp,
                fontFamily = QuotesAppFont,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier.padding(vertical = 15.dp, horizontal = 15.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 15.dp, start = 16.dp, end = 16.dp, top = 10.dp),
                maxLines = 1,
                singleLine = true,
                shape = RoundedCornerShape(32.dp),
                placeholder = { Text("Search your favorite quotes...", color = Color.Gray) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.Gray) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color.White)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color(0xFF666666),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLeadingIconColor = Color.White,
                    unfocusedLeadingIconColor = Color.Gray,
                    cursorColor = Color.White
                )
            )

            if (filteredItems.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp)) {
                    items(filteredItems, key = { it.id }) { item ->
                        val gradient = Brush.radialGradient(
                            0.0f to Color(0xFF000000),
                            1.0f to Color(0xFF4D4D4D),
                            radius = 600.0f,
                            tileMode = TileMode.Repeated
                        )
                        Box(
                            Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(gradient)
                                .fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Image(
                                    painter = painterResource(R.drawable.quotation),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(Color(0xFFB8B8B8)),
                                modifier = Modifier.padding(start = 12.dp, top = 10.dp).size(30.dp)
                                )
                                Text(
                                    text = item.text,
                                    fontFamily = QuotesAppFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                    color = Color.White,
                                    lineHeight = 40.sp
                                )
                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = item.author,
                                    color = Color.Gray,
                                    modifier = Modifier.padding(horizontal = 15.dp)
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.send),
                                        contentDescription = "分享",
                                        colorFilter = ColorFilter.tint(Color.White),
                                        modifier = Modifier.size(35.dp).clickable { onShare(item) }
                                    )
                                    Spacer(Modifier.width(15.dp))
                                    QuoteAppHeartButton(isLiked = true, tint = Color(0xFFE56B83)) { onToggleFavorite(item) }
                                }
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (query.isBlank()) "Looks empty...\\n\\nAdd quotes to your favorites to see them here!"
                            else "No matching quotes",
                        color = Color.White,
                        fontFamily = QuotesAppFont,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QuoteCardsPage(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("quote_card_interactions", Context.MODE_PRIVATE)
    }
    var favoriteIds by remember {
        mutableStateOf(prefs.getStringSet("favorite_ids", emptySet())?.toSet().orEmpty())
    }
    var selectedVisualStyle by remember {
        mutableIntStateOf(prefs.getInt("visual_style", 0).coerceIn(0, quoteVisualStyles.lastIndex))
    }
    var styleMenuExpanded by remember { mutableStateOf(false) }
    var showFavoritesPage by remember { mutableStateOf(false) }
    val isDarkAppearance = when (vm.appearanceMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val visualStyle = quoteVisualStyles[selectedVisualStyle]
    val pageBackground = if (isDarkAppearance) visualStyle.darkBackground else visualStyle.lightBackground
    val cardBackground = if (isDarkAppearance) visualStyle.darkCard else visualStyle.lightCard
    val primaryText = if (isDarkAppearance) visualStyle.darkText else visualStyle.lightText
    val secondaryText = if (isDarkAppearance) visualStyle.darkDim else visualStyle.lightDim

    // Daily quote stays fixed for the current calendar day, matching the reference home layout.
    val entries = remember(vm.data.files.text) {
        var order = 0L
        vm.data.files.text.flatMap { module ->
            val tag = module.category.ifBlank { module.name.ifBlank { "未分类" } }
            quoteEntries(module.content).mapIndexed { index, raw ->
                parseQuoteCard(module.id + ":" + index, tag, raw, order++)
            }
        }.sortedByDescending { it.order }
    }
    val dailyQuoteIndex = remember(entries) {
        if (entries.isEmpty()) -1
        else (Calendar.getInstance().get(Calendar.DAY_OF_YEAR) - 1) % entries.size
    }
    val dailyQuote = entries.getOrNull(dailyQuoteIndex)
    val initialDeck = remember(entries, dailyQuoteIndex) {
        if (entries.isEmpty()) emptyList()
        else {
            val firstIndex = (dailyQuoteIndex + 1) % entries.size
            entries.drop(firstIndex) + entries.take(firstIndex)
        }
    }
    var deckItems by remember(initialDeck) { mutableStateOf(initialDeck.toMutableList()) }

    // Style selection affects only colors and surfaces; geometry and typography remain unchanged.
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        // Keep the page background full-bleed, but place all interactive content below system bars.
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
            // Each visual direction has its own editorial identity while preserving the page layout.
            QuoteStyleHeader(selectedVisualStyle, secondaryText, isDarkAppearance)
            // Reference home header: title and daily quote only, no search/category/tool rows.
            Column(Modifier.fillMaxWidth()) {
                androidx.compose.material3.Text(
                    text = "Quote of the day",
                    fontFamily = QuotesAppFont,
                    fontSize = 30.sp,
                    color = primaryText,
                    lineHeight = 40.sp,
                    modifier = Modifier.padding(start = 15.dp, top = 15.dp)
                )
                androidx.compose.material3.Text(
                    text = dailyQuote?.text.orEmpty(),
                    fontFamily = QuotesAppFont,
                    fontWeight = FontWeight.Thin,
                    fontSize = 16.sp,
                    color = primaryText,
                    modifier = Modifier.padding(start = 15.dp, top = 15.dp, end = 15.dp)
                )
            }
            val styleAccent = when (selectedVisualStyle) {
                0 -> AppColors.Theme
                1 -> Color(0xFFE34B42)
                else -> if (isDarkAppearance) Color(0xFFC7A875) else Color(0xFF947443)
            }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 9.dp)
                    .height(if (selectedVisualStyle == 1) 1.dp else 2.dp)
                    .background(styleAccent.copy(alpha = if (selectedVisualStyle == 2) 0.55f else 0.8f))
            )

            if (deckItems.isEmpty()) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        "暂无文案",
                        color = secondaryText,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazySwipeCards(
                    cardColor = Color.Transparent,
                    cardShadowElevation = 0.dp,
                    translateSize = 8.dp,
                    swipeThreshold = 0.3f
                ) {
                    items(deckItems) { item ->
                        // Keep the existing cut-corner card; remove the gradient entirely.
                        val cardShape = CutCornerShape(28.dp)
                        val cardSurface = cardBackground
                        Box(
                            Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                .clip(cardShape)
                                .background(cardSurface)
                                .fillMaxSize()
                        ) {
                            QuoteCardStyleDetails(
                                styleIndex = selectedVisualStyle,
                                item = item,
                                secondaryText = secondaryText,
                                isDark = isDarkAppearance
                            )
                            Image(
                                painter = painterResource(R.drawable.quotation),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(primaryText.copy(alpha = 0.52f)),
                                modifier = Modifier.align(Alignment.TopStart)
                                    .padding(start = 12.dp, top = 15.dp)
                                    .size(30.dp)
                            )

                            Column(
                                Modifier.wrapContentSize()
                                    .background(Color.Transparent)
                                    .align(Alignment.Center)
                            ) {
                                androidx.compose.material3.Text(
                                    text = item.text,
                                    fontFamily = QuotesAppFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 19.sp,
                                    color = primaryText,
                                    lineHeight = 40.sp,
                                    modifier = Modifier.padding(horizontal = 15.dp).fillMaxWidth()
                                )
                                Spacer(Modifier.height(50.dp))
                                androidx.compose.material3.Text(
                                    text = item.author,
                                    color = secondaryText,
                                    modifier = Modifier.padding(horizontal = 15.dp)
                                )
                            }

                            Column(
                                Modifier.wrapContentSize()
                                    .align(Alignment.BottomEnd)
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                QuoteAppHeartButton(
                                    isLiked = item.id in favoriteIds,
                                    tint = if (item.id in favoriteIds) styleAccent else primaryText
                                ) {
                                    val updated = favoriteIds.toMutableSet()
                                    if (item.id in updated) updated.remove(item.id) else updated.add(item.id)
                                    favoriteIds = updated
                                    prefs.edit().putStringSet("favorite_ids", updated.toSet()).apply()
                                }
                                Spacer(Modifier.height(25.dp))
                                Image(
                                    painter = painterResource(R.drawable.send),
                                    contentDescription = "分享",
                                    colorFilter = ColorFilter.tint(primaryText),
                                    modifier = Modifier.size(35.dp).clickable {
                                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                            .putExtra(Intent.EXTRA_TEXT, quoteShareText(item))
                                        context.startActivity(Intent.createChooser(send, "分享文案"))
                                    }
                                )
                            }
                        }
                    }
                    onSwiped { swipedItem, _ ->
                        val swipedQuote = swipedItem as QuoteCardItem
                        deckItems = (deckItems.filterNot { it.id == swipedQuote.id } + swipedQuote).toMutableList()
                    }
                }
            }
        }

        // Favorites entry sits beside the existing style selector.
        Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 52.dp)) {
            IconButton(onClick = { showFavoritesPage = true }) {
                Icon(Icons.Default.FavoriteBorder, contentDescription = "收藏页面", tint = primaryText)
            }
        }

        // Compact style selector floating above the existing content.
        Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp)) {
            IconButton(onClick = { styleMenuExpanded = true }) {
                Icon(Icons.Default.Palette, contentDescription = "切换文案风格", tint = primaryText)
            }
            DropdownMenu(
                expanded = styleMenuExpanded,
                onDismissRequest = { styleMenuExpanded = false },
                modifier = Modifier.background(cardBackground)
            ) {
                quoteVisualStyles.forEachIndexed { index, style ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = (if (selectedVisualStyle == index) "✓  " else "") + style.name,
                                color = if (selectedVisualStyle == index) AppColors.Theme else primaryText
                            )
                        },
                        onClick = {
                            selectedVisualStyle = index
                            prefs.edit().putInt("visual_style", index).apply()
                            styleMenuExpanded = false
                        }
                    )
                }
            }
        }
        }
    }

    if (showFavoritesPage) {
        QuoteFavoritesPage(
            items = entries.filter { it.id in favoriteIds },
            onBack = { showFavoritesPage = false },
            onToggleFavorite = { item ->
                val updated = favoriteIds.toMutableSet()
                updated.remove(item.id)
                favoriteIds = updated
                prefs.edit().putStringSet("favorite_ids", updated.toSet()).apply()
            },
            onShare = { item ->
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, quoteShareText(item))
                context.startActivity(Intent.createChooser(send, "分享文案"))
            }
        )
    }

}
