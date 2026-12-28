package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PRESET_ARTICLE_URLS = listOf(
    "https://mp.weixin.qq.com/s/4xP5VYp3GvdG9rqmfBV0SA",
    "https://mp.weixin.qq.com/s/8UQW6zeMaAj1c9vLVWwVoQ",
    "https://mp.weixin.qq.com/s/N6bEjhRl_JgkB0ROCe06iQ",
    "https://mp.weixin.qq.com/s/_fdRm1kqhqVgDHAjFUZMuw",
    "https://mp.weixin.qq.com/s/D7-94sox-3IoHuItw-aT3g",
    "https://mp.weixin.qq.com/s/R279U8qofxh82xIZjBaHFg",
    "https://mp.weixin.qq.com/s/iHdD4tIHmwZN8y3dLXyJDw",
    "https://mp.weixin.qq.com/s/RhpXmRcOugO4Ntt2KEv_XA",
    "https://mp.weixin.qq.com/s/XAe9HCel5rTCrjmR9NvTgQ",
    "https://mp.weixin.qq.com/s/s5WcvBwZIK2pBumcpA5thQ",
    "https://mp.weixin.qq.com/s/ipYzJspRfMtQbUUG19pT1w",
    "https://mp.weixin.qq.com/s/bOT_jhq7Z2u7lQJl6kHCkA",
    "https://mp.weixin.qq.com/s/x9jsTTBO2XVaN93qcUu4Lw"
)
private val PRESET_ARTICLE_TITLES = listOf(
    "二字朋友圈，太有感觉了🧸",
    "快背下来，吵架能秒杀对方的搞笑句子",
    "普普通通，却喜欢了很久的文案",
    "建议一辈子都不改的微信个签",
    "九字朋友圈，太有感觉了",
    "你抑郁个锤子，被这段话骂醒了",
    "建议一辈子都不改的微信个签",
    "可以置顶很久的清醒文案",
    "背下来，旺自己的金句",
    "挑一句，去笑死你的朋友圈",
    "抄一句，朋友圈笑到断气的搞笑句子",
    "旺自己的金句，拿一句旺自己吧",
    "发朋友圈笑死人的搞笑句子"
)
internal val PRESET_ARTICLE_COVERS = listOf(
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWPicIckfNGVfFFRv9eic2oz4mbhJXj1k4eX92kKkm6IvmoHY21wpr3FOYdBpbWpsMNEusv1NbPmbQGYvwyg84NfyDeQia03SibicZpM/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWMDjkS25MtwJicwo3QBxOc3IuLcwth0a4cau0cvKD71WSq9CxVUWDa4KT1xzibv3Hlc90YOw1cTL6ic1S4eE1S4MCVdCn0aicRnIWE/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWPPNaWcE2EyTvnFicCTicMibu5WTzTOJ4Ud57Z7qjoqb97nBcxTc5KTFSrZcUAlKmdZ1zkWLYPTd466iczbFftROcAdlu3cNsaniaHo/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/sz_mmbiz_jpg/cKZHCJzxwWPTprrXTTqC6d8bXgnI0U5RGia0BaZ1rLAdkqq0dKEbvkEPAE0RsNXy8SuEy4KEFbQvNCaCzOLiaEUZnmJLWS2vjiaD8tDhXSg3sw/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/sz_mmbiz_jpg/cKZHCJzxwWP7nRR6UyjCfQicv2ic9kAhVZJy6udwv5da44R4uEOiabibarHgTcpqlnlTZRLqgUuhStgPIBwMQ3m4qUxRLI4WbhickY4icHSxQichT0/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/sz_mmbiz_jpg/cKZHCJzxwWPiaeWeIubibOaBSKVmmkkRvRia8ZZeNPQgaZna7jQqen1Y288rD379AgGV2BNojaj8p8UHMSoet8R9sGfGbmasjj1bbTOqHPbyow/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWOOrBib3EPzvDK2G4cSJIEVc91Re9z0F0ibg953MjMb4zT9CGMx0uzHI1vROYgIeJkBR6nyOHyLRuS89iacJoxunez8YmojIe13d4/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWMBAib5XGDfd1mzuZCbW27ohnjIYWSPAjba8aXYThG2ygcAq7PIANDnE0PBhaIdKSeAtLd74mb7ibg2GicwFvlv8ZLQIloBUGFE1I/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/sz_mmbiz_jpg/cKZHCJzxwWNt60C2YXg7vibcote0gqv35hcCTd4m5R1liaxZruQP1dhWymFRia7NqzQmiaZYiaVMTnAyDEgKc7JTEic3qqZZl9ggW3N0AmNt8Uibq0/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWNicelaOlic0qTQLz98MDL3cQmXm3Trr03sNu0eSkJiaAyJTsm0qIDG1ic0y4vHLcTx3MWPwpZhGBbDQWj9qFw67T9iaXuSjy9dwMzw/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/sz_mmbiz_jpg/cKZHCJzxwWNYUH2Yt3vwa0XtOVAoSAEYwJmhccCGicX5Q3IicHjoYlI9Qr3xot4mtYQshqWD7iaugyicBlopdB2IYJGsWdVWib7uk95JR9iaSk6hA/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWN2Gzp1tRgBFlwEgGY7Sm3jsiblibZXoibbKHz1ljY23jLxkrAD24DsBPVKJ4KZXcuTPoT1zVz7lC2aMY9PJKoaia99QQY2buRCPjU/0?wx_fmt=jpeg",
    "https://mmbiz.qpic.cn/mmbiz_jpg/cKZHCJzxwWPsIBFSFVyYMiaFSUQjwZBTXBZrVdMr92JK0cktQT8OJGv1UxAvZyrj7ZG3GgAQnBjZxBMjH0diaslogia9pf2dsS63EPFbZavglU/0?wx_fmt=jpeg"
)
internal const val OFFICIAL_AVATAR = "https://mmbiz.qpic.cn/sz_mmbiz_png/rpicN7OehSy7qNDoI9pnJMUbM2c9d38f0TpRibQ2icA6nOePn4buH2buUId7xfRLVGibkFtib7oIib7LCBcyXqHjOOMQ/640?wx_fmt=png&from=appmsg"
private val FeedGreen = Color(0xFF07C160)

/** 首页启动时预热公众号头像和全部文章封面，进入公众号页面可直接命中图片缓存。 */
internal fun preloadOfficialAccountImages(context: Context) {
    val imageLoader = context.applicationContext.imageLoader
    (PRESET_ARTICLE_COVERS + OFFICIAL_AVATAR).distinct().forEach { url ->
        val request = ImageRequest.Builder(context.applicationContext)
            .data(url)
            .size(480, 270)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
        imageLoader.enqueue(request)
    }
}
internal data class OfficialArticle(val url: String, val title: String = "", val summary: String = "", val cover: String = "", val images: List<String> = emptyList(), val publishedAt: String = "")
internal class OfficialArticleStore(context: android.content.Context) {
    private val file = File(context.filesDir, "official_articles.json")
    private val gson = Gson()
    fun load(): List<OfficialArticle> = runCatching {
        if (!file.exists()) emptyList() else gson.fromJson<List<OfficialArticle>>(file.readText(Charsets.UTF_8), object : TypeToken<List<OfficialArticle>>() {}.type) ?: emptyList()
    }.getOrDefault(emptyList())
    fun save(items: List<OfficialArticle>) { runCatching { file.writeText(gson.toJson(items), Charsets.UTF_8) } }
}

/** 首页与公众号文章页共用同一份预设及本地导入文章数据。 */
internal fun loadOfficialArticlesForHome(context: Context): List<OfficialArticle> {
    val cached = OfficialArticleStore(context.applicationContext).load()
    val byUrl = cached.associateBy { it.url }
    val presets = PRESET_ARTICLE_URLS.mapIndexed { index, url ->
        (byUrl[url] ?: OfficialArticle(url))
            .copy(title = PRESET_ARTICLE_TITLES[index], cover = PRESET_ARTICLE_COVERS[index])
    }
    return (presets + cached.filterNot { it.url in PRESET_ARTICLE_URLS })
        .filter { it.url.isNotBlank() && it.title.isNotBlank() && it.cover.isNotBlank() }
}

private object OfficialArticleImporter {
    fun fetch(url: String): OfficialArticle {
        require(url.startsWith("https://mp.weixin.qq.com/s/")) { "无效的微信文章链接" }
        val doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36 MicroMessenger").timeout(18000).get()
        fun meta(selector: String): String = doc.selectFirst(selector)?.attr("content")?.trim().orEmpty()
        val title = meta("meta[property=og:title]").ifBlank { doc.selectFirst("#activity-name")?.text()?.trim().orEmpty() }
        val summary = meta("meta[property=og:description]").ifBlank { meta("meta[name=description]") }
        // The feed card must use the article cover, not the first images inside the article body.
        val cover = doc.selectFirst("#js_cover")?.let { it.attr("data-src").ifBlank { it.attr("src") } }
            ?.takeIf { it.startsWith("http") }
            ?: meta("meta[property=og:image]").ifBlank { meta("meta[name=twitter:image]") }
        val images = listOf(cover).filter { it.isNotBlank() }
        val date = doc.selectFirst("#publish_time")?.text()?.trim().orEmpty()
        return OfficialArticle(url, title, summary, cover, images, date)
    }
}

@Composable
fun OfficialAccountPage(onBack: () -> Unit) {
    val feedDark = AppColors.MyBg.luminance() < 0.5f
    val feedBackground = if (feedDark) AppColors.MyBg else Color(0xFFF0F0F0)
    val feedSurface = if (feedDark) AppColors.MyCard else Color.White
    val feedPrimary = if (feedDark) AppColors.MyText else Color(0xFF191919)
    val feedSecondary = if (feedDark) AppColors.MyHint else Color.Gray
    val feedMuted = if (feedDark) AppColors.MyHint else Color(0xFFB8B8B8)
    val feedDivider = if (feedDark) AppColors.MyHint.copy(alpha = 0.25f) else Color(0xFFEFEFEF)
    val feedPlaceholder = if (feedDark) AppColors.MyCard else Color(0xFFE8F3E8)
    val feedLink = if (feedDark) Color(0xFF7AB8E8) else Color(0xFF1685D1)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { OfficialArticleStore(context.applicationContext) }
    val initialArticles = remember(store) {
        val cached = store.load()
        val byUrl = cached.associateBy { it.url }
        val presets = PRESET_ARTICLE_URLS.mapIndexed { index, url ->
            (byUrl[url] ?: OfficialArticle(url)).copy(title = PRESET_ARTICLE_TITLES[index], cover = PRESET_ARTICLE_COVERS[index])
        }
        presets + cached.filterNot { it.url in PRESET_ARTICLE_URLS }
    }
    var articles by remember { mutableStateOf(initialArticles) }
    var busy by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var syncedAt by remember { mutableStateOf("") }
    var showArticleInfo by remember { mutableStateOf(false) }
    val favoritePrefs = remember(context) { context.getSharedPreferences("official_account", Context.MODE_PRIVATE) }
    var accountFavorite by remember { mutableStateOf(favoritePrefs.getBoolean("favorite", false)) }
    val toggleAccountFavorite = {
        accountFavorite = !accountFavorite
        favoritePrefs.edit().putBoolean("favorite", accountFavorite).apply()
    }

    fun save(items: List<OfficialArticle>) {
        val unique = items.distinctBy { it.url }
        val byUrl = unique.associateBy { it.url }
        val presets = PRESET_ARTICLE_URLS.mapIndexed { index, url ->
            (byUrl[url] ?: OfficialArticle(url)).copy(title = PRESET_ARTICLE_TITLES[index], cover = PRESET_ARTICLE_COVERS[index])
        }
        articles = presets + unique.filterNot { it.url in PRESET_ARTICLE_URLS }
        store.save(articles)
    }
    suspend fun fetchBatch(items: List<OfficialArticle>): List<OfficialArticle> = coroutineScope {
        val gate = Semaphore(4)
        items.map { old ->
            async {
                gate.withPermit {
                    runCatching {
                        withContext(Dispatchers.IO) { OfficialArticleImporter.fetch(old.url) }
                    }.getOrDefault(old)
                }
            }
        }.awaitAll()
    }
    suspend fun importUrl(raw: String): Boolean {
        val url = raw.trim()
        if (!url.startsWith("https://mp.weixin.qq.com/s/")) { notice = "请粘贴有效的微信公众号文章链接"; return false }
        busy = true
        notice = ""
        return try {
            val item = withContext(Dispatchers.IO) { OfficialArticleImporter.fetch(url) }
            save(listOf(item) + articles.filterNot { it.url == url })
            syncedAt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date())
            item.title.isNotBlank() && item.cover.isNotBlank()
        } catch (_: Exception) {
            if (articles.none { it.url == url }) save(listOf(OfficialArticle(url, "微信文章（信息待获取）")) + articles)
            notice = "暂时无法读取文章详情，链接已保存，仍可点击卡片在微信中打开。"
            false
        } finally { busy = false }
    }
    suspend fun refresh() {
        if (busy) return
        busy = true
        notice = ""
        val updated = fetchBatch(articles)
        save(updated)
        syncedAt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date())
        busy = false
        if (updated.all { it.title.isBlank() || it.cover.isBlank() }) notice = "文章链接已保留；部分详情暂不可用，可稍后手动刷新。"
    }
    LaunchedEffect(Unit) {
        // 标题和封面已内置，首次进入直接显示，不再等待网络抓取。
        save(articles)
    }
    BackHandler { onBack() }
    val listState = rememberLazyListState()
    // 只有完整资料区滚出可视区域后才显示紧凑吸顶栏；回到资料区即隐藏。
    // 通过 AnimatedVisibility 进行淡入和轻微上滑，避免页面初始状态提前显示。
    val showCompactProfile by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    Box(Modifier.fillMaxSize().background(feedBackground).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().background(feedBackground)) {
        Box(Modifier.fillMaxWidth().height(54.dp).background(feedSurface)) {
        Box(Modifier.align(Alignment.Center)) {
            if (showCompactProfile) {
                CompactProfileVisibility(true, accountFavorite, toggleAccountFavorite)
            } else {
                Text("公众号", fontSize = 19.sp, color = feedPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = feedMuted, modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Outlined.Search, "搜索", tint = feedMuted, modifier = Modifier.size(19.dp)) }
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, "更多", tint = feedMuted, modifier = Modifier.size(19.dp)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(feedSurface)) {
                    DropdownMenuItem(text = { Text("添加文章链接", color = feedPrimary) }, onClick = { menu = false; adding = true })
                    DropdownMenuItem(text = { Text("刷新文章列表", color = feedPrimary) }, onClick = { menu = false; scope.launch { refresh() } })
                    DropdownMenuItem(text = { Text("查看文章资料（临时）", color = feedPrimary) }, onClick = { menu = false; showArticleInfo = true })
                }
            }
        }
        }
        if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().background(feedSurface).padding(12.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = feedPrimary, unfocusedTextColor = feedPrimary, focusedContainerColor = feedSurface, unfocusedContainerColor = feedSurface, focusedPlaceholderColor = feedSecondary, unfocusedPlaceholderColor = feedSecondary), placeholder = { Text("搜索文章标题") })
        val shown = articles.filter { !searching || query.isBlank() || it.title.contains(query, true) }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                item(key = "profile") {
                    Column(Modifier.fillMaxWidth().background(feedSurface)) {
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = OFFICIAL_AVATAR,
                                contentDescription = "拾万句公众号头像",
                                modifier = Modifier.size(76.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("拾万句", color = feedPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                                    IconButton(onClick = toggleAccountFavorite, modifier = Modifier.padding(start = 3.dp).size(19.dp)) {
                                        RoundedFavoriteStar(color = if (accountFavorite) Color(0xFFFFB800) else feedMuted, modifier = Modifier.size(19.dp).semantics { contentDescription = if (accountFavorite) "取消收藏" else "收藏" })
                                    }
                                    Text(" ›", color = feedMuted, fontSize = 25.sp)
                                }
                                Text("上海", color = feedSecondary, fontSize = 15.sp)
                            }
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                            Text("一句两句拾万句", color = feedPrimary, fontSize = 16.sp)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            item(key = "article-section-title") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("全部文章", color = feedSecondary, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (busy) "正在批量更新…" else if (syncedAt.isNotBlank()) "更新于 " + syncedAt else "共 " + articles.size + " 篇",
                        color = feedMuted,
                        fontSize = 12.sp
                    )
                }
            }
            if (notice.isNotBlank()) {
                item(key = "notice") {
                    Text(notice, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = if (feedDark) Color(0xFFE3B46D) else Color(0xFF9A6A28), fontSize = 12.sp)
                }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        Text("暂无文章，点击右上角添加文章链接", color = feedSecondary)
                    }
                }
            } else {
                items(shown, key = { it.url }) { article ->
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            .fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(feedSurface).clickable {
                                val opened = runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url)).setPackage("com.tencent.mm"))
                                }.isSuccess
                                if (!opened) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url))) }
                            }
                    ) {
                        val coverUrl = article.cover
                        if (coverUrl.isBlank()) {
                            Box(Modifier.fillMaxWidth().height(180.dp).background(feedPlaceholder), contentAlignment = Alignment.Center) {
                                Text("封面暂不可用", color = feedSecondary, fontSize = 14.sp)
                            }
                        } else {
                            AsyncImage(model = coverUrl, contentDescription = "文章封面", modifier = Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Crop)
                        }
                        Text(article.title.ifBlank { "文章 " + (PRESET_ARTICLE_URLS.indexOf(article.url) + 1).coerceAtLeast(1) }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 18.dp), color = feedPrimary, fontSize = 18.sp, lineHeight = 25.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            }

        }
        }
    }
    if (showArticleInfo) {
        val exportText = articles.joinToString("\n\n") { item ->
            "标题：${item.title.ifBlank { "标题待获取" }}\n封面：${item.cover.ifBlank { "封面待获取" }}\n地址：${item.url}"
        }
        AlertDialog(
            containerColor = feedSurface, titleContentColor = feedPrimary, textContentColor = feedPrimary,
            onDismissRequest = { showArticleInfo = false },
            title = {
                Column {
                    Text("文章资料（13篇）", fontWeight = FontWeight.SemiBold)
                    Text("封面图片和文章地址均可点击打开；复制后发给我即可固化到代码。", color = feedSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(articles, key = { "info-" + it.url }) { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (item.cover.isNotBlank()) {
                                AsyncImage(
                                    model = item.cover,
                                    contentDescription = "点击打开封面图片",
                                    modifier = Modifier.size(width = 88.dp, height = 62.dp).clip(RoundedCornerShape(7.dp)).clickable {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.cover))) }
                                    },
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(Modifier.size(width = 88.dp, height = 62.dp).clip(RoundedCornerShape(7.dp)).background(feedPlaceholder), contentAlignment = Alignment.Center) {
                                    Text("无封面", color = feedSecondary, fontSize = 11.sp)
                                }
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(item.title.ifBlank { "标题待获取" }, color = feedPrimary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.cover.ifBlank { "封面链接待获取" },
                                    color = feedLink,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(enabled = item.cover.isNotBlank()) {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.cover))) }
                                    }
                                )
                                Text(
                                    item.url,
                                    color = feedLink,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) }
                                    }
                                )
                            }
                        }
                        HorizontalDivider(color = feedDivider)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("公众号文章资料", exportText))
                    notice = "文章资料已复制，可以粘贴发给我。"
                    showArticleInfo = false
                }) { Text("复制全部资料", color = FeedGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showArticleInfo = false }) { Text("关闭") }
            }
        )
    }
    if (adding) AlertDialog(
        containerColor = feedSurface, titleContentColor = feedPrimary, textContentColor = feedPrimary,
        onDismissRequest = { adding = false },
        title = { Text("添加公众号文章") },
        text = { Column { OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = feedPrimary, unfocusedTextColor = feedPrimary, focusedContainerColor = feedSurface, unfocusedContainerColor = feedSurface, focusedPlaceholderColor = feedSecondary, unfocusedPlaceholderColor = feedSecondary), placeholder = { Text("粘贴微信文章链接") }, minLines = 2); Text("导入后缓存标题、封面、摘要和发布时间，正文在微信原文中打开。", color = feedSecondary, fontSize = 12.sp) } },
        confirmButton = { TextButton(onClick = { val url = input.trim(); input = ""; adding = false; scope.launch { importUrl(url) } }) { Text("导入", color = FeedGreen) } },
        dismissButton = { TextButton(onClick = { adding = false }) { Text("取消") } }
    )
}


@Composable
private fun RoundedFavoriteStar(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val points = listOf(
            12f to 1.5f, 15.15f to 8.35f, 22.5f to 9.25f,
            17.05f to 14.35f, 18.45f to 21.75f, 12f to 18.05f,
            5.55f to 21.75f, 6.95f to 14.35f, 1.5f to 9.25f, 8.85f to 8.35f
        )
        val sx = size.width / 24f
        val sy = size.height / 24f
        val path = androidx.compose.ui.graphics.Path()
        points.indices.forEach { i ->
            val prev = points[(i + points.size - 1) % points.size]
            val p = points[i]
            val next = points[(i + 1) % points.size]
            val beforeX = (p.first + (prev.first - p.first) * .13f) * sx
            val beforeY = (p.second + (prev.second - p.second) * .13f) * sy
            val afterX = (p.first + (next.first - p.first) * .13f) * sx
            val afterY = (p.second + (next.second - p.second) * .13f) * sy
            if (i == 0) path.moveTo(beforeX, beforeY) else path.lineTo(beforeX, beforeY)
            path.quadraticTo(p.first * sx, p.second * sy, afterX, afterY)
        }
        path.close()
        drawPath(path, color)
    }
}

@Composable
private fun CompactProfileVisibility(visible: Boolean, favorite: Boolean, onFavorite: () -> Unit, modifier: Modifier = Modifier) {
    val feedDark = AppColors.MyBg.luminance() < 0.5f
    val compactSurface = if (feedDark) AppColors.MyCard else Color.White
    val compactText = if (feedDark) AppColors.MyText else Color(0xFF171717)
    val compactMuted = if (feedDark) AppColors.MyHint else Color(0xFFB8B8B8)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                initialOffsetY = { -it / 3 }
            ),
        exit = fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                targetOffsetY = { -it / 3 }
            )
    ) {
        Row(
            Modifier.background(compactSurface),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = OFFICIAL_AVATAR,
                contentDescription = "拾万句公众号头像",
                modifier = Modifier.size(32.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Text(
                "拾万句",
                Modifier.padding(start = 15.dp),
                color = compactText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onFavorite, modifier = Modifier.padding(start = 3.dp).size(16.dp)) {
                RoundedFavoriteStar(color = if (favorite) Color(0xFFFFB800) else Color(0xFFB8B8B8), modifier = Modifier.size(16.dp).semantics { contentDescription = if (favorite) "取消收藏" else "收藏" })
            }
        }
    }
}
