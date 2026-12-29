package com.shiwanju.app.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class RecordLibraryEntry(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val preview: String = "",
    val payload: String = "",
    val updatedAt: Long = 0L,
    val group: String = ""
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
                group = item.optString("group")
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
                .put("group", item.group))
        }
        prefs(context).edit().putString(recordsKey(kind), array.toString()).apply()
    }

    fun delete(context: Context, kind: String, id: String) {
        val array = JSONArray()
        load(context, kind).filterNot { it.id == id }.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title)
                .put("subtitle", item.subtitle).put("preview", item.preview)
                .put("payload", item.payload).put("updatedAt", item.updatedAt)
                .put("group", item.group))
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
    var selectedGroup by remember(kind) { mutableStateOf("全部") }
    var groups by remember(kind) { mutableStateOf(RecordLibraryStore.groups(context, kind)) }
    var groupTarget by remember { mutableStateOf<RecordLibraryEntry?>(null) }
    var showAddGroup by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val groupedEntries = entries.map { entry ->
        entry.copy(group = RecordLibraryStore.groupFor(context, kind, entry.id) ?: entry.group)
    }
    val visible = groupedEntries.filter { entry ->
            val queryMatch = query.isBlank() || listOf(entry.title, entry.subtitle, entry.preview)
                .any { it.contains(query, ignoreCase = true) }
            val groupMatch = selectedGroup == "全部" || entry.group == selectedGroup ||
                (selectedGroup == "未分组" && entry.group.isBlank())
            queryMatch && groupMatch
        }

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "返回", tint = colors.onSurfaceVariant)
            }
            Text(title, color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        RecordLibrarySearchBar(
            query = query, onQueryChange = { query = it }, placeholder = placeholder,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                (listOf("全部", "未分组") + groups).distinct().take(5).forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        label = { Text(group, fontSize = 12.sp) }
                    )
                }
            }
            IconButton(onClick = { showAddGroup = true }) {
                Icon(Icons.Outlined.Folder, contentDescription = "新建分组", tint = colors.onSurfaceVariant)
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 5.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "${kind}-add") {
                RecordLibraryAddCard(title = addTitle, onClick = onAdd)
            }
            if (visible.isEmpty()) {
                item(key = "${kind}-empty", span = { GridItemSpan(maxLineSpan) }) {
                    RecordLibraryEmptyState(
                        imageVector = emptyIcon,
                        title = if (entries.isEmpty()) emptyTitle else "没有找到相关记录",
                        subtitle = if (entries.isEmpty()) emptySubtitle else "试试其他关键词或分组",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp)
                    )
                }
            } else {
                items(visible, key = { it.id }) { entry ->
                    RecordLibraryEntryCard(
                        entry = entry,
                        onClick = { onOpen(entry) },
                        onLongClick = { groupTarget = entry }
                    )
                }
            }
        }
    }

    if (showAddGroup) {
        AlertDialog(
            onDismissRequest = { showAddGroup = false; newGroupName = "" },
            title = { Text("新建分组") },
            text = {
                OutlinedTextField(value = newGroupName, onValueChange = { newGroupName = it },
                    singleLine = true, label = { Text("分组名称") })
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newGroupName.trim()
                    if (name.isNotEmpty()) {
                        RecordLibraryStore.addGroup(context, kind, name)
                        groups = RecordLibraryStore.groups(context, kind)
                    }
                    showAddGroup = false
                    newGroupName = ""
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showAddGroup = false }) { Text("取消") } }
        )
    }
    groupTarget?.let { entry ->
        var targetGroup by remember(entry.id) { mutableStateOf(entry.group) }
        AlertDialog(
            onDismissRequest = { groupTarget = null },
            title = { Text("移动到分组") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("未分组") + groups).forEach { group ->
                        Row(Modifier.fillMaxWidth().clickable { targetGroup = if (group == "未分组") "" else group }
                            .padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = targetGroup == if (group == "未分组") "" else group,
                                onClick = { targetGroup = if (group == "未分组") "" else group })
                            Text(group, color = colors.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    RecordLibraryStore.moveToGroup(context, kind, entry.id, targetGroup)
                    groupTarget = null
                }) { Text("完成") }
            },
            dismissButton = { TextButton(onClick = { groupTarget = null }) { Text("取消") } }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecordLibraryEntryCard(
    entry: RecordLibraryEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(RECORD_LIBRARY_COVER_ASPECT_RATIO)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Column(Modifier.fillMaxSize().padding(9.dp), verticalArrangement = Arrangement.Center) {
                Text(entry.preview.ifBlank { entry.title }, color = colors.onSurfaceVariant,
                    fontSize = 10.sp, lineHeight = 14.sp, maxLines = 7, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(entry.title, Modifier.fillMaxWidth().padding(top = 6.dp),
            color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
        if (entry.group.isNotBlank()) Text(entry.group, color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
fun TextRecordHomeScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<RecordLibraryEntry?>(null) }
    val entries = RecordLibraryStore.load(context, "text")
    RecordLibraryHome("文案记录", "text", "搜索文案名称或内容", "新建文案", "暂无文案记录",
        "在文案页创建并退出后，记录会显示在这里", Icons.Outlined.Description, entries, onBack, onAdd,
        onOpen = { selected = it })
    selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(entry.title) },
            text = {
                val scroll = androidx.compose.foundation.rememberScrollState()
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(scroll)) {
                    Text(entry.payload, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 21.sp)
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("关闭") } }
        )
    }
}
@Composable
fun ArticleRecordHomeScreen(vm: AppViewModel, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (RecordLibraryEntry) -> Unit) {
    val context = LocalContext.current
    val entries = RecordLibraryStore.load(context, "article")
    RecordLibraryHome("文章记录", "article", "搜索文章标题或正文", "新建文章", "暂无文章记录",
        "创建并保存的文章会显示在这里", Icons.Outlined.Article, entries, onBack, onAdd, onOpen)
}

@Composable
fun ImageRecordHomeScreen(tool: String, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (RecordLibraryEntry) -> Unit) {
    val context = LocalContext.current
    val entries = RecordLibraryStore.load(context, "image")
    RecordLibraryHome("作图记录", "image", "搜索图片名称或编辑内容", "添加图片", "暂无作图记录",
        "选择图片后开始编辑，退出时记录会保留", Icons.Outlined.Image, entries, onBack, onAdd, onOpen)
}
