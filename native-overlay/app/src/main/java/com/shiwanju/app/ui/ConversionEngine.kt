package com.shiwanju.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.rendering.ImageType
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.hwpf.HWPFDocument
import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hslf.usermodel.HSLFTextShape
import org.apache.poi.hslf.usermodel.HSLFTable
import org.apache.poi.hslf.usermodel.HSLFPictureShape
import java.io.*
import java.util.zip.*
import javax.xml.parsers.DocumentBuilderFactory

data class ConversionOutput(
    val file: File,
    val mimeType: String,
    val extension: String,
    val displayName: String = file.name
)

object ConversionEngine {
    private fun createUniqueOutputFile(context: Context, baseName: String, extension: String): File {
        val safeBase = baseName.replace(Regex("[\\\\/:*?\\\"<>|]"), "_")
            .trim().take(40).ifBlank { "converted" }
        return File.createTempFile(safeBase + "_", "." + extension, context.cacheDir)
    }
    private const val MAX_BUFFERED_INPUT_BYTES = 64L * 1024L * 1024L

    /** Binary Excel is parsed separately from OOXML; formulas use cached values. */
    private fun legacyXlsSheets(bytes: ByteArray): List<DocBlock> {
        return HSSFWorkbook(ByteArrayInputStream(bytes)).use { book ->
            val formatter = DataFormatter(java.util.Locale.getDefault()).apply { setUseCachedValuesForFormulaCells(true) }
            val result = mutableListOf<DocBlock>()
            var total = 0L
            for (i in 0 until book.numberOfSheets) {
                if (book.isSheetHidden(i) || book.isSheetVeryHidden(i)) continue
                val sheet = book.getSheetAt(i)
                require(sheet.numMergedRegions <= 10000) { "旧版 Excel 合并区域数量超过支持上限" }
                val regions = (0 until sheet.numMergedRegions).map { sheet.getMergedRegion(it) }
                regions.forEach { region ->
                    require(region.firstRow >= 0 && region.firstColumn >= 0 &&
                        region.lastRow >= region.firstRow && region.lastColumn >= region.firstColumn &&
                        region.lastRow < 100000 && region.lastColumn < 1024) {
                        "旧版 Excel 合并区域坐标或范围无效"
                    }
                }
                // Sweep only vertically overlapping ranges; cap comparisons to avoid hostile
                // workbooks turning merge validation into a quadratic-time operation.
                val active = mutableListOf<org.apache.poi.ss.util.CellRangeAddress>()
                var comparisons = 0
                regions.sortedWith(compareBy({ it.firstRow }, { it.firstColumn })).forEach { current ->
                    active.removeAll { it.lastRow < current.firstRow }
                    active.forEach { previous ->
                        comparisons++
                        require(comparisons <= 1000000) { "旧版 Excel 合并区域关系过于复杂" }
                        require(current.lastColumn < previous.firstColumn || current.firstColumn > previous.lastColumn) {
                            "旧版 Excel 存在重叠的合并区域"
                        }
                    }
                    active.add(current)
                }
                val last = sheet.lastRowNum
                var width = 0
                for (row in sheet) width = maxOf(width, row.lastCellNum.toInt())
                for (region in regions) width = maxOf(width, region.lastColumn + 1)
                if (sheet.physicalNumberOfRows == 0 || width <= 0) continue
                val lastRow = maxOf(last, regions.maxOfOrNull { it.lastRow } ?: last)
                require(lastRow < 100000 && width <= 1024) { "旧版 Excel 工作表范围过大" }
                total += (lastRow.toLong() + 1) * width
                require(total <= 1000000L) { "旧版 Excel 单元格范围超过支持上限" }
                val merges = regions.map { region ->
                    DocumentBlock.TableMerge(region.firstRow, region.firstColumn, region.lastRow - region.firstRow + 1, region.lastColumn - region.firstColumn + 1)
                }
                val mergeAnchorColumnsByRow = merges.groupBy { it.row }
                    .mapValues { (_, rowMerges) -> rowMerges.map { it.column }.toHashSet() }
                val hiddenColumns = (0 until width).filter { sheet.isColumnHidden(it) }.toHashSet()
                val rows = (0..lastRow).map { rowIndex ->
                    val row = sheet.getRow(rowIndex)
                    val mergeAnchors = mergeAnchorColumnsByRow[rowIndex].orEmpty()
                    (0 until width).map { col ->
                        if ((row?.zeroHeight == true || col in hiddenColumns) && col !in mergeAnchors) return@map ""
                        val cell = row?.getCell(col)
                        if (cell == null) "" else formatter.formatCellValue(cell)
                    }
                }
                result.add(DocBlock(false, sheet.sheetName, pageBreakBefore = true))
                result.add(DocBlock(true, rows = rows, mergedCells = merges,
                    columnWidths = (0 until width).map { if (sheet.isColumnHidden(it)) 0f else sheet.getColumnWidth(it) / 256f },
                    rowHeights = (0..lastRow).map { rowIndex -> sheet.getRow(rowIndex)?.let { if (it.zeroHeight) 0f else it.heightInPoints } ?: sheet.defaultRowHeightInPoints }))
            }
            require(result.isNotEmpty()) { "旧版 Excel 没有可转换的工作表内容" }
            result
        }
    }

    private fun legacyXlsMarkdown(bytes: ByteArray): Triple<ByteArray, String, String> {
        fun escape(value: String) = value.replace("|", "\\|").replace("\r", " ").replace("\n", " ")
        val text = legacyXlsSheets(bytes).joinToString("\n\n") { block ->
            if (!block.isTable) "## " + block.text
            else buildString {
                val rows = block.rows
                if (block.mergedCells.isNotEmpty()) {
                    val anchors = block.mergedCells.associateBy { it.row to it.column }
                    val covered = block.mergedCells.flatMap { merge ->
                        (merge.row until merge.row + merge.rowSpan).flatMap { row ->
                            (merge.column until merge.column + merge.columnSpan).map { col -> row to col }
                        }.filter { it != (merge.row to merge.column) }
                    }.toSet()
                    fun html(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>")
                    appendLine("<table>")
                    rows.forEachIndexed { rowIndex, row ->
                        append("<tr>")
                        row.forEachIndexed { col, value ->
                            if ((rowIndex to col) !in covered) {
                                val merge = anchors[rowIndex to col]
                                append("<td")
                                if (merge != null) append(" rowspan=\"").append(merge.rowSpan).append("\" colspan=\"").append(merge.columnSpan).append("\"")
                                append(">").append(html(value)).append("</td>")
                            }
                        }
                        appendLine("</tr>")
                    }
                    appendLine("</table>")
                } else if (rows.isNotEmpty()) {
                    appendLine("| " + rows.first().joinToString(" | ") { escape(it) } + " |")
                    appendLine("| " + rows.first().joinToString(" | ") { "---" } + " |")
                    rows.drop(1).forEach { appendLine("| " + it.joinToString(" | ") { value -> escape(value) } + " |") }
                }
            }.trimEnd()
        }
        return Triple(text.toByteArray(Charsets.UTF_8), "md", "text/markdown")
    }

    private fun legacyWordBlocks(bytes: ByteArray): List<DocBlock> =
        HWPFDocument(ByteArrayInputStream(bytes)).use { doc ->
            val range = doc.range
            require(range.numParagraphs() <= 100000) { "旧版 Word 段落数量超过支持上限" }
            val blocks = mutableListOf<DocBlock>()
            var index = 0
            var totalImageBytes = 0L
            var totalCells = 0L
            fun clean(text: String) = org.apache.poi.hwpf.usermodel.Range.stripFields(text)
                .replace("\u0001", "").replace("\u0007", "\n").trimEnd('\r', '\n')
            fun images(paragraph: org.apache.poi.hwpf.usermodel.Paragraph): List<DocBlock> {
                val result = mutableListOf<DocBlock>()
                for (c in 0 until paragraph.numCharacterRuns()) {
                    val run = paragraph.getCharacterRun(c)
                    if (!run.text().contains('\u0001') || !doc.picturesTable.hasPicture(run)) continue
                    val data = doc.picturesTable.extractPicture(run, true)?.content ?: continue
                    totalImageBytes += data.size
                    require(data.size <= 16 * 1024 * 1024 && totalImageBytes <= 64L * 1024 * 1024) { "旧版 Word 图片数据超过支持上限" }
                    if (imageMimeType(data) != null) result.add(DocBlock(false, imageBytes = data))
                }
                return result
            }
            while (index < range.numParagraphs()) {
                val paragraph = range.getParagraph(index)
                if (paragraph.isInTable) {
                    val table = range.getTable(paragraph)
                    require(table.numRows() <= 10000) { "旧版 Word 表格行数超过支持上限" }
                    val tableImages = mutableListOf<DocBlock>()
                    val rows = (0 until table.numRows()).map { rowIndex ->
                        val row = table.getRow(rowIndex)
                        require(row.numCells() <= 1024) { "旧版 Word 表格列数超过支持上限" }
                        totalCells += row.numCells()
                        require(totalCells <= 1000000L) { "旧版 Word 表格单元格数量超过支持上限" }
                        (0 until row.numCells()).map { col ->
                            val cell = row.getCell(col)
                            for (p in 0 until cell.numParagraphs()) tableImages.addAll(images(cell.getParagraph(p)))
                            clean(cell.text())
                        }
                    }
                    if (rows.isNotEmpty()) blocks.add(DocBlock(true, rows = rows))
                    blocks.addAll(tableImages)
                    val end = table.endOffset
                    do { index++ } while (index < range.numParagraphs() && range.getParagraph(index).startOffset < end)
                } else {
                    val text = clean(paragraph.text())
                    if (text.isNotBlank()) blocks.add(DocBlock(false, text))
                    blocks.addAll(images(paragraph))
                    index++
                }
            }
            // Header stories are separate from the main document range.
            // Preserve their stored order without claiming physical page placement.
            val headerRange = doc.headerStoryRange
            require(headerRange.numParagraphs() <= 10000) { "旧版 Word 页眉页脚数量超过支持上限" }
            val headerBlocks = mutableListOf<DocBlock>()
            for (p in 0 until headerRange.numParagraphs()) {
                val paragraph = headerRange.getParagraph(p)
                val value = clean(paragraph.text())
                if (value.isNotBlank()) headerBlocks.add(DocBlock(false, value))
                headerBlocks.addAll(images(paragraph))
            }
            if (headerBlocks.isNotEmpty()) {
                blocks.add(DocBlock(false, "页眉 / 页脚"))
                blocks.addAll(headerBlocks)
            }
            blocks
        }

    private fun legacyWordLines(bytes: ByteArray): List<String> =
        legacyWordBlocks(bytes).flatMap { block ->
            if (block.isTable) block.rows.map { it.joinToString("\t") }
            else if (block.imageBytes != null) emptyList()
            else listOf(block.text)
        }

    private fun legacyWordDocument(title: String, bytes: ByteArray): StructuredDocument =
        StructuredDocument(title, "doc", legacyWordBlocks(bytes).map { block ->
            when { block.isTable -> DocumentBlock.Table(block.rows, headerRow = false); block.imageBytes != null -> DocumentBlock.Image(altText = "Word 文档图片", mediaType = imageMimeType(block.imageBytes), bytes = block.imageBytes); else -> DocumentBlock.Paragraph(block.text) }
        })

    private fun legacyPptDocument(title: String, bytes: ByteArray): StructuredDocument =
        HSLFSlideShow(ByteArrayInputStream(bytes)).use { deck ->
            require(deck.slides.size <= 10000) { "旧版 PPT 幻灯片数量超过支持上限" }
            val blocks = mutableListOf<DocumentBlock>()
            var totalPictureBytes = 0L
            deck.slides.forEachIndexed { index, slide ->
                blocks.add(DocumentBlock.Heading("幻灯片 " + (index + 1), 2))
                slide.shapes.sortedWith(compareBy<org.apache.poi.hslf.usermodel.HSLFShape>({ legacyShapeCoordinate(it, "y") }, { legacyShapeCoordinate(it, "x") })).forEach { shape ->
                    when (shape) {
                        is HSLFTable -> {
                            require(shape.numberOfRows <= 10000 && shape.numberOfColumns <= 1024) { "旧版 PPT 表格范围过大" }
                            val rows = (0 until shape.numberOfRows).map { row ->
                                (0 until shape.numberOfColumns).map { col -> shape.getCell(row, col)?.text.orEmpty() }
                            }
                            if (rows.isNotEmpty()) blocks.add(DocumentBlock.Table(rows, headerRow = false))
                        }
                        is HSLFTextShape -> shape.text?.takeIf { it.isNotBlank() }?.let { blocks.add(DocumentBlock.Paragraph(it)) }
                        is HSLFPictureShape -> {
                            val data = shape.pictureData?.data
                            if (data != null && imageMimeType(data) != null) {
                                totalPictureBytes += data.size
                                require(data.size <= 16 * 1024 * 1024 && totalPictureBytes <= 64L * 1024 * 1024) {
                                    "旧版 PPT 图片数据超过支持上限"
                                }
                                blocks.add(DocumentBlock.Image(altText = "幻灯片图片", mediaType = imageMimeType(data), bytes = data))
                            }
                        }
                    }
                }
            }
            StructuredDocument(title, "ppt", blocks)
        }

    /** Read POI geometry through reflection so Android does not link java.awt types. */
    private fun legacyShapeCoordinate(shape: Any, coordinate: String): Double {
        return runCatching {
            val anchor = shape.javaClass.methods.first { it.name == "getAnchor" && it.parameterCount == 0 }.invoke(shape)
                ?: return@runCatching 0.0
            val getter = "get" + coordinate.replaceFirstChar { it.uppercase() }
            (anchor.javaClass.methods.first { it.name == getter && it.parameterCount == 0 }.invoke(anchor) as? Number)?.toDouble() ?: 0.0
        }.getOrDefault(0.0)
    }

    private fun legacyGeometryValue(target: Any, getter: String): Float {
        return runCatching {
            (target.javaClass.methods.first { it.name == getter && it.parameterCount == 0 }.invoke(target) as? Number)?.toFloat() ?: 0f
        }.getOrDefault(0f)
    }

    /** One PDF page per binary slide; retain slide geometry rather than flattening content. */
    private fun legacyPptToPdf(bytes: ByteArray): Triple<ByteArray,String,String> {
        val pdf = PdfDocument()
        try {
            HSLFSlideShow(ByteArrayInputStream(bytes)).use { deck ->
                val size = deck.javaClass.methods.first { it.name == "getPageSize" && it.parameterCount == 0 }.invoke(deck)
                    ?: error("旧版 PPT 页面尺寸缺失")
                val pageWidth = legacyGeometryValue(size, "getWidth")
                val pageHeight = legacyGeometryValue(size, "getHeight")
                require(pageWidth > 0f && pageHeight > 0f && deck.slides.isNotEmpty() && deck.slides.size <= 10000) { "旧版 PPT 页面尺寸或数量无效" }
                val scale = 960f / pageWidth
                val height = (pageHeight * scale).toInt().coerceIn(1, 1800)
                var totalPictureBytes = 0L
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 18f }
                val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; style = Paint.Style.STROKE; strokeWidth = 1f }
                deck.slides.forEachIndexed { index, slide ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(960, height, index + 1).create())
                    try {
                        slide.shapes.forEach { shape ->
                            val a = runCatching { shape.javaClass.methods.first { it.name == "getAnchor" && it.parameterCount == 0 }.invoke(shape) }.getOrNull() ?: return@forEach
                            val x = legacyGeometryValue(a, "getX") * scale; val y = legacyGeometryValue(a, "getY") * scale
                            val w = legacyGeometryValue(a, "getWidth") * scale; val h = legacyGeometryValue(a, "getHeight") * scale
                            if (w <= 0f || h <= 0f) return@forEach
                            val canvas = page.canvas
                            val save = canvas.save()
                            canvas.clipRect(x, y, x + w, y + h)
                            when (shape) {
                                is HSLFTable -> {
                                    val rows = shape.numberOfRows; val cols = shape.numberOfColumns
                                    require(rows in 1..10000 && cols in 1..1024) { "旧版 PPT 表格范围过大" }
                                    val cw = w / cols; val ch = h / rows
                                    for (row in 0 until rows) for (col in 0 until cols) {
                                        val cx = x + col * cw; val cy = y + row * ch
                                        canvas.drawRect(cx, cy, cx + cw, cy + ch, grid)
                                        val cellSave = canvas.save()
                                        canvas.clipRect(cx, cy, cx + cw, cy + ch)
                                        val value = shape.getCell(row, col)?.text.orEmpty().replace('\n', ' ').replace('\r', ' ')
                                        var line = ""; var ty = cy + 16f
                                        for (c in value) {
                                            if (line.isNotEmpty() && paint.measureText(line + c) > (cw - 8f).coerceAtLeast(1f)) {
                                                canvas.drawText(line, cx + 4f, ty, paint); line = ""; ty += 20f
                                            }
                                            line += c
                                        }
                                        if (line.isNotEmpty()) canvas.drawText(line, cx + 4f, ty, paint)
                                        canvas.restoreToCount(cellSave)
                                    }
                                }
                                is HSLFTextShape -> {
                                    var ty = y + 20f
                                    shape.text.orEmpty().split(Regex("[\\r\\n]+")).forEach { paragraph ->
                                        var line = ""
                                        for (c in paragraph) {
                                            if (line.isNotEmpty() && paint.measureText(line + c) > (w - 8f).coerceAtLeast(1f)) {
                                                canvas.drawText(line, x + 4f, ty, paint); line = ""; ty += 22f
                                            }
                                            line += c
                                        }
                                        if (line.isNotEmpty()) canvas.drawText(line, x + 4f, ty, paint)
                                        ty += 22f
                                    }
                                }
                                is HSLFPictureShape -> {
                                    val data = shape.pictureData?.data
                                    if (data != null && imageMimeType(data) != null) {
                                        totalPictureBytes += data.size
                                        require(data.size <= 16 * 1024 * 1024 && totalPictureBytes <= 64L * 1024 * 1024) {
                                            "旧版 PPT 图片数据超过支持上限"
                                        }
                                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                        BitmapFactory.decodeByteArray(data, 0, data.size, options)
                                        if (options.outWidth > 0 && options.outHeight > 0) {
                                            var sample = 1
                                            while (maxOf(options.outWidth, options.outHeight) / sample > 2048) sample *= 2
                                            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
                                            if (bitmap != null) {
                                                canvas.drawBitmap(bitmap, null, android.graphics.RectF(x, y, x + w, y + h), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                                                bitmap.recycle()
                                            }
                                        }
                                    }
                                }
                            }
                            canvas.restoreToCount(save)
                        }
                    } finally { pdf.finishPage(page) }
                }
            }
            val out = ByteArrayOutputStream(); pdf.writeTo(out)
            return Triple(out.toByteArray(), "pdf", "application/pdf")
        } finally { pdf.close() }
    }

    private fun readBoundedInput(context: Context, uri: Uri): ByteArray {
        val output = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_BUFFERED_INPUT_BYTES) {
                    "文件超过 64 MB。当前版本暂不支持超大文件，请先压缩或拆分文件后再转换"
                }
                output.write(buffer, 0, count)
            }
        } ?: error("无法读取所选文件")
        return output.toByteArray()
    }

    fun convert(context: Context, uri: Uri, taskId: String, pdfImageFormat: String = "png"): ConversionOutput {
        if (taskId == "pdf_image") {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else "document.pdf"
            } ?: "document.pdf"
            val base = name.substringBeforeLast('.', "document").ifBlank { "document" }
            return pdfToImagesFile(context, uri, base, pdfImageFormat)
        }
        if (taskId == "image_pdf") {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else "converted"
            } ?: "converted"
            val base = name.substringBeforeLast('.', "converted").ifBlank { "converted" }
            return imageToPdf(context, uri, base)
        }
        val input = readBoundedInput(context, uri)
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else "converted"
        } ?: "converted"
        val base = name.substringBeforeLast('.', "converted").ifBlank { "converted" }
        val ole = input.size >= 8 && input.take(8).map { it.toInt() and 255 } == listOf(208,207,17,224,161,177,26,225)
        val rtf = input.take(5).toByteArray().toString(Charsets.US_ASCII) == "{\\rtf"
        if (rtf && taskId in setOf("word_md", "word_pdf", "word_txt")) {
            error("RTF 格式尚未接入可靠的解析器，暂不支持转换")
        }
        val result = when (taskId) {
            "pdf_word" -> pdfToDocx(context, input)
            "pdf_excel" -> pdfToXlsx(context, input)
            "pdf_md" -> markdownOutput(pdfStructuredDocument(base, context, input))
            "word_md" -> markdownOutput(if (ole) legacyWordDocument(base, input) else docxStructuredDocument(base, input))
            "excel_md" -> if (ole) legacyXlsMarkdown(input) else markdownOutput(xlsxStructuredDocument(base, input))
            "ppt_md" -> markdownOutput(if (ole) legacyPptDocument(base, input) else pptStructuredDocument(base, input))
            "txt_md" -> markdownOutput(textStructuredDocument(base, input))
            "csv_md" -> markdownOutput(csvStructuredDocument(base, input))
            "html_md" -> markdownOutput(htmlStructuredDocument(base, input))
            "json_md" -> markdownOutput(codeStructuredDocument(base, "json", input))
            "xml_md" -> markdownOutput(codeStructuredDocument(base, "xml", input))
            "word_pdf" -> if (ole) blocksToPdf(legacyWordBlocks(input)) else docxToPdf(input)
            "word_txt" -> Triple((if (ole) legacyWordLines(input) else docxLines(input)).joinToString("\n").toByteArray(Charsets.UTF_8), "txt", "text/plain")
            "excel_pdf" -> rowsToPdf(if (ole) legacyXlsSheets(input) else xlsxSheets(input))
            "ppt_pdf" -> if (ole) legacyPptToPdf(input) else pptToPdf(input)
            else -> error("该转换类型尚未接入转换引擎")
        }
        val displayName = base.replace(Regex("[\\\\/:*?\\\"<>|]"), "_") + "." + result.second
        val file = createUniqueOutputFile(context, base, result.second)
        try {
            FileOutputStream(file).use { it.write(result.first) }
        } catch (error: Throwable) {
            runCatching { file.delete() }
            throw error
        }
        return ConversionOutput(file, result.third, result.second, displayName)
    }


    /** Reuses existing OOXML parsers; preview is a content approximation, not Office pagination. */
    data class SlidePreviewItem(val x: Long, val y: Long, val width: Long, val height: Long, val text: String, val image: ByteArray?)
    data class SlidePreview(val width: Long, val height: Long, val items: List<SlidePreviewItem>, val backgroundColor: Int = android.graphics.Color.WHITE)

    data class WordPageGeometry(val widthTwips: Float, val heightTwips: Float, val leftTwips: Float, val topTwips: Float, val rightTwips: Float, val bottomTwips: Float)

    fun firstWordPageGeometry(context: Context, uri: Uri): WordPageGeometry? {
        val bytes = readBoundedInput(context, uri)
        validatePreviewArchive(bytes)
        val document = parseXml(entries(bytes)["word/document.xml"] ?: return null)
        val section = document.getElementsByTagNameNS("*", "sectPr").item(0) as? org.w3c.dom.Element
        val size = section?.getElementsByTagNameNS("*", "pgSz")?.item(0) as? org.w3c.dom.Element
        val margins = section?.getElementsByTagNameNS("*", "pgMar")?.item(0) as? org.w3c.dom.Element
        fun attr(element: org.w3c.dom.Element?, name: String, fallback: Float): Float {
            if (element == null) return fallback
            val raw = element.getAttributeNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main", name)
                .ifEmpty { element.getAttribute("w:$name") }
            return raw.toFloatOrNull()?.takeIf { it > 0f } ?: fallback
        }
        val width = attr(size, "w", 11906f)
        val height = attr(size, "h", 16838f)
        return WordPageGeometry(width, height,
            attr(margins, "left", 1440f), attr(margins, "top", 1440f),
            attr(margins, "right", 1440f), attr(margins, "bottom", 1440f))
    }

    data class SheetPreviewGeometry(val columns: List<Float>, val rows: List<Float>)

    fun firstSheetGeometry(context: Context, uri: Uri): SheetPreviewGeometry? {
        val bytes = readBoundedInput(context, uri)
        validatePreviewArchive(bytes)
        val files = entries(bytes)
        val workbook = files["xl/workbook.xml"] ?: return null
        val sheets = parseXml(workbook).getElementsByTagNameNS("*", "sheet")
        if (sheets.length == 0) return null
        val sheet = sheets.item(0) as org.w3c.dom.Element
        val id = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id").ifEmpty { sheet.getAttribute("r:id") }
        val rels = files["xl/_rels/workbook.xml.rels"] ?: return null
        val nodes = parseXml(rels).getElementsByTagNameNS("*", "Relationship")
        val target = (0 until nodes.length).map { nodes.item(it) as org.w3c.dom.Element }.firstOrNull { it.getAttribute("Id") == id }?.getAttribute("Target") ?: return null
        val stack = mutableListOf<String>()
        val path = if (target.startsWith("/")) target.drop(1) else "xl/" + target
        path.split('/').forEach { when (it) { "", "." -> Unit; ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex); else -> stack.add(it) } }
        val xml = files[stack.joinToString("/")] ?: return null
        val doc = parseXml(xml)
        val defaults = doc.getElementsByTagNameNS("*", "sheetFormatPr").item(0) as? org.w3c.dom.Element
        val defaultColumn = defaults?.getAttribute("defaultColWidth")?.toFloatOrNull()?.takeIf { it > 0f } ?: 8.43f
        val defaultRow = defaults?.getAttribute("defaultRowHeight")?.toFloatOrNull()?.takeIf { it > 0f } ?: 15f
        val widths = MutableList(10) { defaultColumn }
        val heights = MutableList(16) { defaultRow }
        val cols = doc.getElementsByTagNameNS("*", "col")
        for (i in 0 until cols.length) {
            val col = cols.item(i) as org.w3c.dom.Element
            val start = col.getAttribute("min").toIntOrNull() ?: continue
            val end = col.getAttribute("max").toIntOrNull() ?: continue
            val width = if (col.getAttribute("hidden") in setOf("1", "true", "TRUE")) 0f else col.getAttribute("width").toFloatOrNull()?.coerceAtLeast(0f) ?: defaultColumn
            for (n in start.coerceAtLeast(1)..end.coerceAtMost(widths.size)) widths[n-1] = width
        }
        val rows = doc.getElementsByTagNameNS("*", "row")
        for (i in 0 until rows.length) {
            val row = rows.item(i) as org.w3c.dom.Element
            val n = row.getAttribute("r").toIntOrNull() ?: continue
            if (n !in 1..heights.size) continue
            heights[n-1] = if (row.getAttribute("hidden") in setOf("1", "true", "TRUE")) 0f else row.getAttribute("ht").toFloatOrNull()?.coerceAtLeast(0f) ?: defaultRow
        }
        return SheetPreviewGeometry(widths, heights)
    }

    fun firstSlidePreview(context: Context, uri: Uri): SlidePreview? {
        val bytes = readBoundedInput(context, uri)
        validatePreviewArchive(bytes)
        val files = entries(bytes)
        fun part(base: String, target: String): String {
            val stack = mutableListOf<String>()
            val full = if (target.startsWith("/")) target.drop(1) else base.substringBeforeLast('/') + "/" + target
            full.split('/').forEach { when (it) { "", "." -> Unit; ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex); else -> stack.add(it) } }
            return stack.joinToString("/")
        }
        fun relations(path: String): Map<String, String> {
            val relPath = path.substringBeforeLast('/') + "/_rels/" + path.substringAfterLast('/') + ".rels"
            val data = files[relPath] ?: return emptyMap()
            val nodes = parseXml(data).getElementsByTagNameNS("*", "Relationship")
            return (0 until nodes.length).map { nodes.item(it) as org.w3c.dom.Element }
                .filter { it.getAttribute("TargetMode") != "External" }
                .associate { it.getAttribute("Id") to part(path, it.getAttribute("Target")) }
        }
        fun child(e: org.w3c.dom.Element, name: String): org.w3c.dom.Element? {
            val nodes = e.getElementsByTagNameNS("*", name)
            return if (nodes.length > 0) nodes.item(0) as org.w3c.dom.Element else null
        }
        val presentationPath = "ppt/presentation.xml"
        val presentation = parseXml(files[presentationPath] ?: return null)
        val slideIds = presentation.getElementsByTagNameNS("*", "sldId")
        if (slideIds.length == 0) return null
        val firstId = slideIds.item(0) as org.w3c.dom.Element
        val relId = firstId.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id").ifEmpty { firstId.getAttribute("r:id") }
        val slidePath = relations(presentationPath)[relId] ?: return null
        val slide = parseXml(files[slidePath] ?: return null)
        val size = presentation.getElementsByTagNameNS("*", "sldSz").item(0) as? org.w3c.dom.Element
        val width = size?.getAttribute("cx")?.toLongOrNull()?.takeIf { it > 0 } ?: 12192000L
        val height = size?.getAttribute("cy")?.toLongOrNull()?.takeIf { it > 0 } ?: 6858000L
        val slideRelations = relations(slidePath)
        var backgroundColor = android.graphics.Color.WHITE
        val backgrounds = slide.getElementsByTagNameNS("*", "bg")
        if (backgrounds.length > 0) {
            val bg = backgrounds.item(0) as org.w3c.dom.Element
            val rgb = bg.getElementsByTagNameNS("*", "srgbClr")
            if (rgb.length > 0) {
                val hex = (rgb.item(0) as org.w3c.dom.Element).getAttribute("val")
                if (hex.matches(Regex("[0-9A-Fa-f]{6}"))) {
                    backgroundColor = android.graphics.Color.rgb(
                        hex.substring(0, 2).toInt(16), hex.substring(2, 4).toInt(16), hex.substring(4, 6).toInt(16)
                    )
                }
            }
        }
        val items = mutableListOf<SlidePreviewItem>()
        val tree = slide.getElementsByTagNameNS("*", "spTree").item(0) as? org.w3c.dom.Element ?: return null
        val children = tree.childNodes
        for (index in 0 until children.length) {
            val shape = children.item(index) as? org.w3c.dom.Element ?: continue
            if (shape.localName !in setOf("sp", "pic")) continue
            val transform = child(shape, "xfrm") ?: continue
            val offset = child(transform, "off") ?: continue
            val extent = child(transform, "ext") ?: continue
            val x = offset.getAttribute("x").toLongOrNull() ?: continue
            val y = offset.getAttribute("y").toLongOrNull() ?: continue
            val w = extent.getAttribute("cx").toLongOrNull()?.takeIf { it > 0 } ?: continue
            val h = extent.getAttribute("cy").toLongOrNull()?.takeIf { it > 0 } ?: continue
            val paragraphs = shape.getElementsByTagNameNS("*", "p")
            val lines = (0 until paragraphs.length).map { n ->
                val texts = (paragraphs.item(n) as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
                (0 until texts.length).joinToString("") { texts.item(it).textContent.orEmpty() }
            }
            val blip = child(shape, "blip")
            val imageId = blip?.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed").orEmpty()
            val image = slideRelations[imageId]?.let { files[it] }
            val text = lines.joinToString("\n").trim()
            if (text.isNotEmpty() || image != null) items.add(SlidePreviewItem(x, y, w, h, text, image))
        }
        return SlidePreview(width, height, items, backgroundColor).takeIf { it.items.isNotEmpty() }
    }

    fun officePreviewBlocks(context: Context, uri: Uri, extension: String): List<DocumentBlock> {
        val bytes = readBoundedInput(context, uri)
        validatePreviewArchive(bytes)
        val document = when (extension) {
            "docx" -> docxStructuredDocument("", bytes)
            "xlsx" -> xlsxStructuredDocument("", bytes)
            "pptx" -> pptStructuredDocument("", bytes)
            else -> return emptyList()
        }
        val result = mutableListOf<DocumentBlock>()
        var sections = 0
        for (block in document.blocks) {
            if (block is DocumentBlock.PageBreak) break
            if (block is DocumentBlock.Heading &&
                (extension == "xlsx" || (extension == "pptx" && block.text.startsWith("幻灯片 ")))) {
                if (sections++ > 0) break
            }
            result.add(block)
            if (result.size >= 24) break
        }
        return result
    }

    /** Validate actual inflated bytes before invoking the shared OOXML parsers. */
    private fun validatePreviewArchive(bytes: ByteArray) {
        var expanded = 0L
        var count = 0
        val buffer = ByteArray(8192)
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++count <= 2048) { "预览文件包含过多压缩条目" }
                if (!entry.isDirectory) {
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        expanded += n
                        require(expanded <= 64L * 1024 * 1024) { "预览文件解压内容超过限制" }
                    }
                }
                zip.closeEntry()
            }
        }
    }

    fun pdfPageCount(context: Context, uri: Uri): Int {
        PDFBoxResourceLoader.init(context.applicationContext)
        val bytes = readBoundedInput(context, uri)
        return PDDocument.load(ByteArrayInputStream(bytes)).use { it.numberOfPages }
    }

    fun managePdf(context: Context, uris: List<Uri>, pageOrder: List<Int>, selectedPages: Set<Int>, action: String, rotationDegrees: Int = 90): ConversionOutput {
        PDFBoxResourceLoader.init(context.applicationContext)
        require(uris.isNotEmpty()) { "请先选择 PDF 文件" }
        require(action != "rotate" || rotationDegrees in setOf(90, 180, 270)) { "不支持的旋转角度" }
        val name = context.contentResolver.query(uris.first(), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else "document.pdf"
        } ?: "document.pdf"
        val base = name.substringBeforeLast('.', "document").ifBlank { "document" }
        val output = ByteArrayOutputStream()
        val extension: String
        val mime: String
        when (action) {
            "merge" -> {
                val merged = PDDocument()
                try {
                    uris.forEach { uri ->
                        val bytes = readBoundedInput(context, uri)
                        PDDocument.load(ByteArrayInputStream(bytes)).use { source ->
                            for (index in 0 until source.numberOfPages) merged.importPage(source.getPage(index))
                        }
                    }
                    require(merged.numberOfPages > 0) { "没有可合并的页面" }
                    merged.save(output)
                } finally { merged.close() }
                extension = "pdf"; mime = "application/pdf"
            }
            "split" -> {
                val bytes = readBoundedInput(context, uris.first())
                PDDocument.load(ByteArrayInputStream(bytes)).use { source ->
                    require(selectedPages.isNotEmpty()) { "请选择需要拆分的页面" }
                    ZipOutputStream(output).use { zip ->
                        pageOrder.filter { it in selectedPages }.forEach { index ->
                            val single = PDDocument()
                            try {
                                single.importPage(source.getPage(index))
                                val pageOut = ByteArrayOutputStream()
                                single.save(pageOut)
                                zip.putNextEntry(ZipEntry("page_" + (index + 1) + ".pdf"))
                                zip.write(pageOut.toByteArray())
                                zip.closeEntry()
                            } finally { single.close() }
                        }
                    }
                }
                extension = "zip"; mime = "application/zip"
            }
            else -> {
                val bytes = readBoundedInput(context, uris.first())
                PDDocument.load(ByteArrayInputStream(bytes)).use { source ->
                    val outputDoc = PDDocument()
                    try {
                        val order = when (action) {
                            "extract" -> pageOrder.filter { it in selectedPages }
                            "delete" -> pageOrder.filterNot { it in selectedPages }
                            else -> pageOrder
                        }
                        require(order.isNotEmpty()) { "操作后没有剩余页面" }
                        order.forEach { index ->
                            val page = source.getPage(index)
                            if (action == "rotate" && index in selectedPages) page.rotation = (page.rotation + rotationDegrees) % 360
                            outputDoc.importPage(page)
                        }
                        outputDoc.save(output)
                    } finally { outputDoc.close() }
                }
                extension = "pdf"; mime = "application/pdf"
            }
        }
        val file = File(context.cacheDir, base + "_" + action + "." + extension)
        FileOutputStream(file).use { it.write(output.toByteArray()) }
        return ConversionOutput(file, mime, extension)
    }

    private fun markdownOutput(document: StructuredDocument): Triple<ByteArray, String, String> {
        val imageBlocks = document.blocks.filterIsInstance<DocumentBlock.Image>()
        val usableImages = imageBlocks.filter { it.bytes != null && it.bytes.isNotEmpty() }
        val markdown = DocumentMarkdownWriter.write(document).toByteArray(Charsets.UTF_8)
        if (usableImages.isEmpty()) return Triple(markdown, "md", "text/markdown")

        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(ZipEntry(document.title.ifBlank { "document" }.safeArchiveName() + ".md"))
            zip.write(markdown)
            zip.closeEntry()
            var imageIndex = 0
            imageBlocks.forEach { image ->
                imageIndex++
                val bytes = image.bytes
                if (bytes != null && bytes.isNotEmpty()) {
                    val extension = when (image.mediaType?.lowercase()) {
                        "image/jpeg", "image/jpg" -> "jpg"
                        "image/webp" -> "webp"
                        "image/gif" -> "gif"
                        "image/bmp" -> "bmp"
                        else -> "png"
                    }
                    zip.putNextEntry(ZipEntry("images/image_" + imageIndex.toString().padStart(3, '0') + "." + extension))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }
        return Triple(archive.toByteArray(), "zip", "application/zip")
    }

    private fun String.safeArchiveName(): String =
        replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "document" }

    private fun pdfStructuredDocument(title: String, context: Context, bytes: ByteArray): StructuredDocument {
        val pages = pdfLayouts(context, bytes)
        val blocks = mutableListOf<DocumentBlock>()
        pages.forEachIndexed { pageIndex, page ->
            if (pageIndex > 0) blocks.add(DocumentBlock.PageBreak(pageIndex + 1))
            var index = 0
            while (index < page.rows.size) {
                val row = page.rows[index]
                if (row.cells.size >= 2) {
                    val run = mutableListOf<PdfRow>()
                    var cursor = index
                    while (cursor < page.rows.size && page.rows[cursor].cells.size == row.cells.size) {
                        run.add(page.rows[cursor]); cursor++
                    }
                    if (run.size >= 2 && tableBlock(run)) {
                        blocks.add(DocumentBlock.Table(run.map { it.cells.map(PdfCell::text) }, page = pageIndex + 1))
                        index = cursor
                        continue
                    }
                }
                val text = row.cells.joinToString("    ") { it.text }.trim()
                if (text.isNotBlank()) blocks.add(DocumentBlock.Paragraph(text, page = pageIndex + 1))
                index++
            }
        }
        require(blocks.isNotEmpty()) {
            "PDF 中没有识别到可转换的文字。若为扫描件，请确认页面清晰，并在联网状态下重试 OCR 识别。"
        }
        return StructuredDocument(title, "pdf", blocks, pages.size)
    }

    private fun docxStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        val blocks = docxBlocks(bytes).map { block ->
            when {
                block.isTable -> DocumentBlock.Table(block.rows, headerRow = false, mergedCells = block.mergedCells)
                block.imageBytes != null -> DocumentBlock.Image(
                    altText = "Word 文档图片",
                    mediaType = imageMimeType(block.imageBytes),
                    bytes = block.imageBytes
                )
                block.text.isNotBlank() && block.headingLevel != null ->
                    DocumentBlock.Heading(block.markdownText ?: block.text, block.headingLevel)
                block.text.isNotBlank() && block.listLevel != null ->
                    DocumentBlock.ListItem(block.markdownText ?: block.text, block.listLevel, ordered = block.listOrdered)
                block.text.isNotBlank() -> DocumentBlock.Paragraph(block.markdownText ?: block.text)
                else -> null
            }
        }.filterNotNull().toMutableList()

        // Headers and footers live in separate package parts rather than inside
        // document.xml. Resolve only parts referenced by document relationships.
        val packageFiles = entries(bytes)
        val relationBytes = packageFiles["word/_rels/document.xml.rels"]
        if (relationBytes != null) {
            val relationships = parseXml(relationBytes).getElementsByTagNameNS("*", "Relationship")
            val seenParts = mutableSetOf<String>()
            for (index in 0 until relationships.length) {
                val relation = relationships.item(index) as org.w3c.dom.Element
                if (relation.getAttribute("TargetMode") == "External") continue
                val type = relation.getAttribute("Type")
                val label = when {
                    type.endsWith("/header") -> "页眉"
                    type.endsWith("/footer") -> "页脚"
                    else -> continue
                }
                val target = relation.getAttribute("Target")
                val rawPath = if (target.startsWith("/")) target.removePrefix("/")
                    else "word/" + target.removePrefix("./")
                val segments = mutableListOf<String>()
                rawPath.split("/").forEach { part ->
                    when (part) {
                        "", "." -> Unit
                        ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                        else -> segments.add(part)
                    }
                }
                val partPath = segments.joinToString("/")
                if (!seenParts.add(partPath)) continue
                val partBytes = packageFiles[partPath] ?: continue
                val paragraphs = parseXml(partBytes).getElementsByTagNameNS("*", "p")
                val lines = (0 until paragraphs.length).map { paragraphIndex ->
                    nodeText(paragraphs.item(paragraphIndex)).trim()
                }.filter { it.isNotBlank() }
                if (lines.isNotEmpty()) {
                    blocks.add(DocumentBlock.Heading(label, 2))
                    lines.forEach { blocks.add(DocumentBlock.Paragraph(it)) }
                }
            }
        }

        require(blocks.isNotEmpty()) {
            "没有从该 DOCX 文件中提取到正文、表格、页眉、页脚或图片。请确认文件有效；仅包含文本框或特殊嵌入对象的文档暂不支持。"
        }
        return StructuredDocument(title, "docx", blocks)
    }

    private fun xlsxStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        val blocks = xlsxSheets(bytes).map { block ->
            if (block.isTable) DocumentBlock.Table(
                block.rows,
                headerRow = false,
                mergedCells = block.mergedCells
            )
            else DocumentBlock.Heading(block.text, 2)
        }
        return StructuredDocument(title, "xlsx", blocks)
    }

    private fun pptStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        val files = entries(bytes)
        val slidePaths = orderedSlidePaths(files)
        require(slidePaths.isNotEmpty()) { "PPTX 中没有可识别的幻灯片" }
        val blocks = mutableListOf<DocumentBlock>()

        data class PositionedNode(val x: Long, val y: Long, val order: Int, val element: org.w3c.dom.Element)

        slidePaths.forEachIndexed { index, slidePath ->
            val slide = parseXml(files.getValue(slidePath))
            blocks.add(DocumentBlock.Heading("幻灯片 " + (index + 1), 2))
            val tree = slide.getElementsByTagNameNS("*", "spTree").item(0)
            val children = mutableListOf<org.w3c.dom.Element>()
            if (tree != null) {
                var child = tree.firstChild
                while (child != null) {
                    if (child.nodeType == org.w3c.dom.Node.ELEMENT_NODE) {
                        val element = child as org.w3c.dom.Element
                        val local = element.localName ?: element.nodeName.substringAfter(':')
                        if (local == "sp" || local == "graphicFrame" || local == "pic") children.add(element)
                    }
                    child = child.nextSibling
                }
            }
            fun coordinates(element: org.w3c.dom.Element): Pair<Long, Long> {
                val transforms = element.getElementsByTagNameNS("*", "xfrm")
                for (i in 0 until transforms.length) {
                    val transform = transforms.item(i) as? org.w3c.dom.Element ?: continue
                    val offset = transform.getElementsByTagNameNS("*", "off").item(0) as? org.w3c.dom.Element
                        ?: continue
                    return (offset.getAttribute("x").toLongOrNull() ?: 0L) to
                        (offset.getAttribute("y").toLongOrNull() ?: 0L)
                }
                return 0L to 0L
            }
            val positioned = children.mapIndexed { childIndex, element ->
                val point = coordinates(element)
                PositionedNode(point.first, point.second, childIndex, element)
            }.sortedWith(compareBy<PositionedNode> { it.y }.thenBy { it.x }.thenBy { it.order })

            // Resolve slide relationships once so pictures remain in their visual reading order.
            val relPath = slidePath.substringBeforeLast("/") + "/_rels/" + slidePath.substringAfterLast("/") + ".rels"
            val relationBytes = files[relPath]
            val targets = mutableMapOf<String, ByteArray>()
            if (relationBytes != null) {
                val relationships = parseXml(relationBytes).getElementsByTagNameNS("*", "Relationship")
                for (r in 0 until relationships.length) {
                    val relation = relationships.item(r) as org.w3c.dom.Element
                    if (relation.getAttribute("TargetMode") == "External") continue
                    val target = relation.getAttribute("Target")
                    val rawPath = if (target.startsWith("/")) target.removePrefix("/")
                        else slidePath.substringBeforeLast("/") + "/" + target
                    val segments = mutableListOf<String>()
                    rawPath.split("/").forEach { part ->
                        when (part) {
                            "", "." -> Unit
                            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                            else -> segments.add(part)
                        }
                    }
                    files[segments.joinToString("/")]?.let { targets[relation.getAttribute("Id")] = it }
                }
            }

            positioned.forEach { positionedNode ->
                val element = positionedNode.element
                when (element.localName ?: element.nodeName.substringAfter(':')) {
                    "sp" -> {
                        val paragraphs = element.getElementsByTagNameNS("*", "p")
                        val shapeTexts = (0 until paragraphs.length).map { paragraphIndex ->
                            val paragraph = paragraphs.item(paragraphIndex)
                            val textNodes = (paragraph as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
                            (0 until textNodes.length).joinToString("") { textNodes.item(it).textContent.orEmpty() }.trim()
                        }.filter { it.isNotBlank() }
                        shapeTexts.forEach { text ->
                            blocks.add(DocumentBlock.Paragraph(text))
                        }
                    }
                    "graphicFrame" -> {
                        val table = element.getElementsByTagNameNS("*", "tbl").item(0) as? org.w3c.dom.Element
                        if (table != null) {
                            val rows = table.getElementsByTagNameNS("*", "tr")
                            val values = (0 until rows.length).map { rowIndex ->
                                val cells = (rows.item(rowIndex) as org.w3c.dom.Element).getElementsByTagNameNS("*", "tc")
                                (0 until cells.length).map { cellIndex -> nodeText(cells.item(cellIndex)).trim() }
                            }.filter { row -> row.any { it.isNotBlank() } }
                            if (values.isNotEmpty()) blocks.add(DocumentBlock.Table(values, headerRow = false))
                        } else {
                            val chart = element.getElementsByTagNameNS("*", "chart").item(0) as? org.w3c.dom.Element
                            val chartRelationId = chart?.getAttributeNS(
                                "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
                            ).orEmpty().ifBlank { chart?.getAttribute("r:id").orEmpty() }
                            val chartBytes = targets[chartRelationId]
                            if (chartBytes != null) {
                                val chartDocument = parseXml(chartBytes)
                                val seriesNodes = chartDocument.getElementsByTagNameNS("*", "ser")
                                data class ChartSeries(
                                    val name: String,
                                    val categories: List<String>,
                                    val values: List<String>
                                )
                                fun cachedValues(parent: org.w3c.dom.Element?, tag: String): List<String> {
                                    if (parent == null) return emptyList()
                                    val container = parent.getElementsByTagNameNS("*", tag).item(0)
                                        as? org.w3c.dom.Element ?: return emptyList()
                                    val points = container.getElementsByTagNameNS("*", "pt")
                                    if (points.length == 0) {
                                        val directValues = container.getElementsByTagNameNS("*", "v")
                                        return (0 until directValues.length).map { directValues.item(it).textContent.orEmpty() }
                                    }
                                    val indexed = sortedMapOf<Int, String>()
                                    for (pointIndex in 0 until points.length) {
                                        val point = points.item(pointIndex) as? org.w3c.dom.Element ?: continue
                                        val indexValue = point.getAttribute("idx").toIntOrNull() ?: pointIndex
                                        val value = point.getElementsByTagNameNS("*", "v").item(0)?.textContent.orEmpty()
                                        indexed[indexValue] = value
                                    }
                                    return indexed.values.toList()
                                }
                                val chartSeries = (0 until seriesNodes.length).mapNotNull { seriesIndex ->
                                    val series = seriesNodes.item(seriesIndex) as? org.w3c.dom.Element ?: return@mapNotNull null
                                    val titleNode = series.getElementsByTagNameNS("*", "tx").item(0) as? org.w3c.dom.Element
                                    val titleValue = titleNode?.let { title ->
                                        val values = title.getElementsByTagNameNS("*", "v")
                                        if (values.length > 0) values.item(0).textContent.orEmpty()
                                        else title.getElementsByTagNameNS("*", "t").item(0)?.textContent.orEmpty()
                                    }.orEmpty().ifBlank { "系列 " + (seriesIndex + 1) }
                                    val categoryNode = series.getElementsByTagNameNS("*", "cat").item(0) as? org.w3c.dom.Element
                                    val valueNode = series.getElementsByTagNameNS("*", "val").item(0) as? org.w3c.dom.Element
                                    val values = cachedValues(valueNode, "numCache").ifEmpty {
                                        cachedValues(valueNode, "strCache")
                                    }
                                    if (values.isEmpty()) return@mapNotNull null
                                    ChartSeries(
                                        titleValue,
                                        cachedValues(categoryNode, "strCache").ifEmpty {
                                            cachedValues(categoryNode, "numCache")
                                        },
                                        values
                                    )
                                }
                                if (chartSeries.isNotEmpty()) {
                                    val rowCount = chartSeries.maxOf { maxOf(it.categories.size, it.values.size) }
                                    val headers = listOf("类别") + chartSeries.map { it.name }
                                    val rows = (0 until rowCount).map { rowIndex ->
                                        listOf(
                                            chartSeries.firstNotNullOfOrNull { it.categories.getOrNull(rowIndex) }
                                                ?: "项目 " + (rowIndex + 1)
                                        ) + chartSeries.map { it.values.getOrNull(rowIndex).orEmpty() }
                                    }
                                    blocks.add(DocumentBlock.Heading("图表数据", 3))
                                    blocks.add(DocumentBlock.Table(listOf(headers) + rows, headerRow = true))
                                }
                            }
                        }
                    }
                    "pic" -> {
                        val blip = element.getElementsByTagNameNS("*", "blip").item(0) as? org.w3c.dom.Element
                            ?: return@forEach
                        val relationId = blip.getAttributeNS(
                            "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed"
                        ).ifBlank { blip.getAttribute("r:embed") }
                        val imageBytes = targets[relationId] ?: return@forEach
                        blocks.add(DocumentBlock.Image(
                            altText = "幻灯片 " + (index + 1) + " 图片",
                            mediaType = imageMimeType(imageBytes),
                            bytes = imageBytes
                        ))
                    }
                }
            }

            // Speaker notes remain after slide content and are kept as a separate section.
            if (relationBytes != null) {
                val relationships = parseXml(relationBytes).getElementsByTagNameNS("*", "Relationship")
                for (r in 0 until relationships.length) {
                    val relation = relationships.item(r) as org.w3c.dom.Element
                    if (relation.getAttribute("TargetMode") == "External" ||
                        !relation.getAttribute("Type").endsWith("/notesSlide")) continue
                    val target = relation.getAttribute("Target")
                    val rawPath = if (target.startsWith("/")) target.removePrefix("/")
                        else slidePath.substringBeforeLast("/") + "/" + target
                    val segments = mutableListOf<String>()
                    rawPath.split("/").forEach { part ->
                        when (part) {
                            "", "." -> Unit
                            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                            else -> segments.add(part)
                        }
                    }
                    val notesBytes = files[segments.joinToString("/")] ?: continue
                    val notes = parseXml(notesBytes).getElementsByTagNameNS("*", "t")
                    val noteText = (0 until notes.length).map { notes.item(it).textContent.orEmpty().trim() }
                        .filter { it.isNotBlank() && !it.matches(Regex("\\\\d+")) }
                        .joinToString(" ")
                    if (noteText.isNotBlank()) {
                        blocks.add(DocumentBlock.Heading("演讲者备注", 3))
                        blocks.add(DocumentBlock.Paragraph(noteText))
                    }
                    break
                }
            }
            if (index < slidePaths.lastIndex) blocks.add(DocumentBlock.PageBreak(index + 1))
        }
        require(blocks.any { it !is DocumentBlock.Heading || it.text != "幻灯片 1" }) {
            "PPTX 中没有提取到可用内容"
        }
        return StructuredDocument(title, "pptx", blocks)
    }

    private fun textStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        val text = decodeText(bytes).replace("\r\n", "\n").replace('\r', '\n')
        val blocks = mutableListOf<DocumentBlock>()
        val paragraph = mutableListOf<String>()
        fun flush() {
            val value = paragraph.joinToString("\n").trim()
            if (value.isNotEmpty()) {
                val heading = Regex("^#{1,6}\\s+(.+)$").matchEntire(value)
                val list = Regex("^([*+-]|\\d+[.)])\\s+(.+)$").matchEntire(value)
                when {
                    heading != null -> blocks.add(DocumentBlock.Heading(heading.groupValues[1], value.takeWhile { it == '#' }.length))
                    list != null -> blocks.add(DocumentBlock.ListItem(list.groupValues[2], ordered = list.groupValues[1].firstOrNull()?.isDigit() == true))
                    else -> blocks.add(DocumentBlock.Paragraph(value))
                }
            }
            paragraph.clear()
        }
        text.lineSequence().forEach { line ->
            if (line.isBlank()) flush() else paragraph.add(line)
        }
        flush()
        return StructuredDocument(title, "txt", blocks)
    }

    private fun csvStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        val rows = parseCsv(decodeText(bytes))
        require(rows.isNotEmpty()) { "CSV 文件中没有可转换的数据" }
        return StructuredDocument(title, "csv", listOf(DocumentBlock.Table(rows, headerRow = true)))
    }

    private fun parseCsv(source: String): List<List<String>> {
        if (source.isEmpty()) return emptyList()

        // Detect the separator from the first logical record, ignoring separators
        // inside quoted fields (including escaped double quotes).
        val candidates = listOf(',', ';', '\t')
        val counts = candidates.associateWith { 0 }.toMutableMap()
        var inFirstRecordQuotes = false
        var firstRecordEnded = false
        var scan = 0
        while (scan < source.length && !firstRecordEnded) {
            val ch = source[scan]
            if (ch == '"') {
                if (inFirstRecordQuotes && scan + 1 < source.length && source[scan + 1] == '"') {
                    scan++
                } else {
                    inFirstRecordQuotes = !inFirstRecordQuotes
                }
            } else if (!inFirstRecordQuotes) {
                if (ch == '\n' || ch == '\r') firstRecordEnded = true
                else if (counts.containsKey(ch)) counts[ch] = counts.getValue(ch) + 1
            }
            scan++
        }
        val delimiter = candidates.maxByOrNull { counts.getValue(it) } ?: ','

        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        while (index < source.length) {
            val ch = source[index]
            when {
                ch == '"' && quoted && index + 1 < source.length && source[index + 1] == '"' -> {
                    cell.append('"')
                    index++
                }
                ch == '"' && quoted -> quoted = false
                ch == '"' && cell.isEmpty() -> quoted = true
                ch == delimiter && !quoted -> {
                    row.add(cell.toString())
                    cell.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && index + 1 < source.length && source[index + 1] == '\n') index++
                    row.add(cell.toString())
                    cell.setLength(0)
                    if (row.any { it.isNotBlank() } || row.size > 1) rows.add(row.toList())
                    row.clear()
                }
                else -> cell.append(ch)
            }
            index++
        }
        require(!quoted) { "CSV 文件存在未闭合的双引号，请检查原文件后重试" }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() } || row.size > 1 || cell.isNotEmpty()) rows.add(row.toList())
        return rows
    }

    private fun htmlStructuredDocument(title: String, bytes: ByteArray): StructuredDocument {
        var html = decodeText(bytes)
        html = html.replace(Regex("(?is)<script\\b[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<style\\b[^>]*>.*?</style>"), "")
        val blocks = mutableListOf<DocumentBlock>()

        // Match complete outer semantic blocks. Counting nested occurrences of the
        // same tag prevents an inner </li> from prematurely truncating its parent.
        val opening = Regex("(?is)<(h[1-6]|p|li|blockquote|pre|table)\\b[^>]*>")
        var cursor = 0
        while (cursor < html.length) {
            val match = opening.find(html, cursor) ?: break
            val tag = match.groupValues[1].lowercase()
            val tagPattern = Regex("(?is)</?"+tag+"\\b[^>]*>")
            var depth = 0
            var closingEnd = -1
            tagPattern.findAll(html, match.range.first).forEach { tagMatch ->
                if (closingEnd >= 0) return@forEach
                val closing = tagMatch.value.startsWith("</")
                val selfClosing = tagMatch.value.endsWith("/>")
                if (closing) {
                    depth--
                    if (depth == 0) closingEnd = tagMatch.range.last + 1
                } else if (!selfClosing) {
                    depth++
                }
            }
            if (closingEnd < 0) {
                // Keep malformed or fragmentary HTML readable instead of dropping it.
                cursor = match.range.last + 1
                continue
            }

            val gap = html.substring(cursor, match.range.first)
            if (gap.isNotBlank()) htmlText(gap)?.let { blocks.add(DocumentBlock.Paragraph(it)) }
            val fragment = html.substring(match.range.first, closingEnd)
            when (tag) {
                "table" -> {
                    val rowPattern = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
                    val rows = rowPattern.findAll(fragment).map { rowMatch ->
                        Regex("(?is)<t[hd]\\b[^>]*>(.*?)</t[hd]>").findAll(rowMatch.groupValues[1])
                            .map { cellMatch -> htmlText(cellMatch.groupValues[1]).orEmpty() }
                            .toList()
                    }.filter { it.isNotEmpty() }.toList()
                    val hasHeaderCells = Regex("(?is)<th\\b").containsMatchIn(fragment)
                    if (rows.isNotEmpty()) blocks.add(DocumentBlock.Table(rows, headerRow = hasHeaderCells))
                }
                "li" -> htmlText(fragment)?.let { text ->
                    val listDepth = Regex("(?is)<li\\b").findAll(fragment).count().coerceAtLeast(1)
                    val ordered = Regex("(?is)<ol\\b").containsMatchIn(fragment)
                    blocks.add(DocumentBlock.ListItem(text, level = (listDepth - 1).coerceAtMost(8), ordered = ordered))
                }
                "pre" -> htmlText(fragment)?.let { blocks.add(DocumentBlock.Code(it, "text")) }
                "blockquote" -> htmlText(fragment)?.let { blocks.add(DocumentBlock.Paragraph("> $it")) }
                else -> htmlText(fragment)?.let { text ->
                    val level = tag.drop(1).toIntOrNull()
                    if (level != null) blocks.add(DocumentBlock.Heading(text, level))
                    else blocks.add(DocumentBlock.Paragraph(text))
                }
            }
            cursor = closingEnd
        }
        if (cursor < html.length) htmlText(html.substring(cursor))?.let { blocks.add(DocumentBlock.Paragraph(it)) }
        require(blocks.isNotEmpty()) { "HTML 文件中没有识别到可转换的正文内容" }
        return StructuredDocument(title, "html", blocks)
    }

    private fun htmlText(fragment: String): String? {
        val withLinks = Regex("(?is)<a\\b[^>]*href\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"][^>]*>(.*?)</a>").replace(fragment) { match ->
            val label = android.text.Html.fromHtml(match.groupValues[2], android.text.Html.FROM_HTML_MODE_LEGACY)
                .toString().replace(160.toChar(), ' ').trim()
            val target = match.groupValues[1].trim().replace(" ", "%20")
                .replace("(", "%28").replace(")", "%29")
            if (label.isBlank()) target else "[" + label.replace("]", "\\]") + "](" + target + ")"
        }
        val plain = android.text.Html.fromHtml(withLinks, android.text.Html.FROM_HTML_MODE_LEGACY)
            .toString().replace(160.toChar(), ' ').trim()
        return plain.takeIf { it.isNotBlank() }
    }

    private fun codeStructuredDocument(title: String, language: String, bytes: ByteArray): StructuredDocument =
        StructuredDocument(title, language, listOf(DocumentBlock.Code(decodeText(bytes).trimEnd(), language)))

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // Honor common Unicode byte-order marks before falling back to UTF-8.
        if (bytes.size >= 3 && bytes[0] == 0xef.toByte() &&
            bytes[1] == 0xbb.toByte() && bytes[2] == 0xbf.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        // Many UTF-16 files omit a BOM. Detect the characteristic zero-byte
        // pattern in the first ASCII-range characters without misclassifying UTF-8.
        val sampleLength = minOf(bytes.size, 64)
        var evenZeros = 0
        var oddZeros = 0
        for (index in 0 until sampleLength) {
            if (bytes[index] == 0.toByte()) {
                if (index % 2 == 0) evenZeros++ else oddZeros++
            }
        }
        if (oddZeros >= 2 && oddZeros > evenZeros * 2) {
            return String(bytes, Charsets.UTF_16LE)
        }
        if (evenZeros >= 2 && evenZeros > oddZeros * 2) {
            return String(bytes, Charsets.UTF_16BE)
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun imageMimeType(bytes: ByteArray): String? = when {
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> "image/png"
        bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() -> "image/jpeg"
        bytes.size >= 6 && String(bytes, 0, 6, Charsets.US_ASCII).startsWith("GIF") -> "image/gif"
        bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
        bytes.size >= 2 && bytes[0] == 0x42.toByte() && bytes[1] == 0x4d.toByte() -> "image/bmp"
        else -> null
    }

    private fun pdfText(context: Context, bytes: ByteArray): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(ByteArrayInputStream(bytes)).use { PDFTextStripper().getText(it) }
    }
    private data class PdfCell(val x: Float, val text: String)
    private data class PdfRow(val y: Float, val cells: List<PdfCell>)
    private data class PdfPageLayout(val width: Float, val height: Float, val rows: List<PdfRow>)
    private data class PdfGlyph(val x: Float, val y: Float, val width: Float, val height: Float, val text: String)

    /**
     * Extract positioned glyphs rather than flattening PDFTextStripper.getText().
     * This retains row coordinates and detects repeated aligned columns so detected
     * tables can become real Word/Excel cells instead of tab-delimited paragraphs.
     */
    private fun pdfLayouts(context: Context, bytes: ByteArray): List<PdfPageLayout> {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null
            val renderer = PDFRenderer(document)
            try {
            (0 until document.numberOfPages).map { pageIndex ->
                val page = document.getPage(pageIndex)
                val stripper = object : PDFTextStripper() {
                    val glyphs = mutableListOf<PdfGlyph>()
                    override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                        textPositions.forEach { position ->
                            val value = position.unicode.orEmpty()
                            if (value.isNotEmpty()) glyphs.add(
                                PdfGlyph(
                                    position.xDirAdj,
                                    position.yDirAdj,
                                    position.widthDirAdj.coerceAtLeast(0.1f),
                                    position.heightDir.coerceAtLeast(1f),
                                    value
                                )
                            )
                        }
                    }
                }
                stripper.startPage = pageIndex + 1
                stripper.endPage = pageIndex + 1
                stripper.getText(document)
                val sorted = stripper.glyphs.sortedWith(compareBy<PdfGlyph> { it.y }.thenBy { it.x })
                val grouped = mutableListOf<MutableList<PdfGlyph>>()
                sorted.forEach { glyph ->
                    val target = grouped.lastOrNull()
                    val tolerance = maxOf(2.2f, glyph.height * 0.38f)
                    if (target == null || kotlin.math.abs(target.map { it.y }.average().toFloat() - glyph.y) > tolerance) {
                        grouped.add(mutableListOf(glyph))
                    } else target.add(glyph)
                }
                val rows = grouped.mapNotNull { line ->
                    val ordered = line.sortedBy { it.x }
                    if (ordered.isEmpty()) return@mapNotNull null
                    val cells = mutableListOf<PdfCell>()
                    var current = StringBuilder()
                    var cellX = ordered.first().x
                    var previous: PdfGlyph? = null
                    var typicalWidth = ordered.map { it.width }.sorted().let { it[it.size / 2] }
                    ordered.forEach { glyph ->
                        val prior = previous
                        val gap = if (prior == null) 0f else glyph.x - (prior.x + prior.width)
                        val split = prior != null && gap > maxOf(8f, typicalWidth * 1.65f)
                        if (split) {
                            cells.add(PdfCell(cellX, current.toString().trim()))
                            current = StringBuilder()
                            cellX = glyph.x
                        } else if (prior != null && gap > maxOf(1.8f, typicalWidth * 0.42f) &&
                            current.isNotEmpty() && current.last().isLetterOrDigit() &&
                            glyph.text.firstOrNull()?.isLetterOrDigit() == true
                        ) current.append(' ')
                        current.append(glyph.text)
                        previous = glyph
                    }
                    if (current.isNotEmpty()) cells.add(PdfCell(cellX, current.toString().trim()))
                    PdfRow(ordered.map { it.y }.average().toFloat(), cells.filter { it.text.isNotBlank() })
                }
                // OCR is applied page-by-page so scanned/image-based PDF pages are
                // readable. Native PDF text remains the primary source; OCR rows that
                // duplicate existing text at the same vertical position are discarded.
                val pageHasImages = page.resources?.xObjectNames?.any { name ->
                    runCatching { page.resources.getXObject(name) is PDImageXObject }.getOrDefault(false)
                } == true
                // OCR image-only pages and mixed pages containing both selectable
                // text and raster images. Ordinary text-only pages skip OCR entirely.
                val ocrRows = if (rows.isEmpty() || pageHasImages) {
                    // Keep OCR rendering bounded for oversized pages (posters, A0 scans).
                    // Typical pages remain at 180 DPI; very large pages are downscaled
                    // to roughly 10 MP and a 4096 px maximum edge to avoid bitmap OOM.
                    val mediaWidth = page.cropBox.width.coerceAtLeast(1f)
                    val mediaHeight = page.cropBox.height.coerceAtLeast(1f)
                    val requestedWidth = mediaWidth / 72f * 180f
                    val requestedHeight = mediaHeight / 72f * 180f
                    val requestedPixels = requestedWidth * requestedHeight
                    val pixelScale = minOf(
                        1f,
                        kotlin.math.sqrt(10_000_000f / requestedPixels.coerceAtLeast(1f)),
                        4096f / maxOf(requestedWidth, requestedHeight).coerceAtLeast(1f)
                    )
                    val ocrDpi = 180f * pixelScale
                    val bitmap = renderer.renderImageWithDPI(pageIndex, ocrDpi, ImageType.RGB)
                    try {
                        val activeRecognizer = recognizer ?: TextRecognition.getClient(
                            ChineseTextRecognizerOptions.Builder().build()
                        ).also { recognizer = it }
                        val recognized = Tasks.await(activeRecognizer.process(InputImage.fromBitmap(bitmap, 0)))
                        // PDFRenderer renders the crop box, not necessarily the media box.
                        val visible = page.cropBox
                        val scaleX = visible.width / bitmap.width.toFloat()
                        val scaleY = visible.height / bitmap.height.toFloat()
                        // ML Kit lines are already coherent reading units. Keep them intact:
                        // word-level cells made ordinary paragraphs look like tables.
                        val fragments = recognized.textBlocks.flatMap { it.lines }
                            .map { it.text to it.boundingBox }
                            .mapNotNull { (text, bounds) ->
                            val rect = bounds ?: return@mapNotNull null
                            val value = text.trim()
                            if (value.isBlank()) null else Triple(rect.centerY() * scaleY, rect.left * scaleX, value)
                        }.sortedWith(compareBy<Triple<Float, Float, String>> { it.first }.thenBy { it.second })
                        val ocrGroups = mutableListOf<MutableList<Triple<Float, Float, String>>>()
                        fragments.forEach { fragment ->
                            val group = ocrGroups.lastOrNull()
                            if (group == null || kotlin.math.abs(group.first().first - fragment.first) > 5f) {
                                ocrGroups.add(mutableListOf(fragment))
                            } else group.add(fragment)
                        }
                        ocrGroups.map { group ->
                            PdfRow(group.map { it.first }.average().toFloat(),
                                group.sortedBy { it.second }.map { PdfCell(it.second, it.third) })
                        }.filterNot { ocr ->
                            val normalizedOcr = ocr.cells.joinToString("") { it.text }
                                .replace(Regex("\\s+"), "")
                            normalizedOcr.isNotEmpty() && rows.any { native ->
                                kotlin.math.abs(native.y - ocr.y) <= 8f &&
                                    native.cells.any { cell ->
                                        val normalizedNative = cell.text.replace(Regex("\\s+"), "")
                                        kotlin.math.abs(cell.x - (ocr.cells.firstOrNull()?.x ?: cell.x)) <= 20f &&
                                            normalizedNative.isNotEmpty() &&
                                            (normalizedNative == normalizedOcr ||
                                                (normalizedOcr.length >= 4 && normalizedNative.contains(normalizedOcr)))
                                    }
                            }
                        }
                    } catch (error: Exception) {
                        throw IllegalStateException(
                            "图片型 PDF 识别失败。请连接网络完成首次中文 OCR 模型下载后重试。",
                            error
                        )
                    } finally {
                        bitmap.recycle()
                    }
                } else emptyList()
                // Use the same visible page geometry as the OCR coordinate transform.
                PdfPageLayout(page.cropBox.width, page.cropBox.height, (rows + ocrRows).sortedBy { it.y })
            }
            } finally {
                recognizer?.close()
            }
        }
    }

    private fun tableBlock(rows: List<PdfRow>): Boolean {
        if (rows.size < 2 || rows.any { it.cells.size < 2 }) return false
        val columnCount = rows.map { it.cells.size }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return false
        if (rows.count { it.cells.size == columnCount } < 2) return false
        val aligned = (0 until columnCount).count { column ->
            val xs = rows.filter { it.cells.size == columnCount }.map { it.cells[column].x }
            xs.isNotEmpty() && xs.maxOrNull()!! - xs.minOrNull()!! <= 14f
        }
        if (aligned < 2) return false
        return (1 until columnCount).any { col ->
            val matching = rows.filter { it.cells.size == columnCount }
            val gaps = matching.map { it.cells[col].x - it.cells[col - 1].x }
            val minGap = gaps.minOrNull() ?: 0f
            val maxGap = gaps.maxOrNull() ?: 0f
            minGap >= 24f && maxGap - minGap <= 28f
        }
    }

    private fun pdfToDocx(context: Context, bytes: ByteArray): Triple<ByteArray,String,String> {
        val pages = pdfLayouts(context, bytes)
        if (pages.all { it.rows.isEmpty() }) error("PDF 中没有识别到可转换的文字。请确认页面清晰，并在联网状态下重试 OCR 识别。")
        return Triple(makeLayoutDocx(pages), "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    }

    private fun pdfToXlsx(context: Context, bytes: ByteArray): Triple<ByteArray,String,String> {
        val pages = pdfLayouts(context, bytes)
        if (pages.all { it.rows.isEmpty() }) error("PDF 中没有识别到可转换的表格文字。请确认页面清晰，并在联网状态下重试 OCR 识别。")
        val rows = pages.flatMap { page ->
            page.rows.map { row ->
                if (row.cells.size > 1) row.cells.map { it.text }
                else listOf(row.cells.joinToString("") { it.text })
            }
        }.filter { it.any(String::isNotBlank) }
        return Triple(makeXlsx(rows), "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    }

    private fun makeLayoutDocx(pages: List<PdfPageLayout>): ByteArray {
        val body = StringBuilder()
        pages.forEachIndexed { pageIndex, page ->
            var i = 0
            while (i < page.rows.size) {
                val candidate = page.rows.subList(i, page.rows.size).takeWhile { it.cells.size >= 2 }
                var tableSize = 0
                for (size in 2..candidate.size) {
                    if (tableBlock(candidate.take(size))) tableSize = size else if (tableSize > 0) break
                }
                if (tableSize >= 2) {
                    val tableRows = candidate.take(tableSize)
                    body.append(wordTable(tableRows))
                    i += tableSize
                } else {
                    val row = page.rows[i]
                    val text = row.cells.joinToString("    ") { it.text }
                    val indent = (row.cells.firstOrNull()?.x?.coerceAtLeast(0f)?.times(20f)?.toInt() ?: 0).coerceAtMost(9000)
                    body.append("<w:p><w:pPr><w:ind w:left=\"").append(indent).append("\"/></w:pPr><w:r><w:t xml:space=\"preserve\">")
                        .append(esc(text)).append("</w:t></w:r></w:p>")
                    i++
                }
            }
            if (pageIndex < pages.lastIndex) body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
        }
        val first = pages.firstOrNull()
        val width = ((first?.width ?: 595f) * 20f).toInt().coerceIn(8000, 30000)
        val height = ((first?.height ?: 842f) * 20f).toInt().coerceIn(10000, 40000)
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$body<w:sectPr><w:pgSz w:w="$width" w:h="$height"/><w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720"/></w:sectPr></w:body></w:document>"""
        return zip(mapOf(
            "[Content_Types].xml" to """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""",
            "_rels/.rels" to """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""",
            "word/document.xml" to document
        ))
    }

    private fun wordTable(rows: List<PdfRow>): String {
        val columns = rows.maxOfOrNull { it.cells.size }?.coerceIn(2, 12) ?: 2
        val starts = (0 until columns).map { col ->
            rows.mapNotNull { it.cells.getOrNull(col)?.x }.sorted().let { values ->
                if (values.isEmpty()) col.toFloat() else values[values.size / 2]
            }
        }
        val gaps = (0 until columns).map { col ->
            if (col == columns - 1) 1f else (starts[col + 1] - starts[col]).coerceAtLeast(1f)
        }
        val total = gaps.sum().coerceAtLeast(1f)
        val widths = gaps.map { (9000f * it / total).toInt().coerceAtLeast(250) }.toMutableList()
        widths[widths.lastIndex] += 9000 - widths.sum()
        val out = StringBuilder("<w:tbl><w:tblPr><w:tblW w:w=\\\"9000\\\" w:type=\\\"dxa\\\"/><w:tblBorders><w:top w:val=\\\"single\\\" w:sz=\\\"4\\\"/><w:left w:val=\\\"single\\\" w:sz=\\\"4\\\"/><w:bottom w:val=\\\"single\\\" w:sz=\\\"4\\\"/><w:right w:val=\\\"single\\\" w:sz=\\\"4\\\"/><w:insideH w:val=\\\"single\\\" w:sz=\\\"4\\\"/><w:insideV w:val=\\\"single\\\" w:sz=\\\"4\\\"/></w:tblBorders></w:tblPr><w:tblGrid>")
        widths.forEach { width -> out.append("<w:gridCol w:w=\\\"").append(width).append("\\\"/>") }
        out.append("</w:tblGrid>")
        rows.forEach { row ->
            out.append("<w:tr>")
            repeat(columns) { col ->
                val value = row.cells.getOrNull(col)?.text.orEmpty()
                out.append("<w:tc><w:tcPr><w:tcW w:w=\\\"").append(widths[col]).append("\\\" w:type=\\\"dxa\\\"/></w:tcPr><w:p><w:r><w:t xml:space=\\\"preserve\\\">")
                    .append(esc(value)).append("</w:t></w:r></w:p></w:tc>")
            }
            out.append("</w:tr>")
        }
        out.append("</w:tbl>")
        return out.toString()
    }
    private fun pdfToImagesFile(context: Context, uri: Uri, baseName: String, format: String): ConversionOutput {
        require(format == "png" || format == "jpg") { "图片格式仅支持 PNG 或 JPG" }
        PDFBoxResourceLoader.init(context.applicationContext)
        val bytes = readBoundedInput(context, uri)
        val doc = PDDocument.load(ByteArrayInputStream(bytes))
        val file = createUniqueOutputFile(context, baseName + "_images_" + format, "zip")
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(file))).use { zip ->
                val renderer = PDFRenderer(doc)
                for (i in 0 until doc.numberOfPages) {
                    val bitmap = renderer.renderImageWithDPI(i, 120f, ImageType.RGB)
                    try {
                        zip.putNextEntry(ZipEntry("page_" + (i + 1) + "." + format))
                        val compressed = bitmap.compress(
                            if (format == "jpg") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG,
                            if (format == "jpg") 92 else 100,
                            zip
                        )
                        check(compressed) { "第 " + (i + 1) + " 页图片编码失败" }
                        zip.closeEntry()
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            return ConversionOutput(file, "application/zip", "zip", baseName + "_images_" + format + ".zip")
        } catch (error: Throwable) {
            runCatching { file.delete() }
            throw error
        } finally {
            doc.close()
        }
    }
    fun imagesToPdf(context: Context, uris: List<Uri>): ConversionOutput {
        require(uris.isNotEmpty()) { "请至少选择一张图片" }
        val pdf = PdfDocument()
        try {
            uris.forEachIndexed { index, uri ->
                val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: error("第 ${index + 1} 张图片无法读取")
                try {
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), index + 1).create())
                    page.canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    pdf.finishPage(page)
                } finally { bitmap.recycle() }
            }
            val file = createUniqueOutputFile(context, "images_to_pdf", "pdf")
            try {
                FileOutputStream(file).use { output -> pdf.writeTo(output) }
            } catch (error: Throwable) {
                runCatching { file.delete() }
                throw error
            }
            return ConversionOutput(file, "application/pdf", "pdf", "images_to_pdf.pdf")
        } finally { pdf.close() }
    }

    private fun imageToPdf(context: Context, uri: Uri, baseName: String): ConversionOutput {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: error("无法识别图片文件")
        val pdf = PdfDocument()
        val file = createUniqueOutputFile(context, baseName, "pdf")
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), 1).create())
            page.canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            pdf.finishPage(page)
            FileOutputStream(file).use { output -> pdf.writeTo(output) }
            val displayName = baseName + ".pdf"
            return ConversionOutput(file, "application/pdf", "pdf", displayName)
        } catch (error: Throwable) {
            runCatching { file.delete() }
            throw error
        } finally {
            bitmap.recycle()
            pdf.close()
        }
    }
    private fun linesToPdf(lines: List<String>): Triple<ByteArray,String,String> {
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; color = android.graphics.Color.BLACK }
        val content = lines.flatMap { if (it.isBlank()) listOf("") else it.chunked(78) }.ifEmpty { listOf("未提取到文本内容") }
        var pageNo = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var y = 52f
        content.forEach { line ->
            if (y > 800f) {
                pdf.finishPage(page); pageNo++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create()); y = 52f
            }
            page.canvas.drawText(line, 42f, y, paint); y += 18f
        }
        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out); pdf.close()
        return Triple(out.toByteArray(), "pdf", "application/pdf")
    }
    private fun entries(bytes: ByteArray): Map<String,ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        var expanded = 0L
        var count = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            val buffer = ByteArray(8192)
            while (true) {
                val e = z.nextEntry ?: break
                require(++count <= 2048) { "Office 文件包含过多压缩条目" }
                require(e.name.isNotBlank() && !e.name.startsWith("/") && !e.name.contains('\\') &&
                    e.name.split('/').none { it == "." || it == ".." }) { "Office 文件包含不安全的压缩路径" }
                if (!e.isDirectory) {
                    require(!map.containsKey(e.name)) { "Office 文件包含重复条目" }
                    val out = ByteArrayOutputStream()
                    while (true) {
                        val n = z.read(buffer)
                        if (n < 0) break
                        expanded += n
                        require(expanded <= MAX_BUFFERED_INPUT_BYTES) { "Office 文件解压内容超过 64 MB" }
                        out.write(buffer, 0, n)
                    }
                    map[e.name] = out.toByteArray()
                }
                z.closeEntry()
            }
        }
        require(map.containsKey("[Content_Types].xml")) { "不是有效的 Office Open XML 文件" }
        return map
    }
    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document {
        val f = DocumentBuilderFactory.newInstance()
        // OOXML parts rely on namespace-aware lookups throughout the DOCX/XLSX/PPTX
        // adapters. Some Android parser providers reject optional Xerces feature URIs;
        // do not let an unsupported hardening flag abort an otherwise valid document.
        f.isNamespaceAware = true
        // Android's built-in DocumentBuilderFactory does not implement
        // setXIncludeAware(), even when passed false. Calling it throws
        // UnsupportedOperationException ("Unknown" version "0.0").
        // Do not invoke that unsupported API; external entity resolution is
        // disabled below and optional hardening features remain best-effort.
        f.isExpandEntityReferences = false
        runCatching {
            f.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true)
        }
        runCatching {
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        runCatching {
            f.setFeature("http://xml.org/sax/features/external-general-entities", false)
        }
        runCatching {
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        runCatching {
            f.setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
        }
        runCatching {
            f.setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
        }
        val builder = f.newDocumentBuilder()
        // Defense in depth: even when a provider does not implement the feature
        // flags above, never resolve external entities or fetch remote resources.
        builder.setEntityResolver { _, _ ->
            org.xml.sax.InputSource(java.io.StringReader(""))
        }
        return builder.parse(ByteArrayInputStream(bytes))
    }
    private fun docxLines(bytes: ByteArray): List<String> {
        val xml = entries(bytes)["word/document.xml"] ?: error("文件不是有效的 DOCX")
        val doc = parseXml(xml); val ps = doc.getElementsByTagNameNS("*", "p")
        return (0 until ps.length).map { i ->
            val ts = (ps.item(i) as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
            (0 until ts.length).joinToString("") { ts.item(it).textContent ?: "" }
        }.filter { it.isNotBlank() }
    }

    private data class DocBlock(
        val isTable: Boolean,
        val text: String = "",
        val rows: List<List<String>> = emptyList(),
        val imageBytes: ByteArray? = null,
        val headingLevel: Int? = null,
        val listLevel: Int? = null,
        val listOrdered: Boolean = false,
        val markdownText: String? = null,
        val mergedCells: List<DocumentBlock.TableMerge> = emptyList(),
        val pageBreakBefore: Boolean = false,
        val columnWidths: List<Float> = emptyList(),
        val rowHeights: List<Float> = emptyList()
    )

    private fun nodeText(node: org.w3c.dom.Node): String {
        val values = (node as? org.w3c.dom.Element)?.getElementsByTagNameNS("*", "t") ?: return ""
        return (0 until values.length).joinToString("") { values.item(it).textContent.orEmpty() }
    }

    /** Read DOCX body in document order, retaining real table rows and cells. */
    private fun docxBlocks(bytes: ByteArray): List<DocBlock> {
        val xml = entries(bytes)["word/document.xml"] ?: error("文件不是有效的 DOCX")
        val document = parseXml(xml)
        val body = document.getElementsByTagNameNS("*", "body").item(0) ?: error("DOCX 正文结构无效")
        val files = entries(bytes)
        val relationPath = "word/_rels/document.xml.rels"
        val relMap = mutableMapOf<String, ByteArray>()
        val hyperlinkTargets = mutableMapOf<String, String>()
        files[relationPath]?.let { relBytes ->
            val relations = parseXml(relBytes).getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until relations.length) {
                val rel = relations.item(i) as org.w3c.dom.Element
                val target = rel.getAttribute("Target")
                if (rel.getAttribute("Type").endsWith("/hyperlink")) {
                    hyperlinkTargets[rel.getAttribute("Id")] = target
                    continue
                }
                if (rel.getAttribute("TargetMode") == "External") continue
                val rawPath = if (target.startsWith("/")) target.removePrefix("/") else "word/" + target.removePrefix("./")
                val segments = mutableListOf<String>()
                rawPath.split("/").forEach { part ->
                    when (part) {
                        "", "." -> Unit
                        ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                        else -> segments.add(part)
                    }
                }
                files[segments.joinToString("/")]?.let { relMap[rel.getAttribute("Id")] = it }
            }
        }
        // Resolve Word numbering definitions once so decimal/Roman/letter lists
        // remain ordered when exported to Markdown, rather than all becoming bullets.
        val abstractNumberFormats = mutableMapOf<Pair<Int, Int>, String>()
        files["word/numbering.xml"]?.let { numberingBytes ->
            val numberingDocument = parseXml(numberingBytes)
            val abstractNodes = numberingDocument.getElementsByTagNameNS("*", "abstractNum")
            for (i in 0 until abstractNodes.length) {
                val abstractNode = abstractNodes.item(i) as org.w3c.dom.Element
                val abstractId = abstractNode.getAttribute("abstractNumId").toIntOrNull() ?: continue
                val levels = abstractNode.getElementsByTagNameNS("*", "lvl")
                for (levelIndex in 0 until levels.length) {
                    val level = levels.item(levelIndex) as org.w3c.dom.Element
                    val ilvl = level.getAttribute("ilvl").toIntOrNull() ?: 0
                    val format = (level.getElementsByTagNameNS("*", "numFmt").item(0) as? org.w3c.dom.Element)
                        ?.getAttribute("val").orEmpty()
                    if (format.isNotBlank()) abstractNumberFormats[abstractId to ilvl] = format
                }
            }
        }
        val numToAbstract = mutableMapOf<Int, Int>()
        files["word/numbering.xml"]?.let { numberingBytes ->
            val numberingDocument = parseXml(numberingBytes)
            val numNodes = numberingDocument.getElementsByTagNameNS("*", "num")
            for (i in 0 until numNodes.length) {
                val num = numNodes.item(i) as org.w3c.dom.Element
                val numId = num.getAttribute("numId").toIntOrNull() ?: continue
                val abstractId = (num.getElementsByTagNameNS("*", "abstractNumId").item(0) as? org.w3c.dom.Element)
                    ?.getAttribute("val")?.toIntOrNull() ?: continue
                numToAbstract[numId] = abstractId
            }
        }
        val orderedFormats = setOf("decimal", "decimalZero", "upperRoman", "lowerRoman", "upperLetter", "lowerLetter")
        val blocks = mutableListOf<DocBlock>()

        fun directChild(element: org.w3c.dom.Element, localName: String): org.w3c.dom.Element? {
            val children = element.childNodes
            for (childIndex in 0 until children.length) {
                val child = children.item(childIndex)
                if (child.nodeType == org.w3c.dom.Node.ELEMENT_NODE &&
                    (child.localName ?: child.nodeName.substringAfter(':')) == localName) {
                    return child as org.w3c.dom.Element
                }
            }
            return null
        }
        fun escapeMarkdownText(value: String): String = value
            .replace("\\", "\\\\")
            .replace("*", "\\*")
            .replace("_", "\\_")
            .replace("[", "\\[")
            .replace("]", "\\]")
        fun renderInline(element: org.w3c.dom.Node): String {
            if (element.nodeType != org.w3c.dom.Node.ELEMENT_NODE) return ""
            val name = element.localName ?: element.nodeName.substringAfter(':')
            if (name == "t" || name == "delText") return escapeMarkdownText(element.textContent.orEmpty())
            if (name == "tab") return "    "
            if (name == "br" || name == "cr") return "  \n"
            if (name == "pPr" || name == "rPr" || name == "proofErr" || name == "bookmarkStart" ||
                name == "bookmarkEnd" || name == "commentRangeStart" || name == "commentRangeEnd") return ""
            val rendered = buildString {
                val children = element.childNodes
                for (childIndex in 0 until children.length) append(renderInline(children.item(childIndex)))
            }
            if (name == "hyperlink") {
                val link = element as org.w3c.dom.Element
                val relationId = link.getAttributeNS(
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
                ).ifBlank { link.getAttribute("r:id") }
                val target = hyperlinkTargets[relationId]
                return if (!target.isNullOrBlank() && rendered.isNotBlank()) {
                    "[" + rendered + "](" + target.replace(" ", "%20").replace("(", "%28").replace(")", "%29") + ")"
                } else rendered
            }
            if (name == "r") {
                val run = element as org.w3c.dom.Element
                val properties = directChild(run, "rPr")
                fun enabled(property: String): Boolean {
                    val setting = directChild(properties ?: return false, property) ?: return false
                    val value = setting.getAttribute("val")
                    return value.isBlank() || value !in setOf("0", "false", "off", "none")
                }
                var formatted = rendered
                if (enabled("b")) formatted = "**$formatted**"
                if (enabled("i")) formatted = "*$formatted*"
                if (enabled("strike") || enabled("dstrike")) formatted = "~~$formatted~~"
                if (enabled("u")) formatted = "<u>$formatted</u>"
                return formatted
            }
            return rendered
        }


        fun imageRelationIds(node: org.w3c.dom.Node): List<String> {
            val ids = linkedSetOf<String>()
            val elements = node as? org.w3c.dom.Element ?: return emptyList()
            val drawingImages = elements.getElementsByTagNameNS("*", "blip")
            for (index in 0 until drawingImages.length) {
                val image = drawingImages.item(index) as? org.w3c.dom.Element ?: continue
                image.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")
                    .ifBlank { image.getAttribute("r:embed") }
                    .takeIf { it.isNotBlank() }?.let(ids::add)
            }
            // Legacy Word/VML pictures use v:imagedata r:id rather than a:blip r:embed.
            val legacyImages = elements.getElementsByTagNameNS("*", "imagedata")
            for (index in 0 until legacyImages.length) {
                val image = legacyImages.item(index) as? org.w3c.dom.Element ?: continue
                image.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                    .ifBlank { image.getAttribute("r:id") }
                    .takeIf { it.isNotBlank() }?.let(ids::add)
            }
            return ids.toList()
        }

        fun readParagraph(node: org.w3c.dom.Node) {
            val paragraph = node as org.w3c.dom.Element
            val inlineMarkdown = buildString {
                val children = paragraph.childNodes
                for (childIndex in 0 until children.length) append(renderInline(children.item(childIndex)))
            }.trim()
            val paragraphProperties = paragraph.getElementsByTagNameNS("*", "pPr").item(0) as? org.w3c.dom.Element
            val styleId = (paragraphProperties?.getElementsByTagNameNS("*", "pStyle")?.item(0) as? org.w3c.dom.Element)
                ?.getAttribute("val").orEmpty()
            val headingLevel = Regex("(?i)(?:Heading|标题)\\s*([1-6])").find(styleId)
                ?.groupValues?.get(1)?.toIntOrNull()
            val numbering = paragraphProperties?.getElementsByTagNameNS("*", "numPr")?.item(0) as? org.w3c.dom.Element
            val listLevel = if (numbering != null) {
                ((numbering.getElementsByTagNameNS("*", "ilvl").item(0) as? org.w3c.dom.Element)
                    ?.getAttribute("val")?.toIntOrNull() ?: 0)
            } else null
            val numId = (numbering?.getElementsByTagNameNS("*", "numId")?.item(0) as? org.w3c.dom.Element)
                ?.getAttribute("val")?.toIntOrNull()
            val abstractId = numId?.let { numToAbstract[it] }
            val numberFormat = if (abstractId != null && listLevel != null) {
                abstractNumberFormats[abstractId to listLevel]
            } else null
            val listOrdered = numberFormat?.let { it in orderedFormats } == true
            nodeText(node).takeIf { it.isNotBlank() }?.let {
                blocks.add(DocBlock(
                    isTable = false,
                    text = it,
                    headingLevel = headingLevel,
                    listLevel = listLevel,
                    listOrdered = listOrdered,
                    markdownText = inlineMarkdown.ifBlank { it }
                ))
            }
            imageRelationIds(paragraph).forEach { relationId ->
                relMap[relationId]?.let { blocks.add(DocBlock(false, imageBytes = it)) }
            }
        }

        fun readTable(node: org.w3c.dom.Node) {
            val table = node as org.w3c.dom.Element
            fun directChildren(parent: org.w3c.dom.Element, localName: String): List<org.w3c.dom.Element> {
                val result = mutableListOf<org.w3c.dom.Element>()
                val children = parent.childNodes
                for (index in 0 until children.length) {
                    val child = children.item(index)
                    if (child.nodeType == org.w3c.dom.Node.ELEMENT_NODE &&
                        (child.localName ?: child.nodeName.substringAfter(':')) == localName) {
                        result.add(child as org.w3c.dom.Element)
                    }
                }
                return result
            }
            val rowNodes = directChildren(table, "tr")
            val values = mutableListOf<List<String>>()
            val merges = mutableListOf<DocumentBlock.TableMerge>()
            val tableImages = mutableListOf<ByteArray>()
            var activeVerticalMerges = mutableMapOf<Int, Int>()

            rowNodes.forEachIndexed { rowIndex, row ->
                val rowValues = mutableListOf<String>()
                val nextVerticalMerges = mutableMapOf<Int, Int>()
                var column = 0
                directChildren(row, "tc").forEach { cell ->
                    val properties = directChildren(cell, "tcPr").firstOrNull()
                    val gridSpan = properties?.let { directChildren(it, "gridSpan").firstOrNull() }
                        ?.getAttribute("val")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val verticalMerge = properties?.let { directChildren(it, "vMerge").firstOrNull() }
                    val verticalValue = verticalMerge?.getAttribute("val").orEmpty()
                    val isVerticalContinuation = verticalMerge != null && verticalValue != "restart"
                    val paragraphs = directChildren(cell, "p")
                    val richParagraphs = paragraphs.map { paragraph ->
                        buildString {
                            val children = paragraph.childNodes
                            for (childIndex in 0 until children.length) {
                                append(renderInline(children.item(childIndex)))
                            }
                        }.trim()
                    }.filter { it.isNotBlank() }
                    val cellImageCountBefore = tableImages.size
                    imageRelationIds(cell).forEach { relationId ->
                        relMap[relationId]?.let { tableImages.add(it) }
                    }
                    val imageMarker = if (tableImages.size > cellImageCountBefore) {
                        " [表格图片 " + tableImages.size + "]"
                    } else ""
                    val cellText = (if (richParagraphs.isNotEmpty()) richParagraphs.joinToString("  \\n")
                        else nodeText(cell).trim()) + imageMarker

                    val existingMergeIndex = activeVerticalMerges[column]
                    if (isVerticalContinuation && existingMergeIndex != null &&
                        merges[existingMergeIndex].columnSpan == gridSpan) {
                        val existing = merges[existingMergeIndex]
                        merges[existingMergeIndex] = existing.copy(rowSpan = existing.rowSpan + 1)
                        nextVerticalMerges[column] = existingMergeIndex
                        repeat(gridSpan) { rowValues.add("") }
                    } else {
                        val mergeIndex = if (gridSpan > 1 || verticalMerge != null) {
                            merges.add(DocumentBlock.TableMerge(rowIndex, column, 1, gridSpan))
                            merges.lastIndex
                        } else null
                        if (verticalMerge != null && verticalValue == "restart" && mergeIndex != null) {
                            nextVerticalMerges[column] = mergeIndex
                        }
                        rowValues.add(cellText)
                        repeat(gridSpan - 1) { rowValues.add("") }
                    }
                    column += gridSpan
                }
                values.add(rowValues)
                activeVerticalMerges = nextVerticalMerges
            }
            val columnCount = values.maxOfOrNull { it.size } ?: 0
            val normalizedRows = values.map { row -> row + List((columnCount - row.size).coerceAtLeast(0)) { "" } }
            if (normalizedRows.isNotEmpty()) {
                blocks.add(DocBlock(true, rows = normalizedRows, mergedCells = merges))
                // Markdown tables cannot embed binary assets directly. Preserve each
                // cell image as a real resource immediately after its containing table.
                tableImages.forEach { imageBytes ->
                    blocks.add(DocBlock(false, imageBytes = imageBytes))
                }
            }
        }

        // Word may wrap the visible body in content controls (w:sdt), custom XML,
        // tracked-change containers, or smart tags. Walk those wrappers in document
        // order instead of silently dropping their paragraphs and tables.
        fun walkContainer(container: org.w3c.dom.Node) {
            val children = container.childNodes
            for (childIndex in 0 until children.length) {
                val child = children.item(childIndex)
                if (child.nodeType != org.w3c.dom.Node.ELEMENT_NODE) continue
                when (child.localName ?: child.nodeName.substringAfter(':')) {
                    "p" -> readParagraph(child)
                    "tbl" -> readTable(child)
                    "sdt", "sdtContent", "customXml", "smartTag", "ins", "del",
                    "moveTo", "moveFrom", "blockQuote" -> walkContainer(child)
                }
            }
        }
        walkContainer(body)
        return blocks
    }

    private fun docxToPdf(bytes: ByteArray): Triple<ByteArray,String,String> {
        val blocks = docxBlocks(bytes)
        if (blocks.isEmpty()) error("DOCX 中没有可导出的正文内容")
        return blocksToPdf(blocks)
    }

    private fun rowsToPdf(sheets: List<DocBlock>): Triple<ByteArray,String,String> {
        if (sheets.isEmpty()) error("XLSX 中没有可导出的工作表数据")
        return blocksToPdf(sheets)
    }

    /** Render paragraphs and actual cell grids; table rows stay visually tabular in PDF. */
    private fun blocksToPdf(blocks: List<DocBlock>): Triple<ByteArray,String,String> {
        val pdf = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = android.graphics.Color.BLACK }
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        val pageWidth = 595
        val pageHeight = 842
        val left = 40f
        val right = 555f
        val usable = right - left
        var pageNo = 0
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNo).create())
        var y = 48f

        fun nextPage() {
            pdf.finishPage(page)
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNo).create())
            y = 48f
        }
        fun wrap(value: String, maxWidth: Float): List<String> {
            if (value.isEmpty()) return listOf("")
            val lines = mutableListOf<String>()
            var line = StringBuilder()
            value.forEach { ch ->
                val candidate = line.toString() + ch
                if (line.isNotEmpty() && paint.measureText(candidate) > maxWidth) {
                    lines.add(line.toString())
                    line = StringBuilder().append(ch)
                } else line.append(ch)
            }
            if (line.isNotEmpty()) lines.add(line.toString())
            return lines
        }
        fun wrapCell(value: String, width: Float): List<String> =
            value.split('\n').flatMap { wrap(it.trimEnd('\r'), width) }

        blocks.forEach { block ->
            if (block.pageBreakBefore && y > 48f) nextPage()
            if (block.imageBytes != null) {
                val data = block.imageBytes
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@forEach
                var sample = 1
                while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 2048 && sample < 16384) sample *= 2
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size,
                    BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@forEach
                val maxWidth = usable
                val maxHeight = 620f
                val factor = minOf(maxWidth / bitmap.width.toFloat(), maxHeight / bitmap.height.toFloat(), 1f)
                val drawWidth = bitmap.width * factor
                val drawHeight = bitmap.height * factor
                if (y + drawHeight + 12f > 800f && y > 48f) nextPage()
                val leftImage = left + (usable - drawWidth) / 2f
                page.canvas.drawBitmap(bitmap, null, android.graphics.RectF(leftImage, y, leftImage + drawWidth, y + drawHeight), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                y += drawHeight + 12f
                bitmap.recycle()
            } else if (!block.isTable) {
                val lines = block.text.split('\n').flatMap { wrap(it, usable) }
                lines.forEach { line ->
                    if (y + 17f > 800f) nextPage()
                    page.canvas.drawText(line, left, y, paint); y += 17f
                }
                y += 8f
            } else {
                val totalColumns = (block.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                val columnsPerPage = 8
                fun weight(index: Int): Float = block.columnWidths.getOrNull(index)?.takeIf { it.isFinite() }?.coerceIn(0f, 255f) ?: 8.43f
                val windows = mutableListOf<IntRange>()
                var first = 0
                while (first < totalColumns) {
                    var end = first
                    var visible = 0
                    while (end < totalColumns && (visible < columnsPerPage || weight(end) == 0f)) {
                        if (weight(end) > 0f) visible++
                        end++
                    }
                    if (visible > 0) windows.add(first until end)
                    first = end
                }
                for ((windowIndex, window) in windows.withIndex()) {
                    val startColumn = window.first
                    if (windowIndex > 0 && y > 48f) nextPage()
                    val columns = window.last - startColumn + 1
                    val visibleWeights = window.map { weight(it) }
                    val totalWeight = visibleWeights.sum()
                    val offsets = FloatArray(columns + 1)
                    for (i in 0 until columns) offsets[i + 1] = offsets[i] + usable * visibleWeights[i] / totalWeight
                    val merges = block.mergedCells.filter { it.row >= 0 && it.column >= 0 && it.rowSpan > 0 && it.columnSpan > 0 }
                    // Index only rows actually covered by a merge; cap references to
                    // avoid adversarial overlapping regions multiplying lookup memory.
                    val mergeRows = mutableMapOf<Int, MutableList<DocumentBlock.TableMerge>>()
                    var mergeReferences = 0L
                    merges.forEach { merge ->
                        val last = minOf(block.rows.lastIndex.toLong(), merge.row.toLong() + merge.rowSpan - 1).toInt()
                        if (last >= merge.row) {
                            mergeReferences += last.toLong() - merge.row + 1
                            require(mergeReferences <= 1_000_000L) { "合并单元格范围过于复杂" }
                            for (row in merge.row..last) mergeRows.getOrPut(row) { mutableListOf() }.add(merge)
                        }
                    }
                    fun mergeAt(row: Int, col: Int) = mergeRows[row]?.firstOrNull {
                        col >= it.column && col.toLong() < it.column.toLong() + it.columnSpan
                    }
                    // Resolve each merged region's first printable row once. Hidden
                    // anchor rows/columns must not make the cell's content disappear.
                    fun firstVisibleRow(merge: DocumentBlock.TableMerge): Int? {
                        val last = minOf(block.rows.lastIndex.toLong(), merge.row.toLong() + merge.rowSpan - 1).toInt()
                        if (last < merge.row) return null
                        return (merge.row..last).firstOrNull { index ->
                            block.rowHeights.getOrNull(index)?.let { it.isFinite() && it <= 0f } != true
                        }
                    }
                    block.rows.forEachIndexed { rowIndex, row ->
                        val requestedHeight = block.rowHeights.getOrNull(rowIndex)
                        if (requestedHeight != null && requestedHeight <= 0f) return@forEachIndexed
                        val values = (startColumn until startColumn + columns).map { row.getOrNull(it).orEmpty() }
                        val wrapped = values.mapIndexed { col, value ->
                            val actualCol = startColumn + col
                            if (visibleWeights[col] <= 0f) return@mapIndexed emptyList<String>()
                            val merge = mergeAt(rowIndex, actualCol)
                            val visibleAnchor = merge?.let { m -> (maxOf(startColumn, m.column) until minOf(startColumn + columns, m.column + m.columnSpan)).firstOrNull { visibleWeights[it - startColumn] > 0f } }
                            val anchorRow = merge?.let { firstVisibleRow(it) }
                            if (merge != null && (anchorRow != rowIndex || visibleAnchor != actualCol)) emptyList()
                            else {
                                val span = if (merge == null) 1 else
                                    minOf(startColumn + columns, merge.column + merge.columnSpan) - actualCol
                                val text = if (merge == null) value else block.rows.getOrNull(merge.row)?.getOrNull(merge.column).orEmpty()
                                wrapCell(text, offsets[col + span] - offsets[col] - 10f)
                            }
                        }
                        val textLines = (wrapped.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                        // A malformed or extreme row height must not create millions of PDF pages.
                        val safeHeight = requestedHeight?.takeIf { it.isFinite() }?.coerceIn(0f, 3000f) ?: 0f
                        val minimumLines = kotlin.math.ceil(((safeHeight - 10f) / 15f).toDouble()).toInt().coerceAtLeast(1)
                        val lineCount = maxOf(textLines, minimumLines)
                        var lineStart = 0
                        while (lineStart < lineCount) {
                            val available = ((800f - y - 10f) / 15f).toInt()
                            if (available < 1) { nextPage(); continue }
                            val count = minOf(available, lineCount - lineStart)
                            val rowHeight = count * 15f + 10f
                            values.indices.forEach { col ->
                                val actualCol = startColumn + col
                                val merge = mergeAt(rowIndex, actualCol)
                                val x = left + offsets[col]
                                val x2 = left + offsets[col + 1]
                                if (merge == null) page.canvas.drawRect(x, y, x2, y + rowHeight, grid)
                                else {
                                    val first = maxOf(startColumn, merge.column)
                                    val last = minOf(startColumn + columns - 1, merge.column + merge.columnSpan - 1)
                                    if (actualCol == first) page.canvas.drawLine(x, y, x, y + rowHeight, grid)
                                    if (actualCol == last) page.canvas.drawLine(x2, y, x2, y + rowHeight, grid)
                                    if (rowIndex == firstVisibleRow(merge) && lineStart == 0) page.canvas.drawLine(x, y, x2, y, grid)
                                    if (rowIndex == minOf(block.rows.lastIndex.toLong(), merge.row.toLong() + merge.rowSpan - 1).toInt() && lineStart + count == lineCount) page.canvas.drawLine(x, y + rowHeight, x2, y + rowHeight, grid)
                                }
                                if (merge == null) wrapped[col].drop(lineStart).take(count).forEachIndexed { i, line ->
                                    page.canvas.drawText(line, x + 5f, y + 14f + i * 15f, paint)
                                }
                                else if (rowIndex == firstVisibleRow(merge) && actualCol == (maxOf(startColumn, merge.column) until minOf(startColumn + columns, merge.column + merge.columnSpan)).firstOrNull { visibleWeights[it - startColumn] > 0f }) {
                                    wrapped[col].drop(lineStart).take(count).forEachIndexed { i, line ->
                                        page.canvas.drawText(line, x + 5f, y + 14f + i * 15f, paint)
                                    }
                                }
                            }
                            y += rowHeight
                            lineStart += count
                            if (lineStart < lineCount) nextPage()
                        }
                    }
                    y += 14f
                }
            }
        }
        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return Triple(out.toByteArray(), "pdf", "application/pdf")
    }
    /** Read all worksheets using workbook relationships and preserve sparse cell coordinates. */
    /**
     * Read worksheets through workbook relationships, not assumed sheet1.xml paths.
     * This follows MarkItDown's per-sheet heading + table output model while keeping
     * the parser native and dependency-free for Android.
     */
    private fun xlsxSheets(bytes: ByteArray): List<DocBlock> {
        val files = entries(bytes)
        val workbookBytes = files["xl/workbook.xml"] ?: error("文件不是有效的 XLSX")
        val workbook = parseXml(workbookBytes)
        val workbookProperties = workbook.getElementsByTagNameNS("*", "workbookPr").item(0) as? org.w3c.dom.Element
        val uses1904DateSystem = workbookProperties?.getAttribute("date1904") in setOf("1", "true", "TRUE")
        val relBytes = files["xl/_rels/workbook.xml.rels"] ?: error("XLSX 工作表关系缺失")
        val relNodes = parseXml(relBytes).getElementsByTagNameNS("*", "Relationship")
        val relations = mutableMapOf<String, String>()
        for (i in 0 until relNodes.length) {
            val rel = relNodes.item(i) as org.w3c.dom.Element
            if (rel.getAttribute("TargetMode") == "External") continue
            val target = rel.getAttribute("Target")
            val rawPath = if (target.startsWith("/")) target.removePrefix("/") else "xl/$target"
            val segments = mutableListOf<String>()
            rawPath.split("/").forEach { part ->
                when (part) {
                    "", "." -> Unit
                    ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                    else -> segments.add(part)
                }
            }
            relations[rel.getAttribute("Id")] = segments.joinToString("/")
        }
        // Excel stores dates as serial numbers. Resolve cell style -> number format
        // so date cells are emitted as readable ISO-like values, not raw day counts.
        val customNumberFormats = mutableMapOf<Int, String>()
        files["xl/styles.xml"]?.let { stylesBytes ->
            val styles = parseXml(stylesBytes)
            val formats = styles.getElementsByTagNameNS("*", "numFmt")
            for (i in 0 until formats.length) {
                val format = formats.item(i) as org.w3c.dom.Element
                val id = format.getAttribute("numFmtId").toIntOrNull() ?: continue
                customNumberFormats[id] = format.getAttribute("formatCode")
            }
        }
        val styleNumberFormats = mutableListOf<Int>()
        files["xl/styles.xml"]?.let { stylesBytes ->
            val styles = parseXml(stylesBytes)
            val xfs = styles.getElementsByTagNameNS("*", "cellXfs")
            if (xfs.length > 0) {
                val nodes = (xfs.item(0) as org.w3c.dom.Element).getElementsByTagNameNS("*", "xf")
                for (i in 0 until nodes.length) {
                    val xf = nodes.item(i) as org.w3c.dom.Element
                    styleNumberFormats.add(xf.getAttribute("numFmtId").toIntOrNull() ?: 0)
                }
            }
        }
        // POI handles Excel number formats, elapsed time and both date epochs.
        val excelFormatter = org.apache.poi.ss.usermodel.DataFormatter(java.util.Locale.US)
        fun formatExcelNumber(raw: String, formatId: Int, formatCode: String?): String? {
            val value = raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
            val code = formatCode?.takeIf { it.isNotBlank() }
                ?: org.apache.poi.ss.usermodel.BuiltinFormats.getBuiltinFormat(formatId)
                ?: return null
            return runCatching {
                excelFormatter.formatRawCellContents(value, formatId, code, uses1904DateSystem)
            }.getOrNull()
        }
        val sharedNodes = files["xl/sharedStrings.xml"]?.let {
            parseXml(it).getElementsByTagNameNS("*", "si")
        }
        val shared = if (sharedNodes == null) emptyList() else (0 until sharedNodes.length).map { i ->
            val texts = (sharedNodes.item(i) as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
            (0 until texts.length).joinToString("") { texts.item(it).textContent.orEmpty() }
        }
        val sheetNodes = workbook.getElementsByTagNameNS("*", "sheet")
        val result = mutableListOf<DocBlock>()
        for (sheetIndex in 0 until sheetNodes.length) {
            val sheet = sheetNodes.item(sheetIndex) as org.w3c.dom.Element
            if (sheet.getAttribute("state") in setOf("hidden", "veryHidden")) continue
            val name = sheet.getAttribute("name").ifBlank { "工作表 " + (sheetIndex + 1) }
            val relationId = sheet.getAttributeNS(
                "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
            ).ifBlank { sheet.getAttribute("r:id") }
            val sheetPath = relations[relationId] ?: error("Excel 工作表关系缺失：$name")
            val sheetBytes = files[sheetPath] ?: error("Excel 工作表文件缺失：$name")
            val sheetDocument = parseXml(sheetBytes)
            val hiddenColumns = mutableListOf<IntRange>()
            val columnWidths = mutableMapOf<Int, Float>()
            val columnNodes = sheetDocument.getElementsByTagNameNS("*", "col")
            for (i in 0 until columnNodes.length) {
                val column = columnNodes.item(i) as org.w3c.dom.Element
                val first = column.getAttribute("min").toIntOrNull() ?: continue
                val last = column.getAttribute("max").toIntOrNull() ?: continue
                require(first in 1..16384 && last in first..16384) { "Excel 隐藏列范围无效" }
                val hidden = column.getAttribute("hidden") in setOf("1", "true", "TRUE")
                val width = column.getAttribute("width").toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..255f }
                if (hidden) hiddenColumns.add(first..last)
                if (hidden || width != null) for (col in first..minOf(last, 1024)) columnWidths[col] = if (hidden) 0f else width!!
            }
            val hiddenRows = mutableSetOf<Int>()
            val rowHeights = mutableMapOf<Int, Float>()
            val defaultHeight = (sheetDocument.getElementsByTagNameNS("*", "sheetFormatPr").item(0) as? org.w3c.dom.Element)?.getAttribute("defaultRowHeight")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 15f
            val rowNodes = sheetDocument.getElementsByTagNameNS("*", "row")
            val indexedRows = sortedMapOf<Int, Map<Int, String>>()
            var maxColumn = 0
            for (r in 0 until rowNodes.length) {
                val row = rowNodes.item(r) as org.w3c.dom.Element
                val rowNumber = row.getAttribute("r").toIntOrNull() ?: (r + 1)
                if (row.getAttribute("hidden") in setOf("1", "true", "TRUE")) hiddenRows.add(rowNumber)
                row.getAttribute("ht").toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..409f }?.let { rowHeights[rowNumber] = it }
                require(rowNumber in 1..100000 && !indexedRows.containsKey(rowNumber)) { "Excel 行号超出支持范围或重复：$rowNumber" }
                val cellNodes = row.getElementsByTagNameNS("*", "c")
                val cells = sortedMapOf<Int, String>()
                var nextColumn = 1
                for (c in 0 until cellNodes.length) {
                    val cell = cellNodes.item(c) as org.w3c.dom.Element
                    val reference = cell.getAttribute("r").replace("$", "")
                    val letters = reference.takeWhile { it.isLetter() }.uppercase()
                    if (reference.isNotBlank()) require(Regex("[A-Z]+[0-9]+").matches(reference) &&
                        reference.drop(letters.length).toIntOrNull() == rowNumber) { "Excel 单元格坐标无效：$reference" }
                    var column = 0
                    letters.forEach { ch -> column = column * 26 + (ch.code - 64) }
                    if (column <= 0) column = nextColumn
                    require(column in 1..1024 && !cells.containsKey(column)) { "Excel 列号超出支持范围或重复：$column" }
                    val rawValue = cell.getElementsByTagNameNS("*", "v").item(0)?.textContent.orEmpty()
                    val styleIndex = cell.getAttribute("s").toIntOrNull() ?: 0
                    val numberFormatId = styleNumberFormats.getOrNull(styleIndex) ?: 0
                    val numberFormatCode = customNumberFormats[numberFormatId]
                    val formula = cell.getElementsByTagNameNS("*", "f").item(0)?.textContent.orEmpty()
                    val value = when (cell.getAttribute("t")) {
                        "s" -> rawValue.toIntOrNull()?.let { index ->
                            require(index in shared.indices) { "Excel 共享字符串索引无效：$rawValue" }
                            shared[index]
                        } ?: error("Excel 共享字符串索引无效：$rawValue")
                        "inlineStr" -> {
                            val nodes = cell.getElementsByTagNameNS("*", "t")
                            (0 until nodes.length).joinToString("") { nodes.item(it).textContent.orEmpty() }
                        }
                        "b" -> if (rawValue.isBlank()) formula.takeIf { it.isNotBlank() }?.let { "=$it" }.orEmpty() else if (rawValue == "1") "TRUE" else "FALSE"
                        "e" -> if (rawValue.isBlank()) "" else rawValue
                        "d", "str" -> rawValue
                        else -> formatExcelNumber(rawValue, numberFormatId, numberFormatCode)
                            ?: rawValue.ifBlank { formula.takeIf { it.isNotBlank() }?.let { "=$it" }.orEmpty() }
                    }
                    cells[column] = value
                    nextColumn = column + 1
                    maxColumn = maxOf(maxColumn, column)
                }
                indexedRows[rowNumber] = cells
            }
            // Parse merge ranges before sizing the grid: Excel often omits the
            // blank bottom/right cells inside a merged range from sheetData.
            fun cellCoordinate(reference: String): Pair<Int, Int>? {
                val match = Regex("^\\$?([A-Za-z]+)\\$?([0-9]+)$").matchEntire(reference.trim())
                    ?: return null
                var column = 0
                match.groupValues[1].uppercase().forEach { ch ->
                    column = column * 26 + (ch.code - 64)
                }
                val row = match.groupValues[2].toIntOrNull() ?: return null
                if (column <= 0 || row <= 0) return null
                return row to column
            }
            val mergeNodes = sheetDocument.getElementsByTagNameNS("*", "mergeCell")
            require(mergeNodes.length <= 10000) { "Excel 合并单元格数量超过支持上限" }
            val merges = (0 until mergeNodes.length).map { mergeIndex ->
                val ref = (mergeNodes.item(mergeIndex) as? org.w3c.dom.Element)
                    ?.getAttribute("ref").orEmpty()
                val parts = ref.split(":")
                require(parts.size == 2) { "Excel 合并单元格范围无效：$ref" }
                val start = cellCoordinate(parts[0]) ?: error("Excel 合并单元格起点无效：$ref")
                val finish = cellCoordinate(parts[1]) ?: error("Excel 合并单元格终点无效：$ref")
                require(finish.first >= start.first && finish.second >= start.second &&
                    start.first in 1..100000 && finish.first <= 100000 &&
                    start.second in 1..1024 && finish.second <= 1024) {
                    "Excel 合并单元格范围超出支持边界：$ref"
                }
                DocumentBlock.TableMerge(
                    row = start.first - 1,
                    column = start.second - 1,
                    rowSpan = finish.first - start.first + 1,
                    columnSpan = finish.second - start.second + 1
                )
            }
            // Overlapping merged ranges make anchor ownership ambiguous and can
            // cause duplicate or missing text during PDF/Markdown export.
            val sortedMerges = merges.sortedWith(compareBy<DocumentBlock.TableMerge> { it.row }.thenBy { it.column })
            for (i in sortedMerges.indices) {
                val current = sortedMerges[i]
                val currentLastRow = current.row.toLong() + current.rowSpan
                val currentLastColumn = current.column.toLong() + current.columnSpan
                for (j in i + 1 until sortedMerges.size) {
                    val other = sortedMerges[j]
                    if (other.row.toLong() >= currentLastRow) break
                    val otherLastColumn = other.column.toLong() + other.columnSpan
                    require(other.column.toLong() >= currentLastColumn || otherLastColumn <= current.column.toLong()) {
                        "Excel 合并单元格范围相互重叠，无法可靠转换"
                    }
                }
            }
            val lastRow = maxOf(indexedRows.keys.maxOrNull() ?: 0,
                merges.maxOfOrNull { it.row + it.rowSpan } ?: 0)
            maxColumn = maxOf(maxColumn, merges.maxOfOrNull { it.column + it.columnSpan } ?: 0)
            if (lastRow > 0 && maxColumn > 0) {
                // Reject pathological sparse grids before allocating rectangular output.
                require(lastRow <= 100_000 && maxColumn <= 1024 &&
                    lastRow.toLong() * maxColumn.toLong() <= 1_000_000L) {
                    "工作表范围过大，暂不支持转换；请缩小有效单元格或合并区域"
                }
                // Precompute visibility and merge anchors. Testing every cell against
                // every merged range/hidden-column interval is prohibitively expensive
                // on large but otherwise valid worksheets.
                val hiddenColumnSet = (1..maxColumn).filter { column -> hiddenColumns.any { column in it } }.toHashSet()
                val mergeAnchorColumnsByRow = merges.groupBy { it.row }
                    .mapValues { (_, rowMerges) -> rowMerges.map { it.column }.toHashSet() }
                // Preserve sparse coordinates and materialize blank cells covered
                // by a merge without copying the top-left value into them.
                val values = (1..lastRow).map { rowNumber ->
                    val cells = indexedRows[rowNumber].orEmpty()
                    val mergeAnchors = mergeAnchorColumnsByRow[rowNumber - 1].orEmpty()
                    (1..maxColumn).map { column ->
                        if ((rowNumber in hiddenRows || column in hiddenColumnSet) && column - 1 !in mergeAnchors) "" else cells[column].orEmpty()
                    }
                }
                result.add(DocBlock(false, name, pageBreakBefore = true))
                result.add(DocBlock(true, rows = values, mergedCells = merges,
                    columnWidths = (1..maxColumn).map { columnWidths[it] ?: 8.43f },
                    rowHeights = (1..lastRow).map { if (it in hiddenRows) 0f else rowHeights[it] ?: defaultHeight }))
            }
        }
        return result
    }

    private fun orderedSlidePaths(files: Map<String, ByteArray>): List<String> {
        val presentation = files["ppt/presentation.xml"] ?: error("PPT 缺少演示文稿信息")
        val rels = files["ppt/_rels/presentation.xml.rels"] ?: error("PPT 缺少幻灯片关系")
        val relations = mutableMapOf<String, String>()
        val nodes = parseXml(rels).getElementsByTagNameNS("*", "Relationship")
        for (i in 0 until nodes.length) {
            val node = nodes.item(i) as org.w3c.dom.Element
            if (node.getAttribute("TargetMode").equals("External", ignoreCase = true)) continue
            if (!node.getAttribute("Type").endsWith("/slide")) continue
            val target = node.getAttribute("Target")
            val parts = mutableListOf<String>()
            val path = if (target.startsWith("/")) target.drop(1) else "ppt/$target"
            path.split('/').forEach { part ->
                when (part) {
                    "", "." -> Unit
                    ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                    else -> parts.add(part)
                }
            }
            val id = node.getAttribute("Id")
            require(id.isNotBlank() && relations.put(id, parts.joinToString("/")) == null) { "PPT 幻灯片关系 ID 缺失或重复" }
        }
        val ids = parseXml(presentation).getElementsByTagNameNS("*", "sldId")
        val seen = mutableSetOf<String>()
        return (0 until ids.length).map { i ->
            val node = ids.item(i) as org.w3c.dom.Element
            val id = node.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                .ifBlank { node.getAttribute("r:id") }
            require(seen.add(id)) { "PPT 幻灯片引用重复：$id" }
            val path = relations[id] ?: error("幻灯片关系缺失：$id")
            require(files.containsKey(path)) { "幻灯片文件缺失：$path" }
            path
        }
    }

    private fun pptSlides(bytes: ByteArray): List<List<String>> {
        val e = entries(bytes)
        return orderedSlidePaths(e).map { path ->
                val nodes = parseXml(e.getValue(path)).getElementsByTagNameNS("*","t")
                (0 until nodes.length).map { nodes.item(it).textContent ?: "" }
            }
    }

    /**
     * Render PPTX text boxes and pictures at their original slide coordinates.
     * PowerPoint uses EMUs; coordinates are scaled proportionally onto a PDF slide.
     */
    private fun pptToPdf(bytes: ByteArray): Triple<ByteArray,String,String> {
        val files = entries(bytes)
        val presentation = files["ppt/presentation.xml"] ?: error("文件不是有效的 PPTX")
        val sizeNode = parseXml(presentation).getElementsByTagNameNS("*", "sldSz").item(0) as? org.w3c.dom.Element
        val sourceWidth = sizeNode?.getAttribute("cx")?.toFloatOrNull() ?: 9144000f
        val sourceHeight = sizeNode?.getAttribute("cy")?.toFloatOrNull() ?: 5143500f
        val pageWidth = 960
        require(sourceWidth.isFinite() && sourceHeight.isFinite() && sourceWidth > 0f && sourceHeight > 0f) { "PPTX 幻灯片尺寸无效" }
        val pageHeight = (pageWidth * sourceHeight / sourceWidth).toInt()
        require(pageHeight in 1..1800) { "PPTX 幻灯片宽高比例超出支持范围" }
        val scale = pageWidth / sourceWidth
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 18f }
        val pdf = PdfDocument()
        val slidePaths = orderedSlidePaths(files)
        if (slidePaths.isEmpty()) error("PPTX 中没有可识别的幻灯片")
        slidePaths.forEachIndexed { index, slidePath ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create())
            val slide = parseXml(files.getValue(slidePath))
            val shapes = slide.getElementsByTagNameNS("*", "sp")
            for (shapeIndex in 0 until shapes.length) {
                val shape = shapes.item(shapeIndex) as org.w3c.dom.Element
                val transform = shape.getElementsByTagNameNS("*", "xfrm").item(0) as? org.w3c.dom.Element ?: continue
                val offset = transform.getElementsByTagNameNS("*", "off").item(0) as? org.w3c.dom.Element ?: continue
                val extent = transform.getElementsByTagNameNS("*", "ext").item(0) as? org.w3c.dom.Element ?: continue
                val x = (offset.getAttribute("x").toFloatOrNull() ?: 0f) * scale
                val y = (offset.getAttribute("y").toFloatOrNull() ?: 0f) * scale
                val w = (extent.getAttribute("cx").toFloatOrNull() ?: 0f) * scale
                val h = (extent.getAttribute("cy").toFloatOrNull() ?: 0f) * scale
                if (w <= 0f || h <= 0f) continue
                val paragraphs = shape.getElementsByTagNameNS("*", "p")
                var textY = y + 20f
                for (pIndex in 0 until paragraphs.length) {
                    val paragraph = paragraphs.item(pIndex)
                    val texts = (paragraph as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
                    val line = (0 until texts.length).joinToString("") { texts.item(it).textContent.orEmpty() }
                    if (line.isNotBlank()) {
                        val lines = mutableListOf<String>()
                        var current = StringBuilder()
                        line.forEach { ch ->
                            if (current.isNotEmpty() && paint.measureText(current.toString() + ch) > (w - 12f).coerceAtLeast(20f)) {
                                lines.add(current.toString()); current = StringBuilder()
                            }
                            current.append(ch)
                        }
                        if (current.isNotEmpty()) lines.add(current.toString())
                        lines.forEach { value ->
                            if (textY < y + h) page.canvas.drawText(value, x + 6f, textY, paint)
                            textY += paint.textSize * 1.25f
                        }
                    }
                }
            }

            // Place embedded pictures using each slide's relationship map.
            val relPath = slidePath.substringBeforeLast("/") + "/_rels/" + slidePath.substringAfterLast("/") + ".rels"
            val relBytes = files[relPath]
            val relationships = mutableMapOf<String, String>()
            if (relBytes != null) {
                val rels = parseXml(relBytes).getElementsByTagNameNS("*", "Relationship")
                for (r in 0 until rels.length) {
                    val rel = rels.item(r) as org.w3c.dom.Element
                    if (!rel.getAttribute("TargetMode").equals("External", ignoreCase = true)) relationships[rel.getAttribute("Id")] = rel.getAttribute("Target")
                }
            }
            val pictures = slide.getElementsByTagNameNS("*", "pic")
            for (picIndex in 0 until pictures.length) {
                val picture = pictures.item(picIndex) as org.w3c.dom.Element
                val blip = picture.getElementsByTagNameNS("*", "blip").item(0) as? org.w3c.dom.Element ?: continue
                val relationId = blip.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")
                    .ifBlank { blip.getAttribute("r:embed") }
                val target = relationships[relationId] ?: continue
                val segments = mutableListOf<String>()
                val rawPath = if (target.startsWith("/")) target.removePrefix("/") else slidePath.substringBeforeLast("/") + "/" + target
                var validPath = true
                rawPath.split("/").forEach { part ->
                    when (part) {
                        "", "." -> Unit
                        ".." -> if (segments.isEmpty()) validPath = false else segments.removeAt(segments.lastIndex)
                        else -> segments.add(part)
                    }
                }
                if (!validPath) continue
                val imageBytes = files[segments.joinToString("/")] ?: continue
                val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: continue
                val transform = picture.getElementsByTagNameNS("*", "xfrm").item(0) as? org.w3c.dom.Element
                val offset = transform?.getElementsByTagNameNS("*", "off")?.item(0) as? org.w3c.dom.Element
                val extent = transform?.getElementsByTagNameNS("*", "ext")?.item(0) as? org.w3c.dom.Element
                if (offset != null && extent != null) {
                    val left = offset.getAttribute("x").toFloatOrNull()?.times(scale) ?: 0f
                    val top = offset.getAttribute("y").toFloatOrNull()?.times(scale) ?: 0f
                    val right = left + (extent.getAttribute("cx").toFloatOrNull()?.times(scale) ?: bitmap.width.toFloat())
                    val bottom = top + (extent.getAttribute("cy").toFloatOrNull()?.times(scale) ?: bitmap.height.toFloat())
                    page.canvas.drawBitmap(bitmap, null, android.graphics.RectF(left, top, right, bottom), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
                bitmap.recycle()
            }
            pdf.finishPage(page)
        }
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return Triple(out.toByteArray(), "pdf", "application/pdf")
    }
    private fun makeDocx(lines: List<String>): ByteArray = zip(mapOf(
        "[Content_Types].xml" to """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""",
        "_rels/.rels" to """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""",
        "word/document.xml" to """<?xml version="1.0"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>${lines.joinToString("") { "<w:p><w:r><w:t xml:space=\"preserve\">${esc(it)}</w:t></w:r></w:p>" }}<w:sectPr/></w:body></w:document>"""
    ))
    private fun makeXlsx(rows: List<List<String>>): ByteArray {
        val data = rows.mapIndexed { ri,row ->
            """<row r="${ri+1}">${row.mapIndexed { ci,v -> """<c r="${col(ci+1)}${ri+1}" t="inlineStr"><is><t xml:space="preserve">${esc(v)}</t></is></c>""" }.joinToString("")}</row>"""
        }.joinToString("")
        return zip(mapOf(
            "[Content_Types].xml" to """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
            "_rels/.rels" to """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
            "xl/workbook.xml" to """<?xml version="1.0"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="转换结果" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
            "xl/worksheets/sheet1.xml" to """<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$data</sheetData></worksheet>"""
        ))
    }
    private fun zip(values: Map<String,String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> values.forEach { (n,v) -> z.putNextEntry(ZipEntry(n)); z.write(v.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }
    private fun col(n0: Int): String {
        var n=n0; var s=""
        while(n>0){ val r=(n-1)%26; s=('A'.code+r).toChar()+s; n=(n-1)/26 }
        return s
    }
    private fun esc(s: String) = s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;")
}
