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
account = re.search(r'(?m)^([ \t]*)(?:ListRow|ArrowlessListRow)[(][ \t]*"账号"', s[start:])
if not account: raise SystemExit("HomePage account row not found")
at = start + account.start()
s = s[:at] + account.group(1) + 'PersonalInfoHeader { ' + callback + '("profile") }\n' + s[at:]
if 'private fun PersonalInfoHeader' not in s:
    s += """
@Composable
private fun rememberProfileValue(key: String, fallback: String = ""): String {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("personal_profile", Context.MODE_PRIVATE) }
    var value by remember(key) { mutableStateOf(prefs.getString(key, fallback) ?: fallback) }
    androidx.compose.runtime.DisposableEffect(prefs, key) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { store, changed ->
            if (changed == key) value = store.getString(key, fallback) ?: fallback
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        value = prefs.getString(key, fallback) ?: fallback
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

@Composable
private fun PersonalProfileAvatar(uri: String, size: androidx.compose.ui.unit.Dp) {
    if (uri.isNotBlank()) {
        AsyncImage(model = Uri.parse(uri), contentDescription = "头像",
            contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.app_logo), null, Modifier.size(size * 0.61f))
        }
    }
}

@Composable
private fun PersonalInfoHeader(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val profileAvatar = rememberProfileValue("avatar")
    val profileName = rememberProfileValue("nickname").ifBlank { "拾万句" }
    val profileSignature = rememberProfileValue("signature").ifBlank { "一句两句拾万句" }
    val profileHint = (if (colors.background.red < 0.5f) Color.White else Color.Black).copy(alpha = 0.60f)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = OFFICIAL_AVATAR, contentDescription = "拾万句头像",
                contentScale = ContentScale.Crop, modifier = Modifier.size(76.dp).clip(CircleShape))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(profileName, color = colors.onBackground, fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Icon(Icons.Rounded.Star, contentDescription = "公众号标识",
                        tint = Color(0xFFFFB800), modifier = Modifier.padding(start = 3.dp).size(19.dp))
                    Text(" ›", color = colors.onSurfaceVariant, fontSize = 25.sp)
                }
                Text(profileSignature, color = profileHint, fontSize = 15.sp)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "个人信息",
                tint = colors.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
    }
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
    val dialogDark = colors.background.red < 0.5f
    val dialogBackground = if (dialogDark) Color(0xFF1F1F1F) else Color.White
    val dialogText = if (dialogDark) Color.White else Color(0xFF191919)
    val dialogMuted = dialogText.copy(alpha = 0.60f)
    val dialogBorder = dialogText.copy(alpha = if (dialogDark) 0.30f else 0.24f)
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
            .background(AppColors.MyCard).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().height(108.dp).clickable { picker.launch(arrayOf("image/*")) },
                verticalAlignment = Alignment.CenterVertically) {
                Text("头像", Modifier.weight(1f), color = if (colors.background.red < 0.5f) Color.White else colors.onBackground, fontSize = 16.sp)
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
            ProfileInfoRow("昵称", nickname) { edit("昵称", nickname) }
            ProfileInfoRow("性别", gender) { editing = "性别" }
            ProfileInfoRow("介绍自己", intro) { edit("介绍自己", intro) }
            ProfileInfoRow("我的签名", signature, divider = false) { edit("我的签名", signature) }
        }
    }
    if (editing == "性别") {
        AlertDialog(containerColor = dialogBackground, titleContentColor = dialogText,
            textContentColor = dialogText, onDismissRequest = { editing = null }, title = { Text("性别", color = dialogText) },
            text = {
                Column {
                    listOf("未设置", "男", "女").forEach { option ->
                        Text(option, Modifier.fillMaxWidth().clickable {
                            gender = if (option == "未设置") "" else option
                            prefs.edit().putString("gender", gender).apply()
                            editing = null
                        }.padding(vertical = 14.dp), color = dialogText)
                    }
                }
            }, confirmButton = { TextButton(onClick = { editing = null }) { Text("取消", color = dialogMuted) } })
    } else if (editing != null) {
        AlertDialog(containerColor = dialogBackground, titleContentColor = dialogText,
            textContentColor = dialogText, onDismissRequest = { editing = null }, title = { Text(editing ?: "", color = dialogText) },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = dialogText, unfocusedTextColor = dialogText,
                    focusedBorderColor = dialogText, unfocusedBorderColor = dialogBorder,
                    cursorColor = dialogText), singleLine = editing != "介绍自己",
                maxLines = if (editing == "介绍自己") 5 else 1) },
            confirmButton = { TextButton(onClick = { save() }) { Text("确定", color = dialogText) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消", color = dialogMuted) } })
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String, arrow: Boolean = false,
    divider: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val profilePrimary = if (colors.background.red < 0.5f) Color.White else colors.onBackground
    val profileHint = (if (colors.background.red < 0.5f) Color.White else Color.Black).copy(alpha = 0.60f)
    Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = profilePrimary, fontSize = 16.sp)
        Spacer(Modifier.width(20.dp))
        Text(value.ifBlank { "未设置" }, Modifier.weight(1f), color = profileHint,
            fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 1, overflow = TextOverflow.Ellipsis)

    }
    if (divider) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))
}
"""
# Confirm every intended route and header insertion before writing.
assert s.count("containerColor = dialogBackground, titleContentColor = dialogText") == 2
assert "focusedTextColor = dialogText" in s and "color = dialogMuted" in s
assert "cursorColor = dialogText" in s and 'Text("确定", color = dialogText)' in s
assert "focusedBorderColor = dialogText" in s and "unfocusedBorderColor = dialogBorder" in s
for token in ['"profile" -> PersonalInfoPage()', 'PersonalInfoHeader { ' + callback + '("profile") }',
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
if ".background(AppColors.MyCard).padding(horizontal = 16.dp)" not in s:
    raise SystemExit("Personal information card must use AppColors.MyCard")
p.write_text(s,encoding="utf-8")
