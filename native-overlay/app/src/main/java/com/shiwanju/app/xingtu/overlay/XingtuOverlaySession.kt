package com.shiwanju.app.xingtu.overlay

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import com.shiwanju.app.xingtu.overlay.doodle.DoodleBrush
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColor
import com.shiwanju.app.xingtu.overlay.doodle.DoodleStroke
import com.shiwanju.app.xingtu.overlay.doodle.DoodleRenderer
import com.shiwanju.app.xingtu.overlay.doodle.DoodleJitter
import com.shiwanju.app.xingtu.overlay.doodle.DoodleSmooth
import kotlin.random.Random

/**
 * Xingtu 4.0 adapter for the original photo OverlaySession.
 * Keeps the original OverlayItem objects as the single source of truth for preview and export.
 */
class XingtuOverlaySession(initial: List<OverlayItem> = emptyList(), private val minimumItemCount: Int = 0) {
    var frameParams by mutableStateOf(FrameParams())
    var backdropParams by mutableStateOf(BackdropParams())
    var items by mutableStateOf(initial)
        private set
    private data class DecorationHistoryState(
        val items: List<OverlayItem>,
        val selectedId: String?,
        val doodleStrokes: List<DoodleStroke>,
        val mosaicStrokes: List<MosaicStroke>,
        val frameParams: FrameParams,
        val backdropParams: BackdropParams,
    )
    private val decorationUndoStack = ArrayList<DecorationHistoryState>()
    private val decorationRedoStack = ArrayList<DecorationHistoryState>()
    private var activeItemGestureStart: DecorationHistoryState? = null
    var historyRevision by mutableIntStateOf(0)
        private set
    val canUndoItems: Boolean get() { historyRevision; return decorationUndoStack.isNotEmpty() }
    val canRedoItems: Boolean get() { historyRevision; return decorationRedoStack.isNotEmpty() }
    private fun historyState() = DecorationHistoryState(
        items = items.toList(),
        selectedId = selectedId,
        doodleStrokes = doodleStrokes.toList(),
        mosaicStrokes = mosaicStrokes.map { it.copy() },
        frameParams = frameParams,
        backdropParams = backdropParams,
    )
    // Confirmed decorations remain editable until the user exports the image.
    private var committedCheckpoint = DecorationHistoryState(
        items = initial.toList(), selectedId = initial.lastOrNull()?.id,
        doodleStrokes = emptyList(), mosaicStrokes = emptyList(),
        frameParams = FrameParams(), backdropParams = BackdropParams(),
    )
    private var committedUndoStack = emptyList<DecorationHistoryState>()
    private var committedRedoStack = emptyList<DecorationHistoryState>()
    fun commitCheckpoint() {
        if (activeItemGestureStart != null) finishItemGesture()
        committedCheckpoint = historyState()
        committedUndoStack = decorationUndoStack.toList()
        committedRedoStack = decorationRedoStack.toList()
    }
    fun rollbackToCheckpoint() {
        activeItemGestureStart = null
        restoreDecorationState(committedCheckpoint)
        decorationUndoStack.clear()
        decorationUndoStack.addAll(committedUndoStack)
        decorationRedoStack.clear()
        decorationRedoStack.addAll(committedRedoStack)
        historyRevision++
    }
    private fun recordItemChange() {
        if (activeItemGestureStart != null) return
        decorationUndoStack.add(historyState())
        if (decorationUndoStack.size > 100) decorationUndoStack.removeAt(0)
        decorationRedoStack.clear()
        historyRevision++
    }
    fun beginItemGesture() {
        if (activeItemGestureStart == null) activeItemGestureStart = historyState()
    }
    fun finishItemGesture() {
        val before = activeItemGestureStart ?: return
        activeItemGestureStart = null
        if (before != historyState()) {
            decorationUndoStack.add(before)
            if (decorationUndoStack.size > 100) decorationUndoStack.removeAt(0)
            decorationRedoStack.clear()
            historyRevision++
        }
    }
    fun cancelItemGesture() {
        val before = activeItemGestureStart ?: return
        activeItemGestureStart = null
        restoreDecorationState(before)
    }
    private fun restoreDecorationState(state: DecorationHistoryState) {
        activeItemGestureStart = null
        items = state.items
        selectedId = state.selectedId?.takeIf { id -> items.any { it.id == id } }
        frameParams = state.frameParams
        backdropParams = state.backdropParams
        doodleStrokes = state.doodleStrokes
        redoDoodleStrokes = emptyList()
        activeDoodle = null
        mosaicStrokes.clear()
        mosaicStrokes.addAll(state.mosaicStrokes.map { it.copy() })
        redoMosaicStrokes.clear()
        activeMosaic = null
        rebuildMosaic()
        historyRevision++
    }
    fun undoItems() {
        if (activeItemGestureStart != null) finishItemGesture()
        if (decorationUndoStack.isEmpty()) return
        decorationRedoStack.add(historyState())
        restoreDecorationState(decorationUndoStack.removeAt(decorationUndoStack.lastIndex))
    }
    fun redoItems() {
        if (activeItemGestureStart != null) finishItemGesture()
        if (decorationRedoStack.isEmpty()) return
        decorationUndoStack.add(historyState())
        restoreDecorationState(decorationRedoStack.removeAt(decorationRedoStack.lastIndex))
    }
    /** 图层剪贴板属于编辑会话，关闭/重开面板后仍然保留。 */
    var copiedLayer by mutableStateOf<OverlayItem?>(null)
        private set

    fun copySelectedLayer(): Boolean {
        val current = selectedId?.let { id -> items.firstOrNull { it.id == id } } ?: return false
        if (current.locked) return false
        copiedLayer = current
        return true
    }

    fun pasteCopiedLayer(): String? = copiedLayer?.let(::pasteLayer)

    var selectedId by mutableStateOf<String?>(initial.lastOrNull()?.id)
    var graphicKindSelection by mutableStateOf(GraphicKind.entries.first())
    var doodleMode by mutableStateOf(false)
    var mosaicMode by mutableStateOf(false)
    var mosaicStyle by mutableStateOf(MosaicStyle.PIXEL)
    var mosaicStrength by mutableStateOf(0.45f)
    var mosaicBrushSize by mutableStateOf(0.035f)
    var mosaicErasing by mutableStateOf(false)
    var mosaicRevision by mutableIntStateOf(0)
    private val mosaicStrokes = ArrayList<MosaicStroke>()
    private val redoMosaicStrokes = ArrayList<MosaicStroke>()
    val canUndoMosaic: Boolean get() = mosaicStrokes.isNotEmpty()
    val canRedoMosaic: Boolean get() = redoMosaicStrokes.isNotEmpty()
    private var mosaicMaskSet: MosaicMaskSet? = null
    private var activeMosaic: MosaicStroke? = null
    private var mosaicWidth = 1
    private var mosaicHeight = 1
    var doodleBrush by mutableStateOf(DoodleBrush.PEN)
    private var markerCounter = 0
    var doodleColor by mutableStateOf(DoodleColor.white)
    var doodleWidth by mutableStateOf(0.018f)
    var doodleOpacity by mutableStateOf(1f)
    var doodleSmooth by mutableStateOf(true)
    var doodleJitter by mutableStateOf(DoodleJitter())
    var redoDoodleStrokes by mutableStateOf<List<DoodleStroke>>(emptyList())
        private set
    private var doodleImageWidth = 1
    private var doodleImageHeight = 1
    var doodleStrokes by mutableStateOf<List<DoodleStroke>>(emptyList())
        private set
    var activeDoodle by mutableStateOf<DoodleStroke?>(null)
        private set
    val selected: OverlayItem? get() = selectedId?.let { id -> items.firstOrNull { it.id == id } }
    var textEditRequestId by mutableStateOf<String?>(null)
        private set
    var decorationReopenItemId by mutableStateOf<String?>(null)
        private set
    var decorationReopenRequest by mutableIntStateOf(0)
        private set

    fun requestDecorationEdit(id: String) {
        if (items.none { it.id == id }) return
        selectedId = id
        decorationReopenItemId = id
        decorationReopenRequest++
    }
    fun consumeDecorationReopenRequest() { decorationReopenItemId = null }

    fun consumeTextEditRequest() { textEditRequestId = null }
    fun editText(id: String) {
        if (items.any { it.id == id && !it.isSticker && !it.isImage && it.graphic == null }) textEditRequestId = id
    }
    fun finishTextEditing(id: String, value: String) {
        val text = value.trim()
        if (text.isEmpty()) remove(id) else update(id) { it.copy(text = text) }
    }

    fun replace(items: List<OverlayItem>, selectId: String? = null) {
        recordItemChange()
        this.items = items
        selectedId = selectId?.takeIf { id -> items.any { it.id == id } }
    }

    private fun place(item: OverlayItem): OverlayItem {
        val n = (items.size % 5).toFloat()
        return item.copy(cx = 0.5f + n * 0.03f, cy = 0.5f + n * 0.03f)
    }

    private fun append(item: OverlayItem): String {
        recordItemChange()
        items = items + item
        selectedId = item.id
        return item.id
    }

    fun addText(text: String = "一句两句拾万句"): String {
        val base = OverlayItem(text = text)
        val previous = items.lastOrNull { !it.isSticker && !it.isGraphic }
        val item = previous?.copy(
            id = base.id, text = text, cx = base.cx, cy = base.cy,
            scale = 1f, rotation = 0f, size = base.size, wrap = 0f,
        ) ?: base
        // 创建文字后立即进入编辑状态，让输入法同步弹出；再次点击文字仍可重新编辑。
        val id = append(place(item))
        textEditRequestId = id
        return id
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
        graphicKindSelection = kind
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
        val current = items.firstOrNull { it.id == id } ?: return
        if (current.locked) return
        val changed = change(current)
        // Geometry/visibility edits keep the rasterized appearance. Content or style edits
        // invalidate it so text, shape and sticker controls remain editable and take effect.
        val beforeAppearance = current.copy(
            cx = 0f, cy = 0f, scale = 1f, rotation = 0f, visible = true, bitmapOverride = null,
            opacity = 1f, strokeOn = false, shadowOn = false,
            strokeColor = OverlayColor.black, strokeWidth = 0.5f,
            shadowColor = OverlayColor.black, shadowBlur = 0.35f, shadowAngle = 60f,
            shadowDistance = 0.25f, shadowOpacity = 0.65f,
        )
        val afterAppearance = changed.copy(
            cx = 0f, cy = 0f, scale = 1f, rotation = 0f, visible = true, bitmapOverride = null,
            opacity = 1f, strokeOn = false, shadowOn = false,
            strokeColor = OverlayColor.black, strokeWidth = 0.5f,
            shadowColor = OverlayColor.black, shadowBlur = 0.35f, shadowAngle = 60f,
            shadowDistance = 0.25f, shadowOpacity = 0.65f,
        )
        val nextItem = if (current.bitmapOverride != null && beforeAppearance != afterAppearance) {
            changed.copy(bitmapOverride = null)
        } else changed
        val next = items.map { if (it.id == id) nextItem else it }
        if (next != items) {
            if (activeItemGestureStart == null) recordItemChange()
            items = next
        }
    }

    /** 将裁剪/调色后的透明图像回写到指定装饰层，不改变其位置、旋转、缩放和层级。 */
    fun updateLayerBitmap(id: String, bitmap: Bitmap) {
        if (items.none { it.id == id }) return
        update(id) { it.copy(bitmapOverride = OverlayImage(bitmap)) }
    }

    fun change(change: (OverlayItem) -> OverlayItem) { changeSelected(change) }

    fun changeSelected(change: (OverlayItem) -> OverlayItem) {
        selectedId?.let { update(it, change) }
    }

    fun remove(id: String) {
        val target = items.firstOrNull { it.id == id } ?: return
        if (target.locked || items.size <= minimumItemCount) return
        recordItemChange()
        items = items.filterNot { it.id == id }
        if (selectedId == id) selectedId = null
    }

    /** Lock state and visibility are layer-management controls, so they remain usable on locked layers. */
    fun toggleLayerLock(id: String) {
        val current = items.firstOrNull { it.id == id } ?: return
        recordItemChange()
        items = items.map { if (it.id == id) it.copy(locked = !current.locked) else it }
    }

    fun toggleLayerVisibility(id: String) {
        val current = items.firstOrNull { it.id == id } ?: return
        recordItemChange()
        items = items.map { if (it.id == id) it.copy(visible = !current.visible) else it }
    }

    val canRemoveLayer: Boolean get() = items.size > minimumItemCount

    fun duplicate(id: String): String? {
        val source = items.firstOrNull { it.id == id } ?: return null
        if (source.locked) return null
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            cx = source.cx + 0.05f,
            cy = source.cy + 0.05f,
        )
        return append(copy)
    }

    /** Paste a previously copied layer even if its original layer was deleted. */
    fun pasteLayer(source: OverlayItem): String {
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            cx = (source.cx + 0.05f).coerceIn(0.05f, 0.95f),
            cy = (source.cy + 0.05f).coerceIn(0.05f, 0.95f),
        )
        return append(copy)
    }

    fun move(id: String, direction: Int): Boolean {
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return false
        val to = (from + direction.coerceIn(-1, 1)).coerceIn(0, items.lastIndex)
        if (from == to) return false
        recordItemChange()
        val reordered = items.toMutableList()
        val item = reordered.removeAt(from)
        reordered.add(to, item)
        items = reordered
        selectedId = id
        return true
    }

    fun clearSelection() { selectedId = null }

    /** Restore only edits made since the last confirmed decoration state. */
    fun discardChanges() = rollbackToCheckpoint()

    fun beginMosaic(x: Float, y: Float) {
        beginItemGesture()
        redoMosaicStrokes.clear()
        val stroke = MosaicStroke(mutableListOf(PointF(x, y)), mosaicBrushSize, mosaicErasing, mosaicStyle, mosaicStrength)
        activeMosaic = stroke
        mosaicStrokes += stroke
        mosaicMaskSet?.add(stroke.points, stroke)
        mosaicRevision++
    }
    fun extendMosaic(x: Float, y: Float) {
        val stroke = activeMosaic ?: return
        val previous = stroke.points.lastOrNull() ?: return
        val next = PointF(x, y)
        stroke.points += next
        mosaicMaskSet?.add(listOf(previous, next), stroke)
        mosaicRevision++
    }
    fun finishMosaic() {
        activeMosaic = null
        finishItemGesture()
        mosaicRevision++
    }
    fun cancelMosaic() {
        cancelItemGesture()
        activeMosaic = null
        rebuildMosaic()
    }
    fun undoMosaic() {
        if (activeMosaic != null) { cancelMosaic(); return }
        undoItems()
    }
    fun redoMosaic() {
        if (activeMosaic != null) return
        redoItems()
    }
    fun clearMosaic() {
        if (mosaicStrokes.isNotEmpty()) recordItemChange()
        if (mosaicStrokes.isNotEmpty()) redoMosaicStrokes.clear()
        mosaicStrokes.clear()
        activeMosaic = null
        rebuildMosaic()
    }
    private fun rebuildMosaic() {
        mosaicMaskSet?.rebuild(mosaicStrokes)
        mosaicRevision++
    }
    private fun ensureMosaic(base: Bitmap) {
        if (mosaicWidth != base.width || mosaicHeight != base.height || mosaicMaskSet == null) {
            mosaicWidth = base.width
            mosaicHeight = base.height
            val scale = minOf(1f, 2048f / maxOf(base.width, base.height).toFloat())
            mosaicMaskSet = MosaicMaskSet((base.width * scale).toInt().coerceAtLeast(1), (base.height * scale).toInt().coerceAtLeast(1))
            mosaicMaskSet?.rebuild(mosaicStrokes)
        }
    }
    private fun renderMosaic(base: Bitmap): Bitmap {
        ensureMosaic(base)
        return mosaicMaskSet?.let { MosaicParams.composite(base, it.snapshot(), it.lock) } ?: base
    }

    fun beginDoodle(x: Float, y: Float) {
        beginItemGesture()
        activeDoodle = DoodleStroke(
            doodleBrush, listOf(PointF(x, y)), doodleWidth, doodleColor, doodleOpacity,
            seed = Random.nextLong().let { if (it == 0L) 1L else it },
            number = if (doodleBrush == DoodleBrush.NUMBER) ++markerCounter else 0,
            jitter = if (doodleBrush.category == com.shiwanju.app.xingtu.overlay.doodle.DoodleCategory.PATTERN) doodleJitter else null,
        )
    }

    fun extendDoodle(x: Float, y: Float) {
        val current = activeDoodle ?: return
        activeDoodle = current.copy(points = current.points + PointF(x, y))
    }

    fun finishDoodle() {
        activeDoodle?.let { stroke ->
            val finished = if (doodleSmooth && !stroke.brush.isShape && stroke.brush != DoodleBrush.ERASER) {
                stroke.copy(points = DoodleSmooth.process(stroke.points, doodleImageWidth, doodleImageHeight))
            } else stroke
            doodleStrokes = doodleStrokes + finished
            redoDoodleStrokes = emptyList()
        }
        activeDoodle = null
        finishItemGesture()
    }

    fun cancelDoodle() {
        activeDoodle = null
        cancelItemGesture()
    }
    fun undoDoodle() {
        if (activeDoodle != null) { activeDoodle = null; return }
        undoItems()
    }
    fun redoDoodle() {
        if (activeDoodle != null) return
        redoItems()
    }
    fun clearDoodle() {
        if (doodleStrokes.isNotEmpty()) recordItemChange()
        doodleStrokes = emptyList()
        redoDoodleStrokes = emptyList()
        activeDoodle = null
    }

    private fun renderDoodle(base: Bitmap): Bitmap {
        val strokes = doodleStrokes + listOfNotNull(activeDoodle)
        if (strokes.isEmpty()) return base
        val regular = strokes.filter { it.brush != DoodleBrush.SPOT }
        val spots = strokes.filter { it.brush == DoodleBrush.SPOT }
        val layer = if (regular.isEmpty()) null else DoodleRenderer.layer(regular, base.width, base.height)
        return DoodleRenderer.compose(base, layer?.let { listOf(it to 1f) } ?: emptyList(), spots)
    }

    /** Preview and export use the same text/sticker/shape and doodle model. */
    fun imageWithEffects(base: Bitmap): Bitmap {
        val withBackdrop = backdropParams.apply(base)
        return frameParams.apply(withBackdrop)
    }

    fun preview(base: Bitmap): Bitmap {
        doodleImageWidth = base.width.coerceAtLeast(1)
        doodleImageHeight = base.height.coerceAtLeast(1)
        return renderDoodle(renderMosaic(imageWithEffects(base)))
    }
    fun composite(base: Bitmap): Bitmap {
        doodleImageWidth = base.width.coerceAtLeast(1)
        doodleImageHeight = base.height.coerceAtLeast(1)
        // Match preview exactly: process the photo/effect layers first, then draw
        // decorations on top. Decorations must not be reprocessed by doodle/mosaic.
        val processedBase = renderDoodle(renderMosaic(imageWithEffects(base)))
        return OverlayRenderer.composite(items.filter { it.visible }, processedBase)
    }

    /** 在编辑单个装饰层时，使用该层的实时位图替换其显示内容，但保留底图和其余所有可见图层。 */
    fun compositeWithLayerPreview(base: Bitmap, layerId: String, layerBitmap: Bitmap): Bitmap {
        doodleImageWidth = base.width.coerceAtLeast(1)
        doodleImageHeight = base.height.coerceAtLeast(1)
        val processedBase = renderDoodle(renderMosaic(imageWithEffects(base)))
        val previewItems = items.asSequence()
            .filter { it.visible }
            .map { item ->
                if (item.id == layerId) item.copy(bitmapOverride = OverlayImage(layerBitmap))
                else item
            }
            .toList()
        return OverlayRenderer.composite(previewItems, processedBase)
    }
}
