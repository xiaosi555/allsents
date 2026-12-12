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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.absoluteValue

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
            (line.startsWith("——") || line.startsWith("—")) && author.isBlank() ->
                author = line.trimStart('—', ' ', '　')
            else -> body += line
        }
    }
    return QuoteCardItem(
        id = id,
        tag = tag,
        text = body.joinToString("\n").ifBlank { raw.trim() },
        author = author.ifBlank { "佚名" },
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
    var showImageDialog by remember { mutableStateOf(false) }
    var selectedImageStyle by remember { mutableIntStateOf(0) }
    var pendingImageQuote by remember { mutableStateOf<QuoteCardItem?>(null) }
    var pendingImageShare by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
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
    val pagerState = rememberPagerState(pageCount = { filtered.size.coerceAtLeast(1) })
    val activeItem = filtered.getOrNull(pagerState.currentPage)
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

    LaunchedEffect(section, selectedTag, searchText) {
        pagerState.scrollToPage(0)
    }
    BackHandler { onBack() }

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

        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "让每一句，都有回响",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 25.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "滑动卡片，遇见打动你的文字",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${entries.size} 句灵感",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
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
                contentPadding = PaddingValues(horizontal = 25.dp, vertical = 12.dp),
                pageSpacing = 12.dp
            ) { page ->
                val item = filtered[page]
                val cardColor = if (MaterialTheme.colorScheme.background.luminance() < 0.35f) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    QuoteCardPalette[(item.id.hashCode().ushr(1)) % QuoteCardPalette.size]
                }
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                Column(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            val distance = pageOffset.coerceIn(0f, 1f)
                            val scale = 1f - distance * 0.055f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - distance * 0.20f
                            rotationZ = (pagerState.currentPageOffsetFraction * 2.2f).coerceIn(-2.2f, 2.2f)
                            translationY = distance * 10.dp.toPx()
                        }
                        .shadow(18.dp, RoundedCornerShape(26.dp))
                        .clip(RoundedCornerShape(26.dp))
                        .background(cardColor)
                        .padding(horizontal = 28.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 13.dp, vertical = 6.dp)
                    ) {
                        Text(
                            item.tag,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
                    Spacer(Modifier.height(26.dp))
                    Box(
                        Modifier.width(34.dp).height(2.dp).clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    )
                    Spacer(Modifier.height(18.dp))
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
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 3.dp)
            )
            Text(
                "左右滑动，切换下一句",
                color = MaterialTheme.colorScheme.outline,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 9.dp)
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
                Column(
                    Modifier.clickable { showImageDialog = true },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLineIcon("image", "生成图片", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 24.dp)
                    Text("图片", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
        }
    }
}
