package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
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
private fun QuoteAppHeartButton(isLiked: Boolean, onClick: () -> Unit) {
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
        modifier = Modifier.size(35.dp).scale(scaleValue).rotate(rotation).clickable {
            isAnimating = true
            onClick()
        }
    )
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
        Image(
            painter = painterResource(R.drawable.rainbow_2),
            contentDescription = null,
            modifier = Modifier.size(200.dp).align(Alignment.TopEnd)
        )

        // Keep the page background full-bleed, but place all interactive content below system bars.
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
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
                            Image(
                                painter = painterResource(R.drawable.quotation),
                                contentDescription = null,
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
                                QuoteAppHeartButton(isLiked = item.id in favoriteIds) {
                                    val updated = favoriteIds.toMutableSet()
                                    if (item.id in updated) updated.remove(item.id) else updated.add(item.id)
                                    favoriteIds = updated
                                    prefs.edit().putStringSet("favorite_ids", updated.toSet()).apply()
                                }
                                Spacer(Modifier.height(25.dp))
                                Image(
                                    painter = painterResource(R.drawable.send),
                                    contentDescription = "分享",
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
}
