package com.shiwanju.app.xingtu.overlay

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Xingtu 4.0 adapter for the original photo OverlaySession.
 * Keeps the original OverlayItem objects as the single source of truth for preview and export.
 */
class XingtuOverlaySession(initial: List<OverlayItem> = emptyList()) {
    var items by mutableStateOf(initial)
        private set
    var selectedId by mutableStateOf<String?>(initial.lastOrNull()?.id)

    val selected: OverlayItem? get() = selectedId?.let { id -> items.firstOrNull { it.id == id } }

    fun replace(items: List<OverlayItem>, selectId: String? = null) {
        this.items = items
        selectedId = selectId?.takeIf { id -> items.any { it.id == id } }
    }

    private fun place(item: OverlayItem): OverlayItem {
        val n = (items.size % 5).toFloat()
        return item.copy(cx = 0.5f + n * 0.03f, cy = 0.5f + n * 0.03f)
    }

    private fun append(item: OverlayItem): String {
        items = items + item
        selectedId = item.id
        return item.id
    }

    fun addText(text: String = "输入文字"): String {
        val base = OverlayItem(text = text)
        val previous = items.lastOrNull { !it.isSticker && !it.isGraphic }
        val item = previous?.copy(
            id = base.id, text = text, cx = base.cx, cy = base.cy,
            scale = 1f, rotation = 0f, size = base.size, wrap = 0f,
        ) ?: base
        return append(place(item))
    }

    fun addSticker(text: String): String =
        append(place(OverlayItem(text = text, isSticker = true, size = 0.18f)))

    fun addImageSticker(bitmap: Bitmap, dieCut: Boolean = false): String {
        val aspect = bitmap.width.toFloat() / maxOf(bitmap.height, 1)
        var item = OverlayItem(
            text = OverlayItem.IMAGE_PLACEHOLDER,
            isSticker = true,
            image = OverlayImage(bitmap),
            size = if (aspect < 0.7f) 0.22f else 0.3f,
        )
        if (dieCut) item = item.copy(
            strokeOn = true, strokeColor = OverlayColor.white, strokeWidth = 0.5f,
            shadowOn = true, shadowColor = OverlayColor.black, shadowOpacity = 0.4f,
            shadowBlur = 0.6f, shadowDistance = 0.25f, shadowAngle = 90f,
        )
        return append(place(item))
    }

    fun addGraphic(kind: GraphicKind): String {
        val style = GraphicStyle(kind = kind, sides = if (kind == GraphicKind.STAR) 5 else 6)
        val base = OverlayItem(text = OverlayItem.IMAGE_PLACEHOLDER, isSticker = true)
        val item = when (kind) {
            GraphicKind.RECT -> base.copy(graphic = style.copy(aspect = 0.22f), size = 0.8f, color = OverlayColor.black, opacity = 0.6f)
            GraphicKind.ARROW -> base.copy(graphic = style.copy(aspect = 0.45f), size = 0.4f, color = OverlayColor.of(1.0, 0.27, 0.27))
            GraphicKind.BUBBLE -> base.copy(graphic = style.copy(aspect = 0.7f), size = 0.45f, color = OverlayColor.white)
            else -> base.copy(graphic = style, size = 0.35f, color = OverlayColor.of(1.0, 0.84, 0.04))
        }
        return append(place(item))
    }

    fun update(id: String, change: (OverlayItem) -> OverlayItem) {
        items = items.map { if (it.id == id) change(it) else it }
    }

    fun change(change: (OverlayItem) -> OverlayItem) { changeSelected(change) }

    fun changeSelected(change: (OverlayItem) -> OverlayItem) {
        selectedId?.let { update(it, change) }
    }

    fun remove(id: String) {
        items = items.filterNot { it.id == id }
        if (selectedId == id) selectedId = null
    }

    fun duplicate(id: String): String? {
        val source = items.firstOrNull { it.id == id } ?: return null
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            cx = (source.cx + 0.05f).coerceAtMost(1.05f),
            cy = (source.cy + 0.05f).coerceAtMost(1.05f),
        )
        return append(copy)
    }

    fun clearSelection() { selectedId = null }

    /** Render/export always consumes the same model that the editor manipulates. */
    fun composite(base: Bitmap): Bitmap = OverlayRenderer.composite(items.filter { it.text.isNotBlank() }, base)
}
