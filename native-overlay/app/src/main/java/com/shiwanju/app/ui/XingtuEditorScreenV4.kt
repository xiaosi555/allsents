package com.shiwanju.app.ui

import android.content.ContentValues
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiwanju.app.data.StyleModule
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import com.shiwanju.app.xingtu.overlay.XingtuOverlaySession
import com.shiwanju.app.xingtu.overlay.XingtuGroupOverlayDocument
import com.shiwanju.app.xingtu.overlay.XingtuGroupMemberSnapshot
import com.shiwanju.app.xingtu.overlay.OverlayItem
import com.shiwanju.app.xingtu.overlay.XingtuOverlayCanvas
import com.shiwanju.app.xingtu.overlay.XingtuOverlayPanel
import com.shiwanju.app.xingtu.overlay.ui.XingtuV4CategoryActionDock
import java.io.File
import java.util.Locale


/** 醒图4编辑器沿用应用级外观设置，暗色与亮色模式同步切换。 */
object XingtuV4FixedDark {
    val bg get() = AppColors.MyBg
    val card get() = AppColors.MyCard
    val text get() = AppColors.MyText
    val subText get() = AppColors.MyDim
    val dim get() = AppColors.MyDim
    val hint get() = AppColors.TextDim
    val field get() = AppColors.Field
    val line get() = AppColors.Line
}

@Composable
private fun XingtuV4ToolButton(
    symbol: String,
    label: String,
    tint: Color = XingtuV4FixedDark.text,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 3.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (showIcon) 3.dp else 0.dp)
        ) {
            if (showIcon) {
                XingtuV4DockIcon(
                    xingtuV4IconForLabel(if (symbol == "Aa") symbol else label),
                    tint,
                    Modifier.size(23.dp)
                )
            }
            Text(
                label,
                color = tint,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun XingtuV4LayerActionLayout(
    itemCount: Int,
    content: @Composable (Int, Modifier) -> Unit
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val gap = 8.dp
        val visibleCount = itemCount.coerceAtMost(6)
        val itemWidth = ((maxWidth - gap * 5) / 6).coerceAtLeast(44.dp)
        val rowWidth = itemWidth * visibleCount + gap * (visibleCount - 1).coerceAtLeast(0)
        if (itemCount <= 6) {
            Row(
                Modifier.width(rowWidth).align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(itemCount) { index -> content(index, Modifier.width(itemWidth)) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(itemCount) { index -> content(index, Modifier.width(itemWidth)) }
            }
        }
    }
}


// Shared category dock: short sets spread evenly; long sets scroll without shrinking labels.
@Composable
private fun XingtuV4PanelActionBar(
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    tabs: List<String> = emptyList(),
    selectedTab: String = "",
    onTab: (String) -> Unit = {},
    iconlessTabs: Set<String> = emptySet()
) {
    XingtuV4CategoryActionDock(
        tabs = tabs,
        selectedTab = selectedTab,
        onTab = onTab,
        onClose = onClose,
        onConfirm = onConfirm,
        accent = AppColors.Theme,
        muted = XingtuV4FixedDark.dim,
        iconlessTabs = iconlessTabs
    )
}


@Composable
private fun XingtuV4ImageParameter(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String = "%",
    onValue: (Float) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, color = XingtuV4FixedDark.subText, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(48.dp))
        XingtuV4StyledSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = onValue,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.width(42.dp).height(26.dp).clip(RoundedCornerShape(6.dp)).background(XingtuV4FixedDark.field),
            contentAlignment = Alignment.Center
        ) {
            Text("${value.toInt()}${suffix}", color = XingtuV4FixedDark.text, fontSize = 10.sp, maxLines = 1)
        }
    }
}

private enum class XingtuV4Selection { NONE, TEXT, IMAGE, DECORATION }

private data class XingtuV4Layer(
    val id: String,
    val name: String,
    val type: String,
    val depth: Int = 0,
    val selected: Boolean = false,
    val active: Boolean = false,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val preview: String = "",
    val multiSelectMode: Boolean = false,
    val isGroup: Boolean = false,
    val memberCount: Int = 0,
    val expanded: Boolean = false,
    val groupableSelected: Boolean = false,
    val multiSelected: Boolean = false
)

private class XingtuV4Bridge(
    private val onSelection: (String) -> Unit,
    private val onChanged: (String) -> Unit,
    private val onImageSelected: (String) -> Unit,
    private val onImageStyle: (String) -> Unit,
    private val onTextFormatState: (String) -> Unit,
    private val onLayersChanged: (String) -> Unit,
    private val onExport: (String) -> Unit,
    private val onGroupExport: (String) -> Unit = {}
) {
    private val main = Handler(Looper.getMainLooper())
    @JavascriptInterface fun selectionChanged(kind: String) { main.post { onSelection(kind) } }
    @JavascriptInterface fun contentChanged(html: String) { main.post { onChanged(html) } }
    @JavascriptInterface fun imageSelected(url: String) { main.post { onImageSelected(Uri.parse(url).lastPathSegment.orEmpty()) } }
    @JavascriptInterface fun imageStyleChanged(json: String) { main.post { onImageStyle(json) } }
    @JavascriptInterface fun textFormatState(json: String) { main.post { onTextFormatState(json) } }
    @JavascriptInterface fun layersChanged(json: String) { main.post { onLayersChanged(json) } }
    @JavascriptInterface fun exportReady(dataUrl: String) { main.post { onExport(dataUrl) } }
    @JavascriptInterface fun groupExported(json: String) { main.post { onGroupExport(json) } }
}

private data class XingtuGroupEditState(
    val document: XingtuGroupOverlayDocument,
    val items: List<OverlayItem>,
    val bitmap: Bitmap,
)

private class XingtuV4AssetClient(private val context: Context, private val onReady: () -> Unit) : WebViewClient() {
    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onReady()
    }
    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
        val uri = request?.url ?: return null
        if (uri.host != "xingtu.local" || !uri.path.orEmpty().startsWith("/assets/")) return null
        val name = uri.lastPathSegment?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,120}")) } ?: return null
        val root = File(context.filesDir, "xingtu_v4_media").canonicalFile
        val file = File(root, name).canonicalFile
        if (!file.path.startsWith(root.path + File.separator) || !file.isFile) return null
        val mime = when (file.extension.lowercase(Locale.ROOT)) {
            "png" -> "image/png"; "webp" -> "image/webp"; "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"; else -> "image/jpeg"
        }
        return runCatching { WebResourceResponse(mime, null, file.inputStream()) }.getOrNull()
    }
}

private fun xingtuV4CanvasHtml(): String = """
<!doctype html><html lang="zh-CN"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<style>
*{box-sizing:border-box}html,body{margin:0;padding:0;min-height:100%;background:transparent;color:#333;font-family:-apple-system,BlinkMacSystemFont,"PingFang SC",sans-serif}
html,body{width:100%;min-height:100%;}body{overflow-x:hidden;position:relative;background:transparent;isolation:isolate}
body:before{content:"";position:fixed;inset:0;z-index:-1;pointer-events:none;background-color:var(--xingtu-bg-color,#F3F5F7);background-image:var(--xingtu-bg-image,none);background-size:cover;background-position:center;background-repeat:no-repeat;opacity:var(--xingtu-bg-opacity,1)}
#canvas{position:relative;z-index:1;isolation:isolate;width:calc(100% - 34px);max-width:640px;min-height:calc(100vh - 28px);margin:15px auto 24px;padding:30px 22px 120px;background:#fff;border-radius:5px;box-shadow:0 3px 16px rgba(37,48,41,.08);outline:none;font-size:16px;line-height:1.9;overflow-wrap:anywhere}
#canvas>*{position:relative;z-index:1}
#canvas:empty:before{content:"从这里开始写文章…";color:#b8bdb9}
#canvas>*{max-width:100%;box-sizing:border-box}
#canvas [data-group-editing-hidden="true"]{visibility:hidden!important;pointer-events:none!important}
#canvas>[data-layer-id]{translate:var(--render-translate,0px 0px);scale:var(--render-scale,1);rotate:var(--render-rotation,0deg)}
#canvas [data-deco-id]{translate:var(--render-translate,0px 0px);scale:var(--render-scale,1);rotate:var(--render-rotation,0deg)}
#canvas h1{font-size:26px;line-height:1.4;margin:24px 0 16px}#canvas h2{font-size:21px;line-height:1.5;margin:22px 0 14px}
#canvas h3{font-size:18px;line-height:1.5;margin:18px 0 12px}#canvas p{margin:0 0 14px}
#canvas blockquote{margin:18px 0;padding:10px 14px;border-left:3px solid #159765;background:#f4f8f5;color:#66716a}
#canvas img{max-width:100%;height:auto;display:block;margin:12px auto}
#canvas table{width:100%;border-collapse:collapse;table-layout:fixed}#canvas td,#canvas th{border:1px solid #dfe4e0;padding:8px;min-width:24px;vertical-align:top;overflow-wrap:anywhere;word-break:break-word}
#canvas a{color:#16865a;text-decoration:underline}#canvas hr{border:0;border-top:1px solid #e1e5e2;margin:22px 0}
#canvas video,#canvas iframe{max-width:100%}#canvas svg{max-width:100%;height:auto}
#canvas .selected{outline:1px dashed #159765;outline-offset:3px;border-radius:2px}#canvas img.selected{outline:2px solid #159765;outline-offset:2px}#canvas .multi-selected{outline:2px dashed #3987f7!important;outline-offset:3px!important;border-radius:3px}#canvas img.multi-selected{outline:2px solid #3987f7!important;outline-offset:3px!important}#canvas [data-deco].multi-selected{outline:2px dashed #3987f7!important;outline-offset:2px!important}
</style></head><body>
<div id="canvas" contenteditable="true">
<p>点击文字对象即可选中。你可以直接编辑文字，再使用下方字体、样式、排版和透明度面板。</p>
<p style="color:#92979d;font-size:12px">通过「＋图片」导入图片，图片会显示在画布中，可选中并调整透明度。</p>
</div><script>
(function(){
 const root=document.getElementById('canvas');let selectedText=null,selectedImage=null,selectedImageFrame=null,selectedDecorationId=null;let decorationSeq=0,layerSeq=0,layerClipboard=null;
  let history=[];let historyIndex=-1;let historyTimer=null;let multiSelected=new Set();let multiSelectMode=false;let formatClipboard=null;
  const HISTORY_LIMIT=101; // 初始状态之外最多保留100步可撤销操作
  function historySnapshot(){return JSON.stringify({html:root.innerHTML,style:root.getAttribute('style')||'',canvasWidth:root.dataset.canvasWidth||'',canvasHeight:root.dataset.canvasHeight||'',canvasColor:root.dataset.canvasColor||'',layerGroups:root.dataset.layerGroups||'[]'});}
  function pushHistory(){const snapshot=historySnapshot();if(historyIndex>=0&&history[historyIndex]===snapshot)return;history=history.slice(0,historyIndex+1);history.push(snapshot);if(history.length>HISTORY_LIMIT)history.shift();historyIndex=history.length-1;}
  function scheduleHistory(){clearTimeout(historyTimer);historyTimer=setTimeout(()=>{historyTimer=null;pushHistory();},250);}
  function flushHistory(){if(historyTimer!==null){clearTimeout(historyTimer);historyTimer=null;pushHistory();}}
  function restoreHistory(i){if(i<0||i>=history.length)return;clearTimeout(historyTimer);historyTimer=null;historyIndex=i;let state=null;try{state=JSON.parse(history[i]);}catch(e){}root.innerHTML=state&&typeof state.html==='string'?state.html:history[i];if(state){if(state.style)root.setAttribute('style',state.style);else root.removeAttribute('style');['canvasWidth','canvasHeight','canvasColor'].forEach(k=>{if(state[k])root.dataset[k]=state[k];else delete root.dataset[k];});root.dataset.layerGroups=state.layerGroups||'[]';}selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;multiSelected.clear();selectedGroupId='';groupOuterSelectionSnapshot=null;groupEditContext.groupId='';resetGroupEditorGestures();notifyTextFormatState();notifyChanged(false);}

  window.xingtuUndo=function(){flushHistory();if(historyIndex>0)restoreHistory(historyIndex-1);};
  window.xingtuRedo=function(){flushHistory();if(historyIndex<history.length-1)restoreHistory(historyIndex+1);};

 function notifyTextFormatState(){
  if(!window.XingtuBridge||!XingtuBridge.textFormatState)return;
  if(!selectedText||!root.contains(selectedText)){XingtuBridge.textFormatState('{}');return;}
  const style=getComputedStyle(selectedText);
  const weight=parseInt(style.fontWeight||'400',10)||400;
  const decorations=(selectedText.style.textDecorationLine||style.textDecorationLine||'none').split(/\s+/);
  XingtuBridge.textFormatState(JSON.stringify({bold:weight>=600,italic:style.fontStyle==='italic',underline:decorations.includes('underline'),strikeThrough:decorations.includes('line-through'),fontWeight:weight}));
 }
 function notifySelection(kind){
  // 统一选择状态，保证画布任意时刻只有一个有效选择目标。
  if(kind==='text'){
   if(!selectedText||!root.contains(selectedText))kind='none';
   selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
  }else if(kind==='image'){
   if(!selectedImage||!root.contains(selectedImage))kind='none';
   selectedText=null;selectedDecorationId=null;
   if(kind==='none')selectedImageFrame=null;
  }else if(kind==='decoration'){
   selectedText=null;
   if(!selectedDecorationId||!selectedImageFrame||!root.contains(selectedImageFrame))kind='none';
  }
  if(kind==='none'){
   selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
  }
  if(!multiSelectMode)multiSelected.clear();
  if(!groupEditContext.isEditing)selectedGroupId='';
  if(groupEditContext.isEditing){
   groupEditContext.selectedMemberId=kind==='decoration'?selectedDecorationId:(kind==='image'&&selectedImage?ensureLayerId(directLayer(selectedImage)):kind==='text'&&selectedText?ensureLayerId(directLayer(selectedText)):null);
  }
  refreshMultiSelectionVisuals();
  root.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));
  root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});
  if(kind==='text'&&selectedText)selectedText.classList.add('selected');
  if(kind==='image'&&selectedImage)selectedImage.classList.add('selected');
  if(kind==='decoration'&&selectedDecorationId){const frame=selectedImageFrame;const deco=frame&&frame.querySelector('[data-deco-id="'+selectedDecorationId+'"]');if(deco)deco.dataset.selected='true';}
  if(kind==='image'&&window.XingtuBridge&&XingtuBridge.imageSelected)XingtuBridge.imageSelected(selectedImage?selectedImage.src:'');
  if(window.XingtuBridge&&XingtuBridge.selectionChanged)XingtuBridge.selectionChanged(kind);
  notifyTextFormatState();
  notifyLayers();
 }
 function directLayer(node){let n=node;while(n&&n.parentElement!==root)n=n.parentElement;return n&&n.parentElement===root?n:null;}
 function ensureLayerId(node){const layer=directLayer(node);if(!layer)return '';if(!layer.dataset.layerId)layer.dataset.layerId='layer-'+(++layerSeq);return layer.dataset.layerId;}
 function refreshMultiSelectionVisuals(){
  root.querySelectorAll('.multi-selected').forEach(el=>el.classList.remove('multi-selected'));
  multiSelected.forEach(id=>{
   const deco=root.querySelector('[data-deco-id="'+id+'"]');
   if(deco){deco.classList.add('multi-selected');return;}
   const node=Array.from(root.children).find(n=>n.dataset.layerId===id);
   if(node)node.classList.add('multi-selected');
  });
 }
 function notifyLayers(){
  const normalized=normalizeImageLayers();
  if(normalized){
   clearTimeout(historyTimer);historyTimer=null;pushHistory();
   if(window.XingtuBridge&&XingtuBridge.contentChanged)XingtuBridge.contentChanged(persistentState());
  }
  refreshMultiSelectionVisuals();
  if(!window.XingtuBridge||!XingtuBridge.layersChanged)return;
  const items=[];
  const groups=readLayerGroups();
  const memberToGroup=new Map();
  groups.forEach(g=>g.memberIds.forEach(id=>{memberToGroup.set(id,g.id);if(String(id).startsWith('deco-')){const deco=groupMemberNode(id),owner=deco&&directLayer(deco);if(owner)memberToGroup.set(ensureLayerId(owner),g.id);}}));
  if(groupEditContext.groupId){
   const opened=groups.find(g=>g.id===groupEditContext.groupId);
   if(opened){
    const members=groupMembers(opened);
    items.push({id:opened.id,name:opened.name,type:'group',depth:0,active:selectedGroupId===opened.id,selected:multiSelected.has(opened.id),multiSelected:multiSelected.has(opened.id),multiSelectMode,visible:opened.visible!==false,locked:opened.locked===true,memberCount:members.length,isGroup:true,expanded:true});
    members.forEach((node,index)=>{if(node.dataset.decoId){const id=node.dataset.decoId,frame=node.closest('.xingtu-image-frame');items.push({id,name:node.dataset.kind==='sticker'?(node.alt||'贴纸'):((node.textContent||'装饰').trim().slice(0,18)||'装饰'),preview:node.tagName==='IMG'?(node.getAttribute('src')||node.src):'',type:'decoration',depth:1,active:selectedDecorationId===id,selected:selectedDecorationId===id||multiSelected.has(id),multiSelectMode,visible:getComputedStyle(node).display!=='none',locked:node.dataset.layerLocked==='1',groupableSelected:false,multiSelected:multiSelected.has(id)});}else pushLayerItem(node,index,items,1);});
   }
  }else{
   const emittedGroups=new Set();
   Array.from(root.children).forEach((node,index)=>{
    const id=ensureLayerId(node);
    const ownerId=memberToGroup.get(id);
    if(ownerId){
     if(emittedGroups.has(ownerId))return;
     emittedGroups.add(ownerId);
     const group=groups.find(g=>g.id===ownerId);
     const members=groupMembers(group);
     if(group&&members.length){
      items.push({id:group.id,name:group.name,type:'group',depth:0,active:selectedGroupId===group.id,selected:multiSelected.has(group.id),multiSelected:multiSelected.has(group.id),multiSelectMode,visible:group.visible!==false,locked:group.locked===true,memberCount:members.length,isGroup:true,expanded:false});
     }
     if(group&&group.memberIds.includes(id))return;
     pushLayerItem(node,index,items,0);
     return;
    }
    pushLayerItem(node,index,items,0);
   });
  }
  function pushLayerItem(node,index,items,depth){
   const id=ensureLayerId(node),img=node.querySelector('img:not([data-deco])'),kind=img?'image':'text';
   const text=(node.innerText||node.textContent||'').trim().replace(/\\s+/g,' ').slice(0,24);
   const isSpacer=node.dataset.emptySpacer==='1';
   const selectedRoot=selectedDecorationId?null:directLayer(selectedImage||selectedText);
   const active=!!selectedRoot&&selectedRoot===node;
   items.push({id,name:isSpacer?'空行':(img?(img.alt||'图片 '+(index+1)):(text||'文字 '+(index+1))),preview:img?(img.getAttribute('src')||img.src):'',type:isSpacer?'spacer':kind,depth:depth,active,selected:active||multiSelected.has(id),multiSelectMode,visible:getComputedStyle(node).display!=='none',locked:node.dataset.layerLocked==='1',groupableSelected:depth===0&&!memberToGroup.has(id)&&multiSelected.has(id),multiSelected:multiSelected.has(id)});
   const frame=node.querySelector('.xingtu-image-frame');
   if(frame)Array.from(frame.querySelectorAll('[data-deco]')).forEach((el,j)=>{
    if(!el.dataset.decoId)el.dataset.decoId='deco-'+(++decorationSeq);
    if(memberToGroup.has(el.dataset.decoId))return;
    const decoActive=selectedDecorationId===el.dataset.decoId;items.push({id:el.dataset.decoId,name:el.dataset.kind==='sticker'?(el.alt||'贴纸'):((el.textContent||'装饰').trim().slice(0,18)||'装饰'),preview:el.tagName==='IMG'?(el.getAttribute('src')||el.src):'',type:'decoration',depth:1,active:decoActive,selected:decoActive||multiSelected.has(el.dataset.decoId),multiSelectMode,visible:getComputedStyle(el).display!=='none',locked:el.dataset.layerLocked==='1',groupableSelected:!memberToGroup.has(el.dataset.decoId)&&multiSelected.has(el.dataset.decoId),multiSelected:multiSelected.has(el.dataset.decoId)});
   });
  }
  XingtuBridge.layersChanged(JSON.stringify(items));
 }
 function readLayerGroups(){try{return JSON.parse(root.dataset.layerGroups||'[]').filter(g=>g&&g.id&&Array.isArray(g.memberIds));}catch(e){return [];}}
 function writeLayerGroups(groups){root.dataset.layerGroups=JSON.stringify(groups);}
 function removeLayerFromGroups(id){const previous=readLayerGroups();const next=[];previous.forEach(g=>{const memberIds=g.memberIds.filter(x=>x!==id);if(memberIds.length>=2){next.push({...g,memberIds});return;}groupMembers({...g,memberIds}).forEach(n=>{if(n.dataset.groupDisplaySaved!==undefined){n.style.display=n.dataset.groupDisplaySaved;delete n.dataset.groupDisplaySaved;}});});writeLayerGroups(next);if(groupEditContext.groupId&&!next.some(g=>g.id===groupEditContext.groupId))groupEditContext.groupId='';if(selectedGroupId&&!next.some(g=>g.id===selectedGroupId))selectedGroupId='';}
 const groupEditContext={selectedMemberId:null,activeTool:null,isEditing:false};
 Object.defineProperty(groupEditContext,'groupId',{get(){return this._groupId||'';},set(value){this._groupId=value||'';this.isEditing=!!this._groupId;if(!this.isEditing){this.selectedMemberId=null;this.activeTool=null;}}});
 let selectedGroupId='';
 // Outer-canvas selection is suspended while the native group editor is active.
 // Keep its references intact so group-member selection cannot overwrite it.
 let groupOuterSelectionSnapshot=null;
 function snapshotOuterSelection(){return{selectedText,selectedImage,selectedImageFrame,selectedDecorationId,selectedGroupId,multiSelected:Array.from(multiSelected),multiSelectMode};}
 function restoreOuterSelection(){
  const saved=groupOuterSelectionSnapshot;groupOuterSelectionSnapshot=null;
  selectedText=saved&&saved.selectedText&&root.contains(saved.selectedText)?saved.selectedText:null;
  selectedImage=saved&&saved.selectedImage&&root.contains(saved.selectedImage)?saved.selectedImage:null;
  selectedImageFrame=saved&&saved.selectedImageFrame&&root.contains(saved.selectedImageFrame)?saved.selectedImageFrame:null;
  selectedDecorationId=saved&&saved.selectedDecorationId&&root.querySelector('[data-deco-id="'+saved.selectedDecorationId+'"]')?saved.selectedDecorationId:null;
  selectedGroupId=saved?saved.selectedGroupId:'';
  multiSelected=new Set(saved?saved.multiSelected.filter(id=>groupById(id)||groupMemberNode(id)):[]);
  multiSelectMode=!!(saved&&saved.multiSelectMode);
  root.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));
  root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});
  if(selectedText)selectedText.classList.add('selected');
  if(selectedImage)selectedImage.classList.add('selected');
  if(selectedDecorationId){const deco=root.querySelector('[data-deco-id="'+selectedDecorationId+'"]');if(deco){deco.dataset.selected='true';deco.style.outline='1px dashed #3987f7';}}
  refreshMultiSelectionVisuals();
 }
 function groupById(id){return readLayerGroups().find(g=>g.id===id)||null;}
 function groupMemberNode(id){if(String(id).startsWith('deco-'))return root.querySelector('[data-deco-id="'+String(id)+'"]');return Array.from(root.children).find(n=>n.dataset.layerId===id)||null;}
 function groupMembers(g){return g?g.memberIds.map(groupMemberNode).filter(Boolean):[];}
 function registerNewGroupMember(id){
  const groupId=groupEditContext.groupId;
  if(!groupId||!id)return false;
  const group=groupById(groupId);
  if(!group||group.locked===true)return false;
  if(!group.memberIds.includes(id)){
   group.memberIds.push(id);
   writeLayerGroups(readLayerGroups().map(item=>item.id===groupId?group:item));
  }
  setGroupCanvasIsolation(groupId);
  return true;
 }
 function reorderGroupMembers(g,orderedIds){if(!g||orderedIds.length!==g.memberIds.length||new Set(orderedIds).size!==g.memberIds.length||orderedIds.some(id=>!groupMemberNode(id)))return false;const rootIds=orderedIds.filter(id=>!String(id).startsWith('deco-')),nodes=rootIds.map(groupMemberNode),slots=nodes.map(n=>{const marker=document.createComment('group-slot');root.insertBefore(marker,n);return marker;});nodes.forEach(n=>n.remove());const byId=new Map(nodes.map(n=>[n.dataset.layerId,n]));rootIds.forEach((id,index)=>{const node=byId.get(id),marker=slots[index];if(node&&marker&&marker.parentNode===root)root.insertBefore(node,marker);});slots.forEach(marker=>marker.remove());const decoIds=orderedIds.filter(id=>String(id).startsWith('deco-'));const parents=new Set(decoIds.map(id=>groupMemberNode(id).parentElement));parents.forEach(parent=>{const local=decoIds.filter(id=>groupMemberNode(id).parentElement===parent);local.forEach((id,index)=>{const node=groupMemberNode(id);node.style.zIndex=String(20+(orderedIds.indexOf(id)+1)*5);});});g.memberIds=orderedIds.slice();writeLayerGroups(readLayerGroups().map(x=>x.id===g.id?g:x));return true;}
 function persistentState(){return JSON.stringify({html:root.innerHTML,style:root.getAttribute('style')||'',canvasWidth:root.dataset.canvasWidth||'',canvasHeight:root.dataset.canvasHeight||'',canvasColor:root.dataset.canvasColor||'',layerGroups:root.dataset.layerGroups||'[]'});}
 window.xingtuRestorePersistentState=function(raw){try{const s=typeof raw==='string'?JSON.parse(raw):raw;if(!s)return false;clearTimeout(historyTimer);historyTimer=null;if(typeof s.html==='string')root.innerHTML=s.html;if(s.style)root.setAttribute('style',s.style);else root.removeAttribute('style');['canvasWidth','canvasHeight','canvasColor'].forEach(k=>{if(s[k])root.dataset[k]=s[k];else delete root.dataset[k];});root.dataset.layerGroups=s.layerGroups||'[]';selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;selectedGroupId='';groupOuterSelectionSnapshot=null;groupEditContext.groupId='';resetGroupEditorGestures();multiSelectMode=false;multiSelected.clear();history=[];historyIndex=-1;notifyLayers();pushHistory();return true;}catch(e){return false;}};
 window.xingtuSelectImageByName=function(name){const target=Array.from(root.querySelectorAll('img:not([data-deco])')).find(img=>{const src=(img.getAttribute('src')||img.src||'').split('?')[0];return src.substring(src.lastIndexOf('/')+1)===String(name||'');});if(!target)return false;selectedImage=target;selectedImageFrame=ensureImageFrame(target);selectedText=null;selectedDecorationId=null;notifySelection('image');return true;};
 function isEmptyImageSpacerNode(node){
  if(!node||node.nodeType!==1||!['P','DIV'].includes(node.tagName)||node.dataset.emptySpacer==='1'||node.classList.contains('xingtu-image-frame'))return false;
  if(node.querySelector('img,svg,video,table,canvas,[data-deco],hr,input,textarea,iframe'))return false;
  const text=(node.textContent||'').replace(/[\\u200B-\\u200D\\uFEFF\\u00A0\\u3000\\s]/g,'');
  if(text)return false;
  return Array.from(node.childNodes).every(child=>child.nodeType===3||child.nodeType===1&&child.tagName==='BR'||child.nodeType===1&&child.tagName==='SPAN'&&!((child.textContent||'').replace(/[\\u200B-\\u200D\\uFEFF\\u00A0\\u3000\\s]/g,'')));
 }
 function layerContainsImage(node){return !!(node&&node.nodeType===1&&(node.matches('img')||node.querySelector('img:not([data-deco])')));}
 function normalizeImageLayers(){
  let changed=false;
  const layers=Array.from(root.children);
  layers.forEach(layer=>{
   if(!layerContainsImage(layer)||layer.tagName!=='P')return;
   const values={margin:'0',padding:'0',lineHeight:'0',fontSize:'0',minHeight:'0'};
   Object.entries(values).forEach(([key,value])=>{if(layer.style[key]!==value){layer.style[key]=value;changed=true;}});
  });
  let removed=true;
  while(removed){
   removed=false;
   const children=Array.from(root.children);
   children.forEach((node,index)=>{
    if(!isEmptyImageSpacerNode(node))return;
    let before=index-1,after=index+1;
    while(before>=0&&isEmptyImageSpacerNode(children[before]))before--;
    while(after<children.length&&isEmptyImageSpacerNode(children[after]))after++;
    if(before>=0&&layerContainsImage(children[before])||after<children.length&&layerContainsImage(children[after])){
     node.remove();changed=true;removed=true;
    }
   });
  }
  return changed;
 }
 function notifyChanged(recordHistory=true,debounceHistory=false){normalizeImageLayers();if(recordHistory){if(debounceHistory)scheduleHistory();else{clearTimeout(historyTimer);historyTimer=null;pushHistory();}}if(window.XingtuBridge&&XingtuBridge.contentChanged)XingtuBridge.contentChanged(persistentState());notifyLayers();}
 window.xingtuRefreshLayers=function(){notifyLayers();};
 function textBlock(node){if(!node)return null;if(node.nodeType===3)node=node.parentElement;return node&&node.closest?node.closest('p,h1,h2,h3,h4,h5,h6,li,blockquote,div'):null;}
 root.contentEditable='false';
 let groupGesture=null;const groupPointers=new Map();let lastGroupTap=null;
 function numberStyle(node,key,fallback){const n=parseFloat(node.style.getPropertyValue(key));return Number.isFinite(n)?n:fallback;}
 function ensureSeparatedLayerTransform(node){
  if(!node)return;
  const oldTranslate=(node.style.translate||'').trim(),match=oldTranslate.match(/^(-?[\d.]+)px(?:\s+(-?[\d.]+)px)?$/);
  if(!node.style.getPropertyValue('--member-x'))node.style.setProperty('--member-x',String(match?Number(match[1])||0:0));
  if(!node.style.getPropertyValue('--member-y'))node.style.setProperty('--member-y',String(match?Number(match[2])||0:0));
  if(!node.style.getPropertyValue('--member-scale'))node.style.setProperty('--member-scale',String(Math.max(.1,parseFloat(node.style.scale)||1)));
  if(!node.style.getPropertyValue('--member-rotation'))node.style.setProperty('--member-rotation',String(parseFloat(node.style.rotate)||0));
  if(!node.style.getPropertyValue('--group-x'))node.style.setProperty('--group-x','0');
  if(!node.style.getPropertyValue('--group-y'))node.style.setProperty('--group-y','0');
  if(!node.style.getPropertyValue('--group-scale'))node.style.setProperty('--group-scale','1');
  if(!node.style.getPropertyValue('--group-rotation'))node.style.setProperty('--group-rotation','0');
  node.style.translate='';node.style.scale='';node.style.rotate='';renderSeparatedLayerTransform(node);
 }
 function renderSeparatedLayerTransform(node){
  const mx=numberStyle(node,'--member-x',0),my=numberStyle(node,'--member-y',0),ms=numberStyle(node,'--member-scale',1),mr=numberStyle(node,'--member-rotation',0);
  const gx=numberStyle(node,'--group-x',0),gy=numberStyle(node,'--group-y',0),gs=numberStyle(node,'--group-scale',1),gr=numberStyle(node,'--group-rotation',0);
  node.style.setProperty('--render-translate',(mx+gx)+'px '+(my+gy)+'px');
  node.style.setProperty('--render-scale',String(Math.max(.1,Math.min(10,ms*gs))));
  node.style.setProperty('--render-rotation',(mr+gr)+'deg');
 }
 function setTransformPart(node,scope,part,value){node.style.setProperty('--'+scope+'-'+part,String(value));renderSeparatedLayerTransform(node);}
 function captureGroupGesture(id,mode){
  const g=groupById(id),nodes=groupMembers(g);if(!g||!nodes.length)return null;
  const items=nodes.map(node=>{ensureSeparatedLayerTransform(node);const r=node.getBoundingClientRect();return{node,gx:numberStyle(node,'--group-x',0),gy:numberStyle(node,'--group-y',0),gs:numberStyle(node,'--group-scale',1),gr:numberStyle(node,'--group-rotation',0),cx:r.left+r.width/2,cy:r.top+r.height/2};});
  const left=Math.min(...items.map(x=>x.cx)),right=Math.max(...items.map(x=>x.cx)),top=Math.min(...items.map(x=>x.cy)),bottom=Math.max(...items.map(x=>x.cy));
  return{id,mode,items,cx:(left+right)/2,cy:(top+bottom)/2,moved:false,startX:0,startY:0,distance:1,angle:0,midX:0,midY:0};
 }
 function pointerPair(){return Array.from(groupPointers.values()).slice(0,2);}
 function applyGroupGesture(){
  if(!groupGesture)return;
  const pts=pointerPair();if(!pts.length)return;
  const canvasScale=memberCanvasScale();
  if(pts.length===1){
   const p=pts[0],dx=(p.x-groupGesture.startX)/canvasScale.x,dy=(p.y-groupGesture.startY)/canvasScale.y;
   if(Math.abs(dx)+Math.abs(dy)>2)groupGesture.moved=true;
   if(groupGesture.moved)groupGesture.items.forEach(it=>{setTransformPart(it.node,'group','x',it.gx+dx);setTransformPart(it.node,'group','y',it.gy+dy);});
   return;
  }
  const a=pts[0],b=pts[1],distance=Math.max(1,Math.hypot(b.x-a.x,b.y-a.y)),angle=Math.atan2(b.y-a.y,b.x-a.x)*180/Math.PI,midX=(a.x+b.x)/2,midY=(a.y+b.y)/2;
  let delta=angle-groupGesture.angle;while(delta>180)delta-=360;while(delta< -180)delta+=360;
  const ratio=distance/groupGesture.distance;if(Math.abs(ratio-1)>.005||Math.abs(delta)>.5||Math.abs(midX-groupGesture.midX)+Math.abs(midY-groupGesture.midY)>2)groupGesture.moved=true;
  if(!groupGesture.moved)return;
  const rad=delta*Math.PI/180,cos=Math.cos(rad),sin=Math.sin(rad);
  groupGesture.items.forEach(it=>{
   const vx=it.cx-groupGesture.cx,vy=it.cy-groupGesture.cy;
   const nx=midX+(vx*cos-vy*sin)*ratio,ny=midY+(vx*sin+vy*cos)*ratio;
   setTransformPart(it.node,'group','x',it.gx+(nx-it.cx)/canvasScale.x);
   setTransformPart(it.node,'group','y',it.gy+(ny-it.cy)/canvasScale.y);
   setTransformPart(it.node,'group','scale',Math.max(.1,Math.min(10,it.gs*ratio)));
   setTransformPart(it.node,'group','rotation',it.gr+delta);
  });
 }
 let memberGesture=null;const memberPointers=new Map();
 function captureMemberGesture(id,mode){
  const node=groupMemberNode(id);if(!node)return null;
  ensureSeparatedLayerTransform(node);const r=node.getBoundingClientRect();
  const isDecoration=!!node.dataset.decoId;
  return{id,mode,node,x:numberStyle(node,'--member-x',0),y:numberStyle(node,'--member-y',0),cx:r.left+r.width/2,cy:r.top+r.height/2,scale:isDecoration?Math.max(.25,Math.min(4,Number(node.dataset.scale)||1)):numberStyle(node,'--member-scale',1),rotation:isDecoration?(Number(node.dataset.rotation)||0):numberStyle(node,'--member-rotation',0),isDecoration,startX:0,startY:0,moved:false,distance:1,angle:0,midX:0,midY:0};
 }
 function memberCanvasScale(){
  const r=root.getBoundingClientRect();
  return{x:r.width/Math.max(1,root.clientWidth||r.width),y:r.height/Math.max(1,root.clientHeight||r.height)};
 }
 function applyMemberGesture(){
  if(!memberGesture)return;const pts=Array.from(memberPointers.values()).slice(0,2);if(!pts.length)return;
  const canvasScale=memberCanvasScale();
  if(pts.length===1){const p=pts[0],dx=(p.x-memberGesture.startX)/canvasScale.x,dy=(p.y-memberGesture.startY)/canvasScale.y;if(Math.abs(dx)+Math.abs(dy)>2)memberGesture.moved=true;if(memberGesture.moved){setTransformPart(memberGesture.node,'member','x',memberGesture.x+dx);setTransformPart(memberGesture.node,'member','y',memberGesture.y+dy);}return;}
  const a=pts[0],b=pts[1],distance=Math.max(1,Math.hypot(b.x-a.x,b.y-a.y)),angle=Math.atan2(b.y-a.y,b.x-a.x)*180/Math.PI,midX=(a.x+b.x)/2,midY=(a.y+b.y)/2;let delta=angle-memberGesture.angle;while(delta>180)delta-=360;while(delta< -180)delta+=360;const ratio=distance/memberGesture.distance;
  if(Math.abs(ratio-1)>.005||Math.abs(delta)>.5||Math.abs(midX-memberGesture.midX)+Math.abs(midY-memberGesture.midY)>2)memberGesture.moved=true;
  if(memberGesture.moved){
   setTransformPart(memberGesture.node,'member','x',memberGesture.x+(midX-memberGesture.midX)/canvasScale.x);
   setTransformPart(memberGesture.node,'member','y',memberGesture.y+(midY-memberGesture.midY)/canvasScale.y);
   if(memberGesture.isDecoration){memberGesture.node.dataset.scale=String(Math.max(.25,Math.min(4,memberGesture.scale*ratio)));memberGesture.node.dataset.rotation=String(memberGesture.rotation+delta);decorationTransform(memberGesture.node);}
   else{setTransformPart(memberGesture.node,'member','scale',Math.max(.1,Math.min(10,memberGesture.scale*ratio)));setTransformPart(memberGesture.node,'member','rotation',memberGesture.rotation+delta);}
  }
 }
 root.addEventListener('pointerdown',function(ev){
  const layer=directLayer(ev.target),deco=ev.target&&ev.target.closest?ev.target.closest('[data-deco-id]'):null,id=deco?deco.dataset.decoId:(layer?ensureLayerId(layer):''),owner=id?readLayerGroups().find(g=>g.memberIds.includes(id)):null;
  if(groupEditContext.groupId){
   const active=groupById(groupEditContext.groupId);
   if(!active||active.locked===true||!active.memberIds.includes(id)){ev.preventDefault();ev.stopImmediatePropagation();return;}
   if(root.contentEditable!=='true'&&active.locked!==true){
    if(memberGesture&&memberGesture.id!==id){ev.preventDefault();ev.stopImmediatePropagation();return;}
    memberPointers.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});
    try{(deco||layer).setPointerCapture(ev.pointerId);}catch(_){}
    if(memberPointers.size===1){memberGesture=captureMemberGesture(id,'drag');if(memberGesture){memberGesture.startX=ev.clientX;memberGesture.startY=ev.clientY;}}
    else if(memberPointers.size===2&&memberGesture){memberGesture=captureMemberGesture(id,'transform');const pts=Array.from(memberPointers.values());memberGesture.distance=Math.max(1,Math.hypot(pts[1].x-pts[0].x,pts[1].y-pts[0].y));memberGesture.angle=Math.atan2(pts[1].y-pts[0].y,pts[1].x-pts[0].x)*180/Math.PI;memberGesture.midX=(pts[0].x+pts[1].x)/2;memberGesture.midY=(pts[0].y+pts[1].y)/2;}
    ev.stopImmediatePropagation();
   }
  }else{
   if(owner){
    const now=Date.now(),last=lastGroupTap;
    if(last&&last.id===owner.id&&now-last.time<420&&Math.hypot(ev.clientX-last.x,ev.clientY-last.y)<28){
     lastGroupTap=null;ev.preventDefault();ev.stopImmediatePropagation();
     window.xingtuEnterLayerGroup(owner.id);return;
    }
    lastGroupTap={id:owner.id,time:now,x:ev.clientX,y:ev.clientY};
   }
   const gestureGroupId=owner?owner.id:(groupGesture&&groupGesture.id===selectedGroupId?selectedGroupId:'');
   if(gestureGroupId){
    ev.preventDefault();ev.stopImmediatePropagation();
    if(selectedGroupId!==gestureGroupId){window.xingtuSelectLayer(gestureGroupId);return;}
    const g=groupById(gestureGroupId);if(!g||g.locked===true)return;
    groupPointers.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});
    try{root.setPointerCapture(ev.pointerId);}catch(_){}
    if(groupPointers.size===1){
     groupGesture=captureGroupGesture(gestureGroupId,'drag');
     if(groupGesture){groupGesture.startX=ev.clientX;groupGesture.startY=ev.clientY;}
    }else if(groupPointers.size===2&&groupGesture){
     groupGesture=captureGroupGesture(gestureGroupId,'transform');
     const pts=pointerPair();if(groupGesture&&pts.length===2){groupGesture.distance=Math.max(1,Math.hypot(pts[1].x-pts[0].x,pts[1].y-pts[0].y));groupGesture.angle=Math.atan2(pts[1].y-pts[0].y,pts[1].x-pts[0].x)*180/Math.PI;groupGesture.midX=(pts[0].x+pts[1].x)/2;groupGesture.midY=(pts[0].y+pts[1].y)/2;}
    }
   }
  }
 },true);
 root.addEventListener('pointermove',function(ev){
  if(groupPointers.has(ev.pointerId)){groupPointers.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});applyGroupGesture();return;}
  if(memberPointers.has(ev.pointerId)){memberPointers.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});applyMemberGesture();}
 },true);
 function finishMemberGesture(ev){
  if(!memberPointers.has(ev.pointerId))return;
  memberPointers.delete(ev.pointerId);
  if(memberPointers.size===1&&memberGesture){
   const p=Array.from(memberPointers.values())[0],id=memberGesture.id,wasMoved=memberGesture.moved;
   memberGesture=captureMemberGesture(id,'drag');if(memberGesture){memberGesture.startX=p.x;memberGesture.startY=p.y;memberGesture.moved=wasMoved;}
  }else if(memberPointers.size===0){const moved=!!(memberGesture&&memberGesture.moved);memberGesture=null;if(moved){ev.preventDefault();notifyChanged();}}
 }
 root.addEventListener('pointerup',finishMemberGesture,true);
 root.addEventListener('pointercancel',finishMemberGesture,true);
 function finishGroupGesture(ev){
  if(!groupPointers.has(ev.pointerId))return;
  groupPointers.delete(ev.pointerId);
  if(groupPointers.size===1&&groupGesture){
   const p=pointerPair()[0],id=groupGesture.id,wasMoved=groupGesture.moved;
   groupGesture=captureGroupGesture(id,'drag');
   if(groupGesture){groupGesture.startX=p.x;groupGesture.startY=p.y;groupGesture.moved=wasMoved;}
  }else if(groupPointers.size===0){
   const moved=!!(groupGesture&&groupGesture.moved);groupGesture=null;
   if(moved)notifyChanged();
  }
 }
 root.addEventListener('pointerup',finishGroupGesture,true);
 root.addEventListener('pointercancel',finishGroupGesture,true);
 root.addEventListener('lostpointercapture',function(ev){finishMemberGesture(ev);finishGroupGesture(ev);},true);
 root.addEventListener('click',function(ev){
  const clickedLayer=directLayer(ev.target),clickedDeco=ev.target&&ev.target.closest?ev.target.closest('[data-deco-id]'):null;
  const clickedLayerId=clickedDeco?clickedDeco.dataset.decoId:(clickedLayer?ensureLayerId(clickedLayer):'');
  const ownerGroup=clickedLayerId?readLayerGroups().find(g=>g.memberIds.includes(clickedLayerId)):null;
  if(groupEditContext.groupId){const activeGroup=groupById(groupEditContext.groupId);if(!activeGroup||!activeGroup.memberIds.includes(clickedLayerId)){ev.preventDefault();ev.stopPropagation();return;}}
  else if(ownerGroup){ev.preventDefault();ev.stopPropagation();window.xingtuSelectLayer(ownerGroup.id);return;}
  const lockedOwner=clickedLayerId&&readLayerGroups().some(g=>g.locked===true&&g.memberIds.includes(clickedLayerId));
  if(lockedOwner){ev.preventDefault();ev.stopPropagation();return;}
  const deco=ev.target&&ev.target.closest?ev.target.closest('[data-deco]'):null;
  if(deco){const frame=deco.closest('.xingtu-image-frame');if(frame){selectedImageFrame=frame;selectedImage=frame.querySelector('img');}selectedText=null;selectImageDecoration(deco);return;}
  const image=ev.target&&ev.target.closest?ev.target.closest('img'):null;
  if(image){selectedImage=image;selectedImageFrame=ensureImageFrame(image);selectedDecorationId=null;selectedText=null;notifySelection('image');return;}
  if(ev.target&&ev.target.closest&&ev.target.closest('.xingtu-image-frame'))return;
  const block=textBlock(ev.target);
  if(block&&root.contains(block)){selectedText=block;selectedImage=null;notifySelection('text');}
  else{selectedText=null;selectedImage=null;notifySelection('none');}
 });
 root.addEventListener('input',()=>notifyChanged(true,true));
 window.xingtuImportHtml=function(raw){
  const source=String(raw||'').trim();if(!source)return false;
  const box=document.createElement('div');
  if(/<\s*[a-z][^>]*>/i.test(source))box.innerHTML=source;
  else source.split(/\n{2,}/).filter(Boolean).forEach(line=>{const p=document.createElement('p');p.textContent=line;box.appendChild(p);});
  box.querySelectorAll('script,iframe,object,embed,meta,link').forEach(n=>n.remove());
  box.querySelectorAll('*').forEach(el=>{
   Array.from(el.attributes).forEach(a=>{if(/^on/i.test(a.name)||a.name==='contenteditable'||a.name==='draggable')el.removeAttribute(a.name);});
   ['selected','selected-block','selected-image','drop-before','drop-after','text2-selection-preview'].forEach(c=>el.classList.remove(c));
   el.removeAttribute('data-selected');el.removeAttribute('data-layer-id');el.removeAttribute('data-deco-id');
   el.style.maxWidth='100%';el.style.boxSizing='border-box';
   if(el.tagName==='IMG'){el.style.maxWidth='100%';if(!el.style.height)el.style.height='auto';el.removeAttribute('width');}
   if(el.tagName==='TABLE'){el.style.maxWidth='100%';el.style.tableLayout=el.style.tableLayout||'fixed';}
  });
  const fragment=document.createDocumentFragment();while(box.firstChild)fragment.appendChild(box.firstChild);
  if(root.children.length===2&&root.textContent.includes('点击文字对象即可选中'))root.innerHTML='';
  root.appendChild(fragment);
  Array.from(root.children).forEach((el,index)=>{el.dataset.blockId=el.dataset.blockId||'import-'+Date.now()+'-'+index;});
  selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
  notifySelection('none');notifyChanged();return true;
 };
 window.xingtuAddText=function(){
  const p=document.createElement('p');p.textContent='在这里输入文字';root.appendChild(p);
  const id=ensureLayerId(p);
  registerNewGroupMember(id);
  selectedText=p;selectedImage=null;notifySelection('text');notifyChanged();
 };
 window.xingtuBeginTextEdit=function(){
  if(!selectedText||!root.contains(selectedText))return false;
  root.contentEditable='true';selectedText.contentEditable='true';selectedText.focus();
  try{const r=document.createRange();r.selectNodeContents(selectedText);r.collapse(false);const s=window.getSelection();s.removeAllRanges();s.addRange(r);}catch(e){}
  return true;
 };
 window.xingtuEndTextEdit=function(){
  if(selectedText)selectedText.contentEditable='false';root.contentEditable='false';
  if(document.activeElement)document.activeElement.blur();
 };
 function ensureImageFrame(img){
  if(!img||!root.contains(img))return null;
  let frame=img.closest('.xingtu-image-frame');
  if(!frame){
   frame=document.createElement('div');frame.className='xingtu-image-frame';
   frame.style.cssText='position:relative;display:block;width:fit-content;max-width:100%;margin:16px auto;line-height:0;font-size:0;overflow:visible;';
   img.parentNode.insertBefore(frame,img);frame.appendChild(img);
   img.style.margin='0';img.style.display='block';img.style.maxWidth='100%';
   const wrapper=frame.parentElement;
   if(wrapper&&wrapper.parentElement===root&&wrapper.tagName==='P'){
    wrapper.style.margin='0';wrapper.style.padding='0';wrapper.style.lineHeight='0';wrapper.style.fontSize='0';wrapper.style.minHeight='0';
   }
  }
  return frame;
 }
 function activeImageFrame(){if(selectedImageFrame&&root.contains(selectedImageFrame))return selectedImageFrame;return selectedImage&&root.contains(selectedImage)?(selectedImageFrame=ensureImageFrame(selectedImage)):null;}
 function selectImageDecoration(el){if(!el)return;const frame=el.closest('.xingtu-image-frame');if(!frame)return;selectedImageFrame=frame;selectedImage=frame.querySelector('img');selectedDecorationId=el.dataset.decoId||null;selectedText=null;frame.querySelectorAll('[data-deco]').forEach(n=>{n.dataset.selected=n===el?'true':'false';n.style.outline=n===el?'1px dashed #3987f7':'none';});notifySelection('decoration');}
 function decorationTransform(el){const r=Number(el.dataset.rotation)||0,sc=Math.max(.25,Math.min(4,Number(el.dataset.scale)||1));el.style.transform='translate(-50%,-50%) rotate('+r+'deg) scale('+sc+')';}
 function bindDecoration(el){
  const active=new Map();let start=null;
  el.addEventListener('pointerdown',function(ev){
   ev.preventDefault();ev.stopPropagation();selectImageDecoration(el);
   const frame=el.closest('.xingtu-image-frame');if(!frame)return;
   try{el.setPointerCapture(ev.pointerId);}catch(_){}
   active.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});
   if(active.size===1){start={left:parseFloat(el.style.left)||50,top:parseFloat(el.style.top)||50,x:ev.clientX,y:ev.clientY,scale:Number(el.dataset.scale)||1,rotation:Number(el.dataset.rotation)||0};}
   else if(active.size===2){const a=[...active.values()];start={multi:true,distance:Math.max(1,Math.hypot(a[1].x-a[0].x,a[1].y-a[0].y)),angle:Math.atan2(a[1].y-a[0].y,a[1].x-a[0].x)*180/Math.PI,scale:Number(el.dataset.scale)||1,rotation:Number(el.dataset.rotation)||0};}
  });
  el.addEventListener('pointermove',function(ev){
   if(!active.has(ev.pointerId))return;
   active.set(ev.pointerId,{x:ev.clientX,y:ev.clientY});
   const frame=el.closest('.xingtu-image-frame'),r=frame&&frame.getBoundingClientRect();if(!r||!start)return;
   if(active.size>=2&&start.multi){
    const a=[...active.values()],distance=Math.max(1,Math.hypot(a[1].x-a[0].x,a[1].y-a[0].y)),angle=Math.atan2(a[1].y-a[0].y,a[1].x-a[0].x)*180/Math.PI;
    el.dataset.scale=String(Math.max(.25,Math.min(4,start.scale*distance/start.distance)));
    el.dataset.rotation=String(start.rotation+angle-start.angle);decorationTransform(el);
   }else if(active.size===1&&!start.multi){
    el.style.left=Math.max(0,Math.min(100,start.left+(ev.clientX-start.x)/r.width*100))+'%';
    el.style.top=Math.max(0,Math.min(100,start.top+(ev.clientY-start.y)/r.height*100))+'%';
   }
  });
  function end(ev){active.delete(ev.pointerId);if(active.size===1){const a=[...active.values()][0];start={left:parseFloat(el.style.left)||50,top:parseFloat(el.style.top)||50,x:a.x,y:a.y,scale:Number(el.dataset.scale)||1,rotation:Number(el.dataset.rotation)||0};}else if(active.size===0){start=null;notifyChanged();}}
  el.addEventListener('pointerup',end);el.addEventListener('pointercancel',end);
  el.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(el);});
 }
 window.xingtuReplaceSelectedImage=function(url,alt,notify){
  let target=selectedImage&&root.contains(selectedImage)?selectedImage:null;
  if(!target&&selectedImageFrame&&root.contains(selectedImageFrame))target=selectedImageFrame.querySelector('img');
  if(!target)return false;
  target.src=url;target.alt=alt||target.alt||'图片';selectedImage=target;selectedImageFrame=ensureImageFrame(target);
  if(notify!==false)notifySelection('image');
  notifyChanged();return true;
 };
 window.xingtuInsertImage=function(url,alt){
  let target=selectedImage&&root.contains(selectedImage)?selectedImage:null;
  if(!target&&selectedImageFrame&&root.contains(selectedImageFrame))target=selectedImageFrame.querySelector('img');
  if(target){window.xingtuReplaceSelectedImage(url,alt,true);}
  else{const layer=document.createElement('div');layer.className='xingtu-image-layer';layer.style.cssText='margin:0;padding:0;line-height:0;font-size:0;';const img=document.createElement('img');img.src=url;img.alt=alt||'图片';layer.appendChild(img);root.appendChild(layer);selectedImage=img;selectedText=null;selectedImageFrame=ensureImageFrame(img);registerNewGroupMember(ensureLayerId(layer));notifySelection('image');}
  notifyChanged();
 };
 window.xingtuApplyTextStyle=function(property,value){
  if(!selectedText||!root.contains(selectedText))return false;
  selectedText.style.setProperty(property,String(value));selectedText.getBoundingClientRect();notifyChanged();return true;
 };
 window.xingtuApplyTextCommand=function(command,value){
  if(!selectedText||!root.contains(selectedText))return false;
  const style=getComputedStyle(selectedText);
  if(command==='fontName')selectedText.style.fontFamily=value||'sans-serif';
  else if(command==='fontWeight'){const next=Math.max(100,Math.min(900,Math.round((Number(value)||400)/100)*100));selectedText.style.fontWeight=String(next);}
  else if(command==='bold'){
   const active=(parseInt(style.fontWeight||'400',10)||400)>=600;
   selectedText.style.fontWeight=active?'400':'700';
  }else if(command==='italic'){
   selectedText.style.fontStyle=style.fontStyle==='italic'?'normal':'italic';
  }else if(command==='underline'||command==='strikeThrough'){
   const token=command==='underline'?'underline':'line-through';
   const source=selectedText.style.textDecorationLine||style.textDecorationLine||'none';
   const values=new Set(source.split(/\s+/).filter(x=>x&&x!=='none'));
   if(values.has(token))values.delete(token);else values.add(token);
   selectedText.style.textDecorationLine=values.size?Array.from(values).join(' '):'none';
  }else{
   const css={justifyLeft:['text-align','left'],justifyCenter:['text-align','center'],justifyRight:['text-align','right'],justifyFull:['text-align','justify']}[command];
   if(!css)return false;
   selectedText.style.setProperty(css[0],css[1]);
  }
  selectedText.getBoundingClientRect();notifyTextFormatState();notifyChanged();return true;
 };
 window.xingtuGetSelectedImageStyle=function(){const img=selectedImage;if(!img||!root.contains(img))return {};const frame=activeImageFrame(),parent=frame&&frame.parentElement,width=parseFloat(img.style.width)||((img.getBoundingClientRect().width/(parent&&parent.clientWidth||img.parentElement&&img.parentElement.clientWidth||1))*100);let alignment='center';if(frame){const jc=getComputedStyle(frame).justifyContent;if(jc==='flex-start'||jc==='start')alignment='left';else if(jc==='flex-end'||jc==='end')alignment='right';}return {opacity:img.style.opacity===''?1:Number(img.style.opacity),width:Number.isFinite(width)?width:100,radius:parseFloat(img.style.borderRadius)||0,borderWidth:parseFloat(img.style.borderWidth)||0,alignment};};
 window.xingtuApplyImageStyle=function(property,value){if(!selectedImage||!root.contains(selectedImage))return false;selectedImage.style.setProperty(property,String(value));notifyChanged();if(window.XingtuBridge&&XingtuBridge.imageStyleChanged)XingtuBridge.imageStyleChanged(JSON.stringify(xingtuGetSelectedImageStyle()));return true;};
 window.xingtuAlignSelectedImage=function(mode){const frame=activeImageFrame();if(!frame||!selectedImage||!root.contains(selectedImage)||!['left','center','right'].includes(mode))return false;const img=selectedImage;frame.style.display='flex';frame.style.flexDirection='row';frame.style.justifyContent=mode==='left'?'flex-start':mode==='right'?'flex-end':'center';frame.style.alignItems='flex-start';frame.style.width='100%';frame.style.maxWidth='100%';frame.style.marginLeft='0';frame.style.marginRight='0';img.style.display='block';img.style.margin='0';img.style.maxWidth='100%';notifyChanged();if(window.XingtuBridge&&XingtuBridge.imageStyleChanged)XingtuBridge.imageStyleChanged(JSON.stringify(xingtuGetSelectedImageStyle()));return true;};
 window.xingtuSetImageRadius=function(value){if(!selectedImage||!root.contains(selectedImage))return false;selectedImage.style.borderRadius=Math.max(0,Number(value)||0)+'px';notifyChanged();if(window.XingtuBridge&&XingtuBridge.imageStyleChanged)XingtuBridge.imageStyleChanged(JSON.stringify(xingtuGetSelectedImageStyle()));return true;};
 window.xingtuSetImageBorder=function(width,color){if(!selectedImage||!root.contains(selectedImage))return false;const img=selectedImage;img.style.boxSizing='border-box';img.style.borderWidth=Math.max(0,Math.min(12,Number(width)||0))+'px';img.style.borderStyle='solid';img.style.borderColor=color||'#ffffff';notifyChanged();if(window.XingtuBridge&&XingtuBridge.imageStyleChanged)XingtuBridge.imageStyleChanged(JSON.stringify(xingtuGetSelectedImageStyle()));return true;};
 window.xingtuDeleteSelectedImage=function(){if(!selectedImage)return;const p=selectedImage.parentElement;selectedImage.remove();if(p&&p.tagName==='P'&&!p.textContent.trim()&&!p.querySelector('img'))p.remove();selectedImage=null;notifySelection('none');notifyChanged();};
 window.xingtuDeleteSelectedText=function(){if(!selectedText)return;selectedText.remove();selectedText=null;notifySelection('none');notifyChanged();};
 window.xingtuToggleMultiLayer=function(id){return window.xingtuSelectLayer(id);};
 window.xingtuCreateLayerGroup=function(){
  const grouped=new Set(readLayerGroups().flatMap(g=>g.memberIds));
  const selectedIds=new Set(multiSelected);
  // 只允许明确选中的未编组根图层参与编组；不静默忽略装饰层、组或失效 ID。
  const ids=Array.from(selectedIds).filter(id=>!grouped.has(id)&&groupMemberNode(id));
  if(ids.length<2||ids.length!==selectedIds.size)return false;
  // 同一图片框不能同时把整张图片和其中的装饰作为两个成员，避免重复变换。
  const selectedRoots=new Set(ids.filter(id=>!String(id).startsWith('deco-')));
  if(ids.some(id=>String(id).startsWith('deco-')&&selectedRoots.has(ensureLayerId(directLayer(groupMemberNode(id))))))return false;
  const members=ids.map(groupMemberNode);
  const groups=readLayerGroups();
  const id='group-'+Date.now().toString(36)+'-'+Math.random().toString(36).slice(2,7);
  groups.push({id,name:'编组 '+(groups.length+1),memberIds:ids,visible:true,locked:false});
  writeLayerGroups(groups);
  // 编组完成后将选择焦点切换到新组，不触碰成员节点的内容和布局。
  multiSelected.clear();
  multiSelectMode=false;
  selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
  root.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));
  root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});
  selectedGroupId=id;groupEditContext.groupId='';
  notifyChanged();
  return true;
 };
 function resetGroupEditorGestures(commitPending=false){const moved=!!((groupGesture&&groupGesture.moved)||(memberGesture&&memberGesture.moved));groupPointers.clear();memberPointers.clear();groupGesture=null;memberGesture=null;lastGroupTap=null;if(commitPending&&moved)notifyChanged();}
 document.addEventListener('visibilitychange',function(){if(document.hidden)resetGroupEditorGestures(true);});
 window.addEventListener('blur',function(){resetGroupEditorGestures(true);});
 function setGroupCanvasIsolation(id){const g=groupById(id),allowed=new Set(g?g.memberIds:[]),allowedRoots=new Set((g?g.memberIds:[]).map(mid=>String(mid).startsWith('deco-')?ensureLayerId(directLayer(groupMemberNode(mid))):mid));Array.from(root.children).forEach(node=>{const layerId=ensureLayerId(node);if(g&&allowedRoots.has(layerId))node.removeAttribute('data-group-editing-hidden');else node.setAttribute('data-group-editing-hidden','true');});Array.from(root.querySelectorAll('[data-deco-id]')).forEach(deco=>{const decoIsMember=allowed.has(deco.dataset.decoId);if(g&&decoIsMember)deco.removeAttribute('data-group-editing-hidden');else deco.setAttribute('data-group-editing-hidden','true');});}
 function clearGroupCanvasIsolation(){root.querySelectorAll('[data-group-editing-hidden]').forEach(node=>node.removeAttribute('data-group-editing-hidden'));}
 window.xingtuEnterLayerGroup=function(id){if(groupEditContext.groupId===id)return window.xingtuExitLayerGroup();const targetGroup=groupById(id);if(!targetGroup||targetGroup.locked===true)return false;groupOuterSelectionSnapshot=snapshotOuterSelection();resetGroupEditorGestures();groupEditContext.groupId=id;groupEditContext.selectedMemberId=null;groupEditContext.activeTool=null;setGroupCanvasIsolation(id);selectedGroupId=id;multiSelected.clear();multiSelectMode=false;selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;root.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});notifyLayers();if(window.XingtuBridge&&XingtuBridge.groupExported)XingtuBridge.groupExported(window.xingtuExportLayerGroup(id));return true;};
 window.xingtuExitLayerGroup=function(){resetGroupEditorGestures();clearGroupCanvasIsolation();groupEditContext.groupId='';selectedGroupId='';multiSelected.clear();multiSelectMode=false;selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;root.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});restoreOuterSelection();notifyTextFormatState();notifyLayers();return true;};
 window.xingtuSetGroupActiveTool=function(tool){if(!groupEditContext.isEditing)return false;groupEditContext.activeTool=String(tool||'').trim()||null;return true;};
 window.xingtuExportLayerGroup=function(groupId){
  const group=groupById(groupId);if(!group)return JSON.stringify({ok:false,error:'group_not_found'});
  const canvasRect=root.getBoundingClientRect();
  const members=groupMembers(group);
  const result=members.map((node,index)=>{
   const id=node.dataset.decoId||ensureLayerId(node);
   const deco=!!node.dataset.decoId;
   ensureSeparatedLayerTransform(node);
   const image=deco?(node.tagName==='IMG'?node:node.querySelector('img')):node.querySelector('img:not([data-deco])');
   const text=deco?String(node.textContent||node.alt||''):String(node.innerText||node.textContent||'');
   // Image decorations may have an alt label; that label must not make the image unsupported.
   // Text-based decorations (emoji, marks, decorative captions and glyph-shapes) stay editable as text.
   // Native geometric shapes remain the separate shape type.
   const type=image?'image':(deco?(text.trim()?'text':'unsupported'):(text.trim()?'text':(node.dataset.shape?'shape':'unsupported')));
   const rect=node.getBoundingClientRect();
   const style=getComputedStyle(node),visualStyle=image?getComputedStyle(image):style;
   const memberX=numberStyle(node,'--member-x',0),memberY=numberStyle(node,'--member-y',0);
   const groupX=numberStyle(node,'--group-x',0),groupY=numberStyle(node,'--group-y',0);
   const groupScale=numberStyle(node,'--group-scale',1),groupRotation=numberStyle(node,'--group-rotation',0);
   const memberScale=deco?Math.max(.01,Number(node.dataset.scale)||1):numberStyle(node,'--member-scale',1);
   const memberRotation=deco?(Number(node.dataset.rotation)||0):numberStyle(node,'--member-rotation',0);
   const scale=Math.max(.01,memberScale*groupScale),rotation=memberRotation+groupRotation;
   const src=image?(image.getAttribute('src')||image.src||''):'';
   const assetName=src.split('?')[0].split('/').pop()||'';
   const fontSize=parseFloat(style.fontSize)||16;
   const baseWidth=node.offsetWidth||rect.width/scale||1,baseHeight=node.offsetHeight||rect.height/scale||baseWidth;
   const source={outerHTML:node.outerHTML,style:node.getAttribute('style')||'',className:node.className||'',text,originalText:text,src,
    opacity:Number.isFinite(parseFloat(visualStyle.opacity))?parseFloat(visualStyle.opacity):1,fontWeight:style.fontWeight,fontStyle:style.fontStyle,color:style.color,
    fontSize,wrap:fontSize>0&&node.offsetWidth>0?node.offsetWidth/fontSize:0,vertical:String(style.writingMode||'').startsWith('vertical'),
    bold:(parseInt(style.fontWeight||'400',10)||400)>=600,originalBold:(parseInt(style.fontWeight||'400',10)||400)>=600,
    italic:style.fontStyle==='italic',originalItalic:style.fontStyle==='italic',
    textAlign:style.textAlign,originalTextAlign:style.textAlign,letterSpacing:parseFloat(style.letterSpacing)||0,
    lineHeight:style.lineHeight,lineSpacing:(parseFloat(style.lineHeight)||fontSize)/fontSize-1,
    fontFamily:style.fontFamily,textDecoration:style.textDecorationLine,backgroundColor:style.backgroundColor,fill:style.fill,
    textShadow:style.textShadow,webkitTextStroke:style.webkitTextStroke,padding:style.padding,borderRadius:style.borderRadius,
    writingMode:style.writingMode,
    aspect:baseWidth>0?baseHeight/baseWidth:1,
    display:style.display,visibility:style.visibility,visible:style.display!=='none'&&style.visibility!=='hidden',isDecoration:deco,memberX,memberY,memberScale,memberRotation,groupX,groupY,groupScale,groupRotation};
   return {memberId:id,type,content:text,assetName,graphicKind:node.dataset.shape||node.dataset.kind||'RECT',
    centerX:canvasRect.width?((rect.left+rect.width/2-canvasRect.left)/canvasRect.width):.5,
    centerY:canvasRect.height?((rect.top+rect.height/2-canvasRect.top)/canvasRect.height):.5,
    scale,rotationDegrees:rotation,size:canvasRect.width?(type==='text'?fontSize/canvasRect.width:baseWidth/canvasRect.width):.07,
    visible:style.display!=='none'&&style.visibility!=='hidden',locked:node.dataset.layerLocked==='1',
    zIndex:Number(style.zIndex)||index,rawHtml:node.outerHTML,sourceJson:JSON.stringify(source)};
  });
  return JSON.stringify({ok:true,groupId:group.id,name:group.name||'',canvasWidth:canvasRect.width,canvasHeight:canvasRect.height,members:result});
 };
 window.xingtuApplyLayerGroupEdit=function(groupId,raw){
 let pendingGroupNodes=[];
 let transactionSnapshot=null;
 try{
  const group=groupById(groupId);if(!group||groupEditContext.groupId!==groupId)return false;
  const updates=typeof raw==='string'?JSON.parse(raw):raw;
  if(!Array.isArray(updates)||updates.length<2)return false;
  if(updates.some(item=>!item||typeof item.memberId!=='string'||!item.memberId))return false;
  const incoming=new Map(updates.map(item=>[item.memberId,item]));
  if(incoming.size!==updates.length)return false;
  const addedItems=updates.filter(item=>!group.memberIds.includes(item.memberId));
  if(addedItems.some(item=>!['text','shape','image'].includes(item.type)||!item.rawHtml||(item.type==='image'&&!item.assetName)))return false;
  const orderedIds=updates.slice().sort((a,b)=>Number(a.zIndex||0)-Number(b.zIndex||0)).map(item=>item.memberId);
  if(orderedIds.length!==updates.length||new Set(orderedIds).size!==orderedIds.length)return false;
  const removedIds=group.memberIds.filter(id=>!incoming.has(id));
  const removedNodes=removedIds.map(groupMemberNode);
  if(removedNodes.some(node=>!node))return false;
  const originalNodes=group.memberIds.map(groupMemberNode);
  if(originalNodes.some(node=>!node))return false;
  transactionSnapshot={
   memberIds:group.memberIds.slice(),
   groupsRaw:root.dataset.layerGroups||'[]',
   nodes:originalNodes.map(node=>({
    node,
    attributes:Array.from(node.attributes).map(attribute=>[attribute.name,attribute.value]),
    innerHTML:node.innerHTML,
    parent:node.parentNode,
    nextSibling:node.nextSibling
   }))
  };
  const canvasRect=root.getBoundingClientRect();if(!canvasRect.width||!canvasRect.height)return false;
  const cssColor=(value,alpha=1)=>{
   if(!value)return 'rgba(255,255,255,'+alpha+')';
   if(typeof value==='string')return value;
   const channels=[value.r,value.g,value.b].map(v=>Math.round(Math.max(0,Math.min(1,Number(v)||0))*255));
   return 'rgba('+channels.join(',')+','+Math.max(0,Math.min(1,alpha))+')';
  };
  const createdNodes=[];
  addedItems.forEach(item=>{
   const template=document.createElement('template');template.innerHTML=String(item.rawHtml||'').trim();
   const node=template.content.firstElementChild;
   if(!node||template.content.children.length!==1||node.dataset.layerId!==item.memberId)throw new Error('invalid_new_group_member');
   createdNodes.push({item,node});
  });
  pendingGroupNodes=createdNodes.map(entry=>entry.node);
  createdNodes.forEach(({node})=>root.appendChild(node));
  if(orderedIds.some(id=>!groupMemberNode(id)))throw new Error('group_member_preflight_failed');
  const plans=updates.map(item=>{
   let node=groupMemberNode(item.memberId);
   if(!node){
    const created=createdNodes.find(entry=>entry.item.memberId===item.memberId);
    if(!created)throw new Error('missing_group_member');
    node=created.node;
   }
   const source=JSON.parse(item.sourceJson||'{}');
   const oldDisplay=node.style.display,oldVisibility=node.style.visibility;
   if(source.visible===false){node.style.display='';node.style.visibility='';}
   const rect=node.getBoundingClientRect();
   node.style.display=oldDisplay;node.style.visibility=oldVisibility;
   const dx=(Number(item.centerX)-((rect.left+rect.width/2-canvasRect.left)/canvasRect.width))*canvasRect.width;
   const dy=(Number(item.centerY)-((rect.top+rect.height/2-canvasRect.top)/canvasRect.height))*canvasRect.height;
   const angle=(Number(source.groupRotation)||0)*Math.PI/180,scale=Math.max(.01,Number(source.groupScale)||1);
   return {item,node,source,dx:(dx*Math.cos(angle)+dy*Math.sin(angle))/scale,dy:(-dx*Math.sin(angle)+dy*Math.cos(angle))/scale};
  });
  plans.forEach(({item,node})=>{
   if(!['text','shape','image'].includes(item.type))throw new Error('unsupported_group_member');
   if(item.type==='image'&&!(node.tagName==='IMG'||node.querySelector('img')))throw new Error('missing_group_image');
  });
  plans.forEach(({item,node,source,dx,dy})=>{
   ensureSeparatedLayerTransform(node);
   setTransformPart(node,'member','x',numberStyle(node,'--member-x',0)+dx);
   setTransformPart(node,'member','y',numberStyle(node,'--member-y',0)+dy);
   const groupScale=Math.max(.01,Number(source.groupScale)||1),groupRotation=Number(source.groupRotation)||0;
   const style=JSON.parse(item.sourceJson||'{}');
   if(source.isDecoration){
    node.dataset.scale=String(Math.max(.25,Math.min(4,Number(item.scale||1)/groupScale)));
    node.dataset.rotation=String(Number(item.rotationDegrees||0)-groupRotation);
    decorationTransform(node);
   }else{
    setTransformPart(node,'member','scale',Math.max(.1,Math.min(10,Number(item.scale||1)/groupScale)));
    setTransformPart(node,'member','rotation',Number(item.rotationDegrees||0)-groupRotation);
   }
   if(item.type==='image'){
    const imageNode=node.tagName==='IMG'?node:node.querySelector('img');
    if(!imageNode)throw new Error('missing_group_image');
    if(item.assetName)imageNode.src='https://xingtu.local/assets/'+encodeURIComponent(item.assetName);
    const imageWidth=Math.max(1,Number(item.size||.07)*canvasRect.width);
    if(node===imageNode){
     // A decoration sticker is the image node itself: keep its pixel width instead of
     // replacing it with 100% of the parent frame during the group write-back.
     node.style.width=imageWidth+'px';node.style.height='auto';node.style.display='block';
    }else{
     node.style.width=imageWidth+'px';node.style.maxWidth='100%';
     imageNode.style.width='100%';imageNode.style.height='auto';imageNode.style.display='block';
    }
   }
   if(item.type==='shape'){
    const shapeWidth=Math.max(1,Number(item.size||.07)*canvasRect.width);
    const shapeHeight=Math.max(1,shapeWidth*(Number(style.aspect)||1));
    node.style.width=shapeWidth+'px';node.style.height=shapeHeight+'px';
    if(style.color&&typeof style.color==='object'){
     const rgb=[style.color.r,style.color.g,style.color.b].map(v=>Math.round(Math.max(0,Math.min(1,Number(v)||0))*255));
     node.style.backgroundColor='rgb('+rgb.join(',')+')';node.style.color='rgb('+rgb.join(',')+')';node.style.fill='rgb('+rgb.join(',')+')';
    }else if(typeof style.color==='string'&&style.color){node.style.backgroundColor=style.color;node.style.color=style.color;node.style.fill=style.color;}
   }
   if(item.type==='text'){
    const nextText=String(item.content==null?'':item.content);
    if(nextText!==String(source.originalText==null?source.text:source.originalText)){
     const walker=document.createTreeWalker(node,NodeFilter.SHOW_TEXT);let textNode=walker.nextNode();
     if(textNode){textNode.nodeValue=nextText;while((textNode=walker.nextNode()))textNode.nodeValue='';}else node.appendChild(document.createTextNode(nextText));
    }
    const fontSize=Math.max(1,Number(item.size||0)*canvasRect.width);
    if(Number.isFinite(fontSize))node.style.fontSize=fontSize+'px';
    if(style.color&&typeof style.color==='object'){
     const rgb=[style.color.r,style.color.g,style.color.b].map(v=>Math.round(Math.max(0,Math.min(1,Number(v)||0))*255));
     node.style.color='rgb('+rgb.join(',')+')';
    }else if(typeof style.color==='string'&&style.color)node.style.color=style.color;
    node.style.fontWeight=style.bold?'700':'400';
    node.style.fontStyle=style.italic?'italic':'normal';
    if(style.textAlign)node.style.textAlign=style.textAlign;
    if(Number.isFinite(Number(style.letterSpacing)))node.style.letterSpacing=(Number(style.letterSpacing)*fontSize/Math.max(1,Number(source.fontSize)||fontSize))+'px';
    const originalAlign=String(source.originalTextAlign||source.textAlign||'center').toLowerCase();
    const normalizedAlign=['left','start'].includes(originalAlign)?'left':['right','end'].includes(originalAlign)?'right':'center';
    node.style.textAlign=style.textAlign===normalizedAlign?originalAlign:style.textAlign;
    node.style.fontWeight=style.bold!==Boolean(source.originalBold)?(style.bold?'700':'400'):(source.fontWeight||'400');
    node.style.fontStyle=style.italic!==Boolean(source.originalItalic)?(style.italic?'italic':'normal'):(source.fontStyle||'normal');
    node.style.lineHeight=Number(style.lineSpacing)!==0?String(Math.max(.5,1+(Number(style.lineSpacing)||0))):(source.lineHeight||'');
    node.style.writingMode=style.vertical?'vertical-rl':(source.writingMode||'horizontal-tb');
    if(Number(style.wrap)>0)node.style.width=(Number(style.wrap)*fontSize)+'px';
    node.style.webkitTextStroke=style.strokeOn?(Math.max(.1,Number(style.strokeWidth||0)*fontSize*.08)+'px '+cssColor(style.strokeColor)):(source.webkitTextStroke||'');
    const shadows=[];
    if(style.shadowOn){
     const angle=Number(style.shadowAngle||0)*Math.PI/180,dist=Number(style.shadowDistance||0)*fontSize*.5;
     shadows.push((Math.cos(angle)*dist)+'px '+(Math.sin(angle)*dist)+'px '+(Number(style.shadowBlur||0)*fontSize*.35)+'px '+cssColor(style.shadowColor,Number(style.shadowOpacity||0)));
    }
    if(style.glowOn)shadows.push('0 0 '+(Number(style.glowSize||0)*fontSize*.8)+'px '+cssColor(style.glowColor,Number(style.glowStrength||0)));
    node.style.textShadow=shadows.length?shadows.join(', '):(source.textShadow||'');
    if(style.boxOn){
     node.style.backgroundColor=cssColor(style.boxColor,Number(style.boxOpacity||1));
     const pad=Math.max(0,Number(style.boxPadding||0)*fontSize*.5);
     node.style.padding=pad+'px';
     node.style.borderRadius=style.boxShape==='ELLIPSE'?'999px':style.boxShape==='CAPSULE'?'999px':style.boxShape==='RECT'?'0':'6px';
    }else{
     node.style.backgroundColor=source.backgroundColor||'';
     node.style.padding=source.padding||'';
     node.style.borderRadius=source.borderRadius||'';
    }
   }
   const opacityValue=Number(style.opacity),opacityTarget=item.type==='image'?(node.tagName==='IMG'?node:node.querySelector('img')):node;
   if(opacityTarget)opacityTarget.style.opacity=String(Math.max(0,Math.min(1,Number.isFinite(opacityValue)?opacityValue:1)));
   node.style.display=item.visible?(source.display&&source.display!=='none'?source.display:''):'none';
   node.style.visibility=item.visible?(source.visibility&&source.visibility!=='hidden'?source.visibility:''):'hidden';
   node.dataset.layerLocked=item.locked?'1':'0';
   if(Number.isFinite(Number(item.zIndex)))node.style.zIndex=String(item.zIndex);
  });
  // 先完成成员顺序校验和重排，再移除旧成员，避免重排失败时先破坏原组。
  // reorderGroupMembers 会校验成员数量、重复 ID，以及每个成员节点是否仍存在。
  group.memberIds=orderedIds.slice();
  if(!reorderGroupMembers(group,orderedIds))throw new Error('group_member_reorder_failed');
  // 新成员与删除操作在顺序提交成功后统一落盘。
  removedNodes.forEach(node=>node.remove());
  writeLayerGroups(readLayerGroups().map(entry=>entry.id===groupId?group:entry));
  notifyChanged();window.xingtuExitLayerGroup();return true;
 }catch(error){
  pendingGroupNodes.forEach(node=>{if(node&&node.parentNode)node.remove();});
  if(transactionSnapshot){
   transactionSnapshot.nodes.forEach(snapshot=>{
    const node=snapshot.node;
    Array.from(node.attributes).forEach(attribute=>node.removeAttribute(attribute.name));
    snapshot.attributes.forEach(([name,value])=>node.setAttribute(name,value));
    node.innerHTML=snapshot.innerHTML;
   });
   transactionSnapshot.nodes.forEach(snapshot=>{
    if(snapshot.parent){
     const anchor=snapshot.nextSibling&&snapshot.nextSibling.parentNode===snapshot.parent?snapshot.nextSibling:null;
     snapshot.parent.insertBefore(snapshot.node,anchor);
    }
   });
   const restoredGroup=groupById(groupId);
   if(restoredGroup)restoredGroup.memberIds=transactionSnapshot.memberIds.slice();
   root.dataset.layerGroups=transactionSnapshot.groupsRaw;
   setGroupCanvasIsolation(groupId);
  }
  return false;
 }
};
window.xingtuGetGroupEditContext=function(){return JSON.stringify({isEditing:groupEditContext.isEditing,groupId:groupEditContext.groupId,selectedMemberId:groupEditContext.selectedMemberId,activeTool:groupEditContext.activeTool});};
 window.xingtuGetSelectedImageEditTarget=function(){const img=selectedImage&&root.contains(selectedImage)?selectedImage:null;if(!img)return JSON.stringify({ok:false});const src=(img.getAttribute('src')||img.src||'').split('?')[0],file=src.substring(src.lastIndexOf('/')+1),memberId=groupEditContext.groupId?groupEditContext.selectedMemberId:ensureLayerId(directLayer(img));return JSON.stringify({ok:!!file,groupId:groupEditContext.groupId||'',memberId:memberId||'',file});};
 window.xingtuRestoreGroupEditContext=function(groupId,memberId,tool){if(!groupId)return false;const group=groupById(groupId);if(!group||group.locked===true||!memberId||!group.memberIds.includes(memberId))return false;if(groupEditContext.groupId!==groupId){if(groupEditContext.groupId)window.xingtuExitLayerGroup();if(!window.xingtuEnterLayerGroup(groupId))return false;}const selected=window.xingtuSelectLayer(memberId);if(!selected){if(groupEditContext.groupId===groupId)window.xingtuExitLayerGroup();return false;}groupEditContext.activeTool=String(tool||'').trim()||null;return true;};
 window.xingtuUngroup=function(id){
  const groups=readLayerGroups(),g=groups.find(x=>x.id===id);if(!g)return false;
  const nodes=groupMembers(g);
  nodes.forEach(n=>{
   // 解组时把组级变换合并进成员级变换，保持当前画面位置、尺寸和角度不变。
   ensureSeparatedLayerTransform(n);
   const mx=numberStyle(n,'--member-x',0),my=numberStyle(n,'--member-y',0),ms=numberStyle(n,'--member-scale',1),mr=numberStyle(n,'--member-rotation',0);
   const gx=numberStyle(n,'--group-x',0),gy=numberStyle(n,'--group-y',0),gs=numberStyle(n,'--group-scale',1),gr=numberStyle(n,'--group-rotation',0);
   n.style.setProperty('--member-x',String(mx+gx));
   n.style.setProperty('--member-y',String(my+gy));
   n.style.setProperty('--member-scale',String(Math.max(.1,Math.min(10,ms*gs))));
   n.style.setProperty('--member-rotation',String(mr+gr));
   n.style.setProperty('--group-x','0');n.style.setProperty('--group-y','0');
   n.style.setProperty('--group-scale','1');n.style.setProperty('--group-rotation','0');
   renderSeparatedLayerTransform(n);
   if(n.dataset.groupDisplaySaved!==undefined){
    n.style.display=n.dataset.groupDisplaySaved;
    delete n.dataset.groupDisplaySaved;
   }
  });
  writeLayerGroups(groups.filter(x=>x.id!==id));
  if(groupEditContext.groupId===id){clearGroupCanvasIsolation();groupEditContext.groupId='';}
  if(selectedGroupId===id)selectedGroupId='';
  multiSelected.clear();multiSelectMode=false;
  if(selectedText&&nodes.some(n=>n===directLayer(selectedText)))selectedText=null;
  if(selectedImage&&nodes.some(n=>n===directLayer(selectedImage))){selectedImage=null;selectedImageFrame=null;}
  if(!selectedText&&!selectedImage)notifySelection('none');
  root.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));
  notifyChanged();return true;
 };
 window.xingtuRenameLayerGroup=function(id,name){const groups=readLayerGroups(),g=groups.find(x=>x.id===id);if(!g)return false;g.name=String(name||'').trim()||g.name;writeLayerGroups(groups);notifyChanged();return true;};
 window.xingtuSetGroupVisibility=function(id,v){
  const groups=readLayerGroups(),g=groups.find(x=>x.id===id);if(!g)return false;
  const nodes=groupMembers(g);
  if(nodes.length!==g.memberIds.length||nodes.length<2)return false;
  const visible=!!v;
  if(g.visible===visible)return true;
  nodes.forEach(n=>{
   if(!visible){
    if(n.dataset.groupDisplaySaved===undefined)n.dataset.groupDisplaySaved=n.style.display||'';
    n.style.display='none';
   }else if(n.dataset.groupDisplaySaved!==undefined){
    n.style.display=n.dataset.groupDisplaySaved;
    delete n.dataset.groupDisplaySaved;
   }
  });
  g.visible=visible;writeLayerGroups(groups);notifyChanged();return true;
 };
 window.xingtuSetGroupLocked=function(id,v){
  const groups=readLayerGroups(),g=groups.find(x=>x.id===id);if(!g)return false;
  const locked=!!v;
  if(g.locked===locked)return true;
  g.locked=locked;writeLayerGroups(groups);
  if(locked){
   if(groupGesture&&groupGesture.id===id){groupGesture=null;groupPointers.clear();}
   if(groupEditContext.groupId===id){
    clearGroupCanvasIsolation();groupEditContext.groupId='';selectedGroupId=id;
    multiSelected.clear();multiSelectMode=false;
    selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
    notifySelection('none');
   }
  }
  notifyLayers();notifyChanged();return true;
 };
 window.xingtuDeleteGroup=function(id){
  const g=groupById(id);if(!g)return false;
  const nodes=groupMembers(g);
  if(groupGesture&&groupGesture.id===id){groupGesture=null;groupPointers.clear();}
  nodes.forEach(n=>n.remove());
  writeLayerGroups(readLayerGroups().filter(x=>x.id!==id));
  if(groupEditContext.groupId===id){clearGroupCanvasIsolation();groupEditContext.groupId='';}
  if(selectedGroupId===id)selectedGroupId='';
  multiSelected.clear();multiSelectMode=false;
  selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
  root.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));
  root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});
  notifySelection('none');notifyChanged();return true;
 };
 window.xingtuDuplicateGroup=function(id){
  const g=groupById(id);if(!g)return false;
  const originals=groupMembers(g);
  if(originals.length<2||originals.length!==g.memberIds.length)return false;
  const copies=[];
  originals.forEach(n=>{
   const isDeco=!!n.dataset.decoId,c=n.cloneNode(true);
   c.querySelectorAll('.selected,.multi-selected').forEach(el=>el.classList.remove('selected','multi-selected'));
   if(isDeco){
    c.dataset.decoId='deco-'+(++decorationSeq);c.dataset.selected='false';c.style.outline='none';
    if(c.tagName.toLowerCase()==='path')c.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(c);});
    else bindDecoration(c);
    if(!n.parentElement)return;
    n.parentElement.appendChild(c);copies.push(c.dataset.decoId);
   }else{
    c.dataset.layerId='layer-'+(++layerSeq);
    c.querySelectorAll('[data-deco]').forEach(d=>{
     d.dataset.decoId='deco-'+(++decorationSeq);d.dataset.selected='false';d.style.outline='none';
     if(d.tagName.toLowerCase()==='path')d.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(d);});
     else bindDecoration(d);
    });
    root.appendChild(c);copies.push(c.dataset.layerId);
   }
  });
  const groups=readLayerGroups();
  const copyId='group-'+Date.now().toString(36)+'-'+Math.random().toString(36).slice(2,7);
  groups.push({id:copyId,name:g.name+' 副本',memberIds:copies,visible:g.visible!==false,locked:g.locked===true});
  writeLayerGroups(groups);notifyChanged();return true;
 };
 window.xingtuMoveGroup=function(id,direction){
  const g=groupById(id);if(!g)return false;
  const ordered=Array.from(root.children),memberSet=new Set(g.memberIds);
  const nodes=groupMembers(g).filter(n=>n.parentElement===root);
  if(nodes.length!==g.memberIds.filter(mid=>!String(mid).startsWith('deco-')).length)return false;
  if(!nodes.length){const decos=groupMembers(g);if(!decos.length)return false;return decos.every(n=>{const parent=n.parentElement;if(!parent)return false;const siblings=Array.from(parent.querySelectorAll('[data-deco-id]')),z=Number(n.style.zIndex)||20;n.style.zIndex=String(Math.max(1,z+(Number(direction)>0?1:-1)*5));return true;});}
  const first=ordered.indexOf(nodes[0]),last=ordered.indexOf(nodes[nodes.length-1]);
  const up=Number(direction)>0,target=up?ordered[first-1]:ordered[last+1];
  if(!target)return false;
  const fragment=document.createDocumentFragment();
  nodes.forEach(n=>fragment.appendChild(n));
  if(up)root.insertBefore(fragment,target);
  else root.insertBefore(fragment,target.nextSibling);
  notifyLayers();notifyChanged();return true;
 };
 window.xingtuTranslateGroup=function(id,dx,dy){const g=groupById(id);if(!g)return false;groupMembers(g).forEach(n=>{ensureSeparatedLayerTransform(n);setTransformPart(n,'group','x',numberStyle(n,'--group-x',0)+Number(dx));setTransformPart(n,'group','y',numberStyle(n,'--group-y',0)+Number(dy));});notifyChanged();return true;};
 window.xingtuToggleMultiSelectMode=function(){
  if(!multiSelectMode){
   multiSelectMode=true;
   if(selectedGroupId&&!groupEditContext.groupId&&groupById(selectedGroupId))multiSelected.add(selectedGroupId);
   else if(selectedDecorationId){
    const id=selectedDecorationId,owner=readLayerGroups().find(g=>g.memberIds.includes(id));
    if((groupEditContext.groupId&&owner&&owner.id===groupEditContext.groupId)||(!groupEditContext.groupId&&!owner))multiSelected.add(id);
   }else if(selectedImage||selectedText){
    const node=directLayer(selectedImage||selectedText);
    if(node){
     const id=ensureLayerId(node),owner=readLayerGroups().find(g=>g.memberIds.includes(id));
     if((groupEditContext.groupId&&owner&&owner.id===groupEditContext.groupId)||(!groupEditContext.groupId&&!owner))multiSelected.add(id);
    }
   }
  }else{
   multiSelectMode=false;
   multiSelected.clear();
  }
  refreshMultiSelectionVisuals();notifyLayers();return multiSelectMode;
 };
 window.xingtuSelectAllLayers=function(){
  const previousSelection=Array.from(multiSelected);
  if(selectedGroupId&&!groupEditContext.groupId&&!previousSelection.includes(selectedGroupId))previousSelection.push(selectedGroupId);
  multiSelectMode=true;
  multiSelected.clear();
  const groups=readLayerGroups();
  if(groupEditContext.groupId){
   const active=groups.find(g=>g.id===groupEditContext.groupId);
   if(active&&active.locked!==true){
    active.memberIds.forEach(id=>{
     const node=groupMemberNode(id);
     if(node&&root.contains(node)&&node.dataset.layerLocked!=='1')multiSelected.add(id);
    });
   }
  }else{
   const groupIds=new Set(groups.map(g=>g.id));
   const groupedIds=new Set(groups.flatMap(g=>g.memberIds));
   const rootGroups=groups.filter(g=>groupMembers(g).length>=2);
   const selectedGroups=previousSelection.filter(id=>groupIds.has(id));
   const selectedOrdinary=previousSelection.filter(id=>!groupIds.has(id)&&!groupedIds.has(id));
   const chooseGroups=selectedGroups.length>0||((selectedOrdinary.length===0)&&rootGroups.length>0&&Array.from(root.children).every(n=>groupedIds.has(ensureLayerId(n))));
   if(chooseGroups){
    rootGroups.forEach(g=>{if(g.locked!==true)multiSelected.add(g.id);});
   }else{
    Array.from(root.children).forEach(node=>{
     const id=ensureLayerId(node);
     if(!groupedIds.has(id)&&node.dataset.layerLocked!=='1')multiSelected.add(id);
    });
   }
  }
  refreshMultiSelectionVisuals();notifyLayers();return multiSelected.size;
 };
 window.xingtuDeselectAllLayers=function(){multiSelected.clear();refreshMultiSelectionVisuals();notifyLayers();return true;};
 window.xingtuClearMultiSelection=function(){multiSelected.clear();multiSelectMode=false;refreshMultiSelectionVisuals();notifyLayers();return true;};
 window.xingtuClearLayerSelection=function(){multiSelected.clear();multiSelectMode=false;selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;notifySelection('none');notifyLayers();return true;};
 window.xingtuSelectedLayersHtml=function(){
  const ids=new Set([...multiSelected,selectedDecorationId||(selectedImage||selectedText?ensureLayerId(directLayer(selectedImage||selectedText)):"")].filter(Boolean));
  if(!ids.size)return '';
  const out=[];
  Array.from(root.children).forEach(node=>{
   const id=ensureLayerId(node),selectedDecos=Array.from(node.querySelectorAll('[data-deco]')).filter(el=>ids.has(el.dataset.decoId));
   if(ids.has(id)){
    const clone=node.cloneNode(true);clone.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));
    clone.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});out.push(clone.outerHTML);
   }else if(selectedDecos.length){
    const clone=node.cloneNode(true);
    clone.querySelectorAll('[data-deco]').forEach(el=>{if(!selectedDecos.some(src=>src.dataset.decoId===el.dataset.decoId))el.remove();else{el.dataset.selected='false';el.style.outline='none';}});
    clone.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));out.push(clone.outerHTML);
   }
  });
  return out.join('');
 };
 window.xingtuInsertEmptyLine=function(id,where){
  const node=Array.from(root.children).find(n=>n.dataset.layerId===id);if(!node||!root.contains(node))return false;
  const p=document.createElement('p');p.dataset.emptySpacer='1';p.dataset.layerId='layer-'+(++layerSeq);
  p.style.cssText='display:block;width:100%;height:24px;min-height:24px;margin:0;padding:0;line-height:24px;';p.innerHTML='<br>';
  if(where==='before')root.insertBefore(p,node);else node.insertAdjacentElement('afterend',p);
  selectedText=p;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;multiSelected.clear();notifySelection('text');notifyChanged();return true;
 };
 window.xingtuSetLayerVisibility=function(id,v){const g=groupById(id);if(g)return window.xingtuSetGroupVisibility(id,v);
  const e=root.querySelector('[data-deco-id="'+id+'"]')||Array.from(root.children).find(n=>n.dataset.layerId===id);if(!e)return false;
  if(v){if(e.dataset.layerDisplaySaved!==undefined){e.style.display=e.dataset.layerDisplaySaved;delete e.dataset.layerDisplaySaved;}else e.style.removeProperty('display');}
  else{if(e.dataset.layerDisplaySaved===undefined)e.dataset.layerDisplaySaved=e.style.display||'';e.style.display='none';}
  if(!v&&String(id).startsWith('deco-')&&selectedDecorationId===id){selectedDecorationId=null;notifySelection(selectedImage?'image':'none');}else if(!v&&((selectedImage&&directLayer(selectedImage)===e)||(selectedText&&directLayer(selectedText)===e))){selectedImage=null;selectedText=null;selectedDecorationId=null;notifySelection('none');}
  notifyChanged();return true;
 };
 window.xingtuSetLayerLocked=function(id,v){const g=groupById(id);if(g)return window.xingtuSetGroupLocked(id,v);
  const e=root.querySelector('[data-deco-id="'+id+'"]')||Array.from(root.children).find(n=>n.dataset.layerId===id);if(!e)return false;
  e.dataset.layerLocked=v?'1':'0';
  if(v){if(e.dataset.layerPointerSaved===undefined)e.dataset.layerPointerSaved=e.style.pointerEvents||'';e.style.pointerEvents='none';}
  else{e.style.pointerEvents=e.dataset.layerPointerSaved||'';delete e.dataset.layerPointerSaved;}
  if(!String(id).startsWith('deco-'))e.contentEditable=v?'false':'';
  notifyLayers();notifyChanged();return true;
 };
 window.xingtuFormatPaint=function(id){const e=root.querySelector('[data-deco-id="'+id+'"]')||Array.from(root.children).find(n=>n.dataset.layerId===id);if(!e)return false;const cs=getComputedStyle(e),props=['color','backgroundColor','fontFamily','fontSize','fontWeight','fontStyle','lineHeight','letterSpacing','textAlign','textDecoration','textTransform','textShadow','borderColor','borderStyle','borderWidth','borderRadius','opacity'];const styles={};props.forEach(p=>{styles[p]=cs[p];});formatClipboard={styles};return true;};
 window.xingtuApplyFormatPaint=function(){if(!formatClipboard)return false;const ids=[selectedDecorationId||(selectedImage||selectedText?ensureLayerId(directLayer(selectedImage||selectedText)):"")].filter(Boolean);let applied=0;ids.forEach(id=>{const e=root.querySelector('[data-deco-id="'+id+'"]')||Array.from(root.children).find(n=>n.dataset.layerId===id);if(e){Object.entries(formatClipboard.styles).forEach(([p,v])=>{if(v)e.style[p]=v;});applied++;}});if(applied){notifyChanged();return true;}return false;};
 window.xingtuDeleteLayer=function(id){if(groupById(id))return window.xingtuDeleteGroup(id);const e=root.querySelector('[data-deco-id="'+id+'"]')||Array.from(root.children).find(n=>n.dataset.layerId===id);if(!e)return false;e.remove();removeLayerFromGroups(id);multiSelected.delete(id);if(String(id).startsWith('deco-')&&selectedDecorationId===id){selectedDecorationId=null;notifySelection(selectedImage?'image':'none');}else if(!String(id).startsWith('deco-')){if(selectedImage&&directLayer(selectedImage)===e)selectedImage=null;if(selectedText&&directLayer(selectedText)===e)selectedText=null;if(!selectedImage&&!selectedText)notifySelection('none');}notifyChanged();return true;};
 window.xingtuDeleteMulti=function(){const ids=Array.from(multiSelected);if(!ids.length){const id=selectedDecorationId||(selectedImage||selectedText?ensureLayerId(directLayer(selectedImage||selectedText)):"");return id?window.xingtuDeleteLayer(id):false;}ids.forEach(id=>{const group=groupById(id);if(group){groupMembers(group).forEach(n=>n.remove());writeLayerGroups(readLayerGroups().filter(g=>g.id!==id));if(groupEditContext.groupId===id)groupEditContext.groupId='';if(selectedGroupId===id)selectedGroupId='';return;}const el=String(id).startsWith('deco-')?root.querySelector('[data-deco-id="'+id+'"]'):Array.from(root.children).find(n=>n.dataset.layerId===id);if(el)el.remove();removeLayerFromGroups(id);});multiSelected.clear();selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;multiSelectMode=false;notifySelection('none');notifyChanged();return true;};
 window.xingtuSelectLayer=function(id){
  const activeGroup=groupEditContext.groupId?groupById(groupEditContext.groupId):null;
  const ownerGroup=readLayerGroups().find(g=>g.memberIds.includes(id));
  if((activeGroup&&activeGroup.locked===true)||(ownerGroup&&ownerGroup.locked===true))return false;
  const group=groupById(id);if(group){
   // 进入组后，组标题只表示当前上下文；不能与组内成员一起进入多选集合。
   if(groupEditContext.groupId===id)return false;
   if(multiSelectMode){
    // 多选只允许“多个组”或“多个未编组图层”其中一种，禁止混合选择。
    if(!multiSelected.has(id)&&Array.from(multiSelected).some(selectedId=>!groupById(selectedId)))return false;
    if(multiSelected.has(id))multiSelected.delete(id);else multiSelected.add(id);
   }
   else{
    selectedGroupId=id;groupEditContext.groupId='';multiSelected.clear();
    selectedText=null;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;
    root.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));
    root.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.selected='false';el.style.outline='none';});
   }
   notifyLayers();return true;
  }
  if(multiSelectMode){
   const node=groupMemberNode(id);
   if(!node||!root.contains(node))return false;
   const groups=readLayerGroups(),owner=groups.find(g=>g.memberIds.includes(id));
   if(owner&&owner.locked===true)return false;
   if(groupEditContext.groupId){
    if(!owner||owner.id!==groupEditContext.groupId)return false;
    if(Array.from(multiSelected).some(selectedId=>selectedId!==id&&!!groupById(selectedId)))return false;
   }else{
    if(owner)return false;
    if(Array.from(multiSelected).some(selectedId=>!!groupById(selectedId)))return false;
   }
   if(multiSelected.has(id))multiSelected.delete(id);else multiSelected.add(id);
   refreshMultiSelectionVisuals();notifyLayers();return true;
  }
  multiSelected.clear();
  if(String(id).startsWith('deco-')){const el=root.querySelector('[data-deco-id="'+String(id)+'"]');if(el){selectImageDecoration(el);notifyLayers();return true;}return false;}
  const node=groupMemberNode(id);if(!node)return false;
  if(!groupEditContext.groupId)selectedGroupId='';
  const img=node.querySelector('img:not([data-deco])');
  if(img){selectedImage=img;selectedImageFrame=ensureImageFrame(img);selectedText=null;selectedDecorationId=null;notifySelection('image');}
  else{selectedText=textBlock(node)||node;selectedImage=null;selectedImageFrame=null;selectedDecorationId=null;notifySelection('text');}
  notifyLayers();return true;
 };
 window.xingtuMoveLayer=function(id,direction){
  if(groupById(id))return window.xingtuMoveGroup(id,direction);
  if(groupEditContext.groupId){const g=groupById(groupEditContext.groupId),from=g?g.memberIds.indexOf(id):-1;if(g&&from>=0){const to=from+(Number(direction)>0?-1:1);if(to<0||to>=g.memberIds.length)return false;const ids=g.memberIds.slice();[ids[from],ids[to]]=[ids[to],ids[from]];if(!reorderGroupMembers(g,ids))return false;notifyChanged();return true;}}
  if(String(id).startsWith('deco-')){const el=root.querySelector('[data-deco-id="'+String(id)+'"]');if(!el)return false;const z=Number(el.style.zIndex)||20;el.style.zIndex=String(Math.max(1,z+(Number(direction)>0?1:-1)*5));notifyLayers();notifyChanged();return true;}
  const node=Array.from(root.children).find(n=>n.dataset.layerId===id);if(!node)return false;
  const siblings=Array.from(root.children),i=siblings.indexOf(node),j=i+(Number(direction)>0?-1:1);if(j<0||j>=siblings.length)return false;
  if(Number(direction)>0)root.insertBefore(node,siblings[j]);else root.insertBefore(siblings[j],node);
  notifyLayers();notifyChanged();return true;
 };
 window.xingtuMoveLayerToEnd=function(id,toFront){
  if(groupEditContext.groupId&&!groupById(id)){const g=groupById(groupEditContext.groupId);if(g&&g.memberIds.includes(id)){const ids=g.memberIds.filter(x=>x!==id);ids.splice(toFront?0:ids.length,0,id);if(!reorderGroupMembers(g,ids))return false;notifyChanged();return true;}}
  if(groupById(id)){const g=groupById(id),nodes=groupMembers(g);if(toFront)nodes.slice().reverse().forEach(n=>root.insertBefore(n,root.firstElementChild));else nodes.forEach(n=>root.appendChild(n));notifyChanged();return true;}
  if(String(id).startsWith('deco-')){
   const el=root.querySelector('[data-deco-id="'+String(id)+'"]');if(!el)return false;
   const frame=el.parentElement;if(!frame)return false;
   const nodes=Array.from(frame.querySelectorAll('[data-deco]'));
   const zValues=nodes.map(n=>Number(n.style.zIndex)||20);
   el.style.zIndex=String(toFront?Math.max(20,...zValues)+5:Math.max(1,Math.min(...zValues)-5));
   notifyLayers();notifyChanged();return true;
  }
  const node=Array.from(root.children).find(n=>n.dataset.layerId===id);if(!node)return false;
  if(toFront)root.insertBefore(node,root.firstElementChild);else root.appendChild(node);
  notifyChanged();return true;
 };
 function cloneDecoration(el){
  const copy=el.cloneNode(true);copy.dataset.decoId='deco-'+(++decorationSeq);copy.dataset.selected='false';
  if(copy.tagName.toLowerCase()==='path'){copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}
  else{copy.dataset.rotation=el.dataset.rotation||'0';copy.dataset.scale=el.dataset.scale||'1';copy.style.left=Math.min(90,(parseFloat(el.style.left)||50)+6)+'%';copy.style.top=Math.min(90,(parseFloat(el.style.top)||50)+6)+'%';copy.style.outline='none';bindDecoration(copy);copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}
  el.parentElement.appendChild(copy);registerNewGroupMember(copy.dataset.decoId);selectImageDecoration(copy);return copy;
 }
 window.xingtuCopyLayer=function(id){
  if(String(id).startsWith('deco-')){const el=root.querySelector('[data-deco-id="'+String(id)+'"]');if(el)layerClipboard={kind:'decoration',node:el.cloneNode(true)};return !!el;}
  const node=Array.from(root.children).find(n=>n.dataset.layerId===id);if(!node)return false;layerClipboard={kind:'layer',node:node.cloneNode(true)};return true;
 };
 window.xingtuPasteLayer=function(){
  if(!layerClipboard)return false;
  const copy=layerClipboard.node.cloneNode(true);
  if(layerClipboard.kind==='decoration'){
   const frame=activeImageFrame();if(!frame)return false;
   copy.dataset.decoId='deco-'+(++decorationSeq);copy.dataset.selected='false';copy.style.left='58%';copy.style.top='56%';bindDecoration(copy);copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});frame.appendChild(copy);registerNewGroupMember(copy.dataset.decoId);selectImageDecoration(copy);
  }else{
   copy.dataset.layerId='layer-'+(++layerSeq);
   copy.querySelectorAll('[data-deco]').forEach(el=>{el.dataset.decoId='deco-'+(++decorationSeq);el.dataset.selected='false';if(el.tagName.toLowerCase()!=='path'){bindDecoration(el);el.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(el);});}});
   root.appendChild(copy);registerNewGroupMember(ensureLayerId(copy));const img=copy.querySelector('img:not([data-deco])');if(img){selectedImage=img;selectedImageFrame=ensureImageFrame(img);selectedText=null;notifySelection('image');}else{selectedText=textBlock(copy)||copy;selectedImage=null;notifySelection('text');}
  }
  notifyChanged();return true;
 };
 window.xingtuDuplicateLayer=function(id){
  if(String(id).startsWith('deco-')){const el=root.querySelector('[data-deco-id="'+String(id)+'"]');if(!el)return false;cloneDecoration(el);notifyChanged();return true;}
  const node=Array.from(root.children).find(n=>n.dataset.layerId===id);if(!node)return false;
  layerClipboard={kind:'layer',node:node.cloneNode(true)};return window.xingtuPasteLayer();
 };

function addImageOverlay(kind,value){
 const frame=activeImageFrame();if(!frame){if(window.XingtuBridge)XingtuBridge.selectionChanged('none');return null;}
 const el=document.createElement('div');el.dataset.deco='1';el.dataset.kind=kind;el.dataset.decoId='deco-'+(++decorationSeq);el.dataset.selected='false';el.contentEditable='false';
 el.style.cssText='position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);z-index:20;cursor:move;user-select:none;touch-action:none;line-height:1.2;white-space:nowrap;';
 if(kind==='text'){el.textContent=value||'拾光时刻';el.style.cssText+='font-size:30px;font-weight:800;color:#fff;text-shadow:0 2px 8px #333;padding:8px 12px;';}
 else if(kind==='emoji'){el.textContent=value||'✨';el.style.fontSize='48px';}
 else if(kind==='shape'){const shapes={heart:'♥',star:'★',arrow:'➜',bubble:'▱',circle:'●',square:'■'};el.textContent=shapes[value]||'★';el.style.cssText+='font-size:58px;color:#ff6688;text-shadow:0 2px 8px #0005;';}
 else if(kind==='mark'){const marks={arrow:'↗',box:'□',circle:'◯',number:'①',highlight:'▰',spotlight:'✦'};el.textContent=marks[value]||'↗';el.style.cssText+='font-size:58px;color:#ff3b30;font-weight:800;text-shadow:0 1px 3px #fff;';}
 function select(){selectImageDecoration(el);}
 bindDecoration(el);
 el.addEventListener('click',function(ev){ev.stopPropagation();select();});frame.appendChild(el);registerNewGroupMember(el.dataset.decoId);select();notifyChanged();return el;
}
window.xingtuAddDecoration=function(kind,value){addImageOverlay(kind,value);};
window.xingtuAddImageSticker=function(url,alt){
 const frame=activeImageFrame();if(!frame)return;
 const el=document.createElement('img');el.src=url;el.alt=alt||'贴纸';el.dataset.deco='1';el.dataset.kind='sticker';el.dataset.decoId='deco-'+(++decorationSeq);el.dataset.selected='false';el.contentEditable='false';
 el.style.cssText='position:absolute;left:50%;top:50%;width:110px;height:auto;max-width:70%;z-index:25;cursor:move;touch-action:none;transform:translate(-50%,-50%);';
 bindDecoration(el);
 el.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(el);});frame.appendChild(el);registerNewGroupMember(el.dataset.decoId);selectImageDecoration(el);notifyChanged();
};
function selectedImageDecoration(){const frame=activeImageFrame();return frame?(frame.querySelector('[data-deco][data-selected="true"]')||frame.querySelector('[data-deco-id="'+selectedDecorationId+'"]')):null;}
window.xingtuDecorationCommand=function(command,value){
 const el=selectedImageDecoration();if(!el)return;
 if(command==='delete'){el.remove();selectedDecorationId=null;if(window.XingtuBridge)XingtuBridge.selectionChanged('image');}
 else if(command==='duplicate'){const copy=el.cloneNode(true);copy.dataset.decoId='deco-'+(++decorationSeq);copy.dataset.selected='false';if(el.tagName.toLowerCase()==='path'){copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}else{copy.dataset.rotation=el.dataset.rotation||'0';copy.dataset.scale=el.dataset.scale||'1';copy.style.left='58%';copy.style.top='56%';copy.style.outline='none';bindDecoration(copy);copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}el.parentElement.appendChild(copy);registerNewGroupMember(copy.dataset.decoId);selectImageDecoration(copy);}
 else if(command==='enlarge'||command==='reduce'){const factor=command==='enlarge'?1.12:0.89;el.dataset.scale=String(Math.max(.25,Math.min(4,(Number(el.dataset.scale)||1)*factor)));decorationTransform(el);}
 else if(command==='color'){el.style.color=value;el.style.fill=value;}
 else if(command==='stroke'){el.style.webkitTextStroke='1.5px '+value;el.style.paintOrder='stroke fill';}
 else if(command==='textBackground'){el.style.background='rgba(0,0,0,.58)';el.style.padding='7px 12px';el.style.borderRadius='7px';}
 else if(command==='clearBackground'){el.style.background='transparent';el.style.padding='0';el.style.borderRadius='0';}
 else if(command==='glow'){el.style.textShadow='0 0 5px currentColor,0 0 14px currentColor,0 0 24px currentColor';}
 else if(command==='rotateLeft'||command==='rotateRight'){const angle=(Number(el.dataset.rotation)||0)+(command==='rotateRight'?15:-15);el.dataset.rotation=String(angle);decorationTransform(el);}
 else if(command==='shadow'){el.style.textShadow='0 2px 10px #0008';}
 else if(command==='edit'){const next=prompt('编辑装饰文字',el.textContent||'');if(next!==null)el.textContent=next;}
 else if(command==='opacity'){el.style.opacity=value;}
 selectImageDecoration(el);notifyChanged();
};
window.xingtuDeleteSelectedDecoration=function(){const el=selectedImageDecoration();if(el)el.remove();selectedDecorationId=null;if(window.XingtuBridge)XingtuBridge.selectionChanged('image');notifyChanged();};
window.xingtuExportImage=async function(){
 try{
  const frame=activeImageFrame();const img=frame&&frame.querySelector(':scope > img');
  if(!frame||!img)throw new Error('请先选中一张图片');
  if(!img.complete)await new Promise((resolve,reject)=>{img.onload=resolve;img.onerror=()=>reject(new Error('原图加载失败'));});
  const rect=frame.getBoundingClientRect(),scale=Math.max(1,Math.min(3,(img.naturalWidth||rect.width)/Math.max(1,img.getBoundingClientRect().width)));
  const width=Math.max(1,Math.round(rect.width*scale)),height=Math.max(1,Math.round(rect.height*scale));
  const canvas=document.createElement('canvas');canvas.width=width;canvas.height=height;const ctx=canvas.getContext('2d');
  const bg=getComputedStyle(frame).backgroundColor;
  if(bg&&bg!=='rgba(0, 0, 0, 0)') {ctx.fillStyle=bg;ctx.fillRect(0,0,width,height);}
  const ir=img.getBoundingClientRect(),fr=frame.getBoundingClientRect(),ix=(ir.left-fr.left)*scale,iy=(ir.top-fr.top)*scale,iw=ir.width*scale,ih=ir.height*scale;
  ctx.save();ctx.globalAlpha=Number(getComputedStyle(img).opacity)||1;ctx.drawImage(img,ix,iy,iw,ih);ctx.restore();
  const nodes=Array.from(frame.querySelectorAll('[data-deco]')).filter(el=>el.dataset.kind!=='doodle');
  for(const el of nodes){
   const r=el.getBoundingClientRect(),x=(r.left-fr.left+r.width/2)*scale,y=(r.top-fr.top+r.height/2)*scale;
   const style=getComputedStyle(el),angle=(Number(el.dataset.rotation)||0)*Math.PI/180,sc=Number(el.dataset.scale)||1;
   ctx.save();ctx.translate(x,y);ctx.rotate(angle);ctx.scale(sc,sc);ctx.globalAlpha=Number(style.opacity)||1;
   if(el.tagName.toLowerCase()==='img'){
    if(!el.complete)await new Promise((resolve,reject)=>{el.onload=resolve;el.onerror=()=>reject(new Error('贴纸加载失败'));});
    ctx.drawImage(el,-r.width*scale/2,-r.height*scale/2,r.width*scale,r.height*scale);
   }else{
    const fontSize=parseFloat(style.fontSize)||24;ctx.font=style.font;ctx.textAlign='center';ctx.textBaseline='middle';
    const txt=el.textContent||'';const metrics=ctx.measureText(txt);const padL=parseFloat(style.paddingLeft)||0,padR=parseFloat(style.paddingRight)||0,padT=parseFloat(style.paddingTop)||0,padB=parseFloat(style.paddingBottom)||0;
    const bw=Math.max(r.width,metrics.width+padL+padR)*scale,bh=Math.max(r.height,fontSize+padT+padB)*scale;
    if(style.backgroundColor&&style.backgroundColor!=='rgba(0, 0, 0, 0)'){ctx.fillStyle=style.backgroundColor;ctx.fillRect(-bw/2,-bh/2,bw,bh);}
    ctx.font=style.font.replace(/(\d+(?:\.\d+)?)px/,(_,n)=>(Number(n)*scale)+'px');
    if(style.textShadow&&style.textShadow!=='none'){ctx.shadowColor=style.color;ctx.shadowBlur=fontSize*.45*scale;}
    if(style.webkitTextStrokeWidth&&style.webkitTextStrokeWidth!=='0px'){ctx.lineWidth=3*scale;ctx.strokeStyle=style.webkitTextStrokeColor||'#fff';ctx.strokeText(txt,0,0);}
    ctx.fillStyle=style.color||'#fff';ctx.fillText(txt,0,0);
   }
   ctx.restore();
  }
  const svg=frame.querySelector('svg#xingtu-doodle-layer');
  if(svg){const xml=new XMLSerializer().serializeToString(svg);const blob=new Blob([xml],{type:'image/svg+xml;charset=utf-8'});const url=URL.createObjectURL(blob);try{const overlay=new Image();await new Promise((resolve,reject)=>{overlay.onload=resolve;overlay.onerror=reject;overlay.src=url;});ctx.drawImage(overlay,0,0,width,height);}finally{URL.revokeObjectURL(url);}}
  const data=canvas.toDataURL('image/png');if(window.XingtuBridge&&XingtuBridge.exportReady)XingtuBridge.exportReady(data);
 }catch(e){if(window.XingtuBridge&&XingtuBridge.exportReady)XingtuBridge.exportReady('ERROR:'+String(e&&e.message||e));}
};
window.xingtuSetFrame=function(kind){
 const frame=activeImageFrame();if(!frame)return;
 frame.style.boxShadow=kind==='film'?'inset 0 0 0 12px #171717, inset 0 0 0 15px #eee':kind==='polaroid'?'0 0 0 12px #fff, 0 3px 12px #0003':kind==='stamp'?'0 0 0 10px #fff, 0 0 0 12px #333':'0 0 0 7px #fff';notifyChanged();
};
window.xingtuSetBackdrop=function(kind){
 const frame=activeImageFrame();if(!frame)return;
 const colors={white:'#fff',cream:'#f4eadb',black:'#171717',pink:'#ffe2eb',blue:'#e3f1ff',gradient:'linear-gradient(135deg,#fbc2eb,#a6c1ee)',dots:'radial-gradient(#bbb 1px,transparent 1px)',stripes:'repeating-linear-gradient(45deg,#eee 0 8px,#fff 8px 16px)'};
 frame.style.background=colors[kind]||'#fff';frame.style.padding='dots'===kind||'stripes'===kind?'12px':'8px';if(kind==='dots')frame.style.backgroundSize='14px 14px';notifyChanged();
};
window.xingtuSetCanvasRatio=function(ratio){
 const frame=activeImageFrame();if(!frame)return;
 const img=selectedImage;if(!img)return;
 const ratios={square:'1 / 1',portrait:'4 / 5',landscape:'16 / 9'};
 if(ratio==='original'){img.style.aspectRatio='auto';img.style.objectFit='contain';img.style.width='';frame.style.width='fit-content';}
 else{img.style.aspectRatio=ratios[ratio]||'auto';img.style.objectFit='cover';img.style.width='100%';frame.style.width='min(100%, 420px)';}
 notifyChanged();
};

 window.xingtuSetDocumentCanvasSize=function(width,height){
  const w=Math.max(280,Math.min(1200,Number(width)||680)),h=Math.max(0,Math.min(5000,Number(height)||0));
  root.style.width=w+'px';root.style.maxWidth='calc(100% - 34px)';root.style.margin='15px auto 24px';
  root.style.minHeight=h>0?h+'px':'calc(100vh - 28px)';root.dataset.canvasWidth=String(w);root.dataset.canvasHeight=String(h);notifyChanged();return true;
 };
 window.xingtuApplyCanvasSettings=function(s){
  if(!s)return false;
  const mode=String(s.canvasSizeMode||'original');
  const baseWidth=Math.max(280,Math.min(1200,Number(s.originalWidth)||640));
  const baseHeight=Math.max(0,Math.min(5000,Number(s.originalHeight)||0));
  if(mode==='full'){
   root.style.zoom='1';root.style.width='100%';root.style.maxWidth='none';root.style.margin='0';
   root.style.minHeight=baseHeight>0?baseHeight+'px':'calc(100vh - 28px)';
  }else{
   const ratio=mode==='95'?0.95:1;
   root.style.zoom=String(ratio);
   root.style.width='min(calc(100% - 34px), '+baseWidth+'px)';
   root.style.maxWidth='none';root.style.margin='15px auto 24px';
   root.style.minHeight=baseHeight>0?baseHeight+'px':'calc(100vh - 28px)';
  }
  root.style.backgroundColor=String(s.canvasColor||'#FFFFFF');
  const bgColor=String(s.backgroundColor||'#F3F5F7');
  const bg=String(s.backgroundImage||'').replace(/[^A-Za-z0-9_.-]/g,'');
  const editorSurface=document.body;
  editorSurface.style.setProperty('--xingtu-bg-color',bg? 'transparent':bgColor);
  editorSurface.style.setProperty('--xingtu-bg-image',bg?'url("https://xingtu.local/assets/'+bg+'")':'none');
  editorSurface.style.setProperty('--xingtu-bg-opacity',String(Math.max(0,Math.min(100,Number(s.backgroundOpacity)||100))/100));
  root.dataset.canvasWidth=String(Math.round(baseWidth*(mode==='95'?0.95:1)));
  root.dataset.canvasHeight=String(Math.round(baseHeight*(mode==='95'?0.95:1)));
  root.dataset.canvasColor=String(s.canvasColor||'#FFFFFF');
  notifyChanged();return true;
 };
 window.xingtuGetDocumentModel=function(){
  return JSON.stringify({schemaVersion:1,type:'document',canvas:{width:Number(root.dataset.canvasWidth)||null,height:Number(root.dataset.canvasHeight)||null,background:root.dataset.canvasColor||'#ffffff'},blocks:Array.from(root.children).map((node,index)=>({id:node.dataset.blockId||(node.dataset.blockId='block-'+(index+1)),type:/^H[1-6]$/.test(node.tagName)?'heading':node.tagName==='BLOCKQUOTE'?'quote':node.tagName==='UL'||node.tagName==='OL'?'list':node.tagName==='TABLE'?'table':node.tagName==='HR'?'divider':node.querySelector('img')?'image':'paragraph',html:node.outerHTML}))});
 };
 window.xingtuUndoDoodle=function(){const frame=activeImageFrame();const svg=frame&&frame.querySelector('#xingtu-doodle-layer');const paths=svg&&svg.querySelectorAll('path');if(paths&&paths.length){paths[paths.length-1].remove();selectedDecorationId=null;notifyChanged();}};
window.xingtuStartDoodle=function(color,width){
 const frame=activeImageFrame();if(!frame)return;
 let svg=frame.querySelector('#xingtu-doodle-layer');if(!svg){svg=document.createElementNS('http://www.w3.org/2000/svg','svg');svg.id='xingtu-doodle-layer';svg.setAttribute('width','100%');svg.setAttribute('height','100%');svg.setAttribute('viewBox','0 0 1000 1000');svg.setAttribute('preserveAspectRatio','none');svg.style.cssText='position:absolute;inset:0;width:100%;height:100%;z-index:30;touch-action:none;';frame.appendChild(svg);}
 let drawing=false,path=null;svg.onpointerdown=function(e){if(e.target&&e.target.closest&&e.target.closest('[data-deco]'))return;drawing=true;const r=svg.getBoundingClientRect(),x=(e.clientX-r.left)/r.width*1000,y=(e.clientY-r.top)/r.height*1000;path=document.createElementNS('http://www.w3.org/2000/svg','path');path.dataset.deco='1';path.dataset.kind='doodle';path.dataset.decoId='deco-'+(++decorationSeq);path.dataset.selected='false';path.addEventListener('pointerdown',function(ev){ev.stopPropagation();selectImageDecoration(path);});path.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(path);});path.setAttribute('d','M'+x+' '+y);path.setAttribute('fill','none');path.setAttribute('stroke',color||'#ff3b30');path.setAttribute('stroke-width',String(width||8));path.setAttribute('stroke-linecap','round');path.setAttribute('stroke-linejoin','round');svg.appendChild(path);svg.setPointerCapture(e.pointerId);};
 svg.onpointermove=function(e){if(!drawing||!path)return;const r=svg.getBoundingClientRect(),x=(e.clientX-r.left)/r.width*1000,y=(e.clientY-r.top)/r.height*1000;path.setAttribute('d',path.getAttribute('d')+' L'+x+' '+y);};
 svg.onpointerup=function(){drawing=false;path=null;notifyChanged();};
};
})();
 pushHistory();
</script></body></html>
""".trimIndent()


@Composable
private fun XingtuV4FavoritePreviewDialog(
    styleName: String, html: String, codeVisible: Boolean,
    onToggleCode: () -> Unit, onHtmlChange: (String) -> Unit,
    onSave: () -> Unit, onInsert: () -> Unit, onClose: () -> Unit
) {
    val context = LocalContext.current
    var previewHeight by remember(html) { mutableIntStateOf(180) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.94f).heightIn(min = 440.dp, max = 760.dp).clip(RoundedCornerShape(18.dp)).background(XingtuV4FixedDark.card).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(styleName, color = XingtuV4FixedDark.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("图文收藏预览", color = Color(0xFF858585), fontSize = 9.sp)
                }
                TextButton(onClick = onToggleCode, contentPadding = PaddingValues(horizontal = 7.dp)) { Text(if (codeVisible) "收起代码" else "编辑代码", color = AppColors.Theme, fontSize = 10.sp) }
                TextButton(onClick = onClose, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("关闭", color = XingtuV4FixedDark.dim, fontSize = 10.sp) }
            }
            Spacer(Modifier.height(9.dp))
            Box(Modifier.fillMaxWidth().weight(1f).heightIn(min = 240.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).verticalScroll(rememberScrollState())) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(previewHeight.dp),
                    factory = {
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.WHITE)
                            settings.javaScriptEnabled = true
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    view.evaluateJavascript("Math.max(document.body.scrollHeight,document.documentElement.scrollHeight).toString()") { raw ->
                                        raw.trim('"').toIntOrNull()?.let { px ->
                                            previewHeight = (px / context.resources.displayMetrics.density).toInt().coerceIn(120, 2400)
                                        }
                                    }
                                }
                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                    val uri = request?.url ?: return null
                                    if (uri.host != "xingtu.local" || !uri.path.orEmpty().startsWith("/assets/")) return null
                                    val name = uri.lastPathSegment?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,120}")) } ?: return null
                                    val root = File(context.filesDir, "xingtu_v4_media").canonicalFile
                                    val file = File(root, name).canonicalFile
                                    if (!file.path.startsWith(root.path + File.separator) || !file.isFile) return null
                                    val mime = when (file.extension.lowercase(Locale.ROOT)) {
                                        "png" -> "image/png"; "webp" -> "image/webp"; "gif" -> "image/gif"
                                        "heic", "heif" -> "image/heic"; else -> "image/jpeg"
                                    }
                                    return runCatching { WebResourceResponse(mime, null, file.inputStream()) }.getOrNull()
                                }
                            }
                            loadDataWithBaseURL("https://xingtu.local/", html, "text/html", "UTF-8", null)
                        }
                    },
                    update = { view -> view.loadDataWithBaseURL("https://xingtu.local/", html, "text/html", "UTF-8", null) }
                )
            }
            if (codeVisible) {
                Text("HTML / CSS · 修改后同步预览", color = XingtuV4FixedDark.dim, fontSize = 9.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                OutlinedTextField(
                    value = html, onValueChange = onHtmlChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 180.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = XingtuV4FixedDark.text, fontSize = 10.sp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AppColors.Theme, unfocusedBorderColor = Color(0xFF555555), cursorColor = AppColors.Theme, focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSave, modifier = Modifier.weight(1f)) { Text("保存修改", color = AppColors.Theme, fontSize = 11.sp) }
                Button(onClick = onInsert, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 10.dp)) { Text("插入画布", fontSize = 11.sp) }
            }
        }
    }
}

@Composable
fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val canvasPrefs = remember { context.getSharedPreferences("xingtu_v4_canvas_prefs", Context.MODE_PRIVATE) }
    val returnImageOnResume = remember(vm.screen) { canvasPrefs.getString("return_selected_image", "").orEmpty() }
    fun remapClassicEditorAssets(source: String): String {
        val copied = mutableMapOf<String, String>()
        val pattern = Regex("""https?://editor\.local/assets/([A-Za-z0-9_-]+)""")
        return pattern.replace(source) { match ->
            val id = match.groupValues[1]
            copied[id] ?: runCatching {
                val asset = vm.data.mediaAssets.firstOrNull { it.id == id } ?: return@runCatching match.value
                val mediaRoot = File(context.filesDir, "article_media").canonicalFile
                val original = File(context.filesDir, asset.relativePath).canonicalFile
                if (!original.path.startsWith(mediaRoot.path + File.separator) || !original.isFile) return@runCatching match.value
                val targetRoot = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                val ext = original.extension.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "jpg"
                val target = File(targetRoot, "import_" + vm.newId() + "." + ext)
                original.copyTo(target, overwrite = true)
                "https://xingtu.local/assets/" + target.name
            }.getOrDefault(match.value).also { copied[id] = it }
        }
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var selected by remember { mutableStateOf(if (returnImageOnResume.isNotBlank()) XingtuV4Selection.IMAGE else XingtuV4Selection.NONE) }
    var activeTextFormats by remember { mutableStateOf(emptySet<String>()) }
    var activeFontWeight by remember { mutableIntStateOf(400) }
    var panelTab by remember { mutableStateOf("字体") }
    var panelVisible by remember { mutableStateOf(false) }
    // Keep the image context when the image parameter panel closes.
    var imagePanelReturnPending by remember { mutableStateOf(false) }
    val decorationTabHistory = remember { mutableStateListOf<String>() }
    var favoriteCategoryDialog by remember { mutableStateOf(false) }
    var favoritePreviewOpen by remember { mutableStateOf(false) }
    var favoriteCodeVisible by remember { mutableStateOf(false) }
    var favoriteCategory by remember { mutableStateOf("默认") }
    var selectedFavorite by remember { mutableStateOf<StyleModule?>(null) }
    var favoriteHtmlDraft by remember { mutableStateOf("") }
    var textEditing by remember { mutableStateOf(false) }
    var webReady by remember { mutableStateOf(false) }
    var groupEditState by remember { mutableStateOf<XingtuGroupEditState?>(null) }
    var imageOpacity by remember { mutableFloatStateOf(100f) }
    var imageWidth by remember { mutableFloatStateOf(100f) }
    var imageRadius by remember { mutableFloatStateOf(0f) }
    var imageBorderWidth by remember { mutableFloatStateOf(0f) }
    var imageAlignment by remember { mutableStateOf("center") }
    var canvasSizeMode by remember { mutableStateOf(canvasPrefs.getString("canvas_size_mode", "original") ?: "original") }
    var canvasColor by remember { mutableStateOf(canvasPrefs.getString("canvas_color", "#FFFFFF") ?: "#FFFFFF") }
    var canvasBackgroundColor by remember { mutableStateOf(canvasPrefs.getString("background_color_v2", "#F3F5F7") ?: "#F3F5F7") }
    var canvasBackgroundImageFile by remember { mutableStateOf(canvasPrefs.getString("background_image", "") ?: "") }
    var canvasBackgroundOpacity by remember { mutableFloatStateOf(canvasPrefs.getFloat("background_opacity", 100f)) }
    var canvasSubTab by remember { mutableStateOf("画布") }
    val savedDocumentState = remember { canvasPrefs.getString("document_state", "") ?: "" }
    fun canvasSettingsJson(): String = JSONObject().apply {
        put("canvasSizeMode", canvasSizeMode); put("originalWidth", 640); put("originalHeight", 0)
        put("canvasColor", canvasColor); put("backgroundColor", canvasBackgroundColor)
        put("backgroundImage", canvasBackgroundImageFile); put("backgroundOpacity", canvasBackgroundOpacity)
    }.toString()
    fun persistCanvasSettings() {
        canvasPrefs.edit().putString("canvas_size_mode", canvasSizeMode)
            .putString("canvas_color", canvasColor).putString("background_color_v2", canvasBackgroundColor)
            .putString("background_image", canvasBackgroundImageFile).putFloat("background_opacity", canvasBackgroundOpacity).apply()
        webView?.evaluateJavascript("xingtuApplyCanvasSettings(${canvasSettingsJson()})", null)
    }
    var canvasHtml by remember { mutableStateOf("") }
    var layerItems by remember { mutableStateOf(emptyList<XingtuV4Layer>()) }
    val multiModeActive = layerItems.any { it.multiSelectMode }
    val groupableSelectionCount = layerItems.count { it.groupableSelected }
    var selectedLayerId by remember { mutableStateOf("") }
    var layerContentsDialog by remember { mutableStateOf(false) }
    var layerPanelSection by remember { mutableStateOf("顺序") }
    var selectedImageFile by remember { mutableStateOf(returnImageOnResume) }
    LaunchedEffect(returnImageOnResume) {
        if (returnImageOnResume.isNotBlank()) selectedImageFile = returnImageOnResume
    }
    val initialTool = remember(vm.screen) {
        vm.screen.substringAfter(":", "").substringBefore(":")
            .takeIf { it == "crop" || it == "color" || it == "decoration" }
    }
    var adjustPreviewFile by remember { mutableStateOf("") }
    val overlaySession = remember(selectedImageFile) { XingtuOverlaySession() }
    val overlayBitmap = remember(selectedImageFile) {
        if (selectedImageFile.isBlank()) null else BitmapFactory.decodeFile(File(context.filesDir, "xingtu_v4_media/$selectedImageFile").absolutePath)
    }
    var stickerImportMode by remember { mutableStateOf(false) }
    var cropActive by remember { mutableStateOf(false) }
    var adjustActive by remember { mutableStateOf(false) }
    var adjustSourceFile by remember { mutableStateOf("") }
    val textPanelStateHolder = rememberSaveableStateHolder()

    var sharedPickerVisible by remember { mutableStateOf(false) }
    var pendingGroupImage by remember { mutableStateOf<Bitmap?>(null) }
    var sharedPickerMode by remember { mutableStateOf("insert") }
    fun openSharedPhotoPicker(mode: String) {
        sharedPickerMode = mode
        sharedPickerVisible = true
    }

    fun openSelectedImageTool(tool: String) {
        val targetWebView = webView
        if (selectedImageFile.isBlank() || targetWebView == null) {
            vm.toast("请先选中图片")
            return
        }
        targetWebView.evaluateJavascript("xingtuGetSelectedImageEditTarget()") { encoded ->
            runCatching {
                val raw = org.json.JSONTokener(encoded).nextValue() as? String ?: error("无法读取图片编辑目标")
                val target = JSONObject(raw)
                if (!target.optBoolean("ok")) error("请先选中图片")
                val file = target.optString("file")
                if (!file.matches(Regex("[A-Za-z0-9_.-]{1,160}"))) error("图片文件信息无效")
                canvasPrefs.edit().putString("return_selected_image", file).putString("return_group_edit_id", target.optString("groupId")).putString("return_group_member_id", target.optString("memberId")).putString("return_group_tool", tool).apply()
                vm.navigateLevel("xingtu_image_editor:$tool:$file")
            }.onFailure { vm.toast(it.message ?: "无法打开图片工具") }
        }
    }
    fun handleSharedPickedImage(uri: Uri) {
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (!mime.startsWith("image/")) error("请选择图片文件")
            val ext = when (mime.lowercase(Locale.ROOT)) {
                "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"
                "image/heic" -> "heic"; else -> "jpg"
            }
            val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
            val prefix = if (sharedPickerMode == "background") "canvas_bg_" else ""
            var id = prefix + vm.newId()
            var target = File(dir, "$id.$ext")
            while (target.exists()) { id = prefix + vm.newId(); target = File(dir, "$id.$ext") }
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                ?: error("无法读取图片")
            if (target.length() > 25L * 1024 * 1024) {
                target.delete()
                error(if (sharedPickerMode == "background") "背景图片不能超过 25 MB" else "图片文件过大（最大 25 MB）")
            }
            if (sharedPickerMode == "group") {
                val decoded = BitmapFactory.decodeFile(target.absolutePath)
                if (decoded == null) {
                    target.delete()
                    error("无法解码图片")
                }
                pendingGroupImage = decoded
                target.delete()
                sharedPickerVisible = false
                vm.toast("图片已加入编组，调整位置后保存")
            } else if (sharedPickerMode == "background") {
                canvasBackgroundImageFile = target.name
                persistCanvasSettings()
                vm.toast("画布背景已添加")
            } else {
                val url = "https://xingtu.local/assets/" + target.name
                if (stickerImportMode) {
                    webView?.evaluateJavascript("xingtuAddImageSticker(${JSONObject.quote(url)},${JSONObject.quote(target.name)})", null)
                    stickerImportMode = false
                    selected = XingtuV4Selection.DECORATION
                } else {
                    selectedImageFile = target.name
                    webView?.evaluateJavascript("xingtuInsertImage(${JSONObject.quote(url)},${JSONObject.quote(target.name)})", null)
                    selected = XingtuV4Selection.IMAGE
                }
                panelVisible = false
            }
            sharedPickerVisible = false
        }.onFailure { vm.toast("图片导入失败：${it.message ?: "无法读取图片"}") }
    }

    // Homepage tool shortcuts open the existing native tool directly after image selection.
    LaunchedEffect(initialTool, returnImageOnResume) {
        // Returning from a group image tool already has a persisted target; only open the picker
        // for a fresh shortcut that has not selected an image yet.
        if (initialTool != null && returnImageOnResume.isBlank()) openSharedPhotoPicker("insert")
    }
    LaunchedEffect(selectedImageFile, initialTool) {
        if (selectedImageFile.isNotBlank()) {
            when (initialTool) {
                "crop" -> { selected = XingtuV4Selection.IMAGE; cropActive = true }
                "color" -> {
                    selected = XingtuV4Selection.IMAGE
                    adjustSourceFile = selectedImageFile
                    adjustPreviewFile = "adjust_preview_" + vm.newId() + ".png"
                    adjustActive = true
                }
                "decoration" -> {
                    decorationTabHistory.clear()
                    selected = XingtuV4Selection.DECORATION
                    panelTab = "贴纸"
                    panelVisible = true
                }
            }
        }
    }

    // 所有返回行为集中处理，避免多个 BackHandler 抢占返回事件。
    // 装饰面板先沿用户的标签访问路径逐级回退；历史为空时才关闭面板。
    fun handleEditorBack() {
        when {
            cropActive -> cropActive = false
            adjustActive -> {
                val original = File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile)
                val url = "https://xingtu.local/assets/" + original.name
                webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(original.name) + ",true)", null)
                adjustActive = false
            }
            textEditing -> { textEditing = false; webView?.evaluateJavascript("xingtuEndTextEdit()", null) }
            layerContentsDialog -> { layerContentsDialog = false }
            panelVisible && selected == XingtuV4Selection.DECORATION && decorationTabHistory.isNotEmpty() -> {
                panelTab = decorationTabHistory.removeAt(decorationTabHistory.lastIndex)
            }
            panelVisible && selected == XingtuV4Selection.DECORATION -> {
                // Leaving the decoration editor returns to the image action dock,
                // not to the default canvas dock or the decoration tool tabs.
                panelVisible = false
                selected = XingtuV4Selection.IMAGE
                decorationTabHistory.clear()
            }
            panelVisible && selected == XingtuV4Selection.IMAGE -> {
                imagePanelReturnPending = true
                panelVisible = false
            }
            panelVisible -> {
                panelVisible = false
                decorationTabHistory.clear()
            }
            selected == XingtuV4Selection.DECORATION -> {
                // The decoration canvas itself is a sub-editor of the selected image.
                selected = XingtuV4Selection.IMAGE
                panelVisible = false
                decorationTabHistory.clear()
            }
            selected != XingtuV4Selection.NONE -> {
                selected = XingtuV4Selection.NONE
                decorationTabHistory.clear()
            }
            else -> onBack()
        }
    }

    BackHandler(enabled = true, onBack = { handleEditorBack() })

    val ink = XingtuV4FixedDark.text
    val muted = XingtuV4FixedDark.dim
    val accent = AppColors.Theme
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize()
            .background(XingtuV4FixedDark.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .imePadding()
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            UnifiedBackButton(onClick = { handleEditorBack() }, tint = XingtuV4FixedDark.dim)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { if (selected == XingtuV4Selection.DECORATION && overlaySession.canUndoItems) overlaySession.undoItems() else if (webReady) webView?.evaluateJavascript("xingtuUndo()", null) },
                enabled = webReady || overlaySession.canUndoItems,
                contentPadding = PaddingValues(horizontal = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    XingtuV4DockIcon("撤销", if(webReady) ink else muted, Modifier.size(19.dp))
                    Text("撤销", color = if (webReady) ink else muted, fontSize = 11.sp)
                }
            }
            TextButton(
                onClick = { if (selected == XingtuV4Selection.DECORATION && overlaySession.canRedoItems) overlaySession.redoItems() else if (webReady) webView?.evaluateJavascript("xingtuRedo()", null) },
                enabled = webReady || overlaySession.canRedoItems,
                contentPadding = PaddingValues(horizontal = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    XingtuV4DockIcon("重做", if(webReady) ink else muted, Modifier.size(19.dp))
                    Text("重做", color = if (webReady) ink else muted, fontSize = 11.sp)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFECEEEC))) {
        AndroidView(
            modifier = Modifier.fillMaxSize().zIndex(0f),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.rgb(236, 238, 236))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.loadsImagesAutomatically = true
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    isVerticalScrollBarEnabled = true
                    isHorizontalScrollBarEnabled = false
                    addJavascriptInterface(XingtuV4Bridge(
                        onSelection = { kind ->
                            selected = when (kind) {
                                "text" -> XingtuV4Selection.TEXT
                                "image", "decoration" -> XingtuV4Selection.IMAGE
                                else -> if (imagePanelReturnPending) {
                                    imagePanelReturnPending = false
                                    XingtuV4Selection.IMAGE
                                } else XingtuV4Selection.NONE
                            }
                            if (kind != "text") { activeTextFormats = emptySet(); activeFontWeight = 400 }
                            if (kind != "text" && textEditing) {
                                textEditing = false
                                webView?.evaluateJavascript("xingtuEndTextEdit()", null)
                            }
                            if (kind == "none" && panelTab != "图层") panelVisible = false
                        },
                        onChanged = { state -> canvasHtml = state; canvasPrefs.edit().putString("document_state", state).apply() },
                        onImageSelected = { url ->
                            val fileName = Uri.parse(url).lastPathSegment.orEmpty()
                            if (fileName.matches(Regex("[A-Za-z0-9_.-]{1,160}")) && !fileName.startsWith("adjust_preview_")) selectedImageFile = fileName
                            webView?.evaluateJavascript("JSON.stringify(xingtuGetSelectedImageStyle())") { encoded ->
                                runCatching {
                                    val raw = org.json.JSONTokener(encoded).nextValue() as? String ?: return@runCatching
                                    val style = JSONObject(raw)
                                    imageOpacity = (style.optDouble("opacity", 1.0) * 100.0).toFloat().coerceIn(0f, 100f)
                                    imageWidth = style.optDouble("width", 100.0).toFloat().coerceIn(20f, 100f)
                                    imageRadius = style.optDouble("radius", 0.0).toFloat().coerceIn(0f, 48f)
                                    imageBorderWidth = style.optDouble("borderWidth", 0.0).toFloat().coerceIn(0f, 12f)
                                    imageAlignment = style.optString("alignment", "center")
                                }
                            }
                        },
                        onImageStyle = { json ->
                            runCatching {
                                val style = JSONObject(json)
                                imageOpacity = (style.optDouble("opacity", 1.0) * 100.0).toFloat().coerceIn(0f, 100f)
                                imageWidth = style.optDouble("width", 100.0).toFloat().coerceIn(20f, 100f)
                                imageRadius = style.optDouble("radius", 0.0).toFloat().coerceIn(0f, 48f)
                                imageBorderWidth = style.optDouble("borderWidth", 0.0).toFloat().coerceIn(0f, 12f)
                                imageAlignment = style.optString("alignment", "center")
                            }
                        },
                        onTextFormatState = { json ->
                            runCatching {
                                val state = JSONObject(json)
                                activeTextFormats = buildSet {
                                    if (state.optBoolean("bold")) add("bold")
                                    if (state.optBoolean("italic")) add("italic")
                                    if (state.optBoolean("underline")) add("underline")
                                    if (state.optBoolean("strikeThrough")) add("strikeThrough")
                                }
                                activeFontWeight = state.optInt("fontWeight", 400).coerceIn(100, 900)
                            }.onFailure { activeTextFormats = emptySet(); activeFontWeight = 400 }
                        },
                        onLayersChanged = { json ->
                            val updated = runCatching {
                                val array = org.json.JSONArray(json)
                                List(array.length()) { index ->
                                    val item = array.getJSONObject(index)
                                    XingtuV4Layer(item.optString("id"), item.optString("name"), item.optString("type"), item.optInt("depth"), item.optBoolean("selected"), item.optBoolean("active"), item.optBoolean("visible", true), item.optBoolean("locked", false), item.optString("preview"), item.optBoolean("multiSelectMode"), item.optBoolean("isGroup"), item.optInt("memberCount"), item.optBoolean("expanded"), item.optBoolean("groupableSelected"), item.optBoolean("multiSelected"))
                                }
                            }.getOrDefault(emptyList())
                            layerItems = updated
                            // 多选达到两个可编组对象时，自动切到“编辑”页，让“编组”入口立即可见（位于“复制”之前）。
                            if (updated.any { it.multiSelectMode } && updated.count { it.groupableSelected } >= 2) {
                                layerPanelSection = "编辑"
                            }
                            // JS 画布选择状态是唯一事实来源；无 active 时也必须清空旧选中。
                            selectedLayerId = updated.firstOrNull { it.active }?.id.orEmpty()
                        },
                        onExport = { data ->
                            runCatching {
                                if (data.startsWith("ERROR:")) error(data.removePrefix("ERROR:"))
                                val bytes = Base64.decode(data.substringAfter(','), Base64.DEFAULT)
                                if (bytes.isEmpty() || bytes.size > 40 * 1024 * 1024) error("导出图片数据无效或过大")
                                val values = ContentValues().apply {
                                    put(MediaStore.Images.Media.DISPLAY_NAME, "醒图_" + System.currentTimeMillis() + ".png")
                                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/醒图")
                                        put(MediaStore.Images.Media.IS_PENDING, 1)
                                    }
                                }
                                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("无法创建相册文件")
                                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入图片")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                                    context.contentResolver.update(uri, done, null, null)
                                }
                                vm.toast("图片已保存到相册 / Pictures/醒图")
                            }.onFailure { vm.toast("导出失败：" + (it.message ?: "未知错误")) }
                        },
                        onGroupExport = { raw ->
                            val document = XingtuGroupOverlayDocument.fromExportJson(raw)
                            if (document == null) {
                                vm.toast("组内存在暂不支持的成员，暂时无法进入原生编辑器")
                                webView?.evaluateJavascript("xingtuExitLayerGroup()", null)
                            } else {
                                val mediaDir = File(context.filesDir, "xingtu_v4_media")
                                val items = document.toOverlayItems { name ->
                                    val safeName = name.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,160}")) } ?: return@toOverlayItems null
                                    runCatching { BitmapFactory.decodeFile(File(mediaDir, safeName).absolutePath) }.getOrNull()
                                }
                                if (items == null) {
                                    vm.toast("组内图片资源无法读取，原组内容未修改")
                                    webView?.evaluateJavascript("xingtuExitLayerGroup()", null)
                                } else {
                                    val width = document.canvasWidth.coerceIn(320, 1600)
                                    val ratio = document.canvasHeight.toFloat() / document.canvasWidth.coerceAtLeast(1)
                                    val height = (width * ratio).toInt().coerceIn(320, 2400)
                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    groupEditState = XingtuGroupEditState(document, items, bitmap)
                                }
                            }
                        }
                    ), "XingtuBridge")
                    webViewClient = XingtuV4AssetClient(ctx) {
                        webReady = true
                        evaluateJavascript("xingtuRestorePersistentState(${JSONObject.quote(savedDocumentState)})", android.webkit.ValueCallback { _ ->
                            evaluateJavascript("xingtuApplyCanvasSettings(${canvasSettingsJson()})", null)
                            evaluateJavascript("xingtuRefreshLayers()", null)
                            val restoreGroupId = canvasPrefs.getString("return_group_edit_id", "").orEmpty()
                            val restoreMemberId = canvasPrefs.getString("return_group_member_id", "").orEmpty()
                            val restoreTool = canvasPrefs.getString("return_group_tool", "").orEmpty()
                            if (restoreGroupId.isNotBlank() && restoreMemberId.isNotBlank()) {
                                evaluateJavascript("xingtuRestoreGroupEditContext(${JSONObject.quote(restoreGroupId)},${JSONObject.quote(restoreMemberId)},${JSONObject.quote(restoreTool)})", null)
                            } else if (returnImageOnResume.isNotBlank()) {
                                evaluateJavascript("xingtuSelectImageByName(${JSONObject.quote(returnImageOnResume)})", null)
                            }
                            canvasPrefs.edit().remove("return_selected_image").remove("return_group_edit_id").remove("return_group_member_id").remove("return_group_tool").apply()
                        })
                    }
                    loadDataWithBaseURL("https://xingtu.local/", xingtuV4CanvasHtml(), "text/html", "UTF-8", null)
                    webView = this
                }
            },
            update = { webView = it }
        )
        val openedCanvasGroup = layerItems.firstOrNull { it.isGroup && it.expanded }
        if (openedCanvasGroup != null && selected != XingtuV4Selection.DECORATION && !cropActive && !adjustActive) {
            Row(
                Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(XingtuV4FixedDark.card.copy(alpha = .96f))
                    .clickable { webView?.evaluateJavascript("xingtuExitLayerGroup()", null) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                XingtuV4DockIcon("ChevronLeft", XingtuV4FixedDark.text, Modifier.size(14.dp))
                Text("返回画布", color = XingtuV4FixedDark.text, fontSize = 11.sp)
                Text(openedCanvasGroup.name, color = XingtuV4FixedDark.dim, fontSize = 10.sp, maxLines = 1)
            }
        }
        if (selected == XingtuV4Selection.DECORATION) {
            val sourceBitmap = overlayBitmap
            if (sourceBitmap != null) {
                XingtuOverlayCanvas(sourceBitmap, overlaySession, Modifier.fillMaxSize().zIndex(1f))
            } else {
                Box(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg), contentAlignment = Alignment.Center) {
                    Text("图片读取失败，请返回重新选择图片", color = XingtuV4FixedDark.text, fontSize = 13.sp)
                }
            }
        }
        if (selected != XingtuV4Selection.DECORATION && !cropActive && !adjustActive) {
            if (layerContentsDialog) {
                Column(
                    Modifier.align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 64.dp)
                        .fillMaxWidth(0.34f)
                        .widthIn(min = 138.dp, max = 190.dp)
                        .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.56f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(XingtuV4FixedDark.card)
                        .padding(9.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        TextButton(onClick = { webView?.evaluateJavascript("xingtuSelectAllLayers()", null) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("全选", color = XingtuV4FixedDark.text, fontSize = 11.sp) }
                        TextButton(onClick = { webView?.evaluateJavascript("xingtuToggleMultiSelectMode()", null) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text(if (layerItems.any { it.multiSelectMode }) "完成" else "多选", color = if (layerItems.any { it.multiSelectMode }) AppColors.Theme else XingtuV4FixedDark.text, fontSize = 11.sp) }
                        Spacer(Modifier.weight(1f))
                        if (layerItems.any { it.isGroup && it.expanded }) TextButton(onClick = { webView?.evaluateJavascript("xingtuExitLayerGroup()", null) }, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)) { Text("返回", color = XingtuV4FixedDark.dim, fontSize = 10.sp) }
                    }
                    if (layerItems.isEmpty()) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.Center) {
                            Text("暂无图层", color = XingtuV4FixedDark.dim, fontSize = 10.sp)
                        }
                    } else {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.46f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            layerItems.forEach { item ->
                                val isSelected = selectedLayerId == item.id || item.selected || (item.isGroup && item.expanded)
                                val isDimmed = !item.visible || item.locked
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp))
                                        .background(if (isSelected) AppColors.Theme.copy(alpha = .11f) else Color.Transparent)
                                        .clickable {
                                            selectedLayerId = item.id
                                            webView?.evaluateJavascript("xingtuSelectLayer(${JSONObject.quote(item.id)})", null)
                                            if (!item.multiSelectMode) layerContentsDialog = false
                                        }
                                        .heightIn(min = 40.dp)
                                        .padding(start = (6 + item.depth * 9).dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val previewBitmap = remember(item.preview) {
                                        val fileName = item.preview.substringAfterLast('/').substringBefore('?')
                                        if (fileName.isBlank()) null else runCatching {
                                            BitmapFactory.decodeFile(File(context.filesDir, "xingtu_v4_media/$fileName").absolutePath)
                                        }.getOrNull()
                                    }
                                    val contentTint = when {
                                        isDimmed -> XingtuV4FixedDark.dim.copy(alpha = .62f)
                                        isSelected -> AppColors.Theme
                                        else -> XingtuV4FixedDark.dim
                                    }
                                    if (previewBitmap != null) {
                                        Image(
                                            previewBitmap.asImageBitmap(),
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(25.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Box(
                                            Modifier.size(25.dp).clip(RoundedCornerShape(4.dp))
                                                .background(XingtuV4FixedDark.field.copy(alpha = if (isSelected) .65f else .45f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            XingtuV4DockIcon(
                                                when (item.type) {
                                                    "group" -> "Layers"
                                                    "spacer" -> "MoveVertical"
                                                    "decoration" -> "Shapes"
                                                    "image" -> "ImagePlus"
                                                    else -> "LetterT"
                                                },
                                                contentTint,
                                                Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        item.name.ifBlank {
                                            when (item.type) {
                                                "image" -> "图片图层"
                                                "spacer" -> "空行"
                                                "decoration" -> "装饰图层"
                                                else -> "文字图层"
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        color = if (isDimmed) XingtuV4FixedDark.dim else XingtuV4FixedDark.text,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                    if (item.isGroup) {
                                        Text(item.memberCount.toString(), color = XingtuV4FixedDark.dim, fontSize = 9.sp)
                                        Spacer(Modifier.width(3.dp))
                                        Box(
                                            Modifier.size(24.dp).clip(RoundedCornerShape(5.dp))
                                                .clickable { webView?.evaluateJavascript("xingtuEnterLayerGroup(${JSONObject.quote(item.id)})", null) },
                                            contentAlignment = Alignment.Center
                                        ) { XingtuV4DockIcon(if (item.expanded) "ChevronLeft" else "ChevronRight", XingtuV4FixedDark.dim, Modifier.size(14.dp)) }
                                    }
                                    if (!item.visible) {
                                        XingtuV4DockIcon("EyeOff", XingtuV4FixedDark.dim.copy(alpha = .78f), Modifier.size(13.dp))
                                    }
                                    if (item.locked) {
                                        if (!item.visible) Spacer(Modifier.width(3.dp))
                                        XingtuV4DockIcon("Lock", XingtuV4FixedDark.dim.copy(alpha = .78f), Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 14.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(AppColors.Theme)
                    .clickable {
                        layerContentsDialog = !layerContentsDialog
                        if (layerContentsDialog) webView?.evaluateJavascript("xingtuRefreshLayers()", null)
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                XingtuV4DockIcon("Layers", Color.White, Modifier.size(18.dp))
                Text("内容", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        }
        if (!panelVisible && !layerContentsDialog && (selected == XingtuV4Selection.TEXT || selected == XingtuV4Selection.IMAGE)) {
            Column {
        if (selected == XingtuV4Selection.TEXT) {
            if (!panelVisible) { Row(Modifier.fillMaxWidth().height(60.dp).background(XingtuV4FixedDark.card).navigationBarsPadding().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                XingtuV4ToolButton("Aa", "编辑", if (textEditing) accent else Color.White) { textEditing = true; webView?.evaluateJavascript("xingtuBeginTextEdit()", null) }
                listOf("字体", "字形", "样式", "排版", "透明度").forEach { item ->
                    XingtuV4ToolButton(when(item){"字体"->"文";"字形"->"B";"样式"->"✎";"排版"->"☷";else->"◐"}, item, if (panelTab == item) accent else Color.White) {
                        textEditing = false; webView?.evaluateJavascript("xingtuEndTextEdit()", null); panelTab = item; panelVisible = true
                    }
                }
                XingtuV4ToolButton("⌫", "删除", Color(0xFFE58A8A)) { webView?.evaluateJavascript("xingtuDeleteSelectedText()", null); selected = XingtuV4Selection.NONE; textEditing = false }
            } }
        }
        if (selected == XingtuV4Selection.IMAGE) {
            if (!panelVisible) { Row(Modifier.fillMaxWidth().height(60.dp).background(XingtuV4FixedDark.card).navigationBarsPadding().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                XingtuV4ToolButton("↻", "替换", Color.White) { openSharedPhotoPicker("insert") }
                XingtuV4ToolButton("◐", "调整", Color.White) { panelTab = "调整"; panelVisible = true }
                XingtuV4ToolButton("⌗", "裁剪", Color.White) { openSelectedImageTool("crop") }
                XingtuV4ToolButton("☼", "调色", Color.White) { openSelectedImageTool("color") }
                XingtuV4ToolButton("✧", "装饰", Color.White) { openSelectedImageTool("decoration") }
                XingtuV4ToolButton("⇧", "导出", Color.White) { if (webReady) webView?.evaluateJavascript("xingtuExportImage()", null) else vm.toast("画布正在加载") }
                XingtuV4ToolButton("⌫", "删除", Color.White) { webView?.evaluateJavascript("xingtuDeleteSelectedImage()", null); selected = XingtuV4Selection.NONE }
            }
        }
        }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val screenHeight = LocalConfiguration.current.screenHeightDp.dp
                val panelAvailableHeight = (screenHeight * 0.58f).coerceAtLeast(168.dp).coerceAtMost(420.dp)
                val panelContentMaxHeight = (panelAvailableHeight - 56.dp).coerceAtLeast(100.dp)
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = panelVisible,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = panelAvailableHeight)
                            .background(XingtuV4FixedDark.card),
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                    ) {
                        Column(
                            Modifier.fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
        if (panelVisible && selected == XingtuV4Selection.DECORATION) {
            XingtuOverlayPanel(
                session = overlaySession,
                maxHeight = panelAvailableHeight,
                contentMaxHeight = panelContentMaxHeight,
                tab = panelTab,
                onTab = { nextTab ->
                    if (nextTab != panelTab) decorationTabHistory.add(panelTab)
                    panelTab = nextTab
                },
                onClose = { handleEditorBack() },
                onFinish = {
                    val sourceBitmap = overlayBitmap
                    if (sourceBitmap != null) {
                        runCatching {
                            val composed = overlaySession.composite(sourceBitmap)
                            val output = File(context.filesDir, "xingtu_v4_media/decorated_${vm.newId()}.png")
                            output.outputStream().use { stream -> composed.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream) }
                            if (composed !== sourceBitmap) composed.recycle()
                            selectedImageFile = output.name
                            webView?.evaluateJavascript("xingtuReplaceSelectedImage(${JSONObject.quote("https://xingtu.local/assets/${output.name}")},${JSONObject.quote(output.name)},true)", null)
                            selected = XingtuV4Selection.IMAGE
                            panelVisible = false
                        }.onFailure { vm.toast("装饰合成失败：" + (it.message ?: "未知错误")) }
                    } else {
                        vm.toast("当前图片无法读取")
                    }
                }
            )
        }
        AnimatedVisibility(visible = panelVisible && panelTab == "图层", enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)), exit = androidx.compose.animation.ExitTransition.None) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = panelAvailableHeight),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (layerPanelSection) {
                    "顺序" -> {
                        val id = selectedLayerId
                        val orderActions = listOf("前移", "后移", "置顶", "置底", "前插空行", "后插空行")
                        XingtuV4LayerActionLayout(orderActions.size) { index, itemModifier ->
                            val label = orderActions[index]
                            XingtuV4ToolButton(label, label, if (id.isBlank()) XingtuV4FixedDark.hint else XingtuV4FixedDark.text, modifier = itemModifier) {
                                if (id.isBlank()) vm.toast("请先选择图层")
                                else when (label) {
                                    "前移" -> webView?.evaluateJavascript("xingtuMoveLayer(${JSONObject.quote(id)},1)", null)
                                    "后移" -> webView?.evaluateJavascript("xingtuMoveLayer(${JSONObject.quote(id)},-1)", null)
                                    "置顶" -> webView?.evaluateJavascript("xingtuMoveLayerToEnd(${JSONObject.quote(id)},true)", null)
                                    "置底" -> webView?.evaluateJavascript("xingtuMoveLayerToEnd(${JSONObject.quote(id)},false)", null)
                                    "前插空行" -> webView?.evaluateJavascript("xingtuInsertEmptyLine(${JSONObject.quote(id)},\"before\")", null)
                                    "后插空行" -> webView?.evaluateJavascript("xingtuInsertEmptyLine(${JSONObject.quote(id)},\"after\")", null)
                                }
                            }
                        }
                    }
                    "编辑" -> {
                        val id = selectedLayerId
                        val actions = (if (multiModeActive && groupableSelectionCount >= 2) listOf("编组") else emptyList()) +
                            listOf("复制", "粘贴", "复制样式", "粘贴样式", "创建副本")
                        XingtuV4LayerActionLayout(actions.size) { index, itemModifier ->
                            val label = actions[index]
                            XingtuV4ToolButton(label, label, modifier = itemModifier) {
                                when (label) {
                                    "编组" -> webView?.evaluateJavascript("xingtuCreateLayerGroup()") { result ->
                                        if (result != "true") vm.toast("请选择至少两个可编组图层")
                                    }
                                    "复制" -> if (id.isNotBlank()) webView?.evaluateJavascript("xingtuCopyLayer(${JSONObject.quote(id)})", null) else vm.toast("请先选择图层")
                                    "粘贴" -> webView?.evaluateJavascript("xingtuPasteLayer()", null)
                                    "复制样式" -> if (id.isNotBlank()) webView?.evaluateJavascript("xingtuFormatPaint(${JSONObject.quote(id)})", null) else vm.toast("请先选择要复制样式的图层")
                                    "粘贴样式" -> webView?.evaluateJavascript("xingtuApplyFormatPaint()", null)
                                    "创建副本" -> if (id.isNotBlank()) webView?.evaluateJavascript("xingtuDuplicateLayer(${JSONObject.quote(id)})", null) else vm.toast("请先选择图层")
                                }
                            }
                        }
                    }
                    "收藏" -> {
                        val item = layerItems.firstOrNull { it.id == selectedLayerId }
                        val selectedIds = layerItems.filter { it.active || it.selected }.map { it.id }.distinct().sorted()
                        val favoriteId = "xingtu-layer-" + selectedIds.joinToString("-")
                        val isFavorite = selectedIds.isNotEmpty() && vm.data.styles.any { it.id == favoriteId && it.isFavorite }
                        val isMultiSelect = layerItems.any { it.multiSelectMode }
                        val allSelected = isMultiSelect && layerItems.isNotEmpty() && layerItems.all { it.selected }
                        val managementActions = if (item?.isGroup == true) listOf("重命名", "取消编组", "复制组", "收藏", "隐藏", "锁定", "删除") else listOf("收藏", "隐藏", "锁定", "删除")
                        XingtuV4LayerActionLayout(managementActions.size) { index, itemModifier ->
                            when (managementActions[index]) {
                                "重命名" -> XingtuV4ToolButton("重命名", "重命名", modifier = itemModifier) {
                                    if (item?.isGroup == true) {
                                        val editor = android.widget.EditText(context).apply { setText(item.name); setSingleLine(true) }
                                        android.app.AlertDialog.Builder(context).setTitle("组名称").setView(editor)
                                            .setNegativeButton("取消", null)
                                            .setPositiveButton("确定") { _, _ -> webView?.evaluateJavascript("xingtuRenameLayerGroup(${JSONObject.quote(item.id)},${JSONObject.quote(editor.text.toString())})", null) }.show()
                                    }
                                }
                                "取消编组" -> XingtuV4ToolButton("取消编组", "取消编组", modifier = itemModifier) {
                                    if (item?.isGroup == true) webView?.evaluateJavascript("xingtuUngroup(${JSONObject.quote(item.id)})", null)
                                }
                                "复制组" -> XingtuV4ToolButton("复制组", "复制组", modifier = itemModifier) {
                                    if (item?.isGroup == true) webView?.evaluateJavascript("xingtuDuplicateGroup(${JSONObject.quote(item.id)})", null)
                                }
                                "收藏" -> XingtuV4ToolButton(if (isFavorite) "取消收藏" else "收藏", if (isFavorite) "取消收藏" else "收藏", if (selectedIds.isEmpty()) XingtuV4FixedDark.hint else XingtuV4FixedDark.text, modifier = itemModifier, showIcon = false) {
                                    if (selectedIds.isEmpty()) vm.toast("请先选择要收藏的图层")
                                    else if (isFavorite) {
                                        vm.deleteStyle(favoriteId)
                                        vm.toast("已取消收藏")
                                    } else webView?.evaluateJavascript("xingtuSelectedLayersHtml()") { raw ->
                                        val html = runCatching { org.json.JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull().orEmpty()
                                        if (html.isBlank()) vm.toast("请先选择要收藏的图层")
                                        else {
                                            val rootCount = layerItems.count { it.depth == 0 && (it.active || it.selected) }
                                            val title = if (rootCount > 1) "图层组合收藏" else (layerItems.firstOrNull { it.active || it.selected }?.name ?: "图层收藏")
                                            vm.saveStyle(StyleModule(favoriteId, title, "默认", html, System.currentTimeMillis().toString(), type = "component", isFavorite = true))
                                            vm.toast("已收藏图层内容")
                                        }
                                    }
                                }
                                "隐藏" -> XingtuV4ToolButton(if (item?.visible == false) "显示" else "隐藏", if (item?.visible == false) "显示" else "隐藏", if (item == null) XingtuV4FixedDark.hint else XingtuV4FixedDark.text, modifier = itemModifier) {
                                    if (item != null) webView?.evaluateJavascript("xingtuSetLayerVisibility(${JSONObject.quote(item.id)},${!item.visible})", null)
                                }
                                "锁定" -> XingtuV4ToolButton(if (item?.locked == true) "解锁" else "锁定", if (item?.locked == true) "解锁" else "锁定", if (item == null) XingtuV4FixedDark.hint else XingtuV4FixedDark.text, modifier = itemModifier) {
                                    if (item != null) webView?.evaluateJavascript("xingtuSetLayerLocked(${JSONObject.quote(item.id)},${!item.locked})", null)
                                }
                                "删除" -> XingtuV4ToolButton("删除", "删除", if (item == null && layerItems.none { it.selected }) XingtuV4FixedDark.hint else XingtuV4FixedDark.text, modifier = itemModifier) {
                                    if (layerItems.any { it.selected }) webView?.evaluateJavascript("xingtuDeleteMulti()", null)
                                    else if (item != null) webView?.evaluateJavascript("xingtuDeleteLayer(${JSONObject.quote(item.id)})", null)
                                }
                            }
                        }
                    }
                }
                XingtuV4PanelActionBar(
                    onClose = { panelVisible = false },
                    onConfirm = { panelVisible = false },
                    tabs = listOf("顺序", "编辑", "收藏"),
                    selectedTab = layerPanelSection,
                    iconlessTabs = setOf("顺序", "编辑", "收藏"),
                    onTab = { tab ->
                        layerPanelSection = tab
                    }
                )
            }
        }
        AnimatedVisibility(visible = panelVisible && panelTab == "画布" && selected == XingtuV4Selection.NONE, enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)), exit = androidx.compose.animation.ExitTransition.None) {
            Column(Modifier.fillMaxWidth().heightIn(max = panelAvailableHeight)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = panelContentMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                if (canvasSubTab == "画布") {
                Text("画布颜色", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                val canvasColorPalette = listOf("#FFFFFF" to "纯白", "#FFFDF7" to "米白", "#F5F7FA" to "雾灰", "#F1F6F3" to "浅绿", "#F3F0FA" to "浅紫", "#FFF2F2" to "浅粉", "#EEF5FC" to "浅蓝")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    canvasColorPalette.forEach { (hex, label) ->
                        Column(Modifier.width(42.dp).clickable { canvasColor = hex; persistCanvasSettings() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Color(android.graphics.Color.parseColor(hex))).border(if(canvasColor == hex) 2.dp else 1.dp, if(canvasColor == hex) accent else XingtuV4FixedDark.hint, RoundedCornerShape(7.dp)))
                            Text(label, color = XingtuV4FixedDark.dim, fontSize = 9.sp)
                        }
                    }
                }
                    Text("画布大小", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("原始" to "original", "95％" to "95", "全宽" to "full").forEach { (label, mode) ->
                            Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(7.dp)).background(if(canvasSizeMode == mode) AppColors.Theme.copy(alpha = .20f) else XingtuV4FixedDark.field).clickable { canvasSizeMode = mode; persistCanvasSettings() }, contentAlignment = Alignment.Center) {
                                Text(label, color = if(canvasSizeMode == mode) AppColors.Theme else Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                     
                } else {
                Text("背景颜色", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                val canvasBackgroundColorPalette = listOf("#FFFFFF" to "纯白", "#FFFDF7" to "米白", "#F5F7FA" to "雾灰", "#F1F6F3" to "浅绿", "#F3F0FA" to "浅紫", "#FFF2F2" to "浅粉", "#EEF5FC" to "浅蓝")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    canvasBackgroundColorPalette.forEach { (hex, label) ->
                        Column(Modifier.width(42.dp).clickable(enabled = canvasBackgroundImageFile.isBlank()) { canvasBackgroundColor = hex; persistCanvasSettings() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Color(android.graphics.Color.parseColor(hex))).border(if(canvasBackgroundColor == hex) 2.dp else 1.dp, if(canvasBackgroundColor == hex) accent else XingtuV4FixedDark.hint, RoundedCornerShape(7.dp)))
                            Text(label, color = XingtuV4FixedDark.dim, fontSize = 9.sp)
                        }
                    }
                }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("背景图片", color = XingtuV4FixedDark.subText, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text(if(canvasBackgroundImageFile.isNotBlank()) "已添加" else "未添加", color = XingtuV4FixedDark.dim, fontSize = 10.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        TextButton(onClick = { openSharedPhotoPicker("background") }) { Text("＋ 添加图片", color = accent, fontSize = 11.sp) }
                        TextButton(onClick = { canvasBackgroundImageFile = ""; persistCanvasSettings() }, enabled = canvasBackgroundImageFile.isNotBlank()) { Text("移除图片", color = if(canvasBackgroundImageFile.isNotBlank()) Color(0xFFBBBBBB) else XingtuV4FixedDark.dim, fontSize = 11.sp) }
                    }
                    if(canvasBackgroundImageFile.isNotBlank()) {
                        XingtuV4ImageParameter("图片透明度", canvasBackgroundOpacity, 0f..100f) { value ->
                            canvasBackgroundOpacity = value
                            persistCanvasSettings()
                        }
                    }
                     
                }
                }
                XingtuV4PanelActionBar(onClose = { panelVisible = false }, onConfirm = { panelVisible = false }, tabs = listOf("画布", "背景"), selectedTab = canvasSubTab, onTab = { canvasSubTab = it })
            }
        }

        AnimatedVisibility(visible = panelVisible && panelTab == "图文收藏" && selected == XingtuV4Selection.NONE, enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)), exit = androidx.compose.animation.ExitTransition.None) {
            val favoriteItems = vm.data.styles.filter { it.isFavorite }
            val categories = listOf("默认", "标题", "卡片", "图片", "布局", "SVG", "组件", "图层")
            fun categoryOf(style: StyleModule): String {
                val raw = style.category.trim()
                return when (raw) {
                    "标题", "卡片", "图片", "布局", "SVG", "组件", "图层" -> raw
                    "组合组件", "自定义组件" -> "组件"
                    else -> if (raw.isBlank() && style.type == "layer") "图层" else "默认"
                }
            }
            val categoryItems = favoriteItems.filter { categoryOf(it) == favoriteCategory }
            val categoryCounts = categories.associateWith { category -> favoriteItems.count { categoryOf(it) == category } }
            Column(Modifier.fillMaxWidth().heightIn(max = panelAvailableHeight)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = panelContentMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(favoriteCategory, color = XingtuV4FixedDark.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(5.dp))
                    Text("${categoryItems.size} 项", color = Color(0xFF858585), fontSize = 9.sp)
                }
                if (favoriteItems.isEmpty()) {
                    Text("暂无收藏。可先收藏画布中的文字、图片或组件。", color = XingtuV4FixedDark.dim, fontSize = 11.sp, modifier = Modifier.padding(vertical = 14.dp))
                } else if (categoryItems.isEmpty()) {
                    Text("这个分组还是空的。选择其他分组，或将已有收藏移动到这里。", color = XingtuV4FixedDark.dim, fontSize = 10.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    categoryItems.forEach { style ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).background(XingtuV4FixedDark.field).clickable {
                            selectedFavorite = style
                            favoriteHtmlDraft = remapClassicEditorAssets(style.html)
                            favoriteCodeVisible = false
                            favoriteCategory = categoryOf(style)
                            favoriteCategoryDialog = true
                        }.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(style.name.ifBlank { "未命名收藏" }, color = XingtuV4FixedDark.text, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(categoryOf(style), color = XingtuV4FixedDark.dim, fontSize = 9.sp, maxLines = 1)
                            Spacer(Modifier.width(6.dp))
                            XingtuV4DockIcon("预览", accent, Modifier.size(14.dp))
                        }
                    }
                }
                }
                XingtuV4PanelActionBar(onClose = { panelVisible = false }, onConfirm = { panelVisible = false }, tabs = categories, selectedTab = favoriteCategory, onTab = { favoriteCategory = it })
            }
        }


        AnimatedVisibility(visible = panelVisible && selected == XingtuV4Selection.TEXT && panelTab != "图层", enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)), exit = androidx.compose.animation.ExitTransition.None) {
            textPanelStateHolder.SaveableStateProvider("xingtu-v4-text-panel") {
                if (panelVisible) {
                    Column(Modifier.fillMaxWidth().heightIn(max = panelAvailableHeight)) {
                        XingtuV4TextEditorPanel(
                            tab = panelTab,
                            contentMaxHeight = panelContentMaxHeight,
                            onCommand = { name, value ->
                                val valueJson = value?.let { JSONObject.quote(it) } ?: "null"
                                webView?.evaluateJavascript("xingtuApplyTextCommand(${JSONObject.quote(name)},$valueJson)", null)
                            },
                            onCss = { property, value ->
                                webView?.evaluateJavascript("xingtuApplyTextStyle(${JSONObject.quote(property)},${JSONObject.quote(value)})", null)
                            },
                            onTab = { nextTab -> panelTab = nextTab },
                            onClose = { panelVisible = false },
                            onConfirm = { panelVisible = false },
                            activeFormats = activeTextFormats,
                            activeFontWeight = activeFontWeight
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = panelVisible && panelTab != "图层" && selected == XingtuV4Selection.IMAGE, enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)), exit = androidx.compose.animation.ExitTransition.None) {
            Column(Modifier.fillMaxWidth().heightIn(max = panelAvailableHeight)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = panelContentMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                XingtuV4ImageParameter("透明度", imageOpacity, 0f..100f) { value ->
                    imageOpacity = value
                    webView?.evaluateJavascript("xingtuApplyImageStyle('opacity',${value / 100f})", null)
                }
                XingtuV4ImageParameter("大小", imageWidth, 20f..100f) { value ->
                    imageWidth = value
                    webView?.evaluateJavascript("xingtuApplyImageStyle('width','${value.toInt()}%')", null)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { XingtuV4DockIcon("对齐", Color(0xFFBBBBBB), Modifier.size(16.dp)); Text("对齐", color = XingtuV4FixedDark.text, fontSize = 11.sp) }
                    listOf("左对齐" to "left", "居中" to "center", "右对齐" to "right").forEach { (label, mode) ->
                        val isSelected = imageAlignment == mode
                        TextButton(
                            onClick = {
                                imageAlignment = mode
                                webView?.evaluateJavascript("xingtuAlignSelectedImage('$mode')", null)
                            },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                label,
                                color = if (isSelected) accent else XingtuV4FixedDark.subText,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                XingtuV4ImageParameter("圆角", imageRadius, 0f..48f, "px") { value ->
                    imageRadius = value
                    webView?.evaluateJavascript("xingtuSetImageRadius($value)", null)
                }
                XingtuV4ImageParameter("边框", imageBorderWidth, 0f..12f, "px") { value ->
                    imageBorderWidth = value
                    webView?.evaluateJavascript("xingtuSetImageBorder($value,'#ffffff')", null)
                }
                }
                XingtuV4PanelActionBar(
                    onClose = { imagePanelReturnPending = true; selected = XingtuV4Selection.IMAGE; panelVisible = false },
                    onConfirm = { imagePanelReturnPending = true; selected = XingtuV4Selection.IMAGE; panelVisible = false },
                    tabs = listOf("图片", "调整"),
                    selectedTab = panelTab,
                    onTab = { panelTab = it }
                )
            }
        }
                            }
                    }
                }
            }
        }
        if ((selected == XingtuV4Selection.NONE || layerContentsDialog) && !panelVisible) {
            Row(
                Modifier.fillMaxWidth().height(60.dp).background(XingtuV4FixedDark.card).navigationBarsPadding().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {

                TextButton(onClick = {
                    val hadTextSelection = selected == XingtuV4Selection.TEXT
                    if (hadTextSelection) {
                        panelTab = "字体"
                        panelVisible = true
                    } else {
                        panelTab = "文字"
                        webView?.evaluateJavascript("xingtuAddText()", null)
                    }
                }, enabled = webReady, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp), modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        XingtuV4DockIcon("LetterT", if(selected == XingtuV4Selection.TEXT) accent else Color.White, Modifier.size(23.dp))
                        Text("文字", color = if(selected == XingtuV4Selection.TEXT) accent else Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
                TextButton(onClick = {
                    if (selected == XingtuV4Selection.IMAGE) { panelTab = "图片"; panelVisible = true }
                    else openSharedPhotoPicker("insert")
                }, enabled = webReady, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        XingtuV4DockIcon("ImagePlus", if(selected == XingtuV4Selection.IMAGE) accent else Color.White, Modifier.size(23.dp))
                        Text("图片", color = if(selected == XingtuV4Selection.IMAGE) accent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
                TextButton(onClick = {
                    layerPanelSection = "顺序"
                    panelTab = "图层"
                    panelVisible = true
                    webView?.evaluateJavascript("xingtuRefreshLayers()", null)
                }, enabled = webReady, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        XingtuV4DockIcon("Layers", if(panelTab == "图层" && panelVisible) accent else Color.White, Modifier.size(23.dp))
                        Text("图层", color = if(panelTab == "图层" && panelVisible) accent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
                TextButton(onClick = {
                    selected = XingtuV4Selection.NONE; panelTab = "图文收藏"; panelVisible = true
                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp), modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        XingtuV4DockIcon("Star", if(panelTab == "图文收藏" && panelVisible) accent else Color.White, Modifier.size(23.dp))
                        Text("图文收藏", color = if(panelTab == "图文收藏" && panelVisible) accent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
                TextButton(onClick = {
                    selected = XingtuV4Selection.NONE
                    panelTab = "画布"; canvasSubTab = "画布"; panelVisible = true
                }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp), modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        XingtuV4DockIcon("LayoutGridCircles", if(panelTab == "画布" && panelVisible) accent else Color.White, Modifier.size(23.dp))
                        Text("画布", color = if(panelTab == "画布" && panelVisible) accent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    if (favoriteCategoryDialog) {
        val categories = listOf("默认", "标题", "卡片", "图片", "布局", "SVG", "组件", "图层")
        fun categoryOfFavorite(style: StyleModule): String {
            val raw = style.category.trim()
            return when (raw) {
                "标题", "卡片", "图片", "布局", "SVG", "组件", "图层" -> raw
                "组合组件", "自定义组件" -> "组件"
                else -> if (raw.isBlank() && style.type == "layer") "图层" else "默认"
            }
        }
        val favoriteCounts = categories.associateWith { category ->
            vm.data.styles.count { it.isFavorite && categoryOfFavorite(it) == category }
        }
        Dialog(onDismissRequest = { favoriteCategoryDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth(.90f).clip(RoundedCornerShape(18.dp)).background(XingtuV4FixedDark.field).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("移动到分组", color = XingtuV4FixedDark.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("选择后会直接移动这条收藏，不会复制", color = Color(0xFF929292), fontSize = 10.sp)
                    }
                    TextButton(onClick = { favoriteCategoryDialog = false }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("取消", color = XingtuV4FixedDark.dim, fontSize = 11.sp) }
                }
                Spacer(Modifier.height(10.dp))
                Text(selectedFavorite?.name ?: "当前收藏", color = Color(0xFFE6E6E6), fontSize = 12.sp, maxLines = 1)
                Spacer(Modifier.height(10.dp))
                categories.chunked(2).forEach { rowCategories ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        rowCategories.forEach { category ->
                            val active = favoriteCategory == category
                            Row(
                                Modifier.weight(1f).padding(bottom = 7.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (active) AppColors.Theme.copy(alpha = .18f) else Color(0xFF2B2B2B))
                                    .border(if (active) 1.dp else 0.5.dp, if (active) AppColors.Theme else Color(0xFF393939), RoundedCornerShape(10.dp))
                                    .clickable {
                                        favoriteCategory = category
                                        selectedFavorite?.let { target ->
                                            val categorized = target.copy(category = category, html = favoriteHtmlDraft, isFavorite = true)
                                            selectedFavorite = categorized
                                            vm.saveStyle(categorized)
                                        }
                                        favoriteCategoryDialog = false
                                        favoritePreviewOpen = true
                                    }.padding(horizontal = 11.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(category, color = if (active) AppColors.Theme else Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                                Spacer(Modifier.weight(1f))
                                Text("${favoriteCounts[category] ?: 0}", color = if (active) accent else XingtuV4FixedDark.hint, fontSize = 10.sp)
                                if (active) { Spacer(Modifier.width(5.dp)); Text("✓", color = accent, fontSize = 12.sp) }
                            }
                        }
                        if (rowCategories.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    if (favoritePreviewOpen && selectedFavorite != null) {
        XingtuV4FavoritePreviewDialog(
            styleName = selectedFavorite?.name ?: "图文收藏",
            html = favoriteHtmlDraft,
            codeVisible = favoriteCodeVisible,
            onToggleCode = { favoriteCodeVisible = !favoriteCodeVisible },
            onHtmlChange = { favoriteHtmlDraft = it },
            onSave = {
                selectedFavorite?.let { target ->
                    vm.saveStyle(target.copy(html = favoriteHtmlDraft, isFavorite = true))
                    vm.toast("已保存收藏内容修改")
                }
            },
            onInsert = {
                selectedFavorite?.let { target -> vm.saveStyle(target.copy(html = favoriteHtmlDraft, isFavorite = true)) }
                webView?.evaluateJavascript("xingtuImportHtml(${JSONObject.quote(favoriteHtmlDraft)})") { result ->
                    if (result == "true") { vm.toast("收藏内容已插入画布"); favoritePreviewOpen = false }
                    else vm.toast("插入失败，请检查代码")
                }
            },
            onClose = { favoritePreviewOpen = false }
        )
    }

    Box(Modifier.fillMaxSize().zIndex(if (cropActive) 10f else -1f).alpha(if (cropActive) 1f else 0f)) {
        val cropFile = remember(selectedImageFile) { File(File(context.filesDir, "xingtu_v4_media"), selectedImageFile) }
        val cropBitmap = remember(selectedImageFile) { runCatching { BitmapFactory.decodeFile(cropFile.absolutePath) }.getOrNull() }
        if (cropBitmap != null) {
            XingtuV4CropEditor(source = cropBitmap, active = cropActive, onCancel = { cropActive = false }, onConfirm = { cropped ->
                runCatching {
                    val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                    val output = File(dir, "crop_" + vm.newId() + ".png")
                    output.outputStream().use { stream -> if (!cropped.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) error("裁剪图片保存失败") }
                    selectedImageFile = output.name
                    val url = "https://xingtu.local/assets/" + output.name
                    webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(output.name) + ",true)", null)
                    cropActive = false
                    selected = XingtuV4Selection.IMAGE
                }.onFailure { vm.toast("裁剪失败：" + (it.message ?: "无法保存图片")) }
            })
        } else {
            Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("无法读取当前图片", color = XingtuV4FixedDark.text)
                TextButton(onClick = { cropActive = false }) { Text("返回", color = AppColors.Theme) }
            }
        }
    }
    Box(Modifier.fillMaxSize().zIndex(if (adjustActive) 10f else -1f).alpha(if (adjustActive) 1f else 0f)) {
        val originalFile = remember(adjustSourceFile) { File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile) }
        val originalBitmap = remember(adjustSourceFile) { runCatching { BitmapFactory.decodeFile(originalFile.absolutePath) }.getOrNull() }
        if (originalBitmap != null) {
            XingtuV4ColorAdjustEditor(
                source = originalBitmap,
                active = adjustActive,
                onCancel = {
                    val url = "https://xingtu.local/assets/" + originalFile.name
                    webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(originalFile.name) + ",true)", null)
                    adjustActive = false
                },
                // Native color editor renders its own live preview. Do not rewrite the WebView image
                // for every slider frame; that caused main-thread file I/O and visible flicker.
                onPreview = { },
                onConfirm = { adjusted ->
                    runCatching {
                        val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                        val output = File(dir, "adjust_" + vm.newId() + ".png")
                        output.outputStream().use { stream -> if (!adjusted.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) error("调色图片保存失败") }
                        selectedImageFile = output.name
                        val url = "https://xingtu.local/assets/" + output.name
                        webView?.evaluateJavascript("xingtuReplaceSelectedImage(" + JSONObject.quote(url) + "," + JSONObject.quote(output.name) + ",true)", null)
                        adjustActive = false
                        selected = XingtuV4Selection.IMAGE
                    }.onFailure { vm.toast("调色失败：" + (it.message ?: "无法保存图片")) }
                }
            )
        } else {
            Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("无法读取当前图片", color = XingtuV4FixedDark.text)
                TextButton(onClick = { adjustActive = false }) { Text("返回", color = AppColors.Theme) }
            }
        }
    }
    if (sharedPickerVisible && sharedPickerMode != "group") {
        SharedPhotoPickerScreen(
            onPick = ::handleSharedPickedImage,
            onClose = { sharedPickerVisible = false }
        )
    }
    }

    if (sharedPickerVisible && sharedPickerMode == "group") {
        Box(Modifier.fillMaxSize().zIndex(2000f)) {
            SharedPhotoPickerScreen(
                onPick = ::handleSharedPickedImage,
                onClose = { sharedPickerVisible = false }
            )
        }
    }

    if (groupEditState != null) {
        val editing = groupEditState!!
        Box(Modifier.fillMaxSize().zIndex(1000f)) {
            XingtuGroupEditScreen(
                document = editing.document,
                initialItems = editing.items,
                canvasBitmap = editing.bitmap,
                pendingImage = pendingGroupImage,
                onImageConsumed = { pendingGroupImage = null },
                onAddLayer = { openSharedPhotoPicker("group") },
                onCancel = {
                    webView?.evaluateJavascript("xingtuExitLayerGroup()", null)
                    groupEditState = null
                },
                onSave = { editedItems, complete ->
                    if (editedItems.size < 2) {
                        vm.toast("一个编组至少保留两个成员")
                        complete(false)
                    } else {
                        val originalById = editing.document.members.associateBy { it.memberId }
                        val mediaDir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                        val createdGroupAssets = mutableListOf<File>()
                        fun cleanupCreatedGroupAssets() {
                            createdGroupAssets.forEach { runCatching { it.delete() } }
                            createdGroupAssets.clear()
                        }
                        fun persistGroupBitmap(item: OverlayItem): String? {
                            val bitmap = item.bitmapOverride?.bitmap ?: item.image?.bitmap ?: return null
                            val name = "group_member_" + vm.newId() + ".png"
                            val output = File(mediaDir, name)
                            return runCatching {
                                output.outputStream().use { stream ->
                                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) error("图片保存失败")
                                }
                                createdGroupAssets += output
                                name
                            }.getOrElse {
                                output.delete()
                                null
                            }
                        }
                        val merged = editedItems.mapIndexedNotNull { index, item ->
                            val original = originalById[item.id]
                            val needsAssetWrite = item.bitmapOverride != null || (original == null && item.image != null)
                            val assetName = if (needsAssetWrite) persistGroupBitmap(item) else original?.assetName.orEmpty()
                            if (needsAssetWrite && assetName.isNullOrBlank()) null
                            else if (original != null) {
                                val updated = original.mergeFrom(item).copy(zIndex = index)
                                if (needsAssetWrite) updated.copy(
                                    assetName = assetName!!,
                                    sourceJson = JSONObject(updated.sourceJson).put("src", "https://xingtu.local/assets/$assetName").toString()
                                ) else updated
                            } else XingtuGroupMemberSnapshot.fromOverlayItem(item, editing.document.canvasWidth, index, assetName.orEmpty())
                        }
                        if (merged.size != editedItems.size) {
                            cleanupCreatedGroupAssets()
                            vm.toast("新成员类型暂不支持写回，请保留原成员后再保存")
                            complete(false)
                        } else {
                        val payload = XingtuGroupMemberSnapshot.encodeArray(merged)
                        val target = webView
                        if (target == null) {
                            cleanupCreatedGroupAssets()
                            vm.toast("编辑页面尚未就绪，暂时无法保存")
                            complete(false)
                        } else {
                            target.evaluateJavascript(
                                "xingtuApplyLayerGroupEdit(${JSONObject.quote(editing.document.groupId)},${JSONObject.quote(payload)})"
                            ) { result ->
                                val success = result == "true"
                                if (success) {
                                    createdGroupAssets.clear()
                                    groupEditState = null
                                    complete(true)
                                } else {
                                    cleanupCreatedGroupAssets()
                                    vm.toast("组内容写回失败，编辑内容仍保留，可重试保存")
                                    complete(false)
                                }
                            }
                        }
                        }
                    }
                }
            )
        }
    }
}
