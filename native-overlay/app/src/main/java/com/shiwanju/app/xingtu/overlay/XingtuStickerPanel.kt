package com.shiwanju.app.xingtu.overlay

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.xingtu.overlay.ui.Theme
import com.shiwanju.app.xingtu.overlay.ui.press
import com.shiwanju.app.xingtu.overlay.ui.sym
import com.shiwanju.app.xingtu.overlay.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface XingtuStickerCategory {
    data object Mine : XingtuStickerCategory
    data object Shapes : XingtuStickerCategory
    data object Labels : XingtuStickerCategory
    data class Emoji(val index: Int) : XingtuStickerCategory
}
private val xingtuEmojiSets = listOf(
    "表情" to listOf("😀","😂","🥹","😍","😎","🥳","😭","😡","🤔","😴","🤯","🥺","😇","🤪","😱","🫠"),
    "爱心" to listOf("❤️","🧡","💛","💚","💙","💜","🖤","🤍","💖","💘","💝","💕","💔","❣️","💋","🫶"),
    "手势" to listOf("👍","👎","👌","✌️","🤞","🤟","🤘","👏","🙌","🙏","💪","👋","🤙","👉","👆","✊"),
    "自然" to listOf("🌸","🌹","🌻","🌈","⭐️","🌙","☀️","☁️","❄️","🔥","💧","🍀","🌊","⚡️","🍁","🌴"),
    "美食" to listOf("🍰","🍓","🍑","🍒","🍉","🍔","🍕","🍜","🍣","🍩","🍦","🧋","☕️","🍺","🥂","🍷"),
    "符号" to listOf("✨","💯","💢","💤","💬","❗️","❓","✅","❌","⭕️","🎀","🎉","🎈","👑","💎","🎵"),
)
private val xingtuStickerLabels = listOf(
    OverlayItem(text="OOTD",size=.085f,color=OverlayColor.white,boxOn=true,boxColor=OverlayColor.black,boxShape=OverlayShape.CAPSULE),
    OverlayItem(text="打卡",size=.085f,color=OverlayColor.white,boxOn=true,boxColor=OverlayColor.of(.9,.16,.2),boxShape=OverlayShape.TAG),
    OverlayItem(text="今日份快乐",size=.085f,color=OverlayColor.black,boxOn=true,boxColor=OverlayColor.of(1.0,.84,.04),boxShape=OverlayShape.MARKER),
    OverlayItem(text="Yummy!",size=.085f,color=OverlayColor.black,boxOn=true,boxColor=OverlayColor.white,boxShape=OverlayShape.BUBBLE),
    OverlayItem(text="周末愉快",size=.085f,color=OverlayColor.of(1.0,.45,.7),strokeOn=true,strokeColor=OverlayColor.white,strokeWidth=.7f),
    OverlayItem(text="NEW",size=.085f,color=OverlayColor.white,italic=true,boxOn=true,boxColor=OverlayColor.of(.9,.16,.2),boxShape=OverlayShape.SLANT),
    OverlayItem(text="Vlog",size=.085f,color=OverlayColor.white,glowOn=true,glowColor=OverlayColor.of(1.0,.3,.65),glowStrength=.8f),
    OverlayItem(text="好吃",size=.085f,color=OverlayColor.of(1.0,.84,.04),strokeOn=true,strokeColor=OverlayColor.black,strokeWidth=.6f),
    OverlayItem(text="Hello",size=.085f,color=OverlayColor.white,boxOn=true,boxColor=OverlayColor.of(.12,.2,.5),boxShape=OverlayShape.RIBBON),
    OverlayItem(text="LOVE",size=.085f,color=OverlayColor.of(.9,.16,.2),letterSpacing=.2f,boxOn=true,boxColor=OverlayColor.white,boxShape=OverlayShape.ROUNDED),
    OverlayItem(text="出发",size=.085f,color=OverlayColor.white,italic=true,boxOn=true,boxColor=OverlayColor.of(.04,.52,1.0),boxShape=OverlayShape.SLANT),
    OverlayItem(text="谢谢",size=.085f,color=OverlayColor.black,boxOn=true,boxColor=OverlayColor.of(.55,.9,.78),boxShape=OverlayShape.BUBBLE),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XingtuStickerPanel(session: XingtuOverlaySession) {
    val context= LocalContext.current
    val scope= rememberCoroutineScope()
    var category by remember { mutableStateOf<XingtuStickerCategory>(XingtuStickerCategory.Shapes) }
    var shelf by remember { mutableStateOf(XingtuStickerStore.entries(context)) }
    var busy by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf<String?>(null) }
    val picker= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri==null || busy) return@rememberLauncherForActivityResult
        busy=true
        scope.launch {
            val bitmap=withContext(Dispatchers.IO){runCatching{context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it)}}.getOrNull()}
            if(bitmap==null) issue="图片读取失败"
            else {
                val cut=withContext(Dispatchers.Default) {
                    StickerCut.finish(bitmap) ?: StickerCut.normalized(bitmap) ?: bitmap
                }
                val saved=withContext(Dispatchers.IO){XingtuStickerStore.save(context,cut)}
                if(saved==null) issue="贴纸保存失败"
                else { shelf=XingtuStickerStore.entries(context); session.addImageSticker(cut,dieCut=true) }
                if(cut !== bitmap) bitmap.recycle()
            }
            busy=false
        }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            StickerCategoryTab("我的", category == XingtuStickerCategory.Mine) { category = XingtuStickerCategory.Mine }
            StickerCategoryTab("图形", category == XingtuStickerCategory.Shapes) { category = XingtuStickerCategory.Shapes }
            StickerCategoryTab("标签", category == XingtuStickerCategory.Labels) { category = XingtuStickerCategory.Labels }
            xingtuEmojiSets.forEachIndexed { i, set ->
                StickerCategoryTab(set.first, category == XingtuStickerCategory.Emoji(i)) { category = XingtuStickerCategory.Emoji(i) }
            }
        }
        LazyVerticalGrid(columns=GridCells.Adaptive(48.dp),modifier=Modifier.fillMaxWidth().heightIn(min=92.dp,max=156.dp),contentPadding = PaddingValues(horizontal = 0.dp,vertical=2.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            when(val current=category) {
                XingtuStickerCategory.Mine -> {
                    item {
                        Column(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Theme.chip).tap{picker.launch(arrayOf("image/*"))},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                            Icon(sym("plus"),null,tint=Theme.accent,modifier=Modifier.size(18.dp))
                            Text("相册",fontSize=10.sp,color=Theme.accent)
                        }
                    }
                    items(shelf,key={it.id}) { entry ->
                        var menu by remember { mutableStateOf(false) }
                        val bitmap=remember(entry.id){XingtuStickerStore.load(entry)}
                        Box {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Theme.chip).combinedClickable(interactionSource=remember{MutableInteractionSource()},indication=null,onClick={bitmap?.let{session.addImageSticker(it)}},onLongClick={menu=true}),contentAlignment=Alignment.Center) {
                                if(bitmap!=null) Image(bitmap.asImageBitmap(),null,Modifier.fillMaxSize().padding(4.dp))
                            }
                            DropdownMenu(menu,{menu=false}) {
                                DropdownMenuItem(text={Text("删除")},onClick={menu=false;shelf=shelf.filterNot{it.id==entry.id};XingtuStickerStore.delete(entry)})
                            }
                        }
                    }
                }
                XingtuStickerCategory.Shapes -> items(StickerArt.all,key={it.id}) { piece ->
                    val thumb=remember(piece.id){StickerArt.image(piece,128)}
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Theme.chip).press{
                        scope.launch{val full=withContext(Dispatchers.Default){StickerArt.image(piece,1024)};if(full!=null)session.addImageSticker(full,dieCut=true)}
                    },contentAlignment=Alignment.Center){if(thumb!=null)BitmapImage(thumb,Modifier.fillMaxSize().padding(4.dp))}
                }
                XingtuStickerCategory.Labels -> items(xingtuStickerLabels.size) { i ->
                    val item=xingtuStickerLabels[i]
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Theme.chip).press{
                        val id=session.addText(item.text)
                        session.update(id){item.copy(id=id)}
                    },contentAlignment=Alignment.Center){Text(item.text,color=item.color.compose(),fontSize=10.sp,maxLines=1)}
                }
                is XingtuStickerCategory.Emoji -> items(xingtuEmojiSets[current.index].second) { emoji ->
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Theme.chip).tap{session.addSticker(emoji)},contentAlignment=Alignment.Center){Text(emoji,fontSize=25.sp)}
                }
            }
        }
        val selectedImage = session.selected?.takeIf { it.isImage }
        if (busy || issue != null || selectedImage != null) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) Text("正在导入…", fontSize = 12.sp, color = Theme.text, maxLines = 1, modifier = Modifier.weight(1f))
                issue?.let { Text(it, fontSize = 12.sp, color = Color(1f, .45f, .4f), maxLines = 1, modifier = Modifier.weight(1f)) }
                selectedImage?.let { item ->
                    StickerQuickOption("白边", item.strokeOn, Modifier.weight(1f)) {
                        session.update(item.id) { it.copy(strokeOn = !it.strokeOn, strokeColor = OverlayColor.white) }
                    }
                    StickerQuickOption("阴影", item.shadowOn, Modifier.weight(1f)) {
                        session.update(item.id) {
                            it.copy(shadowOn = !it.shadowOn, shadowColor = OverlayColor.black, shadowOpacity = .4f, shadowBlur = .6f, shadowDistance = .25f, shadowAngle = 90f)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun StickerQuickOption(title: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(8.dp))
            .background(Theme.chip)
            .border(1.dp, if (selected) Theme.dim.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(8.dp))
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, fontSize = 12.sp, color = if (selected) Theme.accent else Theme.text, maxLines = 1)
    }
}

@Composable
private fun StickerCategoryTab(title: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.height(44.dp).widthIn(min = 44.dp).tap(onClick = onClick).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
            color = if (selected) Theme.text else Theme.dim,
            maxLines = 1,
        )
        Box(Modifier.size(16.dp, 2.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) Theme.text else Color.Transparent))
    }
}
