from pathlib import Path

PROJECT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/RecordLibraryPages.kt")
source = PROJECT.read_text(encoding="utf-8")

def once(old, new, label):
    global source
    if new in source:
        return
    if source.count(old) != 1:
        raise SystemExit(f"{label}: expected one exact anchor, found {source.count(old)}")
    source = source.replace(old, new, 1)

# One name normalizer for all record kinds. It intentionally does not merge
# or delete historical duplicates.
once(
'''    /** Rename only the selected record; never merge or overwrite another record. */
    fun rename(context: Context, kind: String, id: String, proposedTitle: String): Boolean {''',
'''    private fun normalizedRecordTitle(value: String): String = value.trim()

    /**
     * Content-capture path: prefer the editor's original ID, otherwise reuse
     * the first same-name record within this kind only. Preserve library
     * metadata and never merge/delete historical duplicates.
     */
    fun saveOrUpdateByName(
        context: Context,
        kind: String,
        entry: RecordLibraryEntry,
        preferredId: String = ""
    ): RecordLibraryEntry {
        val current = load(context, kind)
        val existing = current.firstOrNull { preferredId.isNotBlank() && it.id == preferredId }
            ?: current.firstOrNull {
                normalizedRecordTitle(it.title) == normalizedRecordTitle(entry.title)
            }
        val saved = if (existing == null) {
            entry.copy(createdAt = entry.createdAt.takeIf { it > 0L } ?: entry.updatedAt)
        } else {
            entry.copy(
                id = existing.id,
                title = existing.title,
                createdAt = existing.createdAt,
                group = existing.group,
                pinned = existing.pinned,
                coverPath = entry.coverPath.ifBlank { existing.coverPath }
            )
        }
        if (existing == null || saved.copy(updatedAt = existing.updatedAt) != existing) {
            save(context, kind, saved)
        }
        return saved
    }

    /** Rename only the selected record; never merge or overwrite another record. */
    fun rename(context: Context, kind: String, id: String, proposedTitle: String): Boolean {''',
"insert shared name-aware save helper"
)

once(
'''        if (entries.any { it.id != id && it.title.trim() == title }) return false''',
'''        if (entries.any {
                it.id != id && normalizedRecordTitle(it.title) == normalizedRecordTitle(title)
            }) return false''',
"unify rename title comparison"
)

# Text editor keeps its existing active-ID-first selection and uses the shared
# save path as a final guard against duplicate names.
once(
'''                save(context, "text", saved)''',
'''                saveOrUpdateByName(context, "text", saved, activeId)''',
"route text autosave through shared matcher"
)

# Article canvas capture: the active ID wins; a new session falls back to the
# normalized title within the article collection.
once(
'''        save(context, kind, saved)
        canvas.edit().putString("active_record_id", id).apply()''',
'''        val persisted = saveOrUpdateByName(context, kind, saved, id)
        canvas.edit().putString("active_record_id", persisted.id).apply()''',
"route article capture through shared matcher"
)

# Image records use the same title rule, not only a filename-derived ID.
# The overlay may already supply the name-aware call so that it can use the
# original first-import filename; in that case do not rewrite it a second time.
if 'saveOrUpdateByName(context, "image", RecordLibraryEntry(' not in source:
    once(
    '''        save(context, "image", RecordLibraryEntry(
            id = id, title = imageName.substringBeforeLast('.', imageName),
            subtitle = tool.takeIf { it in setOf("crop", "color", "decoration") } ?: "crop", preview = imageName,
            payload = imageName, updatedAt = now, coverPath = cover
        ))''',
    '''        saveOrUpdateByName(context, "image", RecordLibraryEntry(
            id = id, title = imageName.substringBeforeLast('.', imageName),
            subtitle = tool.takeIf { it in setOf("crop", "color", "decoration") } ?: "crop", preview = imageName,
            payload = imageName, updatedAt = now, coverPath = cover
        ), id)''',
    "route image capture through shared matcher"
    )

required = (
    "fun saveOrUpdateByName(",
    "saveOrUpdateByName(context, \"text\", saved, activeId)",
    "val persisted = saveOrUpdateByName(context, kind, saved, id)",
    'saveOrUpdateByName(context, "image", RecordLibraryEntry(',
)
for marker in required:
    if marker not in source:
        raise SystemExit("Shared record name matching verification failed: " + marker)

PROJECT.write_text(source, encoding="utf-8")
print("Installed one ID-first, kind-scoped, trimmed-title reuse rule for text, article and image record captures.")
