package com.shiwanju.app.xingtu.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.UUID

/** Device-local sticker shelf used by the migrated photo sticker panel. */
object XingtuStickerStore {
    private fun folder(context: Context) = File(context.filesDir, "xingtu_overlay_stickers").apply { mkdirs() }
    data class Entry(val id: String, val file: File)
    fun entries(context: Context): List<Entry> = folder(context).listFiles()?.filter { it.isFile && it.extension.equals("png", true) }?.sortedByDescending { it.lastModified() }?.map { Entry(it.nameWithoutExtension, it) } ?: emptyList()
    fun save(context: Context, bitmap: Bitmap): Entry? = runCatching {
        val file = File(folder(context), "${UUID.randomUUID()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Entry(file.nameWithoutExtension, file)
    }.getOrNull()
    fun load(entry: Entry): Bitmap? = BitmapFactory.decodeFile(entry.file.absolutePath)
    fun delete(entry: Entry) { entry.file.delete() }
}
