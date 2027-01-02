#!/usr/bin/env python3
"""Install the independent Xingtu 4.0 framework into the generated Android project."""
from pathlib import Path
import re
import shutil

ROOT = Path(".")
JAVA = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app"
UI = JAVA / "ui"
MAIN = JAVA / "MainActivity.kt"
LAYOUT = UI / "LayoutScreen.kt"
OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuEditorScreenV4.kt"
PANEL_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuV4TextEditorPanel.kt"
CROP_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuV4CropEditor.kt"
COLOR_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuV4ColorAdjust.kt"
SLIDER_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuV4StyledSlider.kt"
APP_SLIDER_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/AppStyledSlider.kt"
ICON_LIBRARY_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuV4IconLibrary.kt"
PHOTO_PICKER_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/SharedPhotoPicker.kt"
IMAGE_EDIT_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuImageEditScreen.kt"
GROUP_EDIT_OVERLAY = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/XingtuGroupEditScreen.kt"
GROUP_BRIDGE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/xingtu/overlay/XingtuGroupOverlayBridge.kt"
OVERLAY_ENGINE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/xingtu/overlay"
OVERLAY_ENGINE_FILES = [
    "OverlayModel.kt",
    "Mask8.kt",
    "OverlayDrawing.kt",
    "FontStore.kt",
    "StickerArt.kt",
    "StickerCut.kt",
    "XingtuOverlaySession.kt",
    "ui/Theme.kt",
    "ui/Symbols.kt",
    "ui/XingtuV4CategoryActionDock.kt",
    "OverlayWidgets.kt",
    "GraphicPanel.kt",
    "XingtuOverlayCanvas.kt",
    "XingtuOverlayPanel.kt",
    "TextPanel.kt",
    "XingtuStickerPanel.kt",
    "XingtuStickerStore.kt",
    "XingtuDoodlePanel.kt",
    "doodle/Doodle.kt",
    "doodle/DoodleRenderer.kt",
    "doodle/DoodleRuntime.kt",
    "doodle/DoodleSmooth.kt",
    "doodle/DoodleColorPicker.kt",
    "XingtuMosaic.kt",
    "XingtuMosaicPanel.kt",
    "FrameEngine.kt",
    "BackdropEngine.kt",
    "XingtuFramePanel.kt",
    "XingtuBackdropPanel.kt",
    "OverlayRenderer.kt",
    "XingtuGroupOverlayBridge.kt",
]
TARGET = UI / "XingtuEditorScreenV4.kt"
PANEL_TARGET = UI / "XingtuV4TextEditorPanel.kt"
CROP_TARGET = UI / "XingtuV4CropEditor.kt"
COLOR_TARGET = UI / "XingtuV4ColorAdjust.kt"
SLIDER_TARGET = UI / "XingtuV4StyledSlider.kt"
APP_SLIDER_TARGET = UI / "AppStyledSlider.kt"
ICON_LIBRARY_TARGET = UI / "XingtuV4IconLibrary.kt"
PHOTO_PICKER_TARGET = UI / "SharedPhotoPicker.kt"
IMAGE_EDIT_TARGET = UI / "XingtuImageEditScreen.kt"
GROUP_EDIT_TARGET = UI / "XingtuGroupEditScreen.kt"
PHOTO_ENGINE = ROOT / "native-overlay/app/src/main/java/com/taoo/xiutu"
PHOTO_ENGINE_TARGET = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/taoo/xiutu"
PHOTO_ENGINE_FILES = [
    "gpu/Gpu.kt",
    "core/Img.kt",
    "tools/color/ColorGL.kt",
    "tools/color/ColorParams.kt",
    "tools/color/CurveShape.kt",
    "tools/adjust/AdjustModel.kt",
    "tools/adjust/AdjustRender.kt",
]

for path in (MAIN, LAYOUT, OVERLAY, PANEL_OVERLAY, CROP_OVERLAY, COLOR_OVERLAY, SLIDER_OVERLAY, APP_SLIDER_OVERLAY, ICON_LIBRARY_OVERLAY, PHOTO_PICKER_OVERLAY, IMAGE_EDIT_OVERLAY, GROUP_EDIT_OVERLAY, GROUP_BRIDGE, *(PHOTO_ENGINE / item for item in PHOTO_ENGINE_FILES), *(OVERLAY_ENGINE / item for item in OVERLAY_ENGINE_FILES)):
    if not path.is_file():
        raise SystemExit(f"Xingtu 4.0 install: required source missing: {path}")

# MediaStore-backed shared picker requires explicit image-library access.
manifest = ROOT / "source/ShiWanJu-Android/app/src/main/AndroidManifest.xml"
manifest_text = manifest.read_text(encoding="utf-8")
permission_lines = [
    '    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />',
    '    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />',
    '    <uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />',
]
for permission in permission_lines:
    name = permission.split('"')[1]
    if name not in manifest_text:
        insert_at = manifest_text.find("<application")
        if insert_at < 0:
            raise SystemExit("Shared photo picker install: AndroidManifest application tag not found")
        manifest_text = manifest_text[:insert_at] + permission + "\n" + manifest_text[insert_at:]
manifest.write_text(manifest_text, encoding="utf-8")

UI.mkdir(parents=True, exist_ok=True)
shutil.copy2(OVERLAY, TARGET)
shutil.copy2(PANEL_OVERLAY, PANEL_TARGET)
shutil.copy2(CROP_OVERLAY, CROP_TARGET)
shutil.copy2(COLOR_OVERLAY, COLOR_TARGET)
shutil.copy2(SLIDER_OVERLAY, SLIDER_TARGET)
shutil.copy2(APP_SLIDER_OVERLAY, APP_SLIDER_TARGET)
shutil.copy2(ICON_LIBRARY_OVERLAY, ICON_LIBRARY_TARGET)
shutil.copy2(PHOTO_PICKER_OVERLAY, PHOTO_PICKER_TARGET)
shutil.copy2(IMAGE_EDIT_OVERLAY, IMAGE_EDIT_TARGET)
shutil.copy2(GROUP_EDIT_OVERLAY, GROUP_EDIT_TARGET)
for relative in PHOTO_ENGINE_FILES:
    target = PHOTO_ENGINE_TARGET / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(PHOTO_ENGINE / relative, target)

OVERLAY_ENGINE_TARGET = JAVA / "xingtu/overlay"
for relative in OVERLAY_ENGINE_FILES:
    target = OVERLAY_ENGINE_TARGET / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(OVERLAY_ENGINE / relative, target)

# Shrink the debug APK as well: this workflow distributes debug builds to the user.
app_gradle = ROOT / "source/ShiWanJu-Android/app/build.gradle.kts"
app_gradle_source = app_gradle.read_text(encoding="utf-8")
if "debug {\n            isMinifyEnabled = true" not in app_gradle_source:
    build_types = re.search(r"(?m)^\s*buildTypes\s*\{", app_gradle_source)
    if not build_types:
        raise SystemExit("Xingtu 4.0 install: buildTypes block not found for APK shrinking")
    insert_at = build_types.end()
    debug_config = '''
        debug {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
'''
    app_gradle_source = app_gradle_source[:insert_at] + debug_config + app_gradle_source[insert_at:]
    app_gradle.write_text(app_gradle_source, encoding="utf-8")

proguard = ROOT / "source/ShiWanJu-Android/app/proguard-rules.pro"
proguard_source = proguard.read_text(encoding="utf-8") if proguard.exists() else ""
bridge_rule = "-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }"
official_article_rule = "-keep class com.shiwanju.app.ui.OfficialArticle { *; }"
if official_article_rule not in proguard_source:
    proguard_source += official_article_rule + "\n"
if bridge_rule not in proguard_source:
    proguard_source += "\n" + bridge_rule + "\n"
    proguard.write_text(proguard_source, encoding="utf-8")

main = MAIN.read_text(encoding="utf-8")
import_line = "import com.shiwanju.app.ui.XingtuEditorScreenV4"
if import_line not in main:
    anchor = "import com.shiwanju.app.ui.LayoutScreen"
    if anchor not in main:
        raise SystemExit("Xingtu 4.0 install: cannot find LayoutScreen import anchor")
    main = main.replace(anchor, anchor + "\n" + import_line, 1)

route = '"xingtu_article_editor_v4" -> XingtuEditorScreenV4(vm) { vm.screen = "layout" }'
if route not in main:
    anchor = '"xingtu_article_editor" -> ArticleEditorScreen(vm) { vm.screen = "layout" }'
    if anchor in main:
        main = main.replace(anchor, anchor + "\n                        " + route, 1)
    else:
        dispatcher = re.search(r'when\s*\(\s*vm\.screen\s*\)\s*\{', main)
        if not dispatcher:
            raise SystemExit("Xingtu 4.0 install: screen dispatcher not found")
        close = main.find('"layout" -> LayoutScreen(vm)', dispatcher.start())
        if close < 0:
            raise SystemExit("Xingtu 4.0 install: layout route not found")
        main = main[:close] + route + "\n                        " + main[close:]

layout = LAYOUT.read_text(encoding="utf-8")
if "import androidx.compose.material3.TextButton" not in layout:
    package_end = layout.find("\n")
    if package_end < 0:
        raise SystemExit("Xingtu 4.0 install: LayoutScreen package declaration is malformed")
    layout = layout[:package_end + 1] + "import androidx.compose.material3.TextButton\n" + layout[package_end + 1:]
entry = 'TextButton(onClick = { vm.screen = "xingtu_article_editor_v4" }) { Text("醒图 4.0", color = AppColors.Theme, fontSize = 12.sp) }'
if entry not in layout:
    anchor = 'contentDescription = "秀米式文章排版"'
    at = layout.find(anchor)
    if at < 0:
        raise SystemExit("Xingtu 4.0 install: cannot find existing Xiumi top-bar entry")
    line_start = layout.rfind("\n", 0, at) + 1
    layout = layout[:line_start] + "        " + entry + "\n" + layout[line_start:]

MAIN.write_text(main, encoding="utf-8")
LAYOUT.write_text(layout, encoding="utf-8")

# Fail closed: route, entry, and independent composable must all exist.
check_main = MAIN.read_text(encoding="utf-8")
check_layout = LAYOUT.read_text(encoding="utf-8")
check_screen = TARGET.read_text(encoding="utf-8")
check_panel = PANEL_TARGET.read_text(encoding="utf-8")
check_crop = CROP_TARGET.read_text(encoding="utf-8")
check_color = COLOR_TARGET.read_text(encoding="utf-8")
check_slider = SLIDER_TARGET.read_text(encoding="utf-8")
check_icon_library = ICON_LIBRARY_TARGET.read_text(encoding="utf-8")
check_photo_picker = PHOTO_PICKER_TARGET.read_text(encoding="utf-8")
check_image_edit = IMAGE_EDIT_TARGET.read_text(encoding="utf-8")
check_group_edit = GROUP_EDIT_TARGET.read_text(encoding="utf-8")
check_engine = {relative: (PHOTO_ENGINE_TARGET / relative).read_text(encoding="utf-8") for relative in PHOTO_ENGINE_FILES}
check_overlay = {relative: (OVERLAY_ENGINE_TARGET / relative).read_text(encoding="utf-8") for relative in OVERLAY_ENGINE_FILES}
required = {
    "shared photo picker": (check_photo_picker, "fun SharedPhotoPickerScreen("),
    "image editor uses shared picker": (check_image_edit, "SharedPhotoPickerScreen("),
    "group editor screen": (check_group_edit, "fun XingtuGroupEditScreen("),
    "route": (check_main + check_layout, route),
    "import": (check_main, import_line),
    "layout entry": (check_layout, 'onClick = { vm.screen = "xingtu_article_editor_v4" }'),
    "screen composable": (check_screen, "fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit)"),
    "local image asset client": (check_screen, "XingtuV4AssetClient"),
    "image insertion": (check_screen, "xingtuInsertImage"),
    "text CSS bridge": (check_screen, "xingtuApplyTextStyle"),
    "text command bridge": (check_screen, "xingtuApplyTextCommand"),
    "image style bridge": (check_screen, "xingtuApplyImageStyle"),
    "text panel": (check_screen, "XingtuV4TextEditorPanel"),
    "font tab": (check_panel, '"字体" -> {'),
    "style tab": (check_panel, '"样式" -> {'),
    "layout tab": (check_panel, '"排版" -> {'),
    "opacity tab": (check_panel, '"透明度" -> {'),
    "private media directory": (check_screen, "xingtu_v4_media"),
    "selection callback": (check_screen, "selectionChanged"),
    "crop composable": (check_screen, "XingtuV4CropEditor"),
    "crop source": (check_crop, "fun XingtuV4CropEditor"),
    "crop pixel output": (check_crop, "fun apply(src:Bitmap)"),
    "color adjustment composable": (check_color, "fun XingtuV4ColorAdjustEditor"),
    "shared styled slider": (check_slider, "fun XingtuV4StyledSlider"),
    "photo GPU renderer": (check_engine["tools/adjust/AdjustRender.kt"], "object AdjustRender"),
    "photo adjustment model": (check_engine["tools/adjust/AdjustModel.kt"], "data class AdjustParams"),
    "photo GPU core": (check_engine["gpu/Gpu.kt"], "object Gpu"),
    "original overlay model": (check_overlay["OverlayModel.kt"], "data class OverlayItem"),
    "original overlay drawing": (check_overlay["OverlayDrawing.kt"], "object OverlayDrawing"),
    "original overlay renderer": (check_overlay["OverlayRenderer.kt"], "object OverlayRenderer"),
    "group overlay bridge": (check_overlay["XingtuGroupOverlayBridge.kt"], "data class XingtuGroupOverlayDocument"),
    "original font store": (check_overlay["FontStore.kt"], "object FontStore"),
    "native overlay canvas": (check_overlay["XingtuOverlayCanvas.kt"], "fun XingtuOverlayCanvas"),
    "native overlay panel": (check_overlay["XingtuOverlayPanel.kt"], "fun XingtuOverlayPanel"),
    "shared category action dock": (check_overlay["ui/XingtuV4CategoryActionDock.kt"], "fun XingtuV4CategoryActionDock"),
    "original typography panel": (check_overlay["TextPanel.kt"], "fun TextPanel(s: XingtuOverlaySession,"),
    "sticker categories": (check_overlay["XingtuStickerPanel.kt"], "fun XingtuStickerPanel"),
    "persistent sticker shelf": (check_overlay["XingtuStickerStore.kt"], "object XingtuStickerStore"),
    "doodle renderer": (check_overlay["doodle/DoodleRenderer.kt"], "object DoodleRenderer"),
    "doodle stroke model": (check_overlay["doodle/Doodle.kt"], "data class DoodleStroke"),
    "doodle controls": (check_overlay["XingtuDoodlePanel.kt"], "fun XingtuDoodlePanel"),
    "marker controls": (check_overlay["XingtuOverlayPanel.kt"], '"标记" -> XingtuDoodlePanel'),
    "GPU mosaic renderer": (check_overlay["XingtuMosaic.kt"], "object MosaicParams"),
    "mosaic controls": (check_overlay["XingtuMosaicPanel.kt"], "fun XingtuMosaicPanel"),
    "HSV decoration color picker": (check_overlay["doodle/DoodleColorPicker.kt"], "fun DoodleColorWell"),
    "original frame renderer": (check_overlay["FrameEngine.kt"], "data class FrameParams"),
    "original backdrop renderer": (check_overlay["BackdropEngine.kt"], "data class BackdropParams"),
    "frame controls": (check_overlay["XingtuFramePanel.kt"], "fun XingtuFramePanel"),
    "backdrop controls": (check_overlay["XingtuBackdropPanel.kt"], "fun XingtuBackdropPanel"),
}
for label, (source, token) in required.items():
    if token not in source:
        raise SystemExit("Xingtu 4.0 install verification failed [" + label + "]: " + token)

print("Xingtu 4.0 installed: native overlay, marker, GPU mosaic, text and image tools verified.")
