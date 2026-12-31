package com.shiwanju.app.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private val userSuppliedPinnedStateIcon: ImageVector = ImageVector.Builder(
    name = "UserSuppliedPinnedState",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 1024f,
    viewportHeight = 1024f
).apply {
    addPath(
        pathData = PathParser().parsePathString(
            "M565.37088 212.224l341.0432 304.46592c17.99168 20.93056 21.93408 49.50016 10.45504 74.57792-11.4688 25.088-35.76832 40.6016-63.32416 40.6016H728.4736v212.48C728.4736 903.8336 679.9872 952.32 620.48256 952.32h-215.9616c-59.4944 0-107.9808-48.47616-107.9808-107.9808V631.87968H171.45856c-27.55584 0-51.85536-15.53408-63.32416-40.61184-11.4688-25.088-7.53664-53.6576 10.45504-74.57792l341.0432-304.46592a69.70368 69.70368 0 0 1 52.86912-24.29952c20.35712 0 39.59808 8.88832 52.86912 24.29952zM368.52736 559.88224v284.4672a36.096 36.096 0 0 0 35.9936 35.98336h215.9616a36.096 36.096 0 0 0 35.9936-35.9936V559.88224h192.12288L512.50176 261.15072 176.40448 559.88224H368.5376zM896.84992 143.6672H128.1536A35.95264 35.95264 0 0 1 92.16 107.6736 35.95264 35.95264 0 0 1 128.1536 71.68h768.69632a35.95264 35.95264 0 0 1 35.9936 35.9936 35.95264 35.95264 0 0 1-35.9936 35.9936z"
        ).toNodes(),
        fill = SolidColor(Color.Black)
    )
}.build()

data class RecordLibraryEntry(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val preview: String = "",
    val payload: String = "",
    val updatedAt: Long = 0L,
    val group: String = "",
    val pinned: Boolean = false,
    val coverPath: String = "",
    val createdAt: Long = updatedAt
)

internal object RecordLibraryStore {
    private fun prefs(context: Context) = context.getSharedPreferences("record_library_v1", Context.MODE_PRIVATE)
    private fun recordsKey(kind: String) = "${kind}_records"
    private fun groupsKey(kind: String) = "${kind}_groups"
    private fun groupMapKey(kind: String) = "${kind}_group_map"

    fun load(context: Context, kind: String): List<RecordLibraryEntry> = runCatching {
        val array = JSONArray(prefs(context).getString(recordsKey(kind), "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) null else RecordLibraryEntry(
                id = id, title = item.optString("title", "未命名记录"),
                subtitle = item.optString("subtitle"), preview = item.optString("preview"),
                payload = item.optString("payload"), updatedAt = item.optLong("updatedAt"),
                group = item.optString("group"), pinned = item.optBoolean("pinned"),
                coverPath = item.optString("coverPath"),
                createdAt = item.optLong("createdAt", item.optLong("updatedAt"))
            )
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, kind: String, entry: RecordLibraryEntry) {
        val current = load(context, kind).toMutableList()
        val index = current.indexOfFirst { it.id == entry.id }
        val savedEntry = if (index >= 0) {
            entry.copy(createdAt = current[index].createdAt)
        } else {
            entry.copy(createdAt = entry.createdAt.takeIf { it > 0L } ?: entry.updatedAt)
        }
        if (index >= 0) current[index] = savedEntry else current.add(0, savedEntry)
        val array = JSONArray()
        current.sortedByDescending { it.updatedAt }.take(40).forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("subtitle", item.subtitle).put("preview", item.preview)
                .put("payload", item.payload).put("updatedAt", item.updatedAt)
                .put("group", item.group).put("pinned", item.pinned).put("coverPath", item.coverPath)
                .put("createdAt", item.createdAt))
        }
        prefs(context).edit().putString(recordsKey(kind), array.toString()).apply()
    }

    /** Rename only the selected record; never merge or overwrite another record. */
    fun rename(context: Context, kind: String, id: String, proposedTitle: String): Boolean {
        val title = proposedTitle.trim()
        if (title.isBlank()) return false
        val entries = load(context, kind)
        val entry = entries.firstOrNull { it.id == id } ?: return false
        if (entries.any { it.id != id && it.title.trim() == title }) return false
        if (entry.title != title) save(context, kind, entry.copy(title = title))
        return true
    }

    /** Page-specific delete confirmation text; shared dialog styling stays unchanged. */
    fun deleteTitle(kind: String, count: Int): String = when (kind) {
        "article" -> if (count == 1) "删除文章？" else "删除选中的文章？"
        "text" -> if (count == 1) "删除文案？" else "删除选中的文案？"
        "read" -> if (count == 1) "删除阅读记录？" else "删除选中的阅读记录？"
        else -> if (count == 1) "删除记录？" else "删除选中的记录？"
    }

    fun delete(context: Context, kind: String, id: String) {
        val array = JSONArray()
        load(context, kind).filterNot { it.id == id }.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("subtitle", item.subtitle).put("preview", item.preview)
                .put("payload", item.payload).put("updatedAt", item.updatedAt)
                .put("group", item.group).put("pinned", item.pinned).put("coverPath", item.coverPath)
                .put("createdAt", item.createdAt))
        }
        prefs(context).edit().putString(recordsKey(kind), array.toString()).apply()
    }

    fun groupFor(context: Context, kind: String, id: String): String? = runCatching {
        val map = JSONObject(prefs(context).getString(groupMapKey(kind), "{}") ?: "{}")
        if (map.has(id)) map.optString(id) else null
    }.getOrNull()

    fun groups(context: Context, kind: String): List<String> = runCatching {
        val array = JSONArray(prefs(context).getString(groupsKey(kind), "[]") ?: "[]")
        (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())

    fun addGroup(context: Context, kind: String, name: String) {
        val current = groups(context, kind)
        if (name.isBlank() || name in current) return
        val array = JSONArray()
        (current + name.trim()).forEach { array.put(it) }
        prefs(context).edit().putString(groupsKey(kind), array.toString()).apply()
    }

    fun moveToGroup(context: Context, kind: String, id: String, group: String) {
        val map = runCatching { JSONObject(prefs(context).getString(groupMapKey(kind), "{}") ?: "{}") }.getOrDefault(JSONObject())
        map.put(id, group)
        prefs(context).edit().putString(groupMapKey(kind), map.toString()).apply()
        load(context, kind).firstOrNull { it.id == id }?.let {
            save(context, kind, it.copy(group = group, updatedAt = System.currentTimeMillis()))
        }
    }

    fun beginTextRecord(context: Context, currentLines: List<String>, recordId: String? = null) {
        val baseline = if (recordId.isNullOrBlank()) "" else currentLines.joinToString("\n").trim()
        val editor = prefs(context).edit().putString("active_text_record_before", baseline)
        if (recordId.isNullOrBlank()) editor.remove("active_text_record_id")
        else editor.putString("active_text_record_id", recordId)
        editor.apply()
    }

    fun openTextRecord(context: Context, id: String): List<String>? {
        val entry = load(context, "text").firstOrNull { it.id == id } ?: return null
        prefs(context).edit()
            .putString("active_text_record_id", entry.id)
            .putString("active_text_record_before", entry.payload.trim())
            .apply()
        return entry.payload.split("\n")
    }

    private fun generatedCover(context: Context, id: String, kind: String, source: android.graphics.Bitmap): String {
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val cropHeight = minOf(height, (width / .69f).toInt().coerceAtLeast(1))
        val cropWidth = minOf(width, (cropHeight * .69f).toInt().coerceAtLeast(1))
        val left = (width - cropWidth) / 2
        val top = if (kind == "image") (height - cropHeight) / 2 else 0
        val dir = File(context.filesDir, "record_covers").apply { mkdirs() }
        val file = File(dir, id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".png")
        val thumb = android.graphics.Bitmap.createBitmap(source, left, top, cropWidth, cropHeight)
        try { file.outputStream().use { check(thumb.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) } }
        finally { if (thumb !== source) thumb.recycle() }
        return file.absolutePath
    }

    private fun existingCover(context: Context, kind: String, id: String): String =
        load(context, kind).firstOrNull { it.id == id }?.coverPath.orEmpty()

    fun captureTextRecord(context: Context, lines: List<String>) =
        captureTextRecord(context, lines.joinToString("\n"))

    fun captureTextRecord(context: Context, bodyText: String) {
        val body = bodyText.replace("\r\n", "\n").replace('\r', '\n').trim()
        val store = prefs(context)
        val activeId = store.getString("active_text_record_id", "").orEmpty()
        val baseline = store.getString("active_text_record_before", "").orEmpty().trim()
        if (body.isNotBlank() && body != baseline) {
            val records = load(context, "text")
            val active = records.firstOrNull { it.id == activeId }
            val title = body.lineSequence().firstOrNull()?.trim()?.take(32).orEmpty().ifBlank { "未命名文案" }
            // Prefer the active ID; only fall back to a trimmed-name match when this is a new editor session.
            // Historical duplicates are deliberately retained and never deleted or merged automatically.
            val existing = active ?: records.firstOrNull { it.title.trim() == title.trim() }
            if (existing?.payload != body) {
                val now = System.currentTimeMillis()
                val saved = (existing ?: RecordLibraryEntry(
                    id = activeId.ifBlank { "text-$now" }, title = title
                )).copy(
                    title = existing?.title ?: title,
                    preview = body.take(6000),
                    payload = body,
                    updatedAt = now
                )
                save(context, "text", saved)
            }
        }
        // Empty new drafts never create records. Existing records are not erased by an empty editor exit.
        store.edit().remove("active_text_record_id").remove("active_text_record_before").apply()
    }

    fun beginCanvasRecord(context: Context) {
        captureCanvasRecord(context, "article")
        val id = "article-" + System.currentTimeMillis()
        context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE)
            .edit().putString("active_record_id", id).putString("document_state", "")
            .remove("active_record_source_name").apply()
    }

    fun openCanvasRecord(context: Context, entry: RecordLibraryEntry) {
        context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE)
            .edit().putString("active_record_id", entry.id).putString("document_state", entry.payload).apply()
    }

    fun captureCanvasRecord(context: Context, kind: String) {
        val canvas = context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE)
        val payload = canvas.getString("document_state", "").orEmpty()
        if (payload.isBlank() || payload == "{}") return
        val plain = runCatching {
            val state = JSONObject(payload)
            val html = state.optString("html")
            android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
                .replace(Regex("\\s+"), " ").trim()
        }.getOrDefault("")
        val title = plain.take(32).ifBlank { "未命名文章" }
        val now = System.currentTimeMillis()
        val id = canvas.getString("active_record_id", "").orEmpty().ifBlank { "article-$now" }
        val existing = load(context, kind).firstOrNull { it.id == id }
        val saved = (existing ?: RecordLibraryEntry(id = id, title = title)).copy(
            title = existing?.title ?: title,
            subtitle = existing?.subtitle?.ifBlank { "文章编辑记录" } ?: "文章编辑记录",
            preview = plain.take(6000).ifBlank { title },
            payload = payload,
            updatedAt = now,
            coverPath = existing?.coverPath.orEmpty()
        )
        save(context, kind, saved)
        canvas.edit().putString("active_record_id", id).apply()
    }

    fun captureImageRecord(context: Context, imageName: String, tool: String, editedBitmap: android.graphics.Bitmap? = null) {
        if (imageName.isBlank()) return
        val file = File(File(context.filesDir, "xingtu_v4_media"), imageName)
        if (!file.isFile) return
        val now = System.currentTimeMillis()
        val id = "image-" + imageName
        val cover = runCatching {
            val source = editedBitmap ?: BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching ""
            try { generatedCover(context, id, "image", source) } finally { if (editedBitmap == null) source.recycle() }
        }.getOrDefault("")
        val originalTitle = context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE)
            .getString("active_record_source_name", "").orEmpty().trim()
            .ifBlank { imageName.substringBeforeLast('.', imageName) }
        saveOrUpdateByName(context, "image", RecordLibraryEntry(
            id = id, title = originalTitle,
            subtitle = tool.takeIf { it in setOf("crop", "color", "decoration") } ?: "crop", preview = imageName,
            payload = imageName, updatedAt = now, coverPath = cover
        ), id)
    }
}

@Composable
private fun RecordLibraryTheme(content: @Composable () -> Unit) {
    val systemDark = MaterialTheme.colorScheme.background.luminance() < .5f
    val palette = if (systemDark) {
        ReadestThemePalette(Color(0xFF191919), Color(0xFFCFCFCF), Color(0xFFA6A6A6))
    } else {
        readestThemePalette("weread-grass", false)
    }
    val colors = MaterialTheme.colorScheme.copy(
        primary = palette.foreground,
        onPrimary = palette.background,
        error = palette.foreground,
        onError = palette.background,
        secondary = palette.foreground,
        onSecondary = palette.background,
        background = palette.background,
        onBackground = palette.foreground,
        surface = if (systemDark) Color(0xFF242424) else palette.background,
        onSurface = if (systemDark) Color(0xFFF2F2F2) else palette.foreground,
        surfaceVariant = palette.foreground.copy(alpha = if (systemDark) 0.10f else 0.055f),
        onSurfaceVariant = palette.foreground.copy(alpha = if (systemDark) 0.80f else 0.72f),
        outlineVariant = if (systemDark) Color(0xFF333333) else palette.foreground.copy(alpha = 0.16f),
        primaryContainer = palette.foreground.copy(alpha = 0.10f),
        onPrimaryContainer = palette.foreground,
        secondaryContainer = palette.foreground.copy(alpha = 0.10f),
        onSecondaryContainer = palette.foreground
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
internal fun RecordLibraryHome(
    title: String, kind: String, placeholder: String, addTitle: String,
    emptyTitle: String, emptySubtitle: String, emptyIcon: ImageVector,
    entries: List<RecordLibraryEntry>, onBack: () -> Unit, onAdd: () -> Unit,
    onOpen: (RecordLibraryEntry) -> Unit, modifier: Modifier = Modifier,
    initialTargetId: String? = null
) {
    val context = LocalContext.current
    val loaded = entries.map { entry ->
        entry.copy(group = RecordLibraryStore.groupFor(context, kind, entry.id) ?: entry.group)
    }
    var current by remember(kind, loaded) { mutableStateOf(loaded) }
    var showOfficial by remember(kind) { mutableStateOf(false) }
    val books = current.map { entry ->
        ReadestBook(
            uri = entry.id,
            title = entry.title,
            format = entry.subtitle,
            addedAt = entry.createdAt,
            lastOpenedAt = entry.updatedAt,
            author = entry.subtitle,
            coverPath = entry.coverPath,
            group = entry.group,
            pinned = entry.pinned
        )
    }
    androidx.activity.compose.BackHandler { if (showOfficial) showOfficial = false else onBack() }
    if (showOfficial) {
        OfficialAccountPage(onBack = { showOfficial = false })
    } else {
        ReadestLibraryScreen(
            books = books,
            onImport = onAdd,
            onOpen = { book -> current.firstOrNull { it.id == book.uri }?.let(onOpen) },
            onRemove = { book ->
                RecordLibraryStore.delete(context, kind, book.uri)
                current = current.filterNot { it.id == book.uri }
            },
            onUpdateBooks = { updated ->
                val byId = updated.associateBy { it.uri }
                current = current.map { entry ->
                    val book = byId[entry.id] ?: return@map entry
                    if (entry.group != book.group) {
                        RecordLibraryStore.moveToGroup(context, kind, entry.id, book.group)
                        if (book.group.isNotBlank()) RecordLibraryStore.addGroup(context, kind, book.group)
                    }
                    val title = book.title.trim()
                    val acceptedTitle = if (title.isNotBlank() && title != entry.title &&
                        RecordLibraryStore.rename(context, kind, entry.id, title)) title else entry.title
                    entry.copy(title = acceptedTitle, group = book.group, pinned = book.pinned, coverPath = book.coverPath).also {
                        RecordLibraryStore.save(context, kind, it)
                    }
                }
            },
            onOpenOfficial = { showOfficial = true },
            libraryTitle = title,
            searchHint = placeholder,
            addLabel = addTitle,
            emptyTitle = emptyTitle,
            emptySubtitle = emptySubtitle,
            emptyIcon = emptyIcon,
            recordKind = kind,
            recordEntries = current,
            additionalGroups = RecordLibraryStore.groups(context, kind),
            initialTargetUri = initialTargetId
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecordLibraryGroupFolderItem(
    groupName: String,
    entries: List<RecordLibraryEntry>,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(RECORD_LIBRARY_COVER_ASPECT_RATIO)
            .clip(RoundedCornerShape(2.dp))
            .background(colors.primary.copy(alpha = .14f).compositeOver(colors.background))
            .border(if (selected) 2.dp else .6.dp, colors.outlineVariant, RoundedCornerShape(2.dp))
            .padding(8.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(2) { col ->
                            val entry = entries.getOrNull(row * 2 + col)
                            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(1.dp))
                                .background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                                if (entry != null) {
                                    val bitmap = remember(entry.coverPath) {
                                        if (entry.coverPath.isBlank()) null else runCatching { BitmapFactory.decodeFile(entry.coverPath)?.asImageBitmap() }.getOrNull()
                                    }
                                    if (bitmap != null) androidx.compose.foundation.Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else Text(entry.title, color = colors.onSurfaceVariant, fontSize = 6.sp, maxLines = 3,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(3.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (selectionMode && selected) Surface(Modifier.align(Alignment.TopEnd).padding(2.dp).size(22.dp),
                shape = RoundedCornerShape(50), color = colors.surfaceVariant) {
                Icon(Icons.Outlined.Check, "已选择分组", tint = colors.onSurface, modifier = Modifier.padding(3.dp))
            }
        }
        Text(groupName, Modifier.fillMaxWidth().padding(top = 7.dp), fontSize = 13.sp,
            fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun RecordLibraryEntryCard(
    entry: RecordLibraryEntry,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val cover = remember(entry.coverPath) {
        if (entry.coverPath.isBlank()) null else runCatching { BitmapFactory.decodeFile(entry.coverPath)?.asImageBitmap() }.getOrNull()
    }
    Column(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(RECORD_LIBRARY_COVER_ASPECT_RATIO)
            .clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)
            .border(if (selected) 2.dp else .6.dp, colors.outlineVariant, RoundedCornerShape(2.dp))) {
            if (cover != null) androidx.compose.foundation.Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Column(Modifier.fillMaxSize().padding(9.dp), verticalArrangement = Arrangement.Center) {
                Text(entry.preview.ifBlank { entry.title }, color = colors.onSurfaceVariant,
                    fontSize = 10.sp, lineHeight = 14.sp, maxLines = 7, overflow = TextOverflow.Ellipsis)
            }
            if (entry.pinned && !selectionMode) Surface(Modifier.align(Alignment.TopEnd).padding(5.dp),
                color = colors.surfaceVariant, shape = RoundedCornerShape(5.dp)) {
                Icon(userSuppliedPinnedStateIcon, "已置顶", tint = colors.onSurfaceVariant, modifier = Modifier.padding(4.dp).size(12.dp))
            }
            if (selected) Surface(Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp),
                shape = RoundedCornerShape(50), color = colors.surfaceVariant) {
                Icon(Icons.Outlined.Check, "已选择", tint = colors.onSurface, modifier = Modifier.padding(3.dp))
            }
        }
        Text(entry.title, Modifier.fillMaxWidth().padding(top = 7.dp), color = colors.onSurface,
            fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        if (entry.subtitle.isNotBlank()) Text(entry.subtitle, Modifier.fillMaxWidth().padding(top = 2.dp),
            color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun RecordLibraryRenameDialog(
    entry: RecordLibraryEntry,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
    recordKind: String? = null
) {
    val focusRequester = remember(entry.id) { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(entry.id) { focusRequester.requestFocus() }
    var value by remember(entry.id) { mutableStateOf(entry.title) }
    var error by remember(entry.id) { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        title = { Text(when (recordKind) {
            "read" -> "重命名书籍"
            "article" -> "重命名文章"
            "text" -> "重命名文案"
            else -> when {
                entry.id.startsWith("text-") -> "重命名文案"
                entry.id.startsWith("article-") -> "重命名文章"
                else -> "重命名"
            }
        }, color = colors.onSurface) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it; error = null },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    singleLine = true,
                    isError = error != null,
                    label = { Text("名称") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedContainerColor = colors.surfaceVariant,
                        unfocusedContainerColor = colors.surfaceVariant,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant
                    )
                )
                error?.let { Text(it, color = colors.error, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val title = value.trim()
                when {
                    title.isEmpty() -> error = "请输入名称"
                    !onSave(title) -> error = if (entry.id.startsWith("text-")) "已存在同名文案" else "已存在同名记录"
                    else -> onDismiss()
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
internal fun TextRecordHomeScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (RecordLibraryEntry) -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<RecordLibraryEntry?>(null) }
    var renaming by remember { mutableStateOf<RecordLibraryEntry?>(null) }
    val entries = RecordLibraryStore.load(context, "text")
    RecordLibraryTheme {
        RecordLibraryHome("文案记录", "text", "搜索文案名称或内容", "新建文案", "暂无文案记录",
            "在文案页创建并退出后，记录会显示在这里", Icons.Outlined.Description, entries, onBack, onAdd,
            onOpen = { onOpen(it) })
        renaming?.let { entry ->
            RecordLibraryRenameDialog(entry, onDismiss = { renaming = null }, onSave = { title ->
                RecordLibraryStore.rename(context, "text", entry.id, title).also { saved ->
                    if (saved) selected = RecordLibraryStore.load(context, "text").firstOrNull { it.id == entry.id }
                }
            })
        }
    }
}
@Composable
internal fun ArticleRecordHomeScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (RecordLibraryEntry) -> Unit) {
    val context = LocalContext.current
    val entries = RecordLibraryStore.load(context, "article")
    RecordLibraryTheme {
        RecordLibraryHome("文章记录", "article", "搜索文章标题或正文", "新建文章", "暂无文章记录",
            "创建并保存的文章会显示在这里", Icons.Outlined.Article, entries, onBack, onAdd, onOpen)
    }
}

@Composable
internal fun ImageRecordHomeScreen(
    tool: String,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (RecordLibraryEntry) -> Unit,
    initialRecordId: String? = null
) {
    val context = LocalContext.current
    val entries = RecordLibraryStore.load(context, "image")
    RecordLibraryTheme {
        RecordLibraryHome("作图记录", "image", "搜索图片名称或编辑内容", "添加图片", "暂无作图记录",
            "选择图片后开始编辑，退出时记录会保留", Icons.Outlined.ImageIcon, entries, onBack, onAdd, onOpen,
            initialTargetId = initialRecordId)
    }
}
