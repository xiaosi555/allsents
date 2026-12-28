package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private data class GlobalHit(val id:String,val type:String,val title:String,val body:String,val route:String)
private val globalTools = listOf(
 GlobalHit("home","功能","首页","拾万句","home"),
 GlobalHit("quote","功能","文案页","排版 文案","layout"),
 GlobalHit("article","功能","文章页","文章编辑 图片排版","xingtu_article_editor_v4"),
 GlobalHit("daily","功能","文案","每日十句 拾万句","quote_cards"),
 GlobalHit("reader","功能","阅读","导入书籍 阅读器","readest_library"),
 GlobalHit("conversion","功能","文件转换","PDF Word Excel PPT 图片","conversion"),
 GlobalHit("official","功能","拾万句","公众号","my:official"),
 GlobalHit("account","功能","账号","个人账号","my:accounts"),
 GlobalHit("texts","功能","文案记录","我的文案","my:texts"),
 GlobalHit("layouts","功能","版式","版式管理","my:layouts"),
 GlobalHit("more","功能","更多","设置","my:more"),
 GlobalHit("crop","功能","裁剪","图片工具","xingtu_image_editor:crop"),
 GlobalHit("color","功能","调色","图片工具","xingtu_image_editor:color"),
 GlobalHit("decor","功能","装饰","图片工具","xingtu_image_editor:decoration")
)
private fun readPdfSearchContent(context:Context,uri:Uri):String? {
 if(android.os.Build.VERSION.SDK_INT<35) return null
 val version=runCatching {
  context.contentResolver.query(
   uri,
   arrayOf(android.provider.OpenableColumns.SIZE,android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
   null,null,null
  )?.use { cursor ->
   val sizeIndex=cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
   val modifiedIndex=cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
   if(cursor.moveToFirst()) "${if(sizeIndex>=0) cursor.getLong(sizeIndex) else -1L}:${if(modifiedIndex>=0) cursor.getLong(modifiedIndex) else -1L}" else "unknown"
  } ?: "unknown"
 }.getOrDefault("unknown")
 val digest=java.security.MessageDigest.getInstance("SHA-256")
  .digest("${uri}:${version}".toByteArray(Charsets.UTF_8))
  .take(16).joinToString("") { "%02x".format(it) }
 val cacheDir=java.io.File(context.cacheDir,"global_search_pdf").apply { mkdirs() }
 val cache=java.io.File(cacheDir,"${digest}.txt")
 if(cache.isFile && cache.length()<=16L*1024L*1024L) {
  return runCatching { cache.readText(Charsets.UTF_8) }.getOrNull()
 }
 val extracted=runCatching {
  val descriptor=context.contentResolver.openFileDescriptor(uri,"r") ?: return null
  descriptor.use { fd ->
   android.graphics.pdf.PdfRenderer(fd).use { renderer ->
    buildString {
     for(index in 0 until renderer.pageCount) {
      renderer.openPage(index).use { page ->
       page.textContents.forEach { item ->
        if(length<16*1024*1024) append(item.text).append('\n')
       }
      }
      if(length>=16*1024*1024) break
     }
    }
   }
  }
 }.getOrNull() ?: return null
 if(extracted.toByteArray(Charsets.UTF_8).size<=16*1024*1024) {
  runCatching { cache.writeText(extracted,Charsets.UTF_8) }
 }
 return extracted
}

private fun highlightMatches(value:String, terms:List<String>):AnnotatedString = buildAnnotatedString {
 val ranges=terms.mapNotNull { term ->
  val start=value.indexOf(term,ignoreCase=true)
  if(start>=0) start until (start+term.length) else null
 }.sortedBy { it.first }
 var cursor=0
 ranges.forEach { range ->
  if(range.first>=cursor){
   append(value.substring(cursor,range.first))
   withStyle(SpanStyle(background=AppColors.Theme.copy(alpha=.16f),fontWeight=FontWeight.SemiBold)){
    append(value.substring(range.first,range.last+1))
   }
   cursor=range.last+1
  }
 }
 if(cursor<value.length) append(value.substring(cursor))
}

@Composable
fun GlobalSearchPage(vm:AppViewModel,onBack:()->Unit,onNavigate:(String)->Unit){
 val context=LocalContext.current
 val keyboardController=LocalSoftwareKeyboardController.current
 val prefs=remember { context.getSharedPreferences("global_search_history",Context.MODE_PRIVATE) }
 var query by rememberSaveable { mutableStateOf("") }
 var category by rememberSaveable { mutableStateOf("全部") }
 var selectedArticle by remember { mutableStateOf<GlobalHit?>(null) }
 var history by remember { mutableStateOf(prefs.getString("history","").orEmpty().split("\n").filter { it.isNotBlank() }) }
 val all=remember(vm.data.files.text,vm.data.articles){
  val favoriteQuoteIds=context.getSharedPreferences("quote_card_interactions",Context.MODE_PRIVATE).getStringSet("favorite_ids",emptySet())?.toSet().orEmpty()
  val quotes=vm.data.files.text.flatMap { module ->
   val tag=module.category.ifBlank { module.name.ifBlank { "未分类" } }
   quoteEntries(module.content).mapIndexed { index,raw ->
    val q=parseQuoteCard(module.id+":"+index,tag,raw,index.toLong())
    GlobalHit(q.id,"文案",q.text,listOf(q.author,q.source,tag,if(q.id in favoriteQuoteIds) "已收藏 收藏" else "").filter { it.isNotBlank() }.joinToString(" · "),"quote_cards")
   }
  }
  val articles=vm.data.articles.map { a ->
   val body=android.text.Html.fromHtml(a.html,android.text.Html.FROM_HTML_MODE_LEGACY).toString()
   GlobalHit(a.id,"文章",a.title,listOf(body.ifBlank { a.summary },if(a.isFavorite) "已收藏 收藏" else "").filter { it.isNotBlank() }.joinToString(" · "),"xiumi_article_layout")
  }
  val readerBooks=ReadestLocalStore.loadBooks(context).map { book ->
   val fileName=runCatching { android.net.Uri.parse(book.uri).lastPathSegment.orEmpty() }.getOrDefault("")
   GlobalHit(
    book.uri,"阅读",book.title,
    listOf(book.author,book.format,fileName).filter { it.isNotBlank() }.distinct().joinToString(" · "),
    "readest_library"
   )
  }
  val officialFavorite=context.getSharedPreferences("official_account",Context.MODE_PRIVATE).getBoolean("favorite",false)
  val officialArticles=loadOfficialArticlesForHome(context).map { article ->
   GlobalHit("official:"+article.url,"其他",article.title,
    listOf(article.summary,article.content,article.publishedAt,article.url,"公众号").filter { it.isNotBlank() }.joinToString(" · "),
    "official")
  }
  val officialAccountHit=if(officialFavorite) listOf(GlobalHit("official_account","其他","拾万句公众号","公众号账号 已收藏 收藏","official")) else emptyList()
  globalTools+quotes+articles+readerBooks+officialArticles+officialAccountHit
 }
 val terms=remember(query){query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }}
 var readerContentHits by remember { mutableStateOf<List<GlobalHit>>(emptyList()) }
 var readerIndexing by remember { mutableStateOf(false) }
 LaunchedEffect(terms) {
  if (terms.isEmpty()) {
   readerContentHits=emptyList()
   readerIndexing=false
  } else {
   // Wait for a short pause in typing so a fast query edit does not trigger
   // repeated document scans. The loader reuses its on-device text cache.
   readerContentHits=emptyList()
   delay(300)
   readerIndexing=true
   val found=withContext(Dispatchers.IO) {
    val results=mutableListOf<GlobalHit>()
    for (book in ReadestLocalStore.loadBooks(context)) {
     kotlinx.coroutines.currentCoroutineContext().ensureActive()
     val documentContent=when {
      book.format.equals("PDF",true) -> readPdfSearchContent(context,Uri.parse(book.uri))
      book.format.equals("CBZ",true) -> null
      else -> runCatching {
       ReadestDocumentLoader.open(context,Uri.parse(book.uri),book.format).readingContent
      }.getOrNull()
     } ?: ""
     val savedReadingContent=(
      ReadestLocalStore.loadBookmarks(context,book.uri).map { it.title } +
      ReadestLocalStore.loadAnnotations(context,book.uri).flatMap { listOf(it.excerpt,it.note) }
     ).filter { it.isNotBlank() }.joinToString("\n")
     val content=listOf(documentContent,savedReadingContent).filter { it.isNotBlank() }.joinToString("\n")
     if(content.isBlank()) continue
     kotlinx.coroutines.currentCoroutineContext().ensureActive()
     if (terms.all { content.contains(it,true) }) {
      val first=terms.map { content.indexOf(it,ignoreCase=true) }.filter { it>=0 }.minOrNull() ?: 0
      val start=(first-80).coerceAtLeast(0)
      results += GlobalHit(book.uri,"阅读",book.title,content.substring(start,(start+240).coerceAtMost(content.length)).replace(Regex("\\s+")," "),"readest_library")
     }
    }
    results
   }
   readerContentHits=found
   readerIndexing=false
  }
 }
 val hits=remember(all,terms,category,readerContentHits){ if(terms.isEmpty()) emptyList() else (all+readerContentHits).filter { hit ->
  (hit.type!="阅读" || readerContentHits.none { it.id==hit.id } || hit in readerContentHits) &&
  (category=="全部" || hit.type==category ||
   (category=="阅读" && hit.type=="功能" && hit.title.contains("阅读",true)) ||
   (category=="其他" && hit.type=="功能" && !hit.title.contains("阅读",true))) &&
   terms.all { term -> hit.title.contains(term,true)||hit.body.contains(term,true) }
 }.sortedWith(compareByDescending<GlobalHit> { hit ->
  when {
   terms.any { hit.title.equals(it,true) } -> 1000
   terms.all { hit.title.contains(it,true) } -> 500
   terms.count { hit.title.contains(it,true) } > 0 -> 300 + terms.count { hit.title.contains(it,true) } * 10
   else -> terms.count { hit.body.contains(it,true) }
  }
 }.thenBy { it.title.length }) }
 fun save(q:String){ val clean=q.trim();if(clean.isBlank())return;history=(listOf(clean)+history.filter { it!=clean }).take(12);prefs.edit().putString("history",history.joinToString("\n")).apply() }
 Column(Modifier.fillMaxSize().background(AppColors.MyBg).statusBarsPadding().padding(horizontal=16.dp)){
  Row(Modifier.fillMaxWidth().height(52.dp),verticalAlignment=Alignment.CenterVertically){
   Text("‹",Modifier.clickable { onBack() }.padding(end=16.dp),color=AppColors.MyText,fontSize=28.sp)
   Text("搜索",Modifier.weight(1f),color=AppColors.MyText,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
  }
  OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={save(query);keyboardController?.hide()}),placeholder={Text("搜索文案、文章和功能")},trailingIcon={if(query.isNotEmpty()) Text("清除",Modifier.clickable { query="" },color=AppColors.MyDim,fontSize=13.sp)},shape=RoundedCornerShape(12.dp),colors=OutlinedTextFieldDefaults.colors(focusedTextColor=AppColors.MyText,unfocusedTextColor=AppColors.MyText))
  Spacer(Modifier.height(12.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf("全部","文案","文章","阅读","其他").forEach { tab ->
    Text(tab,Modifier.background(if(category==tab) AppColors.MyText.copy(alpha=.12f) else AppColors.MyCard,RoundedCornerShape(8.dp)).clickable { category=tab }.padding(horizontal=10.dp,vertical=7.dp),color=if(category==tab) AppColors.MyText else AppColors.MyDim,fontSize=13.sp)
   }
  }
  Spacer(Modifier.height(12.dp))
  if(terms.isEmpty()){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("搜索历史",Modifier.weight(1f),color=AppColors.MyText,fontSize=14.sp,fontWeight=FontWeight.Medium)
    if(history.isNotEmpty()) Text("清空",Modifier.clickable { history=emptyList();prefs.edit().remove("history").apply() },color=AppColors.MyDim,fontSize=13.sp)
   }
   history.forEach { h -> Text(h,Modifier.fillMaxWidth().clickable { query=h }.padding(vertical=10.dp),color=AppColors.MyDim,fontSize=14.sp) }
  }else if(hits.isEmpty()){
   Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(if(readerIndexing) "正在检索书籍正文…" else "没有找到相关内容",color=AppColors.MyDim,fontSize=14.sp)}
  }else{
   Text("共找到 ${hits.size} 条" + if(readerIndexing) " · 正在检索书籍正文" else "",Modifier.fillMaxWidth().padding(bottom=8.dp),color=AppColors.MyDim,fontSize=12.sp)
   LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)){
    items(hits,key={it.type+":"+it.id}){hit ->
     val match=terms.map { hit.body.indexOf(it,ignoreCase=true) }.filter { it>=0 }.minOrNull()?:0
     val start=(match-35).coerceAtLeast(0)
     val snippet=hit.body.substring(start,(start+120).coerceAtMost(hit.body.length)).replace(Regex("\\s+")," ").trim()
     Column(Modifier.fillMaxWidth().background(AppColors.MyCard,RoundedCornerShape(12.dp)).clickable {
      save(query)
      if(hit.type=="文案") context.getSharedPreferences("quote_card_interactions",Context.MODE_PRIVATE).edit().putString("open_quote_id",hit.id).apply()
      if(hit.type=="文章") { context.getSharedPreferences("xiumi_editor",Context.MODE_PRIVATE).edit().putString("open_article_id",hit.id).apply(); onNavigate(hit.route) }
      else if(hit.type=="阅读") { context.getSharedPreferences("readest_library",Context.MODE_PRIVATE).edit().putString("open_book_uri",hit.id).apply(); onNavigate(hit.route) }
      else if(hit.id.startsWith("official:")) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(hit.id.removePrefix("official:")))) }
      else onNavigate(hit.route)
     }.padding(14.dp)){
      Text(hit.type,color=AppColors.MyDim,fontSize=12.sp)
      Text(highlightMatches(hit.title,terms),color=AppColors.MyText,fontSize=15.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
      if(snippet.isNotBlank())Text(highlightMatches(snippet,terms),Modifier.padding(top=5.dp),color=AppColors.MyDim,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
     }
    }
   }
  }
 }
 selectedArticle?.let { article ->
  AlertDialog(
   onDismissRequest={selectedArticle=null},
   title={Text(article.title,color=AppColors.MyText)},
   text={
    Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){
     Text(article.body.ifBlank { "暂无正文内容" },color=AppColors.MyText,fontSize=14.sp,lineHeight=22.sp)
    }
   },
   confirmButton={TextButton(onClick={selectedArticle=null}){Text("关闭")}},
   containerColor=AppColors.MyCard
  )
 }
}
