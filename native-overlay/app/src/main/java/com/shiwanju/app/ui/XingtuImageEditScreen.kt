package com.shiwanju.app.ui

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.XingtuOverlayCanvas
import com.shiwanju.app.xingtu.overlay.OverlayRenderer
import com.shiwanju.app.xingtu.overlay.XingtuOverlayPanel
import com.shiwanju.app.xingtu.overlay.XingtuOverlaySession
import org.json.JSONObject
import java.io.File
import java.util.Locale

@Composable
fun XingtuImageEditScreen(
    vm: AppViewModel,
    initialTool: String,
    sourceImageName: String,
    returnToArticleDock: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    // Every close/back/cancel path exits exactly one navigation level via the caller's stack.
    val latestReturnHandler by rememberUpdatedState(onBack)
    val mediaDir = remember { File(context.filesDir, "xingtu_v4_media").apply { mkdirs() } }
    var currentImageName by remember { mutableStateOf(sourceImageName) }
    var activeTool by remember(initialTool) {
        mutableStateOf(initialTool.takeIf { it in setOf("crop", "color", "decoration") } ?: "crop")
    }
    fun returnToPreviousLevel() {
        if (!returnToArticleDock && currentImageName.isNotBlank()) {
            RecordLibraryStore.captureImageRecord(context, currentImageName, initialTool)
        }
        if (returnToArticleDock && currentImageName.isNotBlank()) {
            context.getSharedPreferences("xingtu_v4_canvas_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putString("return_selected_image", currentImageName).apply()
        }
        latestReturnHandler()
    }
    val articleSource = sourceImageName.isNotBlank()
    val sourceFile = remember(currentImageName) { File(mediaDir, currentImageName) }
    val sourceBitmap = remember(currentImageName) {
        if (currentImageName.isBlank()) null
        else runCatching { BitmapFactory.decodeFile(sourceFile.absolutePath) }.getOrNull()
    }
    // Keep the untouched input for editor-wide before/after comparison across tool switches.
    var originalSourceBitmap by remember(sourceImageName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(sourceBitmap) {
        if (originalSourceBitmap == null && sourceBitmap != null) originalSourceBitmap = sourceBitmap
    }
    // Keep decoration layers alive while crop/color create new base-image files.
    // The editor session is scoped to the originating image-edit screen, not each bitmap revision.
    val overlaySession = remember(sourceImageName) { XingtuOverlaySession() }
    var decorationTab by remember(sourceImageName) { mutableStateOf("贴纸") }
    var decorationPanelVisible by remember { mutableStateOf(true) }
    var searchTarget by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(initialTool) {
        val prefs = context.getSharedPreferences("global_image_search", android.content.Context.MODE_PRIVATE)
        if (prefs.getString("pending_tool", null) == initialTool) {
            val target = prefs.getString("pending_target", null)
            prefs.edit().remove("pending_tool").remove("pending_target").apply()
            searchTarget = target
            if (initialTool == "decoration") {
                decorationTab = when (target) {
                    "添加文字" -> "文字"
                    "贴纸" -> "贴纸"
                    "形状" -> "形状"
                    "图层管理" -> "图层"
                    else -> decorationTab
                }
                decorationPanelVisible = true
            }
        }
    }
    LaunchedEffect(overlaySession.decorationReopenRequest) {
        val item = overlaySession.decorationReopenItemId?.let { id -> overlaySession.items.firstOrNull { it.id == id } }
        if (item != null) {
            decorationTab = when {
                item.isGraphic -> "形状"
                item.isSticker || item.isImage -> "贴纸"
                else -> "文字"
            }
            activeTool = "decoration"
            decorationPanelVisible = true
        }
        overlaySession.consumeDecorationReopenRequest()
    }
    var undoImages by remember(sourceImageName) { mutableStateOf(listOf<String>()) }
    var redoImages by remember(sourceImageName) { mutableStateOf(listOf<String>()) }
    fun updateArticleImageReference(oldName: String, newName: String) {
        if (!articleSource || oldName.isBlank() || newName.isBlank() || oldName == newName) return
        runCatching {
            val prefs = context.getSharedPreferences("xingtu_v4_canvas_prefs", android.content.Context.MODE_PRIVATE)
            val raw = prefs.getString("document_state", null) ?: return@runCatching
            val state = JSONObject(raw)
            val html = state.optString("html")
            val oldUrl = "https://xingtu.local/assets/" + oldName
            val newUrl = "https://xingtu.local/assets/" + newName
            if (html.contains(oldUrl)) {
                state.put("html", html.replace(oldUrl, newUrl))
                prefs.edit().putString("document_state", state.toString()).apply()
            }
        }.onFailure { vm.toast("文章图片引用更新失败：" + (it.message ?: "未知错误")) }
    }
    fun undoImage() {
        if (undoImages.isNotEmpty()) {
            val previous = undoImages.last()
            updateArticleImageReference(currentImageName, previous)
            redoImages = redoImages + currentImageName
            currentImageName = previous
            undoImages = undoImages.dropLast(1)
        }
    }
    fun redoImage() {
        if (redoImages.isNotEmpty()) {
            val next = redoImages.last()
            updateArticleImageReference(currentImageName, next)
            undoImages = undoImages + currentImageName
            currentImageName = next
            redoImages = redoImages.dropLast(1)
        }
    }
    var pickerVisible by remember { mutableStateOf(sourceImageName.isBlank()) }
    var layerPickerVisible by remember { mutableStateOf(false) }
    fun importPickedImage(uri: Uri) {
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (!mime.startsWith("image/")) error("请选择图片文件")
            val ext = when (mime.lowercase(Locale.ROOT)) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                "image/heic" -> "heic"
                else -> "jpg"
            }
            val target = File(mediaDir, "image_edit_source_" + vm.newId() + "." + ext)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取图片")
            if (target.length() > 25L * 1024 * 1024) {
                target.delete()
                error("图片文件过大（最大 25 MB）")
            }
            currentImageName = target.name
            pickerVisible = false
        }.onFailure {
            vm.toast("图片导入失败：" + (it.message ?: "无法读取图片"))
            if (currentImageName.isBlank()) returnToPreviousLevel()
        }
    }
    if (pickerVisible) {
        SharedPhotoPickerScreen(
            onPick = ::importPickedImage,
            onClose = {
                pickerVisible = false
                if (currentImageName.isBlank()) returnToPreviousLevel()
            }
        )
    }
    fun writeEditedImage(bitmap: Bitmap): String {
        val output = File(mediaDir, "image_edit_" + vm.newId() + ".png")
        output.outputStream().use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) error("图片保存失败")
        }
        val previousName = currentImageName
        if (previousName.isNotBlank() && previousName != output.name) {
            undoImages = undoImages + previousName
            redoImages = emptyList()
        }
        currentImageName = output.name
        updateArticleImageReference(previousName, output.name)
        return output.name
    }

    fun saveToGallery() {
        val file = File(mediaDir, currentImageName)
        if (!file.isFile) {
            vm.toast("当前图片尚未准备好")
            return
        }
        runCatching {
            val values = ContentValues().apply {
                val ext = file.extension.lowercase(Locale.ROOT).takeIf { it.matches(Regex("[a-z0-9]{1,8}")) } ?: "png"
                val mime = when (ext) { "jpg", "jpeg" -> "image/jpeg"; "webp" -> "image/webp"; "gif" -> "image/gif"; "heic", "heif" -> "image/heic"; else -> "image/png" }
                put(MediaStore.Images.Media.DISPLAY_NAME, "醒图_" + System.currentTimeMillis() + "." + ext)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/醒图")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建相册文件")
            context.contentResolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
                ?: error("无法写入图片")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, done, null, null)
            }
            vm.toast("图片已保存到相册 / Pictures/醒图")
        }.onFailure { vm.toast("保存失败：" + (it.message ?: "未知错误")) }
    }

    BackHandler(enabled = true) {
        if (layerPickerVisible) layerPickerVisible = false
        else if (activeTool == "decoration" && decorationPanelVisible && !returnToArticleDock) decorationPanelVisible = false
        else returnToPreviousLevel()
    }

    if (sourceBitmap == null) {
        Column(
            Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(if (currentImageName.isBlank()) "请选择要编辑的图片" else "无法读取当前图片", color = XingtuV4FixedDark.text)
            TextButton(onClick = ::returnToPreviousLevel) { Text("返回", color = AppColors.Theme) }
        }
        return
    }

    // 底图未选中时编辑整张照片；选中装饰图层时，工具只接收该图层的独立渲染结果。
    val selectedLayer = overlaySession.selected
    val toolSourceBitmap = remember(sourceBitmap, selectedLayer?.id, selectedLayer?.appearance, selectedLayer?.bitmapOverride) {
        selectedLayer?.let { OverlayRenderer.render(it.copy(scale = 1f, opacity = 1f, strokeOn = false, shadowOn = false), sourceBitmap.width.toFloat())?.bitmap } ?: sourceBitmap
    }
    // 编辑选中元素时，工具只处理该元素的像素；预览仍合成底图和其余所有可见图层，便于对照构图。
    val layerPreview: ((Bitmap) -> Bitmap) = if (selectedLayer == null) {
        { image: Bitmap -> overlaySession.composite(image) }
    } else {
        { image: Bitmap -> overlaySession.compositeWithLayerPreview(sourceBitmap, selectedLayer.id, image) }
    }

    when (activeTool) {
        "crop" -> XingtuV4CropEditor(
            source = toolSourceBitmap,
            searchTarget = searchTarget,
            compareBitmap = originalSourceBitmap ?: sourceBitmap,
            overlayPreview = layerPreview,
            layerSession = overlaySession,
            layerBaseBitmap = sourceBitmap,
            onAddLayer = { layerPickerVisible = true },
            onCancel = { returnToPreviousLevel() },
            onConfirm = { cropped ->
                if (selectedLayer != null) {
                    overlaySession.updateLayerBitmap(selectedLayer.id, cropped)
                    // A confirmed crop is a committed layer edit; later closing the decoration
                    // panel must not roll it back as if it were an unconfirmed decoration change.
                    overlaySession.commitCheckpoint()
                } else writeEditedImage(cropped)
            },
            onSwitchTool = { id ->
                activeTool = id
                if (id == "decoration") decorationPanelVisible = true
            },
            onSave = { bitmap ->
                if (selectedLayer != null) {
                    overlaySession.updateLayerBitmap(selectedLayer.id, bitmap)
                    overlaySession.commitCheckpoint()
                    writeEditedImage(overlaySession.composite(sourceBitmap))
                } else writeEditedImage(overlaySession.composite(bitmap))
                if (articleSource) returnToPreviousLevel() else saveToGallery()
            }, onUndo = { if (selectedLayer != null && overlaySession.canUndoItems) overlaySession.undoItems() else undoImage() }, onRedo = { if (selectedLayer != null && overlaySession.canRedoItems) overlaySession.redoItems() else redoImage() }, canUndo = undoImages.isNotEmpty() || (selectedLayer != null && overlaySession.canUndoItems), canRedo = redoImages.isNotEmpty() || (selectedLayer != null && overlaySession.canRedoItems)
        )
        "color" -> XingtuV4ColorAdjustEditor(
            source = toolSourceBitmap,
            searchTarget = searchTarget,
            compareBitmap = originalSourceBitmap ?: sourceBitmap,
            overlayPreview = layerPreview,
            layerSession = overlaySession,
            layerBaseBitmap = sourceBitmap,
            onAddLayer = { layerPickerVisible = true },
            onCancel = { returnToPreviousLevel() },
            onPreview = {},
            onConfirm = { adjusted ->
                if (selectedLayer != null) {
                    overlaySession.updateLayerBitmap(selectedLayer.id, adjusted)
                    // Keep confirmed image adjustments when the decoration panel is closed.
                    overlaySession.commitCheckpoint()
                } else writeEditedImage(adjusted)
            },
            onSwitchTool = { id ->
                activeTool = id
                if (id == "decoration") decorationPanelVisible = true
            },
            onSave = { bitmap ->
                if (selectedLayer != null) {
                    overlaySession.updateLayerBitmap(selectedLayer.id, bitmap)
                    overlaySession.commitCheckpoint()
                    writeEditedImage(overlaySession.composite(sourceBitmap))
                } else writeEditedImage(overlaySession.composite(bitmap))
                if (articleSource) returnToPreviousLevel() else saveToGallery()
            }, onUndo = { if (selectedLayer != null && overlaySession.canUndoItems) overlaySession.undoItems() else undoImage() }, onRedo = { if (selectedLayer != null && overlaySession.canRedoItems) overlaySession.redoItems() else redoImage() }, canUndo = undoImages.isNotEmpty() || (selectedLayer != null && overlaySession.canUndoItems), canRedo = redoImages.isNotEmpty() || (selectedLayer != null && overlaySession.canRedoItems)
        )
        else -> Column(
            Modifier.fillMaxSize().background(XingtuV4FixedDark.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        ) {
            XingtuImageEditTopBar(
                onBack = { if (decorationPanelVisible && !returnToArticleDock) decorationPanelVisible = false else returnToPreviousLevel() },
                onUndo = { if (overlaySession.canUndoItems) overlaySession.undoItems() else undoImage() },
                onRedo = { if (overlaySession.canRedoItems) overlaySession.redoItems() else redoImage() },
                onSave = {
                    runCatching {
                        writeEditedImage(overlaySession.composite(sourceBitmap))
                        if (articleSource) returnToPreviousLevel() else saveToGallery()
                    }.onFailure { vm.toast("保存失败：" + (it.message ?: "未知错误")) }
                },
                canUndo = undoImages.isNotEmpty() || overlaySession.canUndoItems,
                canRedo = redoImages.isNotEmpty() || overlaySession.canRedoItems
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                XingtuOverlayCanvas(
                    sourceBitmap,
                    overlaySession,
                    Modifier.fillMaxSize(),
                    originalBitmap = originalSourceBitmap ?: sourceBitmap,
                    onOpenLayers = {
                        decorationTab = "图层"
                        decorationPanelVisible = true
                    }
                )
            }
            if (decorationPanelVisible) XingtuOverlayPanel(
                session = overlaySession,
                sourceBitmap = sourceBitmap,
                tab = decorationTab,
                onTab = { decorationTab = it },
                onAddLayer = { layerPickerVisible = true },
                onClose = {
                    overlaySession.rollbackToCheckpoint()
                    if (returnToArticleDock) returnToPreviousLevel() else decorationPanelVisible = false
                },
                onFinish = {
                    // Confirm this editing session without flattening its layers into the photo.
                    // The user can tap the same text/sticker/shape later and continue editing it.
                    overlaySession.commitCheckpoint()
                    decorationPanelVisible = false
                },
                maxHeight = 360.dp,
                contentMaxHeight = 250.dp
            )
            if (!decorationPanelVisible) XingtuImageEditToolDock("decoration") { id ->
                if (id == "decoration") decorationPanelVisible = true
                else {
                    // Switch the base-image tool without flattening decoration layers.
                    // Crop/color edits update the bitmap; the same overlay session is retained
                    // and will be rendered over the updated bitmap when decoration is reopened.
                    activeTool = id
                }
            }
        }
    }


    if (layerPickerVisible) {
        SharedPhotoPickerScreen(
            onPick = { uri ->
                val picked = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                if (picked == null) {
                    vm.toast("图层图片读取失败")
                } else {
                    val longest = maxOf(picked.width, picked.height).coerceAtLeast(1)
                    val ratio = minOf(1f, 3072f / longest.toFloat())
                    val layerBitmap = if (ratio < 1f) {
                        Bitmap.createScaledBitmap(
                            picked,
                            (picked.width * ratio).toInt().coerceAtLeast(1),
                            (picked.height * ratio).toInt().coerceAtLeast(1),
                            true
                        )
                    } else picked
                    overlaySession.addImageSticker(layerBitmap, dieCut = false)
                    // Keep the caller's active tool when adding a layer from crop/color.
                    // Only the decoration panel needs to switch to its layer tab.
                    if (activeTool == "decoration") {
                        decorationTab = "图层"
                        decorationPanelVisible = true
                    }
                }
                layerPickerVisible = false
            },
            onClose = { layerPickerVisible = false }
        )
    }
}


@Composable
internal fun XingtuImageEditTopBar(
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).background(XingtuV4FixedDark.bg).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            androidx.compose.material3.Icon(com.shiwanju.app.xingtu.overlay.ui.sym("xmark"), contentDescription = "关闭", tint = XingtuV4FixedDark.text)
        }
        Spacer(Modifier.weight(1f))
        androidx.compose.material3.IconButton(onClick = onUndo, enabled = canUndo) {
            androidx.compose.material3.Icon(com.shiwanju.app.xingtu.overlay.ui.sym("arrow.uturn.backward"), contentDescription = "撤销", tint = if (canUndo) XingtuV4FixedDark.text else XingtuV4FixedDark.dim.copy(alpha = .35f))
        }
        androidx.compose.material3.IconButton(onClick = onRedo, enabled = canRedo) {
            androidx.compose.material3.Icon(com.shiwanju.app.xingtu.overlay.ui.sym("arrow.uturn.forward"), contentDescription = "重做", tint = if (canRedo) XingtuV4FixedDark.text else XingtuV4FixedDark.dim.copy(alpha = .35f))
        }
        Spacer(Modifier.weight(1f))
        androidx.compose.material3.IconButton(onClick = onSave) {
            androidx.compose.material3.Icon(com.shiwanju.app.xingtu.overlay.ui.sym("square.and.arrow.down"), contentDescription = "保存", tint = AppColors.Theme)
        }
    }
}

@Composable
internal fun XingtuImageEditToolDock(activeTool: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).background(XingtuV4FixedDark.card).navigationBarsPadding().padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf("crop" to "裁剪", "color" to "调色", "decoration" to "装饰").forEach { (id, label) ->
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onSelect(id) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(label, color = if (activeTool == id) AppColors.Theme else XingtuV4FixedDark.dim,
                    fontSize = 13.sp, fontWeight = if (activeTool == id) FontWeight.SemiBold else FontWeight.Normal)
                Spacer(Modifier.height(5.dp))
                Box(Modifier.width(22.dp).height(3.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                    .background(if (activeTool == id) AppColors.Theme else Color.Transparent))
            }
        }
    }
}
