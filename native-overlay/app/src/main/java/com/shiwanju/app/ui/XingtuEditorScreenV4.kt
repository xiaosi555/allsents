package com.shiwanju.app.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File
import java.util.Locale


@Composable
private fun XingtuV4DockIcon(kind: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.7.dp.toPx()
        when (kind) {
            "画布" -> {
                drawRoundRect(tint, Offset(w * .12f, h * .12f), Size(w * .76f, h * .76f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * .08f), style = Stroke(sw))
                drawLine(tint, Offset(w * .12f, h * .34f), Offset(w * .88f, h * .34f), sw)
                drawLine(tint, Offset(w * .34f, h * .34f), Offset(w * .34f, h * .88f), sw)
            }
            "文字" -> {
                drawLine(tint, Offset(w * .16f, h * .22f), Offset(w * .84f, h * .22f), sw)
                drawLine(tint, Offset(w * .50f, h * .22f), Offset(w * .50f, h * .82f), sw)
            }
            else -> {
                drawRoundRect(tint, Offset(w * .10f, h * .14f), Size(w * .80f, h * .72f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * .07f), style = Stroke(sw))
                drawCircle(tint, w * .085f, Offset(w * .68f, h * .36f))
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * .18f, h * .72f)
                    lineTo(w * .40f, h * .49f)
                    lineTo(w * .54f, h * .62f)
                    lineTo(w * .68f, h * .48f)
                    lineTo(w * .84f, h * .72f)
                }
                drawPath(path, tint, style = Stroke(sw))
            }
        }
    }
}

private enum class XingtuV4Selection { NONE, TEXT, IMAGE, DECORATION }

private class XingtuV4Bridge(
    private val onSelection: (String) -> Unit,
    private val onChanged: (String) -> Unit,
    private val onImageSelected: (String) -> Unit,
    private val onExport: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    @JavascriptInterface fun selectionChanged(kind: String) { main.post { onSelection(kind) } }
    @JavascriptInterface fun contentChanged(html: String) { main.post { onChanged(html) } }
    @JavascriptInterface fun imageSelected(url: String) { main.post { onImageSelected(url.substringAfterLast('/')) } }
    @JavascriptInterface fun exportReady(dataUrl: String) { main.post { onExport(dataUrl) } }
}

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
*{box-sizing:border-box}html,body{margin:0;padding:0;background:#fff;color:#222;font-family:system-ui,-apple-system,"Microsoft YaHei",sans-serif}
#canvas{min-height:100%;padding:18px 16px 40px;outline:none;overflow-wrap:anywhere}
#canvas p,#canvas h1,#canvas h2,#canvas h3,#canvas h4,#canvas h5,#canvas h6,#canvas li,#canvas blockquote{min-height:1.5em;margin:12px 0;line-height:1.65}
#canvas p{font-size:18px}#canvas img{display:block;max-width:100%;max-height:440px;height:auto;object-fit:contain;margin:16px auto;border-radius:3px}
#canvas .selected{outline:2px solid #3987f7;outline-offset:3px;border-radius:2px}#canvas img.selected{outline:2px solid #3987f7;outline-offset:3px}
</style></head><body>
<div id="canvas" contenteditable="true">
<p>点击文字对象即可选中。你可以直接编辑文字，再使用下方字体、样式、排版和透明度面板。</p>
<p style="color:#92979d;font-size:12px">通过「＋图片」导入图片，图片会显示在画布中，可选中并调整透明度。</p>
</div><script>
(function(){
 const root=document.getElementById('canvas');let selectedText=null,selectedImage=null,selectedImageFrame=null,selectedDecorationId=null;let decorationSeq=0;
 function notifySelection(kind){
  root.querySelectorAll('.selected').forEach(el=>el.classList.remove('selected'));
  if(kind==='text'&&selectedText)selectedText.classList.add('selected');
  if(kind==='image'&&selectedImage)selectedImage.classList.add('selected');
  if(kind==='decoration'&&selectedDecorationId){const frame=selectedImageFrame;const deco=frame&&frame.querySelector('[data-deco-id="'+selectedDecorationId+'"]');if(deco)deco.dataset.selected='true';}
  if(kind==='image'&&window.XingtuBridge&&XingtuBridge.imageSelected)XingtuBridge.imageSelected(selectedImage?selectedImage.src:'');
  if(window.XingtuBridge&&XingtuBridge.selectionChanged)XingtuBridge.selectionChanged(kind);
 }
 function notifyChanged(){if(window.XingtuBridge&&XingtuBridge.contentChanged)XingtuBridge.contentChanged(root.innerHTML);}
 function textBlock(node){if(!node)return null;if(node.nodeType===3)node=node.parentElement;return node&&node.closest?node.closest('p,h1,h2,h3,h4,h5,h6,li,blockquote,div'):null;}
 root.addEventListener('click',function(ev){
  const deco=ev.target&&ev.target.closest?ev.target.closest('[data-deco]'):null;
  if(deco){const frame=deco.closest('.xingtu-image-frame');if(frame){selectedImageFrame=frame;selectedImage=frame.querySelector('img');}selectedText=null;selectImageDecoration(deco);return;}
  const image=ev.target&&ev.target.closest?ev.target.closest('img'):null;
  if(image){selectedImage=image;selectedImageFrame=ensureImageFrame(image);selectedDecorationId=null;selectedText=null;notifySelection('image');return;}
  if(ev.target&&ev.target.closest&&ev.target.closest('.xingtu-image-frame'))return;
  const block=textBlock(ev.target);
  if(block&&root.contains(block)){selectedText=block;selectedImage=null;notifySelection('text');}
  else{selectedText=null;selectedImage=null;notifySelection('none');}
 });
 root.addEventListener('input',notifyChanged);
 window.xingtuAddText=function(){
  const p=document.createElement('p');p.textContent='在这里输入文字';root.appendChild(p);
  selectedText=p;selectedImage=null;notifySelection('text');notifyChanged();
  try{const r=document.createRange();r.selectNodeContents(p);const s=window.getSelection();s.removeAllRanges();s.addRange(r);root.focus();}catch(e){}
 };
 function ensureImageFrame(img){
  if(!img||!root.contains(img))return null;
  let frame=img.closest('.xingtu-image-frame');
  if(!frame){
   frame=document.createElement('div');frame.className='xingtu-image-frame';
   frame.style.cssText='position:relative;display:block;width:fit-content;max-width:100%;margin:16px auto;line-height:0;overflow:visible;';
   img.parentNode.insertBefore(frame,img);frame.appendChild(img);
   img.style.margin='0';img.style.display='block';img.style.maxWidth='100%';
  }
  return frame;
 }
 function activeImageFrame(){if(selectedImageFrame&&root.contains(selectedImageFrame))return selectedImageFrame;return selectedImage&&root.contains(selectedImage)?(selectedImageFrame=ensureImageFrame(selectedImage)):null;}
 function selectImageDecoration(el){if(!el)return;const frame=el.closest('.xingtu-image-frame');if(!frame)return;selectedImageFrame=frame;selectedImage=frame.querySelector('img');selectedDecorationId=el.dataset.decoId||null;frame.querySelectorAll('[data-deco]').forEach(n=>{n.dataset.selected=n===el?'true':'false';n.style.outline=n===el?'1px dashed #3987f7':'none';});notifySelection('decoration');}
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
 window.xingtuInsertImage=function(url,alt){
  if(selectedImage&&root.contains(selectedImage)){selectedImage.src=url;selectedImage.alt=alt||'';selectedImageFrame=ensureImageFrame(selectedImage);selectedDecorationId=null;notifySelection('image');}
  else{const p=document.createElement('p');const img=document.createElement('img');img.src=url;img.alt=alt||'图片';p.appendChild(img);root.appendChild(p);selectedImage=img;selectedText=null;ensureImageFrame(img);notifySelection('image');}
  notifyChanged();
 };
 window.xingtuApplyTextStyle=function(property,value){
  if(!selectedText||!root.contains(selectedText))return false;
  selectedText.style.setProperty(property,String(value));selectedText.getBoundingClientRect();notifyChanged();return true;
 };
 window.xingtuApplyTextCommand=function(command,value){
  if(!selectedText||!root.contains(selectedText))return false;
  const css={bold:['font-weight','700'],italic:['font-style','italic'],underline:['text-decoration-line','underline'],strikeThrough:['text-decoration-line','line-through'],justifyLeft:['text-align','left'],justifyCenter:['text-align','center'],justifyRight:['text-align','right'],justifyFull:['text-align','justify']}[command];
  if(command==='fontName')selectedText.style.fontFamily=value||'sans-serif';else if(css)selectedText.style.setProperty(css[0],css[1]);else return false;
  selectedText.getBoundingClientRect();notifyChanged();return true;
 };
 window.xingtuApplyImageStyle=function(property,value){if(!selectedImage||!root.contains(selectedImage))return false;selectedImage.style.setProperty(property,String(value));notifyChanged();return true;};
 window.xingtuDeleteSelectedImage=function(){if(!selectedImage)return;const p=selectedImage.parentElement;selectedImage.remove();if(p&&p.tagName==='P'&&!p.textContent.trim()&&!p.querySelector('img'))p.remove();selectedImage=null;notifySelection('none');notifyChanged();};
 window.xingtuDeleteSelectedText=function(){if(!selectedText)return;selectedText.remove();selectedText=null;notifySelection('none');notifyChanged();};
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
 el.addEventListener('click',function(ev){ev.stopPropagation();select();});frame.appendChild(el);select();notifyChanged();return el;
}
window.xingtuAddDecoration=function(kind,value){addImageOverlay(kind,value);};
window.xingtuAddImageSticker=function(url,alt){
 const frame=activeImageFrame();if(!frame)return;
 const el=document.createElement('img');el.src=url;el.alt=alt||'贴纸';el.dataset.deco='1';el.dataset.kind='sticker';el.dataset.decoId='deco-'+(++decorationSeq);el.dataset.selected='false';el.contentEditable='false';
 el.style.cssText='position:absolute;left:50%;top:50%;width:110px;height:auto;max-width:70%;z-index:25;cursor:move;touch-action:none;transform:translate(-50%,-50%);';
 bindDecoration(el);
 el.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(el);});frame.appendChild(el);selectImageDecoration(el);notifyChanged();
};
function selectedImageDecoration(){const frame=activeImageFrame();return frame?(frame.querySelector('[data-deco][data-selected="true"]')||frame.querySelector('[data-deco-id="'+selectedDecorationId+'"]')):null;}
window.xingtuDecorationCommand=function(command,value){
 const el=selectedImageDecoration();if(!el)return;
 if(command==='delete'){el.remove();selectedDecorationId=null;if(window.XingtuBridge)XingtuBridge.selectionChanged('image');}
 else if(command==='duplicate'){const copy=el.cloneNode(true);copy.dataset.decoId='deco-'+(++decorationSeq);copy.dataset.selected='false';if(el.tagName.toLowerCase()==='path'){copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}else{copy.dataset.rotation=el.dataset.rotation||'0';copy.dataset.scale=el.dataset.scale||'1';copy.style.left='58%';copy.style.top='56%';copy.style.outline='none';bindDecoration(copy);copy.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(copy);});}el.parentElement.appendChild(copy);selectImageDecoration(copy);}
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
window.xingtuUndoDoodle=function(){const frame=activeImageFrame();const svg=frame&&frame.querySelector('#xingtu-doodle-layer');const paths=svg&&svg.querySelectorAll('path');if(paths&&paths.length){paths[paths.length-1].remove();selectedDecorationId=null;notifyChanged();}};
window.xingtuStartDoodle=function(color,width){
 const frame=activeImageFrame();if(!frame)return;
 let svg=frame.querySelector('#xingtu-doodle-layer');if(!svg){svg=document.createElementNS('http://www.w3.org/2000/svg','svg');svg.id='xingtu-doodle-layer';svg.setAttribute('width','100%');svg.setAttribute('height','100%');svg.setAttribute('viewBox','0 0 1000 1000');svg.setAttribute('preserveAspectRatio','none');svg.style.cssText='position:absolute;inset:0;width:100%;height:100%;z-index:30;touch-action:none;';frame.appendChild(svg);}
 let drawing=false,path=null;svg.onpointerdown=function(e){if(e.target&&e.target.closest&&e.target.closest('[data-deco]'))return;drawing=true;const r=svg.getBoundingClientRect(),x=(e.clientX-r.left)/r.width*1000,y=(e.clientY-r.top)/r.height*1000;path=document.createElementNS('http://www.w3.org/2000/svg','path');path.dataset.deco='1';path.dataset.kind='doodle';path.dataset.decoId='deco-'+(++decorationSeq);path.dataset.selected='false';path.addEventListener('pointerdown',function(ev){ev.stopPropagation();selectImageDecoration(path);});path.addEventListener('click',function(ev){ev.stopPropagation();selectImageDecoration(path);});path.setAttribute('d','M'+x+' '+y);path.setAttribute('fill','none');path.setAttribute('stroke',color||'#ff3b30');path.setAttribute('stroke-width',String(width||8));path.setAttribute('stroke-linecap','round');path.setAttribute('stroke-linejoin','round');svg.appendChild(path);svg.setPointerCapture(e.pointerId);};
 svg.onpointermove=function(e){if(!drawing||!path)return;const r=svg.getBoundingClientRect(),x=(e.clientX-r.left)/r.width*1000,y=(e.clientY-r.top)/r.height*1000;path.setAttribute('d',path.getAttribute('d')+' L'+x+' '+y);};
 svg.onpointerup=function(){drawing=false;path=null;notifyChanged();};
};
})();
</script></body></html>
""".trimIndent()

@Composable
fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var selected by remember { mutableStateOf(XingtuV4Selection.NONE) }
    var panelTab by remember { mutableStateOf("字体") }
    var panelVisible by remember { mutableStateOf(false) }
    var webReady by remember { mutableStateOf(false) }
    var imageOpacity by remember { mutableFloatStateOf(100f) }
    var imageWidth by remember { mutableFloatStateOf(100f) }
    var canvasHtml by remember { mutableStateOf("") }
    var selectedImageFile by remember { mutableStateOf("") }
    var stickerImportMode by remember { mutableStateOf(false) }
    var cropActive by remember { mutableStateOf(false) }
    var adjustActive by remember { mutableStateOf(false) }
    var adjustSourceFile by remember { mutableStateOf("") }
    val textPanelStateHolder = rememberSaveableStateHolder()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (!mime.startsWith("image/")) error("请选择图片文件")
            val ext = when (mime.lowercase(Locale.ROOT)) {
                "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"
                "image/heic" -> "heic"; else -> "jpg"
            }
            val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
            var id = vm.newId()
            var target = File(dir, "$id.$ext")
            while (target.exists()) { id = vm.newId(); target = File(dir, "$id.$ext") }
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                ?: error("无法读取图片")
            if (target.length() > 25L * 1024 * 1024) { target.delete(); error("图片文件过大（最大 25 MB）") }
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
        }.onFailure { vm.toast("图片导入失败：${it.message ?: "无法读取图片"}") }
    }

    BackHandler(enabled = cropActive) { cropActive = false }
    BackHandler(enabled = adjustActive) {
        val original = File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile)
        val url = "https://xingtu.local/assets/" + original.name
        webView?.evaluateJavascript("xingtuInsertImage(" + JSONObject.quote(url) + "," + JSONObject.quote(original.name) + ")", null)
        adjustActive = false
    }

    if (cropActive) {
        val cropFile = remember(selectedImageFile) { File(File(context.filesDir, "xingtu_v4_media"), selectedImageFile) }
        val cropBitmap = remember(selectedImageFile) { runCatching { BitmapFactory.decodeFile(cropFile.absolutePath) }.getOrNull() }
        if (cropBitmap != null) {
            XingtuV4CropEditor(source = cropBitmap, onCancel = { cropActive = false }, onConfirm = { cropped ->
                runCatching {
                    val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                    val output = File(dir, "crop_" + vm.newId() + ".png")
                    output.outputStream().use { stream ->
                        if (!cropped.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) error("裁剪图片保存失败")
                    }
                    selectedImageFile = output.name
                    val url = "https://xingtu.local/assets/" + output.name
                    webView?.evaluateJavascript("xingtuInsertImage(" + JSONObject.quote(url) + "," + JSONObject.quote(output.name) + ")", null)
                    cropActive = false
                    selected = XingtuV4Selection.IMAGE
                }.onFailure { vm.toast("裁剪失败：" + (it.message ?: "无法保存图片")) }
            })
        } else {
            Column(Modifier.fillMaxSize().background(Color(0xFF111111)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("无法读取当前图片", color = Color.White)
                TextButton(onClick = { cropActive = false }) { Text("返回", color = Color(0xFF80B5FF)) }
            }
        }
        return
    }

    if (adjustActive) {
        val originalFile = remember(adjustSourceFile) { File(File(context.filesDir, "xingtu_v4_media"), adjustSourceFile) }
        val originalBitmap = remember(adjustSourceFile) { runCatching { BitmapFactory.decodeFile(originalFile.absolutePath) }.getOrNull() }
        if (originalBitmap != null) {
            XingtuV4ColorAdjustEditor(
                source = originalBitmap,
                onCancel = {
                    val url = "https://xingtu.local/assets/" + originalFile.name
                    webView?.evaluateJavascript("xingtuInsertImage(" + JSONObject.quote(url) + "," + JSONObject.quote(originalFile.name) + ")", null)
                    adjustActive = false
                },
                onPreview = { preview ->
                    runCatching {
                        val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                        val output = File(dir, "adjust_preview.png")
                        output.outputStream().use { stream -> preview.compress(android.graphics.Bitmap.CompressFormat.PNG, 92, stream) }
                        val url = "https://xingtu.local/assets/adjust_preview.png?v=" + System.nanoTime()
                        webView?.evaluateJavascript("xingtuInsertImage(" + JSONObject.quote(url) + ",\"adjust_preview.png\")", null)
                    }
                },
                onConfirm = { adjusted ->
                    runCatching {
                        val dir = File(context.filesDir, "xingtu_v4_media").apply { mkdirs() }
                        val output = File(dir, "adjust_" + vm.newId() + ".png")
                        output.outputStream().use { stream ->
                            if (!adjusted.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) error("调色图片保存失败")
                        }
                        selectedImageFile = output.name
                        val url = "https://xingtu.local/assets/" + output.name
                        webView?.evaluateJavascript("xingtuInsertImage(" + JSONObject.quote(url) + "," + JSONObject.quote(output.name) + ")", null)
                        adjustActive = false
                        selected = XingtuV4Selection.IMAGE
                    }.onFailure { vm.toast("调色失败：" + (it.message ?: "无法保存图片")) }
                }
            )
        } else {
            Column(Modifier.fillMaxSize().background(Color(0xFF111111)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("无法读取当前图片", color = Color.White)
                TextButton(onClick = { adjustActive = false }) { Text("返回", color = Color(0xFF80B5FF)) }
            }
        }
        return
    }

    BackHandler(enabled = true) {
        when {
            panelVisible -> panelVisible = false
            selected != XingtuV4Selection.NONE -> selected = XingtuV4Selection.NONE
            else -> onBack()
        }
    }

    val ink = AppColors.TextMain
    val muted = AppColors.TextDim
    val accent = AppColors.Theme
    Column(Modifier.fillMaxSize().background(AppColors.Bg)) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("返回", color = ink, fontSize = 13.sp) }
            Text("醒图 4.0", color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("文字 / 图片编辑", color = muted, fontSize = 11.sp)
            TextButton(onClick = {
                if (webReady) webView?.evaluateJavascript("xingtuExportImage()", null)
                else vm.toast("画布正在加载，请稍后再试")
            }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("导出", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp).clip(RoundedCornerShape(7.dp)).border(1.dp, AppColors.Line, RoundedCornerShape(7.dp)),
            factory = { ctx ->
                WebView(ctx).apply {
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
                            selected = when (kind) { "text" -> XingtuV4Selection.TEXT; "image" -> XingtuV4Selection.IMAGE; "decoration" -> XingtuV4Selection.DECORATION; else -> XingtuV4Selection.NONE }
                            if (kind == "none") panelVisible = false
                        },
                        onChanged = { canvasHtml = it },
                        onImageSelected = { selectedImageFile = it },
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
                        }
                    ), "XingtuBridge")
                    webViewClient = XingtuV4AssetClient(ctx) { webReady = true }
                    loadDataWithBaseURL("https://xingtu.local/", xingtuV4CanvasHtml(), "text/html", "UTF-8", null)
                    webView = this
                }
            },
            update = { webView = it }
        )
        if (selected == XingtuV4Selection.TEXT) {
            Row(Modifier.fillMaxWidth().height(54.dp).background(Color(0xFF181818)).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("字体", "样式", "排版", "透明度").forEach { item ->
                    TextButton(onClick = { panelTab = item; panelVisible = true }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp)) {
                        Text(item, color = if (panelVisible && panelTab == item) Color(0xFF80B5FF) else Color.White, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = { webView?.evaluateJavascript("xingtuDeleteSelectedText()", null); selected = XingtuV4Selection.NONE }) { Text("删除", color = Color(0xFFE58A8A), fontSize = 12.sp) }
            }
        } else if (selected == XingtuV4Selection.IMAGE) {
            Row(Modifier.fillMaxWidth().height(54.dp).background(Color(0xFF181818)).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) { Text("替换", color = Color.White, fontSize = 12.sp) }
                TextButton(onClick = {
                    if (selectedImageFile.isNotBlank()) { adjustSourceFile = selectedImageFile; adjustActive = true } else vm.toast("请先选中图片")
                }) { Text("调色", color = Color(0xFF80B5FF), fontSize = 12.sp) }
                TextButton(onClick = { if (selectedImageFile.isNotBlank()) cropActive = true else vm.toast("请先选中图片") }) { Text("裁剪", color = Color(0xFF80B5FF), fontSize = 12.sp) }
                TextButton(onClick = { panelVisible = true }) { Text("透明度 / 大小", color = Color.White, fontSize = 12.sp) }
                TextButton(onClick = { webView?.evaluateJavascript("xingtuDeleteSelectedImage()", null); selected = XingtuV4Selection.NONE }) { Text("删除", color = Color(0xFFE58A8A), fontSize = 12.sp) }
            }
        }
        if (panelVisible && selected == XingtuV4Selection.DECORATION) {
            val tabs = listOf("文字", "贴纸", "形状", "涂鸦", "标记", "样式", "边框", "背景", "比例")
            val actions = when (panelTab) {
                "文字" -> listOf("标题文字", "副标题", "花字")
                "贴纸" -> listOf("✨", "❤️", "🌸", "⭐", "🎀", "☁️", "🌈", "📍", "🏷️", "📷", "相册导入")
                "形状" -> listOf("heart", "star", "arrow", "bubble", "circle", "square")
                "涂鸦" -> listOf("红色画笔", "白色画笔", "荧光笔", "撤销上一笔")
                "标记" -> listOf("arrow", "box", "circle", "number", "highlight", "spotlight")
                "样式" -> listOf("编辑", "放大", "缩小", "左旋", "右旋", "白色", "黑色", "红色", "蓝色", "白描边", "黑描边", "文字底框", "取消底框", "发光", "阴影", "复制", "删除")
                "边框" -> listOf("白边", "film", "polaroid", "stamp")
                "背景" -> listOf("white", "cream", "black", "pink", "blue", "gradient", "dots", "stripes")
                else -> listOf("原比例", "square", "portrait", "landscape")
            }
            Column(Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 330.dp).background(Color(0xFF181818)).border(0.5.dp, AppColors.Line).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    tabs.forEach { tab -> TextButton(onClick = { panelTab = tab }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 3.dp)) { Text(tab, color = if (panelTab == tab) accent else Color.White, fontSize = 11.sp) } }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { panelVisible = false }, contentPadding = PaddingValues(0.dp)) { Text("收起", color = accent, fontSize = 11.sp) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    actions.forEach { item ->
                        TextButton(onClick = {
                            when (panelTab) {
                                "文字" -> webView?.evaluateJavascript("xingtuAddDecoration('text',${JSONObject.quote(if (item == "标题文字") "拾光时刻" else if (item == "副标题") "记录生活的美好" else "𝓢𝓽𝔂𝓵𝓮")})", null)
                                "贴纸" -> if (item == "相册导入") { stickerImportMode = true; imagePicker.launch(arrayOf("image/*")) } else webView?.evaluateJavascript("xingtuAddDecoration('emoji',${JSONObject.quote(item)})", null)
                                "形状" -> webView?.evaluateJavascript("xingtuAddDecoration('shape',${JSONObject.quote(item)})", null)
                                "涂鸦" -> webView?.evaluateJavascript(if (item == "撤销上一笔") "xingtuUndoDoodle()" else if (item == "红色画笔") "xingtuStartDoodle('#ff3b30',8)" else if (item == "白色画笔") "xingtuStartDoodle('#ffffff',8)" else "xingtuStartDoodle('#ffe45e',18)", null)
                                "标记" -> webView?.evaluateJavascript("xingtuAddDecoration('mark',${JSONObject.quote(item)})", null)
                                "边框" -> webView?.evaluateJavascript("xingtuSetFrame(${JSONObject.quote(if (item == "白边") "white" else item)})", null)
                                "背景" -> webView?.evaluateJavascript("xingtuSetBackdrop(${JSONObject.quote(item)})", null)
                                "样式" -> when (item) {
                                    "编辑" -> webView?.evaluateJavascript("xingtuDecorationCommand('edit')", null)
                                    "放大" -> webView?.evaluateJavascript("xingtuDecorationCommand('enlarge')", null)
                                    "缩小" -> webView?.evaluateJavascript("xingtuDecorationCommand('reduce')", null)
                                    "左旋" -> webView?.evaluateJavascript("xingtuDecorationCommand('rotateLeft')", null)
                                    "右旋" -> webView?.evaluateJavascript("xingtuDecorationCommand('rotateRight')", null)
                                    "白色" -> webView?.evaluateJavascript("xingtuDecorationCommand('color','#ffffff')", null)
                                    "黑色" -> webView?.evaluateJavascript("xingtuDecorationCommand('color','#222222')", null)
                                    "红色" -> webView?.evaluateJavascript("xingtuDecorationCommand('color','#ff3b30')", null)
                                    "蓝色" -> webView?.evaluateJavascript("xingtuDecorationCommand('color','#3987f7')", null)
                                    "白描边" -> webView?.evaluateJavascript("xingtuDecorationCommand('stroke','#ffffff')", null)
                                    "黑描边" -> webView?.evaluateJavascript("xingtuDecorationCommand('stroke','#222222')", null)
                                    "文字底框" -> webView?.evaluateJavascript("xingtuDecorationCommand('textBackground')", null)
                                    "取消底框" -> webView?.evaluateJavascript("xingtuDecorationCommand('clearBackground')", null)
                                    "发光" -> webView?.evaluateJavascript("xingtuDecorationCommand('glow')", null)
                                    "阴影" -> webView?.evaluateJavascript("xingtuDecorationCommand('shadow')", null)
                                    "复制" -> webView?.evaluateJavascript("xingtuDecorationCommand('duplicate')", null)
                                    else -> webView?.evaluateJavascript("xingtuDecorationCommand('delete')", null)
                                }
                                else -> webView?.evaluateJavascript("xingtuSetCanvasRatio(${JSONObject.quote(item)})", null)
                            }
                        }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) { Text(item, color = Color.White, fontSize = 12.sp) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { webView?.evaluateJavascript("xingtuDeleteSelectedDecoration()", null) }) { Text("删除选中装饰", color = Color(0xFFE58A8A), fontSize = 11.sp) }
                }
            }
        }
        if (selected == XingtuV4Selection.TEXT) {
            textPanelStateHolder.SaveableStateProvider("xingtu-v4-text-panel") {
                if (panelVisible) {
                    Column(Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 330.dp).background(Color(0xFF181818)).border(0.5.dp, AppColors.Line)) {
                        Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(panelTab, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { panelVisible = false }, contentPadding = PaddingValues(0.dp)) { Text("收起", color = accent, fontSize = 11.sp) }
                        }
                        XingtuV4TextEditorPanel(
                            tab = panelTab,
                            onCommand = { name, value ->
                                val valueJson = value?.let { JSONObject.quote(it) } ?: "null"
                                webView?.evaluateJavascript("xingtuApplyTextCommand(${JSONObject.quote(name)},$valueJson)", null)
                            },
                            onCss = { property, value ->
                                webView?.evaluateJavascript("xingtuApplyTextStyle(${JSONObject.quote(property)},${JSONObject.quote(value)})", null)
                            }
                        )
                    }
                }
            }
        } else if (panelVisible && selected == XingtuV4Selection.IMAGE) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF181818)).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("图片透明度", color = Color.White, fontSize = 11.sp); Spacer(Modifier.weight(1f)); Text("${imageOpacity.toInt()}%", color = Color.White, fontSize = 10.sp)
                }
                Slider(value = imageOpacity, onValueChange = { imageOpacity = it; webView?.evaluateJavascript("xingtuApplyImageStyle('opacity',${it / 100f})", null) }, valueRange = 0f..100f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("图片宽度", color = Color.White, fontSize = 11.sp); Spacer(Modifier.weight(1f)); Text("${imageWidth.toInt()}%", color = Color.White, fontSize = 10.sp)
                }
                Slider(value = imageWidth, onValueChange = { imageWidth = it; webView?.evaluateJavascript("xingtuApplyImageStyle('width','${it.toInt()}%')", null) }, valueRange = 20f..100f)
            }
        }
        if (!panelVisible) {
            Row(
                Modifier.fillMaxWidth().height(64.dp).background(Color(0xFF181818)).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    selected = XingtuV4Selection.NONE
                    panelVisible = false
                }, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        XingtuV4DockIcon("画布", if (selected == XingtuV4Selection.NONE) accent else Color.White, Modifier.size(22.dp))
                        Text("画布", color = if (selected == XingtuV4Selection.NONE) accent else Color.White, fontSize = 11.sp)
                    }
                }
                TextButton(onClick = {
                    if (selected == XingtuV4Selection.TEXT) {
                        panelTab = "字体"
                        panelVisible = true
                    } else {
                        webView?.evaluateJavascript("xingtuAddText()", null)
                    }
                }, enabled = webReady, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        XingtuV4DockIcon("文字", if (selected == XingtuV4Selection.TEXT) accent else Color.White, Modifier.size(22.dp))
                        Text("文字", color = if (selected == XingtuV4Selection.TEXT) accent else Color.White, fontSize = 11.sp)
                    }
                }
                TextButton(onClick = {
                    if (selected == XingtuV4Selection.IMAGE) {
                        panelVisible = true
                    } else {
                        imagePicker.launch(arrayOf("image/*"))
                    }
                }, enabled = webReady, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        XingtuV4DockIcon("图片", if (selected == XingtuV4Selection.IMAGE) accent else Color.White, Modifier.size(22.dp))
                        Text("图片", color = if (selected == XingtuV4Selection.IMAGE) accent else Color.White, fontSize = 11.sp)
                    }
                }
                TextButton(onClick = { if (selected == XingtuV4Selection.IMAGE) { selected = XingtuV4Selection.DECORATION; panelTab = "贴纸"; panelVisible = true } else { vm.toast("请先选中一张图片，再使用装饰功能") } }, enabled = webReady, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        XingtuV4DockIcon("装饰", if (selected == XingtuV4Selection.DECORATION) accent else Color.White, Modifier.size(22.dp))
                        Text("装饰", color = if (selected == XingtuV4Selection.DECORATION) accent else Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
