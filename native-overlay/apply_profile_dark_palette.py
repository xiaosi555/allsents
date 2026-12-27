#!/usr/bin/env python3
"""Apply the requested dark palette only to My > Personal information."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
project = root / "source/ShiWanJu-Android/app/src/main/java"
my_file = project / "com/shiwanju/app/ui/MyScreens.kt"
my_text = my_file.read_text(encoding="utf-8")

anchor = "/** 「我的」：首页 / 账号 / 文案 / 版式 / 更多 / 备份。浅色，选中态一律用主题色填充。 */"
palette = """/** 仅用于「我的 - 个人信息」及其弹窗；不污染其他「我的」子页面。 */
private val ProfilePageBg: Color get() = if (AppColors.IsDark) Color(0xFF191919) else AppColors.MyBg
private val ProfileCardBg: Color get() = if (AppColors.IsDark) Color(0xFF1F1F1F) else AppColors.MyCard
private val ProfileLine: Color get() = if (AppColors.IsDark) Color(0xFF343434) else AppColors.MyLine
private val ProfileText: Color get() = AppColors.MyText
private val ProfileMuted: Color get() = AppColors.MyDim

"""
if "private val ProfilePageBg" not in my_text:
    if anchor not in my_text:
        raise SystemExit("MyScreen anchor not found")
    my_text = my_text.replace(anchor, palette + anchor, 1)

old = 'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg)'
new = 'PageSystemBarAppearance(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg })'
if old in my_text:
    my_text = my_text.replace(old, new, 1)
elif new not in my_text:
    raise SystemExit("System-bar route anchor not found")

old = 'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding())'
new = 'Column(Modifier.fillMaxSize().background(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg }).systemBarsPadding())'
if old in my_text:
    my_text = my_text.replace(old, new, 1)
elif new not in my_text:
    raise SystemExit("Root background route anchor not found")

# Locate the profile content by visible labels anywhere in the deployed Android project.
labels = ("昵称", "性别", "介绍自己", "我的签名")
android_root = root / "source/ShiWanJu-Android"
candidates = []
diagnostics = []
for path in android_root.rglob("*.kt"):
    try:
        body = path.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    count = sum(1 for label in labels if label in body)
    if count >= 3:
        candidates.append((count, path, body))
    if any(word in body for word in ("Profile", "profile", "Personal", "personal", "nickname", "gender")):
        hits = [line.strip() for line in body.splitlines() if any(word in line for word in ("Profile", "profile", "Personal", "personal", "nickname", "gender"))]
        diagnostics.append((path, hits[:5]))
if not candidates:
    print("Profile source diagnostic candidates:")
    for path, hits in diagnostics[:40]:
        print(f"{path.relative_to(android_root)}: {' | '.join(hits)}")
    print("MyScreens route implementation:")
    my_lines = my_text.splitlines()
    for number in range(55, min(105, len(my_lines))):
        print(f"MyScreens.kt:{number + 1}: {my_lines[number].strip()}")
    print("MyScreens composable declarations:")
    for number, line in enumerate(my_lines, 1):
        if "@Composable" in line or line.lstrip().startswith(("fun ", "private fun ")):
            print(f"MyScreens.kt:{number}: {line.strip()}")
    raise SystemExit("Could not find a Kotlin source containing the personal-info field labels")
candidates.sort(key=lambda item: (item[0], item[1] == my_file), reverse=True)
_, profile_file, profile_text = candidates[0]

# Find the smallest @Composable scope containing at least three of the four labels.
starts = []
pos = 0
while True:
    pos = profile_text.find("@Composable", pos)
    if pos < 0:
        break
    starts.append(pos)
    pos += len("@Composable")
scopes = []
for index, begin in enumerate(starts):
    finish = starts[index + 1] if index + 1 < len(starts) else len(profile_text)
    section = profile_text[begin:finish]
    score = sum(1 for label in labels if label in section)
    if score >= 3:
        scopes.append((score, begin, finish, section))
if not scopes:
    raise SystemExit("Personal-info labels were not found together in one composable")
scopes.sort(key=lambda item: (item[0], -len(item[3])), reverse=True)
_, begin, finish, profile_page = scopes[0]

if ".background(colors.surface)" in profile_page:
    profile_page = profile_page.replace(".background(colors.surface)", ".background(ProfileCardBg)", 1)
elif ".background(ProfileCardBg)" not in profile_page:
    raise SystemExit("Personal-info card surface not found in the identified composable")
profile_page = profile_page.replace(
    "HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))",
    "HorizontalDivider(color = ProfileLine)"
)
profile_text = profile_text[:begin] + profile_page + profile_text[finish:]

# Explicitly style the two profile dialogs, including their text-field surfaces.
profile_text = profile_text.replace(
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
profile_text = profile_text.replace(
    '}.padding(vertical = 14.dp), color = colors.onSurface)',
    '}.padding(vertical = 14.dp), color = ProfileText)', 1)
profile_text = profile_text.replace(
    'confirmButton = { TextButton(onClick = { editing = null }) { Text("取消") } })',
    'confirmButton = { TextButton(onClick = { editing = null }) { Text("取消", color = ProfileMuted) } })', 1)

profile_text = profile_text.replace(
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

# If the row helper is external to the page composable, style only that helper.
row_marker = "private fun ProfileInfoRow("
if row_marker in profile_text:
    row_start = profile_text.index(row_marker)
    row_end = profile_text.find("@Composable", row_start)
    if row_end < 0:
        row_end = len(profile_text)
    row_block = profile_text[row_start:row_end]
    row_block = row_block.replace("color = colors.onSurfaceVariant", "color = ProfileMuted")
    row_block = row_block.replace("color = colors.onSurface,", "color = ProfileText,")
    row_block = row_block.replace("tint = colors.onSurfaceVariant", "tint = ProfileMuted")
    row_block = row_block.replace(
        "HorizontalDivider(color = colors.outlineVariant.copy(alpha = .45f))",
        "HorizontalDivider(color = ProfileLine)"
    )
    profile_text = profile_text[:row_start] + row_block + profile_text[row_end:]

required = ("containerColor = ProfileCardBg", "focusedContainerColor = ProfileCardBg",
            "Color(0xFF191919)", "Color(0xFF1F1F1F)")
for token in required:
    if token not in my_text + profile_text:
        raise SystemExit("Profile palette verification failed: " + token)
if profile_text.count("containerColor = ProfileCardBg") != 2:
    raise SystemExit("Expected exactly two profile dialogs to use #1F1F1F")

if profile_file == my_file:
    # Both route shell and profile content live in the same source file.
    if "private val ProfilePageBg" not in profile_text:
        if anchor not in profile_text:
            raise SystemExit("MyScreen anchor missing while merging profile changes")
        profile_text = profile_text.replace(anchor, palette + anchor, 1)
    if old in profile_text:
        profile_text = profile_text.replace(old, new, 1)
    elif new not in profile_text:
        raise SystemExit("System-bar route anchor missing while merging profile changes")
    old_root = 'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding())'
    new_root = 'Column(Modifier.fillMaxSize().background(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg }).systemBarsPadding())'
    if old_root in profile_text:
        profile_text = profile_text.replace(old_root, new_root, 1)
    elif new_root not in profile_text:
        raise SystemExit("Root background anchor missing while merging profile changes")
    my_file.write_text(profile_text, encoding="utf-8")
else:
    my_file.write_text(my_text, encoding="utf-8")
    profile_file.write_text(profile_text, encoding="utf-8")
print(f"Verified profile-only palette in {profile_file.name}: page/system areas #191919, card/dialogs #1F1F1F.")
