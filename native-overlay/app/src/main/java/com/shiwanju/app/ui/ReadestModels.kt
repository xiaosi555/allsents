package com.shiwanju.app.ui

import android.content.Context
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

internal data class ReadestBook(
    val uri: String,
    val title: String,
    val format: String,
    val addedAt: Long,
    val lastOpenedAt: Long = 0L,
    val author: String = "",
    val coverPath: String = "",
    val group: String = "",
    val pinned: Boolean = false
)

internal data class ReadestBookmark(
    val title: String,
    val position: Int,
    val createdAt: Long
)

internal data class ReadestAnnotation(
    val excerpt: String,
    val position: Int,
    val createdAt: Long,
    val kind: String = "摘录",
    val color: String = "#F7D34A",
    val note: String = ""
)

internal object ReadestLocalStore {
    private const val LIBRARY_PREFS = "readest_library_v1"
    private const val READER_PREFS = "readest_reader_v1"
    private const val DEFAULT_READER_THEME = "weread-grass"
    private const val DEFAULT_PAPER_TEXTURE = "fiber"
    private const val DEFAULT_PAPER_TEXTURE_OPACITY = 0.90f

    private fun library(context: Context) =
        context.getSharedPreferences(LIBRARY_PREFS, Context.MODE_PRIVATE)

    private fun reader(context: Context) =
        context.getSharedPreferences(READER_PREFS, Context.MODE_PRIVATE)

    // One-time migration from the previous app defaults (vertical scroll + slide).
    // Preserve any non-default mode the reader had explicitly selected.
    fun migratePagingDefaults(context: Context, uri: String) {
        val prefs = reader(context)
        val marker = "pagingDefaultsV2:$uri"
        if (prefs.getBoolean(marker, false)) return
        val oldMode = prefs.getString("pagingMode:$uri", null)
        val oldAnimation = prefs.getString("pageAnimation:$uri", null)
        val edit = prefs.edit()
        if ((oldMode == null || oldMode == "scroll") &&
            (oldAnimation == null || oldAnimation == "slide")
        ) {
            edit.putString("pagingMode:$uri", "page")
            edit.putString("pageAnimation:$uri", "none")
        }
        edit.putBoolean(marker, true).apply()
    }

    fun loadBooks(context: Context): List<ReadestBook> = runCatching {
        val array = JSONArray(library(context).getString("books", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val uri = item.optString("uri")
            if (uri.isBlank()) null else ReadestBook(
                uri = uri,
                title = item.optString("title", "未命名文档"),
                format = item.optString("format", "MD"),
                addedAt = item.optLong("addedAt"),
                lastOpenedAt = item.optLong("lastOpenedAt"),
                author = item.optString("author", ""),
                coverPath = item.optString("coverPath", ""),
                group = item.optString("group", ""),
                pinned = item.optBoolean("pinned", false)
            )
        }
    }.getOrDefault(emptyList())

    fun saveBooks(context: Context, books: List<ReadestBook>) {
        val array = JSONArray()
        books.forEach { book ->
            array.put(JSONObject()
                .put("uri", book.uri)
                .put("title", book.title)
                .put("format", book.format)
                .put("addedAt", book.addedAt)
                .put("lastOpenedAt", book.lastOpenedAt)
                .put("author", book.author)
                .put("coverPath", book.coverPath)
                .put("group", book.group)
                .put("pinned", book.pinned))
        }
        library(context).edit().putString("books", array.toString()).apply()
    }

    fun markOpened(context: Context, uri: String) {
        val books = loadBooks(context).map {
            if (it.uri == uri) it.copy(lastOpenedAt = System.currentTimeMillis()) else it
        }
        saveBooks(context, books)
    }

    fun removeBook(context: Context, uri: String) {
        saveBooks(context, loadBooks(context).filterNot { it.uri == uri })
    }

    fun progress(context: Context, uri: String): Int =
        reader(context).getInt("progress:$uri", 0)

    fun saveProgress(context: Context, uri: String, position: Int) {
        reader(context).edit().putInt("progress:$uri", position.coerceAtLeast(0)).apply()
    }

    fun progressFraction(context: Context, uri: String): Float? {
        val prefs = reader(context)
        val key = "progressFraction:$uri"
        return if (prefs.contains(key)) prefs.getFloat(key, 0f).coerceIn(0f, 1f) else null
    }

    fun saveProgressFraction(context: Context, uri: String, fraction: Float) {
        reader(context).edit().putFloat("progressFraction:$uri", fraction.coerceIn(0f, 1f)).apply()
    }

    fun loadPositionHistory(context: Context, uri: String): List<Float> = runCatching {
        val array = JSONArray(reader(context).getString("positionHistory:$uri", "[]") ?: "[]")
        (0 until array.length()).map { array.optDouble(it).toFloat().coerceIn(0f, 1f) }
    }.getOrDefault(emptyList())

    fun savePositionHistory(context: Context, uri: String, positions: List<Float>) {
        val array = JSONArray()
        positions.takeLast(50).forEach { array.put(it.coerceIn(0f, 1f).toDouble()) }
        reader(context).edit().putString("positionHistory:$uri", array.toString()).apply()
    }

    fun fontSize(context: Context, uri: String): Float =
        reader(context).getFloat("font:$uri", 18f).coerceIn(13f, 30f)

    fun saveFontSize(context: Context, uri: String, value: Float) {
        reader(context).edit().putFloat("font:$uri", value.coerceIn(13f, 30f)).apply()
    }

    fun fontFamily(context: Context, uri: String): String =
        reader(context).getString("fontFamily:$uri", "system")
            ?.takeIf { it in setOf("system", "alibaba", "serif", "mono") } ?: "system"

    fun saveFontFamily(context: Context, uri: String, value: String) {
        val safe = value.takeIf { it in setOf("system", "alibaba", "serif", "mono") } ?: "system"
        reader(context).edit().putString("fontFamily:$uri", safe).apply()
    }

    fun lineSpacing(context: Context, uri: String): Float {
        val prefs = reader(context)
        val key = "lineSpacing:$uri"
        val migrationKey = "lineSpacingDefaultV2:$uri"
        val stored = prefs.getFloat(key, 1.8f)
        if (!prefs.getBoolean(migrationKey, false)) {
            // Upgrade the previous untouched default from 1.7 to 1.8.
            // Values outside the old default are treated as user customization.
            if (!prefs.contains(key) || kotlin.math.abs(stored - 1.7f) < 0.001f) {
                prefs.edit().putFloat(key, 1.8f).putBoolean(migrationKey, true).apply()
                return 1.8f
            }
            prefs.edit().putBoolean(migrationKey, true).apply()
        }
        return stored.coerceIn(1.2f, 2.4f)
    }

    fun saveLineSpacing(context: Context, uri: String, value: Float) {
        reader(context).edit().putFloat("lineSpacing:$uri", value.coerceIn(1.2f, 2.4f)).apply()
    }

    fun pageMargin(context: Context, uri: String): Float =
        reader(context).getFloat("margin:$uri", 18f).coerceIn(12f, 48f)

    fun savePageMargin(context: Context, uri: String, value: Float) {
        reader(context).edit().putFloat("margin:$uri", value.coerceIn(12f, 48f)).apply()
    }

    fun pagingMode(context: Context, uri: String): String =
        reader(context).getString("pagingMode:$uri", "page")?.takeIf { it in setOf("scroll", "page") } ?: "scroll"

    fun savePagingMode(context: Context, uri: String, value: String) {
        reader(context).edit().putString("pagingMode:$uri", if (value == "page") "page" else "scroll").apply()
    }

    fun pageAnimation(context: Context, uri: String): String =
        reader(context).getString("pageAnimation:$uri", "none")?.takeIf { it in setOf("slide", "none") } ?: "slide"

    fun savePageAnimation(context: Context, uri: String, value: String) {
        reader(context).edit().putString("pageAnimation:$uri", if (value == "none") "none" else "slide").apply()
    }

    fun theme(context: Context, uri: String): String {
        val prefs = reader(context)
        val key = "theme:$uri"
        val stored = prefs.getString(key, null)
        // Use WeRead Grass Scent as the first-run default. Preserve any theme
        // the reader has explicitly selected; migrate only the legacy default.
        if (stored == null || stored == "浅色") {
            prefs.edit().putString(key, DEFAULT_READER_THEME).apply()
            return DEFAULT_READER_THEME
        }
        return stored
    }

    fun saveTheme(context: Context, uri: String, value: String) {
        reader(context).edit().putString("theme:$uri", value).apply()
    }

    // Default to the phone's current brightness. Do not force a fixed app brightness
    // unless the reader's brightness slider has actually been adjusted.
    fun systemBrightness(context: Context): Float = runCatching {
        (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f)
            .coerceIn(0.05f, 1f)
    }.getOrDefault(0.5f)

    fun hasBrightnessOverride(context: Context, uri: String): Boolean =
        reader(context).contains("brightnessOverride:$uri")

    fun brightness(context: Context, uri: String): Float =
        reader(context).getFloat("brightnessOverride:$uri", systemBrightness(context)).coerceIn(0.05f, 1f)

    fun saveBrightness(context: Context, uri: String, value: Float) {
        reader(context).edit().putFloat("brightnessOverride:$uri", value.coerceIn(0.05f, 1f)).apply()
    }

    fun paperTexture(context: Context, uri: String): String {
        val prefs = reader(context)
        val key = "paperTexture:$uri"
        val stored = prefs.getString(key, null) ?: DEFAULT_PAPER_TEXTURE.also {
            // First-run paper default: Fiber at 90% opacity.
            prefs.edit().putString(key, it).apply()
        }
        return when (stored) {
            "fine" -> "paper"
            "grain" -> "sand"
            "none", "paper", "fiber", "cotton", "rough", "recycled", "linen", "sand", "concrete", "parchment", "scrapbook", "leaves", "moon", "night-sky", "readest-concrete", "readest-paper", "readest-sand", "readest-parchment", "readest-scrapbook", "readest-leaves", "readest-moon", "readest-night-sky" -> stored
            else -> "none"
        }
    }

    fun savePaperTexture(context: Context, uri: String, value: String) {
        val safeValue = value.takeIf {
            it in setOf("none", "paper", "fiber", "cotton", "rough", "recycled", "linen", "sand", "concrete", "parchment", "scrapbook", "leaves", "moon", "night-sky", "readest-concrete", "readest-paper", "readest-sand", "readest-parchment", "readest-scrapbook", "readest-leaves", "readest-moon", "readest-night-sky")
        } ?: "none"
        reader(context).edit().putString("paperTexture:$uri", safeValue).apply()
    }

    fun paperTextureOpacity(context: Context, uri: String): Float {
        val prefs = reader(context)
        val key = "paperTextureOpacity:$uri"
        if (!prefs.contains(key)) {
            prefs.edit().putFloat(key, DEFAULT_PAPER_TEXTURE_OPACITY).apply()
        }
        if (!prefs.getBoolean("paperOpacityV3:$uri", false)) {
            // Preserve an existing user-selected opacity; only the unset default
            // is changed to 90 percent.
            prefs.edit().putBoolean("paperOpacityV3:$uri", true).apply()
        }
        return prefs.getFloat(key, DEFAULT_PAPER_TEXTURE_OPACITY).coerceIn(0f, 1f)
    }

    fun savePaperTextureOpacity(context: Context, uri: String, value: Float) {
        reader(context).edit().putFloat("paperTextureOpacity:$uri", value.coerceIn(0f, 1f)).apply()
    }

    fun paperTextureSize(context: Context, uri: String): String = "cover"

    fun savePaperTextureSize(context: Context, uri: String, value: String) {
        val safeValue = value.takeIf { it in setOf("auto", "cover", "contain") } ?: "auto"
        reader(context).edit().putString("paperTextureSize:$uri", safeValue).apply()
    }

    fun loadBookmarks(context: Context, uri: String): List<ReadestBookmark> = runCatching {
        val array = JSONArray(reader(context).getString("bookmarks:$uri", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReadestBookmark(item.optString("title", "阅读位置"), item.optInt("position"), item.optLong("createdAt"))
        }
    }.getOrDefault(emptyList())

    fun loadAnnotations(context: Context, uri: String): List<ReadestAnnotation> = runCatching {
        val array = JSONArray(reader(context).getString("annotations:$uri", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val excerpt = item.optString("excerpt")
            if (excerpt.isBlank()) null else ReadestAnnotation(
                excerpt = excerpt,
                position = item.optInt("position"),
                createdAt = item.optLong("createdAt"),
                kind = item.optString("kind", "摘录"),
                color = item.optString("color", "#F7D34A"),
                note = item.optString("note", "")
            )
        }.sortedByDescending { it.createdAt }
    }.getOrDefault(emptyList())

    fun saveAnnotations(context: Context, uri: String, annotations: List<ReadestAnnotation>) {
        val array = JSONArray()
        annotations.forEach { item ->
            array.put(JSONObject()
                .put("excerpt", item.excerpt)
                .put("position", item.position)
                .put("createdAt", item.createdAt)
                .put("kind", item.kind)
                .put("color", item.color)
                .put("note", item.note))
        }
        reader(context).edit().putString("annotations:$uri", array.toString()).apply()
    }

    fun saveBookmarks(context: Context, uri: String, bookmarks: List<ReadestBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { item ->
            array.put(JSONObject().put("title", item.title).put("position", item.position).put("createdAt", item.createdAt))
        }
        reader(context).edit().putString("bookmarks:$uri", array.toString()).apply()
    }
}

internal enum class ReadestPanel {
    NONE, TOC, BOOKMARKS, FONT, THEME, PROGRESS, SPEAK
}
