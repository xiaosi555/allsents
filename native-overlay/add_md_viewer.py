from pathlib import Path
import base64
import zlib

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
HOME = ROOT / "ui/HomeHubScreen.kt"
MAIN = ROOT / "MainActivity.kt"
PAYLOAD = Path("native-overlay/md_viewer_source.zlib.b64")
for path in (HOME, MAIN, PAYLOAD):
    if not path.is_file():
        raise SystemExit(f"Required MD viewer input missing: {path}")

# Expand the checked-in compressed Kotlin source into the Android project.
target = ROOT / "ui/MdViewerPage.kt"
target_source = zlib.decompress(base64.b64decode(PAYLOAD.read_text(encoding="ascii").strip())).decode("utf-8")
target_source = target_source.replace("target.outputStream().use(input::copyTo)", "target.outputStream().use { output -> input.copyTo(output) }")
target_source = target_source.replace("PaddingValues(horizontal = 14.dp, vertical = 4.dp, bottom = 24.dp)", "PaddingValues(start = 14.dp, top = 4.dp, end = 14.dp, bottom = 24.dp)")
target_source = target_source.replace("Column(Modifier.fillMaxSize().background(Color(0xFFF1F1F1)).statusBarsPadding())", "Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).statusBarsPadding())")
target_source = target_source.replace("Row(Modifier.fillMaxWidth().height(54.dp).background(Color.White).padding(horizontal = 6.dp)", "Row(Modifier.fillMaxWidth().height(52.dp).background(XingtuV4FixedDark.bg).padding(horizontal = 10.dp)")
target_source = target_source.replace('Icon(Icons.Outlined.ArrowBack, "返回", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.ArrowBack, "返回", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('color = Color(0xFF202020), fontSize = 18.sp', 'color = XingtuV4FixedDark.text, fontSize = 18.sp')
target_source = target_source.replace('tint = Color(0xFF333333)', 'tint = XingtuV4FixedDark.text')
target_source = target_source.replace('Icon(Icons.Outlined.Search, "搜索", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.Search, "搜索", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('Icon(Icons.Outlined.MoreHoriz, "更多", tint = Color(0xFF888888))', 'Icon(Icons.Outlined.MoreHoriz, "更多", tint = XingtuV4FixedDark.dim)')
target_source = target_source.replace('Text("我的 Markdown", color = Color(0xFF333333)', 'Text("我的 Markdown", color = XingtuV4FixedDark.text')
target_source = target_source.replace('Text("${files.size} 个文件", color = Color.Gray', 'Text("${files.size} 个文件", color = XingtuV4FixedDark.dim')
target.write_text(target_source, encoding="utf-8")

home = HOME.read_text(encoding="utf-8")
old = '"图片工具" to Icons.Outlined.PhotoLibrary, "文字工具" to Icons.Outlined.TextFields,'
new = '"MD 查看" to Icons.Outlined.Article, "文字工具" to Icons.Outlined.TextFields,'
if old in home:
    home = home.replace(old, new, 1)
elif '"MD 查看" to Icons.Outlined.Article' not in home:
    raise SystemExit("Cannot find the first homepage third-row tool.")
old_call = 'items.forEach { (label, icon) -> HomeToolEntry(label, icon, Modifier.weight(1f)) }'
new_call = '''items.forEach { (label, icon) ->
                            HomeToolEntry(label, icon, Modifier.weight(1f)) {
                                if (label == "MD 查看") onNavigate("md_viewer")
                            }
                        }'''
if old_call in home:
    home = home.replace(old_call, new_call, 1)
elif 'onNavigate("md_viewer")' not in home:
    raise SystemExit("Cannot wire the MD homepage entry.")
home = home.replace(
    'private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier) {\n    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable { /* 占位入口，暂不跳转 */ },',
    'private fun HomeToolEntry(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {\n    Column(modifier.height(68.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),',
    1
)
if 'onClick: () -> Unit = {})' not in home:
    raise SystemExit("HomeToolEntry callback installation failed.")
HOME.write_text(home, encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
if "import com.shiwanju.app.ui.MdViewerPage" not in main:
    anchor = "import com.shiwanju.app.ui.HomeHubScreen\n"
    if anchor not in main:
        raise SystemExit("Cannot find HomeHubScreen import.")
    main = main.replace(anchor, anchor + "import com.shiwanju.app.ui.MdViewerPage\n", 1)
if 'vm.screen == "md_viewer" -> MdViewerPage' not in main:
    anchor = '                        vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }\n'
    if anchor not in main:
        raise SystemExit("Cannot find the home route in MainActivity.")
    main = main.replace(anchor, anchor + '                        vm.screen == "md_viewer" -> MdViewerPage { vm.goBackScreen() }\n', 1)
MAIN.write_text(main, encoding="utf-8")

if '"MD 查看" to Icons.Outlined.Article' not in HOME.read_text(encoding="utf-8"):
    raise SystemExit("MD home label verification failed.")
if 'vm.screen == "md_viewer" -> MdViewerPage' not in MAIN.read_text(encoding="utf-8"):
    raise SystemExit("MD route verification failed.")
if not target.is_file() or target.stat().st_size < 5000:
    raise SystemExit("Markdown page source did not expand correctly.")
print("MD viewer installed: read-first page, explicit edit mode, local file list, create/import/export, search, copy/share/delete.")

print('---MD_VIEWER_SOURCE_BEGIN---')
print(target_source)
print('---MD_VIEWER_SOURCE_END---')
