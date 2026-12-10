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
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.rendering.ImageType
import java.io.*
import java.util.zip.*
import javax.xml.parsers.DocumentBuilderFactory

data class ConversionOutput(val file: File, val mimeType: String, val extension: String)

object ConversionEngine {
    fun convert(context: Context, uri: Uri, taskId: String): ConversionOutput {
        val input = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取所选文件")
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else "converted"
        } ?: "converted"
        val base = name.substringBeforeLast('.', "converted").ifBlank { "converted" }
        val result = when (taskId) {
            "pdf_word" -> pdfToDocx(context, input)
            "pdf_excel" -> pdfToXlsx(context, input)
            "pdf_image" -> pdfToImages(context, input)
            "word_pdf" -> linesToPdf(docxLines(input))
            "word_txt" -> Triple(docxLines(input).joinToString("\n").toByteArray(), "txt", "text/plain")
            "excel_pdf" -> linesToPdf(xlsxRows(input).map { it.joinToString("    ") })
            "ppt_pdf" -> linesToPdf(pptSlides(input).flatten())
            "image_pdf" -> imageToPdf(input)
            else -> error("该转换类型尚未接入转换引擎")
        }
        val file = File(context.cacheDir, base + "." + result.second)
        FileOutputStream(file).use { it.write(result.first) }
        return ConversionOutput(file, result.third, result.second)
    }

    private fun pdfText(context: Context, bytes: ByteArray): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(ByteArrayInputStream(bytes)).use { PDFTextStripper().getText(it) }
    }
    private fun pdfToDocx(context: Context, bytes: ByteArray): Triple<ByteArray,String,String> {
        val text = pdfText(context, bytes)
        if (text.isBlank()) error("PDF 中没有可提取的文本，扫描版 PDF 需要先进行 OCR 识别")
        return Triple(makeDocx(text.lines()), "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    }
    private fun pdfToXlsx(context: Context, bytes: ByteArray): Triple<ByteArray,String,String> {
        val text = pdfText(context, bytes)
        if (text.isBlank()) error("PDF 中没有可提取的表格文本，扫描版 PDF 暂不支持自动识别")
        val rows = text.lines().filter { it.isNotBlank() }.map { it.trim().split(Regex("\\s{2,}|\\t+")) }
        return Triple(makeXlsx(rows), "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    }
    private fun pdfToImages(context: Context, bytes: ByteArray): Triple<ByteArray,String,String> {
        PDFBoxResourceLoader.init(context.applicationContext)
        val doc = PDDocument.load(ByteArrayInputStream(bytes))
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val renderer = PDFRenderer(doc)
            for (i in 0 until doc.numberOfPages) {
                val bitmap = renderer.renderImageWithDPI(i, 120f, ImageType.RGB)
                val png = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
                bitmap.recycle()
                zip.putNextEntry(ZipEntry("page_" + (i + 1) + ".png"))
                zip.write(png.toByteArray())
                zip.closeEntry()
            }
        }
        doc.close()
        return Triple(out.toByteArray(), "zip", "application/zip")
    }
    private fun imageToPdf(bytes: ByteArray): Triple<ByteArray,String,String> {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("无法识别图片文件")
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), 1).create())
        page.canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out); pdf.close(); bitmap.recycle()
        return Triple(out.toByteArray(), "pdf", "application/pdf")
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
        val map = linkedMapOf<String,ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory) map[e.name] = z.readBytes(); z.closeEntry() }
        }
        return map
    }
    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document {
        val f = DocumentBuilderFactory.newInstance()
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        f.setFeature("http://xml.org/sax/features/external-general-entities", false)
        f.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        return f.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }
    private fun docxLines(bytes: ByteArray): List<String> {
        val xml = entries(bytes)["word/document.xml"] ?: error("文件不是有效的 DOCX")
        val doc = parseXml(xml); val ps = doc.getElementsByTagNameNS("*", "p")
        return (0 until ps.length).map { i ->
            val ts = (ps.item(i) as org.w3c.dom.Element).getElementsByTagNameNS("*", "t")
            (0 until ts.length).joinToString("") { ts.item(it).textContent ?: "" }
        }.filter { it.isNotBlank() }
    }
    private fun xlsxRows(bytes: ByteArray): List<List<String>> {
        val e = entries(bytes); val shared = e["xl/sharedStrings.xml"]?.let { parseXml(it).getElementsByTagNameNS("*","t") } 
        val strings = if (shared == null) emptyList() else (0 until shared.length).map { shared.item(it).textContent ?: "" }
        val xml = e["xl/worksheets/sheet1.xml"] ?: error("未找到 XLSX 工作表")
        val rows = parseXml(xml).getElementsByTagNameNS("*","row")
        return (0 until rows.length).map { r ->
            val cells = (rows.item(r) as org.w3c.dom.Element).getElementsByTagNameNS("*","c")
            (0 until cells.length).map { c ->
                val cell = cells.item(c) as org.w3c.dom.Element
                val v = cell.getElementsByTagNameNS("*","v").item(0)?.textContent.orEmpty()
                if (cell.getAttribute("t") == "s") strings.getOrNull(v.toIntOrNull() ?: -1).orEmpty() else v
            }
        }
    }
    private fun pptSlides(bytes: ByteArray): List<List<String>> {
        val e = entries(bytes)
        return e.keys.filter { Regex("ppt/slides/slide[0-9]+\\.xml").matches(it) }
            .sortedBy { it.substringAfter("slide").substringBefore(".").toIntOrNull() ?: 0 }
            .map { path ->
                val nodes = parseXml(e.getValue(path)).getElementsByTagNameNS("*","t")
                (0 until nodes.length).map { nodes.item(it).textContent ?: "" }
            }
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
