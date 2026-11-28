package com.shiwanju.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas as BCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

private data class CropBox(val x:Float=0f,val y:Float=0f,val w:Float=1f,val h:Float=1f){val r get()=x+w;val b get()=y+h}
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
fun XingtuV4CropEditor(source:Bitmap,onCancel:()->Unit,onConfirm:(Bitmap)->Unit){
 var state by remember(source){mutableStateOf(CropState())}
 var ratio by remember(source){mutableStateOf(cropRatios[0])}
 val preview=remember(source,state){state.preview(source)}
 Column(Modifier.fillMaxSize().background(Color(0xFF111111))){
  Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){TextButton(onClick=onCancel){Text("取消",color=Color.White)};Text("裁剪",color=Color.White,fontSize=16.sp);Spacer(Modifier.weight(1f));TextButton(onClick={onConfirm(state.apply(source))}){Text("完成",color=Color(0xFF80B5FF))}}
  CropPreviewCanvas(preview,state.box,ratio.ratio?.takeIf{it>0f},Modifier.fillMaxWidth().weight(1f)){state=state.copy(box=it)}
  Column(Modifier.fillMaxWidth().background(Color(0xFF1B1B1B)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text("拉直",color=Color.White,fontSize=12.sp);Slider(value=state.straighten,onValueChange={state=state.copy(straighten=it)},valueRange=-30f..30f,modifier=Modifier.weight(1f));Text("${state.straighten.toInt()}°",color=Color.White,fontSize=11.sp);TextButton(onClick={state=CropState();ratio=cropRatios[0]}){Text("还原",color=Color(0xFF80B5FF))}}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){TextButton(onClick={state=state.copy(turns=(state.turns+1)%4,box=CropBox(1-state.box.b,state.box.x,state.box.h,state.box.w));ratio=cropRatios[0]}){Text("↻ 旋转",color=Color.White)};TextButton(onClick={state=state.copy(flip=!state.flip,box=state.box.copy(x=1-state.box.r))}){Text("↔ 水平翻转",color=Color.White)};TextButton(onClick={state=state.copy(flipV=!state.flipV,box=state.box.copy(y=1-state.box.b))}){Text("↕ 垂直翻转",color=Color.White)}}
   Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){cropRatios.forEach{item->TextButton(onClick={ratio=item;val target=item.ratio?.let{if(it==0f){val (ow,oh)=state.size(source.width,source.height);ow.toFloat()/oh} else it};if(target==null)state=state.copy(box=CropBox()) else {val(w,h)=state.size(source.width,source.height);val n=target*h/w;val cw=if(n>=1)1f else n;val ch=if(n>=1)1/n else 1f;state=state.copy(box=CropBox((1-cw)/2,(1-ch)/2,cw,ch))}},colors=ButtonDefaults.textButtonColors(containerColor=if(ratio==item)Color(0xFF315A91) else Color(0xFF303030)),contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)){Text(item.name,color=Color.White,fontSize=11.sp)}}}
  }
 }
}

@Composable
private fun CropPreviewCanvas(bitmap:Bitmap,box:CropBox,locked:Float?,modifier:Modifier=Modifier,onChange:(CropBox)->Unit){
 val image=remember(bitmap){bitmap.asImageBitmap()}
 Canvas(modifier.padding(12.dp).pointerInput(bitmap,locked){
  var active=-1
  var currentBox=box
  detectDragGestures(onDragStart={p->
   currentBox=box
   val scale=min((size.width-32.dp.toPx())/bitmap.width,(size.height-32.dp.toPx())/bitmap.height);val iw=bitmap.width*scale;val ih=bitmap.height*scale;val l=(size.width-iw)/2+currentBox.x*iw;val t=(size.height-ih)/2+currentBox.y*ih;val r=(size.width-iw)/2+currentBox.r*iw;val b=(size.height-ih)/2+currentBox.b*ih;val c=32.dp.toPx()
   active=when{hypot(p.x-l,p.y-t)<c->0;hypot(p.x-r,p.y-t)<c->1;hypot(p.x-l,p.y-b)<c->2;hypot(p.x-r,p.y-b)<c->3;p.x in l..r&&p.y in t..b->4;else->-1}
  },onDrag={change,delta->change.consume();if(active>=0){val scale=min((size.width-32.dp.toPx())/bitmap.width,(size.height-32.dp.toPx())/bitmap.height);val dx=delta.x/(bitmap.width*scale);val dy=delta.y/(bitmap.height*scale);var l=currentBox.x;var t=currentBox.y;var r=currentBox.r;var b=currentBox.b;if(active==4){l=(l+dx).coerceIn(0f,1-currentBox.w);t=(t+dy).coerceIn(0f,1-currentBox.h);r=l+currentBox.w;b=t+currentBox.h}else{if(active==0||active==2)l=(l+dx).coerceIn(0f,r-.06f) else r=(r+dx).coerceIn(l+.06f,1f);if(active==0||active==1)t=(t+dy).coerceIn(0f,b-.06f) else b=(b+dy).coerceIn(t+.06f,1f);if(locked!=null){val target=locked*bitmap.height/bitmap.width;val w=r-l;val h=b-t;if(w/h>target){val nw=h*target;if(active==0||active==2)l=r-nw else r=l+nw}else{val nh=w/target;if(active==0||active==1)t=b-nh else b=t+nh}}};currentBox=CropBox(l,t,r-l,b-t);onChange(currentBox)}},onDragEnd={active=-1},onDragCancel={active=-1})
 }){
  val pad=16.dp.toPx();val scale=min((size.width-pad*2)/bitmap.width,(size.height-pad*2)/bitmap.height);val iw=bitmap.width*scale;val ih=bitmap.height*scale;val left=(size.width-iw)/2;val top=(size.height-ih)/2;drawImage(image,dstOffset=androidx.compose.ui.unit.IntOffset(left.roundToInt(),top.roundToInt()),dstSize=androidx.compose.ui.unit.IntSize(iw.roundToInt(),ih.roundToInt()))
  val l=left+box.x*iw;val t=top+box.y*ih;val r=left+box.r*iw;val b=top+box.b*ih;val shade=Path().apply{fillType=PathFillType.EvenOdd;addRect(androidx.compose.ui.geometry.Rect(left,top,left+iw,top+ih));addRect(androidx.compose.ui.geometry.Rect(l,t,r,b))};drawPath(shade,Color.Black.copy(alpha=.62f));for(i in 1..2){val x=l+(r-l)*i/3;val y=t+(b-t)*i/3;drawLine(Color.White.copy(alpha=.5f),Offset(x,t),Offset(x,b),1f);drawLine(Color.White.copy(alpha=.5f),Offset(l,y),Offset(r,y),1f)};drawRect(Color.White,Offset(l,t),Size(r-l,b-t),style=androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
  val c=18.dp.toPx();listOf(Offset(l,t) to Offset(1f,1f),Offset(r,t) to Offset(-1f,1f),Offset(l,b) to Offset(1f,-1f),Offset(r,b) to Offset(-1f,-1f)).forEach{(p,s)->drawLine(Color.White,p,Offset(p.x+s.x*c,p.y),4f);drawLine(Color.White,p,Offset(p.x,p.y+s.y*c),4f)}
 }
}
