#!/usr/bin/env python3
"""Harden Xingtu 3.0 WebView canvas calls and recover HTML insertion when editor JS helpers fail."""
from pathlib import Path

ROOT = Path(".")
V3 = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/v3/ArticleEditorScreenV3.kt"
if not V3.is_file():
    raise SystemExit("醒图 3.0 runtime repair: generated V3 editor is missing")

s = V3.read_text(encoding="utf-8")

old_run = """    fun runJs(script: String) {
        editor?.evaluateJavascript(script) { editor?.postInvalidateOnAnimation() }
        saved = false
        pendingSave++
    }"""
new_run = """    fun runJs(script: String) {
        val target = editor
        if (target == null || !webReady) {
            vm.toast("画布尚未加载完成，请稍后重试")
            return
        }
        val guardedScript = "(function(){try{if(!document.getElementById('editor'))throw new Error('画布节点不存在');" +
            script + ";return '__XINGTU_V3_OK__';}catch(e){return '__XINGTU_V3_ERROR__'+String(e&&e.message||e);}})()"
        target.evaluateJavascript(guardedScript) { raw ->
            val result = runCatching {
                org.json.JSONTokener(raw ?: "null").nextValue() as? String
            }.getOrNull().orEmpty()
            when {
                result == "__XINGTU_V3_OK__" -> {
                    saved = false
                    pendingSave++
                    target.postInvalidateOnAnimation()
                }
                result.startsWith("__XINGTU_V3_ERROR__") ->
                    vm.toast("画布操作失败：" + result.removePrefix("__XINGTU_V3_ERROR__"))
                else -> vm.toast("画布脚本没有正常返回，请检查编辑器加载状态")
            }
        }
    }"""
if s.count(old_run) == 1:
    s = s.replace(old_run, new_run, 1)
elif new_run not in s:
    raise SystemExit("醒图 3.0 runtime repair: runJs anchor mismatch")

old_insert = """    fun insert(fragment: String) {
        runJs("restoreSelection();insertHtml(${JSONObject.quote(fragment)});saveSelection();document.getElementById('editor').focus();")
    }"""
new_insert = """    fun insert(fragment: String) {
        val payload = JSONObject.quote(fragment)
        val script = "(function(){var root=document.getElementById('editor');if(!root)throw new Error('画布节点不存在');" +
            "var usedEditorHelper=false;" +
            "try{if(typeof window.insertHtml==='function'){if(typeof window.restoreSelection==='function')window.restoreSelection();" +
            "window.insertHtml($payload);if(typeof window.saveSelection==='function')window.saveSelection();usedEditorHelper=true;}}catch(e){}" +
            "if(!usedEditorHelper){root.insertAdjacentHTML('beforeend',$payload);" +
            "if(window.NativeEditor&&typeof window.NativeEditor.changed==='function')window.NativeEditor.changed(root.innerHTML);}" +
            "root.focus();var last=root.lastElementChild;if(last&&typeof last.scrollIntoView==='function')last.scrollIntoView({block:'nearest'});})()"
        runJs(script)
    }"""
if s.count(old_insert) == 1:
    s = s.replace(old_insert, new_insert, 1)
elif new_insert not in s:
    raise SystemExit("醒图 3.0 runtime repair: insert helper anchor mismatch")

old_page = """                                view?.evaluateJavascript("setEditorHtml(${JSONObject.quote(html)});setEditable(${!previewMode});setPreviewInfo(${JSONObject.quote(if (previewMode) title else "")},${JSONObject.quote(if (previewMode) subtitle else "")},${JSONObject.quote(if (previewMode) author else "")},${JSONObject.quote(if (previewMode) summary else "")});", null)"""
new_page = old_page + """
                                view?.evaluateJavascript(
                                    "(function(){var required=['insertHtml','setEditorHtml','getLayerList','reportSelection','replaceSelectedImage','setLayerVisibility'];" +
                                        "var missing=required.filter(function(name){return typeof window[name]!=='function';});" +
                                        "return JSON.stringify({root:!!document.getElementById('editor'),missing:missing});})()"
                                ) { raw ->
                                    val payload = runCatching {
                                        org.json.JSONTokener(raw ?: "null").nextValue() as? String
                                    }.getOrNull()
                                    val state = runCatching { JSONObject(payload ?: "{}") }.getOrNull()
                                    val missing = state?.optJSONArray("missing")
                                    if (state?.optBoolean("root", false) != true || (missing?.length() ?: 0) > 0) {
                                        val names = (0 until (missing?.length() ?: 0)).map { missing!!.optString(it) }
                                        vm.toast("醒图 3.0 画布脚本未完整加载" +
                                            if (names.isEmpty()) "：画布节点缺失" else "：" + names.joinToString("、"))
                                    }
                                }"""
if s.count(old_page) == 1:
    s = s.replace(old_page, new_page, 1)
elif "画布脚本未完整加载" not in s:
    raise SystemExit("醒图 3.0 runtime repair: onPageFinished diagnostic anchor mismatch")

required = [
    "fun runJs(script: String)",
    "画布尚未加载完成",
    "__XINGTU_V3_ERROR__",
    "fun insert(fragment: String)",
    "window.insertHtml==='function'",
    "root.insertAdjacentHTML('beforeend',$payload)",
    "画布脚本未完整加载",
    "EditorPanel.IMAGE ->",
    "EditorPanel.COMPONENT ->",
    "EditorPanel.LAYOUT ->",
    "EditorPanel.LAYER ->",
]
missing = [token for token in required if token not in s]
if missing:
    raise SystemExit("醒图 3.0 runtime repair self-check failed: " + ", ".join(missing))

V3.write_text(s, encoding="utf-8")
print("Verified Xingtu 3.0 runtime guard, JavaScript error reporting, canvas readiness check and resilient HTML insertion fallback.")
