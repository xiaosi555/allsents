from pathlib import Path
import re

root = Path("source/ShiWanJu-Android/app/src/main")
layout = root / "java/com/shiwanju/app/ui/LayoutScreen.kt"
asset = root / "assets/preview.html"
s = layout.read_text(encoding="utf-8")

# Use the app's outlined Material icon family for all three floating-window entries.
imports = [
    "import androidx.compose.material.icons.outlined.Settings",
    "import androidx.compose.material.icons.outlined.AutoAwesome",
    "import androidx.compose.material.icons.outlined.TextFields",
    "import androidx.compose.ui.graphics.vector.ImageVector",
]
for imp in imports:
    if imp not in s:
        anchor = "import androidx.compose.material.icons.Icons\n"
        if anchor not in s:
            raise SystemExit("Outlined icon import anchor missing")
        s = s.replace(anchor, anchor + imp + "\n", 1)

# Replace the three glyph labels with matching outlined icons.
s = s.replace('EntryIcon("☷", vm.showSettings)', 'EntryIcon(Icons.Outlined.Settings, vm.showSettings)', 1)
s = s.replace('EntryIcon("T", vm.showTitle)', 'EntryIcon(Icons.Outlined.AutoAwesome, vm.showTitle)', 1)
s = s.replace('EntryIcon("文", showInputContent)', 'EntryIcon(Icons.Outlined.TextFields, showInputContent)', 1)

old_icon = '''@Composable
private fun EntryIcon(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (active) AppColors.Theme else AppColors.Panel)
            .border(1.dp, AppColors.Theme.copy(alpha = 0.55f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (active) AppColors.OnTheme else AppColors.Theme, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}'''
new_icon = '''@Composable
private fun EntryIcon(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(if (active) AppColors.Theme else AppColors.Panel)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) AppColors.OnTheme else AppColors.TextMain,
            modifier = Modifier.size(19.dp)
        )
    }
}'''
if old_icon not in s:
    raise SystemExit("EntryIcon implementation did not match expected baseline")
s = s.replace(old_icon, new_icon, 1)

# Remove only the redundant copy-preview action beneath the Random Title window.
title_start = s.find("private fun TitleWindow(")
settings_start = s.find("private fun SettingsWindow(", title_start)
if title_start < 0 or settings_start < 0:
    raise SystemExit("TitleWindow/SettingsWindow boundaries missing")
title = s[title_start:settings_start]
title = title.replace('''        Spacer(Modifier.height(10.dp))
        CopyPreviewButton(vm)
''', "", 1)
# Put the select-all action on the right, theme-filled, without a border.
old_actions = '''        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeChip(if (copied) "已复制" else "复制", true) { if (vm.hasTitle) { clip.setText(AnnotatedString(vm.titleText)); copied = true } }
            ThemeChip("换一个", false) { vm.loadRandomTitle() }
            val ctx = LocalContext.current
            ThemeChip("文章全选", false) {
                showArticleSelectionActions(ctx, vm)
            }
        }'''
new_actions = '''        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeChip(if (copied) "已复制" else "复制", true) { if (vm.hasTitle) { clip.setText(AnnotatedString(vm.titleText)); copied = true } }
            ThemeChip("换一个", false) { vm.loadRandomTitle() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            val ctx = LocalContext.current
            Box(
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(AppColors.Theme)
                    .clickable { showArticleSelectionActions(ctx, vm) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("文章全选", color = AppColors.OnTheme, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }'''
if old_actions not in title:
    raise SystemExit("Random Title action row anchor missing")
title = title.replace(old_actions, new_actions, 1)
s = s[:title_start] + title + s[settings_start:]

# The preview's top edge needs breathing room; keep horizontal padding unchanged.
layout.write_text(s, encoding="utf-8")
h = asset.read_text(encoding="utf-8")
old_css = "#previewArea { box-sizing: border-box; min-height: 100%; width: 100%; padding: 0 15px;"
new_css = "#previewArea { box-sizing: border-box; min-height: 100%; width: 100%; padding: 18px 15px 0;"
if old_css not in h and new_css not in h:
    raise SystemExit("Preview top padding CSS anchor missing")
h = h.replace(old_css, new_css, 1)
asset.write_text(h, encoding="utf-8")

# Hard acceptance checks: no duplicate copy-preview button in TitleWindow, and
# the native Android floating selection action mode remains connected.
check = layout.read_text(encoding="utf-8")
ts = check[check.find("private fun TitleWindow("):check.find("private fun SettingsWindow(")]
if "CopyPreviewButton(vm)" in ts:
    raise SystemExit("Copy preview button still exists in Random Title window")
if 'EntryIcon(Icons.Outlined.Settings' not in check or 'EntryIcon(Icons.Outlined.AutoAwesome' not in check or 'EntryIcon(Icons.Outlined.TextFields' not in check:
    raise SystemExit("Floating entry icons are not using outlined app icons")
if 'background(AppColors.Theme)' not in ts or 'horizontalArrangement = Arrangement.End' not in ts or '文章全选' not in ts:
    raise SystemExit("Right-aligned theme-filled select-all action is missing")
if "activity.startActionMode" not in check or "android.view.ActionMode.TYPE_FLOATING" not in check:
    raise SystemExit("Native Android floating selection action mode was disconnected")
if "padding: 18px 15px 0;" not in h:
    raise SystemExit("Preview top spacing was not applied")
print("Layout floating icons, select-all action, duplicate-copy removal and preview top spacing passed.")
