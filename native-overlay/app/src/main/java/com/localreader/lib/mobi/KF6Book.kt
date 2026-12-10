package com.localreader.lib.mobi

import com.localreader.lib.mobi.entities.KF6Section
import com.localreader.lib.mobi.entities.MobiEntryHeaders
import com.localreader.lib.mobi.entities.NCX
import com.localreader.lib.mobi.entities.TOC
import java.nio.CharBuffer


/**
 * Kindle Format 6 Book
 */
class KF6Book(
    pdbFile: PDBFile,
    headers: MobiEntryHeaders,
    kf8BoundaryOffset: Int,
    resourceStart: Int
) : MobiBook(pdbFile, headers, kf8BoundaryOffset, resourceStart) {

    lateinit var sections: List<KF6Section>
    lateinit var sectionIdMap: LinkedHashMap<Int, ArrayList<TOC>>

    init {
        processSections()
        processNCX()
        processSectionsMap()
    }

    fun getResourceByHref(href: String): ByteArray? {
        val recindex = href.substringAfter("recindex:").toIntOrNull()?.takeIf { it > 0 } ?: return null
        return runCatching { getResource(recindex - 1).array() }.getOrNull()
    }

    fun getSectionText(section: KF6Section): String {
        return String(getTextBytes(section.start, section.length), charset)
    }

    fun getSectionByHref(href: String): KF6Section? {
        val index = getIndexByHref(href)
        return sections.getOrNull(index)
    }

    private fun processSectionsMap() {
        sectionIdMap = linkedMapOf()
        if (toc == null) {
            return
        }
        fun fmap(item: TOC) {
            val index = getIndexByHref(item.href)
            if (index == -1) return
            val array = sectionIdMap.getOrPut(index) { arrayListOf() }
            array.add(item)
            item.subitems?.forEach(::fmap)
        }
        toc!!.forEach(::fmap)
    }

    /**
     * Return the original byte position carried by a KF6 NCX target.
     * Section indices alone are insufficient: multiple chapter targets can
     * legitimately point into different positions of the same page-break section.
     */
    fun getTocPosition(href: String): Int? =
        href.substringAfter("filepos:").toIntOrNull()?.takeIf { it >= 0 }

    /** Read a half-open range from the original decompressed KF6 text stream. */
    fun getTextRange(start: Int, endExclusive: Int): String {
        val totalLength = sections.lastOrNull()?.end ?: 0
        require(start >= 0 && endExclusive >= start && endExclusive <= totalLength) {
            "MOBI 目录定位范围无效。"
        }
        return String(getTextBytes(start, endExclusive - start), charset)
    }

    private fun getIndexByHref(href: String): Int {
        val filepos = getTocPosition(href) ?: return -1
        return sections.indexOfFirst { it.end > filepos }
    }

    private fun processNCX() {
        val ncx = getNCX() ?: return
        fun fmap(item: NCX): TOC? {
            val filepos = item.offset ?: return null
            val href = "filepos:${filepos.toString().padStart(10, '0')}"
            val children = item.children.orEmpty().mapNotNull(::fmap)
            return TOC(item.label, href, children.takeIf { it.isNotEmpty() })
        }
        toc = ncx.mapNotNull(::fmap).takeIf { it.isNotEmpty() }
    }

    private fun processSections() {
        val sections = arrayListOf<KF6Section>()
        val pattern = mbpPagebreakRegex.toPattern()
        val inputStream = getTextRecordInputStream()
        val available = inputStream.available()
        val reader = inputStream.reader(Charsets.ISO_8859_1)
        var buffer = CharBuffer.allocate(4096)
        reader.read(buffer)
        buffer.flip()
        val matcher = pattern.matcher(buffer)
        var droppedOffset = 0
        var nextStart = 0
        var position = 0
        while (true) {
            if (!matcher.find()) {
                buffer.position(position)
                if (buffer.limit() == buffer.capacity()) {
                    if (position > 0) {
                        buffer.compact()
                    } else {
                        val newBuf = CharBuffer.allocate(buffer.capacity() * 2)
                        newBuf.put(buffer)
                        buffer = newBuf
                    }
                    droppedOffset += position
                    position = 0
                }
                if (reader.read(buffer) == -1) {
                    break
                }
                buffer.flip()
                matcher.reset(buffer)
            } else {
                val last = sections.lastOrNull()
                val index = sections.size
                val start = nextStart
                val end = matcher.start() + droppedOffset
                nextStart = matcher.end() + droppedOffset
                position = matcher.end()
                val length = end - start
                val href = "filepos:${start.toString().padStart(10, '0')}"
                val section = KF6Section(index, start, end, length, href)
                last?.next = section
                sections.add(section)
            }
        }
        if (nextStart > 0) {
            val last = sections.lastOrNull()
            val index = sections.size
            val start = nextStart
            val length = available - start
            val href = "filepos:${start.toString().padStart(10, '0')}"
            val section = KF6Section(index, start, available, length, href)
            last?.next = section
            sections.add(section)
        }

        // Some valid MOBI/KF6 books do not contain explicit <mbp:pagebreak>
        // markers. In that case the loop above finds no section boundaries and
        // previously returned an empty section list, which made the book appear
        // to open as a blank page. Keep the complete text as one readable section.
        if (sections.isEmpty() && available > 0) {
            sections.add(
                KF6Section(
                    index = 0,
                    start = 0,
                    end = available,
                    length = available,
                    href = "filepos:0000000000"
                )
            )
        }
        this.sections = sections
    }

    companion object {
        val mbpPagebreakRegex = "(?i)<\\s*(?:mbp:)?pagebreak[^>]*>".toRegex()
    }

}
