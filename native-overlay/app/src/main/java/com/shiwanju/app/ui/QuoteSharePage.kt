package com.shiwanju.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private enum class QuoteShareTemplate(val title: String) {
    GOOD_MEMORIES("Good Memories"),
    ARTISAN_CARD("Artisan Card"),
    TWITTER_CARD("Twitter Card"),
    CODE_SNIPPET("Code Snippet"),
    LIQUID_GLASS("Liquid Glass"),
    BOOK_LOOK("BookLook Theme")
}

@Composable
internal fun QuoteSharePage(
    vm: AppViewModel,
    item: QuoteCardItem,
    isDarkAppearance: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val rootView = LocalView.current
    val activity = remember(context) { context.findQuoteShareActivity() }
    val scope = rememberCoroutineScope()
    val imagePool = remember(vm.data.files.image) {
        vm.data.files.image.flatMap { module ->
            com.shiwanju.app.engine.TextUtil.imageUrls(module.content)
        }.filter { it.startsWith("https://") || it.startsWith("http://") }.distinct()
    }
    var imageUrl by remember(item.id, imagePool) { mutableStateOf(imagePool.randomOrNull()) }
    var localImageUri by remember(item.id) { mutableStateOf<Uri?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) localImageUri = uri
    }
    var selectedStyle by remember(item.id) { mutableStateOf(QuoteShareTemplate.GOOD_MEMORIES) }
    var previewCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var working by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)
        ) {
            Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Text(
                    "分享文案", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
                QuoteShareLogo(Modifier.width(70.dp).height(16.dp), Color.White)
            }

            BoxWithConstraints(Modifier.fillMaxWidth().weight(0.56f), contentAlignment = Alignment.Center) {
                val cardWidth = minOf(maxWidth, maxHeight * 0.8f)
                Box(
                    Modifier.width(cardWidth).aspectRatio(0.8f)
                        .onGloballyPositioned { previewCoordinates = it }
                        .clip(RoundedCornerShape(2.dp))
                ) {
                    QuoteShareOriginalTemplate(selectedStyle, item, localImageUri ?: imageUrl, Modifier.fillMaxSize())
                }
            }

            Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("样式", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("6 种原版模板", color = Color(0xFFB8B8B8), fontSize = 11.sp)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(0.34f),
                contentPadding = PaddingValues(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(QuoteShareTemplate.entries) { _, template ->
                    val selected = selectedStyle == template
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF171717))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(0xFF27AE80) else Color(0xFF393939),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedStyle = template }.padding(6.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(5.dp))) {
                            QuoteShareOriginalTemplate(template, item, localImageUri ?: imageUrl, Modifier.fillMaxSize())
                            if (selected) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp)
                                        .clip(RoundedCornerShape(9.dp)).background(Color(0xFF27AE80)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        Text(
                            template.title, color = Color.White, fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(start = 2.dp, top = 5.dp, bottom = 1.dp)
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShareAction("从手机相册选择图片", Icons.Outlined.AddPhotoAlternate, Modifier.weight(1f), !working) {
                    imagePicker.launch("image/*")
                }
                ShareAction("复制文案", Icons.Outlined.ContentCopy, Modifier.weight(1f), !working) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("文案", quoteShareText(item)))
                    Toast.makeText(context, "文案已复制", Toast.LENGTH_SHORT).show()
                }
                ShareAction("保存图片", Icons.Outlined.Download, Modifier.weight(1f), !working) {
                    scope.launch {
                        working = true
                        val result = runCatching {
                            storeQuoteShareBitmap(
                                context,
                                makeQuoteShareBackgroundTransparent(
                                    captureQuoteSharePreview(activity, rootView, previewCoordinates), selectedStyle
                                )
                            )
                        }.getOrNull()
                        Toast.makeText(context, if (result != null) "已保存到图片/Quotes" else "保存失败，请稍后重试", Toast.LENGTH_SHORT).show()
                        working = false
                    }
                }
                ShareAction("分享图片", Icons.Outlined.Share, Modifier.weight(1f), !working) {
                    scope.launch {
                        working = true
                        val result = runCatching {
                            storeQuoteShareBitmap(
                                context,
                                makeQuoteShareBackgroundTransparent(
                                    captureQuoteSharePreview(activity, rootView, previewCoordinates), selectedStyle
                                )
                            )
                        }.getOrNull()
                        if (result != null) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, result)
                                clipData = ClipData.newUri(context.contentResolver, "分享文案", result)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "分享文案"))
                        } else {
                            Toast.makeText(context, "分享图片生成失败", Toast.LENGTH_SHORT).show()
                        }
                        working = false
                    }
                }
            }
        }
        if (working) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
                Text("正在生成图片…", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun QuoteShareOriginalTemplate(
    template: QuoteShareTemplate,
    item: QuoteCardItem,
    imageUrl: Any?,
    modifier: Modifier = Modifier
) {
    when (template) {
        QuoteShareTemplate.GOOD_MEMORIES -> OriginalGoodMemoriesTheme(
            modifier = modifier, quote = item.text, author = item.author, imageModel = imageUrl
        )
        QuoteShareTemplate.ARTISAN_CARD -> OriginalArtisanCardTheme(
            modifier = modifier, quote = item.text, author = item.author, imageModel = imageUrl
        )
        QuoteShareTemplate.TWITTER_CARD -> OriginalTwitterCardTheme(
            modifier = modifier, quote = item.text, author = item.author, imageModel = imageUrl
        )
        QuoteShareTemplate.CODE_SNIPPET -> OriginalCodeSnippetTheme(
            modifier = modifier, quote = item.text, author = item.author
        )
        QuoteShareTemplate.LIQUID_GLASS -> OriginalLiquidGlassTheme(
            modifier = modifier, quote = item.text, author = item.author
        )
        QuoteShareTemplate.BOOK_LOOK -> OriginalBookLookTheme(
            modifier = modifier, quote = item.text,
            author = listOf(item.author, item.source).filter { it.isNotBlank() }.joinToString(" · ")
        )
    }
}

@Composable
private fun ShareAction(
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.height(44.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) Color.White else Color(0xFF777777),
            modifier = Modifier.size(23.dp)
        )
    }
}

private fun Context.findQuoteShareActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private suspend fun captureQuoteSharePreview(
    activity: Activity?,
    view: android.view.View,
    coordinates: LayoutCoordinates?
): Bitmap = suspendCancellableCoroutine { continuation ->
    try {
        if (activity == null || coordinates == null) {
            continuation.resumeWith(Result.failure(IllegalStateException("Share preview is not ready")))
            return@suspendCancellableCoroutine
        }
        val bounds = coordinates.boundsInRoot()
        val width = bounds.width.toInt()
        val height = bounds.height.toInt()
        if (width <= 0 || height <= 0) {
            continuation.resumeWith(Result.failure(IllegalStateException("Share preview has invalid size")))
            return@suspendCancellableCoroutine
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        val rect = Rect(
            location[0] + bounds.left.toInt(), location[1] + bounds.top.toInt(),
            location[0] + bounds.right.toInt(), location[1] + bounds.bottom.toInt()
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PixelCopy.request(
                activity.window, rect, bitmap,
                { result ->
                    if (!continuation.isActive) {
                        bitmap.recycle()
                    } else if (result == PixelCopy.SUCCESS) {
                        continuation.resume(bitmap)
                    } else {
                        val fallback = runCatching {
                            val copy = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(copy).apply {
                                translate(-bounds.left, -bounds.top)
                                view.draw(this)
                            }
                            copy
                        }.getOrNull()
                        if (fallback != null) continuation.resume(fallback)
                        else continuation.resumeWith(Result.failure(IllegalStateException("PixelCopy failed: " + result)))
                        bitmap.recycle()
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } else {
            Canvas(bitmap).apply {
                translate(-bounds.left, -bounds.top)
                view.draw(this)
            }
            continuation.resume(bitmap)
        }
    } catch (error: Throwable) {
        if (continuation.isActive) continuation.resumeWith(Result.failure(error))
    }
}


private fun makeQuoteShareBackgroundTransparent(bitmap: Bitmap, template: QuoteShareTemplate): Bitmap {
    val background = when (template) {
        QuoteShareTemplate.GOOD_MEMORIES -> android.graphics.Color.WHITE
        QuoteShareTemplate.ARTISAN_CARD -> android.graphics.Color.rgb(0xE9, 0xE9, 0xEA)
        QuoteShareTemplate.TWITTER_CARD -> android.graphics.Color.rgb(0xE1, 0xE1, 0xE1)
        QuoteShareTemplate.CODE_SNIPPET -> android.graphics.Color.LTGRAY
        else -> return bitmap
    }
    val br = android.graphics.Color.red(background)
    val bg = android.graphics.Color.green(background)
    val bb = android.graphics.Color.blue(background)
    for (y in 0 until bitmap.height) {
        for (x in 0 until bitmap.width) {
            val pixel = bitmap.getPixel(x, y)
            val distance = maxOf(
                kotlin.math.abs(android.graphics.Color.red(pixel) - br),
                kotlin.math.abs(android.graphics.Color.green(pixel) - bg),
                kotlin.math.abs(android.graphics.Color.blue(pixel) - bb)
            )
            if (distance <= 8) {
                bitmap.setPixel(x, y, android.graphics.Color.TRANSPARENT)
            } else if (distance <= 32) {
                val alpha = ((distance - 8) * 255 / 24).coerceIn(0, 255)
                bitmap.setPixel(x, y, android.graphics.Color.argb(
                    alpha,
                    android.graphics.Color.red(pixel),
                    android.graphics.Color.green(pixel),
                    android.graphics.Color.blue(pixel)
                ))
            }
        }
    }
    return bitmap
}

private suspend fun storeQuoteShareBitmap(context: Context, bitmap: Bitmap): Uri? {
    return try {
        val filename = "AllSents_Quote_" + System.currentTimeMillis() + ".png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Quotes")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val success = context.contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        } ?: false
        if (!success) {
            context.contentResolver.delete(uri, null, null)
            return null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.update(
                uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null
            )
        }
        uri
    } catch (_: Exception) {
        null
    } finally {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}
