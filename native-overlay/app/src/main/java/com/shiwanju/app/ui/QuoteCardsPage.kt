package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghajari.compose.lazyswipecards.LazySwipeCards
import com.shiwanju.app.R
import java.util.Calendar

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

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(R.drawable.rainbow_2),
            contentDescription = null,
            modifier = Modifier.size(200.dp).align(Alignment.TopEnd)
        )

        Column(Modifier.fillMaxSize()) {
            // Reference home header: title and daily quote only, no search/category/tool rows.
            Column(Modifier.fillMaxWidth()) {
                androidx.compose.material3.Text(
                    text = "Quote of the day",
                    fontFamily = QuotesAppFont,
                    fontSize = 30.sp,
                    color = Color.White,
                    lineHeight = 40.sp,
                    modifier = Modifier.padding(start = 15.dp, top = 15.dp)
                )
                androidx.compose.material3.Text(
                    text = dailyQuote?.text.orEmpty(),
                    fontFamily = QuotesAppFont,
                    fontWeight = FontWeight.Thin,
                    fontSize = 16.sp,
                    color = Color.White,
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
                        color = Color.White.copy(alpha = 0.7f),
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
                        // The eight-cut card is retained as the requested AllSents adaptation;
                        // the gradient itself is the card background, not a separate overlay.
                        val cardShape = CutCornerShape(28.dp)
                        // Enlarge the radial radius while keeping the original color endpoint
                        // at the same physical distance from the center.
                        val originalRadiusPx = with(LocalDensity.current) {
                            LocalConfiguration.current.screenWidthDp.dp.toPx() * 0.78f
                        }
                        val expandedRadiusPx = originalRadiusPx * 4f
                        val originalEndPosition = originalRadiusPx / expandedRadiusPx
                        val cardGradient = Brush.radialGradient(
                            0.0f to Color(0xFF000000),
                            originalEndPosition to Color(0xFF4D4D4D),
                            radius = expandedRadiusPx,
                            tileMode = androidx.compose.ui.graphics.TileMode.Clamp
                        )
                        Box(
                            Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                .clip(cardShape)
                                .background(cardGradient)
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
                                    color = Color.White,
                                    lineHeight = 40.sp,
                                    modifier = Modifier.padding(horizontal = 15.dp).fillMaxWidth()
                                )
                                Spacer(Modifier.height(50.dp))
                                androidx.compose.material3.Text(
                                    text = item.author,
                                    color = Color.Gray,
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
    }
}
