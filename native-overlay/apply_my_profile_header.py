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
    val profileAvatar = rememberProfileValue("avatar")
    val profileName = rememberProfileValue("nickname").ifBlank { "拾万句" }
    val profileSignature = rememberProfileValue("signature").ifBlank { "一句两句拾万句" }
    val profileNeutral = if (colors.background.red < 0.5f) Color.White else Color.Black
    val profileHint = if (colors.background.red < 0.5f) Color(0xFF858585) else Color(0xFF8C8C8C)
    val profileIconTint = profileNeutral.copy(alpha = 0.60f)
    Column(Modifier.fillMaxWidth()) {
        // Match the homepage search control: 32dp target, 16dp right inset,
        // and a 28dp center offset below the content's status-bar inset.
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.personal_settings),
                    contentDescription = "设置",
                    tint = profileIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        // Keep the profile content in its own row below the settings row.
        // This prevents the avatar/name block from occupying the search/settings line.
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onProfile)
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PersonalProfileAvatar(profileAvatar, 88.dp)
            val profilePrimary = if (colors.background.red < 0.5f) Color.White else colors.onBackground
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    profileName,
                    color = profilePrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    profileSignature,
                    color = profileHint,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = profileIconTint,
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
if 'Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp)' not in s:
    raise SystemExit("Settings row must match homepage search control geometry")
if 'Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onSettings)' not in s:
    raise SystemExit("Settings control must use the homepage search 32dp center target")
if 'PersonalProfileAvatar(profileAvatar, 88.dp)' not in s or 'profileSignature' not in s:
    raise SystemExit("Shared profile values missing")
if '.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp)' not in s:
    raise SystemExit("Profile block must be positioned below the independent settings row")
if 'Icons.Rounded.Star' in s or 'Text(" ›"' in s:
    raise SystemExit("Legacy favorite/title arrow still present")

source.write_text(s, encoding="utf-8")
resource = project / "src/main/res/drawable/personal_settings.xml"
resource.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "native-overlay/app/src/main/res/drawable/personal_settings.xml", resource)
print("My page updated: no profile favorite/chevrons, settings moved to 24dp theme-tinted SVG icon.")
