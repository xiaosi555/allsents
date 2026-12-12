package com.shiwanju.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawBehind
import androidx.compose.ui.graphics.TileMode
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.aghajari.compose.lazyswipecards.LazySwipeCards
import com.shiwanju.app.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.util.Calendar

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

private data class QuoteImageStyle(
    val name: String,
    val background: Int,
    val foreground: Int,
    val accent: Int
)

private val QuoteImageStyles = listOf(
    QuoteImageStyle("素笺", 0xFFF3F0E9.toInt(), 0xFF30312E.toInt(), 0xFF8A806B.toInt()),
    QuoteImageStyle("雾白", 0xFFF2F4F3.toInt(), 0xFF293432.toInt(), 0xFF66857B.toInt()),
    QuoteImageStyle("暖沙", 0xFFF2E7D8.toInt(), 0xFF493A30.toInt(), 0xFFB27B52.toInt()),
    QuoteImageStyle("墨夜", 0xFF202522.toInt(), 0xFFE8E9E3.toInt(), 0xFFB7C7A5.toInt()),
    QuoteImageStyle("浅蓝", 0xFFE8EFF3.toInt(), 0xFF293B4A.toInt(), 0xFF63879C.toInt()),
    QuoteImageStyle("淡粉", 0xFFF4E9E9.toInt(), 0xFF503A40.toInt(), 0xFFB77C89.toInt())
)

private fun renderQuoteImage(item: QuoteCardItem, style: QuoteImageStyle): Bitmap {
    val width = 1080
    val height = 1440
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(style.background)

    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.accent
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(490f, 138f, 590f, 138f, accentPaint)

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.accent
        textSize = 31f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(item.tag.take(22), width / 2f, 205f, labelPaint)

    val quoteMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.accent
        alpha = 150
        textSize = 132f
        typeface = Typeface.create("serif", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("“", width / 2f, 340f, quoteMarkPaint)

    val maxTextWidth = 820
    var chosenLayout: StaticLayout? = null
    for (size in 62 downTo 38 step 4) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.foreground
            textSize = size.toFloat()
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val candidate = StaticLayout.Builder.obtain(item.text, 0, item.text.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(13f, 1.12f)
            .setIncludePad(false)
            .setMaxLines(15)
            .build()
        chosenLayout = candidate
        if (candidate.height <= 650) break
    }
    val layout = chosenLayout ?: error("文案排版失败")
    canvas.save()
    canvas.translate((width - maxTextWidth) / 2f, 390f + (650f - layout.height).coerceAtLeast(0f) / 2f)
    layout.draw(canvas)
    canvas.restore()

    val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.foreground
        textSize = 34f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("—— " + item.author.take(32), width / 2f, 1160f, authorPaint)

    if (item.source.isNotBlank()) {
        val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.foreground
            alpha = 175
            textSize = 25f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(item.source.take(48), width / 2f, 1215f, sourcePaint)
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.accent
        textSize = 24f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("拾 万 句   ·   ALLSENTS", width / 2f, 1330f, footerPaint)
    return bitmap
}

private fun saveQuoteImage(context: Context, item: QuoteCardItem, style: QuoteImageStyle, share: Boolean, vm: AppViewModel) {
    val bitmap = renderQuoteImage(item, style)
    try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "文案_" + System.currentTimeMillis() + ".png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/拾万句")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建相册文件")
        try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) error("图片写入失败")
            } ?: error("无法打开图片文件")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, done, null, null)
            }
        } catch (error: Throwable) {
            context.contentResolver.delete(uri, null, null)
            throw error
        }
        if (share) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享文案图片"))
        } else {
            vm.toast("图片已保存到相册 / Pictures/拾万句")
        }
    } finally {
        bitmap.recycle()
    }
}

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
            (line.startsWith("——") || line.startsWith("—")) -> {
                val attribution = line.trimStart('—', ' ', '　', '：', ':').trim()
                val looksLikeSource = attribution.contains('《') || attribution.contains('〈') ||
                    attribution.contains("出处") || attribution.contains("来源") ||
                    attribution.contains("选自") || attribution.contains("摘自") ||
                    attribution.contains("《") || attribution.contains("》")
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
        author = author.trim(),
        source = source,
        order = order
    )
}

private fun quoteShareText(item: QuoteCardItem): String = buildString {
    append(item.text)
    append("\n——")
    append(item.author)
    if (item.source.isNotBlank()) {
        append("\n出处：")
        append(item.source)
    }
}

private val QuotesAppFont = FontFamily(
    Font(R.font.glaciaiindifference_bold, FontWeight.Bold),
    Font(R.font.glaciaiindifference_regular, FontWeight.Medium),
    Font(R.font.glaciaiindifference_itallic, FontWeight.Thin)
)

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
    val prefs = remember { context.getSharedPreferences("quote_card_interactions", Context.MODE_PRIVATE) }
    var favoriteIds by remember {
        mutableStateOf(prefs.getStringSet("favorite_ids", emptySet())?.toSet().orEmpty())
    }
    var section by remember { mutableStateOf(QuoteSection.DISCOVER) }
    var showFavoritesPage by remember { mutableStateOf(false) }
    var selectedTag by remember { mutableStateOf("全部") }
    var searchText by remember { mutableStateOf("") }
    var showImageDialog by remember { mutableStateOf(false) }
    var selectedImageStyle by remember { mutableIntStateOf(0) }
    var pendingImageQuote by remember { mutableStateOf<QuoteCardItem?>(null) }
    var pendingImageShare by remember { mutableStateOf(false) }
    val imagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val quote = pendingImageQuote
        if (granted && quote != null) {
            runCatching { saveQuoteImage(context, quote, QuoteImageStyles[selectedImageStyle], pendingImageShare, vm) }
                .onFailure { vm.toast("图片生成失败：" + (it.message ?: "未知错误")) }
        } else if (!granted) {
            vm.toast("需要存储权限才能保存文案图片")
        }
        pendingImageQuote = null
    }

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
    val filtered = remember(entries, section, selectedTag, searchText, favoriteIds) {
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
    val activeItem = deckItems.firstOrNull()
    val activeFavorite = activeItem?.id?.let { it in favoriteIds } == true
    val exportQuoteImage: (Boolean) -> Unit = { share ->
        val quote = activeItem
        if (quote != null) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingImageQuote = quote
                pendingImageShare = share
                imagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                runCatching { saveQuoteImage(context, quote, QuoteImageStyles[selectedImageStyle], share, vm) }
                    .onFailure { vm.toast("图片生成失败：" + (it.message ?: "未知错误")) }
            }
        }
    }

    BackHandler {
        if (showFavoritesPage) showFavoritesPage = false else onBack()
    }

    if (showImageDialog) {
        AlertDialog(
            onDismissRequest = { showImageDialog = false },
            title = { Text("生成文案图片", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("选择图片背景", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        QuoteImageStyles.forEachIndexed { index, style ->
                            Column(
                                Modifier.clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedImageStyle = index }
                                    .padding(3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(42.dp).clip(RoundedCornerShape(9.dp))
                                        .background(Color(style.background))
                                        .then(
                                            if (selectedImageStyle == index)
                                                Modifier.padding(2.dp).background(Color(style.background), RoundedCornerShape(7.dp))
                                            else Modifier
                                        )
                                )
                                Text(
                                    style.name,
                                    color = if (selectedImageStyle == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "将生成 1080 × 1440 高清 PNG 图片，保存到相册后可继续分享。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        showImageDialog = false
                        exportQuoteImage(false)
                    }) { Text("保存图片") }
                    TextButton(onClick = {
                        showImageDialog = false
                        exportQuoteImage(true)
                    }) { Text("保存并分享") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showImageDialog = false }) { Text("取消") }
            }
        )
    }

    if (showFavoritesPage) {
        val favoriteEntries = entries.filter { it.id in favoriteIds }
        val visibleFavorites = favoriteEntries.filter { item ->
            val query = searchText.trim()
            query.isBlank() || item.text.contains(query, ignoreCase = true) ||
                item.author.contains(query, ignoreCase = true)
        }
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 18.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppLineIcon("back", "返回", Color.White,
                    Modifier.size(42.dp).clickable { showFavoritesPage = false })
                Text("Favorites", color = Color.White, fontSize = 30.sp,
                    fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedTextField(
                value = searchText, onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                singleLine = true,
                placeholder = { Text("Search your favorite quotes...", color = Color.Gray) },
                leadingIcon = { AppLineIcon("search", "搜索", Color.Gray) },
                trailingIcon = {
                    if (searchText.isNotEmpty()) AppLineIcon("close", "清除", Color.White,
                        Modifier.clickable { searchText = "" })
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White, unfocusedBorderColor = Color.Gray,
                    cursorColor = Color.White
                )
            )
            if (visibleFavorites.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (favoriteEntries.isEmpty()) "Looks empty..." else "没有找到相关文案",
                        color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
                    lazyColumnItems(visibleFavorites, key = { it.id }) { item ->
                        val favoriteBrush = Brush.radialGradient(
                            0.0f to Color(0xFF000000), 1.0f to Color(0xFF4D4D4D),
                            radius = 600f, tileMode = TileMode.Repeated
                        )
                        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(20.dp)).background(favoriteBrush)) {
                            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                Text("“", color = Color.White, fontSize = 30.sp,
                                    modifier = Modifier.padding(start = 12.dp))
                                Text(item.text, color = Color.White, fontSize = 18.sp, lineHeight = 40.sp,
                                    fontWeight = FontWeight.Normal,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp))
                                if (item.author.isNotBlank()) {
                                    Spacer(Modifier.height(20.dp))
                                    Text(item.author, color = Color.Gray, modifier = Modifier.padding(horizontal = 15.dp))
                                }
                                Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 10.dp, top = 12.dp),
                                    horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                    AppLineIcon("share", "分享", Color.White,
                                        Modifier.size(35.dp).clickable {
                                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                                .putExtra(Intent.EXTRA_TEXT, quoteShareText(item))
                                            context.startActivity(Intent.createChooser(send, "分享文案"))
                                        })
                                    Spacer(Modifier.width(15.dp))
                                    AppLineIcon("heart", "取消收藏", Color(0xFFE45B68),
                                        Modifier.size(35.dp).clickable {
                                            val updated = favoriteIds.toMutableSet().apply { remove(item.id) }
                                            favoriteIds = updated
                                            prefs.edit().putStringSet("favorite_ids", updated.toSet()).apply()
                                        })
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
            Image(
                painter = painterResource(R.drawable.rainbow_2),
                contentDescription = null,
                modifier = Modifier.size(200.dp).align(Alignment.TopEnd)
            )
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = "Quote of the day",
                        fontFamily = QuotesAppFont,
                        fontSize = 30.sp,
                        color = Color.White,
                        lineHeight = 40.sp,
                        modifier = Modifier.padding(start = 15.dp, top = 15.dp)
                    )
                    Text(
                        text = dailyQuote?.text.orEmpty(),
                        fontFamily = QuotesAppFont,
                        fontWeight = FontWeight.Thin,
                        fontSize = 16.sp,
                        color = Color.White,
                        modifier = Modifier.padding(start = 15.dp, top = 15.dp, end = 15.dp)
                    )
                }
                if (deckItems.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("暂无文案", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                    }
                } else {
                    LazySwipeCards(
                        cardColor = Color.Transparent,
                        cardShadowElevation = 0.dp,
                        translateSize = 8.dp,
                        swipeThreshold = 0.3f
                    ) {
                        items(deckItems) { item ->
                            val cardShape = CutCornerShape(28.dp)
                            Box(
                                Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                                    .fillMaxSize()
                                    .clip(cardShape)
                                    .drawBehind {
                                        val cut = 28.dp.toPx().coerceAtMost(size.minDimension / 2f)
                                        val cardPath = Path().apply {
                                            moveTo(cut, 0f)
                                            lineTo(size.width - cut, 0f)
                                            lineTo(size.width, cut)
                                            lineTo(size.width, size.height - cut)
                                            lineTo(size.width - cut, size.height)
                                            lineTo(cut, size.height)
                                            lineTo(0f, size.height - cut)
                                            lineTo(0f, cut)
                                            close()
                                        }
                                        val cardGradient = Brush.verticalGradient(
                                            colors = listOf(Color(0xFF000000), Color(0xFF4D4D4D)),
                                            startY = 0f,
                                            endY = size.height
                                        )
                                        drawPath(path = cardPath, brush = cardGradient)
                                    }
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
                                    Text(
                                        text = item.text,
                                        fontFamily = QuotesAppFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 19.sp,
                                        color = Color.White,
                                        lineHeight = 40.sp,
                                        modifier = Modifier.padding(horizontal = 15.dp).fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(50.dp))
                                    Text(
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
}
