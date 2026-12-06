package com.shiwanju.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
        Text("字体与排版", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        ReadestSettingSlider("字号", fontSize, 13f..30f, onFontSizeChange, "${fontSize.toInt()} sp")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f)) {
                ReadestSettingSlider("页边距", margin, 12f..48f, onMarginChange, "${margin.toInt()} dp")
            }
            Column(Modifier.weight(1f)) {
                ReadestSettingSlider("行距", lineSpacing, 1.2f..2.4f, onLineSpacingChange, String.format("%.1f", lineSpacing))
            }
        }
    }
}

@Composable
internal fun ReadestThemeSettingsPanel(theme: String, onThemeChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("颜色", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(listOf("浅色", "护眼", "羊皮纸", "深灰", "夜间")) { name ->
                val selected = theme == name
                Surface(
                    modifier = Modifier.width(76.dp).height(42.dp).clickable { onThemeChange(name) },
                    shape = RoundedCornerShape(9.dp),
                    color = when (name) {
                        "护眼" -> Color(0xFFE9E7D8)
                        "羊皮纸" -> Color(0xFFF2E7D0)
                        "深灰" -> Color(0xFF303238)
                        "夜间" -> Color(0xFF17191D)
                        else -> Color(0xFFFAF9F6)
                    },
                    border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(name, color = if (name == "深灰" || name == "夜间") Color.White else Color(0xFF292A2D), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReadestProgressSettingsPanel(progress: Float, onSeek: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("阅读进度", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${(progress * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        Slider(value = progress.coerceIn(0f, 1f), onValueChange = onSeek)
        Text("拖动滑块跳转阅读位置", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }
}

@Composable
internal fun ReadestMoreSettingsPanel(format: String) {
    Column(Modifier.fillMaxWidth()) {
        Text("文档信息", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ListItem(headlineContent = { Text("文件格式") }, supportingContent = { Text(format) })
        ListItem(headlineContent = { Text("当前可用功能") }, supportingContent = { Text("目录导航、正文搜索、阅读进度、字体与主题设置、书签") })
        ListItem(headlineContent = { Text("后续接入") }, supportingContent = { Text("真实文本高亮与笔记、EPUB/PDF 阅读引擎、声屿朗读") })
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("朗读", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(status, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { engineMenu = true }) {
                    Text(engines.firstOrNull { it.packageName == selectedEngine }?.label ?: "系统默认引擎", maxLines = 1)
                }
                DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                    DropdownMenuItem(text = { Text("系统默认引擎") }, onClick = { onEngineChange(null); engineMenu = false })
                    engines.forEach { engine -> DropdownMenuItem(text = { Text(engine.label) }, onClick = { onEngineChange(engine.packageName); engineMenu = false }) }
                }
            }
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { voiceMenu = true }) {
                    Text(voices.firstOrNull { it.id == selectedVoiceId }?.let { it.label } ?: "默认音色", maxLines = 1)
                }
                DropdownMenu(expanded = voiceMenu, onDismissRequest = { voiceMenu = false }) {
                    DropdownMenuItem(text = { Text("默认音色") }, onClick = { onVoiceChange(null); voiceMenu = false })
                    voices.forEach { voice -> DropdownMenuItem(text = { Text(voice.label + " · " + voice.locale + if (voice.offline) " · 离线" else "") }, onClick = { onVoiceChange(voice.id); voiceMenu = false }) }
                }
            }
        }
        ReadestSettingSlider("语速", rate, 0.5f..2.5f, onRateChange, String.format("%.1f×", rate))
        if (progress.second > 0) Text("已完成 ${progress.first}/${progress.second} 段", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onPlay, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("朗读") }
            OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Pause, null); Spacer(Modifier.width(4.dp)); Text("暂停") }
            OutlinedButton(onClick = onResume, modifier = Modifier.weight(1f)) { Text("继续") }
            IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, contentDescription = "停止朗读") }
        }
    }
}

@Composable
private fun ReadestSettingSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit, label: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValue, valueRange = range)
    }
}
