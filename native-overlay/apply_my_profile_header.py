#!/usr/bin/env python3
from pathlib import Path
import re
import shutil

root = Path(__file__).resolve().parents[1]
project = root / "source/ShiWanJu-Android/app"
source = project / "src/main/java/com/shiwanju/app/ui/MyScreens.kt"
s = source.read_text(encoding="utf-8")

# Identify the existing navigation lambda from the injected profile header.
header_call = re.search(
    r'(?m)^([ \t]*)PersonalInfoHeader\s*\{\s*([A-Za-z_][A-Za-z0-9_]*)\("profile"\)\s*\}\s*$',
    s
)
if not header_call:
    raise SystemExit("PersonalInfoHeader invocation not found; cannot safely move settings action")
indent, navigate = header_call.group(1), header_call.group(2)
s = (s[:header_call.start()] +
     indent + 'PersonalInfoHeader(onProfile = { ' + navigate +
     '("profile") }, onSettings = { ' + navigate + '("settings") })' +
     s[header_call.end():])

# Remove the old settings card; its route is now opened by the top-right icon.
s, settings_count = re.subn(
    r'(?m)^[ \t]*ListRow\(\s*"设置"\s*,\s*"主题颜色"\s*\)\s*\{\s*' +
    re.escape(navigate) + r'\("settings"\)\s*\}\s*\n?',
    "",
    s,
    count=1
)
if settings_count != 1:
    raise SystemExit("Expected exactly one My-page settings row, found " + str(settings_count))

new_header = """
@Composable
private fun PersonalInfoHeader(onProfile: () -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onProfile)
                .padding(start = 20.dp, end = 56.dp, top = 34.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = OFFICIAL_AVATAR,
                contentDescription = "拾万句头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(88.dp).clip(CircleShape)
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    "拾万句",
                    color = colors.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    "一句两句拾万句",
                    color = colors.onSurfaceVariant,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onSettings,
            modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.personal_settings),
                contentDescription = "设置",
                tint = colors.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
"""
header_pattern = (
    r'@Composable\s+private fun PersonalInfoHeader\(onClick: \(\) -> Unit\)\s*\{'
    r'.*?\n\}\s*(?=@Composable\s+private fun PersonalInfoPage\(\))'
)
s, header_count = re.subn(header_pattern, new_header.strip() + "\n\n", s, count=1, flags=re.S)
if header_count != 1:
    raise SystemExit("Expected one PersonalInfoHeader implementation, found " + str(header_count))

# Remove imports that were only used by the retired star/favorite decoration.
s = s.replace("import androidx.compose.material.icons.rounded.Star\n", "")

# Nickname remains a plain editable row: no trailing arrow.
if 'ProfileInfoRow("昵称", nickname)' not in s:
    raise SystemExit("Nickname row changed unexpectedly; refusing to guess")
if 'ListRow("设置"' in s:
    raise SystemExit("Old settings row still exists after patch")
if 'PersonalInfoHeader(onProfile = {' not in s or 'onSettings = {' not in s:
    raise SystemExit("Header navigation was not wired to profile and settings")
if 'Icons.Rounded.Star' in s or 'Text(" ›"' in s:
    raise SystemExit("Legacy favorite/title arrow still present")

source.write_text(s, encoding="utf-8")
resource = project / "src/main/res/drawable/personal_settings.xml"
resource.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "native-overlay/app/src/main/res/drawable/personal_settings.xml", resource)
print("My page updated: no profile favorite/chevrons, settings moved to 24dp theme-tinted SVG icon.")


# Final My-section dark surface pass. Never rewrite the shared palette globally.
theme_path = project / "src/main/java/com/shiwanju/app/ui/Theme.kt"
theme = theme_path.read_text(encoding="utf-8")
anchor = "private var darkAppearance by mutableStateOf(true)"
if anchor not in theme:
    raise SystemExit("Cannot locate app appearance state")
if "val MySectionDark: Boolean" not in theme:
    theme = theme.replace(anchor, anchor + "\n    val MySectionDark: Boolean get() = darkAppearance", 1)
theme_path.write_text(theme, encoding="utf-8")

def surface(path, official=False):
    text = path.read_text(encoding="utf-8")
    # Explicit legacy neutral backgrounds only; light values stay byte-for-byte equivalent.
    pages = ("0xFFF0F0F0", "0xFFF6F6F6", "0xFF111315")
    cards = ("0xFFFFFFFF", "0xFFF7F8F9", "0xFF1C2023", "0xFF252A2E")
    for value in pages + cards:
        token = "Color(" + value + ")"
        replacement = "(if (AppColors.MySectionDark) Color(0xFF191919) else " + token + ")" if value in pages else "(if (AppColors.MySectionDark) Color(0xFF1F1F1F) else " + token + ")"
        # Restrict replacements to surface arguments, not text, icons or artwork.
        text = re.sub(r'(\.background\(\s*)' + re.escape(token), lambda m: m.group(1) + replacement, text)
        text = re.sub(r'(\bcontainerColor\s*=\s*)' + re.escape(token), lambda m: m.group(1) + replacement, text)
    # Paint the page before inset padding, not only the content inside it.
    text = text.replace(".systemBarsPadding().background(", ".background(" + "if (AppColors.MySectionDark) Color(0xFF191919) else AppColors.MyBg).systemBarsPadding().background(")
    # Explicit Material dialog container in dark mode; light uses original Material surface.
    text = re.sub(r'\bAlertDialog\(\s*(?!containerColor\s*=)', 'AlertDialog(\n            containerColor = if (AppColors.MySectionDark) Color(0xFF1F1F1F) else MaterialTheme.colorScheme.surface,\n            ', text)
    # Explicit white background only on official-page card surfaces.
    if official:
        text = text.replace(".background(Color.White)", ".background(if (AppColors.MySectionDark) Color(0xFF1F1F1F) else Color.White)")
        text = text.replace("Box(Modifier.fillMaxSize().background(Color.White))", "Box(Modifier.fillMaxSize().background(if (AppColors.MySectionDark) Color(0xFF191919) else Color.White))")
    path.write_text(text, encoding="utf-8")

surface(source)
official_path = project / "src/main/java/com/shiwanju/app/ui/OfficialAccountPage.kt"
if official_path.exists():
    surface(official_path, official=True)
print("My dark neutral surfaces patched with appearance-aware page/card/dialog colors; light values preserved.")
