package com.shiwanju.app.ui

/** Reader-local persistence models and SharedPreferences adapters. */
internal data class ReaderBookmark(val title: String, val position: Int, val createdAt: Long)

internal data class ReaderAnnotation(
    val start: Int,
    val end: Int,
    val text: String,
    val prefix: String,
    val suffix: String,
    val createdAt: Long,
    val color: Long = 0xFFFFD66B,
    val note: String = ""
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
            else ReaderAnnotation(start, end, text, item.optString("prefix"), item.optString("suffix"), item.optLong("createdAt"), item.optLong("color", 0xFFFFD66B), item.optString("note"))
        }
    }.getOrDefault(emptyList())
}

internal fun saveReaderAnnotations(prefs: android.content.SharedPreferences, bookKey: String, annotations: List<ReaderAnnotation>) {
    val array = org.json.JSONArray()
    annotations.forEach { item ->
        array.put(org.json.JSONObject()
            .put("start", item.start).put("end", item.end).put("text", item.text)
             .put("prefix", item.prefix).put("suffix", item.suffix).put("createdAt", item.createdAt)
            .put("color", item.color).put("note", item.note))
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


/** Re-anchor a saved selection using its quote and surrounding context. */
internal fun resolveReaderAnnotationRange(content: String, annotation: ReaderAnnotation): IntRange? {
    val length = annotation.text.length
    if (length == 0 || length > content.length) return null
    val storedStart = annotation.start
    if (storedStart >= 0 && storedStart + length <= content.length &&
        content.regionMatches(storedStart, annotation.text, 0, length)) {
        return storedStart until (storedStart + length)
    }
    val candidates = mutableListOf<Pair<Int, Int>>()
    var from = 0
    while (from <= content.length - length) {
        val found = content.indexOf(annotation.text, from)
        if (found < 0) break
        var score = 0
        val before = content.substring((found - annotation.prefix.length).coerceAtLeast(0), found)
        val after = content.substring(found + length, (found + length + annotation.suffix.length).coerceAtMost(content.length))
        val expectedBefore = annotation.prefix.takeLast(before.length)
        val expectedAfter = annotation.suffix.take(after.length)
        score += commonSuffixLength(before, expectedBefore) * 2
        score += commonPrefixLength(after, expectedAfter) * 2
        score -= kotlin.math.abs(found - storedStart).coerceAtMost(200)
        candidates += found to score
        from = found + 1
    }
    val best = candidates.maxByOrNull { it.second } ?: return null
    if (candidates.count { it.second == best.second } > 1) return null
    return best.first until (best.first + length)
}

private fun commonSuffixLength(a: String, b: String): Int {
    var count = 0
    while (count < a.length && count < b.length && a[a.length - 1 - count] == b[b.length - 1 - count]) count++
    return count
}

private fun commonPrefixLength(a: String, b: String): Int {
    var count = 0
    while (count < a.length && count < b.length && a[count] == b[count]) count++
    return count
}

/** Select the closest matching occurrence to the currently visible text region. */
internal fun findReaderTextOccurrence(content: String, selected: String, preferredOffset: Int): Int? {
    if (selected.isBlank()) return null
    val candidates = mutableListOf<Int>()
    var from = 0
    while (from <= content.length - selected.length) {
        val found = content.indexOf(selected, from)
        if (found < 0) break
        candidates += found
        from = found + 1
    }
    val best = candidates.minByOrNull { kotlin.math.abs(it - preferredOffset) } ?: return null
    if (candidates.count { kotlin.math.abs(it - preferredOffset) == kotlin.math.abs(best - preferredOffset) } > 1) return null
    return best
}
