package com.shiwanju.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas as BCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Icon
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import com.shiwanju.app.xingtu.overlay.ui.sym
import com.shiwanju.app.xingtu.overlay.XingtuOverlayPanel
import com.shiwanju.app.xingtu.overlay.XingtuOverlaySession
import com.shiwanju.app.xingtu.overlay.OverlayRenderer
import com.shiwanju.app.xingtu.overlay.ui.XingtuV4CategoryActionDock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CropBox(val x:Float=0f,val y:Float=0f,val w:Float=1f,val h:Float=1f){val r get()=x+w;val b get()=y+h}
private data class CropTarget(val cx:Float=.5f,val cy:Float=.5f,val width:Float=1f,val height:Float=1f,val rotation:Float=0f)
private data class CropState(val flip:Boolean=false,val flipV:Boolean=false,val turns:Int=0,val straighten:Float=0f,val box:CropBox=CropBox()){
 fun size(w:Int,h:Int)=if(turns%2!=0) h to w else w to h
 private fun matrix(w:Int,h:Int):Matrix{
  val m=Matrix()
  if(flip){m.postScale(-1f,1f);m.postTranslate(w.toFloat(),0f)}
  if(flipV){m.postScale(1f,-1f);m.postTranslate(0f,h.toFloat())}
  val t=((turns%4)+4)%4
  if(t!=0){m.postRotate(90f*t);val r=RectF(0f,0f,w.toFloat(),h.toFloat());m.mapRect(r);m.postTranslate(-r.left,-r.top)}
  val(ow,oh)=size(w,h)
  if(abs(straighten)>.01f){val a=abs(Math.toRadians(straighten.toDouble()));val s=(cos(a)+sin(a)*max(ow.toDouble()/oh,oh.toDouble()/ow)).toFloat();m.postTranslate(-ow/2f,-oh/2f);m.postRotate(straighten);m.postScale(s,s);m.postTranslate(ow/2f,oh/2f)}
  return m
 }
 fun preview(src:Bitmap):Bitmap{if(!flip&&!flipV&&turns%4==0&&abs(straighten)<.01f)return src;val(w,h)=size(src.width,src.height);return Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also{BCanvas(it).drawBitmap(src,matrix(src.width,src.height),Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))}}
 fun apply(src:Bitmap):Bitmap{val(w,h)=size(src.width,src.height);val l=floor(box.x*w).toInt().coerceIn(0,w-1);val t=floor(box.y*h).toInt().coerceIn(0,h-1);val r=ceil(box.r*w).toInt().coerceIn(l+1,w);val b=ceil(box.b*h).toInt().coerceIn(t+1,h);if(!flip&&!flipV&&turns%4==0&&abs(straighten)<.01f)return Bitmap.createBitmap(src,l,t,r-l,b-t);val m=matrix(src.width,src.height);m.postTranslate(-l.toFloat(),-t.toFloat());return Bitmap.createBitmap(r-l,b-t,Bitmap.Config.ARGB_8888).also{BCanvas(it).drawBitmap(src,m,Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))}}
}
private data class CropRatio(val name:String,val ratio:Float?)
private val cropRatios=listOf(CropRatio("自由",null),CropRatio("原始",0f),CropRatio("1:1",1f),CropRatio("3:4",.75f),CropRatio("4:3",4f/3),CropRatio("9:16",9f/16),CropRatio("16:9",16f/9),CropRatio("2:3",2f/3),CropRatio("3:2",1.5f))

@Composable
fun XingtuV4CropEditor(source:Bitmap,onCancel:()->Unit,onConfirm:(Bitmap)->Unit,coverAspectRatio:Float?=null,onSwitchTool:((String)->Unit)?=null,onSave:((Bitmap)->Unit)?=null,onUndo:()->Unit={},onRedo:()->Unit={},canUndo:Boolean=false,canRedo:Boolean=false,active:Boolean=true,overlayPreview:((Bitmap)->Bitmap)?=null,compareBitmap:Bitmap?=null,layerSession:XingtuOverlaySession?=null,layerBaseBitmap:Bitmap?=null,onAddLayer:()->Unit={},searchTarget:String?=null){
 val coverOption=remember(coverAspectRatio){coverAspectRatio?.takeIf{it>0f}?.let{CropRatio("封面",it)}}
 val ratioOptions=remember(coverOption){if(coverOption==null)cropRatios else cropRatios+coverOption}
 val initialBox=remember(source,coverAspectRatio){
  val target=coverAspectRatio?.takeIf{it>0f}
  if(target==null) CropBox() else {
   val normalizedAspect=target*source.height.toFloat()/source.width
   val w=if(normalizedAspect<1f) normalizedAspect else 1f
   val h=if(normalizedAspect<1f) 1f else 1f/normalizedAspect
   CropBox((1f-w)/2f,(1f-h)/2f,w,h)
  }
 }
 var state by remember(source,coverAspectRatio){mutableStateOf(CropState(box=initialBox))}
 var panelVisible by remember { mutableStateOf(true) }
 var comparing by remember { mutableStateOf(false) }
 var layerPanelVisible by remember { mutableStateOf(false) }
 var layerPanelTab by remember { mutableStateOf("图层") }
 var cropSubTab by remember(source,coverAspectRatio){mutableStateOf("裁剪")}
 LaunchedEffect(searchTarget) { if(searchTarget=="旋转与翻转") { cropSubTab="翻转"; panelVisible=true } }
 var ratio by remember(source,coverAspectRatio){mutableStateOf(coverOption?:cropRatios[0])}
 var cropUndo by remember(source,coverAspectRatio){mutableStateOf(listOf<CropState>())}
 var cropRedo by remember(source,coverAspectRatio){mutableStateOf(listOf<CropState>())}
 var cropGestureStart by remember(source,coverAspectRatio){mutableStateOf<CropState?>(null)}
 var applying by remember(source,coverAspectRatio){mutableStateOf(false)}
 val scope = rememberCoroutineScope()
 fun applyAndConfirm() {
  if (applying) return
  scope.launch {
   applying = true
   try {
    val result = withContext(Dispatchers.Default) { state.apply(source) }
    onConfirm(result)
    if (onSwitchTool != null) panelVisible = false
   } finally { applying = false }
  }
 }
 fun saveAndExport() {
  if (applying) return
  scope.launch {
   applying = true
   try {
    val result = withContext(Dispatchers.Default) { state.apply(source) }
    if (onSave != null) onSave.invoke(result) else onConfirm(result)
   } finally { applying = false }
  }
 }
 fun cancelCurrentTool() {
  state = CropState(box = initialBox)
  ratio = coverOption ?: cropRatios[0]
  cropSubTab = "裁剪"
  cropUndo = emptyList()
  cropRedo = emptyList()
  cropGestureStart = null
  if (onSwitchTool != null) panelVisible = false else onCancel()
 }
 fun beginCropGesture() { if (cropGestureStart == null) cropGestureStart = state }
 fun finishCropGesture() {
  val before = cropGestureStart ?: return
  if (before != state) { cropUndo = (cropUndo + before).takeLast(100); cropRedo = emptyList() }
  cropGestureStart = null
 }
 fun changeCrop(next: CropState) {
  if (next != state) {
   if (cropGestureStart == null) { cropUndo = (cropUndo + state).takeLast(100); cropRedo = emptyList() }
   state = next
  }
 }
 fun undoCrop() {
  finishCropGesture()
  if (cropUndo.isNotEmpty()) {
   cropRedo = (cropRedo + state).takeLast(100)
   state = cropUndo.last()
   cropUndo = cropUndo.dropLast(1)
  } else onUndo()
 }
 fun redoCrop() {
  finishCropGesture()
  if (cropRedo.isNotEmpty()) {
   cropUndo = (cropUndo + state).takeLast(100)
   state = cropRedo.last()
   cropRedo = cropRedo.dropLast(1)
  } else onRedo()
 }
 val preview=remember(source,state.flip,state.flipV,state.turns,state.straighten){state.preview(source)}
 val visiblePreview=remember(preview,overlayPreview){overlayPreview?.invoke(preview) ?: preview}
 val originalComposite=compareBitmap ?: source
 val canvasPreview=if(comparing) originalComposite else visiblePreview
 val cropTarget = remember(layerSession?.selected, layerBaseBitmap, state.turns) {
  val item = layerSession?.selected
  val base = layerBaseBitmap
  if (item == null || base == null) null else {
   val measured = OverlayRenderer.measure(item.copy(scale = 1f), base.width.toFloat())
   if (measured == null) null else {
    var targetWidth = measured.first * item.scale / base.width.toFloat()
    var targetHeight = measured.second * item.scale / base.height.toFloat()
    if (state.turns % 2 != 0) { val swap = targetWidth; targetWidth = targetHeight; targetHeight = swap }
    CropTarget(item.cx, item.cy, targetWidth.coerceAtLeast(.001f), targetHeight.coerceAtLeast(.001f), item.rotation)
   }
  }
 }
 BackHandler(enabled = active) {
  when {
   layerPanelVisible -> { layerSession?.rollbackToCheckpoint(); layerPanelVisible = false }
   panelVisible -> panelVisible = false
   else -> onCancel()
  }
 }
 Box(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg)) {
 Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).imePadding()){
  XingtuImageEditTopBar(onBack={ if (panelVisible) panelVisible = false else onCancel() },onUndo=::undoCrop,onRedo=::redoCrop,onSave=::saveAndExport,canUndo=cropUndo.isNotEmpty() || canUndo,canRedo=cropRedo.isNotEmpty() || canRedo)
  Box(Modifier.fillMaxWidth().weight(1f)) {
   if (comparing) {
    androidx.compose.foundation.Image(originalComposite.asImageBitmap(), contentDescription="原始图片对比", modifier=Modifier.fillMaxSize(), contentScale=androidx.compose.ui.layout.ContentScale.Fit)
   } else {
    CropPreviewCanvas(canvasPreview,state.box,ratio.ratio?.let{if(it==0f)1f else it*preview.height/preview.width},Modifier.fillMaxSize(),cropTarget,onGestureStart=::beginCropGesture,onGestureFinish=::finishCropGesture){changeCrop(state.copy(box=it))}
   }
   XingtuEditorCanvasControls(Modifier.align(Alignment.BottomEnd).padding(14.dp),onCompareChange={comparing=it},onOpenLayers={layerPanelVisible=true})
  }
  if (panelVisible) {
   Column(Modifier.fillMaxWidth().background(XingtuV4FixedDark.card).padding(start=16.dp,top=16.dp,end=16.dp,bottom=10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    if(cropSubTab=="裁剪") {
     Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
      ratioOptions.chunked(5).forEach { row ->
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        row.forEach { item ->
         Column(Modifier.weight(1f).clickable {
          ratio=item
          val target=item.ratio?.let { if(it==0f){val(ow,oh)=state.size(source.width,source.height);ow.toFloat()/oh}else it }
          if(target==null) changeCrop(state.copy(box=CropBox())) else {
           val(w,h)=state.size(source.width,source.height);val n=target*h/w
           val cw=if(n>=1)1f else n;val ch=if(n>=1)1/n else 1f
           changeCrop(state.copy(box=CropBox((1-cw)/2,(1-ch)/2,cw,ch)))
          }
         }.padding(vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
          val shapeRatio=item.ratio?.let{if(it==0f)source.width.toFloat()/source.height else it}?:1f
          val iconW=if(shapeRatio>=1f)27.dp else (27f*shapeRatio).coerceAtLeast(10f).dp
          val iconH=if(shapeRatio<1f)27.dp else (27f/shapeRatio).coerceAtLeast(10f).dp
          Canvas(Modifier.size(34.dp,30.dp)) {
           val ink=if(ratio==item)AppColors.Theme else XingtuV4FixedDark.dim
           val stroke=if(ratio==item)1.8.dp.toPx() else 1.45.dp.toPx()
           val cx=size.width/2f;val cy=size.height/2f
           val round=androidx.compose.ui.graphics.StrokeCap.Round
           when(item.name) {
            "自由" -> {
             // 自由裁剪：四角独立控制柄，不再叠加普通比例框或“＋”符号。
             val halfW=11.dp.toPx();val halfH=9.dp.toPx();val arm=6.dp.toPx()
             val l=cx-halfW;val r=cx+halfW;val t=cy-halfH;val b=cy+halfH
             listOf(
              Triple(Offset(l,t),1f,1f),Triple(Offset(r,t),-1f,1f),
              Triple(Offset(l,b),1f,-1f),Triple(Offset(r,b),-1f,-1f)
             ).forEach{(p,sx,sy)->
              drawLine(ink,p,Offset(p.x+sx*arm,p.y),stroke,cap=round)
              drawLine(ink,p,Offset(p.x,p.y+sy*arm),stroke,cap=round)
             }
            }
            "原始" -> {
             // 原始比例：以照片画幅表示源图，不与数字比例框混淆。
             val w=23.dp.toPx();val h=19.dp.toPx()
             val l=cx-w/2f;val t=cy-h/2f
             drawRoundRect(ink,Offset(l,t),Size(w,h),androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
             drawCircle(ink,1.8.dp.toPx(),Offset(l+6.dp.toPx(),t+5.dp.toPx()))
             val mountain=Path().apply{
              moveTo(l+3.dp.toPx(),t+h-4.dp.toPx())
              lineTo(l+9.dp.toPx(),t+9.dp.toPx())
              lineTo(l+13.dp.toPx(),t+13.dp.toPx())
              lineTo(l+17.dp.toPx(),t+8.dp.toPx())
              lineTo(l+w-3.dp.toPx(),t+h-4.dp.toPx())
             }
             drawPath(mountain,ink,style=androidx.compose.ui.graphics.drawscope.Stroke(width=stroke,cap=round,join=androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            else -> {
             val left=(size.width-iconW.toPx())/2f;val top=(size.height-iconH.toPx())/2f
             val right=left+iconW.toPx();val bottom=top+iconH.toPx()
             drawRect(ink.copy(alpha=.10f),Offset(left,top),Size(right-left,bottom-top))
             val corner=minOf(6.dp.toPx(),(right-left)/3f,(bottom-top)/3f)
             listOf(Triple(Offset(left,top),1f,1f),Triple(Offset(right,top),-1f,1f),Triple(Offset(left,bottom),1f,-1f),Triple(Offset(right,bottom),-1f,-1f)).forEach{(p,sx,sy)->
              drawLine(ink,Offset(p.x+sx*corner,p.y),p,stroke,cap=round)
              drawLine(ink,p,Offset(p.x,p.y+sy*corner),stroke,cap=round)
             }
            }
           }
          }
          Text(item.name,color=if(ratio==item)AppColors.Theme else XingtuV4FixedDark.dim,fontSize=10.sp,maxLines=1)
         }
        }
        repeat(5-row.size){Spacer(Modifier.weight(1f))}
       }
      }
     }
    } else {
     Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      Text("旋转",color=XingtuV4FixedDark.subText,fontSize=12.sp)
      XingtuV4StyledSlider(value=state.straighten,onValueChange={ next -> if (cropGestureStart == null) beginCropGesture(); changeCrop(state.copy(straighten=next)) },onValueChangeFinished=::finishCropGesture,valueRange=-180f..180f,modifier=Modifier.weight(1f))
      Text(state.straighten.toInt().toString(),color=XingtuV4FixedDark.subText.copy(alpha=.75f),fontSize=11.sp)
      TextButton(onClick={changeCrop(state.copy(straighten=0f,turns=0))}){Text("重置",color=AppColors.Theme,fontSize=11.sp)}
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
      CropActionButton("rotate.left","向左90°",Modifier.weight(1f)) {
       val b=state.box
       changeCrop(state.copy(turns=(state.turns+3)%4,box=CropBox(b.y,1f-b.x-b.w,b.h,b.w)))
      }
      CropActionButton("rotate.right","向右90°",Modifier.weight(1f)) {
       val b=state.box
       changeCrop(state.copy(turns=(state.turns+1)%4,box=CropBox(1f-b.y-b.h,b.x,b.h,b.w)))
      }
      CropActionButton("arrow.left.and.right.righttriangle.left.righttriangle.right","水平",Modifier.weight(1f)) {
       changeCrop(state.copy(flip=!state.flip,box=state.box.copy(x=1f-state.box.r)))
      }
      CropActionButton("arrow.left.and.right.righttriangle.left.righttriangle.right","垂直",Modifier.weight(1f), iconRotation = 90f) {
       changeCrop(state.copy(flipV=!state.flipV,box=state.box.copy(y=1f-state.box.b)))
      }
      CropActionButton("arrow.counterclockwise","重置",Modifier.weight(1f)) {
       changeCrop(state.copy(flip=false,flipV=false,turns=0,straighten=0f))
      }
     }
    }
    XingtuV4CategoryActionDock(
     tabs=listOf("裁剪","翻转"),
     selectedTab=cropSubTab,
     onTab={cropSubTab=it},
     onClose=::cancelCurrentTool,
     onConfirm=::applyAndConfirm,
     confirmEnabled=!applying,
     accent=AppColors.Theme,
     muted=XingtuV4FixedDark.dim
    )
   }
  }
  if (!panelVisible) XingtuImageEditToolDock("crop") { id ->
   if (id == "crop") panelVisible = true
   else if (!applying) scope.launch {
    applying = true
    try { val result = withContext(Dispatchers.Default) { state.apply(source) }; onConfirm(result); onSwitchTool?.invoke(id) }
    finally { applying = false }
   }
  }
 }
 if (layerPanelVisible && layerSession != null) {
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.58f)).clickable { layerSession.rollbackToCheckpoint(); layerPanelVisible=false })
  Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(XingtuV4FixedDark.card)) {
   XingtuOverlayPanel(session=layerSession,sourceBitmap=layerBaseBitmap,tab=layerPanelTab,onTab={layerPanelTab=it},
    onFinish={layerSession.commitCheckpoint();layerPanelVisible=false},
    onClose={layerSession.rollbackToCheckpoint();layerPanelVisible=false},
    onAddLayer=onAddLayer,maxHeight=420.dp,contentMaxHeight=300.dp)
  }
 }
 }
}

@Composable
private fun CropPreviewCanvas(
 bitmap:Bitmap,
 box:CropBox,
 locked:Float?,
 modifier:Modifier=Modifier,
 target:CropTarget?=null,
 onGestureStart:()->Unit,
 onGestureFinish:()->Unit,
 onChange:(CropBox)->Unit
){
 val image=remember(bitmap){bitmap.asImageBitmap()}
 val boxState=rememberUpdatedState(box)
 val lockedState=rememberUpdatedState(locked)
 val targetState=rememberUpdatedState(target)
 val changeState=rememberUpdatedState(onChange)
 val gestureStartState=rememberUpdatedState(onGestureStart)
 val gestureFinishState=rememberUpdatedState(onGestureFinish)
 Canvas(
  modifier.pointerInput(bitmap,target){
   awaitEachGesture {
    val down=awaitFirstDown(requireUnconsumed=false)
    val margin=24.dp.toPx()
    val scale=min(
     max(1f,size.width-margin*2)/bitmap.width,
     max(1f,size.height-margin*2)/bitmap.height
    )
    val iw=bitmap.width*scale
    val ih=bitmap.height*scale
    val img=Rect((size.width-iw)/2,(size.height-ih)/2,(size.width+iw)/2,(size.height+ih)/2)
    val t=targetState.value ?: CropTarget()
    val tw=img.width*t.width
    val th=img.height*t.height
    val center=Offset(img.left+t.cx*img.width,img.top+t.cy*img.height)
    val targetRect=Rect(center.x-tw/2,center.y-th/2,center.x+tw/2,center.y+th/2)
    fun unrotate(p:Offset):Offset {
     val rad=Math.toRadians(t.rotation.toDouble())
     val dx=p.x-center.x; val dy=p.y-center.y
     return Offset((center.x+dx*cos(rad)+dy*sin(rad)).toFloat(),(center.y-dx*sin(rad)+dy*cos(rad)).toFloat())
    }
    val current=boxState.value
    val frame=Rect(
     targetRect.left+current.x*targetRect.width,
     targetRect.top+current.y*targetRect.height,
     targetRect.left+current.r*targetRect.width,
     targetRect.top+current.b*targetRect.height
    )
    val localDown=unrotate(down.position)
    val aspect=lockedState.value
    val handle=cropHitTest(localDown,frame,aspect==null,density)
    if(handle==null) return@awaitEachGesture
    down.consume()
    gestureStartState.value()
    while(true){
     val event=awaitPointerEvent()
     val change=event.changes.firstOrNull{it.id==down.id}?:break
     if(!change.pressed) break
     val localNow=unrotate(change.position)
     val dx=(localNow.x-localDown.x)/targetRect.width.coerceAtLeast(1f)
     val dy=(localNow.y-localDown.y)/targetRect.height.coerceAtLeast(1f)
     changeState.value(cropUpdated(handle,current,dx,dy,aspect))
     change.consume()
    }
    gestureFinishState.value()
   }
  }
 ){
  val margin=24.dp.toPx()
  val scale=min(
   max(1f,size.width-margin*2)/bitmap.width,
   max(1f,size.height-margin*2)/bitmap.height
  )
  val iw=bitmap.width*scale
  val ih=bitmap.height*scale
  val img=Rect((size.width-iw)/2,(size.height-ih)/2,(size.width+iw)/2,(size.height+ih)/2)
  drawImage(
   image,
   dstOffset=androidx.compose.ui.unit.IntOffset(img.left.roundToInt(),img.top.roundToInt()),
   dstSize=androidx.compose.ui.unit.IntSize(iw.roundToInt(),ih.roundToInt())
  )
  val t=target ?: CropTarget()
  val tw=img.width*t.width
  val th=img.height*t.height
  val center=Offset(img.left+t.cx*img.width,img.top+t.cy*img.height)
  val targetRect=Rect(center.x-tw/2,center.y-th/2,center.x+tw/2,center.y+th/2)
  rotate(Math.toDegrees(t.rotation.toDouble()).toFloat(),center) {
   val l=targetRect.left+box.x*targetRect.width
   val top=targetRect.top+box.y*targetRect.height
   val r=targetRect.left+box.r*targetRect.width
   val b=targetRect.top+box.b*targetRect.height
   val frame=Rect(l,top,r,b)
   val shade=Path().apply{
    fillType=PathFillType.EvenOdd
    addRect(img)
    addRect(frame)
   }
   drawPath(shade,Color.Black.copy(alpha=.62f))
   for(i in 1..2){
    val x=l+(r-l)*i/3
    val y=top+(b-top)*i/3
    drawLine(Color.White.copy(alpha=.45f),Offset(x,top),Offset(x,b),.5f*density)
    drawLine(Color.White.copy(alpha=.45f),Offset(l,y),Offset(r,y),.5f*density)
   }
   drawRect(Color.White,Offset(l,top),Size(r-l,b-top),style=androidx.compose.ui.graphics.drawscope.Stroke(1f*density))
   val corner=minOf(22f*density,(r-l)/3,(b-top)/3)
   listOf(
    Triple(Offset(l,top),1f,1f),Triple(Offset(r,top),-1f,1f),
    Triple(Offset(l,b),1f,-1f),Triple(Offset(r,b),-1f,-1f)
   ).forEach{(p,sx,sy)->
    drawLine(Color.White,Offset(p.x+sx*corner,p.y),p,3.5f*density)
    drawLine(Color.White,p,Offset(p.x,p.y+sy*corner),3.5f*density)
   }
  }
 }
}

@Composable
private fun CropActionButton(icon: String, label: String, modifier: Modifier = Modifier, iconRotation: Float = 0f, onClick: () -> Unit) {
 TextButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 1.dp, vertical = 5.dp)) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
   Icon(sym(icon), contentDescription = label, tint = XingtuV4FixedDark.text, modifier = Modifier.size(21.dp).graphicsLayer(rotationZ = iconRotation))
   Text(label, color = XingtuV4FixedDark.text, fontSize = 10.sp, maxLines = 1, softWrap = false)
  }
 }
}

private enum class CropHandle{MOVE,TOP_LEFT,TOP_RIGHT,BOTTOM_LEFT,BOTTOM_RIGHT,LEFT,RIGHT,TOP,BOTTOM}
private const val CROP_MIN_SIDE=.08f

private fun cropHitTest(p:Offset,frame:Rect,edges:Boolean,density:Float):CropHandle?{
 val corner=34f*density
 val edge=24f*density
 fun near(a:Offset)=kotlin.math.hypot(p.x-a.x,p.y-a.y)<corner
 if(near(frame.topLeft))return CropHandle.TOP_LEFT
 if(near(frame.topRight))return CropHandle.TOP_RIGHT
 if(near(frame.bottomLeft))return CropHandle.BOTTOM_LEFT
 if(near(frame.bottomRight))return CropHandle.BOTTOM_RIGHT
 if(edges){
  val inX=p.x>frame.left&&p.x<frame.right
  val inY=p.y>frame.top&&p.y<frame.bottom
  if(inY&&kotlin.math.abs(p.x-frame.left)<edge)return CropHandle.LEFT
  if(inY&&kotlin.math.abs(p.x-frame.right)<edge)return CropHandle.RIGHT
  if(inX&&kotlin.math.abs(p.y-frame.top)<edge)return CropHandle.TOP
  if(inX&&kotlin.math.abs(p.y-frame.bottom)<edge)return CropHandle.BOTTOM
 }
 return if(frame.contains(p))CropHandle.MOVE else null
}

private fun cropUpdated(handle:CropHandle,s:CropBox,dx:Float,dy:Float,aspect:Float?):CropBox{
 if(handle==CropHandle.MOVE){
  val x=(s.x+dx).coerceIn(0f,1f-s.w)
  val y=(s.y+dy).coerceIn(0f,1f-s.h)
  return s.copy(x=x,y=y)
 }
 if(aspect!=null)return cropLockedCorner(handle,s,dx,dy,aspect)
 var x0=s.x
 var y0=s.y
 var x1=s.r
 var y1=s.b
 when(handle){
  CropHandle.LEFT,CropHandle.TOP_LEFT,CropHandle.BOTTOM_LEFT->x0=(x0+dx).coerceIn(0f,x1-CROP_MIN_SIDE)
  CropHandle.RIGHT,CropHandle.TOP_RIGHT,CropHandle.BOTTOM_RIGHT->x1=(x1+dx).coerceIn(x0+CROP_MIN_SIDE,1f)
  else->{}
 }
 when(handle){
  CropHandle.TOP,CropHandle.TOP_LEFT,CropHandle.TOP_RIGHT->y0=(y0+dy).coerceIn(0f,y1-CROP_MIN_SIDE)
  CropHandle.BOTTOM,CropHandle.BOTTOM_LEFT,CropHandle.BOTTOM_RIGHT->y1=(y1+dy).coerceIn(y0+CROP_MIN_SIDE,1f)
  else->{}
 }
 return CropBox(x0,y0,x1-x0,y1-y0)
}

private fun cropLockedCorner(handle:CropHandle,s:CropBox,dx:Float,dy:Float,aspect:Float):CropBox{
 val sx=if(handle==CropHandle.TOP_RIGHT||handle==CropHandle.BOTTOM_RIGHT)1f else -1f
 val sy=if(handle==CropHandle.BOTTOM_LEFT||handle==CropHandle.BOTTOM_RIGHT)1f else -1f
 val ax=if(sx>0)s.x else s.r
 val ay=if(sy>0)s.y else s.b
 val maxW=if(sx>0)1f-ax else ax
 val maxH=if(sy>0)1f-ay else ay
 var w=max(s.w+sx*dx,(s.h+sy*dy)*aspect)
 w=min(w,maxW)
 w=min(w,maxH*aspect)
 w=max(w,CROP_MIN_SIDE)
 w=min(w,maxW)
 w=min(w,maxH*aspect)
 val h=w/aspect
 return CropBox(if(sx>0)ax else ax-w,if(sy>0)ay else ay-h,w,h)
}


@Composable
internal fun XingtuEditorCanvasControls(
    modifier: Modifier = Modifier,
    onCompareChange: (Boolean) -> Unit,
    onOpenLayers: () -> Unit
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha=.62f))
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        onCompareChange(true)
                        try { tryAwaitRelease() } finally { onCompareChange(false) }
                    })
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(sym("square.split.2x1"), contentDescription="按住对比", tint=Color.White)
        }
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha=.62f)).clickable(onClick=onOpenLayers),
            contentAlignment = Alignment.Center
        ) {
            Icon(sym("square.3.layers.3d"), contentDescription="图层", tint=Color.White)
        }
    }
}
