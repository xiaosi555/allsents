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


# Scoped dark palette for the My root and shared My screens.
theme_path = project / "src/main/java/com/shiwanju/app/ui/Theme.kt"
theme = theme_path.read_text(encoding="utf-8")
anchor = "    val MyCard: Color get() = if (darkAppearance) Color(0xFF1C2023) else Color(0xFFFFFFFF)"
if theme.count(anchor) != 1:
    raise SystemExit("Expected exactly one baseline MyCard definition")
theme = theme.replace(anchor, anchor + """
    val MySectionBg: Color get() = if (darkAppearance) Color(0xFF191919) else MyBg
    val MySectionCard: Color get() = if (darkAppearance) Color(0xFF1F1F1F) else MyCard""", 1)
theme_path.write_text(theme, encoding="utf-8")

s = s.replace("AppColors.MyBg", "AppColors.MySectionBg")
s = s.replace("AppColors.MyCard", "AppColors.MySectionCard")
# Normalize the page-owned system-bar call regardless of which earlier
# safe-area patch inserted it. The previous exact anchor was order-dependent.
system_bar = 'PageSystemBarAppearance(if (route == "official") Color(0xFFF0F0F0) else AppColors.MySectionBg)'
system_bar_pattern = re.compile(r'(?m)^([ \\t]*)PageSystemBarAppearance\\([^\\n]*\\)[ \\t]*
source.write_text(s, encoding="utf-8")

home_path = project / "src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt"
home = home_path.read_text(encoding="utf-8")
def exact(old, new):
    global home
    if home.count(old) != 1:
        raise SystemExit("Expected exactly one HomeHub anchor: " + old)
    home = home.replace(old, new, 1)

exact("val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme",
      "val topStatusSurface = if (isMySection) AppColors.MySectionBg else if (collapseProgress >= 0.5f) AppColors.MyBg else activeTheme")
exact("Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {",
      "Column(Modifier.fillMaxSize().background(if (isMySection) AppColors.MySectionBg else AppColors.MyBg)) {")
exact("Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(52.dp)",
      "Modifier.fillMaxWidth().background(if (isMySection) AppColors.MySectionBg else AppColors.MyCard).navigationBarsPadding().height(52.dp)")
home_path.write_text(home, encoding="utf-8")
print("My scoped dark palette: root, shared My screens and bottom inset.")

# Personal information: profile card and its two edit dialogs only.
start = s.index("private fun PersonalInfoPage()")
end = s.index("private fun ProfileInfoRow(", start)
profile = s[start:end]
def profile_once(old, new, expected=1):
    global profile
    if profile.count(old) != expected:
        raise SystemExit("PersonalInfoPage anchor mismatch: " + old)
    profile = profile.replace(old, new)
profile_once(".background(colors.surface).padding(horizontal = 16.dp)",
             ".background(AppColors.MySectionCard).padding(horizontal = 16.dp)")
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text("性别") },')
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text(editing ?: "") },')
s = s[:start] + profile + s[end:]
source.write_text(s, encoding="utf-8")
print("Personal information profile card and edit dialogs use scoped dark card color.")
)
matches = list(system_bar_pattern.finditer(s))
route_anchor = re.search(r'(?m)^([ \\t]*)val route = routeStack\\.last\\(\\)[ \\t]*
source.write_text(s, encoding="utf-8")

home_path = project / "src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt"
home = home_path.read_text(encoding="utf-8")
def exact(old, new):
    global home
    if home.count(old) != 1:
        raise SystemExit("Expected exactly one HomeHub anchor: " + old)
    home = home.replace(old, new, 1)

exact("val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme",
      "val topStatusSurface = if (isMySection) AppColors.MySectionBg else if (collapseProgress >= 0.5f) AppColors.MyBg else activeTheme")
exact("Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {",
      "Column(Modifier.fillMaxSize().background(if (isMySection) AppColors.MySectionBg else AppColors.MyBg)) {")
exact("Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(52.dp)",
      "Modifier.fillMaxWidth().background(if (isMySection) AppColors.MySectionBg else AppColors.MyCard).navigationBarsPadding().height(52.dp)")
home_path.write_text(home, encoding="utf-8")
print("My scoped dark palette: root, shared My screens and bottom inset.")

# Personal information: profile card and its two edit dialogs only.
start = s.index("private fun PersonalInfoPage()")
end = s.index("private fun ProfileInfoRow(", start)
profile = s[start:end]
def profile_once(old, new, expected=1):
    global profile
    if profile.count(old) != expected:
        raise SystemExit("PersonalInfoPage anchor mismatch: " + old)
    profile = profile.replace(old, new)
profile_once(".background(colors.surface).padding(horizontal = 16.dp)",
             ".background(AppColors.MySectionCard).padding(horizontal = 16.dp)")
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text("性别") },')
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text(editing ?: "") },')
s = s[:start] + profile + s[end:]
source.write_text(s, encoding="utf-8")
print("Personal information profile card and edit dialogs use scoped dark card color.")
, s)
if not route_anchor:
    raise SystemExit("My route state missing while normalizing system-bar call")
indent = route_anchor.group(1)
if matches:
    s = system_bar_pattern.sub("", s)
    route_anchor = re.search(r'(?m)^([ \\t]*)val route = routeStack\\.last\\(\\)[ \\t]*
source.write_text(s, encoding="utf-8")

home_path = project / "src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt"
home = home_path.read_text(encoding="utf-8")
def exact(old, new):
    global home
    if home.count(old) != 1:
        raise SystemExit("Expected exactly one HomeHub anchor: " + old)
    home = home.replace(old, new, 1)

exact("val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme",
      "val topStatusSurface = if (isMySection) AppColors.MySectionBg else if (collapseProgress >= 0.5f) AppColors.MyBg else activeTheme")
exact("Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {",
      "Column(Modifier.fillMaxSize().background(if (isMySection) AppColors.MySectionBg else AppColors.MyBg)) {")
exact("Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(52.dp)",
      "Modifier.fillMaxWidth().background(if (isMySection) AppColors.MySectionBg else AppColors.MyCard).navigationBarsPadding().height(52.dp)")
home_path.write_text(home, encoding="utf-8")
print("My scoped dark palette: root, shared My screens and bottom inset.")

# Personal information: profile card and its two edit dialogs only.
start = s.index("private fun PersonalInfoPage()")
end = s.index("private fun ProfileInfoRow(", start)
profile = s[start:end]
def profile_once(old, new, expected=1):
    global profile
    if profile.count(old) != expected:
        raise SystemExit("PersonalInfoPage anchor mismatch: " + old)
    profile = profile.replace(old, new)
profile_once(".background(colors.surface).padding(horizontal = 16.dp)",
             ".background(AppColors.MySectionCard).padding(horizontal = 16.dp)")
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text("性别") },')
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text(editing ?: "") },')
s = s[:start] + profile + s[end:]
source.write_text(s, encoding="utf-8")
print("Personal information profile card and edit dialogs use scoped dark card color.")
, s)
    s = s[:route_anchor.end()] + "\\n" + indent + system_bar + s[route_anchor.end():]
else:
    s = s[:route_anchor.end()] + "\\n" + indent + system_bar + s[route_anchor.end():]
source.write_text(s, encoding="utf-8")

home_path = project / "src/main/java/com/shiwanju/app/ui/HomeHubScreen.kt"
home = home_path.read_text(encoding="utf-8")
def exact(old, new):
    global home
    if home.count(old) != 1:
        raise SystemExit("Expected exactly one HomeHub anchor: " + old)
    home = home.replace(old, new, 1)

exact("val topStatusSurface = if (isMySection || collapseProgress >= 0.5f) AppColors.MyBg else activeTheme",
      "val topStatusSurface = if (isMySection) AppColors.MySectionBg else if (collapseProgress >= 0.5f) AppColors.MyBg else activeTheme")
exact("Column(Modifier.fillMaxSize().background(AppColors.MyBg)) {",
      "Column(Modifier.fillMaxSize().background(if (isMySection) AppColors.MySectionBg else AppColors.MyBg)) {")
exact("Modifier.fillMaxWidth().background(AppColors.MyCard).navigationBarsPadding().height(52.dp)",
      "Modifier.fillMaxWidth().background(if (isMySection) AppColors.MySectionBg else AppColors.MyCard).navigationBarsPadding().height(52.dp)")
home_path.write_text(home, encoding="utf-8")
print("My scoped dark palette: root, shared My screens and bottom inset.")

# Personal information: profile card and its two edit dialogs only.
start = s.index("private fun PersonalInfoPage()")
end = s.index("private fun ProfileInfoRow(", start)
profile = s[start:end]
def profile_once(old, new, expected=1):
    global profile
    if profile.count(old) != expected:
        raise SystemExit("PersonalInfoPage anchor mismatch: " + old)
    profile = profile.replace(old, new)
profile_once(".background(colors.surface).padding(horizontal = 16.dp)",
             ".background(AppColors.MySectionCard).padding(horizontal = 16.dp)")
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text("性别") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text("性别") },')
profile_once('AlertDialog(onDismissRequest = { editing = null }, title = { Text(editing ?: "") },',
             'AlertDialog(onDismissRequest = { editing = null }, containerColor = AppColors.MySectionCard, title = { Text(editing ?: "") },')
s = s[:start] + profile + s[end:]
source.write_text(s, encoding="utf-8")
print("Personal information profile card and edit dialogs use scoped dark card color.")
