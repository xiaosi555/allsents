package com.shiwanju.app.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class SharedPhotoAlbum(val id: String?, val name: String, val count: Int)

private object SharedPhotoLibrary {
    private val cache = object : LruCache<Uri, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: Uri, value: Bitmap) = value.byteCount
    }

    private fun permission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasAccess(context: Context): Boolean {
        if (ContextCompat.checkSelfPermission(context, permission()) == PackageManager.PERMISSION_GRANTED) return true
        return Build.VERSION.SDK_INT >= 34 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    }

    fun requestPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 34) {
        arrayOf(permission(), Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    } else arrayOf(permission())

    fun albums(context: Context): List<SharedPhotoAlbum> {
        val grouped = linkedMapOf<String, Pair<String, Int>>()
        var total = 0
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media.BUCKET_ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME),
            null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                total++
                val id = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: "未命名相册"
                val previous = grouped[id]
                grouped[id] = name to ((previous?.second ?: 0) + 1)
            }
        }
        return listOf(SharedPhotoAlbum(null, "最近项目", total)) +
            grouped.map { SharedPhotoAlbum(it.key, it.value.first, it.value.second) }
    }

    fun images(context: Context, albumId: String?): List<Uri> {
        val result = ArrayList<Uri>()
        val selection = albumId?.let { "${MediaStore.Images.Media.BUCKET_ID}=?" }
        val args = albumId?.let { arrayOf(it) }
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID), selection, args,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) result += ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idColumn)
            )
        }
        return result
    }

    suspend fun thumbnail(context: Context, uri: Uri): Bitmap? {
        cache.get(uri)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, Size(280, 280), null) }.getOrNull()
        }
        if (bitmap != null) cache.put(uri, bitmap)
        return bitmap
    }

    suspend fun preview(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.loadThumbnail(uri, Size(1800, 1800), null) }.getOrNull()
    }
}

/**
 * Shared in-app image picker used by article and image-editing entry points.
 * limit == 0 is single-select; a positive limit enables ordered multi-select.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SharedPhotoPickerScreen(
    onPick: (Uri) -> Unit,
    onClose: () -> Unit,
    limit: Int = 0,
    onPickMany: (List<Uri>) -> Unit = {}
) {
    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(SharedPhotoLibrary.hasAccess(context)) }
    var permissionChecked by remember { mutableStateOf(permissionGranted) }
    var albumList by remember { mutableStateOf<List<SharedPhotoAlbum>>(emptyList()) }
    var activeAlbum by remember { mutableStateOf<SharedPhotoAlbum?>(null) }
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var albumMenu by remember { mutableStateOf(false) }
    var previewIndex by remember { mutableStateOf<Int?>(null) }
    var selected by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val multiSelect = limit > 0

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionGranted = SharedPhotoLibrary.hasAccess(context)
        permissionChecked = true
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(SharedPhotoLibrary.requestPermissions())
    }
    LaunchedEffect(permissionGranted, activeAlbum) {
        if (!permissionGranted) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val albums = SharedPhotoLibrary.albums(context)
            val chosenAlbum = activeAlbum ?: albums.firstOrNull()
            Triple(albums, chosenAlbum, SharedPhotoLibrary.images(context, chosenAlbum?.id))
        }
        albumList = loaded.first
        activeAlbum = loaded.second
        imageUris = loaded.third
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(Modifier.fillMaxSize().background(XingtuV4FixedDark.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
                Box(Modifier.align(Alignment.CenterStart).size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Text("×", color = Color.White, fontSize = 26.sp)
                }
                Row(
                    Modifier.align(Alignment.Center).clip(CircleShape).background(XingtuV4FixedDark.card)
                        .clickable { albumMenu = true }.padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeAlbum?.name ?: "相册", color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                if (multiSelect && selected.isNotEmpty()) {
                    TextButton(onClick = { onPickMany(selected) }, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text("添加 ${selected.size} 张", color = AppColors.Theme, fontSize = 13.sp)
                    }
                }
                DropdownMenu(expanded = albumMenu, onDismissRequest = { albumMenu = false }, containerColor = XingtuV4FixedDark.card) {
                    albumList.forEach { album ->
                        DropdownMenuItem(
                            text = { Text("${album.name}（${album.count}）", color = Color.White) },
                            onClick = { albumMenu = false; activeAlbum = album; selected = emptyList() }
                        )
                    }
                }
            }

            when {
                !permissionChecked -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AppColors.Theme)
                }
                !permissionGranted -> Column(
                    Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("没有相册权限", color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("请允许访问照片，或前往系统设置开启权限。", color = XingtuV4FixedDark.dim, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                    }) { Text("打开设置") }
                }
                imageUris.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("这个相簿里没有图片", color = XingtuV4FixedDark.dim, fontSize = 13.sp)
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(imageUris, key = { it.toString() }) { uri ->
                        var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(uri) { bitmap = SharedPhotoLibrary.thumbnail(context, uri) }
                        val order = selected.indexOf(uri)
                        Box(Modifier.aspectRatio(1f).background(XingtuV4FixedDark.card)) {
                            bitmap?.let {
                                Image(it.asImageBitmap(), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Box(Modifier.fillMaxSize().clickable {
                                if (multiSelect) {
                                    selected = if (order >= 0) selected - uri else if (selected.size < limit) selected + uri else selected
                                } else onPick(uri)
                            })
                            if (order >= 0) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f)))
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(5.dp).size(23.dp).clip(CircleShape)
                                        .background(AppColors.Theme), contentAlignment = Alignment.Center
                                ) { Text("${order + 1}", color = Color.Black, fontSize = 11.sp) }
                            }
                            Box(
                                Modifier.align(Alignment.BottomEnd).padding(5.dp).size(26.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = .58f)).clickable { previewIndex = imageUris.indexOf(uri) },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Filled.OpenInFull, "预览", tint = Color.White, modifier = Modifier.size(13.dp)) }
                        }
                    }
                }
            }
        }

        previewIndex?.let { start ->
            Dialog(
                onDismissRequest = { previewIndex = null },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                val pager = rememberPagerState(initialPage = start, pageCount = { imageUris.size })
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                        var bitmap by remember(page) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(page, imageUris) {
                            imageUris.getOrNull(page)?.let { bitmap = SharedPhotoLibrary.preview(context, it) }
                        }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                                ?: CircularProgressIndicator(color = Color.White)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("×", Modifier.clickable { previewIndex = null }.padding(8.dp), color = Color.White, fontSize = 24.sp)
                        Spacer(Modifier.weight(1f))
                        Text("${pager.currentPage + 1} / ${imageUris.size}", color = Color.White, fontSize = 13.sp)
                    }
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = {
                                val uri = imageUris.getOrNull(pager.currentPage) ?: return@Button
                                previewIndex = null
                                if (multiSelect) selected = if (uri in selected) selected - uri else if (selected.size < limit) selected + uri else selected
                                else onPick(uri)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (!multiSelect) "选择图片" else if (imageUris.getOrNull(pager.currentPage) in selected) "取消选择" else "选择")
                        }
                    }
                }
            }
        }
    }
}
