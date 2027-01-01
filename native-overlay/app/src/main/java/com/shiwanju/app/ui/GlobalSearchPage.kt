package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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

private data class GlobalHit(val id:String,val type:String,val title:String,val body:String,val route:String,val targetUri:String?=null,val targetPosition:Int?=null,val targetPage:Int?=null,val targetLine:Int?=null)

private val globalSearchCategories = listOf("全部", "内容", "功能", "记录", "素材", "账号", "设置")

private fun globalSearchCategory(hit: GlobalHit): String = when {
 // Saved work and drawing records are historical records, not reusable content.
 hit.id.startsWith("record:") || hit.type == "作图" -> "记录"
 hit.id.startsWith("more:") || hit.route.startsWith("my:more") || hit.type == "更多" -> "素材"
 hit.id.startsWith("account:") || hit.id == "official_account" || hit.route.startsWith("my:accounts") || hit.type == "账号" -> "账号"
 // Backup and settings are both account-management/configuration destinations.
 hit.route.startsWith("my:settings") || hit.route == "my:backup" -> "设置"
 // Current canvas text/OCR and saved layouts/styles are searchable content.
 hit.id.startsWith("canvas:") || hit.id.startsWith("style:") || hit.id.startsWith("layout:") ||
  hit.type in setOf("文案", "文章", "阅读", "版式", "拾万句") -> "内容"
 else -> "功能"
}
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
 GlobalHit("more","功能","更多","Emoji 动图 往期 配图 素材管理","my:more"),
 GlobalHit("more_emoji","功能","Emoji","表情 emoji 表情包","my:more:emoji"),
 GlobalHit("more_history","功能","往期","往期推荐 历史内容","my:more:history"),
 GlobalHit("more_gif","功能","动图","GIF 动图素材","my:more:gif"),
 GlobalHit("more_image","功能","配图","图片素材 配图资源","my:more:image"),
 GlobalHit("backup","功能","备份","数据备份 导出 导入 恢复","my:backup"),
 GlobalHit("settings","功能","设置","主题色 外观模式 图标风格 深色模式 亮色模式","my:settings"),
 GlobalHit("setting_theme","功能","主题色","主题颜色 配色 主色 调色板","my:settings:theme"),
 GlobalHit("setting_appearance","功能","外观模式","跟随系统 亮色 暗色 浅色 深色 light dark system","my:settings:appearance"),
 GlobalHit("setting_icons","功能","图标风格","桌面图标 应用图标 图标样式","my:settings:icons"),
 GlobalHit("setting_theme_original","功能","原版绿","主题色 绿色","my:settings:theme"),
 GlobalHit("setting_theme_coral","功能","珊瑚红","主题色 红色","my:settings:theme"),
 GlobalHit("setting_theme_ocean","功能","海洋蓝","主题色 蓝色","my:settings:theme"),
 GlobalHit("setting_theme_purple","功能","电光紫","主题色 紫色","my:settings:theme"),
 GlobalHit("setting_theme_orange","功能","活力橙","主题色 橙色","my:settings:theme"),
 GlobalHit("setting_theme_jade","功能","翡翠绿","主题色 绿色","my:settings:theme"),
 GlobalHit("setting_theme_aqua","功能","湖水青","主题色 青色","my:settings:theme"),
 GlobalHit("setting_theme_rose","功能","玫瑰粉","主题色 粉色","my:settings:theme"),
 GlobalHit("setting_theme_lemon","功能","柠檬黄","主题色 黄色","my:settings:theme"),
 GlobalHit("setting_theme_indigo","功能","靛蓝","主题色 蓝色","my:settings:theme"),
 GlobalHit("setting_mode_system","功能","跟随系统","外观模式 自动 system","my:settings:appearance"),
 GlobalHit("setting_mode_light","功能","亮色模式","外观模式 浅色 light","my:settings:appearance"),
 GlobalHit("setting_mode_dark","功能","暗色模式","外观模式 深色 dark","my:settings:appearance"),
 GlobalHit("setting_icon_original","功能","原版图标","图标风格 original","my:settings:icons"),
 GlobalHit("setting_icon_cowboy","功能","牛仔图标","图标风格 cowboy","my:settings:icons"),
 GlobalHit("setting_icon_code","功能","代码图标","图标风格 code","my:settings:icons"),
 GlobalHit("setting_icon_line","功能","简笔画图标","图标风格 line","my:settings:icons"),
 GlobalHit("setting_icon_plush","功能","毛绒图标","图标风格 plush","my:settings:icons"),
 GlobalHit("setting_icon_sky","功能","天空图标","图标风格 sky","my:settings:icons"),
 GlobalHit("setting_icon_space","功能","深空图标","图标风格 space","my:settings:icons"),
 GlobalHit("setting_icon_graffiti","功能","涂鸦图标","图标风格 graffiti","my:settings:icons"),
 GlobalHit("setting_icon_playful","功能","童趣图标","图标风格 playful","my:settings:icons"),
 GlobalHit("setting_icon_8bit","功能","8-Bit图标","图标风格 8bit 像素","my:settings:icons"),
 GlobalHit("setting_icon_sketch","功能","手稿图标","图标风格 sketch","my:settings:icons"),
 GlobalHit("setting_icon_classic","功能","深蓝图标","图标风格 classic","my:settings:icons"),
 GlobalHit("image_crop","功能","裁剪","图片编辑 图片工具 裁切 尺寸 比例 构图 自由裁剪","xingtu_image_editor:crop"),
 GlobalHit("image_rotate","功能","旋转与翻转","图片编辑 裁剪 向左 向右90度 水平翻转 垂直翻转 镜像","xingtu_image_editor:crop"),
 GlobalHit("image_color","功能","调色","图片编辑 图片工具 配色 色彩 颜色 色调 调整","xingtu_image_editor:color"),
 GlobalHit("image_light","功能","亮度与曝光","图片编辑 调色 明暗 光线 亮度 曝光 高光 阴影","xingtu_image_editor:color"),
 GlobalHit("image_contrast","功能","对比度","图片编辑 调色 反差","xingtu_image_editor:color"),
 GlobalHit("image_saturation","功能","饱和度","图片编辑 调色 鲜艳 色彩","xingtu_image_editor:color"),
 GlobalHit("image_temperature","功能","色温","图片编辑 调色 冷暖 配色","xingtu_image_editor:color"),
 GlobalHit("image_sharpen","功能","锐化","图片编辑 调色 清晰度 细节","xingtu_image_editor:color"),
 GlobalHit("image_decor","功能","装饰","图片编辑 图片工具 装饰素材","xingtu_image_editor:decoration"),
 GlobalHit("image_text","功能","添加文字","图片编辑 装饰 文本 字体 字样","xingtu_image_editor:decoration"),
 GlobalHit("image_sticker","功能","贴纸","图片编辑 装饰 素材 表情","xingtu_image_editor:decoration"),
 GlobalHit("image_local","功能","局部调色","图片编辑 调色 局部点 局部调整","xingtu_image_editor:color"),
 GlobalHit("image_hsl","功能","色相与色彩","图片编辑 调色 色相 HSL 配色","xingtu_image_editor:color"),
 GlobalHit("image_curves","功能","曲线","图片编辑 调色 曲线 明暗","xingtu_image_editor:color"),
 GlobalHit("image_fade","功能","褪色","图片编辑 调色 复古","xingtu_image_editor:color"),
 GlobalHit("image_skin","功能","肤色调整","图片编辑 调色 白皙 肤色","xingtu_image_editor:color"),
 GlobalHit("image_grain","功能","颗粒","图片编辑 调色 质感 噪点","xingtu_image_editor:color"),
 GlobalHit("image_vignette","功能","暗角","图片编辑 调色 边缘","xingtu_image_editor:color"),
 GlobalHit("image_ambient","功能","光感","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_blacks","功能","暗部","图片编辑 调色 阴影 黑色","xingtu_image_editor:color"),
 GlobalHit("image_ambiance","功能","氛围","图片编辑 调色 氛围感","xingtu_image_editor:color"),
 GlobalHit("image_fill","功能","智能补光","图片编辑 调色 补光 提亮","xingtu_image_editor:color"),
 GlobalHit("image_vibrance","功能","自然饱和度","图片编辑 调色 色彩 鲜艳","xingtu_image_editor:color"),
 GlobalHit("image_tint","功能","色调","图片编辑 调色 配色 偏色","xingtu_image_editor:color"),
 GlobalHit("image_dehaze","功能","去灰","图片编辑 调色 去雾 灰度","xingtu_image_editor:color"),
 GlobalHit("image_split","功能","色调分离","图片编辑 调色 高光 暗部 配色","xingtu_image_editor:color"),
 GlobalHit("image_clarity","功能","清晰度","图片编辑 调色 细节","xingtu_image_editor:color"),
 GlobalHit("image_denoise","功能","降噪","图片编辑 调色 去噪","xingtu_image_editor:color"),
 GlobalHit("image_fringe","功能","色散","图片编辑 调色 色彩","xingtu_image_editor:color"),
 GlobalHit("image_natural_light","功能","自然光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_low_light","功能","弱光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_backlight","功能","逆光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_even_light","功能","校正光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_mood_light","功能","氛围光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_bloom","功能","柔光","图片编辑 调色 光线","xingtu_image_editor:color"),
 GlobalHit("image_luminance","功能","明度","图片编辑 调色 色彩","xingtu_image_editor:color"),
 GlobalHit("image_layers","功能","图层管理","图片编辑 装饰 图层","xingtu_image_editor:decoration"),
 GlobalHit("image_shapes","功能","形状","图片编辑 装饰 图形","xingtu_image_editor:decoration"),
 GlobalHit("image_doodle","功能","涂鸦","图片编辑 装饰 画笔 手绘","xingtu_image_editor:decoration"),
 GlobalHit("image_marker","功能","标记","图片编辑 装饰 标注","xingtu_image_editor:decoration"),
 GlobalHit("image_mosaic","功能","马赛克","图片编辑 装饰 模糊 遮挡","xingtu_image_editor:decoration"),
 GlobalHit("image_border","功能","边框","图片编辑 装饰 相框","xingtu_image_editor:decoration"),
 GlobalHit("image_background","功能","背景","图片编辑 装饰 底色","xingtu_image_editor:decoration"),
 GlobalHit("image_style","功能","样式","图片编辑 装饰 装饰 风格","xingtu_image_editor:decoration")
)
private data class PinyinSearchText(val compact:String,val initials:String)
private val pinyinSearchCache = object : android.util.LruCache<String,PinyinSearchText>(2048) {
 override fun sizeOf(key:String,value:PinyinSearchText):Int =
  ((key.length + value.compact.length + value.initials.length) * 2 / 1024).coerceAtLeast(1)
}
private fun pinyinMatches(value:String, term:String):Boolean {
 if(android.os.Build.VERSION.SDK_INT<24 || term.length<2 || term.any { it.code>127 }) return false
 val needle=term.lowercase().filter { it.isLetterOrDigit() }
 if(needle.isBlank()) return false
 // Skip ICU work for English-only text; literal matching already handles it.
 if(value.none { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }) return false
 val source=value.take(6000)
 val cached=pinyinSearchCache.get(source) ?: runCatching {
  val latin=android.icu.text.Transliterator.getInstance("Han-Latin; Latin-ASCII").transliterate(source).lowercase()
  PinyinSearchText(latin.filter { it.isLetterOrDigit() },latin.split(Regex("[^a-z0-9]+")).mapNotNull { it.firstOrNull() }.joinToString(""))
 }.getOrNull()?.also { pinyinSearchCache.put(source,it) } ?: return false
 return cached.compact.contains(needle) || cached.initials.contains(needle)
}

private fun searchRelevanceScore(hit: GlobalHit, terms: List<String>): Int {
 if (terms.isEmpty()) return 0
 val title = hit.title
 val body = hit.body
 val phrase = terms.joinToString(" ")
 // A complete title match must rank above a result whose body merely contains
 // many aliases. Calculate each literal/pinyin match once per term.
 val exact = title.equals(phrase, true)
 val prefix = title.startsWith(phrase, true)
 val phraseMatch = title.contains(phrase, true)
 val titleLiteral = terms.count { title.contains(it, true) }
 val titlePinyin = terms.count { !title.contains(it, true) && pinyinMatches(title, it) }
 val bodyLiteral = terms.count { body.contains(it, true) }
 val bodyPinyin = terms.count { !body.contains(it, true) && pinyinMatches(body, it) }
 val allTitle = titleLiteral + titlePinyin == terms.size
 return (if (exact) 10000 else 0) +
  (if (prefix) 3000 else 0) + (if (phraseMatch) 1000 else 0) +
  (if (allTitle) 650 else 0) + titleLiteral * 110 + titlePinyin * 70 +
  bodyLiteral * 24 + bodyPinyin * 12
}

private fun buildSearchSnippet(body: String, terms: List<String>, maxLength: Int = 120): String {
 val clean = body.replace(Regex("\\s+"), " ").trim()
 if (clean.isBlank() || terms.isEmpty()) return ""
 val positions = terms.map { term -> if (term.isBlank()) -1 else clean.indexOf(term, ignoreCase = true) }.filter { it >= 0 }.distinct()
 if (positions.isEmpty()) return ""
 var bestStart = positions.first()
 var bestScore = Int.MIN_VALUE
 positions.forEach { position ->
  val start = (position - 38).coerceAtLeast(0)
  val window = clean.substring(start, (start + maxLength).coerceAtMost(clean.length))
  val matched = terms.count { window.contains(it, true) }
  val score = matched * 100 - start / 100
  if (score > bestScore) { bestScore = score; bestStart = start }
 }
 return clean.substring(bestStart, (bestStart + maxLength).coerceAtMost(clean.length)).trim()
}

private fun highlightMatches(value:String, terms:List<String>):AnnotatedString = buildAnnotatedString {
 val ranges=mutableListOf<IntRange>()
 terms.filter { it.isNotBlank() }.forEach { term ->
  var from=0
  while(from<value.length){
   val start=value.indexOf(term,from,ignoreCase=true)
   if(start<0) break
   val end=(start+term.length).coerceAtMost(value.length)
   ranges += start until end
   from=end
  }
 }
 var cursor=0
 ranges.sortedBy { it.first }.forEach { range ->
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


private fun Modifier.animatedSearchBorder(
 provideProgress: () -> Float,
 focusedColor: androidx.compose.ui.graphics.Color,
 unfocusedColor: androidx.compose.ui.graphics.Color
): Modifier = drawWithCache {
 val width = size.width
 val height = size.height
 val outline = CircleShape.createOutline(size, layoutDirection, this) as Outline.Rounded
 val radius = outline.roundRect.topLeftCornerRadius.x
 val diameter = radius * 2f
 val clockwise = Path().apply {
  moveTo(width / 2f, 0f)
  lineTo(width - radius, 0f)
  arcTo(Rect(width - diameter, 0f, width, diameter), -90f, 90f, false)
  lineTo(width, height - radius)
  arcTo(Rect(width - diameter, height - diameter, width, height), 0f, 90f, false)
  lineTo(width / 2f, height)
 }
 val counterClockwise = Path().apply {
  moveTo(width / 2f, 0f)
  lineTo(radius, 0f)
  arcTo(Rect(0f, 0f, diameter, diameter), -90f, -90f, false)
  lineTo(0f, height - radius)
  arcTo(Rect(0f, height - diameter, diameter, height), 180f, -90f, false)
  lineTo(width / 2f, height)
 }
 val clockwiseMeasure = PathMeasure().apply { setPath(clockwise, false) }
 val counterClockwiseMeasure = PathMeasure().apply { setPath(counterClockwise, false) }
 fun DrawScope.drawProgress(progress: Float, measure: PathMeasure) {
  val segment = Path()
  measure.getSegment(0f, measure.length * EaseOut.transform(progress.coerceIn(0f, 1f)), segment)
  drawPath(segment, focusedColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
 }
 onDrawBehind {
  drawOutline(outline, unfocusedColor, style = Stroke(2.dp.toPx()))
  drawProgress(provideProgress(), clockwiseMeasure)
  drawProgress(provideProgress(), counterClockwiseMeasure)
 }
}


private const val MAX_BACKUP_SEARCH_BYTES = 8L * 1024L * 1024L
private fun collectBackupSearchText(value: Any?, output: MutableList<String>, budget: IntArray, depth: Int = 0) {
 if (depth > 12 || budget[0] <= 0) return
 when (value) {
  is org.json.JSONObject -> {
   val keys = value.keys()
   while (keys.hasNext() && budget[0] > 0) {
    val key = keys.next()
    val lower = key.lowercase()
    if (listOf("uri", "path", "image", "asset", "binary", "base64", "password", "token", "secret", "avatar").any { lower.contains(it) }) continue
    collectBackupSearchText(value.opt(key), output, budget, depth + 1)
   }
  }
  is org.json.JSONArray -> for (i in 0 until value.length()) { if (budget[0] <= 0) break; collectBackupSearchText(value.opt(i), output, budget, depth + 1) }
  is String -> {
   val clean = value.replace(Regex("\\s+"), " ").trim()
   if (clean.length >= 2) { val part = clean.take(minOf(clean.length, budget[0])); if (part.isNotBlank()) output += part; budget[0] -= part.length }
  }
 }
}
private fun backupFieldTitle(item: org.json.JSONObject, fallback: String): String {
 val keys = listOf("title", "name", "filename", "fileName", "nickname", "category", "label", "text")
 for (key in keys) {
  val value = item.optString(key).replace(Regex("\\s+"), " ").trim()
  if (value.length >= 2 && value != "null") return value.take(72)
 }
 return fallback
}
private fun loadBackupSearchHits(context: Context): List<GlobalHit> = runCatching {
 val prefs = context.getSharedPreferences("backup_ui", Context.MODE_PRIVATE)
 val rawUri = prefs.getString("last_uri", null)?.takeIf { it.isNotBlank() } ?: return emptyList()
 val uri = Uri.parse(rawUri)
 val size = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { cursor ->
  if (cursor.moveToFirst()) cursor.getLong(0) else -1L
 } ?: -1L
 if (size > MAX_BACKUP_SEARCH_BYTES) return emptyList()
 val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
  val out = java.io.ByteArrayOutputStream()
  val buffer = ByteArray(8192)
  var total = 0L
  while (true) {
   val count = input.read(buffer)
   if (count < 0) break
   total += count
   if (total > MAX_BACKUP_SEARCH_BYTES) return emptyList()
   out.write(buffer, 0, count)
  }
  out.toByteArray()
 } ?: return emptyList()
 val root = org.json.JSONObject(String(bytes, Charsets.UTF_8))
 val records = mutableListOf<GlobalHit>()
 fun visit(value: Any?, path: String, depth: Int) {
  if (depth > 10 || records.size >= 400) return
  when (value) {
   is org.json.JSONObject -> {
    val keys = value.keys()
    while (keys.hasNext() && records.size < 400) {
     val key = keys.next()
     val child = value.opt(key)
     if (child is org.json.JSONArray) {
      val label = key.replace(Regex("([a-z])([A-Z])"), "$1 $2")
       .replace('_', ' ').replace('-', ' ').trim().ifBlank { "备份内容" }
      for (index in 0 until child.length()) {
       val item = child.opt(index)
       if (item is org.json.JSONObject) {
        val itemPath = "\${path}/\${key}/\${index}"
        val fragments = mutableListOf<String>()
        collectBackupSearchText(item, fragments, intArrayOf(2400))
        val body = fragments.distinct().joinToString(" · ").take(2400)
        if (body.isNotBlank()) {
         records += GlobalHit("backup:\$itemPath", "其他", backupFieldTitle(item, "\$label \${index + 1}"),
          "\$label · \$body", "my:backup", rawUri)
        }
        visit(item, itemPath, depth + 1)
       } else if (item is org.json.JSONArray) {
        visit(item, "\${path}/\${key}/\${index}", depth + 1)
       }
      }
     } else if (child is org.json.JSONObject) {
      visit(child, "\${path}/\${key}", depth + 1)
     }
    }
   }
  }
 }
 visit(root, "root", 0)
 if (records.isEmpty()) {
  val fragments = mutableListOf<String>()
  collectBackupSearchText(root, fragments, intArrayOf(120000))
  val body = fragments.distinct().joinToString(" · ").take(120000)
  if (body.isNotBlank()) records += GlobalHit("backup:summary", "其他", "最近备份内容", body, "my:backup", rawUri)
 }
 records.distinctBy { it.id }
}.getOrDefault(emptyList())
@Composable
fun GlobalSearchPage(vm:AppViewModel,onBack:()->Unit,onNavigate:(String)->Unit){
 val context=LocalContext.current
 val keyboardController=LocalSoftwareKeyboardController.current
 val focusManager=LocalFocusManager.current
 val density=LocalDensity.current
 val imeVisible=WindowInsets.ime.getBottom(density)>0
 BackHandler(enabled=searchFocused) {
  if(imeVisible) {
   keyboardController?.hide()
  } else {
   focusManager.clearFocus(force=true)
   searchFocused=false
  }
 }
 val hapticFeedback=LocalHapticFeedback.current
 var searchFocused by remember { mutableStateOf(false) }
 val searchBorderProgress by animateFloatAsState(
  targetValue=if(searchFocused) 1f else 0f,
  animationSpec=tween(durationMillis=2000),
  label="globalSearchBorder"
 )
 val prefs=remember { context.getSharedPreferences("global_search_history",Context.MODE_PRIVATE) }
 var query by rememberSaveable { mutableStateOf("") }
 var category by rememberSaveable { mutableStateOf("全部") }
 val resultsListState=rememberLazyListState()
 var displayedSearchKey by remember { mutableStateOf<Pair<String,String>?>(null) }
 var selectedArticle by remember { mutableStateOf<GlobalHit?>(null) }
 var history by remember { mutableStateOf(prefs.getString("history","").orEmpty().split("\n").map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(12)) }
 var backupSearchHits by remember { mutableStateOf<List<GlobalHit>>(emptyList()) }
 var sourceRevision by remember { mutableIntStateOf(0) }
 var canvasOcrText by remember { mutableStateOf("") }
 LaunchedEffect(query,sourceRevision) {
  canvasOcrText = ""
  if(query.isNotBlank()) {
   delay(350)
   canvasOcrText = withContext(Dispatchers.IO) {
    val raw = context.getSharedPreferences("xingtu_v4_canvas_prefs",Context.MODE_PRIVATE)
     .getString("document_state","").orEmpty()
    val html = runCatching { org.json.JSONObject(raw).optString("html").take(200000) }.getOrDefault("")
    if(html.contains("<img",true)) GlobalSearchOcr.readCanvasSearchContent(context,html) else ""
   }
  }
 }
 DisposableEffect(context) {
  val preferenceNames = listOf(
   "quote_card_interactions", "readest_library", "xingtu_v4_canvas_prefs",
   "conversion_search_history", "official_account", "backup_ui", "record_library_v1"
  )
  val observed = preferenceNames.map { context.getSharedPreferences(it,Context.MODE_PRIVATE) }
  val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
   sourceRevision++
  }
  observed.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
  onDispose { observed.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) } }
 }
 LaunchedEffect(sourceRevision) {
  backupSearchHits = withContext(Dispatchers.IO) { loadBackupSearchHits(context) }
 }
 val all=remember(vm.data.files.text,vm.data.articles,vm.data.articleRevisions,vm.data.styles,vm.data.layout,vm.data.accounts,vm.data.emoji,vm.data.history,vm.data.files.gif,vm.data.files.image,backupSearchHits,sourceRevision,canvasOcrText){
  val favoriteQuoteIds=context.getSharedPreferences("quote_card_interactions",Context.MODE_PRIVATE).getStringSet("favorite_ids",emptySet())?.toSet().orEmpty()
  val quotes=vm.data.files.text.flatMap { module ->
   val tags=listOf(module.category,module.name).filter { it.isNotBlank() }.distinct()
   val tag=tags.firstOrNull() ?: "未分类"
   quoteEntries(module.content).mapIndexed { index,raw ->
    val q=parseQuoteCard(module.id+":"+index,tag,raw,index.toLong())
    GlobalHit(q.id,"文案",q.text,
     listOf(q.author,q.source,tags.joinToString(" "),if(q.id in favoriteQuoteIds) "已收藏 收藏" else "")
      .filter { it.isNotBlank() }.joinToString(" · "),"quote_cards")
   }
  }
  val articles=vm.data.articles.map { a ->
   val body=android.text.Html.fromHtml(a.html,android.text.Html.FROM_HTML_MODE_LEGACY).toString()
   val revisions=vm.data.articleRevisions.filter { it.articleId==a.id }.joinToString(" · ") { revision ->
    android.text.Html.fromHtml(revision.html,android.text.Html.FROM_HTML_MODE_LEGACY).toString()
   }
   GlobalHit(a.id,"文章",a.title,
    listOf(a.subtitle,a.summary,a.author,a.category,a.tags.joinToString(" "),a.status,body,revisions,
     if(a.isFavorite) "已收藏 收藏" else "").filter { it.isNotBlank() }.joinToString(" · "),"xiumi_article_layout")
  }
  val savedStyles=vm.data.styles.map { style ->
   val body=android.text.Html.fromHtml(style.html,android.text.Html.FROM_HTML_MODE_LEGACY).toString()
   GlobalHit("style:"+style.id,"文案",style.name,
    listOf("自定义版式 已保存",style.category,style.tags.joinToString(" "),style.type,body,style.updatedAt)
     .filter { it.isNotBlank() }.joinToString(" · "),"layout")
  }
  val savedLayouts=vm.data.layout.map { layout ->
   GlobalHit("layout:"+layout.id,"版式",layout.name,
    listOf("版式 自定义版式",layout.content).filter { it.isNotBlank() }.joinToString(" · "),"layout")
  }
  val accountEntries=vm.data.accounts.map { account ->
   GlobalHit("account:"+account.id,"账号",account.name,
    listOf("公众号账号",account.author).filter { it.isNotBlank() }.joinToString(" · "),"my:accounts:"+account.id)
  }
  val emojiEntries=vm.data.emoji.map { item ->
   GlobalHit("more:emoji:"+item.id,"更多",item.name.ifBlank { "Emoji" },
    listOf("Emoji 表情",item.content).filter { it.isNotBlank() }.joinToString(" · "),"my:more:emoji:${item.id}")
  }
  val gifEntries=vm.data.files.gif.map { item ->
   GlobalHit("more:gif:"+item.id,"更多",item.name.ifBlank { "动图" },
    listOf("动图 GIF",item.content).filter { it.isNotBlank() }.joinToString(" · "),"my:more:gif:${item.id}")
  }
  val imageModuleEntries=vm.data.files.image.map { item ->
   GlobalHit("more:image:"+item.id,"更多",item.name.ifBlank { "配图" },
    listOf("配图 图片素材",item.content).filter { it.isNotBlank() }.joinToString(" · "),"my:more:image:${item.id}")
  }
  val historyEntries=vm.data.history.map { item ->
   GlobalHit("more:history:"+item.id,"更多",item.name.ifBlank { item.title.ifBlank { "往期" } },
    listOf("往期 历史内容",item.title,item.titles,item.links,item.images,item.link,item.image,item.content)
     .filter { it.isNotBlank() }.joinToString(" · "),"my:more:history:${item.id}")
  }
  val articleRecords=RecordLibraryStore.load(context,"article").map { entry ->
   GlobalHit("record:article:"+entry.id,"文章",entry.title,
    listOf(entry.subtitle,entry.preview,entry.payload,entry.group,"文章记录 历史记录").filter { it.isNotBlank() }.joinToString(" · "),"article_record_home")
  }
  val textRecords=RecordLibraryStore.load(context,"text").map { entry ->
   GlobalHit("record:text:"+entry.id,"文案",entry.title,
    listOf(entry.subtitle,entry.preview,entry.payload,entry.group,"文案记录 历史记录").filter { it.isNotBlank() }.joinToString(" · "),"copy_record_home")
  }
  val drawingRecords=RecordLibraryStore.load(context,"image").map { entry ->
   GlobalHit("record:image:"+entry.id,"作图",entry.title,
    listOf(entry.subtitle,entry.preview,entry.payload,entry.group,"作图记录 历史记录").filter { it.isNotBlank() }.joinToString(" · "),"image_record_home")
  }
  val readerBooks=ReadestLocalStore.loadBooks(context).map { book ->
   val fileName=runCatching { android.net.Uri.parse(book.uri).lastPathSegment.orEmpty() }.getOrDefault("")
   GlobalHit(
    book.uri,"阅读",book.title,
    listOf(book.author,book.format,fileName).filter { it.isNotBlank() }.distinct().joinToString(" · "),
    "readest_library"
   )
  }
  val canvasSearchHits = runCatching {
   val rawState = context.getSharedPreferences("xingtu_v4_canvas_prefs",Context.MODE_PRIVATE).getString("document_state","").orEmpty()
   if (rawState.isBlank()) emptyList() else {
    val state = org.json.JSONObject(rawState)
    val html = state.optString("html").take(200000)
    val plain = android.text.Html.fromHtml(html,android.text.Html.FROM_HTML_MODE_LEGACY).toString()
     .replace(Regex("\\s+")," ").trim()
    val imageNames = Regex("""<img\b[^>]*>""",RegexOption.IGNORE_CASE)
     .findAll(html).mapNotNull { match ->
      val tag = match.value
      val alt = Regex("""\balt=["']([^"']*)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.getOrNull(1).orEmpty().trim()
      val src = Regex("""\bsrc=["']([^"']+)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.getOrNull(1).orEmpty().substringAfterLast('/').substringBefore('?')
      listOf(alt,src).filter { it.isNotBlank() }.joinToString(" ")
     }.toList().distinct()
    val searchable = listOf(plain,imageNames.joinToString(" "),state.optString("canvasWidth"),state.optString("canvasHeight"),canvasOcrText)
     .filter { it.isNotBlank() }.joinToString(" · ").take(16000)
    if (searchable.isBlank() && !html.contains("<img",ignoreCase=true)) emptyList()
    else listOf(GlobalHit("canvas:current","其他","当前图片画布",
     listOf("图片编辑 画布 自动保存",searchable).filter { it.isNotBlank() }.joinToString(" · "),
     "xingtu_article_editor_v4"))
   }
  }.getOrDefault(emptyList())
  val conversionHistory = runCatching {
   val saved = org.json.JSONArray(context.getSharedPreferences("conversion_search_history",Context.MODE_PRIVATE).getString("items","[]") ?: "[]")
   (0 until saved.length()).mapNotNull { index ->
    val item = saved.optJSONObject(index) ?: return@mapNotNull null
    val uri = item.optString("uri").takeIf { it.isNotBlank() } ?: return@mapNotNull null
    val name = item.optString("name").ifBlank { "已保存的转换文件" }
    GlobalHit("conversion:" + item.optString("id",index.toString()),"其他",name,
     listOf("文件转换",item.optString("task"),item.optString("input"),item.optString("folder"),"已保存").filter { it.isNotBlank() }.joinToString(" · "),
     "conversion",uri)
   }
  }.getOrDefault(emptyList())
  val officialFavorite=context.getSharedPreferences("official_account",Context.MODE_PRIVATE).getBoolean("favorite",false)
  val officialArticles=loadOfficialArticlesForHome(context).map { article ->
   GlobalHit("official:"+article.url,"拾万句",article.title,
    listOf(article.summary,article.content,article.publishedAt,article.url,"拾万句 文章标题").filter { it.isNotBlank() }.joinToString(" · "),
    "official")
  }
  val officialAccountHit=if(officialFavorite) listOf(GlobalHit("official_account","其他","拾万句公众号","公众号账号 已收藏 收藏","official")) else emptyList()
  globalTools+quotes+articles+savedStyles+savedLayouts+accountEntries+emojiEntries+gifEntries+imageModuleEntries+historyEntries+articleRecords+textRecords+drawingRecords+readerBooks+canvasSearchHits+conversionHistory+officialArticles+officialAccountHit+backupSearchHits
 }
 var indexedHits by remember { mutableStateOf<List<GlobalHit>>(emptyList()) }
 var baseIndexing by remember { mutableStateOf(true) }
 LaunchedEffect(all) {
  baseIndexing=true
  val records=withContext(Dispatchers.IO) {
   val sources = listOf("tools", "quotes", "articles", "books", "canvas", "conversion", "drawings", "official", "backup", "layouts", "accounts", "more")
   all.groupBy { hit ->
    when(hit.type) {
     "功能" -> "tools"
     "文案" -> "quotes"
     "文章" -> "articles"
     "阅读" -> "books"
     "作图" -> "drawings"
     "版式" -> "layouts"
     "账号" -> "accounts"
     "更多" -> "more"
     else -> when(hit.route) {
      "xingtu_article_editor_v4" -> "canvas"
      "conversion" -> "conversion"
      "my:backup" -> "backup"
      else -> "official"
     }
    }
   }.let { grouped ->
    sources.forEach { source ->
     val items=grouped[source].orEmpty().map { hit ->
      GlobalSearchIndex.SearchRecord(hit.id,hit.type,hit.title,hit.body,hit.route,hit.targetUri,hit.targetPosition,hit.targetPage)
     }
     GlobalSearchIndex.replaceSource(context,source,items)
    }
   }
   GlobalSearchIndex.loadSearchRecords(context).map { record ->
    GlobalHit(record.id,record.type,record.title,record.body,record.route,record.targetUri,record.targetPosition,record.targetPage)
   }
  }
  indexedHits=records
  baseIndexing=false
 }
 val terms=remember(query){query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }}
  val normalizedTerms=remember(terms){terms.map { it.lowercase(java.util.Locale.ROOT) }}
 var readerContentHits by remember { mutableStateOf<List<GlobalHit>>(emptyList()) }
 var readerIndexing by remember { mutableStateOf(false) }
 LaunchedEffect(terms, category, sourceRevision) {
  readerContentHits=emptyList()
  if (terms.isEmpty() || (category!="全部" && category!="内容")) {
   readerIndexing=false
  } else {
   // Wait for a short pause in typing so a fast query edit does not trigger
   // repeated document scans. The loader reuses its on-device text cache.
   readerIndexing=true
   delay(300)
   val found=withContext(Dispatchers.IO) {
    val results=mutableListOf<GlobalHit>()
    for (book in ReadestLocalStore.loadBooks(context)) {
     kotlinx.coroutines.currentCoroutineContext().ensureActive()
     val documentUri=Uri.parse(book.uri)
     val documentContent=GlobalSearchIndex.readReaderText(context,documentUri,book.format) ?: run {
      val extracted=when {
       book.format.equals("PDF",true) -> GlobalSearchOcr.readPdfSearchContent(context,documentUri)
       book.format.equals("CBZ",true) -> GlobalSearchOcr.readCbzSearchContent(context,documentUri)
       else -> runCatching {
        ReadestDocumentLoader.open(context,documentUri,book.format).readingContent
       }.getOrNull()
      }
      if(!extracted.isNullOrBlank()) GlobalSearchIndex.saveReaderText(context,documentUri,book.format,extracted)
      extracted
     } ?: ""
     ReadestLocalStore.loadBookmarks(context,book.uri).forEachIndexed { index, bookmark ->
      results += GlobalHit(
       "bookmark:${book.uri}:${index}","阅读",book.title,
       listOf("书签",bookmark.title).filter { it.isNotBlank() }.joinToString(" · "),
       "readest_library",book.uri,bookmark.position
      )
     }
     ReadestLocalStore.loadAnnotations(context,book.uri).forEachIndexed { index, annotation ->
      results += GlobalHit(
       "annotation:${book.uri}:${index}","阅读",book.title,
       listOf("摘录",annotation.excerpt,annotation.note).filter { it.isNotBlank() }.joinToString(" · "),
       "readest_library",book.uri,annotation.position
      )
     }
     if(documentContent.isNotBlank()) {
      val pageMarker = Regex("\\u001ePAGE:(\\d+)\\u001e")
      val markers = pageMarker.findAll(documentContent).toList()
      if (markers.isNotEmpty()) {
       markers.forEachIndexed { pageIndex, marker ->
        val pageStart = marker.range.last + 1
        val pageEnd = markers.getOrNull(pageIndex + 1)?.range?.first ?: documentContent.length
        val pageText = documentContent.substring(pageStart, pageEnd).trim()
        if (pageText.isNotBlank() && terms.all { pageText.contains(it,true) }) {
         val snippet = buildSearchSnippet(pageText,terms,240).ifBlank {
          pageText.replace(Regex("\\s+")," ").take(240)
         }
         val pageNumber = marker.groupValues[1].toIntOrNull() ?: pageIndex
         results += GlobalHit("${book.uri}:page:$pageNumber","阅读",book.title,"第 ${pageNumber + 1} 页 · $snippet","readest_library",book.uri,targetPage=pageNumber)
        }
       }
      } else if (terms.all { documentContent.contains(it,true) }) {
       val first=documentContent.indexOf(terms.first(),ignoreCase=true).coerceAtLeast(0)
       val start=(first-80).coerceAtLeast(0)
       val targetLine=documentContent.substring(0,first).count { it == '\n' }
       results += GlobalHit(book.uri,"阅读",book.title,documentContent.substring(start,(start+240).coerceAtMost(documentContent.length)).replace(Regex("\\s+")," "),"readest_library",book.uri,targetLine=targetLine)
      }
     }
    }
    results
   }
   readerContentHits=found
   readerIndexing=false
  }
 }
 var hits by remember { mutableStateOf<List<GlobalHit>>(emptyList()) }
 LaunchedEffect(indexedHits,terms,normalizedTerms,category,readerContentHits) {
  hits = if(terms.isEmpty()) emptyList() else withContext(Dispatchers.Default) {
   // Search, pinyin matching and ranking run off the Compose/UI thread.
   val readerIds = readerContentHits.mapTo(HashSet()) { it.id }
   // Keep drawing record titles live from the local source snapshot as well as
   // SQLite so a newly saved or renamed record is searchable immediately.
   val liveDrawingRecords = all.filter { it.type == "作图" }
   val mergedHits = indexedHits.filterNot { it.type == "阅读" && it.id in readerIds } + readerContentHits + liveDrawingRecords
    mergedHits.asSequence().filter { hit ->
     (category=="全部" || globalSearchCategory(hit)==category) &&
     normalizedTerms.all { term ->
      hit.title.lowercase(java.util.Locale.ROOT).contains(term) ||
       hit.body.lowercase(java.util.Locale.ROOT).contains(term) ||
       pinyinMatches(hit.title,term) || pinyinMatches(hit.body,term)
     }
    }.distinctBy { it.type + ":" + it.id }
     .map { it to searchRelevanceScore(it,terms) }
     .sortedWith(compareByDescending<Pair<GlobalHit,Int>> { it.second }
      .thenBy { it.first.title.length }.thenBy { it.first.id })
     .map { it.first }.toList()
  }
 }
 LaunchedEffect(query,category) {
  val searchKey = query to category
  if (displayedSearchKey != searchKey) {
   if (displayedSearchKey != null) resultsListState.scrollToItem(0)
   displayedSearchKey = searchKey
  }
 }
 fun save(q:String){ val clean=q.trim();if(clean.isBlank())return;history=(listOf(clean)+history.filterNot { it.equals(clean,ignoreCase=true) }).take(12);prefs.edit().putString("history",history.joinToString("\n")).apply() }
 Column(Modifier.fillMaxSize().background(AppColors.MyBg).statusBarsPadding().padding(horizontal=16.dp)){
  Spacer(Modifier.height(16.dp))
  OutlinedTextField(
   value=query,
   onValueChange={ value ->
    if(value != query) category="全部"
    query=value
   },
   modifier=Modifier.fillMaxWidth()
    .onFocusChanged { state ->
     searchFocused=state.isFocused
     if(state.isFocused) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    .animatedSearchBorder({searchBorderProgress},AppColors.MyText,AppColors.MyDim.copy(alpha=.65f)),
   singleLine=true,
   keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
   keyboardActions=KeyboardActions(onSearch={save(query);keyboardController?.hide()}),
   placeholder={Text("搜索整个应用的内容和功能",color=AppColors.MyDim)},
   leadingIcon={Icon(Icons.Default.Search,contentDescription="搜索",tint=AppColors.MyDim)},
   trailingIcon={
    if(query.isNotEmpty()) IconButton(onClick={
     query=""
     category="全部"
     searchFocused=false
     keyboardController?.hide()
     focusManager.clearFocus(force=true)
    }) { Icon(Icons.Default.Close,contentDescription="清空搜索",tint=AppColors.MyDim) }
   },
   shape=CircleShape,
   colors=OutlinedTextFieldDefaults.colors(
    focusedTextColor=AppColors.MyText,
    unfocusedTextColor=AppColors.MyText,
    focusedBorderColor=androidx.compose.ui.graphics.Color.Transparent,
    unfocusedBorderColor=androidx.compose.ui.graphics.Color.Transparent,
    cursorColor=AppColors.MyText
   )
  )
  Spacer(Modifier.height(12.dp))
   if(terms.isNotEmpty()) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
     globalSearchCategories.forEach { tab ->
      Text(tab,Modifier.clickable { category=tab }.padding(vertical=7.dp),
       color=if(category==tab) AppColors.MyText else AppColors.MyDim,
       fontSize=13.sp,fontWeight=if(category==tab) FontWeight.SemiBold else FontWeight.Normal)
     }
    }
    Spacer(Modifier.height(8.dp))
   }
  if(terms.isEmpty()){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("搜索历史",Modifier.weight(1f),color=AppColors.MyText,fontSize=14.sp,fontWeight=FontWeight.Medium)
    if(history.isNotEmpty()) Text("清空",Modifier.clickable { history=emptyList();prefs.edit().remove("history").apply() },color=AppColors.MyDim,fontSize=13.sp)
   }
   history.forEach { h ->
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     Text(h,Modifier.weight(1f).clickable { category="全部"; query=h }.padding(vertical=10.dp),color=AppColors.MyDim,fontSize=14.sp,maxLines=1)
     IconButton(onClick={
      history=history.filterNot { it==h }
      prefs.edit().putString("history",history.joinToString("\n")).apply()
     }) { Icon(Icons.Default.Close,contentDescription="删除搜索记录",tint=AppColors.MyDim,modifier=Modifier.size(16.dp)) }
    }
   }
  }else if(hits.isEmpty()){
   Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(if(baseIndexing) "正在建立本地索引…" else if(readerIndexing) "正在检索书籍正文…" else "没有找到相关内容",color=AppColors.MyDim,fontSize=14.sp)}
  }else{
   Text("共找到 ${hits.size} 条" + if(baseIndexing) " · 正在建立本地索引" else if(readerIndexing) " · 正在检索书籍正文" else "",Modifier.fillMaxWidth().padding(bottom=8.dp),color=AppColors.MyDim,fontSize=12.sp)
   LazyColumn(state=resultsListState,verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)){
    items(hits,key={it.type+":"+it.id}){hit ->
     val bodySnippet=buildSearchSnippet(hit.body,terms)
     // If only the title matched, still show a useful preview instead of an empty card.
     val titleMatched=terms.any { hit.title.contains(it,true) }
     val snippet=bodySnippet.ifBlank {
      if(titleMatched) hit.body.replace(Regex("\\s+")," ").trim().take(120) else ""
     }
     val pinyinOnlyMatch=terms.all { term ->
      hit.title.contains(term,true) || hit.body.contains(term,true) ||
       pinyinMatches(hit.title,term) || pinyinMatches(hit.body,term)
     } && terms.any { term ->
      !hit.title.contains(term,true) && !hit.body.contains(term,true) &&
       (pinyinMatches(hit.title,term) || pinyinMatches(hit.body,term))
     }
     Column(Modifier.fillMaxWidth().background(AppColors.MyCard,RoundedCornerShape(12.dp)).clickable {
      save(query)
      when {
       hit.id.startsWith("record:article:") -> {
        context.getSharedPreferences("record_library_v1",Context.MODE_PRIVATE).edit().putString("open_article_record_id",hit.id.removePrefix("record:article:")).apply()
        onNavigate(hit.route)
       }
       hit.id.startsWith("record:image:") -> {
        val recordId=hit.id.removePrefix("record:image:")
        onNavigate("image_record_home:crop:"+recordId)
       }
       hit.id.startsWith("layout:") -> {
        vm.selectLayout(hit.id.removePrefix("layout:"))
        onNavigate("layout")
       }
       hit.type=="文案" && hit.id.startsWith("record:text:") -> {
        context.getSharedPreferences("record_library_v1",Context.MODE_PRIVATE).edit().putString("open_text_record_id",hit.id.removePrefix("record:text:")).apply()
        onNavigate(hit.route)
       }
       hit.type=="文案" && !hit.id.startsWith("style:") -> {
        context.getSharedPreferences("quote_card_interactions",Context.MODE_PRIVATE).edit().putString("open_quote_id",hit.id).apply()
        onNavigate("quote_cards")
       }
       hit.type=="文案" && hit.id.startsWith("style:") -> onNavigate(hit.route)
       hit.type=="文章" -> {
        context.getSharedPreferences("xiumi_editor",Context.MODE_PRIVATE).edit().putString("open_article_id",hit.id).apply()
        onNavigate(hit.route)
       }
       hit.type=="阅读" -> {
        val prefs=context.getSharedPreferences("readest_library",Context.MODE_PRIVATE)
        val edit=prefs.edit().putString("open_book_uri",hit.targetUri ?: hit.id)
        if(hit.targetPosition!=null) edit.putInt("open_book_position",hit.targetPosition) else edit.remove("open_book_position")
        if(hit.targetPage!=null) edit.putInt("open_book_page",hit.targetPage) else edit.remove("open_book_page")
        if(hit.targetLine!=null) edit.putInt("open_book_line",hit.targetLine) else edit.remove("open_book_line")
        edit.apply()
        onNavigate(hit.route)
       }
       hit.id.startsWith("conversion:") && !hit.targetUri.isNullOrBlank() -> {
        runCatching {
         val savedUri=Uri.parse(hit.targetUri)
         val open=Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(savedUri,context.contentResolver.getType(savedUri) ?: "*/*")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
         }
         context.startActivity(Intent.createChooser(open,"选择打开文件的软件"))
        }.onFailure { onNavigate(hit.route) }
       }
       hit.id.startsWith("official:") -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(hit.id.removePrefix("official:")))) }.onFailure { onNavigate(hit.route) }
       hit.id.startsWith("backup:") -> selectedArticle=hit
       hit.id.startsWith("image_") -> {
        context.getSharedPreferences("global_image_search", Context.MODE_PRIVATE).edit().putString("pending_target",hit.title).putString("pending_tool",hit.route.substringAfter(":")).apply()
        onNavigate(hit.route)
       }
       else -> onNavigate(hit.route)
      }
     }.padding(14.dp)){
      Text(globalSearchCategory(hit),color=AppColors.MyDim,fontSize=12.sp)
      Text(highlightMatches(hit.title,terms),color=AppColors.MyText,fontSize=15.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
      if(snippet.isNotBlank()) Text(highlightMatches(snippet,terms),Modifier.padding(top=5.dp),color=AppColors.MyDim,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
      else if(pinyinOnlyMatch) Text("拼音匹配",Modifier.padding(top=5.dp),color=AppColors.MyDim,fontSize=12.sp)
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
   confirmButton={
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     if(article.id.startsWith("backup:")) TextButton(onClick={selectedArticle=null; onNavigate("my:backup")}){Text("打开备份页")}
     TextButton(onClick={selectedArticle=null}){Text("关闭")}
    }
   },
   containerColor=AppColors.MyCard
  )
 }
}
