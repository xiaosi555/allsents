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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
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
 * The six template identities and visual structures are retained. Text fitting,
 * logo2 branding and ShiWanJu image sources are adapted for real quote lengths.
 */

private val ShareRegularFont = FontFamily(Font(R.font.glaciaiindifference_regular))
private val ShareItalicFont = FontFamily(Font(R.font.glaciaiindifference_itallic))

@Composable
internal fun QuoteShareLogo(
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Image(
        painter = painterResource(R.drawable.quote_share_logo2),
        contentDescription = "拾万句 Logo",
        colorFilter = ColorFilter.tint(tint),
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

/** Shrinks only when the actual measured text would overflow its allocated area. */
@Composable
private fun AdaptiveQuoteText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color,
    baseSize: Float,
    minSize: Float = 9.5f,
    lineHeightFactor: Float = 1.32f,
    textAlign: TextAlign = TextAlign.Start,
    fontFamily: FontFamily = FontFamily.SansSerif,
    fontWeight: FontWeight = FontWeight.Normal,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified
) {
    var fittedSize by remember(text, baseSize, minSize) { mutableFloatStateOf(baseSize) }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fittedSize.sp,
        lineHeight = (fittedSize * lineHeightFactor).sp,
        textAlign = textAlign,
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        softWrap = true,
        maxLines = Int.MAX_VALUE,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if ((layout.didOverflowHeight || layout.didOverflowWidth) && fittedSize > minSize) {
                fittedSize = (fittedSize - 0.5f).coerceAtLeast(minSize)
            }
        }
    )
}

@Composable
internal fun OriginalGoodMemoriesTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String,
    imageModel: Any?
) {
    Box(
        modifier = modifier.fillMaxSize().background(Color.White).padding(horizontal = 16.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141414)).padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val imageHeight = (maxHeight * (0.57f - (quote.length / 1000f).coerceAtMost(0.30f)))
                    .coerceIn(minOf(78.dp, (maxHeight * 0.68f).coerceAtLeast(1.dp)), (maxHeight * 0.68f).coerceAtLeast(1.dp))
                Column(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = imageModel ?: R.drawable.quote_share_good_memories,
                        contentDescription = "分享配图",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(imageHeight).clip(RoundedCornerShape(18.dp))
                    )
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(58.dp).height(2.dp).clip(CircleShape).background(Color.White))
                    }
                    if (author.isNotBlank()) {
                        AdaptiveQuoteText(
                            text = author, color = Color(0xFFB3B3E6), baseSize = 17f, minSize = 11f,
                            fontWeight = FontWeight.Bold, fontFamily = ShareItalicFont,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                    }
                    AdaptiveQuoteText(
                        text = quote, color = Color.White, baseSize = 16f, minSize = 9.5f,
                        lineHeightFactor = 1.34f, modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
            QuoteShareLogo(Modifier.width(64.dp).height(15.dp).padding(top = 2.dp), Color.White)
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
        modifier = modifier.fillMaxSize().background(Color(0xFFE9E9EA)).padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)
                .shadow(18.dp, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF2077FF))
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val imageHeight = (maxHeight * (0.37f - (quote.length / 1300f).coerceAtMost(0.20f)))
                    .coerceIn(minOf(66.dp, (maxHeight * 0.43f).coerceAtLeast(1.dp)), (maxHeight * 0.43f).coerceAtLeast(1.dp))
                Column(Modifier.fillMaxSize().padding(bottom = 12.dp)) {
                    AsyncImage(
                        model = imageModel ?: R.drawable.quote_share_artisan_default,
                        contentDescription = "分享配图",
                        modifier = Modifier.fillMaxWidth().height(imageHeight)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 12.dp)) {
                        AdaptiveQuoteText(
                            text = quote.uppercase(), color = Color.White, baseSize = 14f, minSize = 9f,
                            fontFamily = ShareRegularFont, lineHeightFactor = 1.28f,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                        if (author.isNotBlank()) {
                            AdaptiveQuoteText(
                                text = author, color = Color.White, baseSize = 16f, minSize = 10f,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Image(
                                painter = painterResource(R.drawable.quote_share_barcode),
                                contentDescription = null,
                                modifier = Modifier.height(22.dp).width(112.dp),
                                alignment = Alignment.BottomStart
                            )
                            QuoteShareLogo(Modifier.width(58.dp).height(14.dp), Color.White)
                        }
                    }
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
        modifier = modifier.fillMaxSize().background(Color(0xFFE1E1E1))
            .padding(horizontal = 22.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize().shadow(8.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp)).background(Color.White)
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = R.drawable.quote_share_app_icon,
                    contentDescription = "拾万句应用图标",
                    modifier = Modifier.size(42.dp).clip(CircleShape)
                        .border(1.dp, Color.LightGray, CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = author.ifBlank { "拾万句" }.take(28),
                        color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@shiwanju",
                        color = Color.Gray, fontSize = 11.sp, maxLines = 1
                    )
                }
                Icon(Icons.Filled.CheckCircle, "Verified", tint = Color(0xFF3F85F3), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(20.dp))
            AdaptiveQuoteText(
                text = quote, color = Color.Black, baseSize = 19f, minSize = 10f,
                lineHeightFactor = 1.42f, modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "— " + author.ifBlank { "拾万句" },
                    color = Color.Gray, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                QuoteShareLogo(Modifier.width(58.dp).height(14.dp), Color(0xFF202A38))
            }
        }
    }
}

@Composable
internal fun OriginalCodeSnippetTheme(
    modifier: Modifier = Modifier,
    quote: String,
    author: String
) {
    Box(modifier = modifier.fillMaxSize().background(Color.LightGray).padding(horizontal = 30.dp, vertical = 28.dp)) {
        Card(
            modifier = Modifier.fillMaxSize().shadow(
                elevation = 20.dp, shape = RoundedCornerShape(8.dp),
                ambientColor = Color.Black, spotColor = Color.Black
            ),
            shape = RoundedCornerShape(5.dp),
            elevation = CardDefaults.cardElevation(5.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black)
        ) {
            Column(Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OriginalCodeDot(Color(0xFFFF3B30))
                    Spacer(Modifier.width(7.dp))
                    OriginalCodeDot(Color(0xFFFFCC00))
                    Spacer(Modifier.width(7.dp))
                    OriginalCodeDot(Color(0xFF4CD964))
                }
                Spacer(Modifier.height(20.dp))
                AdaptiveQuoteText(
                    text = quote, color = Color.White, baseSize = 13f, minSize = 9f,
                    lineHeightFactor = 1.42f, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
                if (author.isNotBlank()) {
                    AdaptiveQuoteText(
                        text = author, color = Color(0xFF00E0FF), baseSize = 13f, minSize = 9f,
                        fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                }
                QuoteShareLogo(
                    Modifier.width(62.dp).height(15.dp).align(Alignment.CenterHorizontally).padding(top = 2.dp),
                    Color(0xFFFF48B0)
                )
            }
        }
    }
}

@Composable
private fun OriginalCodeDot(color: Color) {
    Box(Modifier.size(11.dp).background(color, CircleShape))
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
    val gradientColors = remember(color1, color2) { generateOriginalGradientColors(color1, color2) }
    Box(
        modifier = modifier.fillMaxSize()
            .shaderBackground(
                MeshGradient(colors = gradientColors.toTypedArray()),
                fallback = { Brush.horizontalGradient(gradientColors) }
            )
            .haze(
                hazeState, backgroundColor = Color.Transparent,
                tint = Color.Black.copy(alpha = .10f), blurRadius = 20.dp
            )
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .border(
                Dp.Hairline,
                Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = .3f))),
                RoundedCornerShape(20.dp)
            )
    ) {
        Box(
            Modifier.fillMaxSize().padding(18.dp)
                .hazeChild(state = hazeState, shape = RoundedCornerShape(20.dp))
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                AdaptiveQuoteText(
                    text = quote, color = Color.White, baseSize = 20f, minSize = 10f,
                    lineHeightFactor = 1.45f, textAlign = TextAlign.Center, fontFamily = ShareRegularFont,
                    modifier = Modifier.fillMaxWidth().weight(3f)
                )
                if (author.isNotBlank()) {
                    AdaptiveQuoteText(
                        text = author, color = Color.White, baseSize = 17f, minSize = 10f,
                        textAlign = TextAlign.Center, fontFamily = ShareItalicFont,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                QuoteShareLogo(Modifier.width(70.dp).height(17.dp), Color.White)
            }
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
    quote: String,
    author: String = ""
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.quote_share_paper_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 42.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            AdaptiveQuoteText(
                text = quote, color = Color(0xFF28231D), baseSize = 18f, minSize = 10f,
                lineHeightFactor = 1.42f, textAlign = TextAlign.Start,
                fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().weight(4f)
            )
            if (author.isNotBlank()) {
                Text(
                    text = "— " + author,
                    color = Color(0xFF625747),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            QuoteShareLogo(Modifier.width(64.dp).height(15.dp), Color(0xFF40372D))
            Spacer(Modifier.weight(1f))
        }
    }
}
