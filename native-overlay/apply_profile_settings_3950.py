from pathlib import Path
import re
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
s=p.read_text()
# Modify only HomePage and the generated personal header.
m=re.search(r'fun HomePage\s*\([^)]*?([A-Za-z_]\w*)\s*:\s*\(String\)\s*->\s*Unit',s)
if not m: raise SystemExit("HomePage navigation missing")
nav=m.group(1)
start=m.start()
end=s.find("\n@Composable",m.end())
if end<0: raise SystemExit("HomePage boundary missing")
home=s[start:end]
row=re.search(r'(?m)^[ \t]*ListRow\(\s*"设置"[^\n]*',home)
if not row: raise SystemExit("Settings row missing: "+repr(re.findall(r'ListRow\([^\n]+',home)))
action=re.search(r'([A-Za-z_]\w*)\(\s*"([^"]+)"\s*\)',row.group())
if not action: raise SystemExit("Settings action missing: "+row.group())
cb,route=action.groups()
home=home[:row.start()]+home[row.end():]
old='PersonalInfoHeader { '+nav+'("profile") }'
if old not in home: raise SystemExit("Personal header invocation missing")
home=home.replace(old,'PersonalInfoHeader(onProfile = { '+nav+'("profile") }, onSettings = { '+cb+'("'+route+'") })')
s=s[:start]+home+s[end:]
s=s.replace("private fun PersonalInfoHeader(onClick: () -> Unit) {","private fun PersonalInfoHeader(onProfile: () -> Unit, onSettings: () -> Unit) {")
s=s.replace("Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {","Box(Modifier.fillMaxWidth()) {\n        Column(Modifier.fillMaxWidth().padding(end = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onProfile)) {")
s=re.sub(r'\s*Icon\(Icons\.Rounded\.Star, contentDescription = "公众号标识",\s*tint = Color\(0xFFFFB800\), modifier = Modifier\.padding\(start = 3\.dp\)\.size\(19\.dp\)\)\s*Text\(" ›", color = colors\.onSurfaceVariant, fontSize = 25\.sp\)', '', s)
old='''            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "个人信息",
                tint = colors.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun PersonalInfoPage'''
new='''        }
        }
        IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).size(48.dp)) {
            Icon(personalSettings3950(), contentDescription = "设置", tint = colors.onBackground,
                modifier = Modifier.size(24.dp))
        }
    }
}

private fun personalSettings3950(): androidx.compose.ui.graphics.vector.ImageVector {
    val b = androidx.compose.ui.graphics.vector.ImageVector.Builder("PersonalSettings3950", 24.dp, 24.dp, 1024f, 1024f)
    val p = androidx.compose.ui.graphics.vector.PathParser()
    p.parsePathString("M926.9 290.5L733.5 97.1C711 74.6 680.5 62 648.7 62H375.3c-31.8 0-62.3 12.6-84.9 35.1L97.1 290.5C74.6 313 62 343.5 62 375.3v273.4c0 31.8 12.6 62.3 35.1 84.9l193.3 193.3c22.5 22.5 53 35.1 84.9 35.1h273.4c31.8 0 62.3-12.6 84.9-35.1l193.3-193.3c22.5-22.5 35.1-53 35.1-84.9V375.3c0-31.8-12.6-62.3-35.1-84.8zM872 636.3c0 15.9-6.3 31.2-17.6 42.4L678.7 854.4c-11.3 11.3-26.5 17.6-42.4 17.6H387.7c-15.9 0-31.2-6.3-42.4-17.6L169.6 678.7c-11.3-11.3-17.6-26.5-17.6-42.4V387.7c0-15.9 6.3-31.2 17.6-42.4l175.7-175.7c11.3-11.3 26.5-17.6 42.4-17.6h248.5c15.9 0 31.2 6.3 42.4 17.6l175.7 175.7c11.3 11.3 17.6 26.5 17.6 42.4v248.6z")
    b.addPath(p.toNodes(), fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black))
    p.clear()
    p.parsePathString("M512 512m-120 0a120 120 0 1 0 240 0 120 120 0 1 0-240 0Z")
    b.addPath(p.toNodes(), fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black))
    return b.build()
}

@Composable
private fun PersonalInfoPage'''
if old not in s: raise SystemExit("Personal header arrow block missing")
s=s.replace(old,new)
assert 'ProfileInfoRow("昵称", nickname)' in s
assert 'ListRow("设置"' not in s[start:s.find("\n@Composable",start)]
assert 'contentDescription = "公众号标识"' not in s
assert 'contentDescription = "设置"' in s
p.write_text(s)
print("Applied profile arrow removal and exact settings SVG; route:",route)
