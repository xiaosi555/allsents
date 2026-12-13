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
import androidx.compose.ui.draw.drawWithCache
import kotlin.random.Random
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
        Color(0xFFF5F0E6), Color(0xFFFFFCF4), Color(0xFF29251F), Color(0xFF817565)),
    QuoteVisualStyle("柔绒典藏 · SOFT VELVET",
        Color(0xFF171513), Color(0xFF29231E), Color(0xFFF3E9DC), Color(0xFFB8A998),
        Color(0xFFF2EAE0), Color(0xFFE6D5C0), Color(0xFF3B3027), Color(0xFF806F5D))
)


private data class QuoteTextureMark(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val length: Float,
    val angle: Float
)

/**
 * Lightweight, deterministic material grain. Marks are generated once per card size/style
 * and clipped by the existing CutCornerShape, so texture never changes card geometry.
 */
private fun Modifier.quoteMaterialTexture(styleIndex: Int, isDark: Boolean): Modifier =
    drawWithCache {
        val random = Random(7319 + styleIndex * 97 + if (isDark) 1 else 0)
        val densityScale = density
        val dotCount = when (styleIndex) { 0 -> 310; 1 -> 440; 2 -> 350; else -> 420 }
        val fiberCount = when (styleIndex) { 0 -> 72; 1 -> 18; 2 -> 125; else -> 1380 }
        val velvetDirection = -0.34f
        val marks = buildList {
            repeat(dotCount + fiberCount) { index ->
                val fiber = index >= dotCount
                val radius = when {
                    styleIndex == 3 && fiber -> (0.20f + random.nextFloat() * 0.26f) * densityScale
                    fiber && styleIndex == 2 -> (0.28f + random.nextFloat() * 0.42f) * densityScale
                    fiber -> (0.22f + random.nextFloat() * 0.28f) * densityScale
                    styleIndex == 1 -> (0.22f + random.nextFloat() * 0.28f) * densityScale
                    else -> (0.25f + random.nextFloat() * 0.48f) * densityScale
                }
                add(
                    QuoteTextureMark(
                        x = random.nextFloat(),
                        y = random.nextFloat(),
                        radius = radius,
                        alpha = when (styleIndex) {
                            0 -> if (fiber) 0.026f else 0.022f
                            1 -> 0.020f
                            2 -> if (fiber) 0.040f else 0.027f
                            else -> if (fiber) 0.035f + random.nextFloat() * 0.035f else 0.022f
                        },
                        length = if (fiber) {
                            when (styleIndex) {
                                2 -> 1.8f + random.nextFloat() * 5.0f
                                3 -> 0.55f + random.nextFloat() * 2.35f
                                else -> 1.1f + random.nextFloat() * 3.2f
                            }
                        } else 0f,
                        angle = if (styleIndex == 3) {
                            velvetDirection + (random.nextFloat() - 0.5f) * 1.05f
                        } else random.nextFloat() * 6.2831853f
                    )
                )
            }
        }
        val grainColor = if (isDark) Color(0xFFFFEEDC) else Color(0xFF594633)
        onDrawBehind {
            if (styleIndex == 3) {
                val velvetBase = if (isDark) {
                    listOf(Color(0xFF29231E), Color(0xFF302820), Color(0xFF26211D))
                } else {
                    listOf(Color(0xFFE6D5C0), Color(0xFFEBDCC9), Color(0xFFDFCCB5))
                }
                drawRect(
                    brush = Brush.linearGradient(velvetBase.map { it.copy(alpha = 0.24f) })
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFFFFE5C5).copy(alpha = 0.055f), Color.Transparent)
                        } else {
                            listOf(Color.White.copy(alpha = 0.20f), Color.Transparent)
                        },
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.26f),
                        radius = size.maxDimension * 0.82f
                    )
                )
            }
            marks.forEach { mark ->
                val x = mark.x * size.width
                val y = mark.y * size.height
                if (mark.length > 0f) {
                    val dx = kotlin.math.cos(mark.angle) * mark.length * densityScale
                    val dy = kotlin.math.sin(mark.angle) * mark.length * densityScale
                    val fiberTint = if (styleIndex == 3) {
                        if (kotlin.math.cos(mark.angle - velvetDirection) >= 0f) {
                            if (isDark) Color(0xFFFFE9CF) else Color(0xFFFFF8EC)
                        } else {
                            if (isDark) Color(0xFF100D0A) else Color(0xFF6A5038)
                        }
                    } else grainColor
                    drawLine(
                        color = fiberTint.copy(alpha = mark.alpha),
                        start = androidx.compose.ui.geometry.Offset(x - dx * 0.5f, y - dy * 0.5f),
                        end = androidx.compose.ui.geometry.Offset(x + dx * 0.5f, y + dy * 0.5f),
                        strokeWidth = mark.radius
                    )
                } else {
                    drawCircle(
                        color = grainColor.copy(alpha = mark.alpha),
                        radius = mark.radius,
                        center = androidx.compose.ui.geometry.Offset(x, y)
                    )
                }
            }
        }
    }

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
    // Keep the card's editorial metadata quiet; the material itself carries the style identity.
    val label = when (styleIndex) {
        0 -> "QUOTE JOURNAL  /  ${item.tag.uppercase()}"
        1 -> "SWISS TYPE  /  ${item.tag.uppercase()}"
        2 -> "ARCHIVE  /  NO. ${(item.order + 1).toString().padStart(2, '0')}"
        else -> "SOFT VELVET  /  ${item.tag.uppercase()}"
    }
    Text(
        text = label,
        modifier = Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 23.dp),
        color = secondaryText.copy(alpha = if (isDark) 0.68f else 0.76f),
        fontFamily = QuotesAppFont,
        fontSize = 8.sp,
        letterSpacing = 1.15.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun QuoteStyleHeader(styleIndex: Int, secondaryText: Color, isDark: Boolean) {
    val label = when (styleIndex) {
        0 -> "PAPER EDITION"
        1 -> "SWISS MATTE"
        2 -> "ARCHIVE EDITION"
        else -> "SOFT VELVET"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = secondaryText.copy(alpha = 0.88f),
            fontFamily = QuotesAppFont,
            fontSize = 9.sp,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun QuoteAppHeartButton(isLiked: Boolean, tint: Color, size: androidx.compose.ui.unit.Dp = 35.dp, onClick: () -> Unit) {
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
        modifier = Modifier.size(size).scale(scaleValue).rotate(rotation).clickable {
            isAnimating = true
            onClick()
        }
    )
}


@Composable
private fun QuoteFavoritesPage(
    items: List<QuoteCardItem>,
    styleIndex: Int,
    isDarkAppearance: Boolean,
    pageBackground: Color,
    cardBackground: Color,
    primaryText: Color,
    secondaryText: Color,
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
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                text = "收藏",
                fontSize = 30.sp,
                fontFamily = QuotesAppFont,
                fontWeight = FontWeight.Medium,
                color = primaryText,
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, start = 16.dp, end = 16.dp, top = 4.dp),
                maxLines = 1,
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("搜索收藏的文案", color = secondaryText) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "搜索", tint = secondaryText) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "清除搜索", tint = primaryText)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = secondaryText.copy(alpha = 0.45f),
                    unfocusedBorderColor = secondaryText.copy(alpha = 0.28f),
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                    focusedLeadingIconColor = primaryText,
                    unfocusedLeadingIconColor = secondaryText,
                    cursorColor = primaryText
                )
            )

            if (filteredItems.isNotEmpty()) {
                LazyColumn(
                    Modifier.fillMaxSize().padding(top = 4.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        val favoriteCardShape = CutCornerShape(28.dp)
                        Box(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(favoriteCardShape)
                                .fillMaxWidth()
                                .background(cardBackground)
                                .quoteMaterialTexture(styleIndex, isDarkAppearance)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.quotation),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(primaryText.copy(alpha = 0.52f)),
                                modifier = Modifier.align(Alignment.TopStart)
                                    .padding(start = 14.dp, top = 14.dp)
                                    .size(24.dp)
                            )
                            Row(
                                modifier = Modifier.align(Alignment.TopEnd)
                                    .padding(top = 9.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.send),
                                    contentDescription = "分享",
                                    colorFilter = ColorFilter.tint(primaryText.copy(alpha = 0.82f)),
                                    modifier = Modifier.size(21.dp).clickable { onShare(item) }
                                )
                                QuoteAppHeartButton(
                                    isLiked = true,
                                    tint = if (styleIndex == 3) {
                                        if (isDarkAppearance) Color(0xFFD0AD7B) else Color(0xFF94704A)
                                    } else primaryText,
                                    size = 22.dp
                                ) { onToggleFavorite(item) }
                            }
                            Column(
                                Modifier.fillMaxWidth().padding(
                                    start = 16.dp, end = 16.dp, top = 52.dp, bottom = 17.dp
                                )
                            ) {
                                Text(
                                    text = item.text,
                                    fontFamily = QuotesAppFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 17.sp,
                                    color = primaryText,
                                    lineHeight = 30.sp
                                )
                                if (item.author.isNotBlank() || item.source.isNotBlank()) {
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = buildString {
                                            if (item.author.isNotBlank()) append("——").append(item.author)
                                            if (item.source.isNotBlank()) {
                                                if (isNotEmpty()) append("  ·  ")
                                                append("出处：").append(item.source)
                                            }
                                        },
                                        color = secondaryText,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (query.isBlank()) "还没有收藏\n\n收藏的文案会显示在这里"
                            else "没有找到匹配的文案",
                        color = primaryText,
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
                2 -> if (isDarkAppearance) Color(0xFFC7A875) else Color(0xFF947443)
                else -> if (isDarkAppearance) Color(0xFFD0AD7B) else Color(0xFF94704A)
            }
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
                                .quoteMaterialTexture(selectedVisualStyle, isDarkAppearance)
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (index == 3) {
                                                if (isDarkAppearance) Color(0xFF29231E) else Color(0xFFE6D5C0)
                                            } else {
                                                if (isDarkAppearance) style.darkCard else style.lightCard
                                            }
                                        )
                                        .then(
                                            if (index == 3) Modifier.quoteMaterialTexture(3, isDarkAppearance)
                                            else Modifier
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = (if (selectedVisualStyle == index) "✓  " else "") + style.name,
                                    color = if (selectedVisualStyle == index) AppColors.Theme else primaryText
                                )
                            }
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
            styleIndex = selectedVisualStyle,
            isDarkAppearance = isDarkAppearance,
            pageBackground = pageBackground,
            cardBackground = cardBackground,
            primaryText = primaryText,
            secondaryText = secondaryText,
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
