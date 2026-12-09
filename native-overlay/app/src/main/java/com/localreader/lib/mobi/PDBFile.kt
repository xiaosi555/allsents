package com.localreader.lib.mobi

import android.os.ParcelFileDescriptor
import com.localreader.lib.mobi.utils.readString
import com.localreader.lib.mobi.utils.readUInt16
import com.localreader.lib.mobi.utils.readUInt32
import java.io.EOFException
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

class PDBFile(private val pfd: ParcelFileDescriptor) {
    private val fc: FileChannel = FileInputStream(pfd.fileDescriptor).channel
    private val offsets: IntArray
    val name: String
    val type: String
    val creator: String
    val recordCount: Int

    init {
        val fileSize = fc.size()
        require(fileSize >= 78L) { "MOBI 文件头不完整。" }
        val header = ByteBuffer.allocate(79)
        readFully(header, 0L)
        name = header.readString(0, 32)
        type = header.readString(60, 4)
        creator = header.readString(64, 4)
        recordCount = header.readUInt16(76)

        require(recordCount > 0) { "MOBI 文件没有记录目录。" }
        val tableEnd = 78L + recordCount.toLong() * 8L
        require(tableEnd <= fileSize) { "MOBI 记录目录超出文件范围。" }
        val table = ByteBuffer.allocate(recordCount * 8)
        readFully(table, 78L)
        offsets = IntArray(recordCount) { recordIndex ->
            table.readUInt32(recordIndex * 8).also { offset ->
                require(offset.toLong() >= tableEnd && offset.toLong() < fileSize) {
                    "MOBI 第 ${'$'}{recordIndex + 1} 条记录偏移无效。"
                }
            }
        }
        for (index in 1 until offsets.size) {
            require(offsets[index] > offsets[index - 1]) {
                "MOBI 文件记录偏移重复或顺序异常。"
            }
        }
    }

    fun getRecordData(index: Int): ByteBuffer {
        if (index < 0 || index >= recordCount) {
            throw IndexOutOfBoundsException("MOBI 记录索引超出范围：$index")
        }
        val start = offsets[index].toLong()
        val end = offsets.getOrNull(index + 1)?.toLong() ?: fc.size()
        require(start >= 0L && end >= start && end <= fc.size()) {
            "MOBI 第 ${index + 1} 条记录的文件范围无效。"
        }
        val length = (end - start).toInt()
        return ByteBuffer.allocate(length).also { readFully(it, start) }
    }

    private fun readFully(buffer: ByteBuffer, startPosition: Long) {
        var position = startPosition
        while (buffer.hasRemaining()) {
            val count = fc.read(buffer, position)
            if (count < 0) throw EOFException("MOBI 文件数据不完整，无法读取记录。")
            if (count == 0) throw EOFException("MOBI 文件读取中断，记录数据不完整。")
            position += count
        }
        buffer.flip()
    }

    fun close() {
        fc.close()
        pfd.close()
    }
}
