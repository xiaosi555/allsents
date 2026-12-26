from pathlib import Path
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
s=p.read_text(encoding="utf-8")
imports="""import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.shiwanju.app.R
"""
if "import android.net.Uri" not in s:
    s=s.replace("import android.content.Context", "import android.content.Context\n"+imports)
s=s.replace('"backup" -> "备份"; else -> "我的"', '"backup" -> "备份"; "profile" -> "个人信息"; else -> "我的"')
import re
# Support both the archived source and its normalized route-stack version.
s, route_count = re.subn(r'(?m)^(\s*)"backup"\s*->\s*([^\n]+)$', lambda m: m.group(0) + "\n" + m.group(1) + '"profile" -> PersonalInfoPage()', s, count=1)
if route_count != 1: raise SystemExit("Profile route anchor not found")
home = re.search(r'fun HomePage\s*\([^)]*?([A-Za-z_][A-Za-z0-9_]*)\s*:\s*\(String\)\s*->\s*Unit', s)
if not home: raise SystemExit("HomePage navigation callback not found")
callback = home.group(1)
start = home.end()
account = re.search(r'(?m)^(\s*)ListRow\(\s*"账号"', s[start:])
if not account: raise SystemExit("HomePage account row not found")
at = start + account.start()
s = s[:at] + account.group(1) + 'PersonalInfoHeader(onProfile = { ' + callback + '("profile") }, onSettings = { ' + callback + '("settings") }) }\n' + s[at:]
if 'private fun PersonalInfoHeader' not in s:
    s += """
@Composable
private fun PersonalInfoHeader(onProfile: () -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(end = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onProfile)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = OFFICIAL_AVATAR, contentDescription = "拾万句头像",
                contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp).clip(CircleShape))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("拾万句", color = colors.onBackground, fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Text("一句两句拾万句", color = colors.onSurfaceVariant, fontSize = 15.sp)
            }
        }
    }
    IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).size(48.dp)) {
        Icon(personalSettingsIcon(), "设置", Modifier.size(24.dp), tint = colors.onBackground)
    }
}
private fun personalSettingsIcon(): androidx.compose.ui.graphics.vector.ImageVector {
    val b = androidx.compose.ui.graphics.vector.ImageVector.Builder("PersonalSettings", 24.dp, 24.dp, 1024f, 1024f)
    val p = androidx.compose.ui.graphics.vector.PathParser()
    val q = androidx.compose.ui.graphics.vector.PathParser()
    val fill = androidx.compose.ui.graphics.SolidColor(Color.Black)
    p.parsePathString("M926.9 290.5L733.5 97.1C711 74.6 680.5 62 648.7 62H375.3c-31.8 0-62.3 12.6-84.9 35.1L97.1 290.5C74.6 313 62 343.5 62 375.3v273.4c0 31.8 12.6 62.3 35.1 84.9l193.3 193.3c22.5 22.5 53 35.1 84.9 35.1h273.4c31.8 0 62.3-12.6 84.9-35.1l193.3-193.3c22.5-22.5 35.1-53 35.1-84.9V375.3c0-31.8-12.6-62.3-35.1-84.8zM872 636.3c0 15.9-6.3 31.2-17.6 42.4L678.7 854.4c-11.3 11.3-26.5 17.6-42.4 17.6H387.7c-15.9 0-31.2-6.3-42.4-17.6L169.6 678.7c-11.3-11.3-17.6-26.5-17.6-42.4V387.7c0-15.9 6.3-31.2 17.6-42.4l175.7-175.7c11.3-11.3 26.5-17.6 42.4-17.6h248.5c15.9 0 31.2 6.3 42.4 17.6l175.7 175.7c11.3 11.3 17.6 26.5 17.6 42.4v248.6z")
    q.parsePathString("M512 512m-120 0a120 120 0 1 0 240 0 120 120 0 1 0-240 0Z")
    b.addPath(p.toNodes(), fill = fill, pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd)
    b.addPath(q.toNodes(), fill = fill)
    return b.build()
}

@Composable
private fun PersonalInfoPage() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("personal_profile", Context.MODE_PRIVATE) }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", "") ?: "") }
    var nickname by remember { mutableStateOf(prefs.getString("nickname", "") ?: "") }
    var gender by remember { mutableStateOf(prefs.getString("gender", "") ?: "") }
    var intro by remember { mutableStateOf(prefs.getString("intro", "") ?: "") }
    var signature by remember { mutableStateOf(prefs.getString("signature", "") ?: "") }
    var editing by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("avatar", uri.toString()).apply()
                avatar = uri.toString()
            } catch (_: SecurityException) {
                android.widget.Toast.makeText(context, "无法保存图片访问权限，请重试", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun edit(label: String, value: String) { draft = value; editing = label }
    fun save() {
        val value = draft.trim()
        when (editing) {
            "昵称" -> { nickname = value; prefs.edit().putString("nickname", value).apply() }
            "介绍自己" -> { intro = value; prefs.edit().putString("intro", value).apply() }
            "我的签名" -> { signature = value; prefs.edit().putString("signature", value).apply() }
        }
        editing = null
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(colors.surface).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().height(108.dp).clickable { picker.launch(arrayOf("image/*")) },
                verticalAlignment = Alignment.CenterVertically) {
                Text("头像", Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 16.sp)
                if (avatar.isNotEmpty()) {
                    AsyncImage(model = Uri.parse(avatar), contentDescription = "头像",
                        contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(CircleShape))
                } else {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(colors.primary),
                        contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.app_logo), null, Modifier.size(44.dp))
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))
            ProfileInfoRow("昵称", nickname, arrow = false) { edit("昵称", nickname) }
            ProfileInfoRow("性别", gender, arrow = true) { editing = "性别" }
            ProfileInfoRow("介绍自己", intro) { edit("介绍自己", intro) }
            ProfileInfoRow("我的签名", signature, divider = false) { edit("我的签名", signature) }
        }
    }
    if (editing == "性别") {
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },
            text = {
                Column {
                    listOf("未设置", "男", "女").forEach { option ->
                        Text(option, Modifier.fillMaxWidth().clickable {
                            gender = if (option == "未设置") "" else option
                            prefs.edit().putString("gender", gender).apply()
                            editing = null
                        }.padding(vertical = 14.dp), color = colors.onSurface)
                    }
                }
            }, confirmButton = { TextButton(onClick = { editing = null }) { Text("取消") } })
    } else if (editing != null) {
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(), singleLine = editing != "介绍自己",
                maxLines = if (editing == "介绍自己") 5 else 1) },
            confirmButton = { TextButton(onClick = { save() }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } })
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String, arrow: Boolean = false,
    divider: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.onSurfaceVariant, fontSize = 16.sp)
        Spacer(Modifier.width(20.dp))
        Text(value.ifBlank { "未设置" }, Modifier.weight(1f), color = colors.onSurface,
            fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (arrow) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
            tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
    if (divider) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))
}
"""
s, n = re.subn(r'(?m)^[ \t]*ListRow\(\s*"设置"[^\n]*\n', '', s)
if n != 1: raise SystemExit("Expected one settings row, found " + str(n))
# Confirm every intended route and header insertion before writing.
for token in ['"profile" -> PersonalInfoPage()', 'PersonalInfoHeader(onProfile = { ' + callback + '("profile") }, onSettings = { ' + callback + '("settings") }) }',
              'private fun PersonalInfoPage()', 'takePersistableUriPermission', '一句两句拾万句']:
    if token not in s: raise SystemExit("Missing personal-info anchor: "+token)
# Kotlin rejects duplicate imports even when they refer to the same symbol.
seen = set()
lines = []
for line in s.splitlines(keepends=True):
    if line.startswith("import "):
        key = line.strip()
        if key in seen:
            continue
        seen.add(key)
    lines.append(line)
s = "".join(lines)
assert s.count("import androidx.compose.material.icons.Icons") == 1
assert s.count("import androidx.compose.ui.layout.ContentScale") == 1
p.write_text(s,encoding="utf-8")
