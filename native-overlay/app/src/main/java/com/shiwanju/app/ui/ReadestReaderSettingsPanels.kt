package com.shiwanju.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReadestFontSettingsPanel(
    fontSize: Float,
    lineSpacing: Float,
    margin: Float,
    onFontSizeChange: (Float) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onMarginChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Text("字体与排版", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        ReadestSettingSlider("字号", fontSize, 13f..30f, onFontSizeChange, "${fontSize.toInt()} sp")
        ReadestSettingSlider("行距", lineSpacing, 1.2f..2.4f, onLineSpacingChange, String.format("%.1f", lineSpacing))
        ReadestSettingSlider("页边距", margin, 12f..48f, onMarginChange, "${margin.toInt()} dp")
    }
}

@Composable
internal fun ReadestThemeSettingsPanel(theme: String, onThemeChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Text("阅读主题", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        listOf("浅色", "护眼", "羊皮纸", "深灰", "夜间").forEach { name ->
            Row(
                Modifier.fillMaxWidth().clickable { onThemeChange(name) }.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = theme == name, onClick = { onThemeChange(name) })
                Text(name)
            }
        }
    }
}

@Composable
internal fun ReadestProgressSettingsPanel(progress: Float, onSeek: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Text("阅读进度", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text("当前位置 · ${(progress * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value = progress.coerceIn(0f, 1f), onValueChange = onSeek)
    }
}

@Composable
internal fun ReadestMoreSettingsPanel(format: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Text("文档信息", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ListItem(
            headlineContent = { Text("文件格式") },
            supportingContent = { Text(format) }
        )
        ListItem(
            headlineContent = { Text("当前可用功能") },
            supportingContent = { Text("目录导航、正文搜索、阅读进度、字体与主题设置、书签") }
        )
        ListItem(
            headlineContent = { Text("后续接入") },
            supportingContent = { Text("真实文本高亮与笔记、EPUB/PDF 阅读引擎、声屿朗读") }
        )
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        Text("朗读", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("当前使用 Android 系统 TTS 兼容引擎；声屿离线 TTS 尚未直连。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("引擎", fontWeight = FontWeight.Medium)
        Box {
            TextButton(onClick = { engineMenu = true }) { Text(engines.firstOrNull { it.packageName == selectedEngine }?.label ?: "系统默认引擎") }
            DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                DropdownMenuItem(text = { Text("系统默认引擎") }, onClick = { onEngineChange(null); engineMenu = false })
                engines.forEach { engine -> DropdownMenuItem(text = { Text(engine.label) }, onClick = { onEngineChange(engine.packageName); engineMenu = false }) }
            }
        }
        Text("音色", fontWeight = FontWeight.Medium)
        Box {
            TextButton(onClick = { voiceMenu = true }) { Text(voices.firstOrNull { it.id == selectedVoiceId }?.let { it.label + " · " + it.locale } ?: "默认音色") }
            DropdownMenu(expanded = voiceMenu, onDismissRequest = { voiceMenu = false }) {
                DropdownMenuItem(text = { Text("默认音色") }, onClick = { onVoiceChange(null); voiceMenu = false })
                voices.forEach { voice -> DropdownMenuItem(text = { Text(voice.label + " · " + voice.locale + if (voice.offline) " · 离线" else "") }, onClick = { onVoiceChange(voice.id); voiceMenu = false }) }
            }
        }
        ReadestSettingSlider("语速", rate, 0.5f..2.5f, onRateChange, String.format("%.1f×", rate))
        Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (progress.second > 0) Text("已完成 " + progress.first + "/" + progress.second + " 段", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onPlay, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("从头朗读") }
            OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Pause, null); Spacer(Modifier.width(4.dp)); Text("暂停") }
            OutlinedButton(onClick = onResume, modifier = Modifier.weight(1f)) { Text("继续") }
            IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, contentDescription = "停止朗读") }
        }
    }
}
@Composable
private fun ReadestSettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValue: (Float) -> Unit,
    label: String
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValue, valueRange = range)
    }
}
