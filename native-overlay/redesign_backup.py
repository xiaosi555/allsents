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
importer = declaration("import")
arrow = importer.index("->")
callback_body = importer[arrow+2:-1]
importer = ("val restoreData: (android.net.Uri?) -> Unit = { uri ->" + callback_body + "}\n" + importer[:arrow+2] + " if (uri != null) pendingRestore = uri }")
export = export.replace('vm.toast(if (ok)', 'if (ok) { prefs.edit().putString("last", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())).apply(); lastBackup = prefs.getString("last", null) }; vm.toast(if (ok)')
new = """
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val bg = if (dark) androidx.compose.ui.graphics.Color(0xFF191919) else androidx.compose.ui.graphics.Color.White
    val card = if (dark) androidx.compose.ui.graphics.Color(0xFF1F1F1F) else androidx.compose.ui.graphics.Color(0xFFF5F5F5)
    val primary = if (dark) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color(0xFF191919)
    val muted = primary.copy(alpha = .50f)
    val line = primary.copy(alpha = .07f)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = ctx.getSharedPreferences("backup_ui", 0)
    var lastBackup by remember { androidx.compose.runtime.mutableStateOf(prefs.getString("last", null)) }
    var pendingRestore by remember { androidx.compose.runtime.mutableStateOf<android.net.Uri?>(null) }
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
        Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick=click).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
            backupIcon(up)
            Spacer(Modifier.width(14.dp))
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
    Column(Modifier.fillMaxWidth().background(bg).padding(horizontal=16.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("数据备份与恢复",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(card)) {
            action("创建备份","将当前数据保存到本地文件",true) { export.launch("拾万句_备份_${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}.json") }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(1.dp).background(line))
            action("恢复备份","从设备选择备份文件",false) { import.launch(arrayOf("application/json","text/plain","*/*")) }
        }
        Spacer(Modifier.height(24.dp))
        Text("备份内容",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(card)) {
            listOf("个人信息","文案与收藏","版式与文章","应用设置").forEachIndexed { index, item ->
                if(index>0) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(1.dp).background(line))
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(item,color=primary,fontSize=15.sp,modifier=Modifier.weight(1f))
                    
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("最近备份",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(10.dp))
        Text(lastBackup ?: "暂无备份记录",color=muted,fontSize=12.sp)
        Spacer(Modifier.height(24.dp))
    }
    if (pendingRestore != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("恢复备份") },
            text = { Text("恢复备份可能替换当前已有数据，建议先创建一份新的备份。") },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingRestore = null }) { Text("取消") } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { val uri = pendingRestore; pendingRestore = null; restoreData(uri) }) { Text("继续恢复") } },
            containerColor = card, titleContentColor = primary, textContentColor = muted
        )
    }
"""
s = s[:body_start+1] + "\n" + new + s[end:]
p.write_text(s)
