package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ReaderReadingPage(onBack: () -> Unit) {
    var panel by remember { mutableStateOf("none") }
    var theme by remember { mutableStateOf("浅色") }
    var fontSize by remember { mutableFloatStateOf(18f) }
    var lineSpacing by remember { mutableFloatStateOf(1.6f) }
    var scrollMode by remember { mutableStateOf("滚动") }
    var bookmarked by remember { mutableStateOf(false) }
    var currentChapter by remember { mutableStateOf("第一章 重新认识阅读") }
    val chapters = listOf("第一章 重新认识阅读", "第二章 建立自己的书架", "第三章 让阅读成为习惯")
    BackHandler { if (panel != "none") panel = "none" else onBack() }

    val pageBg = when (theme) {
        "护眼" -> androidx.compose.ui.graphics.Color(0xFFE8E6D5)
        "夜间" -> androidx.compose.ui.graphics.Color(0xFF202124)
        else -> MaterialTheme.colorScheme.background
    }
    val pageText = if (theme == "夜间") androidx.compose.ui.graphics.Color(0xFFE4E4E4) else MaterialTheme.colorScheme.onBackground

    Column(Modifier.fillMaxSize().background(pageBg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = pageText) }
            Column(Modifier.weight(1f)) {
                Text("阅读示例", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pageText, maxLines = 1)
                Text(currentChapter, fontSize = 11.sp, color = pageText.copy(alpha = .65f), maxLines = 1)
            }
            IconButton(onClick = { bookmarked = !bookmarked }) {
                Icon(if (bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, "书签", tint = if (bookmarked) MaterialTheme.colorScheme.primary else pageText)
            }
            IconButton(onClick = { panel = if (panel == "目录") "none" else "目录" }) { Icon(Icons.Outlined.FormatListBulleted, "目录", tint = pageText) }
            IconButton(onClick = { panel = if (panel == "设置") "none" else "设置" }) { Icon(Icons.Outlined.Tune, "阅读设置", tint = pageText) }
        }

        Row(Modifier.weight(1f).fillMaxWidth()) {
            if (panel == "目录") {
                Column(Modifier.width(230.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
                    Text("目录", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    chapters.forEach { chapter ->
                        Text(chapter, Modifier.fillMaxWidth().clickable { currentChapter = chapter; panel = "none" }
                            .background(if (chapter == currentChapter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 10.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 24.dp)) {
                Text(currentChapter, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = pageText, lineHeight = 34.sp)
                Spacer(Modifier.height(24.dp))
                repeat(7) { index ->
                    Text(
                        if (index == 0) "阅读不只是获取信息，也是一种与自己相处的方式。一本书打开之后，真正重要的是让文字慢慢进入思考，并在日常生活中留下可以实践的部分。"
                        else "当我们拥有一个清晰、舒适的阅读环境，注意力就更容易回到内容本身。可以从喜欢的主题开始，按照自己的节奏阅读，随时记录值得回看的段落。阅读进度不必成为压力，它只是帮助我们记住走到哪里。",
                        fontSize = fontSize.sp, lineHeight = (fontSize * lineSpacing).sp, color = pageText
                    )
                    Spacer(Modifier.height(18.dp))
                }
            }
        }

        if (panel == "设置") {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("阅读设置", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { panel = "none" }) { Icon(Icons.Outlined.Close, "关闭") }
                }
                Text("主题背景", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("浅色", "护眼", "夜间").forEach { FilterChip(selected = theme == it, onClick = { theme = it }, label = { Text(it) }) }
                }
                Text("字号  ${fontSize.toInt()} sp", fontSize = 12.sp)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..28f)
                Text("行距  ${String.format("%.1f", lineSpacing)}", fontSize = 12.sp)
                Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.2f..2.2f)
                Text("阅读方式", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("滚动", "翻页").forEach { FilterChip(selected = scrollMode == it, onClick = { scrollMode = it }, label = { Text(it) }) }
                }
                Text("当前为界面与交互阶段示例；真实分页、字体资源和进度保存将在基础能力阶段接入。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("12%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { currentChapter = chapters.first() }) { Icon(Icons.Outlined.ChevronLeft, "上一章") }
                Text("1 / 3", fontSize = 12.sp)
                IconButton(onClick = { currentChapter = chapters.last() }) { Icon(Icons.Outlined.ChevronRight, "下一章") }
                IconButton(onClick = { panel = "设置" }) { Icon(Icons.Outlined.TextFields, "外观设置") }
            }
        }
    }
}
