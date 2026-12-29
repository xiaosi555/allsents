package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

/**
 * Persistent, version-aware local text cache for global reader search.
 * Uses Android's built-in SQLite; no additional dependency or bundled model.
 */
internal object GlobalSearchIndex {
    private const val DB_NAME = "global_search_index.db"
    private const val DB_VERSION = 1
    private const val MAX_DOCUMENT_BYTES = 12L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 24L * 1024L * 1024L

    private class Store(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE reader_text (" +
                    "doc_key TEXT PRIMARY KEY NOT NULL, source_version TEXT NOT NULL, " +
                    "format TEXT NOT NULL, content TEXT NOT NULL, content_bytes INTEGER NOT NULL, " +
                    "updated_at INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX reader_text_updated ON reader_text(updated_at)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 1) onCreate(db)
        }
    }

    private fun sourceVersion(context: Context, uri: Uri): String {
        val metadata = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val size = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val modified = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    "${if (size >= 0) cursor.getLong(size) else -1L}:${if (modified >= 0) cursor.getLong(modified) else -1L}"
                } else "unknown"
            } ?: "unknown"
        }.getOrDefault("unknown")
        return metadata
    }

    private fun key(uri: Uri, format: String): String {
        val raw = "${uri}| ${format.uppercase()}"
        return MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .take(16).joinToString("") { "%02x".format(it) }
    }

    fun readReaderText(context: Context, uri: Uri, format: String): String? {
        val store = Store(context.applicationContext)
        return try {
            val db = store.readableDatabase
            val docKey = key(uri, format)
            val version = sourceVersion(context, uri)
            runCatching {
                db.rawQuery(
                    "SELECT content FROM reader_text WHERE doc_key=? AND source_version=?",
                    arrayOf(docKey, version)
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
        } finally {
            store.close()
        }
    }

    fun saveReaderText(context: Context, uri: Uri, format: String, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8).size.toLong()
        if (bytes <= 0L || bytes > MAX_DOCUMENT_BYTES) return
        val store = Store(context.applicationContext)
        try {
            val db = store.writableDatabase
            val docKey = key(uri, format)
            val values = android.content.ContentValues().apply {
                put("doc_key", docKey)
                put("source_version", sourceVersion(context, uri))
                put("format", format.uppercase())
                put("content", content)
                put("content_bytes", bytes)
                put("updated_at", System.currentTimeMillis())
            }
            runCatching {
                db.beginTransaction()
                try {
                    db.insertWithOnConflict("reader_text", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                    db.execSQL(
                        "DELETE FROM reader_text WHERE doc_key IN (" +
                            "SELECT doc_key FROM reader_text ORDER BY updated_at DESC " +
                            "LIMIT -1 OFFSET 200)"
                    )
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                trimToLimit(db)
            }
        } finally {
            store.close()
        }
    }

    private fun trimToLimit(db: SQLiteDatabase) {
        var total = 0L
        db.rawQuery("SELECT COALESCE(SUM(content_bytes),0) FROM reader_text", null).use {
            if (it.moveToFirst()) total = it.getLong(0)
        }
        while (total > MAX_TOTAL_BYTES) {
            db.execSQL(
                "DELETE FROM reader_text WHERE doc_key=(" +
                    "SELECT doc_key FROM reader_text ORDER BY updated_at ASC LIMIT 1)"
            )
            db.rawQuery("SELECT COALESCE(SUM(content_bytes),0) FROM reader_text", null).use {
                total = if (it.moveToFirst()) it.getLong(0) else 0L
            }
        }
    }
}
