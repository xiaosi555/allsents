package com.shiwanju.app.ui

import android.content.ContentValues
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.content.Context
import android.widget.Toast
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

private data class QuoteShareStyle(val name: String, val preview: Color, val text: Color)

private val quoteShareStyles = listOf(
    QuoteShareStyle("Good Memories", Color(0xFF5B493C), Color.White),
    QuoteShareStyle("Artisan Card", Color(0xFFE9DCC8), Color(0xFF45372B)),
    QuoteShareStyle("Twitter Card", Color(0xFFF5F8FA), Color(0xFF17202A)),
    QuoteShareStyle("Code Snippet", Color(0xFF111827), Color(0xFFE5E7EB)),
    QuoteShareStyle("Liquid Glass", Color(0xFF52616B), Color.White),
    QuoteShareStyle("BookLook Theme", Color(0xFFE7D9BD), Color(0xFF463724))
)

@Composable
internal fun QuoteSharePage(vm: AppViewModel, item: QuoteCardItem, isDarkAppearance: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePool = remember(vm.data.files.image) {
        vm.data.files.image.flatMap { module -> com.shiwanju.app.engine.TextUtil.imageUrls(module.content) }
            .filter { it.startsWith("https://") || it.startsWith("http://") }.distinct()
    }
    var backgroundUrl by remember(item.id, imagePool) { mutableStateOf(imagePool.randomOrNull()) }
    var selectedStyle by remember(item.id) { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    val pageBg = if (isDarkAppearance) Color(0xFF101214) else Color(0xFFF5F5F3)
    val mainText = if (isDarkAppearance) Color(0xFFF4F4F2) else Color(0xFF202124)
    val subText = if (isDarkAppearance) Color(0xFFAEB4B8) else Color(0xFF777D82)
    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().background(pageBg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { onBack() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ArrowBack, "返回", tint = mainText)
                }
                Text("分享文案", color = mainText, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 8.dp))
                Text("预览", color = subText, fontSize = 12.sp)
            }
            QuoteSharePreview(item, selectedStyle, backgroundUrl)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("样式", color = mainText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("6 种主题", color = subText, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(quoteShareStyles) { style ->
                    val index = quoteShareStyles.indexOf(style)
                    val selected = selectedStyle == index
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (isDarkAppearance) Color(0xFF202326) else Color.White)
                        .border(if (selected) 2.dp else 1.dp,
                            if (selected) Color(0xFF27AE80) else if (isDarkAppearance) Color(0xFF343A3E) else Color(0xFFE5E7E8),
                            RoundedCornerShape(12.dp))
                        .clickable { selectedStyle = index }.padding(8.dp)) {
                        Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(7.dp)).background(style.preview),
                            contentAlignment = Alignment.Center) {
                            if (backgroundUrl != null && index != 2 && index != 3 && index != 5) {
                                AsyncImage(model = backgroundUrl, contentDescription = null, modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            }
                            Text(
                                text = when (index) {
                                    0 -> "“ ${item.text.take(28)} ”"
                                    1 -> "THE ART OF WORDS"
                                    2 -> "@quotes · ${item.text.take(24)}"
                                    3 -> "{ ${item.text.take(28)} }"
                                    4 -> "✦ ${item.text.take(24)}"
                                    else -> "BOOK / ${item.text.take(25)}"
                                },
                                color = style.text, fontSize = 9.sp, lineHeight = 12.sp, textAlign = TextAlign.Center,
                                fontFamily = if (index == 3) FontFamily.Monospace else FontFamily.Serif,
                                modifier = Modifier.padding(7.dp)
                            )
                            if (selected) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(19.dp)
                                .clip(RoundedCornerShape(10.dp)).background(Color(0xFF27AE80)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                        Text(style.name, color = mainText, fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(top = 7.dp, start = 2.dp, bottom = 1.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareAction("换图", Icons.Default.Refresh, Modifier.weight(1f), imagePool.isNotEmpty()) {
                    val alternatives = imagePool.filterNot { it == backgroundUrl }
                    backgroundUrl = (alternatives.ifEmpty { imagePool }).randomOrNull() ?: backgroundUrl
                }
                ShareAction("复制", Icons.Default.ContentCopy, Modifier.weight(1f), !working) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("文案", quoteShareText(item)))
                    Toast.makeText(context, "文案已复制", Toast.LENGTH_SHORT).show()
                }
                ShareAction("保存", Icons.Default.Download, Modifier.weight(1f), !working) {
                    scope.launch {
                        working = true
                        val result = runCatching {
                            val bitmap = createQuoteShareBitmap(item, selectedStyle, backgroundUrl)
                            storeQuoteShareBitmap(context, bitmap)
                        }.getOrNull()
                        Toast.makeText(context, if (result != null) "已保存到图片/Quotes" else "保存失败", Toast.LENGTH_SHORT).show()
                        working = false
                    }
                }
                ShareAction("分享", Icons.Default.Share, Modifier.weight(1f), !working) {
                    scope.launch {
                        working = true
                        val result = runCatching {
                            val bitmap = createQuoteShareBitmap(item, selectedStyle, backgroundUrl)
                            storeQuoteShareBitmap(context, bitmap)
                        }.getOrNull()
                        if (result != null) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, result)
                                clipData = ClipData.newUri(context.contentResolver, "分享文案", result)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "分享文案"))
                        } else Toast.makeText(context, "分享图片生成失败", Toast.LENGTH_SHORT).show()
                        working = false
                    }
                }
            }
        }
        if (working) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
            Text("正在生成图片…", color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
private fun QuoteSharePreview(item: QuoteCardItem, styleIndex: Int, backgroundUrl: String?) {
    val style = quoteShareStyles[styleIndex]
    Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(18.dp)).background(style.preview)) {
        if (backgroundUrl != null && styleIndex != 2 && styleIndex != 3 && styleIndex != 5) {
            AsyncImage(model = backgroundUrl, contentDescription = null, modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        when (styleIndex) {
            0 -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .14f), Color.Black.copy(alpha = .64f)))))
            1 -> Box(Modifier.fillMaxSize().padding(12.dp).border(1.dp, Color(0xFFB79A72), RoundedCornerShape(2.dp)))
            2 -> Box(Modifier.fillMaxSize().padding(18.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .96f)))
            3 -> Box(Modifier.fillMaxSize().background(Color(0xFF111827)))
            4 -> Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = .25f)).border(1.dp, Color.White.copy(alpha = .55f), RoundedCornerShape(18.dp)))
            5 -> Box(Modifier.fillMaxSize().padding(14.dp).background(Color(0xFFF1E5CD)))
        }
        Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (styleIndex == 2) Text("𝕏  QUOTE", color = Color(0xFF657786), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (styleIndex == 3) Text("● ● ●", color = Color(0xFF9CA3AF), fontSize = 10.sp)
            if (styleIndex == 5) Text("BOOK LOOK · SELECTED WORDS", color = Color(0xFF9A8057), fontSize = 9.sp, letterSpacing = 1.2.sp)
            Text(item.text, color = style.text, fontSize = if (item.text.length > 150) 17.sp else 21.sp,
                lineHeight = if (item.text.length > 150) 25.sp else 31.sp, textAlign = TextAlign.Center,
                fontFamily = if (styleIndex == 3) FontFamily.Monospace else FontFamily.Serif,
                fontWeight = if (styleIndex == 1 || styleIndex == 5) FontWeight.Medium else FontWeight.Normal)
            if (item.author.isNotBlank()) {
                Spacer(Modifier.height(18.dp))
                Text("— " + item.author, color = style.text.copy(alpha = .78f), fontSize = 12.sp)
            }
            if (item.source.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(item.source, color = style.text.copy(alpha = .68f), fontSize = 10.sp)
            }
        }
        if (styleIndex == 1) Text("ARTISAN CARD", color = Color(0xFF8A6F4D), fontSize = 9.sp, letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp))
        if (styleIndex == 4) Text("LIQUID GLASS", color = Color.White.copy(alpha = .82f), fontSize = 9.sp, letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
    }
}

@Composable
private fun ShareAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier,
    enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(if (enabled) Color(0xFF252B2E) else Color(0xFF555B5E))
        .clickable(enabled = enabled, onClick = onClick).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
        Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

private suspend fun createQuoteShareBitmap(item: QuoteCardItem, styleIndex: Int, imageUrl: String?): Bitmap =
    withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bg = imageUrl?.let { url -> runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull() }
        canvas.drawColor(when (styleIndex) {
            0 -> android.graphics.Color.rgb(91, 73, 60)
            1 -> android.graphics.Color.rgb(233, 220, 200)
            2 -> android.graphics.Color.rgb(245, 248, 250)
            3 -> android.graphics.Color.rgb(17, 24, 39)
            4 -> android.graphics.Color.rgb(82, 97, 107)
            else -> android.graphics.Color.rgb(231, 217, 189)
        })
        if (bg != null && styleIndex != 2 && styleIndex != 3 && styleIndex != 5) {
            val scale = maxOf(width.toFloat() / bg.width, height.toFloat() / bg.height)
            val cw = (width / scale).toInt().coerceAtLeast(1)
            val ch = (height / scale).toInt().coerceAtLeast(1)
            val src = Rect((bg.width-cw)/2, (bg.height-ch)/2, (bg.width+cw)/2, (bg.height+ch)/2)
            canvas.drawBitmap(bg, src, Rect(0, 0, width, height), paint)
        }
        when (styleIndex) {
            0 -> canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = android.graphics.Color.argb(118,0,0,0) })
            1 -> { paint.color = android.graphics.Color.rgb(183,154,114); paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; canvas.drawRect(42f,42f,1038f,1308f,paint); paint.style=Paint.Style.FILL }
            2 -> { paint.color=android.graphics.Color.WHITE; canvas.drawRoundRect(RectF(72f,72f,1008f,1278f),44f,44f,paint) }
            3 -> canvas.drawColor(android.graphics.Color.rgb(17,24,39))
            4 -> { paint.color=android.graphics.Color.argb(82,255,255,255); canvas.drawRoundRect(RectF(52f,52f,1028f,1298f),64f,64f,paint); paint.color=android.graphics.Color.argb(150,255,255,255); paint.style=Paint.Style.STROKE; paint.strokeWidth=3f; canvas.drawRoundRect(RectF(52f,52f,1028f,1298f),64f,64f,paint); paint.style=Paint.Style.FILL }
            5 -> { paint.color=android.graphics.Color.rgb(241,229,205); canvas.drawRect(38f,38f,1042f,1312f,paint); paint.color=android.graphics.Color.rgb(154,128,87); paint.style=Paint.Style.STROKE; paint.strokeWidth=3f; canvas.drawRect(76f,76f,1004f,1274f,paint); paint.style=Paint.Style.FILL }
        }
        val textColor = when (styleIndex) {
            0,4 -> android.graphics.Color.WHITE
            1,2 -> android.graphics.Color.rgb(45,38,30)
            3 -> android.graphics.Color.rgb(229,231,235)
            else -> android.graphics.Color.rgb(70,55,36)
        }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color=textColor; textSize=if (item.text.length>180) 43f else 55f
            typeface=if (styleIndex==3) Typeface.MONOSPACE else Typeface.create("serif",Typeface.NORMAL)
        }
        val maxWidth=820
        val layout=StaticLayout.Builder.obtain(item.text,0,item.text.length,textPaint,maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(16f,1f).setIncludePad(false).build()
        val top=((height-layout.height)/2f-30f).coerceAtLeast(180f)
        canvas.save(); canvas.translate((width-maxWidth)/2f,top); layout.draw(canvas); canvas.restore()
        val attribution=buildString {
            if (item.author.isNotBlank()) append("— ").append(item.author)
            if (item.source.isNotBlank()) { if (isNotEmpty()) append("\n"); append(item.source) }
        }
        if (attribution.isNotBlank()) {
            val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=textColor; textSize=30f; typeface=Typeface.DEFAULT }
            val attr=StaticLayout.Builder.obtain(attribution,0,attribution.length,p,maxWidth).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(8f,1f).build()
            canvas.save(); canvas.translate((width-maxWidth)/2f,(top+layout.height+54f).coerceAtMost(1120f)); attr.draw(canvas); canvas.restore()
        }
        bg?.recycle()
        bitmap
    }

private suspend fun storeQuoteShareBitmap(context: Context, bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
    val filename = "ShiWanJu_Quote_" + System.currentTimeMillis() + ".png"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Quotes")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
    val success = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) } ?: false
    }.getOrDefault(false)
    if (!success) { context.contentResolver.delete(uri,null,null); return@withContext null }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING,0) }, null, null)
    }
    uri
}
