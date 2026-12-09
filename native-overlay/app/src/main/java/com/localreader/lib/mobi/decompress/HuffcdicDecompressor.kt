package com.localreader.lib.mobi.decompress

import com.localreader.lib.mobi.MobiBook
import com.localreader.lib.mobi.entities.MobiHeader
import com.localreader.lib.mobi.utils.readIntArray
import com.localreader.lib.mobi.utils.readString
import com.localreader.lib.mobi.utils.readUInt16
import com.localreader.lib.mobi.utils.readUInt32
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.min

@Suppress("SpellCheckingInspection")
class HuffcdicDecompressor(
    mobiBook: MobiBook,
    mobiHeader: MobiHeader,
) : Decompressor {

    private val magic: String
    private val offset1: Int
    private val offset2: Int
    private val table1: IntArray
    private val mincodeTable = LongArray(33)
    private val maxcodeTable = LongArray(33)
    private val dictionary = arrayListOf<CDICEntry>()

    init {
        val huff = mobiBook.getRecord(mobiHeader.huffcdic)
        magic = huff.readString(0, 4)
        if (magic != "HUFF") error("Invalid HUFF record")
        offset1 = huff.readUInt32(8)
        offset2 = huff.readUInt32(12)
        require(offset1 >= 0 && offset1.toLong() + 256L * 4L <= huff.limit()) {
            "HUFF 一级码表范围无效。"
        }
        require(offset2 >= 0 && offset2.toLong() + 32L * 8L <= huff.limit()) {
            "HUFF 二级码表范围无效。"
        }
        require(mobiHeader.numHuffcdic in 1..4096) { "HUFF/CDIC 记录数量无效。" }

        table1 = huff.readIntArray(offset1, 256)

        huff.position(offset2)

        for (i in 1..32) {
            val mincode = huff.readUInt32().toLong()
            val maxcode = huff.readUInt32().toLong()
            mincodeTable[i] = mincode shl (32 - i)
            maxcodeTable[i] = ((maxcode + 1) shl (32 - i)) - 1
        }

        for (i in 1..<mobiHeader.numHuffcdic) {
            val record = mobiBook.getRecord(mobiHeader.huffcdic + i)
            val magic = record.readString(0, 4)
            if (magic != "CDIC") error("Invalid CDIC record")
            val length = record.readUInt32(4)
            val numEntries = record.readUInt32(8)
            val codeLength = record.readUInt32(12)
            require(length in 16..record.limit() && numEntries >= 0 && codeLength in 0..16) {
                "CDIC 记录头范围无效。"
            }
            val remainingEntries = (numEntries - dictionary.size).coerceAtLeast(0)
            val n = min(1 shl codeLength, remainingEntries)
            require(length.toLong() + n.toLong() * 2L <= record.limit()) {
                "CDIC 条目偏移表不完整。"
            }

            record.position(length)
            val buffer = record.slice()
            for (j in 0 until n) {
                val offset = buffer.readUInt16(j * 2)
                require(offset >= 2 && offset.toLong() + 2L <= buffer.limit()) {
                    "CDIC 条目偏移无效。"
                }
                val x = buffer.readUInt16(offset)
                val len = x and 0x7fff
                val decompressed = x and 0x8000 != 0
                require(offset.toLong() + 2L + len.toLong() <= buffer.limit()) {
                    "CDIC 条目数据不完整。"
                }
                val data = ByteArray(len)
                buffer.position(offset + 2)
                buffer.get(data)
                dictionary.add(CDICEntry(data, decompressed))
            }

        }

    }

    override fun decompress(data: ByteArray): ByteArray = decompress(data, 0)

    private fun decompress(data: ByteArray, depth: Int): ByteArray {
        require(depth <= 32) { "HUFF/CDIC 字典递归层级异常。" }
        require(data.size <= 16 * 1024 * 1024) { "HUFF 输入记录超过 16 MB。" }
        if (data.isEmpty()) return ByteArray(0)
        val bos = ByteArrayOutputStream()
        val buffer = ByteBuffer.wrap(data)

        var bitsleft = data.size.toLong() * 8L
        var pos = 0
        var x = buffer.readUIntX(pos, 8)
        var bitcount = 32

        while (bitsleft > 0L) {
            if (bitcount <= 0) {
                pos += 4
                require(pos < buffer.limit()) { "HUFF 位流提前结束。" }
                x = buffer.readUIntX(pos, 8)
                bitcount += 32
            }

            val code = (x shr bitcount) and 0xFFFF_FFFFL
            val tableIndex = (code ushr 24).toInt()
            require(tableIndex in table1.indices) { "HUFF 一级码表索引无效。" }
            val t1 = table1[tableIndex]
            var codelen = t1 and 0x1f
            require(codelen in 1..32) { "HUFF 码长无效。" }
            var maxcode = (((t1.toLong() ushr 8) + 1) shl (32 - codelen)) - 1L

            if (t1 and 0x80 == 0) {
                while (codelen < 32 && code < mincodeTable[codelen]) codelen++
                require(code >= mincodeTable[codelen]) { "HUFF 码字无法匹配。" }
                maxcode = maxcodeTable[codelen]
            }

            bitcount -= codelen
            bitsleft -= codelen.toLong()
            if (bitsleft < 0L) break

            val shift = 32 - codelen
            val index = (maxcode - code) shr shift
            require(index >= 0L && index < dictionary.size.toLong()) {
                "HUFF 字典索引超出范围。"
            }
            val entry = dictionary[index.toInt()]
            if (!entry.decompressed) {
                entry.data = decompress(entry.data, depth + 1)
                entry.decompressed = true
            }
            require(bos.size().toLong() + entry.data.size.toLong() <= 16L * 1024L * 1024L) {
                "HUFF 解压结果超过 16 MB。"
            }
            bos.write(entry.data)
        }
        return bos.toByteArray()
    }

    private fun ByteBuffer.readUIntX(offset: Int, maxlen: Int): Long {
        position(offset)
        var value = 0L
        var i = maxlen
        var bytesLeft = limit() - position()
        while (i-- > 0 && bytesLeft-- > 0) {
            value = value or ((get().toLong() and 0xFF) shl (i * 8))
        }
        return value
    }

}
