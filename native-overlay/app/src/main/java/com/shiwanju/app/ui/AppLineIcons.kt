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
 * Keep fixed Xingtu navigation symbols and decoration-only aliases as dedicated keys;
 * do not repurpose shared keys to avoid changing other editor surfaces.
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
        "layers" to listOf("M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17"),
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
        "list-ordered" to listOf("M10 6H21", "M10 12H21", "M10 18H21", "M4 6H5V3.5", "M4 3.5H5", "M4 14H5V11.5", "M4 11.5H5", "M4 21H5V18.5", "M4 18.5H5"),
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
        "heart" to listOf("M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5"),
        "star" to listOf("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z"),
        // 醒图装饰：简洁直线型工具图标
        "paintbrush" to listOf("m14.622 17.897-10.68-2.913", "M18.376 2.622a1 1 0 1 1 3.002 3.002L17.36 9.643a.5.5 0 0 0 0 .707l.944.944a2.41 2.41 0 0 1 0 3.408l-.944.944a.5.5 0 0 1-.707 0L8.354 7.348a.5.5 0 0 1 0-.707l.944-.944a2.41 2.41 0 0 1 3.408 0l.944.944a.5.5 0 0 0 .707 0z", "M9 8c-1.804 2.71-3.97 3.46-6.583 3.948a.507.507 0 0 0-.302.819l7.32 8.883a1 1 0 0 0 1.185.204C12.735 20.405 16 16.792 16 15"),
        "paintbrush-vertical" to listOf("M9 4H15V13L12 16L9 13Z", "M12 16V21", "M9 7H15"),
        "pen-line" to listOf("M5 19L8 18L19 7L16 4L5 15Z", "M14 6L18 10", "M4 20H10"),
        "crayon" to listOf("M7 4H17V20H7Z", "M7 8H17", "M7 16H17"),
        "lightbulb" to listOf("M9 18H15", "M10 21H14", "M8 14A6 6 0 1 1 16 14L15 17H9Z", "M12 6V10"),
        "highlighter" to listOf("m9 11-6 6v3h9l3-3", "m22 12-4.6 4.6a2 2 0 0 1-2.8 0l-5.2-5.2a2 2 0 0 1 0-2.8L14 4"),
        "marker" to listOf("M6 17L15 8L19 12L10 21H6Z", "M15 8L17 6L21 10L19 12", "M6 17L10 21"),
        "pencil" to listOf("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4"),
        "pencil-line" to listOf("M13 21h8", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4"),
        "pencil-ruler" to listOf("M4 18 14 8l3 3L7 21H4Z", "M14 7l4-4 3 3-4 4", "M6 16l3 3", "M9 13l2 2", "M12 10l2 2"),
        "flower-2" to listOf("M12 3A3 3 0 1 0 12 9A3 3 0 1 0 12 3Z", "M12 15A3 3 0 1 0 12 21A3 3 0 1 0 12 15Z", "M3 12A3 3 0 1 0 9 12A3 3 0 1 0 3 12Z", "M15 12A3 3 0 1 0 21 12A3 3 0 1 0 15 12Z", "M12 10A2 2 0 1 0 12 14A2 2 0 1 0 12 10Z"),
        "brush" to listOf("M5 19L9 15L16 5L19 8L12 17L8 20Z", "M5 19L4 21"),
        "cloud" to listOf("M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9"),
        "spray" to listOf("M8 9H17V20H8Z", "M10 9V5H16", "M16 5L20 3", "M19 8H21", "M20 12H22"),
        "rainbow" to listOf("M22 17a10 10 0 0 0-20 0", "M6 17a6 6 0 0 1 12 0", "M10 17a2 2 0 0 1 4 0"),
        "flower" to listOf("M12 5a3 3 0 1 1 3 3m-3-3a3 3 0 1 0-3 3m3-3v1M9 8a3 3 0 1 0 3 3M9 8h1m5 0a3 3 0 1 1-3 3m3-3h-1m-2 3v-1", "M12 8m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0", "M12 10v12", "M12 22c4.2 0 7-1.667 7-5-4.2 0-7 1.667-7 5", "M12 22c-4.2 0-7-1.667-7-5 4.2 0 7 1.667 7 5"),
        "leaf" to listOf("M11 20a10 10 0 0 0 10-10 25.9 25.9 0 0 0-1.04-7.281 1 1 0 0 0-1.755-.325C15.833 5.5 13 5.5 9.8 6.1A7 7 0 0 0 11 20", "M2 21a5 5 0 0 1 2.911-4.544C7.613 15.212 8.351 15.24 11 13"),
        "eraser" to listOf("M21 21H8a2 2 0 0 1-1.42-.587l-3.994-3.999a2 2 0 0 1 0-2.828l10-10a2 2 0 0 1 2.829 0l5.999 6a2 2 0 0 1 0 2.828L12.834 21", "m5.082 11.09 8.828 8.828"),
        "circle-dot" to listOf("M12 12m-1 0a1 1 0 1 0 2 0a1 1 0 1 0-2 0", "M12 12m-10 0a10 10 0 1 0 20 0a10 10 0 1 0-20 0"),
        "focus" to listOf("M12 12m-3 0a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M3 7V5a2 2 0 0 1 2-2h2", "M17 3h2a2 2 0 0 1 2 2v2", "M21 17v2a2 2 0 0 1-2 2h-2", "M7 21H5a2 2 0 0 1-2-2v-2"),
        "doodle-arrow" to listOf("M5 19L19 5", "M9 5H19V15"),
        "doodle-rectangle" to listOf("M5 6H19V18H5Z"),
        "doodle-circle" to listOf("M12 5A7 7 0 1 0 12 19A7 7 0 1 0 12 5Z"),
        "number" to listOf("M4 9h16", "M4 15h16", "M10 3 8 21", "M16 3l-2 18"),
        "dashed" to listOf("M4 12H8", "M11 12H13", "M16 12H20"),
        "zap" to listOf("M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z"),
        "ratio-original" to listOf("M5 8V5H8", "M16 5H19V8", "M19 16V19H16", "M8 19H5V16"),
        "ratio-square" to listOf("M7 4h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3Z"),
        "ratio-portrait" to listOf("M9 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z"),
        "ratio-landscape" to listOf("M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Z"),
        "ratio-1x1" to listOf("M7 4h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3Z"),
        "ratio-3x4" to listOf("M7.25 3H16.75A2 2 0 0 1 18.75 5V19A2 2 0 0 1 16.75 21H7.25A2 2 0 0 1 5.25 19V5A2 2 0 0 1 7.25 3Z"),
        "ratio-4x3" to listOf("M5 5.25H19A2 2 0 0 1 21 7.25V16.75A2 2 0 0 1 19 18.75H5A2 2 0 0 1 3 16.75V7.25A2 2 0 0 1 5 5.25Z"),
        "ratio-4x5" to listOf("M7 3H17A2.2 2.2 0 0 1 19.2 5.2V18.8A2.2 2.2 0 0 1 17 21H7A2.2 2.2 0 0 1 4.8 18.8V5.2A2.2 2.2 0 0 1 7 3Z"),
        "ratio-9x16" to listOf("M9 3H15A2 2 0 0 1 17 5V19A2 2 0 0 1 15 21H9A2 2 0 0 1 7 19V5A2 2 0 0 1 9 3Z"),
        "ratio-16x9" to listOf("M5 6.95H19A2 2 0 0 1 21 8.95V15.05A2 2 0 0 1 19 17.05H5A2 2 0 0 1 3 15.05V8.95A2 2 0 0 1 5 6.95Z"),
        "ratio-2x3" to listOf("M8 3H16A2 2 0 0 1 18 5V19A2 2 0 0 1 16 21H8A2 2 0 0 1 6 19V5A2 2 0 0 1 8 3Z"),
        "ratio-3x2" to listOf("M5 6H19A2 2 0 0 1 21 8V16A2 2 0 0 1 19 18H5A2 2 0 0 1 3 16V8A2 2 0 0 1 5 6Z"),
        "clock" to listOf("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4Z", "M12 8V12L16 14"),
        "font" to listOf("M4 19L10 5H14L20 19", "M7 13H17", "M8 16H16"),
        "brightness" to listOf("M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8Z", "M12 4V5", "M12 19V20", "M4 12H5", "M19 12H20", "M6 6L7 7", "M17 17L18 18", "M18 6L17 7", "M7 17L6 18"),
        "translate" to listOf("M4 6H14", "M9 4V6", "M6 9L13 15", "M13 9L6 15", "M16 12L20 20", "M15 20L18 12L21 20", "M15 18H21"),
        "highlight" to listOf("M5 17L14 8L18 12L9 21H5Z", "M13 9L16 6A2 2 0 0 1 19 9L16 12", "M4 20H20"),
        "image" to listOf("M4 5H20V19H4Z", "M7 15L10 11L13 14L16 10L20 15", "M8 8H8.1"),
        "image-plus" to listOf("M16 5h6", "M19 2v6", "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5", "M21 15l-3.086-3.086a2 2 0 0 0-2.828 0L6 21", "M9 7a2 2 0 1 0 0 4a2 2 0 0 0 0-4Z"),
        "layout-grid" to listOf("M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z", "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z", "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1Z", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1Z"),
        "type" to listOf("M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6"),
        "letter-b" to listOf("M6 12h9a4 4 0 0 1 0 8H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1h7a4 4 0 0 1 0 8"),
        "bold" to listOf("M6 4H13A4 4 0 0 1 13 12H6Z", "M6 12H14A4 4 0 0 1 14 20H6Z"),
        "shapes" to listOf("M4 4H10V10H4Z", "M14 4A3 3 0 1 0 14 10A3 3 0 1 0 14 4Z", "M7 14L11 21H3Z"),
        "circle-half" to listOf("M12 2A10 10 0 1 0 12 22Z", "M12 2V22"),
        "layout-grid-circles" to listOf("M7 3A4 4 0 1 0 7 11A4 4 0 1 0 7 3Z", "M17 3A4 4 0 1 0 17 11A4 4 0 1 0 17 3Z", "M7 13A4 4 0 1 0 7 21A4 4 0 1 0 7 13Z", "M17 13A4 4 0 1 0 17 21A4 4 0 1 0 17 13Z"),
        "text-align-start" to listOf("M21 5H3", "M15 12H3", "M17 19H3"),
        "text-cursor-input" to listOf("M12 20h-1a2 2 0 0 1-2-2 2 2 0 0 1-2 2H6", "M13 8h7a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-7", "M5 16H4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2h1", "M6 4h1a2 2 0 0 1 2 2 2 2 0 0 1 2-2h1", "M9 6v12"),
        "replace" to listOf("M14 4a1 1 0 0 1 1-1", "M15 10a1 1 0 0 1-1-1", "M21 4a1 1 0 0 0-1-1", "M21 9a1 1 0 0 1-1 1", "m3 7 3 3 3-3", "M6 10V5a2 2 0 0 1 2-2h2", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1Z"),
        "sliders-horizontal" to listOf("M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3"),
        "crop" to listOf("M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0-2-2H2"),
        "contrast" to listOf("M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20Z", "M12 18a6 6 0 0 0 0-12z"),
        "download" to listOf("M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5"),
        "trash-2" to listOf("M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"),
        "spray-can" to listOf("m12 19 8-3", "M14 6h-2", "M18 8.172V5a1 1 0 0 0-1-1h-2a1 1 0 0 0-1 1v3.172", "m20 11-8 3", "M20 20a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-9a3 3 0 0 1 3-3h2a3 3 0 0 1 3 3z", "M4 10h.01", "M4 2h.01", "M4 6h.01", "M8 4h.01", "M8 8h.01"),
        "pen-line" to listOf("M13 21h8", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z"),
        "hash" to listOf("M4 9h16", "M4 15h16", "M10 3 8 21", "M16 3l-2 18"),
        "text-initial" to listOf("M15 5h6", "M15 12h6", "M3 19h18", "m3 12 3.553-7.724a.5.5 0 0 1 .894 0L11 12", "M3.92 10h6.16"),
        "sparkles" to listOf("M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4", "M4 20m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0"),
        "arrow-up" to listOf("M12 19V5", "M5 12L12 5L19 12"),
        "arrow-down" to listOf("M12 5V19", "M5 12L12 19L19 12"),
        "arrow-up-to-line" to listOf("M5 4H19", "M12 18V8", "M7 13L12 8L17 13"),
        "arrow-down-to-line" to listOf("M5 20H19", "M12 6V16", "M7 11L12 16L17 11"),
        "copy" to listOf("M8 8H19V20H8Z", "M5 16H4A1 1 0 0 1 3 15V4A1 1 0 0 1 4 3H15A1 1 0 0 1 16 4V5"),
        "clipboard" to listOf("M9 4H15", "M9 3H15V6H9Z", "M7 5H5V21H19V5H17"),
        "copy-plus" to listOf("M8 8H19V20H8Z", "M5 16H4A1 1 0 0 1 3 15V4A1 1 0 0 1 4 3H15A1 1 0 0 1 16 4V5", "M13.5 11V17", "M10.5 14H16.5"),
        "list-plus" to listOf("M4 6H14", "M4 12H10", "M4 18H10", "M17 11V19", "M13 15H21"),
        "list-minus" to listOf("M4 6H14", "M4 12H10", "M4 18H10", "M13 15H21"),
        "check-square" to listOf("M4 4H20V20H4Z", "M8 12L11 15L17 9"),
        "eye" to listOf("M2.5 12S6 5.5 12 5.5S21.5 12 21.5 12S18 18.5 12 18.5S2.5 12 2.5 12Z", "M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9Z"),
        "eye-off" to listOf("M3 3L21 21", "M10.6 10.6A2 2 0 0 0 13.4 13.4", "M9.9 5.3A10.8 10.8 0 0 1 12 5C18 5 21.5 12 21.5 12A15 15 0 0 1 18.8 15.5", "M6.2 6.2A16 16 0 0 0 2.5 12S6 18.5 12 18.5A10.8 10.8 0 0 0 15.2 18"),
        "lock" to listOf("M5 10H19V21H5Z", "M8 10V7A4 4 0 0 1 16 7V10"),
        "lock-open" to listOf("M5 10H19V21H5Z", "M8 10V7A4 4 0 0 1 15.5 5"),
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
