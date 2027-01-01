from pathlib import Path
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
s=p.read_text(encoding="utf-8")
def once(old,new,label):
    global s
    if new in s: return
    if s.count(old)!=1: raise SystemExit(label + ": expected one anchor, found " + str(s.count(old)))
    s=s.replace(old,new,1)
once('    val route = routeStack.last()\n', '    val route = routeStack.last()\n    val routeKey = route.substringBefore(":")\n    val routeArgument = route.substringAfter(":", "").takeIf { it.isNotBlank() }\n', "route parser")
once('        val title = when (route) { "settings" -> "设置"; "accounts" -> "账号"; "texts" -> "文案"; "styles" -> "样式"; "layouts" -> "版式"; "more" -> "更多"; "backup" -> "备份"; "official" -> "公众号"; else -> "我的" }', '        val title = when (routeKey) { "settings" -> "设置"; "accounts" -> "账号"; "texts" -> "文案"; "styles" -> "样式"; "layouts" -> "版式"; "more" -> "更多"; "backup" -> "备份"; "official" -> "公众号"; else -> "我的" }', "route title")
once('            when (route) {\n                "settings" -> ThemeSettingsPage(vm)\n                "accounts" -> AccountsPage(vm)', '            when (routeKey) {\n                "settings" -> ThemeSettingsPage(vm, routeArgument)\n                "accounts" -> AccountsPage(vm, routeArgument)', "route dispatcher")
once('                "more" -> MorePage(vm)', '                "more" -> MorePage(vm, routeArgument ?: "emoji")', "More dispatcher")
once('private fun AccountsPage(vm: AppViewModel) {\n    var edit by remember { mutableStateOf<Account?>(null) }\n    var isNew by remember { mutableStateOf(false) }', 'private fun AccountsPage(vm: AppViewModel, initialAccountId: String? = null) {\n    var edit by remember { mutableStateOf<Account?>(null) }\n    var isNew by remember { mutableStateOf(false) }\n    LaunchedEffect(initialAccountId, vm.data.accounts) {\n        val target = initialAccountId?.let { id -> vm.data.accounts.firstOrNull { it.id == id } }\n        if (target != null) { edit = target; isNew = false }\n    }', "account editor")
once('private fun MorePage(vm: AppViewModel) {\n    Box(Modifier.fillMaxSize()) {\n    var tab by remember { mutableStateOf("emoji") }', 'private fun MorePage(vm: AppViewModel, initialTab: String = "emoji") {\n    Box(Modifier.fillMaxSize()) {\n    var tab by remember(initialTab) { mutableStateOf(initialTab.takeIf { value -> value in setOf("emoji", "history", "gif", "image") } ?: "emoji") }', "More tab selector")
p.write_text(s,encoding="utf-8")
print("Installed exact More-tab and account-editor destinations.")
