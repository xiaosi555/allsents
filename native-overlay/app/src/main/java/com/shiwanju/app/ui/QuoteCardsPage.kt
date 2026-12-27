package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
    QuoteVisualStyle("出版物",
        Color(0xFF111315), Color(0xFF1C2023), Color(0xFFF1F3F4), Color(0xFFA8B0B6),
        Color(0xFFF7F8F9), Color(0xFFFFFFFF), Color(0xFF17191B), Color(0xFF737B82)),
    QuoteVisualStyle("瑞士排版",
        Color(0xFF101820), Color(0xFF18232D), Color(0xFFEAF0F4), Color(0xFFA5B1BC),
        Color(0xFFF4F6F8), Color(0xFFFFFFFF), Color(0xFF17212B), Color(0xFF65717D)),
    QuoteVisualStyle("典藏",
        Color(0xFF11100E), Color(0xFF211E19), Color(0xFFF2EBDD), Color(0xFFB8AA91),
        Color(0xFFF5F0E6), Color(0xFFFFFCF4), Color(0xFF29251F), Color(0xFF817565)),
    QuoteVisualStyle("毛绒",
        Color(0xFF171513), Color(0xFF29231E), Color(0xFFF3E9DC), Color(0xFFB8A998),
        Color(0xFFF2EAE0), Color(0xFFE6D5C0), Color(0xFF3B3027), Color(0xFF806F5D))
)


private enum class QuoteMaterial {
    PUBLICATION_PAPER, SWISS_MATTE, ARCHIVE_LEATHER, PLUSH_VELVET
}

private data class QuoteMaterialMark(
    val x: Float, val y: Float, val length: Float, val angle: Float,
    val width: Float, val alpha: Float, val kind: Int
)

/**
 * Reusable material renderer. Palette, material identity and card geometry are independent.
 * Apply after clip(CutCornerShape(28.dp)) so every material remains inside the octagonal card.
 */
private fun Modifier.quoteMaterialTexture(styleIndex: Int, isDark: Boolean): Modifier =
    drawWithCache {
        val material = QuoteMaterial.values()[styleIndex.coerceIn(0, 3)]
        val random = Random(9137 + styleIndex * 131 + if (isDark) 1 else 0)
        val marks = buildList {
            when (material) {
                QuoteMaterial.PUBLICATION_PAPER -> {
                    repeat(520) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(),
                            1.0f + random.nextFloat() * 5.5f, (random.nextFloat() - 0.5f) * 0.22f,
                            0.22f + random.nextFloat() * 0.38f, 0.035f + random.nextFloat() * 0.035f, 0))
                    }
                    repeat(260) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(), 0f, 0f,
                            0.18f + random.nextFloat() * 0.34f, 0.025f + random.nextFloat() * 0.025f, 1))
                    }
                }
                QuoteMaterial.SWISS_MATTE -> repeat(440) {
                    add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(),
                        1.0f + random.nextFloat() * 2.4f,
                        if (it % 2 == 0) 0.7853982f else -0.7853982f,
                        0.20f + random.nextFloat() * 0.22f, 0.022f + random.nextFloat() * 0.018f, 2))
                }
                QuoteMaterial.ARCHIVE_LEATHER -> {
                    repeat(620) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(),
                            0.5f + random.nextFloat() * 4.8f, random.nextFloat() * 6.2831853f,
                            0.24f + random.nextFloat() * 0.48f, 0.035f + random.nextFloat() * 0.045f, 3))
                    }
                    repeat(95) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(),
                            3.0f + random.nextFloat() * 10.0f, random.nextFloat() * 6.2831853f,
                            0.35f + random.nextFloat() * 0.35f, 0.035f + random.nextFloat() * 0.035f, 4))
                    }
                }
                QuoteMaterial.PLUSH_VELVET -> {
                    repeat(1850) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(),
                            0.7f + random.nextFloat() * 3.0f,
                            -0.34f + (random.nextFloat() - 0.5f) * 0.82f,
                            0.22f + random.nextFloat() * 0.28f, 0.045f + random.nextFloat() * 0.055f, 5))
                    }
                    repeat(280) {
                        add(QuoteMaterialMark(random.nextFloat(), random.nextFloat(), 0f, 0f,
                            0.18f + random.nextFloat() * 0.25f, 0.025f + random.nextFloat() * 0.025f, 1))
                    }
                }
            }
        }
        val highlight = if (isDark) Color(0xFFFFE9D1) else Color(0xFFFFFFFF)
        val shadow = if (isDark) Color(0xFF080706) else Color(0xFF574635)
        val grain = if (isDark) Color(0xFFFFEEDC) else Color(0xFF514638)

        onDrawBehind {
            when (material) {
                QuoteMaterial.PUBLICATION_PAPER -> drawRect(
                    brush = Brush.linearGradient(
                        listOf(highlight.copy(alpha = 0.035f), Color.Transparent, shadow.copy(alpha = 0.025f)),
                        start = androidx.compose.ui.geometry.Offset(0f, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height)
                    )
                )
                QuoteMaterial.SWISS_MATTE -> {
                    drawRect(highlight.copy(alpha = if (isDark) 0.018f else 0.055f))
                    val step = 18.dp.toPx()
                    var x = step
                    while (x < size.width) {
                        drawLine(shadow.copy(alpha = 0.025f),
                            androidx.compose.ui.geometry.Offset(x, 0f),
                            androidx.compose.ui.geometry.Offset(x, size.height), 0.45f)
                        x += step
                    }
                }
                QuoteMaterial.ARCHIVE_LEATHER -> drawRect(
                    brush = Brush.linearGradient(
                        listOf(highlight.copy(alpha = 0.10f), Color.Transparent, shadow.copy(alpha = 0.075f)),
                        start = androidx.compose.ui.geometry.Offset(size.width * 0.12f, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height)
                    )
                )
                QuoteMaterial.PLUSH_VELVET -> {
                    drawRect(brush = Brush.linearGradient(
                        colors = listOf(highlight.copy(alpha = if (isDark) 0.075f else 0.15f),
                            Color.Transparent, shadow.copy(alpha = 0.055f)),
                        start = androidx.compose.ui.geometry.Offset(size.width * 0.18f, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width * 0.82f, size.height)
                    ))
                    drawRect(brush = Brush.radialGradient(
                        colors = listOf(highlight.copy(alpha = if (isDark) 0.045f else 0.11f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.32f, size.height * 0.24f),
                        radius = size.maxDimension * 0.72f
                    ))
                }
            }

            marks.forEach { mark ->
                val x = mark.x * size.width
                val y = mark.y * size.height
                val dx = kotlin.math.cos(mark.angle) * mark.length * density
                val dy = kotlin.math.sin(mark.angle) * mark.length * density
                val tint = when (material) {
                    QuoteMaterial.PUBLICATION_PAPER -> if (mark.kind == 0) highlight else grain
                    QuoteMaterial.SWISS_MATTE -> if (mark.kind == 2) shadow else highlight
                    QuoteMaterial.ARCHIVE_LEATHER -> if (mark.kind == 4) shadow else grain
                    QuoteMaterial.PLUSH_VELVET -> if (kotlin.math.cos(mark.angle + 0.34f) >= 0f) highlight else shadow
                }
                if (mark.length > 0f) {
                    drawLine(tint.copy(alpha = mark.alpha),
                        androidx.compose.ui.geometry.Offset(x - dx * 0.5f, y - dy * 0.5f),
                        androidx.compose.ui.geometry.Offset(x + dx * 0.5f, y + dy * 0.5f),
                        mark.width * density)
                    if (material == QuoteMaterial.ARCHIVE_LEATHER && mark.kind == 4) {
                        drawLine(highlight.copy(alpha = mark.alpha * 0.45f),
                            androidx.compose.ui.geometry.Offset(x - dx * 0.5f, y - dy * 0.5f - 0.7f * density),
                            androidx.compose.ui.geometry.Offset(x + dx * 0.5f, y + dy * 0.5f - 0.7f * density),
                            0.35f * density)
                    }
                } else {
                    drawCircle(tint.copy(alpha = mark.alpha), mark.width * density,
                        androidx.compose.ui.geometry.Offset(x, y))
                }
            }

            if (material == QuoteMaterial.ARCHIVE_LEATHER) {
                val inset = 13.dp.toPx()
                val dash = 3.dp.toPx()
                val gap = 3.dp.toPx()
                var sx = inset
                while (sx < size.width - inset) {
                    val ex = (sx + dash).coerceAtMost(size.width - inset)
                    drawLine(highlight.copy(alpha = 0.12f),
                        androidx.compose.ui.geometry.Offset(sx, inset),
                        androidx.compose.ui.geometry.Offset(ex, inset), 0.7f * density)
                    drawLine(shadow.copy(alpha = 0.12f),
                        androidx.compose.ui.geometry.Offset(sx, size.height - inset),
                        androidx.compose.ui.geometry.Offset(ex, size.height - inset), 0.7f * density)
                    sx += dash + gap
                }
            }
        }
    }

internal data class QuoteCardItem(
    val id: String,
    val tag: String,
    val text: String,
    val author: String,
    val source: String,
    val order: Long
)

internal val QuotesAppFont = FontFamily(
    Font(R.font.glaciaiindifference_bold, FontWeight.Bold),
    Font(R.font.glaciaiindifference_regular, FontWeight.Medium),
    Font(R.font.glaciaiindifference_itallic, FontWeight.Thin)
)

internal fun quoteEntries(raw: String): List<String> {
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

// Presentation-only samples; never written to imported/user quote storage.
internal fun defaultDailyQuotes(): List<QuoteCardItem> = listOf(
    Triple("希望是本无所谓有，无所谓无的。这正如地上的路；其实地上本没有路，走的人多了，也便成了路。", "鲁迅", "《故乡》"),
    Triple("一个老城，有山有水，全在天底下晒着阳光，暖和安适地睡着，只等春风来把它们唤醒，这是不是个理想的境界？", "老舍", "《济南的冬天》"),
    Triple("燕子去了，有再来的时候；杨柳枯了，有再青的时候；桃花谢了，有再开的时候。但是，聪明的，你告诉我，我们的日子为什么一去不复返呢？", "朱自清", "《匆匆》"),
    Triple("我在朦胧中，眼前展开一片海边碧绿的沙地来，上面深蓝的天空中挂着一轮金黄的圆月。", "鲁迅", "《故乡》"),
    Triple("寻梦？撑一支长篙，向青草更青处漫溯，满载一船星辉，在星辉斑斓里放歌。", "徐志摩", "《再别康桥》"),
    Triple("像针尖上一滴水滴在大海里，我的日子滴在时间的流里，没有声音，也没有影子。", "朱自清", "《匆匆》"),
    Triple("海内存知己，天涯若比邻。", "王勃", "《送杜少府之任蜀州》"),
    Triple("老年人如秋后之柳，少年人如春前之草；老年人如死海之潴为泽，少年人如长江之初发源。", "梁启超", "《少年中国说》"),
    Triple("悄悄的我走了，正如我悄悄的来；我挥一挥衣袖，不带走一片云彩。", "徐志摩", "《再别康桥》"),
    Triple("行到水穷处，坐看云起时。", "王维", "《终南别业》"),
    Triple("落霞与孤鹜齐飞，秋水共长天一色。", "王勃", "《滕王阁序》"),
    Triple("长风破浪会有时，直挂云帆济沧海。", "李白", "《行路难·其一》"),
    Triple("天生我材必有用，千金散尽还复来。", "李白", "《将进酒》"),
    Triple("举杯邀明月，对影成三人。", "李白", "《月下独酌四首·其一》"),
    Triple("山随平野尽，江入大荒流。", "李白", "《渡荆门送别》"),
    Triple("会当凌绝顶，一览众山小。", "杜甫", "《望岳》"),
    Triple("随风潜入夜，润物细无声。", "杜甫", "《春夜喜雨》"),
    Triple("两个黄鹂鸣翠柳，一行白鹭上青天。", "杜甫", "《绝句》"),
    Triple("野火烧不尽，春风吹又生。", "白居易", "《赋得古原草送别》"),
    Triple("日出江花红胜火，春来江水绿如蓝。", "白居易", "《忆江南》"),
    Triple("春眠不觉晓，处处闻啼鸟。", "孟浩然", "《春晓》"),
    Triple("绿树村边合，青山郭外斜。", "孟浩然", "《过故人庄》"),
    Triple("采菊东篱下，悠然见南山。", "陶渊明", "《饮酒·其五》"),
    Triple("不识庐山真面目，只缘身在此山中。", "苏轼", "《题西林壁》"),
    Triple("竹外桃花三两枝，春江水暖鸭先知。", "苏轼", "《惠崇春江晚景》"),
    Triple("山重水复疑无路，柳暗花明又一村。", "陆游", "《游山西村》"),
    Triple("纸上得来终觉浅，绝知此事要躬行。", "陆游", "《冬夜读书示子聿》"),
    Triple("等闲识得东风面，万紫千红总是春。", "朱熹", "《春日》"),
    Triple("问渠那得清如许？为有源头活水来。", "朱熹", "《观书有感·其一》"),
    Triple("千磨万击还坚劲，任尔东西南北风。", "郑燮", "《竹石》")
).mapIndexed { index, (text, author, source) ->
    QuoteCardItem("default_daily_quote_$index", "经典名句", text, author, source, index.toLong())
}

internal fun parseQuoteCard(id: String, tag: String, raw: String, order: Long): QuoteCardItem {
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
        text = body.joinToString("\n").ifBlank { raw.trim() },
        author = author,
        source = source,
        order = order
    )
}

internal fun quoteShareText(item: QuoteCardItem): String = buildString {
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
        0 -> "PUBLICATION  /  ${item.tag.uppercase()}"
        1 -> "SWISS TYPE  /  ${item.tag.uppercase()}"
        2 -> "ARCHIVE  /  NO. ${(item.order + 1).toString().padStart(2, '0')}"
        else -> "PLUSH  /  ${item.tag.uppercase()}"
    }
    Text(
        text = item.tag,
        modifier = Modifier.align(Alignment.TopStart).padding(start = 52.dp, top = 23.dp),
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
        0 -> "PUBLICATION"
        1 -> "SWISS TYPOGRAPHY"
        2 -> "ARCHIVE"
        else -> "PLUSH"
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
    val heartInteraction = remember { MutableInteractionSource() }
    Image(
        painter = painterResource(if (isLiked) R.drawable.heart_filled else R.drawable.heart_unfilled),
        contentDescription = "收藏",
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size).scale(scaleValue).rotate(rotation).clickable(
            interactionSource = heartInteraction,
            indication = null
        ) {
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
                                    .padding(start = 20.dp, top = 14.dp)
                                    .size(24.dp)
                            )
                            Row(
                                modifier = Modifier.align(Alignment.TopEnd)
                                    .padding(top = 15.dp, end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.send),
                                    contentDescription = "分享",
                                    colorFilter = ColorFilter.tint(primaryText.copy(alpha = 0.52f)),
                                    modifier = Modifier.size(21.dp).clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onShare(item) }
                                )
                                QuoteAppHeartButton(
                                    isLiked = true,
                                    tint = primaryText.copy(alpha = 0.52f),
                                    size = 22.dp
                                ) { onToggleFavorite(item) }
                            }
                            Column(
                                Modifier.fillMaxWidth().padding(
                                    start = 22.dp, end = 16.dp, top = 52.dp, bottom = 17.dp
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
    var sharingQuote by remember { mutableStateOf<QuoteCardItem?>(null) }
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

    val entries = remember(vm.data.files.text) {
        var order = 0L
        vm.data.files.text.flatMap { module ->
            val tag = module.category.ifBlank { module.name.ifBlank { "未分类" } }
            quoteEntries(module.content).mapIndexed { index, raw ->
                parseQuoteCard(module.id + ":" + index, tag, raw, order++)
            }
        }
    }
    val displayEntries = entries.ifEmpty { defaultDailyQuotes() }
    // Shuffle across all categories and source names instead of following file/import order.
    val randomizedEntries = remember(displayEntries) { displayEntries.shuffled() }
    val todayKey = remember {
        val calendar = Calendar.getInstance()
        "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.DAY_OF_YEAR)}"
    }
    // A fresh install gets a random quote immediately; the chosen ID is persisted for this date.
    // On the next date, choose again and avoid repeating yesterday when alternatives exist.
    val dailyQuote = remember(displayEntries, todayKey) {
        if (displayEntries.isEmpty()) {
            null
        } else {
            val savedDate = prefs.getString("daily_quote_date", null)
            val savedId = prefs.getString("daily_quote_id", null)
            val chosen = if (savedDate == todayKey) {
                displayEntries.firstOrNull { it.id == savedId }
            } else null
            val next = chosen ?: run {
                val previousId = savedId
                val candidates = if (displayEntries.size > 1) displayEntries.filterNot { it.id == previousId } else displayEntries
                candidates.random()
            }
            if (savedDate != todayKey || savedId != next.id) {
                prefs.edit()
                    .putString("daily_quote_date", todayKey)
                    .putString("daily_quote_id", next.id)
                    .apply()
            }
            next
        }
    }
    val requestedQuoteId = remember(displayEntries) { prefs.getString("open_quote_id", null) }
    val initialDeck = remember(randomizedEntries, requestedQuoteId) {
        if (requestedQuoteId.isNullOrBlank()) randomizedEntries
        else {
            val requested = randomizedEntries.firstOrNull { it.id == requestedQuoteId }
            if (requested == null) randomizedEntries
            else listOf(requested) + randomizedEntries.filterNot { it.id == requestedQuoteId }
        }
    }
    LaunchedEffect(requestedQuoteId) {
        if (!requestedQuoteId.isNullOrBlank()) {
            prefs.edit().remove("open_quote_id").apply()
        }
    }
    var deckItems by remember(initialDeck) { mutableStateOf(initialDeck.toMutableList()) }

    // Style selection changes palette and reusable material surface; geometry and typography remain unchanged.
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
                                    modifier = Modifier.size(35.dp).clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        sharingQuote = item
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
                            Column(
                                modifier = Modifier.widthIn(min = 112.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = style.name,
                                    color = if (selectedVisualStyle == index) AppColors.Theme else primaryText,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.height(5.dp))
                                Box(
                                    Modifier
                                        .width(22.dp)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            if (selectedVisualStyle == index) AppColors.Theme
                                            else Color.Transparent
                                        )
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
            onShare = { item -> sharingQuote = item }
        )
    }

    sharingQuote?.let { item ->
        QuoteSharePage(vm = vm, item = item, isDarkAppearance = isDarkAppearance) {
            sharingQuote = null
        }
    }
}
