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
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
    val tools: List<ConversionTool>
)

private val conversionCategories = listOf(
    ConversionCategory(
        "PDF 转换",
        listOf(
            ConversionTool("pdf_word", "PDF 转 Word", "PDF", "DOCX", "file-word"),
            ConversionTool("pdf_excel", "PDF 转 Excel", "PDF", "XLSX", "file-excel"),
            ConversionTool("pdf_image", "PDF 转图片", "PDF", "PNG / JPG", "file-image"),
            ConversionTool("pdf_md", "PDF 转 Markdown", "PDF", "MD", "file-markdown"),
            ConversionTool("pdf_manage", "PDF 页面管理", "PDF", "排序 / 拆分 / 合并", "file-pdf-merge")
        )
    ),
    ConversionCategory(
        "Office 转 PDF",
        listOf(
            ConversionTool("word_pdf", "Word 转 PDF", "DOCX", "PDF", "file-pdf"),
            ConversionTool("excel_pdf", "Excel 转 PDF", "XLSX", "PDF", "file-pdf"),
            ConversionTool("ppt_pdf", "PPT 转 PDF", "PPTX", "PDF", "file-ppt"),
            ConversionTool("word_md", "Word 转 Markdown", "DOCX", "MD", "file-markdown"),
            ConversionTool("excel_md", "Excel 转 Markdown", "XLSX", "MD", "file-markdown"),
            ConversionTool("ppt_md", "PPT 转 Markdown", "PPTX", "MD", "file-markdown"),
            ConversionTool("txt_md", "TXT 转 Markdown", "TXT", "MD", "file-txt"),
            ConversionTool("csv_md", "CSV 转 Markdown", "CSV", "MD", "file-excel"),
            ConversionTool("html_md", "HTML 转 Markdown", "HTML", "MD", "file-code"),
            ConversionTool("json_md", "JSON 转 Markdown", "JSON", "MD", "file-code"),
            ConversionTool("xml_md", "XML 转 Markdown", "XML", "MD", "file-code")
        )
    ),
    ConversionCategory(
        "其他格式转换",
        listOf(
            ConversionTool("image_pdf", "图片转 PDF", "PNG / JPG", "PDF", "file-image"),
            ConversionTool("word_txt", "Word 转 TXT", "DOCX", "TXT", "file-txt")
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
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            conversionCategories.forEach { category ->
                item(key = category.title) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.width(3.dp).height(18.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                            )
                            Text(category.title, Modifier.padding(start = 9.dp), color = AppColors.MyText,
                                fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                        category.tools.chunked(4).forEach { rowTools ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                rowTools.forEach { tool ->
                                    ConversionToolCard(tool, Modifier.weight(1f)) { onOpenTool(tool.id) }
                                }
                                repeat(4 - rowTools.size) { Spacer(Modifier.weight(1f)) }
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
    val tile = AppColors.Field
    val tint = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.height(104.dp).clickable(onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(Modifier.size(48.dp).background(tile, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(appLineIconVector(tool.icon), contentDescription = tool.title, tint = tint, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(9.dp))
        Text(tool.title, color = AppColors.MyText, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 16.sp)
    }
}
@Composable
fun ConversionTaskScreen(taskId: String, onBack: () -> Unit) {
    if (taskId == "pdf_manage") { PdfPageManagerScreen(onBack); return }
    val context = LocalContext.current
    val task = remember(taskId) {
        conversionCategories.flatMap { it.tools }.firstOrNull { it.id == taskId }
    }
    var selectedFile by remember(taskId) { mutableStateOf<String?>(null) }
    var selectedFileSize by remember(taskId) { mutableStateOf<Long?>(null) }
    var selectedFileMime by remember(taskId) { mutableStateOf<String?>(null) }
    var selectedUri by remember(taskId) { mutableStateOf<android.net.Uri?>(null) }
    var selectedImages by remember(taskId) { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var imageNames by remember(taskId) { mutableStateOf<List<String>>(emptyList()) }
    var imagePickerVisible by remember(taskId) { mutableStateOf(false) }
    var busy by remember(taskId) { mutableStateOf(false) }
    var message by remember(taskId) { mutableStateOf<String?>(null) }
    var pendingOutput by remember(taskId) { mutableStateOf<ConversionOutput?>(null) }
    var savedOutputUri by remember(taskId) { mutableStateOf<android.net.Uri?>(null) }
    var savedFolderHint by remember(taskId) { mutableStateOf<String?>(null) }
    var savedOutputName by remember(taskId) { mutableStateOf<String?>(null) }
    var savedOutputSize by remember(taskId) { mutableLongStateOf(0L) }
    var savedOutputMime by remember(taskId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val outputMime = when (taskId) {
        "pdf_word" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pdf_excel" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pdf_image" -> "application/zip"
        "pdf_md", "word_md", "excel_md", "ppt_md", "txt_md", "csv_md", "html_md", "json_md", "xml_md" -> "application/octet-stream"
        "word_txt" -> "text/plain"
        else -> "application/pdf"
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(outputMime)) { destination ->
        val output = pendingOutput
        if (output != null) {
            if (destination == null) {
                message = "已取消保存，转换结果仍保留，可重新选择保存位置"
            } else {
                runCatching {
                    context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } } ?: error("无法创建目标文件")
                }.onSuccess {
                    savedOutputUri = destination
                    savedFolderHint = conversionReadableFolder(context, destination)
                    savedOutputName = output.file.name
                    savedOutputSize = output.file.length()
                    savedOutputMime = output.mimeType
                    pendingOutput = null
                    message = "导出成功"
                }.onFailure {
                    savedOutputUri = null
                    savedFolderHint = null
                    savedOutputName = null
                    savedOutputSize = 0L
                    savedOutputMime = null
                    message = "保存失败，转换结果已保留，可重新选择位置：" + (it.message ?: "未知错误")
                }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            pendingOutput = null
            savedOutputUri = null
            savedFolderHint = null
            savedOutputName = null
            savedOutputSize = 0L
            savedOutputMime = null
            message = null
            selectedFile = null
            selectedFileSize = null
            selectedFileMime = null
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    selectedFile = if (nameIndex >= 0) cursor.getString(nameIndex) else uri.lastPathSegment
                    selectedFileSize = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                }
            }
            selectedFileMime = context.contentResolver.getType(uri)
            if (selectedFile == null) selectedFile = uri.lastPathSegment ?: "已选中文件"
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            message = null
        } else {
            message = "已取消选择文件，原文件保持不变"
        }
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
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("转换方向", color = AppColors.MyText.copy(alpha = 0.62f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        FormatBlock(task?.input ?: "源文件")
                        Icon(appLineIconVector("arrow-right"), contentDescription = "转换为", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        FormatBlock(task?.output ?: "目标格式")
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("源文件", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); Text(if (taskId == "image_pdf") "最多 50 张" else "支持的格式", color = AppColors.MyText.copy(alpha = 0.48f), fontSize = 11.sp) }
            if (taskId == "image_pdf" || selectedUri == null) {
                Card(
                    modifier = Modifier.fillMaxWidth().height(116.dp).clickable {
                        if (taskId == "image_pdf") imagePickerVisible = true else {
                            val mimeTypes = when (task?.input) {
                                "PDF" -> arrayOf("application/pdf")
                                "DOCX" -> arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                                "XLSX" -> arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                "PPTX" -> arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation")
                                "TXT" -> arrayOf("text/plain")
                                "CSV" -> arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel")
                                "HTML" -> arrayOf("text/html", "application/xhtml+xml")
                                "JSON" -> arrayOf("application/json", "text/json")
                                "XML" -> arrayOf("application/xml", "text/xml")
                                else -> arrayOf("*/*")
                            }
                            filePicker.launch(mimeTypes)
                        }
                    },
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(appLineIconVector(if (taskId == "image_pdf") "file-image" else "upload"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(if (taskId == "image_pdf") "点击选择图片" else "点击选择文件", color = AppColors.MyText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(if (taskId == "image_pdf") "支持多选，确认后可调整图片顺序" else "支持从设备文件中选择", color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 11.sp)
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(AppColors.Field, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                            Icon(appLineIconVector("file-text"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(selectedFile ?: "已选中文件", color = AppColors.MyText, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val sizeLabel = selectedFileSize?.let { bytes ->
                                when {
                                    bytes >= 1024L * 1024L -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
                                    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
                                    else -> "$bytes B"
                                }
                            } ?: "大小未知"
                            Text("${selectedFileMime ?: task?.input ?: "文件"} · $sizeLabel", color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.TextButton(onClick = {
                                val mimeTypes = when (task?.input) {
                                    "PDF" -> arrayOf("application/pdf")
                                    "DOCX" -> arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                                    "XLSX" -> arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                    "PPTX" -> arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation")
                                    "TXT" -> arrayOf("text/plain")
                                    "CSV" -> arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel")
                                    "HTML" -> arrayOf("text/html", "application/xhtml+xml")
                                    "JSON" -> arrayOf("application/json", "text/json")
                                    "XML" -> arrayOf("application/xml", "text/xml")
                                    else -> arrayOf("*/*")
                                }
                                filePicker.launch(mimeTypes)
                            }) { Text("替换", fontSize = 12.sp) }
                            androidx.compose.material3.TextButton(onClick = {
                                selectedUri = null
                                pendingOutput = null
                                savedOutputUri = null
                                savedFolderHint = null
                                savedOutputName = null
                                savedOutputSize = 0L
                                savedOutputMime = null
                                selectedFile = null
                                selectedFileSize = null
                                selectedFileMime = null
                                message = null
                            }) { Text("移除", fontSize = 12.sp) }
                        }
                    }
                }
            }

            if (taskId == "image_pdf" && selectedImages.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("图片列表", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${selectedImages.size}/50 · 长按拖动排序", color = AppColors.MyText.copy(alpha = 0.5f), fontSize = 11.sp)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedImages.size, key = { selectedImages[it].toString() }) { index ->
                        val imageUri = selectedImages[index]
                        var previewBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
                        var dragDistance by remember(imageUri) { mutableFloatStateOf(0f) }
                        LaunchedEffect(imageUri) {
                            previewBitmap = withContext(Dispatchers.IO) {
                                runCatching { conversionThumbnail(context, imageUri, 240) }.getOrNull()
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = AppColors.MyCard), shape = RoundedCornerShape(12.dp)) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .pointerInput(imageUri, index, selectedImages.size) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragDistance = 0f },
                                            onDrag = { change, amount -> change.consume(); dragDistance += amount.y },
                                            onDragEnd = {
                                                val steps = (dragDistance / 76.dp.toPx()).toInt()
                                                val target = (index + steps).coerceIn(0, selectedImages.lastIndex)
                                                if (target != index) {
                                                    selectedImages = selectedImages.toMutableList().also { val v = it.removeAt(index); it.add(target, v) }
                                                    imageNames = imageNames.toMutableList().also { val v = it.removeAt(index); it.add(target, v) }
                                                }
                                                dragDistance = 0f
                                            },
                                            onDragCancel = { dragDistance = 0f }
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${index + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                if (previewBitmap != null) {
                                    Image(
                                        bitmap = previewBitmap!!.asImageBitmap(),
                                        contentDescription = imageNames.getOrNull(index) ?: "图片预览",
                                        modifier = Modifier.padding(start = 10.dp).size(58.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(Modifier.padding(start = 10.dp).size(58.dp).background(AppColors.Field, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                        Icon(appLineIconVector("file-image"), contentDescription = null, tint = AppColors.MyText.copy(alpha = 0.5f))
                                    }
                                }
                                Text(imageNames.getOrNull(index) ?: "图片 ${index + 1}", Modifier.weight(1f).padding(start = 10.dp), color = AppColors.MyText, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                Icon(appLineIconVector("grip"), contentDescription = "长按拖动排序", tint = AppColors.MyText.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                                androidx.compose.material3.IconButton(onClick = {
                                    selectedImages = selectedImages.toMutableList().also { it.removeAt(index) }
                                    imageNames = imageNames.toMutableList().also { it.removeAt(index) }
                                    pendingOutput = null
                                    savedOutputUri = null
                                    savedFolderHint = null
                                    savedOutputName = null
                                    savedOutputSize = 0L
                                    savedOutputMime = null
                                    message = null
                                }) { Icon(appLineIconVector("close"), contentDescription = "移除", tint = AppColors.MyText) }
                            }
                        }
                    }
                }
                androidx.compose.material3.TextButton(
                    onClick = { imagePickerVisible = true },
                    enabled = selectedImages.size < 50
                ) { Text(if (selectedImages.size < 50) "继续添加图片" else "已达到 50 张上限") }
            }


            if (savedOutputUri == null && pendingOutput == null) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("输出设置", color = AppColors.MyText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(appLineIconVector("file-output"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Text("输出格式", Modifier.weight(1f).padding(start = 10.dp), color = AppColors.MyText.copy(alpha = 0.62f), fontSize = 13.sp)
                                Text(task?.output ?: "目标格式", color = AppColors.MyText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.MyText.copy(alpha = 0.07f)))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(appLineIconVector("folder"), contentDescription = null, tint = AppColors.MyText.copy(alpha = 0.58f), modifier = Modifier.size(20.dp))
                                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("保存位置", color = AppColors.MyText.copy(alpha = 0.62f), fontSize = 13.sp)
                                    Text("开始转换后选择保存位置", color = AppColors.MyText.copy(alpha = 0.48f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (savedOutputUri != null && savedOutputName != null && savedFolderHint != null) {
                ConversionResultCard(
                    fileName = savedOutputName!!,
                    fileSize = savedOutputSize,
                    locationHint = savedFolderHint!!,
                    onOpen = {
                        runCatching {
                            val open = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(savedOutputUri, savedOutputMime ?: outputMime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(open, "选择打开文件的软件"))
                        }.onFailure { message = "无法打开文件：" + (it.message ?: "没有可用的软件") }
                    },
                    onShare = {
                        runCatching {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = savedOutputMime ?: outputMime
                                putExtra(Intent.EXTRA_STREAM, savedOutputUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "分享转换后的文件"))
                        }.onFailure { message = "无法分享文件：" + (it.message ?: "未知错误") }
                    },
                    onAgain = {
                        savedOutputUri = null
                        savedFolderHint = null
                        savedOutputName = null
                        savedOutputSize = 0L
                        savedOutputMime = null
                        message = null
                        if (taskId == "image_pdf") {
                            selectedImages = emptyList()
                            imageNames = emptyList()
                        } else {
                            selectedUri = null
                            selectedFile = null
                            selectedFileSize = null
                            selectedFileMime = null
                        }
                    }
                )
            } 
            if (savedOutputUri == null && pendingOutput != null) {
                ConversionPendingSaveCard(
                    fileName = pendingOutput!!.file.name,
                    fileSize = pendingOutput!!.file.length(),
                    message = message ?: "转换已完成，请选择保存位置",
                    onSave = { pendingOutput?.let { saveLauncher.launch(it.file.name) } }
                )
            } else if (savedOutputUri == null && message != null) {
                ConversionStatusCard(message = message!!, busy = busy)
            }
        }
        Box(
            Modifier.fillMaxWidth().background(AppColors.MyBg).padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
                Button(
                    onClick = {
                        if (pendingOutput != null) {
                            pendingOutput?.let { saveLauncher.launch(it.file.name) }
                            return@Button
                        }
                        val uri = selectedUri
                        if ((taskId == "image_pdf" && selectedImages.isEmpty()) || (taskId != "image_pdf" && uri == null) || busy) {
                            message = "请先选择需要转换的文件"
                        } else {
                            scope.launch {
                                busy = true
                                message = "正在转换，请稍候…"
                                try {
                                    val output = withContext(Dispatchers.IO) {
                                        if (taskId == "image_pdf") ConversionEngine.imagesToPdf(context, selectedImages)
                                        else ConversionEngine.convert(context, uri!!, taskId)
                                    }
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
                    enabled = !busy && (pendingOutput != null || (if (taskId == "image_pdf") selectedImages.isNotEmpty() else selectedUri != null)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (busy) CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    ) else Text(when {
                        pendingOutput != null -> "继续保存"
                        savedOutputUri != null -> "再次转换"
                        else -> "开始转换"
                    }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
        }
    }
    if (imagePickerVisible) {
        SharedPhotoPickerScreen(
            onPick = { uri ->
                val merged = (selectedImages + uri).distinct().take(50)
                selectedImages = merged
                imageNames = merged.mapIndexed { index, item -> conversionImageName(context, item, index + 1) }
                imagePickerVisible = false
                pendingOutput = null
                savedOutputUri = null
                savedFolderHint = null
                savedOutputName = null
                savedOutputSize = 0L
                savedOutputMime = null
                message = null
            },
            onPickMany = { picked ->
                val merged = (selectedImages + picked).distinct().take(50)
                selectedImages = merged
                imageNames = merged.mapIndexed { index, uri -> conversionImageName(context, uri, index + 1) }
                imagePickerVisible = false
                pendingOutput = null
                savedOutputUri = null
                savedFolderHint = null
                savedOutputName = null
                savedOutputSize = 0L
                savedOutputMime = null
                message = null
            },
            onClose = { imagePickerVisible = false },
            limit = (50 - selectedImages.size).coerceAtLeast(1)
        )
    }
}

@Composable
private fun ConversionResultCard(
    fileName: String,
    fileSize: Long,
    locationHint: String,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onAgain: () -> Unit
) {
    val sizeLabel = when {
        fileSize >= 1024L * 1024L -> String.format("%.2f MB", fileSize / (1024.0 * 1024.0))
        fileSize >= 1024L -> String.format("%.1f KB", fileSize / 1024.0)
        else -> "$fileSize B"
    }
    val extension = fileName.substringAfterLast('.', "").uppercase()
    val fileIcon = when (extension) {
        "PDF" -> "file-pdf"
        "DOCX", "DOC" -> "file-word"
        "XLSX", "XLS", "CSV" -> "file-excel"
        "PPTX", "PPT" -> "file-ppt"
        "MD" -> "file-markdown"
        "TXT" -> "file-txt"
        "PNG", "JPG", "JPEG", "WEBP" -> "file-image"
        "ZIP" -> "file-archive"
        else -> "file"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(appLineIconVector("check-circle"), contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text("转换成功", Modifier.padding(start = 8.dp), color = AppColors.MyText,
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("已保存", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).background(AppColors.Field, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(appLineIconVector(fileIcon), contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(fileName, color = AppColors.MyText, fontSize = 13.sp,
                        fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("文件 · $sizeLabel", color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.MyText.copy(alpha = 0.08f)))
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(appLineIconVector("folder"), contentDescription = "打开已保存文件",
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("保存位置 · 点击打开", color = AppColors.MyText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(locationHint, color = AppColors.MyText.copy(alpha = 0.72f), fontSize = 11.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(appLineIconVector("external-link"), contentDescription = null,
                    tint = AppColors.MyText.copy(alpha = 0.48f), modifier = Modifier.size(16.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onShare, modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Icon(appLineIconVector("share-2"), contentDescription = null, modifier = Modifier.size(17.dp))
                    Text("分享", Modifier.padding(start = 6.dp), fontSize = 13.sp)
                }
                Button(
                    onClick = onOpen, modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(appLineIconVector("external-link"), contentDescription = null, modifier = Modifier.size(17.dp))
                    Text("打开文件", Modifier.padding(start = 6.dp), fontSize = 13.sp)
                }
            }
            androidx.compose.material3.TextButton(
                onClick = onAgain, modifier = Modifier.align(Alignment.CenterHorizontally)
            ) { Text("再次转换", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ConversionPendingSaveCard(
    fileName: String,
    fileSize: Long,
    message: String,
    onSave: () -> Unit
) {
    val sizeLabel = when {
        fileSize >= 1024L * 1024L -> String.format("%.2f MB", fileSize / (1024.0 * 1024.0))
        fileSize >= 1024L -> String.format("%.1f KB", fileSize / 1024.0)
        else -> "$fileSize B"
    }
    val extension = fileName.substringAfterLast('.', "").uppercase()
    val fileIcon = when (extension) {
        "PDF" -> "file-pdf"
        "DOCX", "DOC" -> "file-word"
        "XLSX", "XLS", "CSV" -> "file-excel"
        "PPTX", "PPT" -> "file-ppt"
        "MD" -> "file-markdown"
        "TXT" -> "file-txt"
        "PNG", "JPG", "JPEG", "WEBP" -> "file-image"
        "ZIP" -> "file-archive"
        else -> "file"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val saveFailed = message.startsWith("保存失败")
            val saveCancelled = message.startsWith("已取消保存")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    appLineIconVector(if (saveFailed) "alert-circle" else if (saveCancelled) "info" else "file-check"),
                    contentDescription = null,
                    tint = if (saveFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    if (saveFailed) "保存未完成" else if (saveCancelled) "等待保存" else "转换已完成",
                    Modifier.padding(start = 8.dp),
                    color = AppColors.MyText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(AppColors.Field, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(appLineIconVector(fileIcon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(start = 11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(fileName, color = AppColors.MyText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("$sizeLabel · 尚未保存到设备", color = AppColors.MyText.copy(alpha = 0.58f), fontSize = 11.sp)
                }
            }
            Text(
                message,
                color = if (saveFailed) MaterialTheme.colorScheme.error else AppColors.MyText.copy(alpha = 0.72f),
                fontSize = 12.sp
            )
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(11.dp)
            ) {
                Icon(appLineIconVector("folder-open"), contentDescription = null, modifier = Modifier.size(17.dp))
                Text("重新选择保存位置", Modifier.padding(start = 7.dp), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ConversionStatusCard(message: String, busy: Boolean) {
    val isError = message.startsWith("转换失败") || message.startsWith("保存失败") || message.startsWith("读取失败")
    val isSuccess = message.contains("成功")
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppColors.MyCard),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    appLineIconVector(if (busy) "loader" else if (isError) "alert-circle" else if (isSuccess) "check-circle" else "info"),
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Text(message, Modifier.padding(start = 9.dp), color = AppColors.MyText, fontSize = 12.sp)
            }
            if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private fun conversionImageName(context: android.content.Context, uri: android.net.Uri, index: Int): String =
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else "图片 $index"
    } ?: "图片 $index"

@Composable
private fun FormatBlock(label: String) {
    val formatIcon = when (label.uppercase()) {
        "PDF" -> "file-pdf"
        "DOCX" -> "file-word"
        "XLSX" -> "file-excel"
        "PPTX" -> "file-ppt"
        "PNG / JPG" -> "file-image"
        "MD" -> "file-markdown"
        "TXT" -> "file-txt"
        else -> "file"
    }
    Column(
        Modifier.widthIn(min = 84.dp).background(AppColors.Field, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(appLineIconVector(formatIcon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(label, color = AppColors.MyText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
fun PdfPageManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    var pageOrder by remember { mutableStateOf<List<Int>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var pageCount by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ConversionOutput?>(null) }
    var savedPdfUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var savedPdfName by remember { mutableStateOf<String?>(null) }
    var savedPdfSize by remember { mutableLongStateOf(0L) }
    var savedPdfFolder by remember { mutableStateOf<String?>(null) }
    var savedPdfMime by remember { mutableStateOf("application/pdf") }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess {
                savedPdfUri = destination
                savedPdfName = output.file.name
                savedPdfSize = output.file.length()
                savedPdfFolder = conversionReadableFolder(context, destination)
                savedPdfMime = "application/pdf"
                message = "PDF 已保存"
            }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pending = null
    }
    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess {
                savedPdfUri = destination
                savedPdfName = output.file.name
                savedPdfSize = output.file.length()
                savedPdfFolder = conversionReadableFolder(context, destination)
                savedPdfMime = "application/zip"
                message = "拆分文件已保存"
            }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pending = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        uris = picked
        names = picked.mapIndexed { index, uri ->
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else "PDF " + (index + 1)
            } ?: "PDF " + (index + 1)
        }
        selected = emptySet(); pageOrder = emptyList(); pageCount = 0; message = null
        picked.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        picked.firstOrNull()?.let { uri ->
            scope.launch {
                busy = true
                try {
                    pageCount = withContext(Dispatchers.IO) { ConversionEngine.pdfPageCount(context, uri) }
                    pageOrder = (0 until pageCount).toList()
                    message = "首个文件共 " + pageCount + " 页；选择多个文件可进行合并。"
                } catch (error: Throwable) {
                    message = "读取失败：" + (error.message ?: "文件不是有效 PDF")
                } finally { busy = false }
            }
        }
    }

    fun execute(action: String) {
        if (uris.isEmpty() || busy) { message = "请先选择 PDF 文件"; return }
        if (action != "merge" && pageCount == 0) { message = "尚未读取页面"; return }
        if (action in listOf("extract", "delete", "rotate", "split") && selected.isEmpty()) {
            message = "请先勾选页面"; return
        }
        scope.launch {
            busy = true; message = "正在处理 PDF…"
            try {
                val output = withContext(Dispatchers.IO) {
                    ConversionEngine.managePdf(context, uris, pageOrder, selected, action)
                }
                pending = output
                if (action == "split") saveZip.launch(output.file.name) else savePdf.launch(output.file.name)
                message = "处理完成，请选择保存位置"
            } catch (error: Throwable) {
                message = "处理失败：" + (error.message ?: "PDF 操作失败")
            } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(appLineIconVector("back"), contentDescription = "返回", tint = AppColors.MyText,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack))
            Text("PDF 页面管理", Modifier.padding(start = 18.dp), color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth().clickable { picker.launch(arrayOf("application/pdf")) },
                    colors = CardDefaults.cardColors(containerColor = AppColors.MyCard), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(appLineIconVector("upload"), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(if (uris.isEmpty()) "选择一个或多个 PDF 文件" else "已选择 " + uris.size + " 个文件", color = AppColors.MyText, fontWeight = FontWeight.SemiBold)
                            Text(if (names.isEmpty()) "多选文件可按选择顺序合并" else names.joinToString("、"), color = AppColors.MyText.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("更换", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }
            }
            item { Text(if (pageCount > 0) "页面顺序 · 共 " + pageCount + " 页" else "页面列表", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            if (pageOrder.isEmpty()) {
                item { Text("选择 PDF 后，可在此调整页面顺序并选择需要处理的页面。", color = AppColors.MyText.copy(alpha = 0.6f), fontSize = 13.sp) }
            } else {
                items(pageOrder.size) { position ->
                    val pageIndex = pageOrder[position]
                    Card(colors = CardDefaults.cardColors(containerColor = AppColors.MyCard), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = pageIndex in selected, onCheckedChange = { checked ->
                                selected = if (checked) selected + pageIndex else selected - pageIndex
                            })
                            Column(Modifier.weight(1f)) {
                                Text("原第 " + (pageIndex + 1) + " 页", color = AppColors.MyText, fontWeight = FontWeight.Medium)
                                Text("当前位置 " + (position + 1), color = AppColors.MyText.copy(alpha = 0.55f), fontSize = 11.sp)
                            }
                            androidx.compose.material3.TextButton(onClick = {
                                if (position > 0) pageOrder = pageOrder.toMutableList().also {
                                    val tmp = it[position - 1]; it[position - 1] = it[position]; it[position] = tmp
                                }
                            }, enabled = position > 0) { Text("上移") }
                            androidx.compose.material3.TextButton(onClick = {
                                if (position < pageOrder.lastIndex) pageOrder = pageOrder.toMutableList().also {
                                    val tmp = it[position + 1]; it[position + 1] = it[position]; it[position] = tmp
                                }
                            }, enabled = position < pageOrder.lastIndex) { Text("下移") }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.TextButton(onClick = { selected = pageOrder.toSet() }, enabled = pageOrder.isNotEmpty()) { Text("全选") }
                    androidx.compose.material3.TextButton(onClick = { selected = emptySet() }, enabled = selected.isNotEmpty()) { Text("清空") }
                    androidx.compose.material3.TextButton(onClick = { pageOrder = pageOrder.sorted() }, enabled = pageOrder.isNotEmpty()) { Text("恢复原序") }
                }
            }
            item {
                Text("页面操作", color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { execute("reorder") }, enabled = uris.size == 1 && pageOrder.isNotEmpty() && !busy, modifier = Modifier.fillMaxWidth()) { Text("按当前顺序导出") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { execute("extract") }, enabled = selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("提取选中页") }
                        Button(onClick = { execute("delete") }, enabled = selected.isNotEmpty() && selected.size < pageCount && !busy, modifier = Modifier.weight(1f)) { Text("删除选中页") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { execute("rotate") }, enabled = selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("旋转 90°") }
                        Button(onClick = { execute("split") }, enabled = selected.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("拆分为单页") }
                    }
                    Button(onClick = { execute("merge") }, enabled = uris.size > 1 && !busy, modifier = Modifier.fillMaxWidth()) { Text("按文件选择顺序合并") }
                }
            }
            if (savedPdfUri != null && savedPdfName != null && savedPdfFolder != null) {
                item {
                    ConversionResultCard(
                        fileName = savedPdfName!!,
                        fileSize = savedPdfSize,
                        locationHint = savedPdfFolder!!,
                        onOpen = {
                            runCatching {
                                val open = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(savedPdfUri, savedPdfMime)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(open, "选择打开文件的软件"))
                            }.onFailure { message = "无法打开文件：" + (it.message ?: "没有可用的软件") }
                        },
                        onShare = {
                            runCatching {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = savedPdfMime
                                    putExtra(Intent.EXTRA_STREAM, savedPdfUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "分享处理后的文件"))
                            }.onFailure { message = "无法分享文件：" + (it.message ?: "未知错误") }
                        },
                        onAgain = {
                            savedPdfUri = null
                            savedPdfName = null
                            savedPdfSize = 0L
                            savedPdfFolder = null
                            message = null
                        }
                    )
                }
            }
            if (busy) item { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) }
            message?.let { status -> item { Text(status, color = AppColors.MyText.copy(alpha = 0.75f), fontSize = 12.sp) } }
        }
    }
}

private fun conversionReadableFolder(context: android.content.Context, uri: android.net.Uri): String {
    val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
    val parentId = documentId.substringBeforeLast('/', missingDelimiterValue = documentId)
    if (parentId.startsWith("primary:")) return "/storage/emulated/0/" + parentId.removePrefix("primary:")
    // Non-primary document providers expose opaque document IDs, not filesystem paths.
    // Do not present those IDs as if they were real Android storage paths.
    return "已选择的保存位置"
}

private fun conversionThumbnail(
    context: android.content.Context,
    uri: android.net.Uri,
    targetSize: Int
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > targetSize * 2 || bounds.outHeight / sample > targetSize * 2) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
