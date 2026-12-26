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


# My section dark palette: page/system insets and cards/dialogs are distinct.
# Apply after all My/profile/settings patches so later legacy surfaces cannot override it.
def my_dark_surfaces(path, official=False):
    text = path.read_text(encoding="utf-8")
    page = "AppColors.MyBg"
    card = "AppColors.MyCard"
    text_main = "AppColors.MyText"
    text_dim = "AppColors.MyDim"
    if official:
        text = text.replace("Box(Modifier.fillMaxSize().background(Color.White))", "Box(Modifier.fillMaxSize().background(" + page + "))")
        text = text.replace(".systemBarsPadding().background(Color(0xFFF0F0F0))", ".systemBarsPadding().background(" + page + ")")
    # Only neutral legacy colors; preserve explicit semantic/accent/image colors.
    for color in ("0xFFF0F0F0", "0xFFF6F6F6", "0xFF111315"):
        text = text.replace("Color(" + color + ")", page)
    for color in ("0xFFFFFFFF", "0xFFF7F8F9", "0xFF1C2023", "0xFF252A2E"):
        text = text.replace("Color(" + color + ")", card)
    # White surfaces in the official page are headers, profile and article cards.
    if official:
        text = text.replace(".background(Color.White)", ".background(" + card + ")")
        text = text.replace("color = Color(0xFF191919)", "color = " + text_main)
        text = text.replace("color = Color(0xFF171717)", "color = " + text_main)
        text = text.replace("color = Color(0xFF292929)", "color = " + text_dim)
        text = text.replace("color = Color(0xFF202020)", "color = " + text_main)
        text = text.replace("color = Color(0xFFEFEFEF)", "color = AppColors.MyLine")
    # Explicit dialog surfaces prevent Material defaults or light-only colors.
    text = re.sub(r'AlertDialog\\(\\s*', lambda m: m.group(0) + "containerColor = AppColors.MyCard,\\n            ", text)
    path.write_text(text, encoding="utf-8")
    if "0xFFF0F0F0" in text or "0xFFF6F6F6" in text:
        raise SystemExit("Legacy light page surface remains: " + str(path))
    return text

my = my_dark_surfaces(source)
official_path = project / "src/main/java/com/shiwanju/app/ui/OfficialAccountPage.kt"
official = my_dark_surfaces(official_path, official=True)
theme_path = project / "src/main/java/com/shiwanju/app/ui/Theme.kt"
theme = theme_path.read_text(encoding="utf-8")
# Keep the shared palette exact in dark mode and preserve existing light values.
for old, new in (
    ("0xFF111315", "0xFF191919"),
    ("0xFF1C2023", "0xFF1F1F1F"),
    ("0xFF252A2E", "0xFF1F1F1F"),
):
    theme = theme.replace(old, new)
if "0xFF191919" not in theme or "0xFF1F1F1F" not in theme:
    raise SystemExit("Required dark palette missing")
theme_path.write_text(theme, encoding="utf-8")
if ".background(AppColors.MyBg).systemBarsPadding()" not in my:
    raise SystemExit("My root must paint the system inset with the page color")
if "containerColor = AppColors.MyCard" not in my:
    raise SystemExit("My dialogs must use the card surface")
print("My dark surfaces: #191919 page/system bars, #1F1F1F cards/dialogs; light mode retained.")
