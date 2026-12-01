package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeHubScreen(onNavigate: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {
        // 先使用纯 Compose 绘制的本地横幅，避免首页启动依赖网络图片、图片解码或轮播动画。
        Box(
            Modifier.fillMaxWidth().height(212.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF314B45), Color(0xFF78958A), Color(0xFFD5C5AA)))
        ) {
            Box(
                Modifier.align(Alignment.CenterEnd).offset(x = 42.dp, y = (-10).dp)
                    .size(220.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))
            )
            Box(
                Modifier.align(Alignment.CenterEnd).offset(x = (-55).dp, y = 35.dp)
                    .size(132.dp).clip(CircleShape).background(Color.White.copy(alpha = .13f))
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(3) { index ->
                    Box(
                        Modifier.size(if (index == 0) 16.dp else 5.dp, 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = if (index == 0) 1f else .55f))
                    )
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomePrimaryEntry("文案页", Icons.Outlined.Create, Modifier.weight(1f).height(78.dp)) {
                    onNavigate("layout")
                }
                HomePrimaryEntry("文章页", Icons.Outlined.Article, Modifier.weight(1f).height(78.dp)) {
                    onNavigate("xingtu_article_editor_v4")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSecondaryEntry("拾万句", Icons.Outlined.Book, Modifier.weight(1f)) { onNavigate("my:official") }
                HomeSecondaryEntry("文案记录", Icons.Outlined.Create, Modifier.weight(1f)) { onNavigate("my:texts") }
                HomeSecondaryEntry("版式", Icons.Outlined.ViewQuilt, Modifier.weight(1f)) { onNavigate("my:layouts") }
                HomeSecondaryEntry("更多", Icons.Outlined.Apps, Modifier.weight(1f)) { onNavigate("my:more") }
            }

            Text("工具入口", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val toolItems = listOf(
                "图片工具" to Icons.Outlined.Image,
                "文字工具" to Icons.Outlined.TextFields,
                "配色" to Icons.Outlined.Palette,
                "裁剪" to Icons.Outlined.Crop,
                "装饰" to Icons.Outlined.AutoAwesome,
                "图层" to Icons.Outlined.Layers,
                "版式" to Icons.Outlined.Dashboard,
                "其他" to Icons.Outlined.MoreHoriz
            )
            toolItems.chunked(4).forEach { items ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { (label, icon) -> HomeToolEntry(label, icon, Modifier.weight(1f)) }
                }
            }

            Text("推荐内容", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeRecommendationCard("灵感排版", Modifier.weight(1f), listOf(Color(0xFF627D79), Color(0xFFB6B29D)))
                HomeRecommendationCard("图文设计", Modifier.weight(1f), listOf(Color(0xFF596B78), Color(0xFFC4AD94)))
            }
        }

        Row(
            Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeBottomItem("首页", Icons.Outlined.Home, true, Modifier.weight(1f)) { }
            HomeBottomItem("文案页", Icons.Outlined.Create, false, Modifier.weight(1f)) { onNavigate("layout") }
            HomeBottomItem("文章页", Icons.Outlined.Article, false, Modifier.weight(1f)) { onNavigate("xingtu_article_editor_v4") }
            HomeBottomItem("我的", Icons.Outlined.PersonOutline, false, Modifier.weight(1f)) { onNavigate("my") }
        }
    }
}

@Composable
private fun HomePrimaryEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(AppColors.MyCard).clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(28.dp))
        Text(title, color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeSecondaryEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.height(78.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.MyCard).clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(7.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeToolEntry(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.height(72.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = AppColors.Theme, modifier = Modifier.size(27.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = AppColors.MyText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeRecommendationCard(
    title: String,
    modifier: Modifier = Modifier,
    colors: List<Color>
) {
    Box(modifier.height(112.dp).clip(RoundedCornerShape(12.dp))
        .background(Brush.linearGradient(colors))) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .38f)))))
        Text(title, Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 9.dp),
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HomeBottomItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = if (selected) AppColors.Theme else AppColors.MyDim, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(2.dp))
        Text(title, color = if (selected) AppColors.Theme else AppColors.MyDim, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
