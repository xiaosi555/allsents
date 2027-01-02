package com.shiwanju.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shiwanju.app.xingtu.overlay.OverlayItem
import com.shiwanju.app.xingtu.overlay.XingtuGroupOverlayDocument
import com.shiwanju.app.xingtu.overlay.XingtuOverlayCanvas
import com.shiwanju.app.xingtu.overlay.XingtuOverlayPanel
import com.shiwanju.app.xingtu.overlay.XingtuOverlaySession

/**
 * 原生组编辑器：与图片编辑器共用同一套 OverlayCanvas / OverlayPanel / Session。
 * 这里的底图是透明画布，组成员本身仍是独立图层，不会被压成一张图片。
 */
@Composable
fun XingtuGroupEditScreen(
    document: XingtuGroupOverlayDocument,
    initialItems: List<OverlayItem>,
    canvasBitmap: Bitmap,
    pendingImage: Bitmap? = null,
    onImageConsumed: () -> Unit = {},
    onCancel: () -> Unit,
    onSave: (List<OverlayItem>, (Boolean) -> Unit) -> Unit,
    onAddLayer: () -> Unit = {},
) {
    val session = remember(document.groupId) { XingtuOverlaySession(initialItems, minimumItemCount = 2) }
    var panelTab by remember(document.groupId) { mutableStateOf("图层") }
    // 组内编辑优先保留完整画布；需要图层或工具时再从画布入口展开面板。
    var panelVisible by remember(document.groupId) { mutableStateOf(false) }
    var closed by remember(document.groupId) { mutableStateOf(false) }
    var saving by remember(document.groupId) { mutableStateOf(false) }

    LaunchedEffect(pendingImage) {
        val image = pendingImage
        if (image != null) {
            session.addImageSticker(image)
            onImageConsumed()
        }
    }

    LaunchedEffect(session.decorationReopenRequest) {
        val item = session.decorationReopenItemId?.let { id -> session.items.firstOrNull { it.id == id } }
        if (item != null) {
            panelTab = when {
                item.isGraphic -> "形状"
                item.isSticker || item.isImage -> "贴纸"
                else -> "文字"
            }
            panelVisible = true
        }
        session.consumeDecorationReopenRequest()
    }

    fun cancel() {
        if (closed) return
        closed = true
        session.rollbackToCheckpoint()
        onCancel()
    }
    fun save() {
        if (closed || saving) return
        session.finishItemGesture()
        saving = true
        onSave(session.items.toList()) { success ->
            saving = false
            if (success) closed = true
        }
    }
    // 系统返回优先收起工具面板；只有画布状态下再次返回才取消组编辑。\n    BackHandler(enabled = true) { if (panelVisible) panelVisible = false else cancel() }

    Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
        XingtuImageEditTopBar(
            onBack = ::cancel,
            onUndo = { if (session.canUndoItems) session.undoItems() },
            onRedo = { if (session.canRedoItems) session.redoItems() },
            onSave = ::save,
            canUndo = session.canUndoItems,
            canRedo = session.canRedoItems,
        )
        Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF111111))) {
            XingtuOverlayCanvas(
                bitmap = canvasBitmap,
                session = session,
                modifier = Modifier.fillMaxSize(),
                originalBitmap = canvasBitmap,
                // 组内单击只选择成员；双击或面板中的“编辑”才进入对应工具。
                openPanelOnSelect = false,
                onOpenLayers = { panelTab = "图层"; panelVisible = true },
            )
        }
        if (panelVisible) {
            XingtuOverlayPanel(
                session = session,
                sourceBitmap = canvasBitmap,
                tab = panelTab,
                onTab = { panelTab = it },
                // 收起工具面板不等于取消组编辑；顶部返回才负责退出/回滚。
                onClose = { panelVisible = false },
                onFinish = ::save,
                onAddLayer = onAddLayer,
                maxHeight = 360.dp,
                contentMaxHeight = 250.dp,
                autoCreateText = false,
                allowAddText = true,
            )
        }
    }
}
