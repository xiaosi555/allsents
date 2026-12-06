package com.shiwanju.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReadestFontSettingsPanel(
    fontSize: Float, lineSpacing: Float, margin: Float,
    onFontSizeChange: (Float) -> Unit, onLineSpacingChange: (Float) -> Unit, onMarginChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("字体与排版", "调整阅读舒适度")
        Surface(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .48f), shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Aa  让文字自然流动，专注每一页阅读。", fontSize = fontSize.sp, lineHeight = (fontSize * lineSpacing).sp,
                    fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                Text("阅读是一种安静的力量。The quick brown fox jumps over the lazy dog.",
                    Modifier.padding(top = 5.dp), fontSize = (fontSize - 3).coerceAtLeast(11f).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    listOf(1.4f, 1.7f, 2.0f).forEach { preset ->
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
            OutlinedButton(onClick = { onFontSizeChange(16f); onLineSpacingChange(1.65f); onMarginChange(24f) },
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) { Text("默认排版") }
            OutlinedButton(onClick = { onFontSizeChange(20f); onLineSpacingChange(1.9f); onMarginChange(30f) },
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) { Text("舒适阅读") }
        }
    }
}

@Composable
internal fun ReadestThemeSettingsPanel(
    theme: String,
    brightness: Float,
    onThemeChange: (String) -> Unit,
    onBrightnessChange: (Float) -> Unit
) {
    val themes = listOf(
        Triple("浅色", Color(0xFFFAF9F6), Color(0xFF292A2D)),
        Triple("护眼", Color(0xFFE9E7D8), Color(0xFF35372D)),
        Triple("羊皮纸", Color(0xFFF2E7D0), Color(0xFF4A3D2D)),
        Triple("深灰", Color(0xFF303238), Color(0xFFE7E7E7)),
        Triple("夜间", Color(0xFF17191D), Color(0xFFE7E7E7))
    )
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("阅读主题", "调节屏幕亮度，并选择阅读纸张")
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("☼", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = brightness.coerceIn(0.05f, 1f),
                onValueChange = onBrightnessChange,
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
            Text("${(brightness * 100).toInt()}%", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(themes) { item ->
                val selected = theme == item.first
                Column(Modifier.width(76.dp).clickable { onThemeChange(item.first) },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(10.dp), color = item.second,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Aa", color = item.third, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(item.first, Modifier.padding(top = 6.dp), fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("当前主题：$theme", Modifier.padding(top = 14.dp), fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ReadestProgressSettingsPanel(progress: Float, onSeek: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("阅读进度", "拖动进度条，或使用下方快捷位置跳转")
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("当前位置", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(progress.coerceIn(0f, 1f) * 100).toInt()}%", fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = progress.coerceIn(0f, 1f), onValueChange = onSeek, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("开头", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("结尾", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0f, .25f, .5f, .75f, 1f).forEach { target ->
                TextButton(
                    onClick = { onSeek(target) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    Text((target * 100).toInt().toString() + "%", fontSize = 10.sp,
                        fontWeight = if (kotlin.math.abs(progress - target) < .04f) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun ReadestMoreSettingsPanel(format: String) {
    Column(Modifier.fillMaxWidth()) {
        ReadestPanelHeading("文档信息", "当前文档与阅读能力")
        Spacer(Modifier.height(8.dp))
        ListItem(headlineContent = { Text("文件格式") }, supportingContent = { Text(format) })
        ListItem(headlineContent = { Text("已提供") }, supportingContent = { Text("目录导航、正文搜索、阅读进度、字体与主题设置、书签") })
        ListItem(headlineContent = { Text("仍在完善") }, supportingContent = { Text("文本标注、翻译、词典和完整 EPUB/PDF 排版引擎") })
    }
}

@Composable
internal fun ReadestSpeakSettingsPanel(
    status: String, progress: Pair<Int, Int>, rate: Float,
    voices: List<ReaderTtsVoice>, selectedVoiceId: String?,
    engines: List<ReaderTtsEngineInfo>, selectedEngine: String?,
    onRateChange: (Float) -> Unit, onVoiceChange: (String?) -> Unit, onEngineChange: (String?) -> Unit,
    onPlay: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit
) {
    var engineMenu by remember { mutableStateOf(false) }
    var voiceMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("朗读控制", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(status, Modifier.padding(top = 3.dp), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text("TTS", Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { engineMenu = true }, modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)) {
                    Text(engines.firstOrNull { it.packageName == selectedEngine }?.label ?: "系统默认引擎",
                        maxLines = 1, fontSize = 11.sp)
                }
                DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                    DropdownMenuItem(text = { Text("系统默认引擎") }, onClick = { onEngineChange(null); engineMenu = false })
                    engines.forEach { engine -> DropdownMenuItem(text = { Text(engine.label) }, onClick = { onEngineChange(engine.packageName); engineMenu = false }) }
                }
            }
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { voiceMenu = true }, modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)) {
                    Text(voices.firstOrNull { it.id == selectedVoiceId }?.label ?: "默认音色", maxLines = 1, fontSize = 11.sp)
                }
                DropdownMenu(expanded = voiceMenu, onDismissRequest = { voiceMenu = false }) {
                    DropdownMenuItem(text = { Text("默认音色") }, onClick = { onVoiceChange(null); voiceMenu = false })
                    voices.forEach { voice -> DropdownMenuItem(
                        text = { Text(voice.label + " · " + voice.locale + if (voice.offline) " · 离线" else "") },
                        onClick = { onVoiceChange(voice.id); voiceMenu = false }) }
                }
            }
        }
        ReadestSettingSlider("语速", rate, 0.5f..2.5f, onRateChange, String.format("%.1f×", rate))
        if (progress.second > 0) {
            LinearProgressIndicator(progress = (progress.first.toFloat() / progress.second).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp))
            Text("已完成 ${progress.first}/${progress.second} 段", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onPlay, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("从头朗读")
            }
            OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Pause, null); Spacer(Modifier.width(4.dp)); Text("暂停")
            }
            IconButton(onClick = onResume) { Icon(Icons.Outlined.PlayArrow, contentDescription = "继续朗读") }
            IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, contentDescription = "停止朗读") }
        }
    }
}

@Composable
private fun ReadestPanelHeading(title: String, subtitle: String) {
    Column {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(subtitle, Modifier.padding(top = 3.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
