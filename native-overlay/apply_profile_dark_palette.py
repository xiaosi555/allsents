#!/usr/bin/env python3
"""Scope the requested dark palette to My > Personal information and its dialogs."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt"
s = source.read_text(encoding="utf-8")

anchor = "/** 「我的」：首页 / 账号 / 文案 / 版式 / 更多 / 备份。浅色，选中态一律用主题色填充。 */"
palette = """/** 仅用于「我的 - 个人信息」及其弹窗；不污染其他「我的」子页面。 */
private val ProfilePageBg: Color get() = if (AppColors.IsDark) Color(0xFF191919) else AppColors.MyBg
private val ProfileCardBg: Color get() = if (AppColors.IsDark) Color(0xFF1F1F1F) else AppColors.MyCard
private val ProfileLine: Color get() = if (AppColors.IsDark) Color(0xFF343434) else AppColors.MyLine
private val ProfileText: Color get() = AppColors.MyText
private val ProfileMuted: Color get() = AppColors.MyDim

"""
if "private val ProfilePageBg" not in s:
    if anchor not in s:
        raise SystemExit("MyScreen anchor not found")
    s = s.replace(anchor, palette + anchor, 1)

new = 'PageSystemBarAppearance(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MySectionBg })'
old_status_candidates = [
    'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg)',
    'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MySectionBg)',
    'PageSystemBarAppearance(if (route == "official" && !AppColors.IsDark) Color(0xFFF0F0F0) else AppColors.MySectionBg)',
    'PageSystemBarAppearance(AppColors.MySectionBg)',
    'PageSystemBarAppearance(AppColors.MyBg)',
]
status_match = next((item for item in old_status_candidates if item in s), None)
if status_match:
    s = s.replace(status_match, new, 1)
elif new not in s:
    raise SystemExit("System-bar route anchor not found after profile header patch")

new = 'Column(Modifier.fillMaxSize().background(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MySectionBg }).systemBarsPadding())'
old_root_candidates = [
    'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding())',
    'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MySectionBg).systemBarsPadding())',
    'Column(Modifier.fillMaxSize().background(AppColors.MySectionBg).systemBarsPadding())',
    'Column(Modifier.fillMaxSize().background(AppColors.MyBg).systemBarsPadding())',
]
root_match = next((item for item in old_root_candidates if item in s), None)
if root_match:
    s = s.replace(root_match, new, 1)
elif new not in s:
    raise SystemExit("Root background route anchor not found after profile header patch")

old = '.background(colors.surface).padding(horizontal = 16.dp)) {\n            Row(Modifier.fillMaxWidth().height(108.dp)'
scoped = '.background(AppColors.MySectionCard).padding(horizontal = 16.dp)) {\n            Row(Modifier.fillMaxWidth().height(108.dp)'
new = '.background(ProfileCardBg).padding(horizontal = 16.dp)) {\n            Row(Modifier.fillMaxWidth().height(108.dp)'
if old in s:
    s = s.replace(old, new, 1)
elif scoped in s:
    s = s.replace(scoped, new, 1)
elif new not in s:
    raise SystemExit("Profile card anchor not found after profile header patch")

s = s.replace(
'''        AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },
            text = {
                Column {
                    listOf("未设置", "男", "女").forEach { option ->
                        Text(option, Modifier.fillMaxWidth().clickable {''',
'''        AlertDialog(onDismissRequest = { editing = null },
            containerColor = ProfileCardBg, titleContentColor = ProfileText,
            textContentColor = ProfileText, tonalElevation = 0.dp,
            title = { Text("性别", color = ProfileText) },
            text = {
                Column {
                    listOf("未设置", "男", "女").forEach { option ->
                        Text(option, Modifier.fillMaxWidth().clickable {''', 1)
s = s.replace('}.padding(vertical = 14.dp), color = colors.onSurface)', '}.padding(vertical = 14.dp), color = ProfileText)', 1)
s = s.replace('confirmButton = { TextButton(onClick = { editing = null }) { Text("取消") } })',
'''confirmButton = { TextButton(onClick = { editing = null }) { Text("取消", color = ProfileMuted) } })''', 1)

s = s.replace(
'''        AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(), singleLine = editing != "介绍自己",
                maxLines = if (editing == "介绍自己") 5 else 1) },
            confirmButton = { TextButton(onClick = { save() }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } })''',
'''        AlertDialog(onDismissRequest = { editing = null },
            containerColor = ProfileCardBg, titleContentColor = ProfileText,
            textContentColor = ProfileText, tonalElevation = 0.dp,
            title = { Text(editing ?: "", color = ProfileText) },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(), singleLine = editing != "介绍自己",
                maxLines = if (editing == "介绍自己") 5 else 1,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Theme, unfocusedBorderColor = ProfileLine,
                    focusedTextColor = ProfileText, unfocusedTextColor = ProfileText,
                    focusedLabelColor = AppColors.Theme, unfocusedLabelColor = ProfileMuted,
                    cursorColor = AppColors.Theme,
                    focusedContainerColor = ProfileCardBg, unfocusedContainerColor = ProfileCardBg
                )) },
            confirmButton = { TextButton(onClick = { save() }) { Text("保存", color = AppColors.Theme) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消", color = ProfileMuted) } })''', 1)

profile_start = s.index("private fun ProfileInfoRow(")
tail = s[profile_start:]
tail = tail.replace('color = colors.onSurfaceVariant', 'color = ProfileMuted', 1)
tail = tail.replace('color = colors.onSurface,', 'color = ProfileText,', 1)
tail = tail.replace('tint = colors.onSurfaceVariant', 'tint = ProfileMuted', 1)
tail = tail.replace('HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))', 'HorizontalDivider(color = ProfileLine)', 1)
s = s[:profile_start] + tail

s = s.replace('containerColor = AppColors.MySectionCard', 'containerColor = ProfileCardBg')

required = ['private val ProfilePageBg', 'Color(0xFF191919)', 'Color(0xFF1F1F1F)',
            '"profile" -> ProfilePageBg', 'containerColor = ProfileCardBg',
            'focusedContainerColor = ProfileCardBg', 'HorizontalDivider(color = ProfileLine)']
for token in required:
    if token not in s:
        raise SystemExit("Profile palette verification failed: " + token)
if s.count('containerColor = ProfileCardBg') != 2:
    raise SystemExit("Expected exactly two profile dialogs to use #1F1F1F")
source.write_text(s, encoding="utf-8")
print("Verified profile-only palette: system bars/root #191919, card/dialogs #1F1F1F; other My routes unchanged.")
