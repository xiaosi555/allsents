package com.shiwanju.app.ui

import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Global UI line-icon system.
 * 24x24 viewport; visible geometry stays inside 3..21; 1.5dp round stroke.
 * Geometry uses only move/line/horizontal/vertical/arc/close commands.
 * Color is supplied by the caller so selected states only change tint.
 */
object AppLineIcons {
    private val paths = mapOf(
        "file-pdf" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8.5 12H10A1.5 1.5 0 0 1 10 15H8.5V12Z", "M8.5 15V18", "M12 18L13.5 12L15 18", "M12.5 16H14.5", "M16 12H18", "M16 12V18"),
        "file-word" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8 12L9.5 18L12 14L14.5 18L16 12"),
        "file-excel" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M9 12L15 18", "M15 12L9 18", "M8 15H16"),
        "file-image" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8 16L10.5 13L12.5 15L14.5 12L17 16", "M9 10H9.1"),
        "file-markdown" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8 17V12L10.5 15L13 12V17", "M15 15L17 13", "M17 13V17"),
        "file-ppt" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8 17V12H12A2 2 0 0 1 12 16H8", "M14 12H17V18", "M14 15H17"),
        "file-txt" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M8 12H16", "M8 15H16", "M8 18H14"),
        "file-code" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M10 12L8 14L10 16", "M14 12L16 14L14 16", "M13 11L11 17"),
        "file-pdf-merge" to listOf("M6 3.5H14L19 8V20.5H6Z", "M14 3.5V8H19", "M9 12V17", "M7 14.5H11", "M15 12V17", "M13 14.5H17", "M11 14.5H13"),
        // Conversion hub: dedicated monochrome symbols, all share the 24dp / 1.5dp line system.
        "convert-pdf" to listOf("M5 4H19V20H5Z", "M8 15V8H10A2 2 0 0 1 10 12H8", "M13 8H17", "M13 12H16", "M13 16H17"),
        "convert-word" to listOf("M3.5 5L6.5 19L10 10L13.5 19L16.5 5", "M19 7V17", "M16.5 7H21", "M16.5 17H21"),
        "convert-excel" to listOf("M4 4H20V20H4Z", "M9.3 4V20", "M14.7 4V20", "M4 9.3H20", "M4 14.7H20"),
        "convert-pdf-image" to listOf("M3.5 5H20.5V19H3.5Z", "M4 16L9 11L12 14L15 11L20 16", "M9 8.5H9.1"),
        "convert-markdown" to listOf("M3.5 18V6L8.5 12L13.5 6V18", "M18 6V19", "M15 16L18 19L21 16"),
        "manage-pdf" to listOf("M4 7H15", "M4 12H15", "M4 17H12", "M17 8V19", "M14.5 16.5L17 19L19.5 16.5"),
        "convert-ppt" to listOf("M4 4H20V15H4Z", "M12 15V20", "M8 20H16", "M7 11L10 8L13 10L17 6"),
        "convert-text" to listOf("M4 6H20", "M4 12H20", "M4 18H15"),
        "convert-csv" to listOf("M4 4H20V20H4Z", "M9.3 4V20", "M14.7 4V20", "M4 9.3H20", "M4 14.7H20"),
        "convert-html" to listOf("M8 5L3.5 12L8 19", "M16 5L20.5 12L16 19", "M14 4L10 20"),
        "convert-json" to listOf("M8 4C5 4 5 6 5 9V10C5 12 4 12 3.5 12C4 12 5 12 5 14V15C5 18 5 20 8 20", "M16 4C19 4 19 6 19 9V10C19 12 20 12 20.5 12C20 12 19 12 19 14V15C19 18 19 20 16 20"),
        "convert-xml" to listOf("M8 5L3.5 12L8 19", "M16 5L20.5 12L16 19", "M12 4V20"),
        "convert-image-pdf" to listOf("M4 5H15V14H4Z", "M5 12L8 9L10 11L12 9L14 11", "M7 7H7.1", "M17 9H20V19H8V16"),
        "convert-word-text" to listOf("M4 6H20", "M4 12H20", "M4 18H15"),
        "undo" to listOf("M8 8A7 7 0 1 1 6 15", "M4 8H8V4"),
        "redo" to listOf("M16 8A7 7 0 1 0 18 15", "M20 8H16V4"),
        "search" to listOf("M10.5 4.5A6 6 0 1 0 10.5 16.5A6 6 0 1 0 10.5 4.5Z", "M15 15L20 20"),
        "text" to listOf("M4 6V4H20V6", "M12 4V20", "M8 20H16"),
        "article" to listOf("M5 4H16L19 7V20H5Z", "M16 4V7H19", "M8 11H16", "M8 14.5H16", "M8 18H13"),
        "edit" to listOf("M4 5H13", "M4 9H11", "M4 13H10", "M4 17H9", "M13.5 17.5L19.5 11.5L17 9L11 15L10.5 18Z"),
        "book" to listOf("M12 6A9 9 0 0 0 4 5V19A9 9 0 0 1 12 20", "M12 6A9 9 0 0 1 20 5V19A9 9 0 0 0 12 20", "M12 6V20"),
        "swap" to listOf("M4 8H19", "M15 4L19 8L15 12", "M20 16H5", "M9 12L5 16L9 20"),
        "photo" to listOf("M4 7H16V19H4Z", "M8 7V4H20V16H16", "M6 16L9.5 12L12 15L14 12.5L16 15"),
        "grid" to listOf("M4 4H20V20H4Z", "M12 4V20", "M4 12H20"),
        "quilt" to listOf("M4 4H20V20H4Z", "M12 4V20", "M4 12H20", "M8 4V12", "M16 12V20"),
        "dashboard" to listOf("M4 4H20V20H4Z", "M4 10H20", "M10 4V10", "M15 10V20"),
        "house-selected" to listOf("M12 3.5L3.5 11H5.5V20.5H18.5V11H20.5Z M10 20.5V14H14V20.5Z"),
        "account-selected" to listOf("M12 4A4 4 0 1 0 12 12A4 4 0 1 0 12 4Z", "M4 20A8 5 0 0 1 20 20Z"),
        "apps" to listOf("M4 4H9V9H4Z", "M15 4H20V9H15Z", "M4 15H9V20H4Z", "M15 15H20V20H15Z"),
        "sparkle" to listOf("M12 4L14 10L20 12L14 14L12 20L10 14L4 12L10 10Z"),
        "layers" to listOf("M12 4L20 8L12 12L4 8Z", "M4 12L12 16L20 12", "M4 16L12 20L20 16"),
        "more" to listOf("M5 12A1 1 0 1 0 5 12.1Z", "M12 12A1 1 0 1 0 12 12.1Z", "M19 12A1 1 0 1 0 19 12.1Z"),
        "house" to listOf("M4 11L12 4L20 11", "M6 10V20H18V10", "M10 20V14H14V20"),
        "account" to listOf("M12 4A4 4 0 1 0 12 12A4 4 0 1 0 12 4Z", "M4.5 20A7.5 5 0 0 1 19.5 20"),
        "wechat" to listOf("M10 14A6.5 4.5 0 1 0 10 5A6.5 4.5 0 1 0 10 14Z", "M7 13L6 17L10 15", "M14 20A6 4.5 0 1 0 14 11A6 4.5 0 1 0 14 20Z", "M18 18L19 21L15 19"),
        "back" to listOf("M19 12H5", "M11 6L5 12L11 18"),
        "close" to listOf("M5 5L19 19", "M19 5L5 19"),
        "check" to listOf("M4 12L9 17L20 6"),
        "plus" to listOf("M12 4V20", "M4 12H20"),
        "minus" to listOf("M4 12H20"),
        "chevron-left" to listOf("M15 5L8 12L15 19"),
        "chevron-right" to listOf("M9 5L16 12L9 19"),
        "chevron-down" to listOf("M5 9L12 16L19 9"),
        "chevron-up" to listOf("M5 15L12 8L19 15"),
        "menu" to listOf("M4 6H20", "M4 12H20", "M4 18H20"),
        "bookmark" to listOf("M6 4H18V20L12 16L6 20Z"),
        "bookmark-outline" to listOf("M6 4H18V20L12 16L6 20Z"),
        "list" to listOf("M9 5H20", "M9 12H20", "M9 19H20", "M4 5H4.1", "M4 12H4.1", "M4 19H4.1"),
        "note" to listOf("M5 4H19V16L14 20H5Z", "M14 20V16H19", "M8 9H16", "M8 12H15"),
        "palette" to listOf("M12 4A8 8 0 1 0 20 12H16A2 2 0 0 1 14 10V9A5 5 0 0 0 12 4Z", "M8 10A1 1 0 1 0 8 10.1Z", "M12 7A1 1 0 1 0 12 7.1Z"),
        "tune" to listOf("M4 6H20", "M4 12H20", "M4 18H20", "M8 4V8", "M15 10V14", "M10 16V20"),
        "headphones" to listOf("M4 13V11A8 8 0 0 1 20 11V13", "M4 13H7V19H5A1 1 0 0 1 4 18Z", "M20 13H17V19H19A1 1 0 0 0 20 18Z"),
        "info" to listOf("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4Z", "M12 11V16", "M12 8H12.1"),
        "play" to listOf("M8 5L19 12L8 19Z"),
        "pause" to listOf("M7 5H10V19H7Z", "M14 5H17V19H14Z"),
        "stop" to listOf("M6 6H18V18H6Z"),
        "timer" to listOf("M9 4H15", "M12 4V6", "M18 8L20 6", "M12 8V13L16 15", "M19 13A7 7 0 1 0 5 13A7 7 0 1 0 19 13Z"),
        "previous" to listOf("M6 5V19", "M19 6L9 12L19 18Z"),
        "next" to listOf("M18 5V19", "M5 6L15 12L5 18Z"),
        "first-page" to listOf("M5 5V19", "M19 6L9 12L19 18Z"),
        "delete" to listOf("M5 7H19", "M9 7V4H15V7", "M7 7L8 20H16L17 7", "M10 10V17", "M14 10V17"),
        "sort" to listOf("M7 5V19", "M4 8L7 5L10 8", "M17 19V5", "M14 16L17 19L20 16"),
        "filter" to listOf("M4 5H20L14 12V19L10 17V12Z"),
        "refresh" to listOf("M19 8A7 7 0 0 0 6 6L4 8", "M4 4V8H8", "M5 16A7 7 0 0 0 18 18L20 16", "M20 20V16H16"),
        "download" to listOf("M12 4V15", "M7 10L12 15L17 10", "M5 19H19"),
        "upload" to listOf("M12 16V5", "M7 10L12 5L17 10", "M5 19H19"),
        "share" to listOf("M7 12L17 6", "M7 12L17 18", "M6 12A2 2 0 1 0 6 12.1Z", "M18 5A2 2 0 1 0 18 5.1Z", "M18 19A2 2 0 1 0 18 19.1Z"),
        "heart" to listOf("M20 8.5C20 14 12 19 12 19S4 14 4 8.5A4.5 4.5 0 0 1 12 5.5A4.5 4.5 0 0 1 20 8.5Z"),
        "star" to listOf("M12 4L14.5 9.2L20 10L16 14L17 20L12 17.2L7 20L8 14L4 10L9.5 9.2Z"),
        // 醒图装饰：简洁直线型工具图标
        "paintbrush" to listOf("M5 19L8 13L16 5L19 8L11 16Z", "M8 13L11 16", "M16 5L19 8"),
        "paintbrush-vertical" to listOf("M9 4H15V13L12 16L9 13Z", "M12 16V21", "M9 7H15"),
        "pen-line" to listOf("M5 19L8 18L19 7L16 4L5 15Z", "M14 6L18 10", "M4 20H10"),
        "crayon" to listOf("M7 4H17V20H7Z", "M7 8H17", "M7 16H17"),
        "lightbulb" to listOf("M9 18H15", "M10 21H14", "M8 14A6 6 0 1 1 16 14L15 17H9Z", "M12 6V10"),
        "highlighter" to listOf("M4 16L14 6L18 10L8 20H4Z", "M14 6L18 10", "M4 20H20"),
        "marker" to listOf("M6 17L15 8L19 12L10 21H6Z", "M15 8L17 6L21 10L19 12", "M6 17L10 21"),
        "pencil" to listOf("M4 20L8 19L19 8L16 5L5 16Z", "M14 7L17 10"),
        "brush" to listOf("M5 19L9 15L16 5L19 8L12 17L8 20Z", "M5 19L4 21"),
        "cloud" to listOf("M6 18H18A3 3 0 0 0 18 12A6 6 0 0 0 7 10A4 4 0 0 0 6 18Z"),
        "spray" to listOf("M8 9H17V20H8Z", "M10 9V5H16", "M16 5L20 3", "M19 8H21", "M20 12H22"),
        "rainbow" to listOf("M4 18A8 8 0 0 1 20 18", "M7 18A5 5 0 0 1 17 18", "M10 18A2 2 0 0 1 14 18"),
        "flower" to listOf("M12 12V4", "M12 12L19 8", "M12 12L19 16", "M12 12V20", "M12 12L5 16", "M12 12L5 8", "M10 12A2 2 0 1 0 14 12A2 2 0 1 0 10 12Z"),
        "leaf" to listOf("M5 19C5 9 12 4 20 4C20 12 15 19 5 19Z", "M5 19L16 8"),
        "eraser" to listOf("M5 15L13 7L20 14L13 21H8Z", "M11 9L18 16"),
        "circle-dot" to listOf("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4Z", "M12 10A2 2 0 1 0 12 14A2 2 0 1 0 12 10Z"),
        "focus" to listOf("M4 9V4H9", "M15 4H20V9", "M20 15V20H15", "M9 20H4V15"),
        "doodle-arrow" to listOf("M5 19L19 5", "M9 5H19V15"),
        "doodle-rectangle" to listOf("M5 6H19V18H5Z"),
        "doodle-circle" to listOf("M12 5A7 7 0 1 0 12 19A7 7 0 1 0 12 5Z"),
        "number" to listOf("M8 4L6 20", "M18 4L16 20", "M4 9H20", "M3 15H19"),
        "dashed" to listOf("M4 12H8", "M11 12H13", "M16 12H20"),
        "zap" to listOf("M13 3L5 13H11L10 21L19 10H13Z"),
        "ratio-original" to listOf("M5 8V5H8", "M16 5H19V8", "M19 16V19H16", "M8 19H5V16"),
        "ratio-square" to listOf("M5 5H19V19H5Z"),
        "ratio-portrait" to listOf("M7 4H17V20H7Z"),
        "ratio-landscape" to listOf("M4 7H20V17H4Z"),
        "ratio-1x1" to listOf("M5 5H19V19H5Z"),
        "ratio-3x4" to listOf("M6 4H18V20H6Z"),
        "ratio-4x3" to listOf("M4 6H20V18H4Z"),
        "ratio-4x5" to listOf("M5.5 4H18.5V20H5.5Z"),
        "ratio-9x16" to listOf("M7.5 4H16.5V20H7.5Z"),
        "ratio-16x9" to listOf("M4 7.5H20V16.5H4Z"),
        "ratio-2x3" to listOf("M6.5 4H17.5V20H6.5Z"),
        "ratio-3x2" to listOf("M4 6.5H20V17.5H4Z"),
        "clock" to listOf("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4Z", "M12 8V12L16 14"),
        "font" to listOf("M4 19L10 5H14L20 19", "M7 13H17", "M8 16H16"),
        "brightness" to listOf("M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8Z", "M12 4V5", "M12 19V20", "M4 12H5", "M19 12H20", "M6 6L7 7", "M17 17L18 18", "M18 6L17 7", "M7 17L6 18"),
        "translate" to listOf("M4 6H14", "M9 4V6", "M6 9L13 15", "M13 9L6 15", "M16 12L20 20", "M15 20L18 12L21 20", "M15 18H21"),
        "highlight" to listOf("M5 17L14 8L18 12L9 21H5Z", "M13 9L16 6A2 2 0 0 1 19 9L16 12", "M4 20H20"),
        "image" to listOf("M4 5H20V19H4Z", "M7 15L10 11L13 14L16 10L20 15", "M8 8H8.1"),
        "settings" to listOf("M12 4V6", "M12 18V20", "M4 12H6", "M18 12H20", "M6.5 6.5L8 8", "M16 16L17.5 17.5", "M17.5 6.5L16 8", "M8 16L6.5 17.5", "M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8Z")
    )

    fun vector(key: String): ImageVector {
        val name = if (key in paths) key else "more"
        return ImageVector.Builder(
            name = "AppLine_" + name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            paths.getValue(name).forEach { data ->
                val selectedFill = name.endsWith("-selected")
                addPath(
                    pathData = PathParser().parsePathString(data).toNodes(),
                    pathFillType = if (selectedFill) PathFillType.EvenOdd else PathFillType.NonZero,
                    fill = if (selectedFill) SolidColor(Color.Black) else null,
                    stroke = if (selectedFill) null else SolidColor(Color.Black),
                    strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()
    }
}

@Composable
fun AppLineIcon(
    key: String,
    contentDescription: String? = null,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    size: Dp = 24.dp
) {
    Icon(
        imageVector = AppLineIcons.vector(key),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.then(androidx.compose.ui.Modifier.size(size))
    )
}

internal fun appLineIconVector(key: String): ImageVector = AppLineIcons.vector(key)
