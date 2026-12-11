package com.shiwanju.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class ConversionTool(
    val id: String,
    val title: String,
    val input: String,
    val output: String,
    val icon: String
)

private data class ConversionCategory(
    val title: String,
    val description: String,
    val tools: List<ConversionTool>
)

private val conversionCategories = listOf(
    ConversionCategory(
        "PDF 转换",
        "将 PDF 内容转换为可编辑或可复用的文件",
        listOf(
            ConversionTool("pdf_word", "PDF 转 Word", "PDF", "DOCX", "article"),
            ConversionTool("pdf_excel", "PDF 转 Excel", "PDF", "XLSX", "grid"),
            ConversionTool("pdf_image", "PDF 转图片", "PDF", "PNG / JPG", "image")
        )
    ),
    ConversionCategory(
        "Office 转 PDF",
        "将常用办公文档统一导出为 PDF",
        listOf(
            ConversionTool("word_pdf", "Word 转 PDF", "DOCX", "PDF", "article"),
            ConversionTool("excel_pdf", "Excel 转 PDF", "XLSX", "PDF", "grid"),
            ConversionTool("ppt_pdf", "PPT 转 PDF", "PPTX", "PDF", "apps")
        )
    ),
    ConversionCategory(
        "其他格式转换",
        "图片与办公文件之间的常用格式转换",
        listOf(
            ConversionTool("image_pdf", "图片转 PDF", "PNG / JPG", "PDF", "image"),
            ConversionTool("word_txt", "Word 转 TXT", "DOCX", "TXT", "note")
        )
    )
)

@Composable
fun ConversionHubScreen(onOpenTool: (String) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                appLineIconVector("back"),
                contentDescription = "返回",
                tint = AppColors.MyText,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack)
            )
            Text(
                "文件转换",
                Modifier.padding(start = 18.dp),
                color = AppColors.MyText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("格式转换工具", color = AppColors.MyText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("按文件类型选择转换方式，进入对应操作界面。", color = AppColors.MyText.copy(alpha = 0.66f), fontSize = 13.sp)
                }
            }
            conversionCategories.forEach { category ->
                item(key = category.title) {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(category.title, color = AppColors.MyText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(category.description, color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 12.sp)
                        }
                        category.tools.chunked(2).forEach { rowTools ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowTools.forEach { tool ->
                                    ConversionToolCard(
                                        tool = tool,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenTool(tool.id) }
                                    )
                                }
                                if (rowTools.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversionToolCard(tool: ConversionTool, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.height(104.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(40.dp).background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    RoundedCornerShape(11.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(appLineIconVector(tool.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(tool.title, color = AppColors.MyText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tool.input} → ${tool.output}", color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ConversionTaskScreen(taskId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val task = remember(taskId) {
        conversionCategories.flatMap { it.tools }.firstOrNull { it.id == taskId }
    }
    var selectedFile by remember(taskId) { mutableStateOf<String?>(null) }
    var selectedUri by remember(taskId) { mutableStateOf<android.net.Uri?>(null) }
    var busy by remember(taskId) { mutableStateOf(false) }
    var message by remember(taskId) { mutableStateOf<String?>(null) }
    var pendingOutput by remember(taskId) { mutableStateOf<ConversionOutput?>(null) }
    val scope = rememberCoroutineScope()
    val outputMime = when (taskId) {
        "pdf_word" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pdf_excel" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pdf_image" -> "application/zip"
        "word_txt" -> "text/plain"
        else -> "application/pdf"
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(outputMime)) { destination ->
        val output = pendingOutput
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } } ?: error("无法创建目标文件")
            }.onSuccess { message = "转换完成，文件已保存" }
             .onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pendingOutput = null
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selectedUri = uri
        selectedFile = uri?.let { picked ->
            context.contentResolver.query(picked, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else picked.lastPathSegment
            }
        }
        message = null
        if (uri != null) runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(appLineIconVector("back"), contentDescription = "返回", tint = AppColors.MyText,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Text(task?.title ?: "文件转换", Modifier.padding(start = 18.dp), color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("转换类型", color = AppColors.MyText.copy(alpha = 0.6f), fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        FormatBlock(task?.input ?: "源文件")
                        Icon(appLineIconVector("swap"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        FormatBlock(task?.output ?: "目标格式")
                    }
                }
            }

            Text("选择需要转换的文件", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Card(
                modifier = Modifier.fillMaxWidth().height(132.dp).clickable {
                    val mimeTypes = when (task?.input) {
                        "PDF" -> arrayOf("application/pdf")
                        "DOCX" -> arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                        "XLSX" -> arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        "PPTX" -> arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation")
                        "PNG / JPG" -> arrayOf("image/png", "image/jpeg")
                        else -> arrayOf("*/*")
                    }
                    filePicker.launch(mimeTypes)
                },
                colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(appLineIconVector("upload"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(selectedFile ?: "点击选择文件", color = AppColors.MyText, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("支持从设备文件中选择", color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 11.sp)
                }
            }

            Button(
                onClick = {
                    val uri = selectedUri
                    if (uri == null || busy) {
                        message = "请先选择需要转换的文件"
                    } else {
                        scope.launch {
                            busy = true
                            message = "正在转换，请稍候…"
                            try {
                                val output = withContext(Dispatchers.IO) { ConversionEngine.convert(context, uri, taskId) }
                                pendingOutput = output
                                message = "转换完成，选择保存位置"
                                saveLauncher.launch(output.file.name)
                            } catch (error: Throwable) {
                                message = "转换失败：" + (error.message ?: "文件格式不受支持")
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
                enabled = selectedUri != null && !busy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                else Text("开始转换", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            message?.let { Text(it, color = AppColors.MyText.copy(alpha = 0.78f), fontSize = 12.sp) }
        }
    }
}

@Composable
private fun FormatBlock(label: String) {
    Column(
        Modifier.widthIn(min = 84.dp).background(AppColors.Field, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(appLineIconVector("article"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(label, color = AppColors.MyText, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
