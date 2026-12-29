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
    private const val DB_VERSION = 2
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
            createSearchDocuments(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 1) onCreate(db)
            if (oldVersion < 2) createSearchDocuments(db)
        }

        private fun createSearchDocuments(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS search_documents (" +
                    "source_type TEXT NOT NULL, doc_id TEXT NOT NULL, type TEXT NOT NULL, " +
                    "title TEXT NOT NULL, body TEXT NOT NULL, route TEXT NOT NULL, " +
                    "target_uri TEXT, target_position INTEGER, target_page INTEGER, " +
                    "updated_at INTEGER NOT NULL, PRIMARY KEY(source_type, doc_id))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS search_documents_type ON search_documents(type)")
        }
    }


    data class SearchRecord(
        val id: String,
        val type: String,
        val title: String,
        val body: String,
        val route: String,
        val targetUri: String? = null,
        val targetPosition: Int? = null,
        val targetPage: Int? = null
    )

    /** Reconcile a source snapshot: only changed rows are written; removed rows are deleted. */
    fun replaceSource(context: Context, sourceType: String, records: List<SearchRecord>) {
        val store = Store(context.applicationContext)
        try {
            val db = store.writableDatabase
            val normalized = records.distinctBy { it.id }
            val keepIds = normalized.map { it.id }.toHashSet()
            db.beginTransaction()
            try {
                normalized.forEach { record ->
                    val unchanged = db.rawQuery(
                        "SELECT type,title,body,route,target_uri,target_position,target_page " +
                            "FROM search_documents WHERE source_type=? AND doc_id=?",
                        arrayOf(sourceType, record.id)
                    ).use { cursor ->
                        cursor.moveToFirst() &&
                            cursor.getString(0) == record.type &&
                            cursor.getString(1) == record.title &&
                            cursor.getString(2) == record.body &&
                            cursor.getString(3) == record.route &&
                            (if (cursor.isNull(4)) null else cursor.getString(4)) == record.targetUri &&
                            (if (cursor.isNull(5)) null else cursor.getInt(5)) == record.targetPosition &&
                            (if (cursor.isNull(6)) null else cursor.getInt(6)) == record.targetPage
                    }
                    if (!unchanged) {
                        val values = android.content.ContentValues().apply {
                            put("source_type", sourceType)
                            put("doc_id", record.id)
                            put("type", record.type)
                            put("title", record.title)
                            put("body", record.body)
                            put("route", record.route)
                            put("target_uri", record.targetUri)
                            if (record.targetPosition == null) putNull("target_position") else put("target_position", record.targetPosition)
                            if (record.targetPage == null) putNull("target_page") else put("target_page", record.targetPage)
                            put("updated_at", System.currentTimeMillis())
                        }
                        db.insertWithOnConflict("search_documents", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                }
                val stale = mutableListOf<String>()
                db.rawQuery(
                    "SELECT doc_id FROM search_documents WHERE source_type=?",
                    arrayOf(sourceType)
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0)
                        if (id !in keepIds) stale += id
                    }
                }
                stale.forEach { id ->
                    db.delete("search_documents", "source_type=? AND doc_id=?", arrayOf(sourceType, id))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            store.close()
        }
    }

    fun loadSearchRecords(context: Context): List<SearchRecord> {
        val store = Store(context.applicationContext)
        return try {
            val records = mutableListOf<SearchRecord>()
            store.readableDatabase.rawQuery(
                "SELECT doc_id,type,title,body,route,target_uri,target_position,target_page " +
                    "FROM search_documents ORDER BY updated_at DESC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    records += SearchRecord(
                        id = cursor.getString(0),
                        type = cursor.getString(1),
                        title = cursor.getString(2),
                        body = cursor.getString(3),
                        route = cursor.getString(4),
                        targetUri = if (cursor.isNull(5)) null else cursor.getString(5),
                        targetPosition = if (cursor.isNull(6)) null else cursor.getInt(6),
                        targetPage = if (cursor.isNull(7)) null else cursor.getInt(7)
                    )
                }
            }
            records
        } finally {
            store.close()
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
