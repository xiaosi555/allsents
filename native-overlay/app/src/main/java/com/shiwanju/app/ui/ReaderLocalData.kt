package com.shiwanju.app.ui

/** Reader-local persistence models and SharedPreferences adapters. */
internal data class ReaderBookmark(val title: String, val position: Int, val createdAt: Long)

internal data class ReaderAnnotation(
    val start: Int,
    val end: Int,
    val text: String,
    val prefix: String,
    val suffix: String,
    val createdAt: Long
)

internal fun loadReaderAnnotations(prefs: android.content.SharedPreferences, bookKey: String): List<ReaderAnnotation> {
    val raw = prefs.getString("annotations:$bookKey", "[]") ?: "[]"
    return runCatching {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val start = item.optInt("start", -1)
            val end = item.optInt("end", -1)
            val text = item.optString("text")
            if (start < 0 || end <= start || text.isBlank()) null
            else ReaderAnnotation(start, end, text, item.optString("prefix"), item.optString("suffix"), item.optLong("createdAt"))
        }
    }.getOrDefault(emptyList())
}

internal fun saveReaderAnnotations(prefs: android.content.SharedPreferences, bookKey: String, annotations: List<ReaderAnnotation>) {
    val array = org.json.JSONArray()
    annotations.forEach { item ->
        array.put(org.json.JSONObject()
            .put("start", item.start).put("end", item.end).put("text", item.text)
            .put("prefix", item.prefix).put("suffix", item.suffix).put("createdAt", item.createdAt))
    }
    prefs.edit().putString("annotations:$bookKey", array.toString()).apply()
}

internal data class ReaderHighlight(val lineIndex: Int, val text: String, val createdAt: Long)

internal fun loadReaderHighlights(prefs: android.content.SharedPreferences, bookKey: String): List<ReaderHighlight> {
    val raw = prefs.getString("highlights:$bookKey", "[]") ?: "[]"
    return runCatching {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReaderHighlight(item.optInt("lineIndex", -1), item.optString("text"), item.optLong("createdAt"))
        }.filter { it.lineIndex >= 0 }
    }.getOrDefault(emptyList())
}

internal fun saveReaderHighlights(prefs: android.content.SharedPreferences, bookKey: String, highlights: List<ReaderHighlight>) {
    val array = org.json.JSONArray()
    highlights.forEach { item ->
        array.put(org.json.JSONObject().put("lineIndex", item.lineIndex).put("text", item.text).put("createdAt", item.createdAt))
    }
    prefs.edit().putString("highlights:$bookKey", array.toString()).apply()
}

internal fun loadReaderBookmarks(prefs: android.content.SharedPreferences, bookKey: String): List<ReaderBookmark> {
    val raw = prefs.getString("bookmarks:$bookKey", "[]") ?: "[]"
    return runCatching {
        val array = org.json.JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReaderBookmark(item.optString("title", "阅读位置"), item.optInt("position", 0), item.optLong("createdAt"))
        }
    }.getOrDefault(emptyList())
}

internal fun saveReaderBookmarks(prefs: android.content.SharedPreferences, bookKey: String, bookmarks: List<ReaderBookmark>) {
    val array = org.json.JSONArray()
    bookmarks.forEach { item ->
        array.put(org.json.JSONObject().put("title", item.title).put("position", item.position).put("createdAt", item.createdAt))
    }
    prefs.edit().putString("bookmarks:$bookKey", array.toString()).apply()
}

