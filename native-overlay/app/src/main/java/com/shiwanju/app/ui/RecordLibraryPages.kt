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
import androidx.compose.material.icons.outlined.PushPin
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

data class RecordLibraryEntry(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val preview: String = "",
    val payload: String = "",
    val updatedAt: Long = 0L,
    val group: String = "",
    val pinned: Boolean = false,
    val coverPath: String = ""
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
                coverPath = item.optString("coverPath")
            )
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, kind: String, entry: RecordLibraryEntry) {
        val current = load(context, kind).toMutableList()
        val index = current.indexOfFirst { it.id == entry.id }
        if (index >= 0) current[index] = entry else current.add(0, entry)
        val array = JSONArray()
        current.sortedByDescending { it.updatedAt }.take(40).forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("subtitle", item.subtitle).put("preview", item.preview)
                .put("payload", item.payload).put("updatedAt", item.updatedAt)
                .put("group", item.group).put("pinned", item.pinned).put("coverPath", item.coverPath))
        }
        prefs(context).edit().putString(recordsKey(kind), array.toString()).apply()
    }

    fun delete(context: Context, kind: String, id: String) {
        val array = JSONArray()
        load(context, kind).filterNot { it.id == id }.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("subtitle", item.subtitle).put("preview", item.preview)
                .put("payload", item.payload).put("updatedAt", item.updatedAt)
                .put("group", item.group).put("pinned", item.pinned).put("coverPath", item.coverPath))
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

    fun beginTextRecord(context: Context, currentLines: List<String>) {
        prefs(context).edit()
            .putString("active_text_record_id", "text-" + System.currentTimeMillis())
            .putString("active_text_record_before", currentLines.joinToString("\\n").hashCode().toString())
            .apply()
    }

    fun captureTextRecord(context: Context, lines: List<String>) {
        val body = lines.joinToString("\n").trim()
        val store = prefs(context)
        val before = store.getString("active_text_record_before", "").orEmpty()
        if (body.isBlank() || (before.isNotBlank() && before == body.hashCode().toString())) {
            store.edit().remove("active_text_record_id").remove("active_text_record_before").apply()
            return
        }
        val id = store.getString("active_text_record_id", "").orEmpty().ifBlank { "text-" + System.currentTimeMillis() }
        val now = System.currentTimeMillis()
        save(context, "text", RecordLibraryEntry(
            id = id, title = body.lineSequence().firstOrNull()?.take(32).orEmpty().ifBlank { "未命名文案" },
            subtitle = "文案页创建记录", preview = body.take(6000), payload = body, updatedAt = now
        ))
        store.edit().remove("active_text_record_id").remove("active_text_record_before").apply()
    }

    fun beginCanvasRecord(context: Context) {
        captureCanvasRecord(context, "article")
        val id = "article-" + System.currentTimeMillis()
        context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE)
            .edit().putString("active_record_id", id).putString("document_state", "").apply()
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
        save(context, kind, RecordLibraryEntry(
            id = id, title = title, subtitle = "文章编辑记录",
            preview = plain.take(6000).ifBlank { title }, payload = payload, updatedAt = now
        ))
        canvas.edit().putString("active_record_id", id).apply()
    }

    fun captureImageRecord(context: Context, imageName: String, tool: String) {
        if (imageName.isBlank()) return
        val file = File(File(context.filesDir, "xingtu_v4_media"), imageName)
        if (!file.isFile) return
        val now = System.currentTimeMillis()
        val id = "image-" + imageName
        save(context, "image", RecordLibraryEntry(
            id = id, title = imageName.substringBeforeLast('.', imageName),
            subtitle = tool.takeIf { it in setOf("crop", "color", "decoration") } ?: "crop", preview = imageName,
            payload = imageName, updatedAt = now
        ))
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun RecordLibraryHome(
    title: String,
    kind: String,
    placeholder: String,
    addTitle: String,
    emptyTitle: String,
    emptySubtitle: String,
    emptyIcon: ImageVector,
    entries: List<RecordLibraryEntry>,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (RecordLibraryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember(kind) { mutableStateOf("") }
    var activeGroup by remember(kind) { mutableStateOf<String?>(null) }
    var selectedIds by remember(kind) { mutableStateOf<Set<String>>(emptySet()) }
    var sortMode by remember(kind) { mutableStateOf("最近更新") }
    var sortMenu by remember { mutableStateOf(false) }
    var groups by remember(kind) { mutableStateOf(RecordLibraryStore.groups(context, kind)) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showAddGroup by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var pendingRemove by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val systemDark = colors.background.luminance() < .5f
    val searchSurface = if (systemDark) Color(0xFF242424) else colors.onBackground.copy(alpha = .055f).compositeOver(colors.background)
    val selectionMode = selectedIds.isNotEmpty()
    val groupedEntries = entries.map { entry ->
        entry.copy(group = RecordLibraryStore.groupFor(context, kind, entry.id) ?: entry.group)
    }
    val queryEntries = groupedEntries.filter { entry ->
        query.isBlank() || listOf(entry.title, entry.subtitle, entry.preview, entry.payload)
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    val filtered = queryEntries.filter { entry ->
        activeGroup == null || (activeGroup == "__ungrouped__" && entry.group.isBlank()) || entry.group == activeGroup
    }.let { list ->
        when (sortMode) {
            "名称 A–Z" -> list.sortedWith(compareByDescending<RecordLibraryEntry> { it.pinned }.thenBy { it.title.lowercase() })
            "最早更新" -> list.sortedWith(compareByDescending<RecordLibraryEntry> { it.pinned }.thenBy { it.updatedAt })
            else -> list.sortedWith(compareByDescending<RecordLibraryEntry> { it.pinned }.thenByDescending { it.updatedAt })
        }
    }
    val selectedEntries = groupedEntries.filter { it.id in selectedIds }
    val allSelected = filtered.isNotEmpty() && filtered.all { it.id in selectedIds }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: error("无法读取封面图片")
            val dir = File(context.filesDir, "record_library_covers").apply { mkdirs() }
            val file = File(dir, "${kind}_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
            entries.filter { it.id in selectedIds }.forEach { RecordLibraryStore.save(context, kind, it.copy(coverPath = file.absolutePath)) }
        }.onFailure { android.widget.Toast.makeText(context, it.message ?: "封面设置失败", android.widget.Toast.LENGTH_LONG).show() }
    }

    androidx.activity.compose.BackHandler(enabled = selectionMode || activeGroup != null || sortMenu || showGroupDialog || showAddGroup || pendingRemove) {
        when {
            sortMenu -> sortMenu = false
            showGroupDialog -> showGroupDialog = false
            showAddGroup -> showAddGroup = false
            pendingRemove -> pendingRemove = false
            selectionMode -> selectedIds = emptySet()
            activeGroup != null -> activeGroup = null
        }
    }

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        RecordLibrarySearchBar(
            query = query, onQueryChange = { query = it }, placeholder = placeholder,
            containerColor = searchSurface,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp),
            trailingContent = {
                Box(Modifier.width(1.dp).fillMaxHeight(.58f).background(colors.outlineVariant))
                Text("拾万句", modifier = Modifier.padding(horizontal = 17.dp),
                    color = colors.onSurfaceVariant, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        )
        if (selectionMode) {
            Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedIds = emptySet() }) { Icon(Icons.Outlined.Close, "退出选择", tint = colors.onSurfaceVariant) }
                Text("已选择 ${selectedIds.size} 项", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                TextButton(onClick = { selectedIds = if (allSelected) selectedIds - filtered.map { it.id }.toSet() else selectedIds + filtered.map { it.id }.toSet() }) {
                    Text(if (allSelected) "取消全选" else "全选")
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().height(54.dp).padding(start = 18.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (activeGroup == "__ungrouped__") "未分组" else activeGroup ?: "全部", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface, letterSpacing = (-.4).sp)
                TextButton(onClick = onAdd, modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                    Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(addTitle, fontSize = 13.sp)
                }
                TextButton(onClick = { if (filtered.isNotEmpty()) selectedIds = filtered.map { it.id }.toSet() },
                    modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                    Icon(Icons.Outlined.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("选择", fontSize = 13.sp)
                }
                Box {
                    IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.Sort, "排序", tint = colors.onSurfaceVariant.copy(alpha = .78f), modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false },
                        shape = RoundedCornerShape(18.dp), containerColor = colors.surface, tonalElevation = 0.dp) {
                        listOf("最近更新", "最早更新", "名称 A–Z").forEach { option ->
                            DropdownMenuItem(text = { Text(option) },
                                leadingIcon = { if (sortMode == option) Icon(Icons.Outlined.Check, null, tint = colors.onSurface) },
                                onClick = { sortMode = option; sortMenu = false })
                        }
                    }
                }
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 7.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item(key = "${kind}-add") { RecordLibraryAddCard(title = addTitle, onClick = onAdd) }
            if (activeGroup == null) {
                queryEntries.map { it.group }.filter { it.isNotBlank() }.distinct().sorted().forEach { groupName ->
                    val folderEntries = queryEntries.filter { it.group == groupName }
                    item(key = "${kind}-folder-$groupName") {
                        RecordLibraryGroupFolderItem(
                            groupName = groupName,
                            entries = folderEntries,
                            selected = folderEntries.isNotEmpty() && folderEntries.all { it.id in selectedIds },
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    val ids = folderEntries.map { it.id }.toSet()
                                    selectedIds = if (folderEntries.all { it.id in selectedIds }) selectedIds - ids else selectedIds + ids
                                } else activeGroup = groupName
                            },
                            onLongClick = { selectedIds = selectedIds + folderEntries.map { it.id } }
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "${kind}-empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    RecordLibraryEmptyState(
                        emptyIcon,
                        if (entries.isEmpty()) emptyTitle else "没有找到相关记录",
                        if (entries.isEmpty()) emptySubtitle else "试试其他关键词或分组",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp)
                    )
                }
            } else {
                val displayEntries = if (activeGroup == null) filtered.filter { it.group.isBlank() } else filtered
                items(displayEntries, key = { it.id }) { entry ->
                    RecordLibraryEntryCard(entry, selected = entry.id in selectedIds, selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
                            else onOpen(entry)
                        },
                        onLongClick = { selectedIds = selectedIds + entry.id })
                }
            }
        }
        if (selectionMode) {
            Surface(color = colors.surface, shadowElevation = 8.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(enabled = selectedEntries.isNotEmpty(), onClick = { coverPicker.launch("image/*") }) {
                        Icon(Icons.Outlined.Image, null); Spacer(Modifier.width(4.dp)); Text("封面")
                    }
                    TextButton(enabled = selectedEntries.isNotEmpty(), onClick = {
                        val pin = selectedEntries.any { !it.pinned }
                        selectedEntries.forEach { RecordLibraryStore.save(context, kind, it.copy(pinned = pin, updatedAt = System.currentTimeMillis())) }
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Outlined.PushPin, null); Spacer(Modifier.width(4.dp))
                        Text(if (selectedEntries.isNotEmpty() && selectedEntries.all { it.pinned }) "取消置顶" else "置顶")
                    }
                    TextButton(enabled = selectedEntries.isNotEmpty(), onClick = { showGroupDialog = true }) {
                        Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(4.dp)); Text("分组")
                    }
                    TextButton(enabled = selectedEntries.isNotEmpty(), onClick = { pendingRemove = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                        Icon(Icons.Outlined.DeleteOutline, null); Spacer(Modifier.width(4.dp)); Text("移除")
                    }
                }
            }
        }
    }

    if (showAddGroup) AlertDialog(onDismissRequest = { showAddGroup = false; newGroupName = "" },
        containerColor = colors.surface, titleContentColor = colors.onSurface, textContentColor = colors.onSurface,
        tonalElevation = 0.dp, shape = RoundedCornerShape(18.dp), title = { Text("新建分组") },
        text = { OutlinedTextField(value = newGroupName, onValueChange = { newGroupName = it }, singleLine = true,
            label = { Text("分组名称") }, colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface,
                focusedBorderColor = colors.outlineVariant, unfocusedBorderColor = colors.outlineVariant,
                cursorColor = colors.onSurface)) },
        confirmButton = { TextButton(onClick = {
            val name = newGroupName.trim()
            if (name.isNotEmpty()) { RecordLibraryStore.addGroup(context, kind, name); groups = RecordLibraryStore.groups(context, kind) }
            showAddGroup = false; newGroupName = ""
        }, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)) { Text("创建") } },
        dismissButton = { TextButton(onClick = { showAddGroup = false; newGroupName = "" },
            colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) { Text("取消") } })

    if (showGroupDialog) AlertDialog(onDismissRequest = { showGroupDialog = false },
        containerColor = colors.surface, titleContentColor = colors.onSurface, textContentColor = colors.onSurface,
        tonalElevation = 0.dp, shape = RoundedCornerShape(18.dp), title = { Text("移动到分组") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (listOf("未分组") + groups).forEach { group ->
                TextButton(onClick = {
                    selectedEntries.forEach { RecordLibraryStore.save(context, kind, it.copy(group = if (group == "未分组") "" else group)) }
                    selectedIds = emptySet(); showGroupDialog = false
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(group, Modifier.weight(1f), color = colors.onSurface)
                    if (selectedEntries.all { it.group == if (group == "未分组") "" else group }) Icon(Icons.Outlined.Check, null, tint = colors.onSurfaceVariant)
                }
            }
            OutlinedTextField(value = newGroupName, onValueChange = { newGroupName = it }, singleLine = true,
                placeholder = { Text("新建分组名称") }, colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface,
                    focusedBorderColor = colors.outlineVariant, unfocusedBorderColor = colors.outlineVariant,
                    cursorColor = colors.onSurface))
        } },
        confirmButton = { TextButton(onClick = {
            val name = newGroupName.trim()
            if (name.isNotEmpty()) {
                RecordLibraryStore.addGroup(context, kind, name)
                selectedEntries.forEach { RecordLibraryStore.save(context, kind, it.copy(group = name)) }
                groups = RecordLibraryStore.groups(context, kind)
            }
            selectedIds = emptySet(); showGroupDialog = false; newGroupName = ""
        }, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)) { Text("新建并移动") } },
        dismissButton = { TextButton(onClick = { showGroupDialog = false; newGroupName = "" },
            colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) { Text("取消") } })

    if (pendingRemove) AlertDialog(onDismissRequest = { pendingRemove = false },
        containerColor = colors.surface, titleContentColor = colors.onSurface, textContentColor = colors.onSurface,
        tonalElevation = 0.dp, shape = RoundedCornerShape(18.dp),
        title = { Text(if (selectedEntries.size == 1) "移除这条记录？" else "批量移除记录？") },
        text = { Text("只从记录列表移除，不会删除原始文案、文章或图片文件。") },
        confirmButton = { TextButton(onClick = {
            selectedIds.forEach { RecordLibraryStore.delete(context, kind, it) }
            selectedIds = emptySet(); pendingRemove = false
        }, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface) ) { Text("确认移除") } },
        dismissButton = { TextButton(onClick = { pendingRemove = false },
            colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) { Text("取消") } })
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
private fun RecordLibraryEntryCard(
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
                Icon(Icons.Outlined.PushPin, "已置顶", tint = colors.onSurfaceVariant, modifier = Modifier.padding(4.dp).size(12.dp))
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
internal fun TextRecordHomeScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<RecordLibraryEntry?>(null) }
    val entries = RecordLibraryStore.load(context, "text")
    RecordLibraryTheme {
        RecordLibraryHome("文案记录", "text", "搜索文案名称或内容", "新建文案", "暂无文案记录",
            "在文案页创建并退出后，记录会显示在这里", Icons.Outlined.Description, entries, onBack, onAdd,
            onOpen = { selected = it })
        selected?.let { entry ->
            val colors = MaterialTheme.colorScheme
            AlertDialog(
                onDismissRequest = { selected = null },
                containerColor = colors.surface,
                titleContentColor = colors.onSurface,
                textContentColor = colors.onSurface,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(18.dp),
                title = { Text(entry.title) },
                text = {
                    val scroll = androidx.compose.foundation.rememberScrollState()
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(scroll)) {
                        Text(entry.payload, color = colors.onSurface, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { selected = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)
                    ) { Text("关闭") }
                }
            )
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
internal fun ImageRecordHomeScreen(tool: String, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (RecordLibraryEntry) -> Unit) {
    val context = LocalContext.current
    val entries = RecordLibraryStore.load(context, "image")
    RecordLibraryTheme {
        RecordLibraryHome("作图记录", "image", "搜索图片名称或编辑内容", "添加图片", "暂无作图记录",
            "选择图片后开始编辑，退出时记录会保留", Icons.Outlined.Image, entries, onBack, onAdd, onOpen)
    }
}
