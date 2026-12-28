from pathlib import Path
import shutil
root=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
def edit(name,old,new):
 p=root/name
 s=p.read_text()
 if new in s:return
 if s.count(old)!=1:raise SystemExit(f"{name}: anchor count {s.count(old)}")
 p.write_text(s.replace(old,new,1))
src=Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/GlobalSearchPage.kt")
shutil.copy2(src,root/src.name)
p=root/"HomeHubScreen.kt"
s=p.read_text()
anchor='.background(Color.White.copy(alpha = 0.20f)),'
if anchor not in s:raise SystemExit("Home search anchor missing")
s=s.replace(anchor,'.background(Color.White.copy(alpha = 0.20f))\n                            .clickable { onNavigate("global_search") },',1)
p.write_text(s)
p=root.parent/"MainActivity.kt"
s=p.read_text()
anchor='vm.screen == "home" -> HomeHubScreen(vm) { vm.navigateScreen(it) }'
if anchor not in s:raise SystemExit("Main route anchor missing")
s=s.replace(anchor,anchor+'\n                        vm.screen == "global_search" -> com.shiwanju.app.ui.GlobalSearchPage(vm, { vm.goBackLevel() }, { vm.navigateScreen(it) })',1)
p.write_text(s)
p=root/"ArticleEditorScreen.kt"
s=p.read_text()
anchor='    var sharedPhotoPickerOpen by remember'
if anchor not in s:raise SystemExit("Article editor anchor missing")
s=s.replace(anchor,'''    LaunchedEffect(Unit) {
        val preferences = context.getSharedPreferences("global_search_navigation", android.content.Context.MODE_PRIVATE)
        val target = preferences.getString("article_id", null)
        if (target != null) {
            preferences.edit().remove("article_id").apply()
            vm.data.articles.firstOrNull { it.id == target }?.let { openArticle(it) }
        }
    }
''' + anchor,1)
p.write_text(s)
print("Global search integration installed")
