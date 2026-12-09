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
        val header = ByteBuffer.allocate(79)
        readFully(header, 0L)
        name = header.readString(0, 32)
        type = header.readString(60, 4)
        creator = header.readString(64, 4)
        recordCount = header.readUInt16(76)

        val table = ByteBuffer.allocate(recordCount * 8)
        readFully(table, 78L)
        offsets = IntArray(recordCount) { recordIndex ->
            table.readUInt32(recordIndex * 8).also { offset ->
                require(offset >= 0) { "MOBI 记录偏移超出支持范围。" }
            }
        }
        val fileSize = fc.size()
        require(offsets.isNotEmpty() && offsets[0].toLong() < fileSize) {
            "MOBI 文件记录目录无效或文件已损坏。"
        }
        require(offsets.zipWithNext().all { (start, end) -> end >= start }) {
            "MOBI 文件记录偏移顺序异常。"
        }
    }

    fun getRecordData(index: Int): ByteBuffer {
        if (index < 0 || index >= recordCount) {
            throw IndexOutOfBoundsException("MOBI 记录索引超出范围：$index")
        }
        val start = offsets[index].toLong()
        val end = offsets.getOrNull(index + 1)?.toLong() ?: fc.size()
        require(start >= 0L && end >= start && end <= fc.size()) {
            "MOBI 第 \${index + 1} 条记录的文件范围无效。"
        }
        val length = (end - start).toInt()
        require(length > 0) { "MOBI 第 \${index + 1} 条记录为空或已损坏。" }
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
