from pathlib import Path
import re
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/LayoutScreen.kt")
s=p.read_text(encoding="utf-8")
if "import androidx.compose.material.icons.outlined.Palette\n" not in s:
 s=s.replace("import androidx.compose.material.icons.Icons\n","import androidx.compose.material.icons.Icons\nimport androidx.compose.material.icons.outlined.Palette\n")
if "import androidx.compose.foundation.Image\n" not in s:
 s=s.replace("import androidx.compose.foundation.BorderStroke\n","import androidx.compose.foundation.BorderStroke\nimport androidx.compose.foundation.Image\n")
if "import androidx.compose.ui.res.painterResource\n" not in s:
 s=s.replace("import androidx.compose.ui.platform.LocalDensity\n","import androidx.compose.ui.platform.LocalDensity\nimport androidx.compose.ui.res.painterResource\n")
if "import com.shiwanju.app.R\n" not in s:
 s=s.replace("import com.shiwanju.app.data.LayoutItem\n","import com.shiwanju.app.R\nimport com.shiwanju.app.data.LayoutItem\n")
toolbar='''@Composable
private fun TopBar(vm: AppViewModel) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painter = painterResource(R.drawable.app_logo), contentDescription = "拾万句", contentScale = ContentScale.Fit, modifier = Modifier.size(width = 28.dp, height = 27.dp))
        Spacer(Modifier.weight(1f))
        Text(vm.charCount.toString() + "字", color = AppColors.TextDim, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        ThemeChip(if (vm.editing) "完成" else "编辑", vm.editing) { vm.toggleEditing() }
        Spacer(Modifier.width(2.dp))
        // Xiumi-style article layout entry: palette icon immediately RIGHT of Edit.
        IconButton(
            onClick = { vm.screen = "xiumi_article_layout" },
            modifier = Modifier.size(42.dp)
        ) {
            Icon(Icons.Outlined.Palette, contentDescription = "秀米式文章排版", tint = AppColors.TextMain, modifier = Modifier.size(22.dp))
        }
    }
}'''
s,n=re.subn(r'@Composable\nprivate fun TopBar\(vm: AppViewModel\) \{.*?\n\}',lambda m:toolbar,s,count=1,flags=re.S)
if n!=1: raise SystemExit("Layout TopBar anchor not found")
old='''    var showFolderName by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) showFolderName = false
        }
    }'''
new='''    var showFolderName by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) showFolderName = false
        }
    }'''
if old not in s: raise SystemExit("ImagePanel scroll threshold anchor not found")
s=s.replace(old,new,1)
s=s.replace('vm.data.history.forEach { h -> GridCard','vm.data.history.filterNot { it.id == "1791721426948" || it.id == "1791721454725" }.forEach { h -> GridCard')
p.write_text(s,encoding="utf-8")
print("Layout toolbar, scroll threshold and text-history selector complete")