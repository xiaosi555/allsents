package com.localreader.lib.mobi

import android.util.SparseArray
import com.localreader.lib.mobi.decompress.Decompressor
import com.localreader.lib.mobi.decompress.HuffcdicDecompressor
import com.localreader.lib.mobi.decompress.Lz77Decompressor
import com.localreader.lib.mobi.decompress.PlainDecompressor
import com.localreader.lib.mobi.entities.IndexData
import com.localreader.lib.mobi.entities.IndexEntry
import com.localreader.lib.mobi.entities.IndexTag
import com.localreader.lib.mobi.entities.IndxHeader
import com.localreader.lib.mobi.entities.MobiEntryHeaders
import com.localreader.lib.mobi.entities.MobiMetadata
import com.localreader.lib.mobi.entities.NCX
import com.localreader.lib.mobi.entities.Ptagx
import com.localreader.lib.mobi.entities.TOC
import com.localreader.lib.mobi.entities.TagxHeader
import com.localreader.lib.mobi.entities.TagxTag
import com.localreader.lib.mobi.utils.and
import com.localreader.lib.mobi.utils.readString
import com.localreader.lib.mobi.utils.readUInt16Array
import com.localreader.lib.mobi.utils.readUInt32
import com.localreader.lib.mobi.utils.readUInt8
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal fun mobiCharset(encoding: Int): Charset = when (encoding) {
    65001 -> Charsets.UTF_8
    1252 -> Charset.forName("windows-1252")
    936 -> Charset.forName("GBK")
    950 -> Charset.forName("Big5")
    932 -> Charset.forName("Shift_JIS")
    949 -> Charset.forName("EUC-KR")
    874 -> Charset.forName("windows-874")
    1250, 1251, 1253, 1254, 1255, 1256, 1257, 1258 ->
        Charset.forName("windows-$encoding")
    else -> throw IllegalArgumentException("暂不支持 MOBI 字符编码：$encoding")
}

@Suppress("SpellCheckingInspection")
abstract class MobiBook(
    private val pdbFile: PDBFile,
    val headers: MobiEntryHeaders,
    private val kf8BoundaryOffset: Int,
    private val resourceStart: Int,
) {
    val mobi = headers.mobi
    val palmdoc = headers.palmdoc
    private val exth = headers.exth
    private val trailingFlags = mobi.trailingFlags

    val charset: Charset = mobiCharset(mobi.encoding)

    private val decompressor: Decompressor = when (val compression = palmdoc.compression) {
        1 -> PlainDecompressor()
        2 -> Lz77Decompressor(max(4096, palmdoc.recordSize))
        17480 -> HuffcdicDecompressor(this, mobi)
        else -> error("unknown compression $charset")
    }

    @Suppress("UNCHECKED_CAST")
    val metadata: MobiMetadata by lazy {
        MobiMetadata(
            mobi.uid.toString(),
            exth["title"] as? String ?: mobi.title,
            exth["creator"] as? List<String> ?: emptyList(),
            exth["publisher"] as? String ?: "",
            exth["language"] as? String ?: mobi.languege,
            exth["date"] as? String ?: "",
            exth["description"] as? String ?: "",
            exth["subject"] as? List<String> ?: emptyList(),
            exth["rights"] as? String ?: ""
        )
    }

    var toc: List<TOC>? = null

    private var textRecordOffsets = arrayListOf<Int>()

    init {
        buildTextRecordOffsets()
    }

    private fun buildTextRecordOffsets() {
        var offset = 0
        for (i in 0..<palmdoc.numTextRecords) {
            offset += getTextRecord(i).size
            textRecordOffsets.add(offset)
        }
    }

    fun getRecord(index: Int): ByteBuffer {
        return pdbFile.getRecordData(kf8BoundaryOffset + index)
    }

    fun getTextRecord(index: Int): ByteArray {
        if (index < 0 || index >= palmdoc.numTextRecords) {
            throw IndexOutOfBoundsException("Text record index out of bounds")
        }
        var content = getRecord(index + 1).array()
        content = removeTrailingEntries(content)
        return decompressor.decompress(content)
    }

    /**
     * Read a byte range from the concatenated, decompressed text records.
     * InputStream.skip/read are allowed to make partial progress, and the old
     * callers assumed both operations completed the entire request. Copying
     * from record boundaries avoids truncated chapters on large/slow streams.
     */
    fun getTextBytes(offset: Int, length: Int): ByteArray {
        require(offset >= 0 && length >= 0) { "MOBI 正文读取范围无效。" }
        val totalLength = textRecordOffsets.lastOrNull() ?: 0
        val endOffset = offset.toLong() + length.toLong()
        require(endOffset <= totalLength.toLong()) { "MOBI 正文分段超出文件范围。" }
        if (length == 0) return ByteArray(0)

        val end = endOffset.toInt()
        val result = ByteArray(length)
        var copied = 0
        for (recordIndex in 0 until palmdoc.numTextRecords) {
            val recordEnd = textRecordOffsets[recordIndex]
            val recordStart = if (recordIndex == 0) 0 else textRecordOffsets[recordIndex - 1]
            val copyStart = max(offset, recordStart)
            val copyEnd = min(end, recordEnd)
            if (copyStart >= copyEnd) continue

            val record = getTextRecord(recordIndex)
            val sourceStart = copyStart - recordStart
            val count = copyEnd - copyStart
            require(sourceStart >= 0 && sourceStart + count <= record.size) {
                "MOBI 正文记录长度与索引不一致。"
            }
            record.copyInto(result, copied, sourceStart, sourceStart + count)
            copied += count
            if (copied == length) break
        }
        require(copied == length) { "MOBI 正文记录不完整，无法读取完整章节。" }
        return result
    }

    fun getTextRecordInputStream(): InputStream {
        return object : InputStream() {

            private var index = -1
            private var bis: ByteArrayInputStream = emptyByteArrayInputStream
            private var available = textRecordOffsets.last()
            private var pos = 0

            override fun read(): Int {
                if (index >= palmdoc.numTextRecords) {
                    return -1
                }

                if (bis.available() == 0) {
                    if (++index >= palmdoc.numTextRecords) {
                        return -1
                    }
                    bis = getTextRecord(index).inputStream()
                }

                val b = bis.read()

                available--
                pos++

                return b
            }

            override fun skip(n: Long): Long {
                if (n == 0L) return 0L

                val n1 = min(available, n.toInt())

                if (n1 < bis.available()) {
                    bis.skip(n1.toLong())

                    available -= n1
                    pos += n1

                    return n1.toLong()
                }

                val bIndex = textRecordOffsets.binarySearch(pos + n1)
                index = abs(bIndex + 1)

                bis = getTextRecord(index).inputStream()

                val offset = textRecordOffsets.getOrNull(index - 1) ?: 0
                bis.skip((pos + n1 - offset).toLong())

                available -= n1
                pos += n1

                return n1.toLong()
            }

            override fun available(): Int {
                return available
            }

        }
    }

    private fun removeTrailingEntries(byteArray: ByteArray): ByteArray {
        if (trailingFlags == 0) return byteArray
        val multibyte = trailingFlags and 1 != 0
        val numTrailingEntries = (trailingFlags shr 1).countOneBits()
        val lastIndex = byteArray.lastIndex
        var extraSize = 0
        for (i in 0..<numTrailingEntries) {
            val endIndex = lastIndex - extraSize
            require(endIndex >= 0) { "MOBI 尾随数据长度无效。" }
            var value = 0
            // MOBI variable-length integers are read from at most the final
            // four bytes of the currently untrimmed record. The previous
            // inclusive range started at lastIndex - 4 and consumed five
            // bytes, shifting the decoded length for some books.
            for (j in max(0, endIndex - 3)..endIndex) {
                val byte = byteArray[j]
                if (byte and 0b1000_0000 != 0) value = 0
                value = (value shl 7) or (byte and 0b111_1111)
            }
            extraSize += value
            require(extraSize <= byteArray.size) { "MOBI 尾随数据超出记录范围。" }
        }
        if (multibyte) {
            val index = lastIndex - extraSize
            require(index in byteArray.indices) { "MOBI 多字节尾随数据无效。" }
            val byte = byteArray[index]
            extraSize += (byte and 0b11) + 1
        }
        require(extraSize <= byteArray.size) { "MOBI 尾随数据超出记录范围。" }
        return byteArray.copyOfRange(0, byteArray.size - extraSize)
    }

    fun getResource(index: Int): ByteBuffer {
        require(index >= 0) { "MOBI 资源索引不能为负数。" }
        require(resourceStart >= 0) { "MOBI 首个资源记录索引无效。" }
        val resourceRecord = resourceStart.toLong() + index.toLong()
        require(resourceRecord <= Int.MAX_VALUE && resourceRecord < pdbFile.recordCount.toLong()) {
            "MOBI 资源记录超出文件范围。"
        }

        // EXTH 125 declares the resource-record count. In dual KF7/KF8 files
        // those shared image/font records must also remain before BOUNDARY;
        // otherwise a bad URI can accidentally read KF8 text/index records as
        // an image and trigger confusing rendering failures.
        val declaredResourceCount = exth["numResources"] as? Int
        if (declaredResourceCount != null && declaredResourceCount >= 0) {
            require(index < declaredResourceCount) { "MOBI 资源索引超出声明数量。" }
        }
        if (kf8BoundaryOffset > 0) {
            require(resourceRecord < kf8BoundaryOffset.toLong()) {
                "MOBI 资源索引越过 KF8 BOUNDARY。"
            }
        }
        return pdbFile.getRecordData(resourceRecord.toInt())
    }

    fun getNCX(): List<NCX>? {
        val indxIndex = mobi.indx
        if (indxIndex < 0) return null

        // NCX is optional navigation metadata. A damaged or incomplete index
        // must not prevent an otherwise readable MOBI/AZW3 body from opening.
        val indexData = runCatching { getIndexData(indxIndex) }.getOrNull() ?: return null
        val items = indexData.table.mapIndexedNotNull { index, indexEntry ->
            val tagMap = indexEntry.tagMap
            val labelIndex = tagMap[3]?.tagValues?.firstOrNull() ?: return@mapIndexedNotNull null
            val label = indexData.cncx.get(labelIndex)?.takeIf { it.isNotBlank() }
                ?: return@mapIndexedNotNull null
            val offset = tagMap[1]?.tagValues?.firstOrNull()
            val position = tagMap[6]?.tagValues
            // KF6 navigation uses a file offset; KF8 uses a (fid, offset)
            // pair. Entries without either target are malformed and must not
            // be allowed to crash the entire book during section mapping.
            if (offset == null && position.isNullOrEmpty()) return@mapIndexedNotNull null
            if (!position.isNullOrEmpty() && position.size < 2) return@mapIndexedNotNull null
            NCX(
                index,
                offset,
                tagMap[2]?.tagValues?.firstOrNull(),
                label,
                tagMap[4]?.tagValues?.firstOrNull(),
                position,
                tagMap[21]?.tagValues?.firstOrNull(),
                tagMap[22]?.tagValues?.firstOrNull(),
                tagMap[23]?.tagValues?.firstOrNull(),
            )
        }
        if (items.isEmpty()) return null

        val parentItemMap = hashMapOf<Int, ArrayList<NCX>>()
        items.forEach { item ->
            val parent = item.parent ?: return@forEach
            if (items.none { it.index == parent }) return@forEach
            parentItemMap.getOrPut(parent) { arrayListOf() }.add(item)
        }

        fun getChildren(item: NCX, visited: Set<Int> = emptySet()): NCX {
            if (item.index in visited || item.firstChild == null) return item
            val nextVisited = visited + item.index
            item.children = parentItemMap[item.index]
                ?.filterNot { it.index in nextVisited }
                ?.map { getChildren(it, nextVisited) }
            return item
        }

        return items.filter { it.headingLevel == 0 }.map { getChildren(it) }.takeIf { it.isNotEmpty() }
    }

    fun getCover(): ByteArray? {
        val coverOffset = exth["coverOffset"] as? Int
        val thumbnailOffset = exth["thumbnailOffset"] as? Int

        if (coverOffset != null && coverOffset >= 0) {
            runCatching { getResource(coverOffset).array() }.getOrNull()?.let { return it }
        }

        if (thumbnailOffset != null && thumbnailOffset >= 0) {
            runCatching { getResource(thumbnailOffset).array() }.getOrNull()?.let { return it }
        }

        return null
    }

    fun getIndexData(indxIndex: Int): IndexData {
        val indxRecord = getRecord(indxIndex)
        val indx = readIndxHeader(indxRecord)
        indxRecord.position(indx.length)
        val tagxBuffer = indxRecord.slice()
        val tagx = readTagxHeader(tagxBuffer)
        val tagTable = readTagxTags(tagx, tagxBuffer)
        val cncx = readCncx(indxIndex, indx)

        val table = arrayListOf<IndexEntry>()

        for (i in 0..<indx.numRecords) {
            val indxBuffer = getRecord(indxIndex + 1 + i)
            val indxHeader = readIndxHeader(indxBuffer)
            val idxt = readIdxt(indxBuffer, indxHeader)
            for (j in 0..<indxHeader.numRecords) {
                val idxtOffset = idxt[j]
                val entry = readIndexEntry(indxBuffer, tagx, tagTable, idxtOffset)
                table.add(entry)
            }
        }

        return IndexData(table, cncx)
    }

    private fun readIndexEntry(
        indxBuffer: ByteBuffer,
        tagx: TagxHeader,
        tagTable: List<TagxTag>,
        idxtOffset: Int
    ): IndexEntry {
        val array = indxBuffer.array()

        val len = indxBuffer.readUInt8(idxtOffset)
        val label = indxBuffer.readString(idxtOffset + 1, len)

        val ptagxs = arrayListOf<Ptagx>()
        val startPos = idxtOffset + 1 + len
        var controlByteIndex = 0
        var pos = startPos + tagx.numControlBytes

        for (tag in tagTable) {
            if (tag.controlByte == 1) {
                controlByteIndex++
                continue
            }
            val offset = startPos + controlByteIndex
            var value = indxBuffer.readUInt8(offset) and tag.bitmask
            if (value == tag.bitmask) {
                if (tag.bitmask.countOneBits() > 1) {
                    var v = 0
                    for (a in pos..<min(pos + 4, array.size)) {
                        val byte = array[a]
                        v = (v shl 7) or (byte and 0b111_1111)
                        pos++
                        if (byte and 0b1000_0000 != 0) break
                    }
                    ptagxs.add(Ptagx(tag.tag, tag.numValues, null, v))
                } else {
                    ptagxs.add(Ptagx(tag.tag, tag.numValues, 1, null))
                }
            } else {
                var mask = tag.bitmask
                while ((mask and 1) == 0) {
                    mask = mask shr 1
                    value = value shr 1
                }
                ptagxs.add(Ptagx(tag.tag, tag.numValues, value, null))
            }
        }

        val tags = arrayListOf<IndexTag>()
        val tagMap = SparseArray<IndexTag>()

        for (ptagx in ptagxs) {
            val values = arrayListOf<Int>()
            if (ptagx.valueCount != null) {
                repeat(ptagx.valueCount * ptagx.tagValueCount) {
                    var v = 0
                    for (a in pos..<min(pos + 4, array.size)) {
                        val byte = array[a]
                        v = (v shl 7) or (byte and 0b111_1111)
                        pos++
                        if (byte and 0b1000_0000 != 0) break
                    }
                    values.add(v)
                }
            } else {
                var count = 0
                while (count < ptagx.valueBytes!!) {
                    var v = 0
                    for (a in pos..<min(pos + 4, array.size)) {
                        val byte = array[a]
                        v = (v shl 7) or (byte and 0b111_1111)
                        pos++
                        count++
                        if (byte and 0b1000_0000 != 0) break
                    }
                    values.add(v)
                }
            }
            val tag = IndexTag(ptagx.tag, values)
            tags.add(tag)
            tagMap[tag.tagId] = tag
        }

        return IndexEntry(label, tags, tagMap)
    }

    private fun readIdxt(buffer: ByteBuffer, indxHeader: IndxHeader): IntArray {
        return buffer.readUInt16Array(indxHeader.idxt + 4, indxHeader.numRecords)
    }

    private fun readTagxTags(tagx: TagxHeader, tagxBuffer: ByteBuffer): List<TagxTag> {
        val numTags = (tagx.length - 12) / 4
        val tags = arrayListOf<TagxTag>()
        tagxBuffer.position(12)
        for (i in 0..<numTags) {
            val tag = tagxBuffer.readUInt8()
            val numValues = tagxBuffer.readUInt8()
            val bitmask = tagxBuffer.readUInt8()
            val controlByte = tagxBuffer.readUInt8()
            tags.add(TagxTag(tag, numValues, bitmask, controlByte))
        }
        return tags
    }

    private fun readCncx(indxIndex: Int, indx: IndxHeader): SparseArray<String> {
        val cncx = SparseArray<String>()
        var cncxRecordOffset = 0
        for (i in 0..<indx.numCncx) {
            val record = getRecord(indxIndex + indx.numRecords + i + 1)
            val array = record.array()
            var pos = 0
            while (pos < array.size) {
                val index = pos
                var value = 0
                var length = 0
                for (a in pos..<min(pos + 4, array.size)) {
                    val byte = array[a]
                    value = (value shl 7) or (byte and 0b111_1111)
                    length++
                    if (byte and 0b1000_0000 != 0) break
                }
                pos += length
                val result = record.readString(pos, value, charset)
                pos += value
                cncx[cncxRecordOffset + index] = result
            }
            cncxRecordOffset += 0x10000
        }

        return cncx
    }

    private fun readIndxHeader(indx: ByteBuffer): IndxHeader {
        val magic = indx.readString(0, 4)
        if (magic != "INDX") {
            error("Invalid INDX record")
        }
        val length = indx.readUInt32(4)
        val type = indx.readUInt32(8)
        val idxt = indx.readUInt32(20)
        val numRecords = indx.readUInt32(24)
        val encoding = indx.readUInt32(28)
        val language = indx.readUInt32(32)
        val total = indx.readUInt32(36)
        val ordt = indx.readUInt32(40)
        val ligt = indx.readUInt32(44)
        val numLigt = indx.readUInt32(48)
        val numCncx = indx.readUInt32(52)

        return IndxHeader(
            magic, length, type, idxt, numRecords, encoding, language, total, ordt,
            ligt, numLigt, numCncx
        )
    }

    private fun readTagxHeader(buffer: ByteBuffer): TagxHeader {
        val magic = buffer.readString(0, 4)
        if (magic != "TAGX") {
            error("Invalid INDX record")
        }
        val length = buffer.readUInt32(4)
        val numControlBytes = buffer.readUInt32(8)

        return TagxHeader(magic, length, numControlBytes)
    }

    fun close() {
        pdbFile.close()
    }

    protected fun finalize() {
        close()
    }

    companion object {
        private val emptyByteArrayInputStream = ByteArrayInputStream(ByteArray(0))
    }

}
