#!/usr/bin/env python3
from pathlib import Path

root = Path('.')
base = root / 'source/ShiWanJu-Android/app/src/main'
layout = base / 'java/com/shiwanju/app/ui/LayoutScreen.kt'
preview = base / 'assets/preview.html'
s = layout.read_text(encoding='utf-8')

# Use the app's shared 24dp linear icon library for the three floating entries.
for old, new in [
    ('EntryIcon("☷", vm.showSettings)', 'EntryIcon("设置", vm.showSettings)'),
    ('EntryIcon("T", vm.showTitle)', 'EntryIcon("标题", vm.showTitle)'),
    ('EntryIcon("文", showInputContent)', 'EntryIcon("文案", showInputContent)'),
]:
    if old not in s:
        raise SystemExit(f'Missing floating entry anchor: {old}')
    s = s.replace(old, new, 1)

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
private fun EntryIcon(kind: String, active: Boolean, onClick: () -> Unit) {
    val tint = if (active) AppColors.OnTheme else AppColors.Theme
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            .background(if (active) AppColors.Theme else AppColors.Panel)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        XingtuV4DockIcon(kind, tint, Modifier.size(19.dp))
    }
}'''
if old_icon not in s:
    raise SystemExit('EntryIcon function anchor missing')
s = s.replace(old_icon, new_icon, 1)

# Remove only the duplicate copy-preview button in the Random Title window.
old_title_tail = '''        Spacer(Modifier.height(10.dp))
        CopyPreviewButton(vm)
    }
}

@Composable
private fun SettingsWindow'''
new_title_tail = '''    }
}

@Composable
private fun SettingsWindow'''
if old_title_tail not in s:
    raise SystemExit('Random Title copy button anchor missing')
s = s.replace(old_title_tail, new_title_tail, 1)

# Right-align the article select action; use solid theme fill and no border.
old_select = '''            ThemeChip("文章全选", false) {
                showArticleSelectionActions(ctx, vm)
            }'''
new_select = '''            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(AppColors.Theme)
                        .clickable { showArticleSelectionActions(ctx, vm) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("文章全选", color = AppColors.OnTheme, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }'''
if old_select not in s:
    raise SystemExit('Article select button anchor missing')
s = s.replace(old_select, new_select, 1)

# Select the full rendered preview without switching it into editable mode.
# The floating ActionMode below is rendered by Android's native contextual UI.
old_js = '''            root.setAttribute('contenteditable', 'true');
            root.style.webkitUserSelect = 'text';
            root.style.userSelect = 'text';
            var selection = window.getSelection();'''
new_js = '''            root.classList.add('selection-mode');
            var selection = window.getSelection();'''
if old_js not in s:
    raise SystemExit('Article selection JS anchor missing')
s = s.replace(old_js, new_js, 1)
old_destroy = '''                override fun onDestroyActionMode(mode: android.view.ActionMode) {}
            }, android.view.ActionMode.TYPE_FLOATING)'''
new_destroy = '''                override fun onDestroyActionMode(mode: android.view.ActionMode) {
                    vm.js?.invoke("document.getElementById('previewArea')?.classList.remove('selection-mode')")
                }
            }, android.view.ActionMode.TYPE_FLOATING)'''
if old_destroy not in s:
    raise SystemExit('ActionMode destroy anchor missing')
s = s.replace(old_destroy, new_destroy, 1)

layout.write_text(s, encoding='utf-8')

css = preview.read_text(encoding='utf-8')
old_css = '  #previewArea.editing, #previewArea.editing * { -webkit-user-select: text !important; user-select: text !important; }'
new_css = old_css + '\n  #previewArea.selection-mode, #previewArea.selection-mode * { -webkit-user-select: text !important; user-select: text !important; }'
if old_css not in css:
    raise SystemExit('Preview selection CSS anchor missing')
if '#previewArea.selection-mode' not in css:
    css = css.replace(old_css, new_css, 1)

# Add top breathing room without changing the existing horizontal inset.
old_padding = 'padding: 0 15px; background: #fff; display: flex;'
new_padding = 'padding: 16px 15px 0; background: #fff; display: flex;'
if old_padding not in css:
    raise SystemExit('Preview top padding anchor missing')
css = css.replace(old_padding, new_padding, 1)
preview.write_text(css, encoding='utf-8')

print('Layout floating icons, title-window copy removal, native floating selection action, and preview top spacing patched.')
