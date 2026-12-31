from pathlib import Path

PROJECT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
vm_path = PROJECT / "ui/AppViewModel.kt"
main_path = PROJECT / "MainActivity.kt"
store_path = PROJECT / "ui/RecordLibraryPages.kt"

vm = vm_path.read_text(encoding="utf-8")
old_navigation = '''    fun navigateLevel(destination: String) {
        if (destination.isBlank() || destination == screen) return
        // Re-entering an existing ancestor returns to it instead of creating a duplicate level.
        val ancestorIndex = screenHistory.indexOfLast { it == destination }
        if (ancestorIndex >= 0) {
            while (screenHistory.lastIndex > ancestorIndex) {
                screenHistory.removeAt(screenHistory.lastIndex)
            }
        } else {
            screenHistory.add(destination)
        }
        screen = destination
    }

    fun navigateScreen(destination: String) = navigateLevel(destination)

    fun goBackLevel(): Boolean {
        if (screenHistory.size <= 1) return false
        screenHistory.removeAt(screenHistory.lastIndex)
        screen = screenHistory.last()
        return true
    }

    fun goBackScreen(): Boolean = goBackLevel()

    fun replaceCurrentLevel(destination: String) {
        if (destination.isBlank()) return
        if (screenHistory.isEmpty()) screenHistory.add(destination)
        else screenHistory[screenHistory.lastIndex] = destination
        screen = destination
    }'''
new_navigation = '''    private var textRecordExitPending = false

    private fun readAndSaveLiveTextBeforeLeaving(onSaved: () -> Unit) {
        if (screen != "layout") {
            onSaved()
            return
        }
        if (textRecordExitPending) return

        val readLiveText = jsResult
        if (readLiveText == null) {
            message = "文案内容尚未就绪，请稍后再退出"
            return
        }

        textRecordExitPending = true
        val script = "(function(){var area=document.getElementById('previewArea')||document.querySelector('[data-preview-root]');if(!area)return JSON.stringify({ok:false,text:''});var text=(area.innerText||area.textContent||'').trim();return JSON.stringify({ok:true,text:text});})()"
        readLiveText(script) { raw ->
            val decoded = runCatching {
                org.json.JSONTokener(raw ?: "null").nextValue()
            }.getOrNull()
            val payload = when (decoded) {
                is String -> runCatching { org.json.JSONObject(decoded) }.getOrNull()
                is org.json.JSONObject -> decoded
                else -> null
            }
            if (payload == null || !payload.optBoolean("ok", false)) {
                textRecordExitPending = false
                message = "未能读取当前文案，内容未保存，请重试"
            } else {
                val body = payload.optString("text").replace("\\r\\n", "\\n").trim()
                if (body.isNotBlank()) {
                    RecordLibraryStore.captureTextRecord(
                        getApplication<android.app.Application>(),
                        body
                    )
                }
                // Empty new drafts are intentionally not created; existing records are never erased by an empty exit.
                textRecordExitPending = false
                onSaved()
            }
        }
    }

    private fun navigateLevelNow(destination: String) {
        if (destination.isBlank() || destination == screen) return
        // Re-entering an existing ancestor returns to it instead of creating a duplicate level.
        val ancestorIndex = screenHistory.indexOfLast { it == destination }
        if (ancestorIndex >= 0) {
            while (screenHistory.lastIndex > ancestorIndex) {
                screenHistory.removeAt(screenHistory.lastIndex)
            }
        } else {
            screenHistory.add(destination)
        }
        screen = destination
    }

    fun navigateLevel(destination: String) {
        if (destination.isBlank() || destination == screen) return
        readAndSaveLiveTextBeforeLeaving { navigateLevelNow(destination) }
    }

    fun navigateScreen(destination: String) = navigateLevel(destination)

    private fun popLevelNow(): Boolean {
        if (screenHistory.size <= 1) return false
        screenHistory.removeAt(screenHistory.lastIndex)
        screen = screenHistory.last()
        return true
    }

    fun goBackLevel(): Boolean {
        if (screenHistory.size <= 1) return false
        if (screen == "layout") {
            readAndSaveLiveTextBeforeLeaving { popLevelNow() }
            return true
        }
        return popLevelNow()
    }

    fun goBackScreen(): Boolean = goBackLevel()

    fun replaceCurrentLevel(destination: String) {
        if (destination.isBlank() || destination == screen) return
        readAndSaveLiveTextBeforeLeaving {
            if (screenHistory.isEmpty()) screenHistory.add(destination)
            else screenHistory[screenHistory.lastIndex] = destination
            screen = destination
        }
    }'''
if old_navigation in vm:
    vm = vm.replace(old_navigation, new_navigation, 1)
elif new_navigation not in vm:
    raise SystemExit("AppViewModel navigation block not found; refusing partial autosave patch")
if "private fun readAndSaveLiveTextBeforeLeaving" not in vm or "RecordLibraryStore.captureTextRecord(" not in vm:
    raise SystemExit("Live text autosave hook verification failed")
vm_path.write_text(vm, encoding="utf-8")

main = main_path.read_text(encoding="utf-8")
old_route = '''                        vm.screen == "layout" -> {
                            DisposableEffect(vm) {
                                onDispose { RecordLibraryStore.captureTextRecord(this@MainActivity, vm.ui.copyLines) }
                            }
                            LayoutScreen(vm)
                        }'''
new_route = '''                        vm.screen == "layout" -> LayoutScreen(vm)'''
if old_route in main:
    main = main.replace(old_route, new_route, 1)
elif new_route not in main:
    raise SystemExit("MainActivity layout route anchor missing; refusing stale copyLines fallback")
if "onDispose { RecordLibraryStore.captureTextRecord(this@MainActivity, vm.ui.copyLines) }" in main:
    raise SystemExit("Stale copyLines onDispose autosave remains")
main_path.write_text(main, encoding="utf-8")

store = store_path.read_text(encoding="utf-8")
if "fun captureTextRecord(context: Context, bodyText: String)" not in store:
    raise SystemExit("RecordLibraryStore live-string overload missing; check overlay source installation")
if 'records.firstOrNull { it.title.trim() == title.trim() }' not in store:
    raise SystemExit("Same-name record reuse rule missing")
print("Verified: all exits from the text editor read live WebView text, save by active ID/name, and no longer save stale copyLines on disposal.")
