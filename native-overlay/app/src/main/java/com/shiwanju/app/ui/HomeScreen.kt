package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.WebView
import android.webkit.WebViewClient

private val HomeBg = Color(0xFF111315)
private val HomeCard = Color(0xFF1D2225)
private val HomeDim = Color(0xFF929BA1)
private val HomeAccent: Color get() = AppColors.Theme

@Composable
fun HomeScreen(vm: AppViewModel, onOpenMy: () -> Unit) {
    val recent = vm.data.articles.sortedByDescending { it.updatedAt }.take(12)
    Column(Modifier.fillMaxSize().background(HomeBg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("拾万句", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("让文字，自然成篇", color = HomeDim, fontSize = 12.sp)
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(166.dp).clip(RoundedCornerShape(18.dp))) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            settings.javaScriptEnabled = false
                            settings.domStorageEnabled = false
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            webViewClient = WebViewClient()
                            val html = """
                                <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
                                <style>
                                  *{box-sizing:border-box}html,body{margin:0;width:100%;height:100%;overflow:hidden;background:#202629}
                                  .slide{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:0;animation:fade 18s infinite}
                                  .slide:nth-child(1){animation-delay:0s}.slide:nth-child(2){animation-delay:6s}.slide:nth-child(3){animation-delay:12s}
                                  @keyframes fade{0%,30%{opacity:1}36%,96%{opacity:0}100%{opacity:1}}
                                  .shade{position:absolute;inset:0;background:linear-gradient(90deg,rgba(9,14,12,.84),rgba(9,14,12,.28) 75%),linear-gradient(0deg,rgba(8,12,10,.22),transparent)}
                                </style></head><body>
                                <img class="slide" src="https://upload.wikimedia.org/wikipedia/commons/9/99/20200526_191824-ANIMATION.gif">
                                <img class="slide" src="https://upload.wikimedia.org/wikipedia/commons/1/13/Mountains.gif">
                                <img class="slide" src="https://upload.wikimedia.org/wikipedia/commons/d/db/20200521_192212_001-ANIMATION.gif">
                                <div class="shade"></div></body></html>
                            """.trimIndent()
                            loadDataWithBaseURL("https://commons.wikimedia.org/", html, "text/html", "UTF-8", null)
                        }
                    },
                    update = {}
                )
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xAA101713), Color.Transparent))))
                Column(Modifier.align(Alignment.CenterStart).padding(20.dp)) {
                    Text("SHIWANJU  ·  CREATE", color = HomeAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("让每一句文案\n都有自己的表达", color = Color.White, fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("文案整理 · 版式设计 · 文章创作", color = Color(0xFFCAD2CC), fontSize = 12.sp)
                }
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = HomeAccent.copy(alpha = .85f), modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(28.dp))
            }
            // Entry cards overlap the lower edge of the hero. Every card uses the same fixed height.
            Box(Modifier.fillMaxWidth().height(150.dp).offset(y = (-24).dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        Modifier.weight(1.02f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MainHomeCard("文案页", Icons.Outlined.EditNote, Color(0xFF202629), Color.White, Modifier.fillMaxWidth()) { vm.screen = "layout" }
                        MainHomeCard("文章页", Icons.Outlined.Article, Color(0xFF293323), Color.White, Modifier.fillMaxWidth()) { vm.screen = "xingtu_article_editor" }
                    }
                    Column(
                        Modifier.weight(1.38f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallHomeCard("拾万句", Icons.Outlined.Forum, Modifier.weight(1f)) { vm.screen = "official_account" }
                            SmallHomeCard("文案记录", Icons.Outlined.Notes, Modifier.weight(1f)) { vm.screen = "my_texts" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallHomeCard("版式", Icons.Outlined.ViewQuilt, Modifier.weight(1f)) { vm.screen = "my_layouts" }
                            SmallHomeCard("更多", Icons.Outlined.Apps, Modifier.weight(1f)) { vm.screen = "my_more" }
                        }
                    }
                }
            }
            val tools = listOf(
                "批量修图" to Icons.Outlined.AutoFixHigh, "画质超清" to Icons.Outlined.HighQuality,
                "魔法消除" to Icons.Outlined.AutoFixNormal, "智能抠图" to Icons.Outlined.CropFree,
                "AI修图" to Icons.Outlined.Image, "瘦脸瘦身" to Icons.Outlined.Face,
                "自动美体" to Icons.Outlined.AccessibilityNew, "所有工具" to Icons.Outlined.GridView
            )
            tools.chunked(4).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    line.forEach { (label, icon) ->
                        Column(Modifier.weight(1f).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(icon, contentDescription = null, tint = HomeAccent.copy(alpha = .95f), modifier = Modifier.size(27.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(label, color = HomeDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近创作", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(if (recent.isEmpty()) "暂无记录" else "最近 " + recent.size + " 篇", color = HomeDim, fontSize = 11.sp)
            }
            if (recent.isEmpty()) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HomeCard).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = HomeDim, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("还没有最近创作", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("开始创作后，作品会显示在这里", color = HomeDim, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(recent, key = { it.id }) { article ->
                        Column(Modifier.width(150.dp).clip(RoundedCornerShape(13.dp)).background(HomeCard).padding(12.dp)) {
                            Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(9.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF35423A), Color(0xFF242B28)))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Article, contentDescription = null, tint = HomeAccent, modifier = Modifier.size(30.dp))
                            }
                            Text(article.title.ifBlank { "未命名文章" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
                            Text("最近编辑", color = HomeDim, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(58.dp).background(Color(0xFF171B1D)), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight().clickable { vm.screen = "home" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.Home, contentDescription = "主页", tint = HomeAccent, modifier = Modifier.size(22.dp))
                Text("主页", color = HomeAccent, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Column(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onOpenMy), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.PersonOutline, contentDescription = "我的", tint = HomeDim, modifier = Modifier.size(22.dp))
                Text("我的", color = HomeDim, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun MainHomeCard(
    title: String,
    icon: ImageVector,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.height(82.dp).clip(RoundedCornerShape(14.dp)).background(background)
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(25.dp))
        Text(title, color = foreground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SmallHomeCard(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(82.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF202629))
            .clickable(onClick = onClick).padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = HomeAccent, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, color = Color(0xFFE0E8D8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
