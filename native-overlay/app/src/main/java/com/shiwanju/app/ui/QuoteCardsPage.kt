package com.shiwanju.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import java.util.Locale

private enum class QuoteSection { LATEST, POPULAR, TAGS }
private data class QuoteCardItem(
    val id: String,
    val tag: String,
    val text: String,
    val author: String,
    val source: String,
    val image: String,
    val order: Long
)

private val QuoteBlockColors = listOf(
    Color(0xFFF1F3F2), Color(0xFFF3F0EB), Color(0xFFEFF2F5),
    Color(0xFFF4F0F1), Color(0xFFF1F0E9), Color(0xFFEEF2EF)
)

private fun quoteEntries(raw: String): List<String> {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isBlank()) return emptyList()
    val blocks = if (normalized.contains("\n\n")) normalized.split(Regex("\\n(?:[ \\t]*\\n)+")) else normalized.lines()
    return blocks.map { it.lines().map(String::trim).filter(String::isNotBlank).joinToString("\n") }
        .filter(String::isNotBlank)
        .filter(String::isNotBlank)
}

private fun quoteImageCandidates(raw: String): List<String> {
    val urls = urlPattern.findAll(raw).map { it.value.trimEnd(',', ';', ')', ']', '，', '。') }.toList()
    val local = raw.lines().map(String::trim).filter {
        it.startsWith("/") || it.startsWith("file:") || it.startsWith("content:")
    }
    return (urls + local).distinct()
}

private fun parseQuoteEntry(id: String, tag: String, raw: String, image: String, order: Long): QuoteCardItem {
    val lines = raw.lines().map(String::trim).filter(String::isNotBlank)
    var author = ""
    var source = ""
    val body = mutableListOf<String>()
    lines.forEach { line ->
        when {
            line.startsWith("作者：") || line.startsWith("作者:") -> author = line.substringAfter(if ("：" in line) "：" else ":").trim()
            line.startsWith("出处：") || line.startsWith("出处:") || line.startsWith("来源：") || line.startsWith("来源:") ->
                source = line.substringAfter(if ("：" in line) "：" else ":").trim()
            line.startsWith("——") || line.startsWith("—") || line.startsWith("— ") ->
                if (author.isBlank()) author = line.trimStart('—', ' ', '　')
            else -> body += line
        }
    }
    val text = body.joinToString("\n").ifBlank { raw.trim() }
    return QuoteCardItem(
        id = id,
        tag = tag,
        text = text,
        author = author.ifBlank { "佚名" },
        source = source.ifBlank { "未注明出处" },
        image = image,
        order = order
    )
}

@Composable
fun QuoteCardsPage(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var section by remember { mutableStateOf(QuoteSection.LATEST) }
    var selectedTag by remember { mutableStateOf("全部") }
    var selected by remember { mutableStateOf<QuoteCardItem?>(null) }
    val prefs = remember { context.getSharedPreferences("quote_card_interactions", 0) }
    var interactionRevision by remember { mutableIntStateOf(0) }

    val imagePool = remember(vm.data.files.image) {
        vm.data.files.image.flatMap { quoteImageCandidates(it.content) }.distinct()
    }
    val entries = remember(vm.data.files.text, imagePool) {
        var sequence = 0L
        vm.data.files.text.flatMap { module ->
            val tag = module.name.ifBlank { module.category.ifBlank { "未分类" } }
            quoteEntries(module.content).mapIndexed { index, raw ->
                val image = imagePool.randomOrNull().orEmpty()
                parseQuoteEntry("${module.id}:$index", tag, raw, image, sequence++)
            }
        }
    }
    val tags = remember(vm.data.files.text) {
        listOf("全部") + vm.data.files.text.map { it.name.ifBlank { it.category } }.filter(String::isNotBlank).distinct()
    }
    val visible = remember(entries, section, selectedTag) {
        val recent = entries.sortedByDescending { it.order }.take(30)
        val base = if (section == QuoteSection.POPULAR) recent else entries
        val filtered = if (section == QuoteSection.LATEST || selectedTag == "全部") base else base.filter { it.tag == selectedTag }
        // 文案模块未提供逐条发布时间时，按源模块与条目顺序作为时间顺序兜底。
        filtered.sortedByDescending { it.order }
    }

    BackHandler(enabled = selected != null) { selected = null }
    BackHandler(enabled = selected == null) { onBack() }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        if (selected != null) {
            QuoteDetailCard(
                item = selected!!,
                likeCount = remember(selected!!.id, interactionRevision) { prefs.getInt("like:${selected!!.id}", 0) },
                favoriteCount = remember(selected!!.id, interactionRevision) { prefs.getInt("favorite:${selected!!.id}", 0) },
                onLike = {
                    val key = "like:${selected!!.id}"
                    prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
                    interactionRevision++
                },
                onFavorite = {
                    val key = "favorite:${selected!!.id}"
                    prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
                    interactionRevision++
                },
                onShare = {
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "${selected!!.text}\n——${selected!!.author}\n出处：${selected!!.source}")
                    context.startActivity(Intent.createChooser(share, "分享金句"))
                },
                onCopy = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("金句", "${selected!!.text}\n——${selected!!.author}\n出处：${selected!!.source}"))
                },
                onBack = { selected = null }
            )
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppLineIcon("back", "返回", tint = Color(0xFF333333), modifier = Modifier.size(22.dp).clickable { onBack() })
                    Text("文章", Modifier.weight(1f), color = Color(0xFF222222), fontSize = 19.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                    Spacer(Modifier.size(22.dp))
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    listOf("最新" to QuoteSection.LATEST, "热门" to QuoteSection.POPULAR, "标签" to QuoteSection.TAGS).forEach { (label, value) ->
                        Column(Modifier.clickable { section = value; selectedTag = "全部" }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = if (section == value) Color(0xFF202020) else Color(0xFF999999), fontSize = 16.sp, fontWeight = if (section == value) FontWeight.SemiBold else FontWeight.Normal)
                            Spacer(Modifier.height(7.dp))
                            Box(Modifier.width(20.dp).height(2.dp).clip(RoundedCornerShape(2.dp)).background(if (section == value) Color(0xFF333333) else Color.Transparent))
                        }
                    }
                }
                if (section != QuoteSection.LATEST) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tags.forEach { tag ->
                            val active = selectedTag == tag
                            Box(
                                Modifier.clip(RoundedCornerShape(20.dp))
                                    .background(if (active) Color(0xFF252525) else Color(0xFFF3F3F3))
                                    .clickable { selectedTag = tag }
                                    .padding(horizontal = 15.dp, vertical = 8.dp)
                            ) {
                                Text(tag, color = if (active) Color.White else Color(0xFF666666), fontSize = 13.sp)
                            }
                        }
                    }
                }
                if (visible.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无文案内容", color = Color(0xFF999999), fontSize = 14.sp)
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visible, key = { it.id }) { item ->
                            val color = QuoteBlockColors[(item.id.hashCode().ushr(1)) % QuoteBlockColors.size]
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(color)
                                    .clickable { selected = item }.padding(horizontal = 20.dp, vertical = 22.dp)
                            ) {
                                Text(item.text, color = Color(0xFF292929), fontSize = 18.sp, lineHeight = 29.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                Text("—— ${item.author}", color = Color(0xFF888888), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                                Text("出处：${item.source}", color = Color(0xFF999999), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuoteDetailCard(
    item: QuoteCardItem,
    likeCount: Int,
    favoriteCount: Int,
    onLike: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onBack: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 375.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(bottom = 88.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(480.dp).background(Color(0xFFE9ECEF))) {
                if (item.image.isNotBlank()) {
                    AsyncImage(model = item.image, contentDescription = "金句配图", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                ) {
                    Text("名句", color = Color.White, fontSize = 13.sp)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp)) {
                Text(item.text, color = Color(0xFF1A1A1A), fontSize = 28.sp, fontWeight = FontWeight.Medium, lineHeight = 44.8.sp)
                Text(item.author, color = Color(0xFF999999), fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp))
                Text("出处：${item.source}", color = Color(0xFF999999), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            Spacer(Modifier.height(400.dp))
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.White)
                .navigationBarsPadding().height(58.dp).padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clickable(onClick = onLike), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLineIcon("heart", "点赞", tint = Color(0xFF666666), size = 23.dp)
                    Text(likeCount.toString(), color = Color(0xFF666666), fontSize = 14.sp)
                }
                Row(Modifier.clickable(onClick = onFavorite), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLineIcon("star", "收藏", tint = Color(0xFF666666), size = 23.dp)
                    Text(favoriteCount.toString(), color = Color(0xFF666666), fontSize = 14.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                AppLineIcon("share", "分享", tint = Color(0xFF666666), modifier = Modifier.clickable(onClick = onShare), size = 23.dp)
                AppLineIcon("article", "复制文案", tint = Color(0xFF666666), modifier = Modifier.clickable(onClick = onCopy), size = 23.dp)
            }
        }
    }
}
