#!/usr/bin/env python3
"""Wire the native crop editor into the isolated Xingtu 3.0 image panel."""
from pathlib import Path
import re

v3 = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/v3/ArticleEditorScreenV3.kt")
if not v3.is_file():
    raise SystemExit("醒图 3.0 editor source is missing")
s = v3.read_text(encoding="utf-8")

imp = "import com.shiwanju.app.ui.v3.crop.XingtuCropEditorDialog\nimport com.shiwanju.app.ui.v3.crop.XingtuCropParams\nimport com.shiwanju.app.ui.v3.crop.XingtuCropRect\nimport com.shiwanju.app.ui.v3.crop.applyXingtuCropFile\nimport com.shiwanju.app.ui.v3.crop.decodeXingtuCropPreview"
if "import com.shiwanju.app.ui.v3.crop.XingtuCropEditorDialog" not in s:
    anchor = "import com.shiwanju.app.ui.*"
    if s.count(anchor) != 1:
        raise SystemExit("cannot locate V3 base import anchor")
    s = s.replace(anchor, anchor + "\n" + imp, 1)

preview_start = s.find("val customCropPreviewBitmap = remember(customCropAsset?.id)")
if preview_start < 0:
    raise SystemExit("cannot locate custom crop preview decoder")
preview_end = s.find(chr(10) + "    }", preview_start)
if preview_end < 0:
    raise SystemExit("cannot locate end of custom crop preview decoder")
preview_block = s[preview_start:preview_end]
preview_block_new = preview_block.replace("decodeArticleAssetPreview(file)", "decodeXingtuCropPreview(file)")
if preview_block_new == preview_block and "decodeXingtuCropPreview(file)" not in preview_block:
    raise SystemExit("cannot replace custom crop preview decoder")
if preview_block_new != preview_block:
    s = s[:preview_start] + preview_block_new + s[preview_end:]

legacy_menu_anchor = 'DropdownMenuItem(text = { Text("自定义像素裁切") }, onClick = { openCustomImageCrop(); floatingMenu = "" })'
legacy_menu_new = 'DropdownMenuItem(text = { Text("裁剪") }, onClick = { openCustomImageCrop(); floatingMenu = "" })'
if legacy_menu_anchor in s:
    s = s.replace(legacy_menu_anchor, legacy_menu_new, 1)
elif legacy_menu_new not in s:
    raise SystemExit("cannot locate legacy floating crop menu entry")

tool_anchor = 'EditorTool("自定义像素裁切") { openCustomImageCrop() }'
if tool_anchor in s:
    s = s.replace(tool_anchor, 'EditorTool("裁剪") { openCustomImageCrop() }', 1)
elif 'EditorTool("裁剪") { openCustomImageCrop() }' not in s:
    raise SystemExit("cannot locate V3 image crop entry")

state_anchor = "    var cropHeight by remember { mutableFloatStateOf(0.90f) }"
if "var xingtuCropParams by remember" not in s:
    if s.count(state_anchor) != 1:
        raise SystemExit("cannot locate crop state anchor")
    s = s.replace(state_anchor, state_anchor + "\n    var xingtuCropParams by remember { mutableStateOf(XingtuCropParams()) }", 1)

open_anchor = """        cropLeft = 0.05f; cropTop = 0.05f; cropWidth = 0.90f; cropHeight = 0.90f
        showCustomImageCrop = true"""
open_new = """        cropLeft = 0.05f; cropTop = 0.05f; cropWidth = 0.90f; cropHeight = 0.90f
        xingtuCropParams = XingtuCropParams(rect = XingtuCropRect(0.05f, 0.05f, 0.90f, 0.90f))
        showCustomImageCrop = true"""
if open_anchor in s:
    s = s.replace(open_anchor, open_new, 1)
elif "xingtuCropParams = XingtuCropParams(rect = XingtuCropRect" not in s:
    raise SystemExit("cannot locate open crop state initialization")

start = s.find("    fun applyCustomImageCrop()")
end = s.find("    fun saveDocument(", start)
if start < 0 or end < 0:
    raise SystemExit("cannot locate custom crop apply function")
new_fn = """    fun applyCustomImageCrop() {
        val asset = customCropAsset ?: return
        coroutineScope.launch {
            try {
                val mediaRoot = File(context.filesDir, "article_media").canonicalFile
                val source = File(context.filesDir, asset.relativePath).canonicalFile
                if (!source.path.startsWith(mediaRoot.path + File.separator) || !source.isFile) error("原图片文件不存在")
                var newId = vm.newId()
                while (vm.data.mediaAssets.any { it.id == newId }) newId = vm.newId()
                val png = asset.mimeType.equals("image/png", true)
                val ext = if (png) "png" else "jpg"
                val newName = "crop_$newId.$ext"
                val target = File(mediaRoot, newName)
                val paramsSnapshot = xingtuCropParams
                val dimensions = withContext(Dispatchers.IO) {
                    applyXingtuCropFile(source, target, paramsSnapshot, png)
                }
                val mime = if (png) "image/png" else "image/jpeg"
                val saved = vm.saveMediaAsset(MediaAsset(newId, newName, mime, "article_media/$newName", target.length(), System.currentTimeMillis().toString()))
                if (!saved) {
                    target.delete()
                    error("裁剪图片素材保存失败，已清理生成文件")
                }
                runJs("replaceSelectedImage('https://editor.local/assets/$newId',${JSONObject.quote(newName)})")
                showCustomImageCrop = false
                customCropAsset = null
                xingtuCropParams = XingtuCropParams()
                vm.toast("裁剪完成：${dimensions.first} × ${dimensions.second}，原图已保留")
            } catch (error: Exception) {
                vm.toast("裁剪失败：${error.message ?: "图片处理错误"}")
            }
        }
    }

"""
s = s[:start] + new_fn + s[end:]

dialog_start = s.find("    if (showCustomImageCrop && customCropAsset != null)")
dialog_end = s.find("    if (showLayoutBuilder)", dialog_start)
if dialog_start < 0 or dialog_end < 0:
    raise SystemExit("cannot locate legacy custom crop dialog")
dialog = """    if (showCustomImageCrop && customCropAsset != null) {
        val cropPreview = customCropPreviewBitmap
        if (cropPreview != null) {
            XingtuCropEditorDialog(
                bitmap = cropPreview,
                fileName = customCropAsset!!.fileName,
                params = xingtuCropParams,
                onParamsChange = { xingtuCropParams = it },
                onDismiss = {
                    showCustomImageCrop = false
                    customCropAsset = null
                    xingtuCropParams = XingtuCropParams()
                },
                onApply = { applyCustomImageCrop() },
            )
        } else {
            AlertDialog(
                onDismissRequest = { showCustomImageCrop = false; customCropAsset = null },
                title = { Text("无法打开裁剪") },
                text = { Text("图片预览解码失败，请检查本地素材文件。") },
                confirmButton = { TextButton(onClick = { showCustomImageCrop = false; customCropAsset = null }) { Text("关闭") } },
            )
        }
    }

"""
s = s[:dialog_start] + dialog + s[dialog_end:]

checks = {
    "crop editor import": "XingtuCropEditorDialog" in s and "decodeXingtuCropPreview" in s,
    'image panel crop entry': 'EditorTool("裁剪") { openCustomImageCrop() }' in s,
    "crop state": "xingtuCropParams by remember" in s,
    "photo-derived transform actions": "params.rotateClockwise()" in Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/v3/crop/XingtuCropEditorDialog.kt").read_text(encoding="utf-8"),
    "new asset export": "applyXingtuCropFile(source, target, paramsSnapshot, png)" in s,
    "asset persistence failure cleanup": "if (!saved)" in s and "target.delete()" in s,
    "image replacement bridge": "replaceSelectedImage('https://editor.local/assets/$newId'" in s,
    "legacy crop dialog replaced": 'Text("自定义像素裁切"' not in s,
}
failed = [name for name, ok in checks.items() if not ok]
if failed:
    raise SystemExit("醒图 3.0 crop integration checks failed: " + ", ".join(failed))
v3.write_text(s, encoding="utf-8")
print("Integrated Xingtu crop editor dialog with local MediaAsset lookup, crop transforms, new-file export and selected-image replacement.")
