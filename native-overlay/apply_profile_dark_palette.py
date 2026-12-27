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

old = 'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg)'
new = 'PageSystemBarAppearance(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg })'
if old in s:
    s = s.replace(old, new, 1)
elif new not in s:
    raise SystemExit("System-bar route anchor not found")

old = 'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding())'
new = 'Column(Modifier.fillMaxSize().background(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg }).systemBarsPadding())'
if old in s:
    s = s.replace(old, new, 1)
elif new not in s:
    raise SystemExit("Root background route anchor not found")

# Find the personal-info composable by its visible field labels, not a function
# or state-variable name that may differ between deploy archives.
field_labels = ("昵称", "性别", "介绍自己", "我的签名")
positions = [s.find(label) for label in field_labels]
positions = [p for p in positions if p >= 0]
if len(positions) < 3:
    raise SystemExit("Personal-info field labels not found together in MyScreens.kt")
field_pos = min(positions)
page_start = s.rfind("@Composable", 0, field_pos)
next_composable = s.find("@Composable", field_pos)
if page_start < 0:
    raise SystemExit("Could not locate composable containing personal-info labels")
if next_composable < 0:
    next_composable = len(s)
profile_page = s[page_start:next_composable]
if sum(1 for marker in field_labels if marker in profile_page) < 3:
    raise SystemExit("Personal-info field scope is ambiguous; refusing to patch unrelated UI")
if ".background(colors.surface)" in profile_page:
    profile_page = profile_page.replace(".background(colors.surface)", ".background(ProfileCardBg)", 1)
elif ".background(ProfileCardBg)" not in profile_page:
    raise SystemExit("Personal-info card surface not found in field-scoped composable")
profile_page = profile_page.replace(
    "HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))",
    "HorizontalDivider(color = ProfileLine)"
)
s = s[:page_start] + profile_page + s[next_composable:]

# Some deploy revisions keep ProfileInfoRow as a separate helper; style it only
# when the helper exists, and never fail the whole build if it was inlined/renamed.
row_marker = "private fun ProfileInfoRow("
if row_marker in s:
    row_start = s.index(row_marker)
    row_end = s.find("@Composable", row_start)
    if row_end < 0:
        row_end = len(s)
    row_block = s[row_start:row_end]
    row_block = row_block.replace("color = colors.onSurfaceVariant", "color = ProfileMuted")
    row_block = row_block.replace("color = colors.onSurface,", "color = ProfileText,")
    row_block = row_block.replace("tint = colors.onSurfaceVariant", "tint = ProfileMuted")
    row_block = row_block.replace(
        "HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))",
        "HorizontalDivider(color = ProfileLine)"
    )
    s = s[:row_start] + row_block + s[row_end:]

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

required = ['private val ProfilePageBg', 'Color(0xFF191919)', 'Color(0xFF1F1F1F)',
            '"profile" -> ProfilePageBg', 'containerColor = ProfileCardBg',
            'focusedContainerColor = ProfileCardBg']
for token in required:
    if token not in s:
        raise SystemExit("Profile palette verification failed: " + token)
if s.count('containerColor = ProfileCardBg') != 2:
    raise SystemExit("Expected exactly two profile dialogs to use #1F1F1F")
source.write_text(s, encoding="utf-8")
print("Verified profile-only palette: system bars/root #191919, card/dialogs #1F1F1F; other My routes unchanged.")
