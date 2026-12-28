package com.shiwanju.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.NavigateBefore
import androidx.compose.material.icons.outlined.NavigateNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReadestFontSettingsPanel(
    fontSize: Float, lineSpacing: Float, margin: Float,
    fontFamily: String, fontPreviewFamily: FontFamily, pagingMode: String, pageAnimation: String,
    onFontSizeChange: (Float) -> Unit, onLineSpacingChange: (Float) -> Unit, onMarginChange: (Float) -> Unit,
    onFontFamilyChange: (String) -> Unit,
    onPagingModeChange: (String) -> Unit, onPageAnimationChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("字体与排版", "")
        Text("字体", Modifier.padding(top = 2.dp, bottom = 7.dp),
            fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(
                "system" to "系统默认",
                "alibaba" to "阿里巴巴普惠体",
                "serif" to "系统宋体",
                "mono" to "等宽字体"
            ).forEach { (value, label) ->
                val selected = fontFamily == value
                Surface(
                    modifier = Modifier.width(116.dp).height(48.dp).clickable { onFontFamilyChange(value) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .38f),
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .6f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .28f))
                ) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.Center) {
                        Text(label, fontSize = 11.sp, maxLines = 1,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("拾万句 · 阅读", fontSize = 12.sp, maxLines = 1, fontFamily = fontPreviewFamily,
                            color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        ReadestSettingSlider("字号", fontSize, 13f..30f, onFontSizeChange, "${fontSize.toInt()} sp")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(14f, 16f, 18f, 20f, 22f, 24f).forEach { preset ->
                val selected = kotlin.math.abs(fontSize - preset) < .5f
                Surface(
                    modifier = Modifier.weight(1f).height(34.dp).clickable { onFontSizeChange(preset) },
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                    contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .55f))
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(preset.toInt().toString(), fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                ReadestSettingSlider("行距", lineSpacing, 1.2f..2.4f, onLineSpacingChange, String.format("%.1f", lineSpacing))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1.4f, 1.8f, 2.0f).forEach { preset ->
                        TextButton(onClick = { onLineSpacingChange(preset) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                            Text(String.format("%.1f", preset), fontSize = 10.sp,
                                fontWeight = if (kotlin.math.abs(lineSpacing - preset) < .05f) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                ReadestSettingSlider("页边距", margin, 12f..48f, onMarginChange, "${margin.toInt()} dp")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(16f, 24f, 32f).forEach { preset ->
                        TextButton(onClick = { onMarginChange(preset) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                            Text(preset.toInt().toString(), fontSize = 10.sp,
                                fontWeight = if (kotlin.math.abs(margin - preset) < .5f) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onFontSizeChange(16f); onLineSpacingChange(1.8f); onMarginChange(24f) },
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) { Text("默认排版") }
            OutlinedButton(onClick = { onFontSizeChange(20f); onLineSpacingChange(1.9f); onMarginChange(30f) },
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) { Text("舒适阅读") }
        }
        Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Text("翻页方式", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("scroll" to "上下滚动", "page" to "左右翻页").forEach { (value, label) ->
                    val selected = pagingMode == value
                    Surface(
                        modifier = Modifier.weight(1f).height(42.dp).clickable { onPagingModeChange(value) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .6f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text("翻页动画", Modifier.padding(top = 13.dp, bottom = 7.dp),
                fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("slide" to "平移", "none" to "无动画").forEach { (value, label) ->
                    val selected = pageAnimation == value
                    Surface(
                        modifier = Modifier.weight(1f).height(36.dp).clickable { onPageAnimationChange(value) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .4f),
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .55f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
}

internal data class ReadestThemePalette(
    val background: Color,
    val foreground: Color,
    val accent: Color
)

internal data class ReadestThemeOption(
    val id: String,
    val label: String,
    val light: ReadestThemePalette,
    val dark: ReadestThemePalette
)

internal val readestThemeOptions = listOf(
    // 中性深色阅读主题：不随系统浅色模式反转，正文与强调色均为中性灰。
    ReadestThemeOption("ink-night", "深夜墨色", ReadestThemePalette(Color(0xFF191919), Color(0xFFCFCFCF), Color(0xFFA6A6A6)), ReadestThemePalette(Color(0xFF191919), Color(0xFFCFCFCF), Color(0xFFA6A6A6))),
    ReadestThemeOption("graphite-night", "石墨灰", ReadestThemePalette(Color(0xFF242424), Color(0xFFD1D1D1), Color(0xFFADADAD)), ReadestThemePalette(Color(0xFF242424), Color(0xFFD1D1D1), Color(0xFFADADAD))),
    ReadestThemeOption("default", "默认", ReadestThemePalette(Color(0xFFFFFFFF), Color(0xFF171717), Color(0xFF0066CC)), ReadestThemePalette(Color(0xFF222222), Color(0xFFE0E0E0), Color(0xFF77BBEE))),
    // 微信读书风格的柔和阅读底色：取自公开的 WeRead 主题扩展配色表，
    // 作为独立阅读主题提供；并非腾讯官方发布的 Android SDK 色彩规范。
    ReadestThemeOption("weread-warm-white", "微信暖白", ReadestThemePalette(Color(0xFFFAF5EE), Color(0xFF333333), Color(0xFF8A7864)), ReadestThemePalette(Color(0xFF252228), Color(0xFFD4D4D4), Color(0xFFC0A98E))),
    ReadestThemeOption("weread-almond", "微信米杏", ReadestThemePalette(Color(0xFFF0E6D3), Color(0xFF333333), Color(0xFF9A805F)), ReadestThemePalette(Color(0xFF1E2319), Color(0xFFD4D4D4), Color(0xFFA4AD83))),
    ReadestThemeOption("weread-light-brown", "微信浅棕", ReadestThemePalette(Color(0xFFE8DCC8), Color(0xFF333333), Color(0xFF8F7659)), ReadestThemePalette(Color(0xFF1A2A2E), Color(0xFFD4D4D4), Color(0xFF83A6A4))),
    ReadestThemeOption("weread-paper", "微信纸白", ReadestThemePalette(Color(0xFFF5F4ED), Color(0xFF333333), Color(0xFF87917B)), ReadestThemePalette(Color(0xFF16213E), Color(0xFFD4D4D4), Color(0xFF8CA7C5))),
    ReadestThemeOption("weread-page-gray", "微信书页灰", ReadestThemePalette(Color(0xFFDFDDD6), Color(0xFF333333), Color(0xFF7E817C)), ReadestThemePalette(Color(0xFF2A363F), Color(0xFFD4D4D4), Color(0xFF91A8B4))),
    ReadestThemeOption("weread-peach", "微信蜜桃", ReadestThemePalette(Color(0xFFF9E5DB), Color(0xFF333333), Color(0xFFB47D6C)), ReadestThemePalette(Color(0xFF1E2D3D), Color(0xFFD4D4D4), Color(0xFF9AB0C6))),
    ReadestThemeOption("weread-grass", "微信草香", ReadestThemePalette(Color(0xFFF5F8F3), Color(0xFF333333), Color(0xFF718B70)), ReadestThemePalette(Color(0xFF1A1A2E), Color(0xFFD4D4D4), Color(0xFF9CB29A))),
    ReadestThemeOption("gray", "灰色", ReadestThemePalette(Color(0xFFE0E0E0), Color(0xFF222222), Color(0xFF4488CC)), ReadestThemePalette(Color(0xFF444444), Color(0xFFC6C6C6), Color(0xFF88CCEE))),
    ReadestThemeOption("sepia", "羊皮纸", ReadestThemePalette(Color(0xFFF1E8D0), Color(0xFF5B4636), Color(0xFF008B8B)), ReadestThemePalette(Color(0xFF342E25), Color(0xFFFFD595), Color(0xFF48D1CC))),
    ReadestThemeOption("grass", "草木", ReadestThemePalette(Color(0xFFD7DBBD), Color(0xFF232C16), Color(0xFF177B4D)), ReadestThemePalette(Color(0xFF333627), Color(0xFFD8DEBA), Color(0xFFA6D608))),
    ReadestThemeOption("cherry", "樱桃", ReadestThemePalette(Color(0xFFF0D1D5), Color(0xFF4E1609), Color(0xFFDE3838)), ReadestThemePalette(Color(0xFF462F32), Color(0xFFE5C4C8), Color(0xFFFF646E))),
    ReadestThemeOption("sky", "天空", ReadestThemePalette(Color(0xFFCEDEF5), Color(0xFF262D48), Color(0xFF2D53E5)), ReadestThemePalette(Color(0xFF282E47), Color(0xFFBABEE1), Color(0xFFFF646E))),
    ReadestThemeOption("solarized", "Solarized", ReadestThemePalette(Color(0xFFFDF6E3), Color(0xFF586E75), Color(0xFF268BD2)), ReadestThemePalette(Color(0xFF002B36), Color(0xFF93A1A1), Color(0xFF268BD2))),
    ReadestThemeOption("gruvbox", "Gruvbox", ReadestThemePalette(Color(0xFFFBF1C7), Color(0xFF3C3836), Color(0xFF076678)), ReadestThemePalette(Color(0xFF282828), Color(0xFFEBDBB2), Color(0xFF83A598))),
    ReadestThemeOption("nord", "Nord", ReadestThemePalette(Color(0xFFECEFF4), Color(0xFF2E3440), Color(0xFF5E81AC)), ReadestThemePalette(Color(0xFF2E3440), Color(0xFFD8DEE9), Color(0xFF88C0D0))),
    ReadestThemeOption("contrast", "高对比度", ReadestThemePalette(Color(0xFFFFFFFF), Color(0xFF000000), Color(0xFF4488CC)), ReadestThemePalette(Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF88CCEE))),
    ReadestThemeOption("sunset", "日落", ReadestThemePalette(Color(0xFFFFF7F0), Color(0xFF423126), Color(0xFFFE6B64)), ReadestThemePalette(Color(0xFF3C2B25), Color(0xFFF6E1D7), Color(0xFFFF9C94)))
)

internal fun normalizeReadestTheme(theme: String): String = when (theme) {
    "浅色" -> "default"
    "护眼" -> "grass"
    "羊皮纸" -> "sepia"
    "深灰", "夜间" -> "gray"
    else -> readestThemeOptions.firstOrNull { it.id == theme }?.id ?: "default"
}

internal fun readestThemePalette(theme: String, dark: Boolean): ReadestThemePalette {
    val option = readestThemeOptions.firstOrNull { it.id == normalizeReadestTheme(theme) }
        ?: readestThemeOptions.first()
    return if (dark) option.dark else option.light
}

@Composable
internal fun ReadestThemeSettingsPanel(
    theme: String,
    brightness: Float,
    dark: Boolean,
    paperTexture: String,
    paperTextureOpacity: Float,
    paperTextureSize: String,
    onThemeChange: (String) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onPaperTextureChange: (String) -> Unit,
    onPaperTextureOpacityChange: (Float) -> Unit,
    onPaperTextureSizeChange: (String) -> Unit
) {
    val selectedTheme = normalizeReadestTheme(theme)
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("阅读主题", "")
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("☼", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = brightness.coerceIn(0.05f, 1f),
                onValueChange = onBrightnessChange,
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
            Text(
                "${(brightness.coerceIn(0.05f, 1f) * 100).toInt()}%",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "主题颜色",
            Modifier.padding(bottom = 10.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(readestThemeOptions, key = { it.id }) { item ->
                val palette = if (dark) item.dark else item.light
                val selected = selectedTheme == item.id
                Column(
                    modifier = Modifier.width(58.dp).height(54.dp)
                        .clickable { onThemeChange(item.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        item.label,
                        modifier = Modifier.height(21.dp),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier.width(46.dp).height(25.dp)
                            .background(palette.background, RoundedCornerShape(6.dp))
                    ) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)
                                .background(palette.accent, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                        )
                        if (selected) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(6.dp)
                                    .background(palette.foreground, CircleShape)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("纸张背景", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        val paperOptions = listOf(
            "none" to "关闭",
            "paper" to "细纸",
            "fiber" to "纤维纸",
            "cotton" to "棉浆纸",
            "rough" to "粗纹纸",
            "recycled" to "再生纸",
            "linen" to "布纹",
            "sand" to "砂纹",
            "concrete" to "水泥纹",
            "parchment" to "旧纸纹",
            "scrapbook" to "拼贴纸",
            "leaves" to "叶脉纹",
            "moon" to "月面纹",
            "night-sky" to "星空纹",
            // Readest 官方预置背景纹理（保留上方原有纹理，作为新增分组加入）
            "readest-concrete" to "Readest 水泥",
            "readest-paper" to "Readest 纸张",
            "readest-sand" to "Readest 砂纹",
            "readest-parchment" to "Readest 羊皮",
            "readest-scrapbook" to "Readest 拼贴",
            "readest-leaves" to "Readest 叶片",
            "readest-moon" to "Readest 月夜",
            "readest-night-sky" to "Readest 星空"
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(paperOptions, key = { it.first }) { option ->
                val selected = paperTexture == option.first
                Column(
                    modifier = Modifier.width(58.dp).height(54.dp)
                        .clickable { onPaperTextureChange(option.first) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        option.second,
                        modifier = Modifier.height(21.dp),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Box(
                        Modifier.width(46.dp).height(25.dp)
                            .background(Color.White, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (option.first != "none") {
                            ReadestPaperTextureCanvas(
                                modifier = Modifier.fillMaxSize(),
                                texture = option.first,
                                opacity = if (selected) paperTextureOpacity.coerceIn(0f, 1f) else 0.90f,
                                dark = false,
                                sizeMode = "cover"
                            )
                        } else {
                            Text("无", fontSize = 11.sp, color = Color(0xFF777777))
                        }
                    }
                }
            }
        }
        if (paperTexture != "none") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("纹理透明度", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text("${(paperTextureOpacity.coerceIn(0f, 1f) * 100).toInt()}%",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = paperTextureOpacity.coerceIn(0f, 1f),
                onValueChange = onPaperTextureOpacityChange,
                valueRange = 0f..1f
            )
        }
    }
}

/**
 * Real seamless grayscale texture tiles. Theme color supplies all hue;
 * Multiply/Screen only modulates luminance, never introduces paper tint.
 */
@Composable
internal fun ReadestPaperTextureOverlay(
    texture: String,
    opacity: Float,
    dark: Boolean,
    sizeMode: String
) {
    if (texture == "none" || opacity <= 0f) return
    ReadestPaperTextureCanvas(
        modifier = Modifier.fillMaxSize(),
        texture = texture,
        opacity = opacity,
        dark = dark,
        sizeMode = sizeMode
    )
}

@Composable
private fun ReadestPaperTextureCanvas(
    modifier: Modifier,
    texture: String,
    opacity: Float,
    dark: Boolean,
    sizeMode: String
) {
    val bitmap = remember(texture, dark, sizeMode) {
        createReadestTextureBitmap(texture, dark, sizeMode)
    }
    val brush = remember(bitmap) {
        ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(modifier) {
        drawRect(
            brush = brush,
            alpha = opacity.coerceIn(0f, 1f),
            blendMode = if (dark) BlendMode.Screen else BlendMode.Multiply
        )
    }
}

private fun createReadestTextureBitmap(texture: String, dark: Boolean, sizeMode: String): ImageBitmap {
    val readestStyle = texture.startsWith("readest-")
    val textureKind = texture.removePrefix("readest-")
    val baseSize = 256
    val pixels = IntArray(baseSize * baseSize)
    fun noise(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7fffffff) / 2147483647f
    }
    for (y in 0 until baseSize) {
        for (x in 0 until baseSize) {
            val coarse = noise(x / 32, y / 32, 17)
            val medium = noise(x / 8, y / 8, 41)
            val fine = noise(x, y, 83)
            val streak = noise(x / 3, y / 2, 127)
            val cross = ((kotlin.math.sin(x * .23) + kotlin.math.sin(y * .23)) * .25 + .5).toFloat()
            val variation = when (textureKind) {
                "fiber" -> .18f * coarse + .18f * medium + .16f * fine + if (streak > .91f) .48f else 0f
                "cotton" -> .58f * coarse + .27f * medium + .15f * fine
                "rough" -> .12f * coarse + .23f * medium + .65f * fine
                "recycled" -> .12f * coarse + .16f * medium + .22f * fine + if (fine > .992f) .5f else 0f
                "linen" -> .18f * fine + .82f * cross
                "sand" -> if (readestStyle) .04f * coarse + .08f * medium + .88f * fine else .08f * coarse + .12f * medium + .80f * fine
                "concrete" -> if (readestStyle) .38f * coarse + .42f * medium + .20f * fine else .58f * coarse + .29f * medium + .13f * fine
                "paper" -> if (readestStyle) .10f * coarse + .18f * medium + .72f * fine else .22f * coarse + .25f * medium + .43f * fine
                "parchment" -> .42f * coarse + .28f * medium + .18f * fine +
                    if (streak > .94f) .12f else 0f
                "scrapbook" -> .24f * coarse + .24f * medium + .20f * fine +
                    if (noise(x / 5, y / 5, 211) > (if (readestStyle) .975f else .965f)) (if (readestStyle) .22f else .32f) else 0f
                "leaves" -> {
                    val vein = kotlin.math.abs(kotlin.math.sin(x * .035 + kotlin.math.sin(y * .018) * 2.4)).toFloat()
                    .18f * coarse + .16f * fine + .66f * (1f - vein)
                }
                "moon" -> {
                    val cx = (x % 64) - 32
                    val cy = (y % 64) - 32
                    val radius = kotlin.math.sqrt((cx * cx + cy * cy).toFloat())
                    .18f * fine + .25f * medium + if (radius in 21f..25f) .52f else .16f * coarse
                }
                "night-sky" -> .18f * coarse + .12f * medium + .10f * fine +
                    if (noise(x, y, 307) > (if (readestStyle) .997f else .994f)) (if (readestStyle) .42f else .62f) else 0f
                else -> .22f * coarse + .25f * medium + .43f * fine +
                    if (streak > .975f) .10f else 0f
            }.coerceIn(0f, 1f)
            val channel = if (dark) {
                (12f + variation * 34f).toInt().coerceIn(12, 46)
            } else {
                (255f - variation * 12f).toInt().coerceIn(243, 255)
            }
            pixels[y * baseSize + x] = AndroidColor.argb(255, channel, channel, channel)
        }
    }
    val bitmap = Bitmap.createBitmap(baseSize, baseSize, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, baseSize, 0, 0, baseSize, baseSize)
    val targetSize = when (sizeMode) {
        "cover" -> 512
        "contain" -> 128
        else -> 256
    }
    val scaled = if (targetSize == baseSize) bitmap else Bitmap.createScaledBitmap(bitmap, targetSize, targetSize, true).also { bitmap.recycle() }
    return scaled.asImageBitmap()
}

@Composable
internal fun ReadestProgressSettingsPanel(
    progress: Float,
    currentChapter: String,
    canPreviousPage: Boolean,
    canNextPage: Boolean,
    canPreviousChapter: Boolean,
    canNextChapter: Boolean,
    onSeek: (Float) -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
) {
    var previewProgress by remember(progress) { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("阅读进度", "")
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(currentChapter.ifBlank { "正文" }, modifier = Modifier.weight(1f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Slider(value = previewProgress, onValueChange = { previewProgress = it },
            onValueChangeFinished = { onSeek(previewProgress) }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(top = 13.dp), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            ReadestProgressIconButton(Icons.Outlined.SkipPrevious, "上一章", canPreviousChapter, onPreviousChapter)
            ReadestProgressIconButton(Icons.Outlined.NavigateBefore, "上一页", canPreviousPage, onPreviousPage)
            ReadestProgressIconButton(Icons.Outlined.NavigateNext, "下一页", canNextPage, onNextPage)
            ReadestProgressIconButton(Icons.Outlined.SkipNext, "下一章", canNextChapter, onNextChapter)
        }
    }
}

@Composable
private fun ReadestProgressIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)
        .background(if (enabled) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .58f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .22f), CircleShape)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(23.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = .28f))
    }
}

@Composable
internal fun ReadestMoreSettingsPanel(format: String) {
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("文档信息", "")
        Spacer(Modifier.height(8.dp))
        ListItem(headlineContent = { Text("文件格式") }, supportingContent = { Text(format) })
    }
}

@Composable
internal fun ReadestSpeakSettingsPanel(
    status: String, progress: Pair<Int, Int>, rate: Float,
    voices: List<ReaderTtsVoice>, selectedVoiceId: String?,
    engines: List<ReaderTtsEngineInfo>, selectedEngine: String?,
    onRateChange: (Float) -> Unit, onVoiceChange: (String?) -> Unit, onEngineChange: (String?) -> Unit,
    onOpenVoicePicker: () -> Unit,
    onPlayFromBeginning: () -> Unit, onPlayFromChapter: () -> Unit,
    onPlayFromCurrent: () -> Unit, onPlayFromSelection: () -> Unit,
    selectionAvailable: Boolean, selectionLabel: String,
    onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit,
    onRetry: () -> Unit, timerLabel: String, onOpenTimer: () -> Unit
) {
    var engineMenu by remember { mutableStateOf(false) }
    val menuSurface = MaterialTheme.colorScheme.surface
    val menuText = MaterialTheme.colorScheme.onSurface
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("朗读控制", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(status, Modifier.padding(top = 3.dp), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Refresh, contentDescription = "重新连接朗读引擎",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (engines.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { engineMenu = true }, modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = menuText)) {
                        Text(engines.firstOrNull { it.packageName == selectedEngine }?.label ?: "系统默认引擎",
                            color = menuText, maxLines = 1, fontSize = 11.sp)
                    }
                    DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false },
                        containerColor = menuSurface) {
                        DropdownMenuItem(text = { Text("系统默认引擎", color = menuText) },
                            onClick = { onEngineChange(null); engineMenu = false })
                        engines.forEach { engine -> DropdownMenuItem(
                            text = { Text(engine.label, color = menuText) },
                            onClick = { onEngineChange(engine.packageName); engineMenu = false }) }
                    }
                }
                OutlinedButton(onClick = onOpenVoicePicker, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = menuText)) {
                    Text(voices.firstOrNull { it.id == selectedVoiceId }?.label ?: "选择音色",
                        color = menuText, maxLines = 1, fontSize = 11.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
        } else {
            OutlinedButton(onClick = onOpenVoicePicker, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = menuText)) {
                Text(voices.firstOrNull { it.id == selectedVoiceId }?.label ?: "选择音色",
                    color = menuText, maxLines = 1, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }
        ReadestSettingSlider("语速", rate, 0.5f..2.5f, onRateChange, String.format("%.1f×", rate))
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable(onClick = onOpenTimer),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("定时关闭", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(timerLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = "设置定时关闭",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (progress.second > 0) {
            LinearProgressIndicator(progress = (progress.first.toFloat() / progress.second).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp))
            Text("已完成 ${progress.first}/${progress.second} 段", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Button(onClick = onPlayFromBeginning, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) {
                    Icon(Icons.Outlined.FirstPage, null); Spacer(Modifier.width(3.dp)); Text("从头", fontSize = 12.sp)
                }
                OutlinedButton(onClick = onPlayFromChapter, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) {
                    Icon(Icons.Outlined.BookmarkBorder, null); Spacer(Modifier.width(3.dp)); Text("本章", fontSize = 12.sp)
                }
                OutlinedButton(onClick = onPlayFromCurrent, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)) {
                    Icon(Icons.Outlined.Headphones, null); Spacer(Modifier.width(3.dp)); Text("当前位置", fontSize = 12.sp)
                }
            }
            OutlinedButton(onClick = onPlayFromSelection, enabled = selectionAvailable, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                Icon(Icons.Outlined.TextFields, null); Spacer(Modifier.width(6.dp)); Text("从选定位置朗读", fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(selectionLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Pause, null); Spacer(Modifier.width(4.dp)); Text("暂停") }
                OutlinedButton(onClick = onResume, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("继续") }
                IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, contentDescription = "停止朗读") }
            }
        }
    }
}

@Composable
private fun ReadestPanelHeading(title: String, subtitle: String) {
    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun ReadestSettingSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onValue: (Float) -> Unit, label: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValue, valueRange = range)
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadestSleepTimerSheet(
    backgroundColor: Color,
    contentColor: Color,
    selectedMinutes: Int,
    chapterEndEnabled: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onChapterEnd: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(38.dp).height(4.dp).background(contentColor.copy(alpha = .28f), RoundedCornerShape(4.dp)))
            }
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Text("定时关闭", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(22.dp))
            Text("按时间关闭", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 20, 30, 60).forEach { minutes ->
                    val selected = selectedMinutes == minutes && !chapterEndEnabled
                    Surface(
                        modifier = Modifier.weight(1f).height(42.dp).clickable { onSelectMinutes(minutes) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                            else contentColor.copy(alpha = .08f),
                        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, contentColor.copy(alpha = .12f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("${minutes}分", fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else contentColor)
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onChapterEnd),
                shape = RoundedCornerShape(14.dp),
                color = if (chapterEndEnabled) MaterialTheme.colorScheme.primary.copy(alpha = .13f)
                    else contentColor.copy(alpha = .06f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, if (chapterEndEnabled) MaterialTheme.colorScheme.primary.copy(alpha = .55f)
                    else contentColor.copy(alpha = .12f)
                )
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = null,
                        tint = if (chapterEndEnabled) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = .72f))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("本章结束后关闭", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    RadioButton(selected = chapterEndEnabled, onClick = onChapterEnd)
                }
            }
            if (selectedMinutes > 0 || chapterEndEnabled) {
                TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) {
                    Text("取消定时")
                }
                }
            }
        }
    }


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadestVoicePickerDialog(
    voices: List<ReaderTtsVoice>,
    selectedVoiceId: String?,
    favoriteIds: Set<String>,
    pinnedIds: Set<String>,
    backgroundColor: Color,
    foregroundColor: Color,
    dark: Boolean,
    paperTexture: String,
    paperTextureOpacity: Float,
    paperTextureSize: String,
    onFavoriteChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onPreview: (String) -> Unit,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val foreground = foregroundColor
    val secondary = foregroundColor.copy(alpha = .68f)
    val filtered = remember(voices, query, favoriteIds, pinnedIds) {
        voices.filter { voice ->
            query.isBlank() || voice.label.contains(query, true) ||
                voice.locale.contains(query, true) || voice.id.contains(query, true)
        }.sortedWith(compareBy<ReaderTtsVoice>(
            { if (it.id in pinnedIds) 0 else 1 },
            { if (it.id in favoriteIds) 0 else 1 },
            { if (it.offline) 0 else 1 },
            { it.label.lowercase() }
        ))
    }
    val selectedIndex = filtered.indexOfFirst { it.id == selectedVoiceId }
    val voiceListState = rememberLazyListState()
    LaunchedEffect(selectedVoiceId, filtered) {
        if (selectedIndex >= 0) voiceListState.scrollToItem(selectedIndex)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false
    )) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = backgroundColor,
            contentColor = foreground,
            shape = RoundedCornerShape(0.dp)
        ) {
            Box(Modifier.fillMaxSize().background(backgroundColor)) {
                ReadestPaperTextureOverlay(paperTexture, paperTextureOpacity, dark, paperTextureSize)
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.NavigateBefore, contentDescription = "返回")
                    }
                    Text("选择音色", modifier = Modifier.weight(1f),
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = foreground)
                    Text("${voices.size} 个", fontSize = 12.sp, color = secondary,
                        modifier = Modifier.padding(end = 12.dp))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(
                        bottom = 12.dp, start = 16.dp, end = 16.dp, top = 4.dp
                    ),
                    maxLines = 1,
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    placeholder = { Text("搜索音色名称或语言", color = secondary) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "搜索", tint = secondary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "清除搜索", tint = foreground)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = secondary.copy(alpha = .45f),
                        unfocusedBorderColor = secondary.copy(alpha = .28f),
                        focusedTextColor = foreground,
                        unfocusedTextColor = foreground,
                        focusedLeadingIconColor = foreground,
                        unfocusedLeadingIconColor = secondary,
                        cursorColor = foreground
                    )
                )
                if (voices.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("当前本地引擎没有提供可选音色，请检查语音服务或安装语音包。",
                            color = secondary, fontSize = 13.sp)
                    }
                } else if (filtered.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("没有找到匹配的音色", color = secondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        state = voiceListState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { voice ->
                            val selected = voice.id == selectedVoiceId
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(voice.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) foreground.copy(alpha = .13f)
                                    else foreground.copy(alpha = .055f),
                                border = if (selected) BorderStroke(1.dp, foreground.copy(alpha = .48f))
                                    else null
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 5.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(voice.label, color = foreground, fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                                        Text("${voice.locale} · ${if (voice.offline) "离线" else "在线"}",
                                            color = secondary, fontSize = 11.sp,
                                            modifier = Modifier.padding(top = 3.dp))
                                        if (selected) Text("当前使用", color = foreground,
                                            fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                    IconButton(onClick = { onPreview(voice.id) }) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "试听",
                                            tint = foreground)
                                    }
                                    IconButton(onClick = { onFavoriteChange(voice.id) }) {
                                        Icon(
                                            if (voice.id in favoriteIds) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = if (voice.id in favoriteIds) "取消收藏" else "收藏",
                                            tint = if (voice.id in favoriteIds) foreground else secondary
                                        )
                                    }
                                    IconButton(onClick = { onPinChange(voice.id) }) {
                                        Icon(Icons.Outlined.PushPin, contentDescription = if (voice.id in pinnedIds) "取消置顶" else "置顶",
                                            tint = if (voice.id in pinnedIds) foreground else secondary)
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null); onDismiss() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = foreground)
                    ) { Text("使用默认音色") }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = foreground,
                            contentColor = backgroundColor
                        )
                    ) { Text("完成") }
                }
            }
        }
    }
}
}
