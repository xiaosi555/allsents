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
            ConversionTool("pdf_image", "PDF 转图片", "PDF", "PNG / JPG", "image"),
            ConversionTool("pdf_md", "PDF 转 Markdown", "PDF", "MD", "article"),
            ConversionTool("pdf_manage", "PDF 页面管理", "PDF", "排序 / 拆分 / 合并", "layers")
        )
    ),
    ConversionCategory(
        "Office 转 PDF",
        "将常用办公文档统一导出为 PDF",
        listOf(
            ConversionTool("word_pdf", "Word 转 PDF", "DOCX", "PDF", "article"),
            ConversionTool("excel_pdf", "Excel 转 PDF", "XLSX", "PDF", "grid"),
            ConversionTool("ppt_pdf", "PPT 转 PDF", "PPTX", "PDF", "apps"),
            ConversionTool("word_md", "Word 转 Markdown", "DOCX", "MD", "article"),
            ConversionTool("excel_md", "Excel 转 Markdown", "XLSX", "MD", "grid"),
            ConversionTool("ppt_md", "PPT 转 Markdown", "PPTX", "MD", "apps"),
            ConversionTool("txt_md", "TXT 转 Markdown", "TXT", "MD", "note"),
            ConversionTool("csv_md", "CSV 转 Markdown", "CSV", "MD", "grid"),
            ConversionTool("html_md", "HTML 转 Markdown", "HTML", "MD", "code"),
            ConversionTool("json_md", "JSON 转 Markdown", "JSON", "MD", "code"),
            ConversionTool("xml_md", "XML 转 Markdown", "XML", "MD", "code")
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
    if (taskId == "pdf_manage") { PdfPageManagerScreen(onBack); return }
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
        "pdf_md", "word_md", "excel_md", "ppt_md", "txt_md", "csv_md", "html_md", "json_md", "xml_md" -> "application/octet-stream"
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
                        "TXT" -> arrayOf("text/plain")
                        "CSV" -> arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel")
                        "HTML" -> arrayOf("text/html", "application/xhtml+xml")
                        "JSON" -> arrayOf("application/json", "text/json")
                        "XML" -> arrayOf("application/xml", "text/xml")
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

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess { message = "PDF 已保存" }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
        }
        pending = null
    }
    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { destination ->
        val output = pending
        if (destination != null && output != null) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { target -> output.file.inputStream().use { it.copyTo(target) } }
                    ?: error("无法创建目标文件")
            }.onSuccess { message = "拆分文件已保存" }.onFailure { message = "保存失败：" + (it.message ?: "未知错误") }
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
            if (busy) item { androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) }
            message?.let { status -> item { Text(status, color = AppColors.MyText.copy(alpha = 0.75f), fontSize = 12.sp) } }
        }
    }
}
