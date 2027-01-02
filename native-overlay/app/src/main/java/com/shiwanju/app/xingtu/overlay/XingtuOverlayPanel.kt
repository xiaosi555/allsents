package com.shiwanju.app.xingtu.overlay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.shiwanju.app.xingtu.overlay.ui.IconTile
import com.shiwanju.app.xingtu.overlay.ui.XingtuV4CategoryActionDock
import com.shiwanju.app.xingtu.overlay.ui.Chip
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.BitmapImage
import com.shiwanju.app.xingtu.overlay.FontCategory
import com.shiwanju.app.xingtu.overlay.FontStore
import com.shiwanju.app.xingtu.overlay.doodle.DoodleBrush
import com.shiwanju.app.xingtu.overlay.doodle.DoodleColor

@Composable
fun XingtuOverlayPanel(
    session: XingtuOverlaySession,
    sourceBitmap: Bitmap? = null,
    tab: String,
    onTab: (String) -> Unit,
    onFinish: () -> Unit,
    onClose: () -> Unit,
    onAddLayer: () -> Unit = {},
    maxHeight: androidx.compose.ui.unit.Dp = 420.dp,
    contentMaxHeight: androidx.compose.ui.unit.Dp = 300.dp,
    autoCreateText: Boolean = true,
    allowAddText: Boolean = false,
) {
    val tabs = listOf("文字", "贴纸", "形状", "涂鸦", "标记", "马赛克", "边框", "背景", "样式", "图层")
    Column(
        Modifier.fillMaxWidth().heightIn(max = maxHeight),
    ) {
        LaunchedEffect(tab) {
            session.doodleMode = tab == "涂鸦" || tab == "标记"
            session.mosaicMode = tab == "马赛克"
            // 各分类独立回到自己的第一项，避免继承上一个工具的笔刷。
            when (tab) {
                "形状" -> session.graphicKindSelection = GraphicKind.entries.first()
                "涂鸦" -> {
                    session.doodleBrush = DoodleBrush.entries.first { it.category == com.shiwanju.app.xingtu.overlay.doodle.DoodleCategory.PEN }
                    session.doodleBrush.defaultColor?.let { session.doodleColor = it }
                    session.doodleOpacity = session.doodleBrush.defaultOpacity
                }
                "标记" -> {
                    session.doodleBrush = DoodleBrush.shapes.first()
                    session.doodleBrush.defaultColor?.let { session.doodleColor = it }
                    session.doodleOpacity = session.doodleBrush.defaultOpacity
                }
            }
            // 与 photo 的 onOpenedFromMenu 一致：进入文字工具即创建默认文字图层。
            // 已有文字时只选中现有图层，不重复创建。
            if (autoCreateText && tab == "文字") {
                val existingText = session.items.lastOrNull { !it.isSticker && !it.isImage && it.graphic == null }
                if (existingText == null) {
                    session.addText("一句两句拾万句")
                } else if (session.selected?.let { !it.isSticker && !it.isImage && it.graphic == null } != true) {
                    session.selectedId = existingText.id
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(animationSpec = tween(160)) togetherWith ExitTransition.None },
                label = "xingtu-decoration-tab-content"
            ) { targetTab ->
                when (targetTab) {
                    "文字" -> TextPanel(session, allowAddText)
                    "贴纸" -> XingtuStickerPanel(session)
                    "形状" -> GraphicPanel(session)
                    "涂鸦" -> XingtuDoodlePanel(session)
                    "标记" -> XingtuDoodlePanel(session, markerOnly = true)
                    "马赛克" -> XingtuMosaicPanel(session)
                    "边框" -> XingtuFramePanel(session)
                    "背景" -> XingtuBackdropPanel(session)
                    "图层" -> OverlayLayerPanel(session, sourceBitmap, onAddLayer)
                    else -> OverlayStyleControls(session)
                }
            }
        }
        XingtuV4CategoryActionDock(
            tabs = tabs,
            selectedTab = tab,
            onTab = onTab,
            onClose = onClose,
            onConfirm = onFinish,
            accent = Theme.accent,
            muted = Theme.dim
        )
    }
}

@Composable
private fun OverlayLayerPanel(
    session: XingtuOverlaySession,
    sourceBitmap: Bitmap?,
    onAdd: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 图层快捷操作：保持 photo 的图层面板操作位置和顺序。
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Chip("上移", false) { session.selectedId?.let { session.move(it, 1) } }
            Chip("下移", false) { session.selectedId?.let { session.move(it, -1) } }
            Chip("复制", false) { session.copySelectedLayer() }
            Chip("粘贴", false) { session.pasteCopiedLayer() }
            session.selectedId?.let { id ->
                val selected = session.items.firstOrNull { it.id == id }
                if (selected != null) {
                    if (!selected.locked) Chip("编辑", false) { session.requestDecorationEdit(id) }
                    Chip(if (selected.visible) "隐藏" else "显示", false) {
                        session.toggleLayerVisibility(id)
                    }
                    Chip(if (selected.locked) "解锁" else "锁定", selected.locked) {
                        session.toggleLayerLock(id)
                    }
                    if (session.canRemoveLayer) Chip("删除", false) { session.remove(id) }
                }
            }
        }

        // 与 photo 一样使用横向图层缩略条：添加、各装饰层、最底部照片。
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                Modifier.clickable(onClick = onAdd),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(Theme.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = Color.Black, fontSize = 28.sp, fontWeight = FontWeight.Light)
                }
                Text("添加", color = Theme.text, fontSize = 11.sp)
            }

            session.items.asReversed().forEachIndexed { index, item ->
                key(item.id) {
                    val label = when {
                        item.isGraphic -> item.graphic?.kind?.title ?: "形状"
                        item.isImage -> "图片贴纸"
                        item.isSticker -> item.text.ifBlank { "贴纸" }
                        else -> item.text.replace("\n", " ").ifBlank { "文字" }.take(5)
                    }
                    val thumb = remember(item) {
                        runCatching { OverlayRenderer.thumbnail(item.copy(scale = 1f, rotation = 0f), 48f) }.getOrNull()
                    }
                    Column(
                        // 单击只选中图层，便于随后切换到裁剪/调色；需要继续修改文字、
                        // 贴纸或形状属性时，使用上方“编辑”操作重新打开对应面板。
                        Modifier.clickable { session.selectedId = item.id },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                                .background(Theme.chip)
                                .border(
                                    if (session.selectedId == item.id) 2.dp else 1.dp,
                                    if (session.selectedId == item.id) Theme.accent else Theme.dim.copy(alpha = .25f),
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null) BitmapImage(thumb, Modifier.fillMaxSize().padding(3.dp))
                            if (!item.visible || item.locked) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .58f)), contentAlignment = Alignment.Center) {
                                    Text(
                                        when {
                                            !item.visible && item.locked -> "隐藏 · 锁定"
                                            !item.visible -> "隐藏"
                                            else -> "锁定"
                                        },
                                        color = Color.White,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                        Text(
                            label,
                            color = if (session.selectedId == item.id) Theme.accent else Theme.text,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(
                Modifier.clickable { session.selectedId = null },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                        .background(Theme.chip)
                        .border(
                            if (session.selectedId == null) 2.dp else 1.dp,
                            if (session.selectedId == null) Theme.accent else Theme.dim.copy(alpha = .25f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (sourceBitmap != null) {
                        BitmapImage(sourceBitmap, Modifier.fillMaxSize().padding(2.dp))
                    } else {
                        Text("底图", color = Theme.text, fontSize = 12.sp)
                    }
                }
                Text(
                    "照片",
                    color = if (session.selectedId == null) Theme.accent else Theme.text,
                    fontSize = 11.sp
                )
            }
        }

        if (session.items.isEmpty()) {
            Text(
                "暂无装饰图层。点击“添加”可进入贴纸工具，也可以先添加文字或形状。",
                color = Theme.dim,
                fontSize = 12.sp
            )
        } else if (session.selectedId == null) {
            Text("已选中底图：裁剪和调色将作用于整张照片。", color = Theme.dim, fontSize = 12.sp)
        } else {
            Text("已选中装饰图层：点击“编辑”可修改内容；锁定只限制对象编辑，不影响显示和锁定管理。", color = Theme.dim, fontSize = 12.sp)
        }
        if (!session.canRemoveLayer && session.items.isNotEmpty()) {
            Text("组至少保留两个成员；如需减少成员，请先添加替代成员或解组。", color = Theme.dim, fontSize = 11.sp)
        }
    }
}

@Composable
private fun OverlayTextControls(session: XingtuOverlaySession) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { FontStore.init(context) }
    var draft by remember(session.selectedId) { mutableStateOf(session.selected?.takeIf { !it.isSticker && !it.isGraphic }?.text ?: "") }
    var category by remember { mutableStateOf(FontCategory.COMMON) }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri -> FontStore.importFonts(context, listOf(uri))?.let { choice -> session.change { it.copy(fontID = choice.id) } } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextField(
            value = draft,
            onValueChange = { value ->
                draft = value
                session.selected?.takeIf { !it.isSticker && !it.isGraphic }?.let { selected ->
                    session.update(selected.id) { it.copy(text = value) }
                }
            },
            placeholder = { Text("输入装饰文字", color = Color.Gray) },
            singleLine = false,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Theme.chip, unfocusedContainerColor = Theme.chip,
                focusedTextColor = Theme.text, unfocusedTextColor = Theme.text,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("添加文字", false) { session.addText(draft.ifBlank { "输入文字" }); draft = "" }
            Chip("加粗", session.selected?.bold == true) { session.change { it.copy(bold = !it.bold) } }
            Chip("斜体", session.selected?.italic == true) { session.change { it.copy(italic = !it.italic) } }
            Chip("竖排", session.selected?.vertical == true) { session.change { it.copy(vertical = !it.vertical) } }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontCategory.entries.forEach { item -> Chip(item.title, category == item) { category = item } }
            Chip("导入字体", false) { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream")) }
        }
        // Font choices use a wrapping vertical grid so the user browses by scrolling
        // the panel vertically, rather than swiping a long horizontal chip strip.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FontStore.fonts(category).forEach { choice ->
                val ready = FontStore.isReady(choice)
                val selected = session.selected?.fontID == choice.id
                Column(
                    modifier = Modifier.width(78.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable {
                            if (ready) session.change { it.copy(fontID = choice.id) }
                            else FontStore.download(choice) { ok -> if (ok) session.change { it.copy(fontID = choice.id) } }
                        }
                        .padding(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (ready) {
                        OverlayThumb(
                            key = "font-preview-${choice.id}",
                            width = 72.dp,
                            height = 42.dp,
                            selected = selected,
                            fontSize = 25f,
                        ) {
                            OverlayItem(text = "拾万句 Aa", fontID = choice.id, color = OverlayColor.white)
                        }
                    } else {
                        Box(
                            Modifier.width(72.dp).height(42.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                .background(Theme.chip),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("下载预览", color = Theme.dim, fontSize = 10.sp)
                        }
                    }
                    Text(
                        if (ready) choice.title else "${choice.title} ↓",
                        color = if (selected) Theme.accent else Theme.text,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        // Preset styles follow the same vertical browsing pattern as the font list.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OverlayPreset.all.forEach { preset ->
                Column(
                    modifier = Modifier.width(78.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable { session.change { current -> preset.applied(current) } }
                        .padding(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OverlayThumb(
                        key = "text-preset-preview-${preset.id}",
                        width = 72.dp,
                        height = 42.dp,
                        fontSize = 25f,
                    ) {
                        preset.applied(OverlayItem(text = "拾万句"))
                    }
                    Text(preset.title, color = Theme.text, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("左对齐", session.selected?.align == OverlayAlign.LEFT) { session.change { it.copy(align = OverlayAlign.LEFT) } }
            Chip("居中", session.selected?.align == OverlayAlign.CENTER) { session.change { it.copy(align = OverlayAlign.CENTER) } }
            Chip("右对齐", session.selected?.align == OverlayAlign.RIGHT) { session.change { it.copy(align = OverlayAlign.RIGHT) } }
        }
        OverlayColorRow(session.selected?.color ?: OverlayColor.white, historySession = session) { color ->
            if (color != null) session.change { it.copy(color = color) }
        }
        MiniSlider("字号", session.selected?.size ?: 0.07f, 0.02f..0.2f, historySession = session) { v -> session.change { it.copy(size = v) } }
        MiniSlider("字距", session.selected?.letterSpacing ?: 0f, -0.2f..2f, historySession = session) { v -> session.change { it.copy(letterSpacing = v) } }
        MiniSlider("行距", session.selected?.lineSpacing ?: 0f, -0.3f..2f, historySession = session) { v -> session.change { it.copy(lineSpacing = v) } }
        MiniSlider("文本框", session.selected?.wrap ?: 0f, 0f..30f, historySession = session) { v -> session.change { it.copy(wrap = v) } }
    }
}

@Composable
private fun OverlayStickerControls(session: XingtuOverlaySession) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let { session.addImageSticker(it, dieCut = true) }
    }
    val stickers = listOf("✨", "❤️", "🌸", "⭐", "🎀", "☁️", "🌈", "📍", "🏷️", "☀️", "🌙", "💎", "👑", "⚡")
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            stickers.forEach { sticker ->
                TextButton(onClick = { session.addSticker(sticker) }) { Text(sticker, fontSize = 26.sp) }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StickerArt.all.forEach { piece ->
                val image = remember(piece.id) { StickerArt.image(piece, 144) }
                Column(
                    Modifier.clip(CircleShape).background(Theme.chip).clickable {
                        image?.let { session.addImageSticker(it, dieCut = true) }
                    }.padding(7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (image != null) BitmapImage(image, Modifier.size(42.dp))
                    Text(piece.title, color = Theme.text, fontSize = 10.sp)
                }
            }
            TextButton(onClick = { picker.launch(arrayOf("image/*")) }) { Text("相册导入", color = Theme.accent, fontSize = 12.sp) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("复制", false) { session.selectedId?.let { session.duplicate(it) } }
            Chip("删除", false) { session.selectedId?.let { session.remove(it) } }
        }
    }
}

@Composable
private fun OverlayStyleControls(session: XingtuOverlaySession) {
    val selected = session.selected
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (selected == null) {
            Text("先在画布中选中一个装饰对象", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier)
        } else {
            OverlayColorRow(selected.color, historySession = session) { color -> if (color != null) session.change { it.copy(color = color) } }
            OverlayColorRow(if (selected.strokeOn) selected.strokeColor else null, allowsNone = true, historySession = session) { color ->
                session.change { if (color == null) it.copy(strokeOn = false) else it.copy(strokeOn = true, strokeColor = color) }
            }
            MiniSlider("描边", selected.strokeWidth, 0f..1f, editableValue = true, historySession = session) { v -> session.change { it.copy(strokeOn = true, strokeWidth = v) } }
            MiniSlider("透明度", selected.opacity, 0.05f..1f, historySession = session) { v -> session.change { it.copy(opacity = v) } }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("阴影", selected.shadowOn) { session.change { it.copy(shadowOn = !it.shadowOn) } }
                Chip("底色", selected.boxOn) { session.change { it.copy(boxOn = !it.boxOn) } }
                Chip("发光", selected.glowOn) { session.change { it.copy(glowOn = !it.glowOn) } }
                Chip("复制", false) { session.selectedId?.let { session.duplicate(it) } }
                Chip("删除", false) { session.selectedId?.let { session.remove(it) } }
            }
        }
    }
}
