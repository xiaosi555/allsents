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
once('private fun MorePage(vm: AppViewModel) {\n    Box(Modifier.fillMaxSize()) {\n    var tab by remember { mutableStateOf("emoji") }\n    var editKey by remember { mutableStateOf<String?>(null) }     // 正在编辑条目的 id；"new" 表示新增\n    var editing by remember { mutableStateOf(false) }', 'private fun MorePage(vm: AppViewModel, initialDestination: String = "emoji") {\n    Box(Modifier.fillMaxSize()) {\n    val destinationParts = remember(initialDestination) { initialDestination.split(":", limit = 2) }\n    val requestedTab = destinationParts.firstOrNull().orEmpty()\n    val requestedItemId = destinationParts.getOrNull(1)\n    var tab by remember(initialDestination) { mutableStateOf(requestedTab.takeIf { value -> value in setOf("emoji", "history", "gif", "image") } ?: "emoji") }\n    var editKey by remember(initialDestination) { mutableStateOf(requestedItemId) }\n    var editing by remember(initialDestination) { mutableStateOf(false) }', "More item destination")
p.write_text(s,encoding="utf-8")
installed = p.read_text(encoding="utf-8")
for marker in ('initialDestination: String = "emoji"', "requestedItemId = destinationParts.getOrNull(1)", "mutableStateOf(requestedItemId)"):
    if marker not in installed:
        raise SystemExit("More item direct-open verification failed: " + marker)
print("Installed and verified exact More-tab and item destinations, plus account editor routing.")
