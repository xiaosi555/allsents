from pathlib import Path
import re

p = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
if not p.is_file():
    raise FileNotFoundError(f"Expected build source missing: {p}")
s = p.read_text()
start = s.index("private fun BackupPage(vm: AppViewModel) = Page {")
body_start = s.index("{", start)
end = s.index("\n}", body_start)
old = s[body_start+1:end]

def declaration(name):
    m = re.search(r"val\s+" + name + r"\s*=\s*rememberLauncherForActivityResult", old)
    if not m:
        raise RuntimeError("Missing existing launcher: " + name)
    pos = old.index("{", m.start())
    depth = 0
    for i in range(pos, len(old)):
        if old[i] == "{": depth += 1
        elif old[i] == "}":
            depth -= 1
            if depth == 0: return old[m.start():i+1]
    raise RuntimeError("Unclosed launcher: " + name)

export = declaration("export")
export = export.replace("vm.exportJson()", "vm.exportJson(selectedCategories.toSet())")
export = export.replace("ctx.contentResolver.openOutputStream(uri)?.use", "(ctx.contentResolver.openOutputStream(uri) ?: error(\"无法打开备份文件\")).use")
importer = declaration("import")
arrow = importer.index("->")
callback_body = importer[arrow+2:-1]
importer = ("val restoreData: (android.net.Uri?) -> Unit = { uri ->" + callback_body + "}\n" + importer[:arrow+2] + " if (uri != null) pendingRestore = uri }")
export = export.replace('vm.toast(if (ok) "备份已导出" else "导出失败")', 'if (ok) { prefs.edit().putString("last", SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(Date())).apply(); lastBackup = prefs.getString("last", null) }; vm.toast(if (ok) "备份已保存" else "备份失败，请重试")')
export = export.replace('    }', '    } else vm.toast("已取消备份")', 1)
new = """
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (vm.appearanceMode.lowercase()) {
        "dark", "night", "dark_mode" -> true
        "light", "day", "light_mode" -> false
        else -> systemDark
    }
    val bg = AppColors.MyBg
    val card = if (dark) androidx.compose.ui.graphics.Color(0xFF1F1F1F) else androidx.compose.ui.graphics.Color(0xFFF5F5F5)
    val primary = AppColors.MyText
    val muted = AppColors.MyDim
    val line = primary.copy(alpha = .07f)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = ctx.getSharedPreferences("backup_ui", 0)
    var lastBackup by remember { androidx.compose.runtime.mutableStateOf(prefs.getString("last", null)) }
    var pendingRestore by remember { androidx.compose.runtime.mutableStateOf<android.net.Uri?>(null) }
    val selectedCategories = remember { androidx.compose.runtime.mutableStateListOf("profile", "copy", "layout", "settings") }
""" + export + "\n" + importer + """
    @androidx.compose.runtime.Composable
    fun backupIcon(up: Boolean) {
        androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width*.18f,size.height*.58f); lineTo(size.width*.18f,size.height*.83f)
                lineTo(size.width*.82f,size.height*.83f); lineTo(size.width*.82f,size.height*.58f)
                moveTo(size.width*.5f,size.height*.18f); lineTo(size.width*.5f,size.height*.67f)
                if(up){ moveTo(size.width*.32f,size.height*.36f); lineTo(size.width*.5f,size.height*.18f); lineTo(size.width*.68f,size.height*.36f) }
                else { moveTo(size.width*.32f,size.height*.49f); lineTo(size.width*.5f,size.height*.67f); lineTo(size.width*.68f,size.height*.49f) }
            }
            drawPath(path,primary,style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.5.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round,join=androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
    @androidx.compose.runtime.Composable
    fun action(title:String, subtitle:String, up:Boolean, click:()->Unit) {
        Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick=click),verticalAlignment=Alignment.CenterVertically) {
            backupIcon(up)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title,color=primary,fontSize=15.sp)
                Spacer(Modifier.height(3.dp))
                Text(subtitle,color=muted,fontSize=12.sp)
            }
            androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width*.35f,size.height*.22f)
                    lineTo(size.width*.65f,size.height*.5f)
                    lineTo(size.width*.35f,size.height*.78f)
                }
                drawPath(path,muted,style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.5.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round,join=androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
    }
    // Page already owns the vertical scroll container. Nested vertical scrolling here crashes with unbounded height.\n    Column(Modifier.fillMaxWidth().background(bg).padding(horizontal=4.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("数据备份与恢复",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            action("创建备份","将当前数据保存到本地文件",true) { if (selectedCategories.isEmpty()) vm.toast("请至少选择一项备份内容") else export.launch("拾万句_备份_${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}.json") }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            action("恢复备份","从设备选择备份文件",false) { import.launch(arrayOf("application/json","text/plain","*/*")) }
        }
        Spacer(Modifier.height(24.dp))
        Text("备份内容",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            listOf("profile" to "个人信息", "copy" to "文案与收藏", "layout" to "版式与文章", "settings" to "应用设置").forEachIndexed { index, item ->
                if(index>0) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(line))
                val checked = item.first in selectedCategories
                Row(Modifier.fillMaxWidth().height(48.dp).clickable { if (checked) selectedCategories.remove(item.first) else selectedCategories.add(item.first) },verticalAlignment=Alignment.CenterVertically) {
                    Text(item.second,color=primary,fontSize=15.sp,modifier=Modifier.weight(1f))
                    androidx.compose.material3.Checkbox(
                        checked=checked,
                        onCheckedChange={ value -> if(value && item.first !in selectedCategories) selectedCategories.add(item.first) else if(!value) selectedCategories.remove(item.first) },
                        colors=androidx.compose.material3.CheckboxDefaults.colors(checkedColor=primary, uncheckedColor=muted, checkmarkColor=bg)
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("最近备份",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(10.dp))
        if (lastBackup == null) Text("暂无备份记录",color=muted,fontSize=12.sp)
        else Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            Text(lastBackup!!, color=muted, fontSize=12.sp, modifier=Modifier.weight(1f))
            Text("本地备份", color=muted, fontSize=12.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
    if (pendingRestore != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("恢复备份", fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium) },
            text = { Text("恢复备份可能替换当前已有数据，建议先创建一份新的备份。", fontSize = 13.sp) },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingRestore = null }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = muted)) { Text("取消", fontSize = 14.sp) } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { val uri = pendingRestore; pendingRestore = null; restoreData(uri) }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = primary)) { Text("继续恢复", fontSize = 14.sp) } },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), containerColor = card, titleContentColor = primary, textContentColor = muted, tonalElevation = 0.dp
        )
    }
"""
s = s[:body_start+1] + "\n" + new + s[end:]
vm_path = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/AppViewModel.kt")
vm = vm_path.read_text()
old_backup_api = """    fun exportJson(): String = store.exportJson(data)

    fun importJson(json: String): Boolean {
        val d = store.parseBackup(json) ?: return false
        updateData { d }
        return true
    }"""
new_backup_api = """    fun exportJson(): String = store.exportJson(data)

    /** 按用户勾选的分类导出；分类元数据用于恢复时只覆盖对应部分。 */
    fun exportJson(selectedCategories: Set<String>): String {
        val includeProfile = "profile" in selectedCategories
        val includeCopy = "copy" in selectedCategories
        val includeLayout = "layout" in selectedCategories
        val includeSettings = "settings" in selectedCategories
        val selected = data.copy(
            accounts = if (includeProfile) data.accounts else emptyList(),
            history = if (includeCopy) data.history else emptyList(),
            emoji = if (includeCopy) data.emoji else emptyList(),
            layout = if (includeLayout) data.layout else emptyList(),
            styles = if (includeLayout) data.styles else emptyList(),
            styleCategories = if (includeLayout) data.styleCategories else emptyList(),
            articles = if (includeLayout) data.articles else emptyList(),
            articleRevisions = if (includeLayout) data.articleRevisions else emptyList(),
            mediaAssets = if (includeLayout) data.mediaAssets else emptyList(),
            files = data.files.copy(
                image = if (includeLayout) data.files.image else emptyList(),
                text = if (includeCopy) data.files.text else emptyList(),
                gif = if (includeLayout) data.files.gif else emptyList()
            )
        )
        val payload = JSONObject(store.exportJson(selected))
        payload.put("_backupCategories", org.json.JSONArray(selectedCategories.toList()))
        if (includeProfile) {
            val profilePrefs = getApplication<Application>().getSharedPreferences("personal_profile", 0)
            val profile = JSONObject()
            listOf("avatar", "nickname", "gender", "intro", "signature").forEach { key ->
                profile.put(key, profilePrefs.getString(key, "") ?: "")
            }
            payload.put("_personalProfile", profile)
        }
        if (includeSettings) {
            val settings = JSONObject()
                .put("theme_color", store.themeColor)
                .put("appearance_mode", store.appearanceMode)
                .put("icon_style", store.iconStyle)
                .put("text_view_mode", store.textViewMode)
            payload.put("_appSettings", settings)
        }
        return payload.toString(2)
    }

    fun importJson(json: String): Boolean {
        val payload = runCatching { JSONObject(json) }.getOrNull() ?: return false
        val d = store.parseBackup(json) ?: return false
        val categories = payload.optJSONArray("_backupCategories")
        if (categories == null) {
            updateData { d }
            return true
        }
        val selected = (0 until categories.length()).mapNotNull { categories.optString(it).takeIf(String::isNotBlank) }.toSet()
        return updateData { current ->
            current.copy(
                accounts = if ("profile" in selected) d.accounts else current.accounts,
                history = if ("copy" in selected) d.history else current.history,
                emoji = if ("copy" in selected) d.emoji else current.emoji,
                layout = if ("layout" in selected) d.layout else current.layout,
                styles = if ("layout" in selected) d.styles else current.styles,
                styleCategories = if ("layout" in selected) d.styleCategories else current.styleCategories,
                articles = if ("layout" in selected) d.articles else current.articles,
                articleRevisions = if ("layout" in selected) d.articleRevisions else current.articleRevisions,
                mediaAssets = if ("layout" in selected) d.mediaAssets else current.mediaAssets,
                files = current.files.copy(
                    image = if ("layout" in selected) d.files.image else current.files.image,
                    text = if ("copy" in selected) d.files.text else current.files.text,
                    gif = if ("layout" in selected) d.files.gif else current.files.gif
                )
            )
        }.also { saved ->
            if (saved && "profile" in selected) {
                payload.optJSONObject("_personalProfile")?.let { profile ->
                    val prefs = getApplication<Application>().getSharedPreferences("personal_profile", 0)
                    val editor = prefs.edit()
                    listOf("avatar", "nickname", "gender", "intro", "signature").forEach { key ->
                        if (profile.has(key)) editor.putString(key, profile.optString(key))
                    }
                    editor.apply()
                }
            }
            if (saved && "settings" in selected) {
                payload.optJSONObject("_appSettings")?.let { settings ->
                    val prefs = getApplication<Application>().getSharedPreferences("shiwanju", 0)
                    val editor = prefs.edit()
                    listOf("theme_color", "appearance_mode", "icon_style", "text_view_mode").forEach { key ->
                        if (settings.has(key)) editor.putString(key, settings.optString(key))
                    }
                    editor.apply()
                    store.themeColor = settings.optString("theme_color", store.themeColor)
                    store.appearanceMode = settings.optString("appearance_mode", store.appearanceMode)
                    store.iconStyle = settings.optString("icon_style", store.iconStyle)
                    store.textViewMode = settings.optString("text_view_mode", store.textViewMode)
                    themeColor = store.themeColor
                    appearanceMode = store.appearanceMode
                    iconStyle = store.iconStyle
                    textViewMode = store.textViewMode
                }
            }
        }
    }"""
if old_backup_api not in vm:
    raise RuntimeError("AppViewModel backup API anchor missing; refusing unsafe patch")
vm = vm.replace(old_backup_api, new_backup_api)
vm_path.write_text(vm)
p.write_text(s)


# Unified My detail/edit UI. Operates on the final generated source, after backup patch.
s = p.read_text(encoding="utf-8")
def replace_required(old, new, count=1):
    global s
    found = s.count(old)
    if found != count:
        raise RuntimeError(f"My detail UI anchor mismatch: expected {count}, found {found}: {old[:100]}")
    s = s.replace(old, new)

start = s.index("@Composable\nprivate fun Field(")
end = s.index("@Composable\nprivate fun ConfirmDelete(", start)
old_section = s[start:end]
if "private fun EditDialog(" not in old_section or "OutlinedTextField(" not in old_section:
    raise RuntimeError("Unexpected Field/EditDialog source")
new_section = """@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, lines: Int = 1, hint: String = "") {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = AppColors.MyDim, fontSize = 12.sp, lineHeight = 18.sp)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth()
                .background(AppColors.MyCard, RoundedCornerShape(6.dp))
                .then(if (focused) Modifier.border(1.dp, AppColors.Theme, RoundedCornerShape(6.dp)) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .heightIn(min = if (lines == 1) 44.dp else maxOf(88, lines * 24 + 20).dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = AppColors.MyText, fontSize = 15.sp, lineHeight = 24.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(AppColors.Theme),
            singleLine = lines == 1,
            minLines = lines,
            maxLines = if (lines == 1) 1 else 12,
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth()) {
                    if (value.isEmpty() && hint.isNotEmpty()) Text(hint, color = AppColors.MyDim, fontSize = 15.sp, lineHeight = 24.sp)
                    inner()
                }
            }
        )

    }
}

/** Shared My editor shell: same centered title and flat surfaces as My child pages. */
@Composable
private fun EditDialog(title: String, onDismiss: () -> Unit, onSave: () -> Unit, onDelete: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.MyBg) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Box(Modifier.fillMaxWidth().height(52.dp)) {
                    Text(title, Modifier.align(Alignment.Center), color = AppColors.MyText, fontSize = 17.sp,
                        fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Box(Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) { UnifiedBackButton(onClick = onDismiss) }
                    Text("完成", Modifier.align(Alignment.CenterEnd).clickable(onClick = onSave)
                        .padding(horizontal = 18.dp, vertical = 14.dp), color = AppColors.MyText, fontSize = 15.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
                if (onDelete != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(min = 52.dp)
                        .clickable(onClick = onDelete), verticalAlignment = Alignment.CenterVertically) {
                        Text("删除", color = Color(0xFFDC2626), fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

"""
s = s[:start] + new_section + s[end:]
# Add imports after replacing the original section so stored offsets remain valid.
for imp in ("import androidx.compose.foundation.border", "import androidx.compose.ui.focus.onFocusChanged"):
    if imp not in s:
        package_end = s.index("\n", s.index("package "))
        s = s[:package_end + 1] + imp + "\n" + s[package_end + 1:]
replace_required('EditDialog("详情与编辑", { edit = null },\n            { vm.saveText(', 'EditDialog("文案详情与编辑", { edit = null },\n            { vm.saveText(')
replace_required('EditDialog("详情与编辑", close, { vm.saveEmoji', 'EditDialog("Emoji 详情与编辑", close, { vm.saveEmoji')
replace_required('EditDialog("详情与编辑", close, { vm.saveFile', 'EditDialog(if (isGif) "动图详情与编辑" else "配图详情与编辑", close, { vm.saveFile')
replace_required('EditDialog("详情与编辑", close, {', 'EditDialog("往期详情与编辑", close, {')
replace_required('EditDialog("详情与编辑", { edit = null },\n            { vm.saveLayout(updatedLayout); edit = null },', 'EditDialog("版式详情与编辑", { edit = null },\n            { vm.saveLayout(updatedLayout); edit = null },')
replace_required('.background(Color(0xFFF5F6F7)).clickable { showAdvanced = !showAdvanced }', '.background(AppColors.MyCard).clickable { showAdvanced = !showAdvanced }')
replace_required('HorizontalDivider(color = Color(0xFFE5E7EB))', 'HorizontalDivider(color = AppColors.MyLine, thickness = 0.5.dp)')
replace_required('Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(12.dp)))\n        }\n        if (confirm) ConfirmDelete("版式"', 'Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)))\n        }\n        if (confirm) ConfirmDelete("版式"')
p.write_text(s, encoding="utf-8")
print("My detail/edit shell, fields, page titles and layout theme applied")

# Round 2: separate layout read-only detail from its editing form.
s = p.read_text(encoding="utf-8")
def replace_once(old, new):
    global s
    found = s.count(old)
    if found != 1:
        raise RuntimeError(f"Layout detail separation anchor mismatch: expected 1, found {found}: {old[:100]}")
    s = s.replace(old, new, 1)

replace_once('private fun LayoutsPage(vm: AppViewModel) {\n    var edit by remember { mutableStateOf<LayoutItem?>(null) }',
             'private fun LayoutsPage(vm: AppViewModel) {\n    var edit by remember { mutableStateOf<LayoutItem?>(null) }\n    var editing by remember { mutableStateOf(false) }')
replace_once('.clickable { edit = l; isNew = false }',
             '.clickable { edit = l; isNew = false; editing = false }')
replace_once('EditDialog("版式详情与编辑", { edit = null },',
             'if (!editing && !isNew) {\n            LayoutDetailDialog(vm, l, { edit = null }, { editing = true })\n        } else EditDialog("版式编辑", { if (isNew) edit = null else editing = false },')
replace_once('{ vm.saveLayout(updatedLayout); edit = null },',
             '{ vm.saveLayout(updatedLayout); if (isNew) edit = null else { edit = updatedLayout; editing = false } },')
replace_once('Box(Modifier.align(Alignment.BottomEnd)) { MyFloatingAdd { edit = LayoutItem(id = vm.newId()); isNew = true } }',
             'Box(Modifier.align(Alignment.BottomEnd)) { MyFloatingAdd { edit = LayoutItem(id = vm.newId()); isNew = true; editing = true } }')
detail = '''
@Composable
private fun LayoutDetailDialog(vm: AppViewModel, item: LayoutItem, onDismiss: () -> Unit, onEdit: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.MyBg) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(52.dp)) {
                    Text("版式详情", Modifier.align(Alignment.Center), color = AppColors.MyText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Box(Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) { UnifiedBackButton(onClick = onDismiss) }
                    Text("编辑", Modifier.align(Alignment.CenterEnd).clickable(onClick = onEdit).padding(horizontal = 18.dp, vertical = 14.dp),
                        color = AppColors.MyText, fontSize = 15.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(item.name, color = AppColors.MyText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (item.category == "文章") "文章版式" else "文案版式", color = AppColors.MyDim, fontSize = 13.sp)
                    RenderedLayoutPreview(vm, item, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)))
                    Text("模板预览", color = AppColors.MyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)

                }
            }
        }
    }
}

'''
marker='@Composable\nprivate fun LayoutsPage(vm: AppViewModel) {'
if s.count(marker) != 1: raise RuntimeError("Layout detail insertion point mismatch")
s=s.replace(marker,detail+marker,1)
p.write_text(s, encoding="utf-8")
print("Separated layout read-only detail view from editing form")


# The else branch is a single EditDialog expression; no extra closing brace is needed.

# Round 4: split text detail and editor, preserving list and sorting.
s = p.read_text(encoding="utf-8")
def text_once(old, new):
    global s
    if s.count(old) != 1:
        raise RuntimeError(f"Text detail anchor mismatch: {old[:120]} ({s.count(old)})")
    s = s.replace(old, new, 1)

text_once('var edit by remember { mutableStateOf<TextModule?>(null) }\n        var isNew by remember { mutableStateOf(false) }',
          'var edit by remember { mutableStateOf<TextModule?>(null) }\n        var isNew by remember { mutableStateOf(false) }\n        var editing by remember { mutableStateOf(false) }')
text_once('.clickable { edit = m; isNew = false }', '.clickable { edit = m; isNew = false; editing = false }')
text_once('ListRow(m.name, summary(m)) { edit = m; isNew = false }', 'ListRow(m.name, summary(m)) { edit = m; isNew = false; editing = false }')
text_once('EditDialog("文案详情与编辑", { edit = null },\n            { vm.saveText(m.copy(name = name.ifEmpty { "未命名模块" }, title = title, content = content, category = cat)); edit = null },',
          'if (!editing && !isNew) {\n            TextModuleDetailDialog(m, { edit = null }, { editing = true })\n        } else EditDialog("文案编辑", { if (isNew) edit = null else editing = false },\n            { val updated = m.copy(name = name.ifEmpty { "未命名模块" }, title = title, content = content, category = cat); vm.saveText(updated); if (isNew) edit = null else { edit = updated; editing = false } },')
text_once('MyFloatingAdd { edit = TextModule(id = vm.newId(), category = "名句"); isNew = true }',
          'MyFloatingAdd { edit = TextModule(id = vm.newId(), category = "名句"); isNew = true; editing = true }')
text_detail = """
@Composable
private fun TextModuleDetailDialog(item: TextModule, onDismiss: () -> Unit, onEdit: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.MyBg) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(52.dp)) {
                    Text("文案详情", Modifier.align(Alignment.Center), color = AppColors.MyText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Box(Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) { UnifiedBackButton(onClick = onDismiss) }
                    Text("编辑", Modifier.align(Alignment.CenterEnd).clickable(onClick = onEdit).padding(horizontal = 18.dp, vertical = 14.dp), color = AppColors.MyText, fontSize = 15.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(item.name, color = AppColors.MyText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(item.category, color = AppColors.MyDim, fontSize = 13.sp)
                    Text("标题", color = AppColors.MyDim, fontSize = 12.sp)
                    Text(item.title.ifBlank { "暂无标题" }, color = if (item.title.isBlank()) AppColors.MyDim else AppColors.MyText, fontSize = 15.sp, lineHeight = 24.sp)
                    HorizontalDivider(color = AppColors.MyLine, thickness = 0.5.dp)
                    Text("内容", color = AppColors.MyDim, fontSize = 12.sp)
                    Text(item.content.ifBlank { "暂无内容" }, color = if (item.content.isBlank()) AppColors.MyDim else AppColors.MyText, fontSize = 15.sp, lineHeight = 24.sp)
                }
            }
        }
    }
}

"""
text_once('@Composable\nprivate fun TextsPage(vm: AppViewModel) {', text_detail + '@Composable\nprivate fun TextsPage(vm: AppViewModel) {')
p.write_text(s, encoding="utf-8")
print("Separated text module detail and editor; preserved return and save navigation")

# Round 5: More subpages share a read-only detail shell and retain their original editors.
s = p.read_text(encoding="utf-8")
def more_once(old, new):
    global s
    if s.count(old) != 1:
        raise RuntimeError(f"More detail anchor mismatch ({s.count(old)}): {old[:140]}")
    s = s.replace(old, new, 1)

more_once('var editKey by remember { mutableStateOf<String?>(null) }     // 正在编辑条目的 id；"new" 表示新增',
          'var editKey by remember { mutableStateOf<String?>(null) }     // 正在编辑条目的 id；"new" 表示新增\n    var editing by remember { mutableStateOf(false) }')
for kind, obj in [('e','e'),('h','h'),('f','f')]:
    # File entries occur in two branches and are replaced together only after verifying both.
    old = '{ editKey = '+obj+'.id }'
    count = s.count(old)
    expected = 2 if obj == 'f' else 1
    if count != expected: raise RuntimeError(f"More list entry mismatch: {obj}: {count}")
    s = s.replace(old, '{ editKey = '+obj+'.id; editing = false }')
more_once('MyFloatingAdd { editKey = "new" }', 'MyFloatingAdd { editKey = "new"; editing = true }')
more_once('val close = { editKey = null }\n    when (tab)', 'val close = { editKey = null }\n    val back = { if (isNew) close() else editing = false }\n    when (tab)')
more_once('EditDialog("Emoji 详情与编辑", close, { vm.saveEmoji(cur.copy(name = name.ifEmpty { "未命名配置" }, content = content)); close() },',
          'if (!editing && !isNew) {\n                MoreItemDetailDialog("Emoji 详情", cur.name.ifBlank { "未命名配置" }, listOf("内容" to cur.content), close) { editing = true }\n            } else EditDialog("Emoji 编辑", back, { vm.saveEmoji(cur.copy(name = name.ifEmpty { "未命名配置" }, content = content)); if (isNew) close() else editing = false },')
more_once('EditDialog("往期详情与编辑", close, {',
          'if (!editing && !isNew) {\n                MoreItemDetailDialog("往期详情", cur.name.ifBlank { "未命名配置" }, listOf("标题" to cur.titles.ifBlank { cur.title }, "链接" to cur.links.ifBlank { cur.link }, "图片" to cur.images.ifBlank { cur.image }, "HTML 模板" to cur.content), close) { editing = true }\n            } else EditDialog("往期编辑", back, {')
more_once('vm.saveHistory(cur.copy(name = name.trim().ifEmpty { ft.ifEmpty { "未命名配置" } }, title = ft, link = fl, image = fi, titles = ts, links = ls, images = ims, content = html)); close()',
          'vm.saveHistory(cur.copy(name = name.trim().ifEmpty { ft.ifEmpty { "未命名配置" } }, title = ft, link = fl, image = fi, titles = ts, links = ls, images = ims, content = html)); if (isNew) close() else editing = false')
more_once('EditDialog(if (isGif) "动图详情与编辑" else "配图详情与编辑", close, { vm.saveFile(tab, cur.copy(name = name.ifEmpty { "未命名模块" }, content = content)); close() },',
          'if (!editing && !isNew) {\n                MoreItemDetailDialog(if (isGif) "动图详情" else "配图详情", cur.name.ifBlank { "未命名模块" }, listOf((if (isGif) "动图内容" else "图片地址") to cur.content), close) { editing = true }\n            } else EditDialog(if (isGif) "动图编辑" else "配图编辑", back, { vm.saveFile(tab, cur.copy(name = name.ifEmpty { "未命名模块" }, content = content)); if (isNew) close() else editing = false },')
more_detail = """
@Composable
private fun MoreItemDetailDialog(title: String, name: String, fields: List<Pair<String, String>>, onDismiss: () -> Unit, onEdit: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppColors.MyBg) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(52.dp)) {
                    Text(title, Modifier.align(Alignment.Center), color = AppColors.MyText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Box(Modifier.align(Alignment.CenterStart).padding(start = 6.dp)) { UnifiedBackButton(onClick = onDismiss) }
                    Text("编辑", Modifier.align(Alignment.CenterEnd).clickable(onClick = onEdit).padding(horizontal = 18.dp, vertical = 14.dp), color = AppColors.MyText, fontSize = 15.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(name, color = AppColors.MyText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    fields.forEachIndexed { index, (label, value) ->
                        Text(label, color = AppColors.MyDim, fontSize = 12.sp)
                        Text(value.ifBlank { "暂无内容" }, color = if (value.isBlank()) AppColors.MyDim else AppColors.MyText, fontSize = 15.sp, lineHeight = 24.sp)
                        if (index < fields.lastIndex) HorizontalDivider(color = AppColors.MyLine, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

"""
more_once('@Composable\nprivate fun MorePage(vm: AppViewModel) {', more_detail + '@Composable\nprivate fun MorePage(vm: AppViewModel) {')
p.write_text(s, encoding="utf-8")
print("Separated More emoji, history, GIF and image detail from editors")

# Round 6: keep one stable window for detail/edit transitions.
s = p.read_text(encoding="utf-8")
def kotlin_block_end(src, opening):
    depth = 0
    i = opening
    quote = None
    while i < len(src):
        if quote:
            if src.startswith(quote, i):
                i += len(quote); quote = None; continue
            if quote != '"""' and src[i] == "\\":
                i += 2; continue
            i += 1; continue
        if src.startswith("//", i):
            j = src.find("\n", i); i = len(src) if j < 0 else j + 1; continue
        if src.startswith("/*", i):
            j = src.find("*/", i + 2); i = len(src) if j < 0 else j + 2; continue
        if src.startswith('"""', i):
            quote = '"""'; i += 3; continue
        if src[i] in ('"', "'"):
            quote = src[i]; i += 1; continue
        if src[i] == "{": depth += 1
        elif src[i] == "}":
            depth -= 1
            if depth == 0: return i + 1
        i += 1
    raise RuntimeError("Unbalanced Kotlin block")

def host_once(prefix, dismiss):
    global s
    if s.count(prefix) != 1: raise RuntimeError("Transition anchor mismatch: " + prefix[:90])
    pos = s.index(prefix)
    call = s.index("EditDialog(", pos)
    brace = s.index("{", call)
    # First lambda may be a callback argument; find the closing call parenthesis instead.
    depth = 0; i = call + len("EditDialog")
    quote = None
    while i < len(s):
        c = s[i]
        if quote:
            if c == "\\": i += 2; continue
            if c == quote: quote = None
        elif c in ('"', "'"): quote = c
        elif c == "(": depth += 1
        elif c == ")":
            depth -= 1
            if depth == 0: break
        i += 1
    trailing = s.index("{", i + 1)
    if s[i+1:trailing].strip(): raise RuntimeError("Missing trailing editor content")
    end = kotlin_block_end(s, trailing)
    block = s[pos:end].replace("EditDialog(", "EditDialogContent(", 1)
    s = s[:pos] + "DetailEditorHost(" + dismiss + ") {\n" + block + "\n}" + s[end:]

editor_start = s.index("@Composable\nprivate fun EditDialog(")
editor_open = s.index("{", editor_start)
editor_end = kotlin_block_end(s, editor_open)
editor = s[editor_start:editor_end]
dialog = "Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false))"
if editor.count(dialog) != 1: raise RuntimeError("Editor window anchor mismatch")
editor_content = editor.replace("private fun EditDialog(", "private fun EditDialogContent(", 1).replace(dialog, "Box(Modifier.fillMaxSize())", 1)
host = """
@Composable
private fun DetailEditorHost(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        content()
    }
}

"""
s = s[:editor_end] + "\n\n" + editor_content + "\n" + host + s[editor_end:]
for helper in ("LayoutDetailDialog", "TextModuleDetailDialog", "MoreItemDetailDialog"):
    start = s.index("private fun " + helper + "(")
    opening = s.index("{", start)
    end = kotlin_block_end(s, opening)
    body = s[start:end]
    if body.count(dialog) != 1: raise RuntimeError("Detail window anchor mismatch: " + helper)
    s = s[:start] + body.replace(dialog, "Box(Modifier.fillMaxSize())", 1) + s[end:]
host_once("if (!editing && !isNew) {\n            LayoutDetailDialog", "{ if (isNew || !editing) edit = null else editing = false }")
host_once("if (!editing && !isNew) {\n            TextModuleDetailDialog", "{ if (isNew || !editing) edit = null else editing = false }")
for title in ("Emoji 详情", "往期详情", "动图详情"):
    host_once('if (!editing && !isNew) {\n                MoreItemDetailDialog(' + ('if (isGif)' if title == "动图详情" else '"' + title + '"'), "back")
if s.count("DetailEditorHost(") != 6: raise RuntimeError("Expected five stable transition hosts and one declaration")
p.write_text(s, encoding="utf-8")
print("Unified five detail/editor transition sites under stable dialog hosts")

# Theme-aware layout spacing bottom sheet.
s = p.read_text()
start = s.index("    if (showSpacing) {")
end = s.index("\n    }\n    }\n    Box(Modifier.align(Alignment.BottomEnd))", start)
new_spacing = '''
    if (showSpacing) {
        var targetId by remember { mutableStateOf<String?>(null) }
        var spacing by remember(targetId) { mutableIntStateOf(vm.layoutSpacingFor(targetId)) }
        val darkSheet = AppColors.MyBg.luminance() < 0.5f
        val sheetCard = if (darkSheet) Color(0xFF252525) else Color.White
        val secondaryButton = if (darkSheet) Color(0xFF303030) else Color(0xFFEAEAEA)
        val trackColor = if (darkSheet) Color(0xFF383838) else Color(0xFFE8E8E8)
        Dialog(onDismissRequest = { showSpacing = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().clickable { showSpacing = false }, contentAlignment = Alignment.BottomCenter) {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).clickable { },
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    color = AppColors.MyBg
                ) {
                    Column(Modifier.navigationBarsPadding().heightIn(max = 640.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 32.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(AppColors.MyDim.copy(alpha = .45f)))
                        Text("版式间距", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = AppColors.MyText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("应用范围", color = AppColors.MyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(sheetCard).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val targets = listOf<Pair<String?, String>>(null to "全部版式统一调整") + vm.data.layout.map { it.id to it.name }
                                targets.forEach { (id, name) ->
                                    val selected = targetId == id
                                    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(6.dp)).background(if (selected) AppColors.Theme.copy(alpha = .10f) else Color.Transparent).clickable {
                                        targetId = id
                                        spacing = vm.layoutSpacingFor(id)
                                    }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(name, modifier = Modifier.weight(1f), color = if (selected) AppColors.Theme else AppColors.MyText, fontSize = 13.sp)
                                        if (selected) Text("✓", color = AppColors.Theme, fontSize = 15.sp)
                                    }
                                }
                            }
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(sheetCard).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("当前间距", color = AppColors.MyText, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text("\${spacing} dp", color = AppColors.MyDim, fontSize = 12.sp)
                                }
                                Slider(value = spacing.toFloat(), onValueChange = { v ->
                                    spacing = v.roundToInt()
                                    vm.setLayoutSpacing(targetId, spacing)
                                }, valueRange = 0f..100f, steps = 19, modifier = Modifier.height(32.dp), colors = SliderDefaults.colors(thumbColor = AppColors.Theme, activeTrackColor = AppColors.Theme, inactiveTrackColor = trackColor))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("紧凑 0 dp", color = AppColors.MyDim, fontSize = 11.sp)
                                    Text("宽松 100 dp", color = AppColors.MyDim, fontSize = 11.sp)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp)).background(secondaryButton).clickable {
                                targetId = null
                                spacing = vm.layoutSpacingFor(null)
                            }, contentAlignment = Alignment.Center) { Text("全部版式", color = AppColors.MyText, fontSize = 14.sp) }
                            Box(Modifier.weight(2f).height(44.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.Theme).clickable { showSpacing = false }, contentAlignment = Alignment.Center) {
                                Text("完成", color = if (AppColors.Theme.luminance() > .5f) Color.Black else Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
'''
# Preserve the existing closing brace for showSpacing and the enclosing page.
s = s[:start] + new_spacing.rstrip() + s[end + len("\n    }"):]
imp = "import androidx.compose.ui.graphics.luminance"
if imp not in s:
    at = s.index("\n", s.index("package "))
    s = s[:at] + "\n" + imp + s[at:]
p.write_text(s)


# Show the effective spacing value beside the "增加间距" entry.
s = p.read_text()
old_spacing_entry = 'Text("增加间距", color = AppColors.MyText, fontSize = 14.sp)'
new_spacing_entry = 'Text("增加间距  ·  \${vm.layoutSpacingFor(null)} dp", color = AppColors.MyText, fontSize = 14.sp)'
if old_spacing_entry not in s:
    raise RuntimeError("Could not locate the 增加间距 entry for numeric-value display")
s = s.replace(old_spacing_entry, new_spacing_entry, 1)
p.write_text(s)


# Refine the My > More category selector into a compact, theme-aware 2x2 grid.
s = p.read_text(encoding="utf-8")
more_start = s.index("@Composable\nprivate fun MorePage(vm: AppViewModel) {")
more_end = s.index("\n@Composable\nprivate fun BackupPage", more_start)
more = s[more_start:more_end]
old_selector = '        TabBar(tabs, tab) { tab = it; editKey = null }'
new_selector = """        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.chunked(2).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { (key, label) ->
                        val selected = tab == key
                        Row(
                            Modifier.weight(1f).height(60.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AppColors.Theme.copy(alpha = .10f) else AppColors.MyCard)
                                .border(
                                    0.5.dp,
                                    if (selected) AppColors.Theme.copy(alpha = .35f) else AppColors.MyLine,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { tab = key; editKey = null; editing = false }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MoreCategoryIcon(key, if (selected) AppColors.Theme else AppColors.MyDim)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                label,
                                color = if (selected) AppColors.Theme else AppColors.MyText,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                    if (group.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }"""
if more.count(old_selector) != 1:
    raise RuntimeError("More category selector anchor mismatch")
more = more.replace(old_selector, new_selector, 1)
s = s[:more_start] + more + s[more_end:]
icon_helper = """
@Composable
private fun MoreCategoryIcon(kind: String, tint: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.6.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        when (kind) {
            "emoji" -> {
                drawCircle(tint, radius = size.minDimension * .39f, style = stroke)
                drawCircle(tint, radius = 1.0.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width * .37f, size.height * .42f))
                drawCircle(tint, radius = 1.0.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width * .63f, size.height * .42f))
                val mouth = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .34f, size.height * .58f)
                    quadraticTo(size.width * .5f, size.height * .76f, size.width * .66f, size.height * .58f)
                }
                drawPath(mouth, tint, style = stroke)
            }
            "history" -> {
                drawCircle(tint, radius = size.minDimension * .39f, style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .25f), androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .51f), strokeWidth = stroke.width, cap = stroke.cap)
                drawLine(tint, androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .51f), androidx.compose.ui.geometry.Offset(size.width * .68f, size.height * .62f), strokeWidth = stroke.width, cap = stroke.cap)
            }
            "gif" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(size.width * .10f, size.height * .20f), size = androidx.compose.ui.geometry.Size(size.width * .80f, size.height * .60f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = stroke)
                val play = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .44f, size.height * .35f)
                    lineTo(size.width * .44f, size.height * .65f)
                    lineTo(size.width * .66f, size.height * .50f)
                    close()
                }
                drawPath(play, tint)
            }
            else -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(size.width * .10f, size.height * .14f), size = androidx.compose.ui.geometry.Size(size.width * .80f, size.height * .72f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = stroke)
                val mountain = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .20f, size.height * .70f)
                    lineTo(size.width * .42f, size.height * .46f)
                    lineTo(size.width * .55f, size.height * .59f)
                    lineTo(size.width * .68f, size.height * .40f)
                    lineTo(size.width * .82f, size.height * .70f)
                }
                drawPath(mountain, tint, style = stroke)
            }
        }
    }
}

"""
if (s.match(/private fun MoreCategoryIcon\(/g) || []).length != 0:
    raise RuntimeError("MoreCategoryIcon already exists; refusing duplicate helper")
insert_at = s.index("@Composable\nprivate fun MorePage(vm: AppViewModel) {")
s = s[:insert_at] + icon_helper + s[insert_at:]
# Correct Kotlin string interpolation in the already-requested layout spacing UI.
s = s.replace(
    r'Text("增加间距  ·  \${vm.layoutSpacingFor(null)} dp", color = AppColors.MyText, fontSize = 14.sp)',
    'Text("增加间距  ·  $' + '{vm.layoutSpacingFor(null)} dp", color = AppColors.MyText, fontSize = 14.sp)'
)
s = s.replace(
    r'Text("\${spacing} dp", color = AppColors.MyDim, fontSize = 12.sp)',
    'Text("$' + '{spacing} dp", color = AppColors.MyDim, fontSize = 12.sp)'
)
p.write_text(s, encoding="utf-8")
print("Applied More 2x2 category selector and corrected spacing value interpolation")
