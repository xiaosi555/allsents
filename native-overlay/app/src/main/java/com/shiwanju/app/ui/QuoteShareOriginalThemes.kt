package com.shiwanju.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mikepenz.hypnoticcanvas.shaderBackground
import com.mikepenz.hypnoticcanvas.shaders.MeshGradient
import com.shiwanju.app.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

/*
 * Adapted from Quotes-app (MIT License).
 * Original project: https://github.com/shalenMathew/Quotes-app
 * Copyright (c) 2025 Shalen Mathew.
 * Original component geometry, typography, colors and decoration are retained;
 * only the quote model and user-selected image source are adapted for ShiWanJu.
 */

@Composable
internal fun OriginalGoodMemoriesTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String,
    imageModel: Any?
) {
    Box(
        modifier = modifier.fillMaxWidth().fillMaxHeight()
            .background(Color.White).padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().wrapContentHeight()
                .clip(RoundedCornerShape(24.dp)).background(Color(0xFF141414))
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                AsyncImage(
                    model = imageModel ?: R.drawable.quote_share_good_memories, contentDescription = "Selected image",
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier.padding(vertical = 20.dp).width(70.dp).height(2.dp)
                    .clip(CircleShape).background(Color.White)
            )
            Text(
                text = author.ifBlank { "Good kid M.A.A.d city" },
                color = Color(0xFFB3B3E6), fontSize = 18.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )
            Text(
                text = quote.ifBlank { "This album is soo good 😭😭" },
                color = Color.White, fontSize = 16.sp, lineHeight = 22.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
internal fun OriginalArtisanCardTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String,
    imageModel: Any?
) {
    Box(
        modifier = modifier.fillMaxWidth().fillMaxHeight()
            .background(Color(0xFFE9E9EA)).padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 30.dp)
                .shadow(
                    elevation = 18.dp, shape = RoundedCornerShape(20.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = Color.Black.copy(alpha = 0.5f)
                ),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF2077FF))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = imageModel ?: R.drawable.quote_share_artisan_default, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(170.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                    contentScale = ContentScale.Crop
                )
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(
                        text = quote.uppercase(), fontSize = 14.sp, lineHeight = 20.sp,
                        color = Color.White, fontFamily = FontFamily(Font(R.font.glaciaiindifference_regular)),
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Text(
                        text = author, fontSize = 18.sp, color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp).align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Image(
                        painter = painterResource(id = R.drawable.quote_share_barcode),
                        contentDescription = null, modifier = Modifier.height(28.dp).width(160.dp),
                        alignment = Alignment.BottomStart
                    )
                }
            }
        }
    }
}

@Composable
internal fun OriginalTwitterCardTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String,
    imageModel: Any?
) {
    Box(
        modifier = modifier.fillMaxWidth().fillMaxHeight()
            .background(Color(0xFFE1E1E1)).padding(horizontal = 24.dp, vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp)).background(Color.White)
                .padding(horizontal = 24.dp, vertical = 120.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = imageModel ?: R.drawable.quote_share_twitter_default, contentDescription = "Profile Picture",
                    modifier = Modifier.size(42.dp).clip(CircleShape)
                        .border(1.dp, Color.LightGray, CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = author.lowercase().replace(" ", ""),
                    color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle, contentDescription = "Verified",
                    tint = Color(0xFF3F85F3), modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = quote, color = Color.Black, fontSize = 19.sp, lineHeight = 28.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "@" + author.lowercase().replace(" ", ""),
                modifier = Modifier.padding(top = 40.dp), color = Color.Gray,
                fontSize = 14.sp, fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun OriginalCodeSnippetTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String
) {
    Box(modifier = modifier.fillMaxWidth().background(Color.LightGray)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 50.dp)
                .shadow(
                    elevation = 20.dp, shape = RoundedCornerShape(8.dp),
                    ambientColor = Color.Black.copy(alpha = 1f),
                    spotColor = Color.Black.copy(alpha = 1f)
                ),
            shape = RoundedCornerShape(5.dp), elevation = CardDefaults.cardElevation(5.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black)
        ) {
            Column(modifier = Modifier.fillMaxWidth().background(Color.Black)) {
                Row(modifier = Modifier.padding(bottom = 28.dp, start = 20.dp, top = 24.dp)) {
                    OriginalCodeDot(Color(0xFFFF3B30))
                    Spacer(modifier = Modifier.width(8.dp))
                    OriginalCodeDot(Color(0xFFFFCC00))
                    Spacer(modifier = Modifier.width(8.dp))
                    OriginalCodeDot(Color(0xFF4CD964))
                }
                Text(
                    text = quote, color = Color.White, fontSize = 13.sp, lineHeight = 30.sp,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp)
                )
                Text(
                    text = author, color = Color(0xFF00E0FF), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 15.dp, start = 18.dp, end = 18.dp, bottom = 6.dp)
                )
                Text(
                    text = "Quotes.app", color = Color(0xFFFF48B0), fontSize = 10.sp,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp).align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun OriginalCodeDot(color: Color) {
    Box(modifier = Modifier.size(12.dp).background(color = color, shape = CircleShape))
}

@Composable
internal fun OriginalLiquidGlassTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String,
    color1: Color = Color(0xFFf093fb),
    color2: Color = Color(0xFF0022BB)
) {
    val hazeState = remember { HazeState() }
    var contentHeight by remember { mutableStateOf(400.dp) }
    val density = LocalDensity.current
    val configuration = LocalWindowInfo.current
    val screenHeight = configuration.containerSize.height.dp
    val screenWidth = configuration.containerSize.width.dp
    val verticalPadding = screenHeight * 0.04f
    val cardHorizontalPadding = screenWidth * 0.06f
    val textPadding = screenWidth * 0.04f

    Box(
        modifier = modifier.fillMaxWidth().wrapContentHeight()
            .haze(
                hazeState, backgroundColor = MaterialTheme.colorScheme.background,
                tint = Color.Black.copy(alpha = .1f), blurRadius = 20.dp
            )
            .shaderBackground(
                MeshGradient(colors = generateOriginalGradientColors(color1, color2).toTypedArray()),
                fallback = { Brush.horizontalGradient(generateOriginalGradientColors(color1, color2)) }
            )
    ) {
        Box(
            modifier = modifier.padding(horizontal = cardHorizontalPadding, vertical = verticalPadding)
                .fillMaxWidth().wrapContentHeight().height(contentHeight)
                .hazeChild(state = hazeState, shape = RoundedCornerShape(20.dp))
        )
    }

    Box(modifier = modifier.fillMaxWidth().wrapContentHeight()) {
        Box(
            modifier = Modifier.padding(horizontal = cardHorizontalPadding, vertical = verticalPadding)
                .wrapContentHeight().heightIn(min = 400.dp)
                .onSizeChanged { size -> contentHeight = with(density) { size.height.toDp() } }
                .border(
                    width = Dp.Hairline,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 1f), Color.White.copy(alpha = .3f))
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Column(
                modifier = Modifier.wrapContentHeight().fillMaxWidth()
                    .padding(textPadding, end = textPadding, bottom = 40.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = quote, fontSize = 20.sp, lineHeight = 35.sp, color = Color.White,
                    fontFamily = FontFamily(Font(R.font.glaciaiindifference_regular)), textAlign = TextAlign.Center
                )
                Text(
                    text = author, fontSize = 18.sp, color = Color.White,
                    modifier = Modifier.padding(top = 30.dp),
                    fontFamily = FontFamily(Font(R.font.glaciaiindifference_itallic)), textAlign = TextAlign.Center
                )
            }
            Text(
                text = "Quotes.app", fontSize = 16.sp, lineHeight = 32.sp, color = Color.White,
                fontFamily = FontFamily(Font(R.font.glaciaiindifference_regular)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun generateOriginalGradientColors(color1: Color, color2: Color, steps: Int = 6): List<Color> =
    buildList {
        for (i in 0 until steps) {
            val t = i / (steps - 1).toFloat()
            add(
                Color(
                    red = (color1.red * (1 - t) + color2.red * t).coerceIn(0f, 1f),
                    green = (color1.green * (1 - t) + color2.green * t).coerceIn(0f, 1f),
                    blue = (color1.blue * (1 - t) + color2.blue * t).coerceIn(0f, 1f),
                    alpha = (color1.alpha * (1 - t) + color2.alpha * t).coerceIn(0f, 1f)
                )
            )
        }
    }

@Composable
internal fun OriginalBookLookTheme(
    modifier: Modifier = Modifier,
    quote: String
) {
    Box(modifier = modifier.wrapContentSize()) {
        Image(
            painter = painterResource(id = R.drawable.quote_share_paper_bg),
            contentDescription = null,
            modifier = Modifier.wrapContentSize(),
            contentScale = ContentScale.Fit
        )
        Column(
            modifier = Modifier.wrapContentSize().padding(horizontal = 48.dp).align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = quote,
                color = Color.Black,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Start,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Normal
            )
        }
    }
}
