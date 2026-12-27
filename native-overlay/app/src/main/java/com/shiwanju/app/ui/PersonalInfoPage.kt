package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shiwanju.app.R

internal val ProfilePageBg: Color
    get() = if (AppColors.IsDark) Color(0xFF191919) else AppColors.MyBg
internal val ProfileCardBg: Color
    get() = if (AppColors.IsDark) Color(0xFF1F1F1F) else AppColors.MyCard
private val ProfileLine: Color
    get() = if (AppColors.IsDark) Color(0xFF383838) else AppColors.MyLine
private val ProfileText: Color get() = AppColors.MyText
private val ProfileMuted: Color get() = AppColors.MyDim

@Composable
internal fun ProfileHomeHeader(onProfile: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("personal_profile", Context.MODE_PRIVATE) }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", "") ?: "") }
    LaunchedEffect(Unit) { avatar = prefs.getString("avatar", "") ?: "" }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onProfile)
                .padding(start = 20.dp, end = 56.dp, top = 28.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (avatar.isNotBlank()) {
                AsyncImage(Uri.parse(avatar), contentDescription = "头像", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp).clip(CircleShape))
            } else {
                AsyncImage(OFFICIAL_AVATAR, contentDescription = "拾万句头像", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp).clip(CircleShape))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("拾万句", color = AppColors.MyText, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("一句两句拾万句", color = AppColors.MyDim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).size(48.dp)) {
            Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = AppColors.MyDim.copy(alpha = .72f), modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
fun PersonalInfoPage() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("personal_profile", Context.MODE_PRIVATE) }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", "") ?: "") }
    var nickname by remember { mutableStateOf(prefs.getString("nickname", "") ?: "") }
    var gender by remember { mutableStateOf(prefs.getString("gender", "") ?: "") }
    var intro by remember { mutableStateOf(prefs.getString("intro", "") ?: "") }
    var signature by remember { mutableStateOf(prefs.getString("signature", "") ?: "") }
    var editing by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("avatar", uri.toString()).apply()
                avatar = uri.toString()
            } catch (_: SecurityException) {
                Toast.makeText(context, "无法保存图片访问权限，请重试", Toast.LENGTH_SHORT).show()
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
    Column(Modifier.fillMaxSize().background(ProfilePageBg).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ProfileCardBg).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().height(108.dp).clickable { picker.launch(arrayOf("image/*")) }, verticalAlignment = Alignment.CenterVertically) {
                Text("头像", Modifier.weight(1f), color = ProfileMuted, fontSize = 16.sp)
                if (avatar.isNotBlank()) {
                    AsyncImage(Uri.parse(avatar), contentDescription = "头像", contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(CircleShape))
                } else {
                    Image(painterResource(R.drawable.app_logo), contentDescription = "头像", modifier = Modifier.size(72.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                }
            }
            HorizontalDivider(color = ProfileLine)
            ProfileInfoRow("昵称", nickname) { edit("昵称", nickname) }
            ProfileInfoRow("性别", gender, arrow = true) { editing = "性别" }
            ProfileInfoRow("介绍自己", intro) { edit("介绍自己", intro) }
            ProfileInfoRow("我的签名", signature, divider = false) { edit("我的签名", signature) }
        }
    }
    if (editing == "性别") {
        AlertDialog(
            onDismissRequest = { editing = null }, containerColor = ProfileCardBg,
            titleContentColor = ProfileText, textContentColor = ProfileText, tonalElevation = 0.dp,
            title = { Text("性别", color = ProfileText) },
            text = { Column { listOf("未设置", "男", "女").forEach { option ->
                Text(option, Modifier.fillMaxWidth().clickable {
                    gender = if (option == "未设置") "" else option
                    prefs.edit().putString("gender", gender).apply(); editing = null
                }.padding(vertical = 14.dp), color = ProfileText)
            } } },
            confirmButton = { TextButton(onClick = { editing = null }) { Text("取消", color = ProfileMuted) } }
        )
    } else if (editing != null) {
        AlertDialog(
            onDismissRequest = { editing = null }, containerColor = ProfileCardBg,
            titleContentColor = ProfileText, textContentColor = ProfileText, tonalElevation = 0.dp,
            title = { Text(editing ?: "", color = ProfileText) },
            text = { OutlinedTextField(
                value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = editing != "介绍自己", maxLines = if (editing == "介绍自己") 5 else 1,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Theme, unfocusedBorderColor = ProfileLine,
                    focusedTextColor = ProfileText, unfocusedTextColor = ProfileText,
                    cursorColor = AppColors.Theme, focusedContainerColor = ProfileCardBg,
                    unfocusedContainerColor = ProfileCardBg
                )
            ) },
            confirmButton = { TextButton(onClick = { save() }) { Text("保存", color = AppColors.Theme) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消", color = ProfileMuted) } }
        )
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String, arrow: Boolean = false, divider: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ProfileMuted, fontSize = 16.sp)
        Spacer(Modifier.width(20.dp))
        Text(value.ifBlank { "未设置" }, Modifier.weight(1f), color = ProfileText, fontSize = 16.sp,
            textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (arrow) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ProfileMuted, modifier = Modifier.size(20.dp))
    }
    if (divider) HorizontalDivider(color = ProfileLine)
}
