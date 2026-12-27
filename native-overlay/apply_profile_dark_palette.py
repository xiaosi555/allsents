#!/usr/bin/env python3
"""Restore My > Personal information in the deploy source and scope its palette."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"
my_file = UI / "MyScreens.kt"
profile_file = UI / "PersonalInfoPage.kt"
template = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/PersonalInfoPage.kt"

my = my_file.read_text(encoding="utf-8")
if not template.is_file():
    raise SystemExit("PersonalInfoPage overlay template is missing")
page = template.read_text(encoding="utf-8")
profile_file.write_text(page, encoding="utf-8")

# Route-specific status/navigation safe-area color. The profile colors are
# declared in PersonalInfoPage.kt and are not shared with other My routes.
old_system = 'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg)'
new_system = 'PageSystemBarAppearance(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg })'
if old_system in my:
    my = my.replace(old_system, new_system, 1)
elif 'PageSystemBarAppearance(when (route)' in my:
    # Preserve the official-account exception while adding the profile route.
    line = re.search(r'PageSystemBarAppearance\(when \(route\) \{[^\n]+\)', my)
    if line and '"profile" -> ProfilePageBg' not in line.group(0):
        replacement = line.group(0).replace('else -> AppColors.MyBg', '"profile" -> ProfilePageBg; else -> AppColors.MyBg')
        my = my[:line.start()] + replacement + my[line.end():]
elif 'PageSystemBarAppearance(' not in my:
    raise SystemExit("MyScreen PageSystemBarAppearance anchor missing")

# Page title.
if '"profile" -> "个人信息"' not in my:
    title = re.search(r'val title = when \(route\) \{', my)
    if not title:
        raise SystemExit("MyScreen title route anchor missing")
    my = my[:title.end()] + ' "profile" -> "个人信息";' + my[title.end():]

# Page root background: inspect the root expression itself. Do not search the
# entire file: ProfilePageBg may already occur in PageSystemBarAppearance above.
root_pattern = r'Column\(Modifier\.fillMaxSize\(\)\.background\(when \(route\) \{[^\n]+?\}\)\.systemBarsPadding\(\)\)'
root = re.search(root_pattern, my)
if root:
    original = root.group(0)
    if '"profile" -> ProfilePageBg' not in original:
        if 'else -> AppColors.MyBg' not in original:
            raise SystemExit("MyScreen root background has no safe profile insertion point")
        updated = original.replace('else -> AppColors.MyBg', '"profile" -> ProfilePageBg; else -> AppColors.MyBg', 1)
        my = my[:root.start()] + updated + my[root.end():]
else:
    old_root = 'Column(Modifier.fillMaxSize().background(if (route == "official") Color(0xFFF0F0F0) else AppColors.MyBg).systemBarsPadding())'
    new_root = 'Column(Modifier.fillMaxSize().background(when (route) { "official" -> Color(0xFFF0F0F0); "profile" -> ProfilePageBg; else -> AppColors.MyBg }).systemBarsPadding())'
    if old_root in my:
        my = my.replace(old_root, new_root, 1)
    else:
        raise SystemExit("MyScreen root Column/systemBarsPadding anchor missing")
# Actual page route.
if '"profile" -> PersonalInfoPage()' not in my:
    route_anchor = '"backup" -> BackupPage(vm)'
    if route_anchor not in my:
        raise SystemExit("MyScreen route insertion anchor missing")
    my = my.replace(route_anchor, route_anchor + '\n                "profile" -> PersonalInfoPage()', 1)

# The deployed archive also omitted the profile entry in My home. Restore its
# established avatar/title header only when no equivalent header is present.
if 'ProfileHomeHeader(' not in my and 'PersonalInfoHeader(' not in my:
    home = re.search(r'(private fun HomePage\(vm: AppViewModel, go: \(String\) -> Unit\) = Page \{)', my)
    if not home:
        raise SystemExit("HomePage insertion anchor missing")
    my = my[:home.end()] + '\n    ProfileHomeHeader(onProfile = { go("profile") }, onSettings = { go("settings") })' + my[home.end():]

my_file.write_text(my, encoding="utf-8")

# Verify both the route and page-level palette before allowing the build to continue.
check = my_file.read_text(encoding="utf-8")
for token in ['"profile" -> PersonalInfoPage()', '"profile" -> "个人信息"', 'PageSystemBarAppearance']:
    if token not in check:
        raise SystemExit(f"Profile route verification failed: {token}")
root_check = re.search(root_pattern, check)
if not root_check or '"profile" -> ProfilePageBg' not in root_check.group(0):
    raise SystemExit("Profile root container is not using ProfilePageBg for system-bar safe areas")
if 'else -> AppColors.MyBg' not in root_check.group(0):
    raise SystemExit("Profile root palette must remain isolated from other My routes")
for token in ['Color(0xFF191919)', 'Color(0xFF1F1F1F)', 'containerColor = ProfileCardBg', 'focusedContainerColor = ProfileCardBg', 'unfocusedContainerColor = ProfileCardBg']:
    if token not in page:
        raise SystemExit(f"Profile palette verification failed: {token}")
print("Restored My profile entry + route + standalone PersonalInfoPage. Profile dark palette: page/safe areas #191919, card/dialogs #1F1F1F; other My routes unchanged.")
