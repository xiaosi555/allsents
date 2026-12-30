package com.shiwanju.app.ui
import androidx.compose.ui.graphics.toArgb
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowInsetsControllerCompat
import android.content.ContextWrapper
import android.content.Context
import android.app.Activity

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.io.File
import java.util.UUID
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val libraryReadingIcon: ImageVector = ImageVector.Builder(
    name = "LibraryReading", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 1024f, viewportHeight = 1024f
).apply {
    addPath(pathData = PathParser().parsePathString("M937.301333 170.097778C876.430222 132.664889 807.822222 113.777778 733.411556 113.777778a475.022222 475.022222 0 0 0-192.853334 42.439111v557.112889a28.615111 28.615111 0 0 1-57.116444 0V156.216889A474.965333 474.965333 0 0 0 290.588444 113.777778c-74.410667 0-143.018667 18.944-203.889777 56.263111A62.805333 62.805333 0 0 0 56.888889 223.288889v616.903111c0 22.528 12.231111 43.406222 31.914667 54.499556 19.399111 10.808889 44.088889 10.353778 63.146666-1.251556 40.903111-25.144889 87.552-37.831111 138.638222-37.831111 62.577778 0 129.592889 19.911111 188.757334 56.206222a62.008889 62.008889 0 0 0 65.308444 0c59.164444-36.238222 126.179556-56.206222 188.757334-56.206222 51.029333 0 97.735111 12.686222 138.695111 37.888 18.944 11.491556 43.633778 12.060444 63.146666 1.137778 19.626667-11.036444 31.857778-31.857778 31.857778-54.442667V223.288889c0-21.617778-11.434667-41.984-29.809778-53.248z").toNodes(), fill = SolidColor(Color.Black))
}.build()

private data class RecordActionGlyph(val width: Float, val height: Float, val paths: List<String>)

private fun recordActionGlyph(key: String): RecordActionGlyph = when (key) {
    "cover" -> RecordActionGlyph(1228f, 1024f, listOf(
        "M1170.295467 569.480533v293.546667A160.904533 160.904533 0 0 1 1009.390933 1024H160.904533A160.904533 160.904533 0 0 1 0 863.095467V160.904533A160.904533 160.904533 0 0 1 160.904533 0h848.4864a160.904533 160.904533 0 0 1 160.904534 160.904533v408.576z m-87.790934-102.331733V160.904533a73.181867 73.181867 0 0 0-73.1136-73.1136H160.904533a73.181867 73.181867 0 0 0-73.1136 73.1136v472.405334a393.4208 393.4208 0 0 1 309.930667 86.016A482.850133 482.850133 0 0 1 848.418133 409.6c90.112 0 174.08 23.005867 234.018134 57.5488z m0 112.776533c-7.304533-11.400533-28.945067-29.696-59.869866-45.124266-46.967467-23.483467-106.9056-37.410133-174.148267-37.410134a395.127467 395.127467 0 0 0-370.8928 258.730667l-19.182933 52.906667a43.895467 43.895467 0 0 1-70.4512 17.954133 1426.773333 1426.773333 0 0 0-49.5616-42.734933 305.698133 305.698133 0 0 0-192.1024-67.447467c-19.797333 0-39.389867 1.8432-58.504534 5.5296v140.765867a73.1136 73.1136 0 0 0 73.1136 73.1136h848.4864a73.045333 73.045333 0 0 0 73.1136-73.1136V579.925333zM321.809067 468.104533a131.6864 131.6864 0 1 1 0-263.304533 131.6864 131.6864 0 0 1 0 263.304533z m0-87.790933a43.895467 43.895467 0 1 0 0-87.722667 43.895467 43.895467 0 0 0 0 87.722667z"
    ))
    "pin" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M565.37088 212.224l341.0432 304.46592c17.99168 20.93056 21.93408 49.50016 10.45504 74.57792-11.4688 25.088-35.76832 40.6016-63.32416 40.6016H728.4736v212.48C728.4736 903.8336 679.9872 952.32 620.48256 952.32h-215.9616c-59.4944 0-107.9808-48.47616-107.9808-107.9808V631.87968H171.45856c-27.55584 0-51.85536-15.53408-63.32416-40.61184-11.4688-25.088-7.53664-53.6576 10.45504-74.57792l341.0432-304.46592a69.70368 69.70368 0 0 1 52.86912-24.29952c20.35712 0 39.59808 8.88832 52.86912 24.29952zM368.52736 559.88224v284.4672a36.096 36.096 0 0 0 35.9936 35.98336h215.9616a36.096 36.096 0 0 0 35.9936-35.9936V559.88224h192.12288L512.50176 261.15072 176.40448 559.88224H368.5376zM896.84992 143.6672H128.1536A35.95264 35.95264 0 0 1 92.16 107.6736 35.95264 35.95264 0 0 1 128.1536 71.68h768.69632a35.95264 35.95264 0 0 1 35.9936 35.9936 35.95264 35.95264 0 0 1-35.9936 35.9936z"
    ))
    "group" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M0 416h860v80H0zM140 294h296a12 12 0 0 1 12 12v56a12 12 0 0 1-12 12H140a12 12 0 0 1-12-12v-56a12 12 0 0 1 12-12zM500 294h88a12 12 0 0 1 12 12v56a12 12 0 0 1-12 12h-88a12 12 0 0 1-12-12v-56a12 12 0 0 1 12-12z",
        "M700 944c44.112 0 80-35.888 80-80v-84h84c44.112 0 80-35.888 80-80V160c0-44.112-35.888-80-80-80H324c-44.112 0-80 35.888-80 80v84H160c-44.112 0-80 35.888-80 80v540c0 44.112 35.888 80 80 80h540m0 80H160c-88.366 0-160-71.634-160-160V324c0-88.366 71.634-160 160-160h4v-4c0-88.366 71.634-160 160-160h540c88.366 0 160 71.634 160 160v540c0 88.366-71.634 160-160 160h-4v4c0 88.366-71.634 160-160 160z",
        "M160 244c-44.112 0-80 35.888-80 80v540c0 44.112 35.888 80 80 80h540c44.112 0 80-35.888 80-80V324c0-44.112-35.888-80-80-80H160m0-80h540c88.366 0 160 71.634 160 160v540c0 88.366-71.634 160-160 160H160c-88.366 0-160-71.634-160-160V324c0-88.366 71.634-160 160-160z"
    ))
    "rename" -> RecordActionGlyph(1024f, 1024f, listOf(
        "M585.1648 0v73.1648H146.2784c-40.3968 0-73.1136 32.768-73.1136 73.1136v731.4432c0 40.3968 32.768 73.1136 73.1136 73.1136h731.4432a73.1648 73.1648 0 0 0 73.1136-73.1136V438.784H1024v438.8864A146.2784 146.2784 0 0 1 877.7216 1024H146.2784A146.2784 146.2784 0 0 1 0 877.7216V146.2784A146.2784 146.2784 0 0 1 146.2784 0h438.8864z m-36.608 0h73.1648a36.5568 36.5568 0 1 1 0 73.1648h-73.1648a36.5568 36.5568 0 1 1 0-73.1648z m438.8864 365.7216c20.1728 0 36.5568 16.384 36.5568 36.5568v73.1648a36.5568 36.5568 0 1 1-73.1648 0V402.2784c0-20.1728 16.384-36.5568 36.608-36.5568zM391.6288 594.7904L960.512 25.9072a36.5568 36.5568 0 1 1 51.712 51.712L443.2384 646.5024a36.5568 36.5568 0 0 1-51.712-51.712h0.1024z"
    ))
    else -> RecordActionGlyph(1024f, 1024f, listOf(
        "M766.694036 1024H257.305964a124.377505 124.377505 0 0 1-124.377505-124.377505V265.794729h54.166403v591.72598a124.377505 124.377505 0 0 0 124.377505 124.377506h401.055266a124.377505 124.377505 0 0 0 124.377505-124.377506V265.794729h54.166403v633.889955a124.377505 124.377505 0 0 1-124.377505 124.315316z",
        "M349.531884 265.794729h54.166403v608.70351h-54.166403z",
        "M620.301713 265.794729h54.166403v608.70351h-54.166403z",
        "M78.762055 108.332807h866.47589v54.166403H78.762055z",
        "M349.531884 0h324.936232v54.166403H349.531884z"
    ))
}

@Composable
private fun RecordManagementAction(
    icon: String, label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val glyph = remember(icon) { recordActionGlyph(icon) }
    val vector = remember(icon) {
        ImageVector.Builder(
            name = "RecordAction_$icon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = glyph.width,
            viewportHeight = glyph.height
        ).apply {
            glyph.paths.forEach { path ->
                addPath(
                    pathData = PathParser().parsePathString(path).toNodes(),
                    fill = SolidColor(Color.Black)
                )
            }
        }.build()
    }
    Column(
        modifier.clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(vector, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
            maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReadestLibraryScreen(
    books: List<ReadestBook>,
    onImport: () -> Unit,
    onOpen: (ReadestBook) -> Unit,
    onRemove: (ReadestBook) -> Unit,
    onUpdateBooks: (List<ReadestBook>) -> Unit,
    onOpenOfficial: () -> Unit,
    libraryTitle: String = "阅读",
    searchHint: String = "搜索书名或作者",
    addLabel: String = "导入",
    emptyTitle: String = "开启阅读",
    emptySubtitle: String = "从设备选择文件导入",
    emptyIcon: ImageVector = libraryReadingIcon,
    recordKind: String? = null,
    recordEntries: List<RecordLibraryEntry> = emptyList(),
    additionalGroups: List<String> = emptyList(),
    initialTargetUri: String? = null
) {
    val context = LocalContext.current
    // Read the enclosing app theme before installing the library's own colors.
    // Book-specific reading themes must not override the app's light/dark mode.
    val systemDark = MaterialTheme.colorScheme.background.luminance() < .5f
    val palette = if (systemDark) ReadestThemePalette(Color(0xFF191919), Color(0xFFCFCFCF), Color(0xFFA6A6A6)) else readestThemePalette("weread-grass", false)
    // Keep the established grass background/foreground; use stronger dark-mode secondary contrast.
    val librarySecondaryAlpha = if (systemDark) 0.80f else 0.72f
    val emptyIconAlpha = if (systemDark) 0.30f else 0.24f
    val paperTexture = "fiber"
    val paperOpacity = 0.90f
    val colors = MaterialTheme.colorScheme.copy(
        primary = palette.accent,
        onPrimary = palette.foreground,
        error = palette.accent,
        onError = palette.foreground,
        secondary = palette.accent,
        onSecondary = palette.foreground,
        background = palette.background,
        onBackground = palette.foreground,
        surface = if (systemDark) Color(0xFF242424) else palette.background,
        onSurface = if (systemDark) Color(0xFFF2F2F2) else palette.foreground,
        surfaceVariant = palette.foreground.copy(alpha = if (systemDark) 0.10f else 0.055f),
        onSurfaceVariant = palette.foreground.copy(alpha = librarySecondaryAlpha),
        outlineVariant = if (systemDark) Color(0xFF333333) else palette.foreground.copy(alpha = 0.16f),
        primaryContainer = palette.accent.copy(alpha = 0.18f),
        onPrimaryContainer = palette.foreground,
        secondaryContainer = palette.accent.copy(alpha = 0.18f),
        onSecondaryContainer = palette.foreground
    )
    val hostActivity = remember(context) { context.readestLibraryHostActivity() }
    SideEffect {
        hostActivity?.window?.let { window ->
            // The library draws its own background behind the status-bar inset.
            // Keep the Android bar transparent so returning from reading cannot leave a color strip.
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val lightBars = colors.background.luminance() > .5f
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }
    // Soft theme-relative surfaces: no unrelated charcoal block on pale reading themes.
    val searchSurface = if (systemDark) Color(0xFF242424) else palette.foreground.copy(
        alpha = if (palette.background.luminance() > .5f) .055f else .12f
    ).compositeOver(palette.background)
    val importSurface = if (systemDark) Color(0xFF242424) else palette.accent.copy(alpha = .15f).compositeOver(palette.background)
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("最近阅读") }
    var sortMenu by remember { mutableStateOf(false) }
    var activeGroup by remember { mutableStateOf<String?>(null) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingRemoval by remember { mutableStateOf<List<ReadestBook>>(emptyList()) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var coverSource by remember { mutableStateOf<Bitmap?>(null) }
    var renameTarget by remember { mutableStateOf<ReadestBook?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }

    fun persistSelectedCover(bitmap: Bitmap) {
        runCatching {
            val directory = File(context.filesDir, "readest_covers").apply { mkdirs() }
            val target = File(directory, "cover_${UUID.randomUUID()}.jpg")
            target.outputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) { "封面图片保存失败" }
            }
            onUpdateBooks(books.map { book ->
                if (book.uri in selectedUris) book.copy(coverPath = target.absolutePath) else book
            })
        }.onFailure {
            android.widget.Toast.makeText(context, it.message ?: "封面替换失败", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        val scale = minOf(1f, 2048f / width, 3072f / height)
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1)
                        )
                        decoder.isMutableRequired = true
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    } ?: error("无法打开所选图片，请重新选择")
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "所选文件不是有效图片" }
                    var sampleSize = 1
                    while (bounds.outWidth / sampleSize > 2048 || bounds.outHeight / sampleSize > 3072) {
                        sampleSize *= 2
                    }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(
                            stream, null, BitmapFactory.Options().apply {
                                inSampleSize = sampleSize
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                            }
                        )
                    } ?: error("图片解码失败，请更换图片后重试")
                } ?: error("图片解码失败，请选择 JPG、PNG 或 WebP 图片")
                coverSource = if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, true)
                } else if (bitmap.isMutable) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, true)
            }.onFailure {
                android.widget.Toast.makeText(
                    context, it.message ?: "读取图片失败，请重新选择",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    val selectionMode = selectedUris.isNotEmpty()

    // Consume Back one layer at a time inside the library. The parent page may
    // leave the Readest area only after every local layer has been dismissed.
    BackHandler(
        enabled = sortMenu || showGroupDialog || pendingRemoval.isNotEmpty() ||
            coverSource != null || selectionMode || activeGroup != null
    ) {
        when {
            sortMenu -> sortMenu = false
            coverSource != null -> coverSource = null
            showGroupDialog -> {
                showGroupDialog = false
                newGroupName = ""
            }
            pendingRemoval.isNotEmpty() -> pendingRemoval = emptyList()
            selectionMode -> selectedUris = emptySet()
            activeGroup != null -> activeGroup = null
        }
    }

    val filtered = remember(books, query, sortMode, recordEntries) {
        books.filter { book ->
            query.isBlank() || book.title.contains(query.trim(), true) ||
                book.format.contains(query.trim(), true) ||
                (recordKind != null && recordEntries.firstOrNull { it.id == book.uri }?.let { entry ->
                    entry.subtitle.contains(query.trim(), true) || entry.preview.contains(query.trim(), true) || entry.payload.contains(query.trim(), true)
                } == true)
        }.let { matching ->
            when (sortMode) {
                "最近添加" -> matching.sortedWith(compareByDescending<ReadestBook> { it.pinned }.thenByDescending { it.addedAt })
                "书名 A–Z" -> matching.sortedWith(compareByDescending<ReadestBook> { it.pinned }.thenBy { it.title.trim().lowercase() })
                else -> matching.sortedWith(compareByDescending<ReadestBook> { it.pinned }.thenByDescending {
                    it.lastOpenedAt.takeIf { time -> time > 0L } ?: it.addedAt
                })
            }
        }
    }
    val selectedBooks = remember(books, selectedUris) { books.filter { it.uri in selectedUris } }
    val existingGroups = remember(books, additionalGroups) {
        (books.map { it.group } + additionalGroups).filter { it.isNotBlank() }.distinct().sorted()
    }
    val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.uri in selectedUris }

    MaterialTheme(colorScheme = colors) {
    Column(
        Modifier.fillMaxSize().background(colors.background)
            .drawBehind {
                val alpha = paperOpacity.coerceIn(0f, 1f) * if (systemDark) 0f else 0.055f
                val textureColor = palette.foreground.copy(alpha = alpha)
                when (paperTexture) {
                    "none" -> Unit
                    "linen" -> {
                        val step = 12.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawLine(textureColor, Offset(x, 0f), Offset(x, size.height), 0.6f)
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(textureColor, Offset(0f, y), Offset(size.width, y), 0.6f)
                            y += step
                        }
                    }
                    "sand", "rough", "concrete", "readest-sand", "readest-concrete" -> {
                        val step = 13.dp.toPx()
                        var y = 0f
                        while (y < size.height) {
                            var x = 0f
                            while (x < size.width) {
                                drawCircle(textureColor, radius = 0.55.dp.toPx(), center = Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    else -> {
                        val step = 18.dp.toPx()
                        var offset = -size.height
                        while (offset < size.width) {
                            drawLine(textureColor, Offset(offset, 0f), Offset(offset + size.height, size.height), 0.45f)
                            offset += step
                        }
                    }
                }
            }
            .statusBarsPadding()
    ) {
        // WeRead bookshelf search strip: rounded search field with a separate bookstore action.
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp)
                .height(48.dp).clip(RoundedCornerShape(28.dp))
                .background(searchSurface),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 15.dp).size(21.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontSize = 15.sp),
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text(searchHint, color = colors.onSurfaceVariant, fontSize = 15.sp)
                        inner()
                    }
                }
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Outlined.Close, "清除搜索", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight(.58f).background(colors.outlineVariant))
            TextButton(
                onClick = onOpenOfficial,
                contentPadding = PaddingValues(horizontal = 17.dp, vertical = 0.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)
            ) {
                Text("拾万句", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (books.isNotEmpty() && selectionMode) {
            Row(
                Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedUris = emptySet() }) {
                    Icon(Icons.Outlined.Close, "退出选择", tint = colors.onSurfaceVariant)
                }
                Text("已选择 ${selectedUris.size} 本", Modifier.weight(1f),
                    fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                TextButton(onClick = {
                    selectedUris = if (allFilteredSelected) selectedUris - filtered.map { it.uri }.toSet()
                    else selectedUris + filtered.map { it.uri }.toSet()
                }) { Text(if (allFilteredSelected) "取消全选" else "全选") }
            }
        } else if (books.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().height(54.dp).padding(start = 18.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(activeGroup ?: libraryTitle, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface, letterSpacing = (-.4).sp)
                if (recordKind == null) {
                    if (activeGroup == null) {
                        TextButton(onClick = onImport, modifier = Modifier.width(68.dp).height(36.dp),
                            contentPadding = PaddingValues(horizontal = 0.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                            Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(addLabel, fontSize = 13.sp)
                        }
                    }
                    TextButton(onClick = {
                        val targets = if (activeGroup == null) filtered else filtered.filter { it.group == activeGroup }
                        if (targets.isNotEmpty()) selectedUris = targets.map { it.uri }.toSet()
                    }, modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 6.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)) {
                        Icon(Icons.Outlined.CheckCircleOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("选择", fontSize = 13.sp)
                    }
                }
                Box {
                    IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.Sort, "排序", tint = colors.onSurfaceVariant.copy(alpha = 0.78f), modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(
                        expanded = sortMenu,
                        onDismissRequest = { sortMenu = false },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = readestChromeSurfaceColor(
                            colors.background,
                            colors.background.luminance() < .5f
                        ),
                        tonalElevation = 3.dp,
                        shadowElevation = 8.dp
                    ) {
                        listOf("最近阅读", "最近添加", "书名 A–Z").forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                leadingIcon = {
                                    if (sortMode == option) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                                },
                                onClick = { sortMode = option; sortMenu = false }
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty() && !(recordKind != null && query.isBlank())) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = emptyIcon,
                    contentDescription = null,
                    modifier = Modifier.size(58.dp),
                    tint = palette.foreground.copy(alpha = emptyIconAlpha)
                )
                Spacer(Modifier.height(16.dp))
                Text(if (books.isEmpty()) emptyTitle else "没有找到相关${if (recordKind == null) "书籍" else "记录"}",
                    fontSize = if (books.isEmpty()) 24.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text(
                    if (books.isEmpty()) emptySubtitle
                    else "试试其他书名或文件格式。",
                    Modifier.padding(top = 8.dp), color = colors.onSurfaceVariant, fontSize = 13.sp
                )
                if (books.isEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    FilledTonalButton(
                        onClick = onImport,
                        modifier = Modifier.width(140.dp).height(44.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = importSurface,
                            contentColor = colors.onSurface
                        )
                    ) {
                        Text("导入", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            val visibleBooks = if (activeGroup == null) filtered else filtered.filter { it.group == activeGroup }
            val folderNames = if (activeGroup == null) {
                filtered.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
            } else emptyList()
            val gridState = rememberLazyGridState()
            LaunchedEffect(initialTargetUri, filtered, activeGroup) {
                val targetId = initialTargetUri ?: return@LaunchedEffect
                val target = books.firstOrNull { it.uri == targetId } ?: return@LaunchedEffect
                if (target.group.isNotBlank() && activeGroup != target.group) {
                    activeGroup = target.group
                    return@LaunchedEffect
                }
                if (target.group.isBlank() && activeGroup != null) {
                    activeGroup = null
                    return@LaunchedEffect
                }
                val targetIndex = if (activeGroup != null) {
                    visibleBooks.indexOfFirst { it.uri == targetId }
                } else {
                    val ungroupedIndex = visibleBooks.filter { it.group.isBlank() }.indexOfFirst { it.uri == targetId }
                    if (ungroupedIndex >= 0) 1 + folderNames.size + ungroupedIndex else -1
                }
                if (targetIndex >= 0) gridState.animateScrollToItem(targetIndex)
            }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 7.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (recordKind != null && activeGroup == null) {
                    item(key = "record-add:$recordKind") {
                        RecordLibraryAddCard(title = addLabel, onClick = onImport, containerColor = searchSurface)
                    }
                }

                // Folders are first-class grid items: one folder occupies exactly one book-cover cell.
                folderNames.forEach { groupName ->
                    val folderBooks = filtered.filter { it.group == groupName }
                    item(key = "readest-folder:$groupName") {
                        ReadestGroupFolderItem(
                            groupName = groupName,
                            books = folderBooks,
                            selectionMode = selectionMode,
                            selected = folderBooks.isNotEmpty() && folderBooks.all { it.uri in selectedUris },
                            onClick = {
                                if (selectionMode) {
                                    val uris = folderBooks.map { it.uri }.toSet()
                                    selectedUris = if (folderBooks.all { it.uri in selectedUris }) selectedUris - uris
                                    else selectedUris + uris
                                } else activeGroup = groupName
                            },
                            onLongClick = { selectedUris = selectedUris + folderBooks.map { it.uri } }
                        )
                    }
                }
                gridItems(visibleBooks.filter { it.group.isBlank() || activeGroup != null }, key = { it.uri }) { book ->
                    ReadestWeReadGridBookItem(
                        book = book,
                        selected = book.uri in selectedUris,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) selectedUris =
                                if (book.uri in selectedUris) selectedUris - book.uri else selectedUris + book.uri
                            else onOpen(book)
                        },
                        onLongClick = { selectedUris = selectedUris + book.uri }
                    )
                }
            }
        }

        if (selectionMode) {
            Surface(color = colors.surface, shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RecordManagementAction(
                        icon = "cover", label = "封面", enabled = selectedBooks.isNotEmpty(),
                        onClick = { coverPicker.launch("image/*") }, modifier = Modifier.weight(1f)
                    )
                    RecordManagementAction(
                        icon = "pin", label = if (selectedBooks.isNotEmpty() && selectedBooks.all { it.pinned }) "取消置顶" else "置顶",
                        enabled = selectedBooks.isNotEmpty(),
                        onClick = {
                            val pin = selectedBooks.any { !it.pinned }
                            onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(pinned = pin) else it })
                            selectedUris = emptySet()
                        }, modifier = Modifier.weight(1f)
                    )
                    RecordManagementAction(
                        icon = "group", label = "分组", enabled = selectedBooks.isNotEmpty(),
                        onClick = { showGroupDialog = true }, modifier = Modifier.weight(1f)
                    )
                    RecordManagementAction(
                        icon = "rename", label = "重命名", enabled = selectedBooks.size == 1,
                        onClick = { renameTarget = selectedBooks.singleOrNull(); renameValue = renameTarget?.title.orEmpty(); renameError = null },
                        modifier = Modifier.weight(1f)
                    )
                    RecordManagementAction(
                        icon = "delete", label = "删除", enabled = selectedBooks.isNotEmpty(),
                        onClick = { pendingRemoval = selectedBooks }, modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null; renameError = null },
            title = { Text(when (recordKind) {
                "article" -> "重命名文章"
                "text" -> "重命名文案"
                "image" -> "重命名作图记录"
                else -> "重命名书籍"
            }) },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameValue,
                        onValueChange = { renameValue = it; renameError = null },
                        singleLine = true,
                        label = { Text("名称") },
                        isError = renameError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    renameError?.let { Text(it, color = colors.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val title = renameValue.trim()
                    when {
                        title.isBlank() -> renameError = "请输入名称"
                        books.any { it.uri != renameTarget?.uri && it.title.trim() == title } -> renameError = "已存在同名记录"
                        else -> {
                            onUpdateBooks(books.map { if (it.uri == renameTarget?.uri) it.copy(title = title) else it })
                            renameTarget = null
                            renameError = null
                            selectedUris = emptySet()
                        }
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null; renameError = null }) { Text("取消") } }
        )
    }

    if (coverSource != null) {
        Dialog(
            onDismissRequest = { coverSource = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize()) {
                XingtuV4CropEditor(
                    source = coverSource!!,
                    coverAspectRatio = 0.69f,
                    onCancel = { coverSource = null },
                    onConfirm = { cropped ->
                        persistSelectedCover(cropped)
                        coverSource = null
                    }
                )
            }
        }
    }

    MaterialTheme(colorScheme = colors) {
    if (showGroupDialog) {
        AlertDialog(
            onDismissRequest = { showGroupDialog = false; newGroupName = "" },
            containerColor = colors.surface.copy(alpha = if (systemDark) .98f else .96f),
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            tonalElevation = 4.dp,
            shape = RoundedCornerShape(24.dp),
            title = { Text("移动到分组", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Keep the existing groups in a compact, independently scrollable list.
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 224.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        existingGroups.forEach { groupName ->
                            val isCurrentGroup = selectedBooks.all { it.group == groupName }
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrentGroup) colors.primary.copy(alpha = .10f) else Color.Transparent)
                                    .clickable {
                                        onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(group = groupName) else it })
                                        selectedUris = emptySet()
                                        showGroupDialog = false
                                        newGroupName = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.FolderOpen, null, tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(groupName, Modifier.weight(1f), color = colors.onSurface,
                                    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (isCurrentGroup) {
                                    Icon(Icons.Outlined.Check, null, tint = colors.primary,
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = { newGroupName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("新建分组名称") },
                        leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceVariant.copy(alpha = .28f),
                            unfocusedContainerColor = colors.surfaceVariant.copy(alpha = .20f),
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant.copy(alpha = .65f)
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = newGroupName.isNotBlank(), onClick = {
                    val name = newGroupName.trim().take(24)
                    onUpdateBooks(books.map { if (it.uri in selectedUris) it.copy(group = name) else it })
                    selectedUris = emptySet()
                    showGroupDialog = false
                    newGroupName = ""
                }) { Text("新建并移动") }
            },
            dismissButton = { TextButton(onClick = { showGroupDialog = false; newGroupName = "" }) { Text("取消") } }
        )
    }

    if (pendingRemoval.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingRemoval = emptyList() },
            containerColor = colors.surface.copy(alpha = if (systemDark) .98f else .96f),
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            tonalElevation = 4.dp,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (pendingRemoval.size == 1) "移除这本书？" else "批量移除书籍？") },
            text = {
                Text(if (pendingRemoval.size == 1) "“${pendingRemoval.first().title}”将从阅读列表移除，原始文件不会删除。"
                    else "将从阅读列表移除 ${pendingRemoval.size} 本书，原始文件不会删除。")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval.forEach(onRemove)
                    selectedUris = selectedUris - pendingRemoval.map { it.uri }.toSet()
                    pendingRemoval = emptyList()
                }, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) { Text("确认移除") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = emptyList() }) { Text("取消") } }
        )
    }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadestGroupFolderItem(
    groupName: String,
    books: List<ReadestBook>,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val selectionBaseColor = MaterialTheme.colorScheme.primary
    val selectedAccent = remember(selectionBaseColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(selectionBaseColor.toArgb(), hsv)
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.92f, 0.96f)))
    }
    Column(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(.69f)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = .18f)
                        .compositeOver(MaterialTheme.colorScheme.background)
                )
                .border(
                    if (selected) 2.dp else 0.6.dp,
                    if (selected) selectedAccent else MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(2.dp)
                )
                .padding(8.dp)
        ) {
            // Folder artwork is a fixed 2 × 2 cover grid, matching the
            // bookshelf group treatment. Empty cells stay transparent.
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(2) { rowIndex ->
                    Row(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        repeat(2) { columnIndex ->
                            val preview = books.getOrNull(rowIndex * 2 + columnIndex)
                            if (preview != null) {
                                ReadestBookCover(
                                    preview,
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                            } else {
                                Spacer(Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
            }
            if (selectionMode && selected) {
                Surface(
                    Modifier.align(Alignment.TopEnd).padding(2.dp).size(22.dp),
                    shape = RoundedCornerShape(50),
                    color = selectedAccent
                ) {
                    Icon(Icons.Outlined.Check, "已选择分组", tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(3.dp))
                }
            }
        }
        Text(groupName, Modifier.fillMaxWidth().padding(top = 7.dp), fontSize = 13.sp,
            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadestWeReadGridBookItem(
    book: ReadestBook,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box {
            ReadestBookCover(book, Modifier.fillMaxWidth().aspectRatio(.69f), selected)
            if (book.pinned && !selectionMode) {
                val pinTint = remember(book.coverPath, book.title) {
                    val targetAspect = .69f
                    val source = if (book.coverPath.isBlank()) null else runCatching {
                        BitmapFactory.decodeFile(book.coverPath, BitmapFactory.Options().apply { inSampleSize = 3 })
                    }.getOrNull()
                    val background = if (source != null && !source.isRecycled && source.width > 0 && source.height > 0) {
                        val sourceAspect = source.width.toFloat() / source.height
                        val visibleLeft: Float
                        val visibleTop: Float
                        val visibleWidth: Float
                        val visibleHeight: Float
                        if (sourceAspect > targetAspect) {
                            visibleWidth = source.height * targetAspect
                            visibleLeft = (source.width - visibleWidth) / 2f
                            visibleTop = 0f
                            visibleHeight = source.height.toFloat()
                        } else {
                            visibleLeft = 0f
                            visibleWidth = source.width.toFloat()
                            visibleHeight = source.width / targetAspect
                            visibleTop = (source.height - visibleHeight) / 2f
                        }
                        // Sample a small patch beneath the pin itself, not the page/theme color.
                        val centerX = visibleLeft + visibleWidth * .92f
                        val centerY = visibleTop + visibleHeight * .08f
                        var red = 0L
                        var green = 0L
                        var blue = 0L
                        var count = 0
                        for (dy in -2..2) for (dx in -2..2) {
                            val x = (centerX + dx * (visibleWidth * .004f)).toInt().coerceIn(0, source.width - 1)
                            val y = (centerY + dy * (visibleHeight * .004f)).toInt().coerceIn(0, source.height - 1)
                            val pixel = source.getPixel(x, y)
                            red += android.graphics.Color.red(pixel)
                            green += android.graphics.Color.green(pixel)
                            blue += android.graphics.Color.blue(pixel)
                            count++
                        }
                        source.recycle()
                        Color(
                            red.toFloat() / count / 255f,
                            green.toFloat() / count / 255f,
                            blue.toFloat() / count / 255f
                        )
                    } else {
                        // The no-cover artwork uses a light/base/dark diagonal gradient;
                        // the pin sits near the upper-right, where the gradient is close to base.
                        val palette = listOf(Color(0xFF579BCB), Color(0xFF55A98D), Color(0xFFE58A78), Color(0xFF8D83C8), Color(0xFF56A9B3), Color(0xFFD5A84F), Color(0xFFD77FA0), Color(0xFF718FD0))
                        palette[book.title.hashCode().ushr(1) % palette.size]
                    }
                    if (background.luminance() >= .5f) Color(0xFF171717) else Color.White
                }
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = "已置顶",
                    tint = pinTint,
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp)
                )
            }
        }
        Text(book.title, Modifier.fillMaxWidth().padding(top = 7.dp), fontSize = 13.sp,
            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        if (book.author.isNotBlank()) {
            Text(book.author, Modifier.fillMaxWidth().padding(top = 2.dp), fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ReadestBookCover(book: ReadestBook, modifier: Modifier = Modifier, selected: Boolean = false) {
    val selectionBaseColor = MaterialTheme.colorScheme.primary
    val selectedAccent = remember(selectionBaseColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(selectionBaseColor.toArgb(), hsv)
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.92f, 0.96f)))
    }
    val actualCover = remember(book.coverPath) {
        if (book.coverPath.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(
                book.coverPath,
                BitmapFactory.Options().apply { inSampleSize = 3 }
            )?.asImageBitmap()
        }.getOrNull()
    }
    // Clean, lively cover colors: avoid muddy grey-brown undertones.
    val palette = listOf(
        Color(0xFF579BCB), Color(0xFF55A98D), Color(0xFFE58A78),
        Color(0xFF8D83C8), Color(0xFF56A9B3), Color(0xFFD5A84F),
        Color(0xFFD77FA0), Color(0xFF718FD0)
    )
    val base = palette[(book.title.hashCode().ushr(1) % palette.size)]
    val dark = base.copy(red = base.red * .62f, green = base.green * .62f, blue = base.blue * .62f)
    val light = base.copy(red = (base.red + 1f) / 2f, green = (base.green + 1f) / 2f, blue = (base.blue + 1f) / 2f)
    Box(
        modifier.clip(RoundedCornerShape(2.dp))
            .background(Brush.linearGradient(listOf(light, base, dark)))
            .border(if (selected) 2.dp else 0.6.dp,
                if (selected) selectedAccent else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(2.dp))
    ) {
        if (actualCover != null) {
            Image(actualCover, contentDescription = "《${book.title}》封面",
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            // Only create typographic artwork when the imported file has no embedded cover.
            Box(Modifier.fillMaxWidth(.72f).height(1.dp).align(Alignment.TopCenter).padding(top = 12.dp)
                .background(Color.White.copy(alpha = .42f)))
            Column(
                Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(book.format.uppercase(), color = Color.White.copy(alpha = .78f),
                    fontSize = 7.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text(book.title, color = Color.White, fontSize = 13.sp, lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 5, overflow = TextOverflow.Ellipsis)
                Column {
                    Box(Modifier.fillMaxWidth(.45f).height(2.dp).background(Color.White.copy(alpha = .7f)))
                    Text("READING EDITION", Modifier.padding(top = 5.dp),
                        color = Color.White.copy(alpha = .7f), fontSize = 5.sp, letterSpacing = .6.sp)
                }
            }
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(selectedAccent.copy(alpha = .16f)), contentAlignment = Alignment.TopEnd) {
                Surface(Modifier.padding(6.dp).size(22.dp), shape = RoundedCornerShape(50),
                    color = selectedAccent) {
                    Icon(Icons.Outlined.Check, "已选择", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(3.dp))
                }
            }
        }
    }
}

private fun Color.luminanceForLibrary(): Float =
    .2126f * red + .7152f * green + .0722f * blue


private fun Context.readestLibraryHostActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
