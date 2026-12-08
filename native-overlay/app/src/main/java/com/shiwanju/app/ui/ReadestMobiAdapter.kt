package com.shiwanju.app.ui

import android.content.Context
import android.net.Uri
import com.localreader.lib.mobi.KF6Book
import com.localreader.lib.mobi.KF8Book
import com.localreader.lib.mobi.MobiReader

/**
 * Reflow adapter for legacy MOBI and KF8/AZW3 files.
 * The parser source is MIT-licensed; see the adjacent mobi/LICENSE file.
 */
internal object ReadestMobiAdapter {
    fun read(context: Context, uri: Uri): String {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("无法打开 MOBI/AZW 文件。")
        val book = try {
            MobiReader().readMobi(descriptor)
        } catch (failure: Throwable) {
            runCatching { descriptor.close() }
            throw failure
        }
        return try {
            require(book.palmdoc.encryption == 0) {
                "该 MOBI/AZW 文件受 DRM 或密码保护，当前无法读取。"
            }
            val sections = when (book) {
                is KF8Book -> book.sections.map { book.getSectionText(it) }
                is KF6Book -> book.sections.map { book.getSectionText(it) }
                else -> emptyList()
            }
            sections.filter { it.isNotBlank() }.joinToString("\n\n").also {
                require(it.isNotBlank()) { "MOBI/AZW 文件中没有可读取的正文内容。" }
            }
        } finally {
            book.close()
        }
    }
}
