package com.localreader.lib.mobi.decompress

class Lz77Decompressor(private val textRecordSize: Int) : Decompressor {

    override fun decompress(data: ByteArray): ByteArray {
        // PalmDOC records normally expand to recordSize bytes. Use a growable
        // buffer because malformed headers must not turn a valid back-reference
        // into an ArrayIndexOutOfBoundsException. The hard cap also prevents a
        // corrupt stream from allocating unbounded memory.
        val maxOutputSize = 16 * 1024 * 1024
        var output = ByteArray(textRecordSize.coerceAtLeast(4096).coerceAtMost(maxOutputSize))
        var outputSize = 0
        var inputOffset = 0

        fun ensureCapacity(additional: Int) {
            require(additional >= 0 && outputSize.toLong() + additional <= maxOutputSize) {
                "PalmDOC 解压结果超过 16 MB，记录可能已损坏。"
            }
            val required = outputSize + additional
            if (required <= output.size) return
            var capacity = output.size
            while (capacity < required) {
                capacity = (capacity * 2).coerceAtMost(maxOutputSize)
            }
            output = output.copyOf(capacity)
        }

        fun writeByte(value: Byte) {
            ensureCapacity(1)
            output[outputSize++] = value
        }

        while (inputOffset < data.size) {
            val code = data[inputOffset++].toInt() and 0xFF
            when {
                code == 0 -> writeByte(0)
                code in 0x01..0x08 -> {
                    require(inputOffset + code <= data.size) {
                        "PalmDOC 字面量片段被截断。"
                    }
                    ensureCapacity(code)
                    data.copyInto(output, outputSize, inputOffset, inputOffset + code)
                    outputSize += code
                    inputOffset += code
                }
                code <= 0x7F -> writeByte(code.toByte())
                code >= 0xC0 -> {
                    writeByte(0x20)
                    writeByte((code xor 0x80).toByte())
                }
                else -> {
                    require(inputOffset < data.size) {
                        "PalmDOC 回溯引用缺少第二个字节。"
                    }
                    val pair = (code shl 8) or (data[inputOffset++].toInt() and 0xFF)
                    val length = (pair and 0x0007) + 3
                    val distance = (pair ushr 3) and 0x07FF
                    require(distance in 1..outputSize) {
                        "PalmDOC 回溯引用超出已解压正文范围。"
                    }
                    ensureCapacity(length)
                    repeat(length) {
                        // Re-read the growing output so overlapping references
                        // (for example distance=1) expand correctly.
                        output[outputSize] = output[outputSize - distance]
                        outputSize++
                    }
                }
            }
        }
        return output.copyOf(outputSize)
    }
}
