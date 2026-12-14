package com.shiwanju.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReaderVoicePickerPage(
    voices: List<ReaderTtsVoice>,
    selectedVoiceId: String?,
    engineKey: String,
    isDark: Boolean,
    pageBackground: Color,
    pageText: Color,
    mutedText: Color,
    onBack: () -> Unit,
    onSelectVoice: (String?) -> Unit,
    onPreviewVoice: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(engineKey) {
        context.getSharedPreferences("reader_tts_voice_library_v1", Context.MODE_PRIVATE)
    }
    var query by remember { mutableStateOf("") }
    var favoriteIds by remember(engineKey) {
        mutableStateOf(prefs.getStringSet("favorites:$engineKey", emptySet())?.toSet().orEmpty())
    }
    var pinnedIds by remember(engineKey) {
        mutableStateOf(prefs.getStringSet("pinned:$engineKey", emptySet())?.toSet().orEmpty())
    }
    val filteredVoices = remember(voices, query, favoriteIds, pinnedIds) {
        val matching = if (query.isBlank()) voices else voices.filter { voice ->
            voice.label.contains(query, ignoreCase = true) ||
                voice.id.contains(query, ignoreCase = true) ||
                voice.locale.contains(query, ignoreCase = true)
        }
        matching.sortedWith(
            compareByDescending<ReaderTtsVoice> { it.id in pinnedIds }
                .thenByDescending { it.id in favoriteIds }
                .thenBy { it.locale }
                .thenBy { it.label }
        )
    }
    val cardBackground = if (isDark) Color(0xFF25272B) else Color(0xFFF1F0EC)
    val selectedBackground = if (isDark) Color(0xFF303943) else Color(0xFFE9EEF2)
    val accent = MaterialTheme.colorScheme.primary

    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(pageBackground).statusBarsPadding().navigationBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "返回", tint = pageText)
            }
            Text(
                "选择音色", color = pageText, fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
            )
            Text("${voices.size} 个音色", color = mutedText, fontSize = 12.sp, modifier = Modifier.padding(end = 12.dp))
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, start = 16.dp, end = 16.dp, top = 4.dp),
            maxLines = 1,
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text("搜索音色名称或语言", color = mutedText) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "搜索", tint = mutedText)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { query = "" }) { Text("清除", color = pageText, fontSize = 12.sp) }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = mutedText.copy(alpha = 0.45f),
                unfocusedBorderColor = mutedText.copy(alpha = 0.28f),
                focusedTextColor = pageText,
                unfocusedTextColor = pageText,
                focusedLeadingIconColor = pageText,
                unfocusedLeadingIconColor = mutedText,
                cursorColor = pageText
            )
        )
        val defaultMatches = query.isBlank() || "系统默认音色".contains(query, ignoreCase = true)
        if (defaultMatches) {
            VoicePickerRow(
                title = "系统默认音色",
                subtitle = "由当前 Android TTS 引擎自动选择",
                selected = selectedVoiceId == null,
                pageText = pageText, mutedText = mutedText,
                cardBackground = cardBackground, selectedBackground = selectedBackground,
                accent = accent, onClick = { onSelectVoice(null) }
            )
        }
        if (filteredVoices.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp, top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(filteredVoices, key = { it.id }) { voice ->
                    val isFavorite = voice.id in favoriteIds
                    val isPinned = voice.id in pinnedIds
                    val isSelected = voice.id == selectedVoiceId
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                            .background(if (isSelected) selectedBackground else cardBackground)
                            .then(if (isSelected) Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(15.dp)) else Modifier)
                            .padding(start = 14.dp, end = 5.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).clickable { onSelectVoice(voice.id) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    voice.label.substringBefore(" · 在线").substringBefore(" · 离线"),
                                    color = pageText, fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                if (isPinned) Text("置顶", color = accent, fontSize = 10.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                            Text("${voice.locale}  ·  ${if (voice.offline) "离线" else "在线"}", color = mutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onPreviewVoice(voice.id) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "试听", tint = pageText)
                        }
                        IconButton(onClick = {
                            val updated = favoriteIds.toMutableSet()
                            if (isFavorite) updated.remove(voice.id) else updated.add(voice.id)
                            favoriteIds = updated
                            prefs.edit().putStringSet("favorites:$engineKey", updated.toSet()).apply()
                        }) {
                            Icon(if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = if (isFavorite) "取消收藏" else "收藏", tint = if (isFavorite) accent else mutedText)
                        }
                        IconButton(onClick = {
                            val updated = pinnedIds.toMutableSet()
                            if (isPinned) updated.remove(voice.id) else updated.add(voice.id)
                            pinnedIds = updated
                            prefs.edit().putStringSet("pinned:$engineKey", updated.toSet()).apply()
                        }) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = if (isPinned) "取消置顶" else "置顶", tint = if (isPinned) accent else mutedText)
                        }
                        if (isSelected) Icon(Icons.Outlined.Check, contentDescription = "当前音色", tint = accent, modifier = Modifier.padding(end = 8.dp))
                        else Spacer(Modifier.width(8.dp))
                    }
                }
            }
        } else if (query.isNotBlank() && !defaultMatches) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("没有找到匹配的音色", color = mutedText, fontSize = 14.sp)
            }
        } else if (voices.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("正在读取手机已安装的 TTS 音色…", color = mutedText, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun VoicePickerRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    pageText: Color,
    mutedText: Color,
    cardBackground: Color,
    selectedBackground: Color,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (selected) selectedBackground else cardBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = pageText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = mutedText, fontSize = 11.sp)
        }
        if (selected) Icon(Icons.Outlined.Check, contentDescription = "当前音色", tint = accent)
    }
}
