from pathlib import Path
import re

root = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
hub = (root / "ConversionHubScreen.kt").read_text(encoding="utf-8")
engine = (root / "ConversionEngine.kt").read_text(encoding="utf-8")
ids = re.findall(r'ConversionTool\("([^"]+)"', hub)
dispatch = set(re.findall(r'"([a-z_]+)"\s*->', engine))
if "fun PdfPageManagerScreen(" in hub and "fun managePdf(" in engine and "fun pdfPageCount(" in engine:
    dispatch.add("pdf_manage")
missing = [task for task in ids if task not in dispatch]
if missing:
    raise SystemExit("Conversion tasks missing engine dispatch: " + ", ".join(missing))
for marker in ['Text("开始转换"', "ConversionEngine.convert(context, uri, taskId)", "ActivityResultContracts.CreateDocument", "systemBarsPadding()"]:
    if marker not in hub:
        raise SystemExit("Conversion UI verification failed: " + marker)
if hub.count(".systemBarsPadding()") < 2:
    raise SystemExit("Both conversion hub and task page must respect system bars")
engine = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ConversionEngine.kt").read_text(encoding="utf-8")
for marker in ["pdfLayouts(", "makeLayoutDocx(", "wordTable(", "docxBlocks(", "rowsToPdf(", "blocksToPdf(", "pptToPdf(", "xlsxSheets(", "imageBytes = it", "fun managePdf(", "fun pdfPageCount("]:
    if marker not in engine:
        raise SystemExit("Structured conversion verification failed: " + marker)
if '"word_pdf" -> docxToPdf(input)' not in engine or '"excel_pdf" -> rowsToPdf(xlsxSheets(input))' not in engine:
    raise SystemExit("Office-to-PDF conversion is not using structured rendering")
if 'com.tom-roush:pdfbox-android:2.0.27.0' not in Path("source/ShiWanJu-Android/app/build.gradle.kts").read_text(encoding="utf-8"):
    raise SystemExit("PDFBox Android dependency was not installed")
proguard = Path("source/ShiWanJu-Android/app/proguard-rules.pro")
if not proguard.is_file() or "-dontwarn com.gemalto.jp2.**" not in proguard.read_text(encoding="utf-8"):
    raise SystemExit("Optional PDFBox JPEG2000 R8 rule was not installed")
if "OpenMultipleDocuments()" not in hub or 'execute("merge")' not in hub or 'execute("split")' not in hub:
    raise SystemExit("PDF page manager UI is missing multi-file merge or split actions")
for marker in ['"merge" ->', '"split" ->', '"extract" ->', '"delete" ->', '"rotate"']:
    if marker not in engine:
        raise SystemExit("PDF page operation missing: " + marker)
model = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/DocumentStructure.kt").read_text(encoding="utf-8")
writer = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/DocumentStructure.kt").read_text(encoding="utf-8")
for marker in ["data class StructuredDocument(", "sealed class DocumentBlock", "data class Heading(", "data class Paragraph(", "data class ListItem(", "data class Table(", "data class Image(", "data class Link(", "data class Code(", "object DocumentMarkdownWriter", "appendTable("]:
    if marker not in model:
        raise SystemExit("Shared document model verification failed: " + marker)
for marker in ['headingLevel = headingLevel', 'listLevel = listLevel', 'private fun parseCsv(', 'private fun htmlStructuredDocument(', 'private fun textStructuredDocument(', 'private fun codeStructuredDocument(', '"pdf_md" -> markdownOutput(pdfStructuredDocument(base, context, input))', '"word_md" -> markdownOutput(docxStructuredDocument(base, input))', '"excel_md" -> markdownOutput(xlsxStructuredDocument(base, input))', '"ppt_md" -> markdownOutput(pptStructuredDocument(base, input))', '"txt_md" -> markdownOutput(textStructuredDocument(base, input))', '"csv_md" -> markdownOutput(csvStructuredDocument(base, input))', '"html_md" -> markdownOutput(htmlStructuredDocument(base, input))', '"json_md" -> markdownOutput(codeStructuredDocument(base, "json", input))', '"xml_md" -> markdownOutput(codeStructuredDocument(base, "xml", input))']:
    if marker not in engine:
        raise SystemExit("Markdown adapter is not connected: " + marker)
for task in ["pdf_md", "word_md", "excel_md", "ppt_md", "txt_md", "csv_md", "html_md", "json_md", "xml_md"]:
    if task not in ids:
        raise SystemExit("Markdown export tool is missing from conversion hub: " + task)
if "application/octet-stream" not in hub:
    raise SystemExit("Markdown bundle output must allow dynamic .md or .zip extensions")

# Android's XML parser must be namespace-aware for OOXML and tolerate providers
# that do not implement optional Xerces feature URIs without dropping XXE defenses.
for marker in [
    "f.isNamespaceAware = true",
    "f.isExpandEntityReferences = false",
    "builder.setEntityResolver",
    'org.xml.sax.InputSource(java.io.StringReader(""))',
    "runCatching {",
    "FEATURE_SECURE_PROCESSING",
    "disallow-doctype-decl",
    "external-general-entities",
    "external-parameter-entities",
    "http://javax.xml.XMLConstants/property/accessExternalDTD",
    "http://javax.xml.XMLConstants/property/accessExternalSchema",
    "builder.setEntityResolver",
    'org.xml.sax.InputSource(java.io.StringReader(""))'
]:
    if marker not in engine:
        raise SystemExit("Android XML parser compatibility/security verification failed: " + marker)

# HTML extraction must match complete nested semantic blocks, retain link targets,
# distinguish header cells, and fail clearly when no readable body content exists.
for marker in [
    'val opening = Regex("(?is)<(h[1-6]|p|li|blockquote|pre|table)',
    'val tagPattern = Regex("(?is)</?"+tag+',
    'if (closingEnd < 0)',
    'headerRow = hasHeaderCells',
    'Regex("(?is)<th\\\\b")',
    'val withLinks = Regex("(?is)<a\\\\b',
    'replace("(", "%28").replace(")", "%29")',
    "replace(160.toChar(), ' ') ",
    'HTML 文件中没有识别到可转换的正文内容'
]:
    if marker not in engine:
        raise SystemExit("HTML nested structure/link verification failed: " + marker)
for marker in ['private fun markdownOutput(document: StructuredDocument)', 'ZipOutputStream(archive)', 'safeArchiveName()', 'return Triple(archive.toByteArray(), "zip", "application/zip")']:
    if marker not in engine:
        raise SystemExit("Markdown image bundle support is missing: " + marker)
if 'append("](images/image_")' not in model or '图片资源缺失' not in model:
    raise SystemExit("Markdown image references are not wired to exported assets")
# DOCX header/footer blocks are appended after the body, so the block collection must be mutable.
if ".filterNotNull().toMutableList()" not in engine:
    raise SystemExit("DOCX header/footer extraction requires a mutable block collection")
# HTML table cells must convert supported Markdown inline tokens after escaping.
for marker in [
    'private fun markdownInlineToHtml(value: String): String',
    'html.replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")',
    'html.replace(Regex("~~(.+?)~~"), "<del>$1</del>")',
    'append(markdownInlineToHtml(row.getOrNull(column).orEmpty()))'
]:
    if marker not in writer:
        raise SystemExit("HTML table inline formatting verification failed: " + marker)

# Word table gridSpan/vMerge metadata is carried into the shared table model.
for marker in [
    'directChildren(it, "gridSpan")',
    'directChildren(it, "vMerge")',
    'DocumentBlock.TableMerge(rowIndex, column, 1, gridSpan)',
    'existing.copy(rowSpan = existing.rowSpan + 1)',
    'mergedCells = block.mergedCells'
]:
    if marker not in engine:
        raise SystemExit("DOCX merged-cell extraction verification failed: " + marker)

# DOCX table-cell images are extracted through cell drawing relationships.
for marker in [
    'val tableImages = mutableListOf<ByteArray>()',
    'val cellEmbeds = cell.getElementsByTagNameNS("*", "blip")',
    'relMap[relationId]?.let { tableImages.add(it) }',
    '" [表格图片 " + tableImages.size + "]"',
    'tableImages.forEach { imageBytes ->',
    'blocks.add(DocBlock(false, imageBytes = imageBytes))'
]:
    if marker not in engine:
        raise SystemExit("DOCX table image extraction verification failed: " + marker)

# DOCX images support both DrawingML a:blip and legacy VML v:imagedata references.
for marker in [
    'fun imageRelationIds(node: org.w3c.dom.Node): List<String>',
    'getElementsByTagNameNS("*", "blip")',
    'getElementsByTagNameNS("*", "imagedata")',
    'image.getAttribute("r:id")',
    'imageRelationIds(paragraph)',
    'imageRelationIds(cell)'
]:
    if marker not in engine:
        raise SystemExit("DOCX DrawingML/VML image relationship verification failed: " + marker)

# DOCX table cells reuse the same inline renderer as body paragraphs so run
# formatting and relationship-backed hyperlinks survive table extraction.
for marker in [
    'fun renderInline(element: org.w3c.dom.Node): String',
    'val richParagraphs = (0 until paragraphs.length).map',
    'append(renderInline(children.item(childIndex)))',
    'richParagraphs.joinToString("  \\n")'
]:
    if marker not in engine:
        raise SystemExit("DOCX rich table-cell extraction verification failed: " + marker)

# Regression guards for the MarkItDown-style semantic extraction improvements.
for marker in [
    'markdownText = inlineMarkdown.ifBlank { it }',
    'hyperlinkTargets[rel.getAttribute("Id")] = target',
    'type.endsWith("/header") -> "页眉"',
    'type.endsWith("/footer") -> "页脚"',
    'val seenParts = mutableSetOf<String>()',
    'listOrdered = numberFormat?.let { it in orderedFormats } == true',
    'builtInDateFormats',
    'formatExcelDate(rawValue, numberFormatId, numberFormatCode, uses1904DateSystem)',
    'formula.takeIf { it.isNotBlank() }',
    'getAttribute("date1904")',
    "uses1904DateSystem",
    "calendar.set(1904, java.util.Calendar.JANUARY, 1, 0, 0, 0)",
    'DocumentBlock.Table(values, headerRow = true)',
    'endsWith("/notesSlide")',
    'DocumentBlock.Paragraph(noteText)'
]:
    if marker not in engine:
        raise SystemExit("Office semantic extraction regression: " + marker)
# XLSX merged ranges preserve their original geometry in HTML table output.
for marker in [
    'getElementsByTagNameNS("*", "mergeCell")',
    'fun cellCoordinate(reference: String): Pair<Int, Int>?',
    'Regex("^\\\\$?([A-Za-z]+)\\\\$?([0-9]+)$")',
    'merges.maxOfOrNull { it.row + it.rowSpan }',
    'merges.maxOfOrNull { it.column + it.columnSpan }',
    'DocumentBlock.TableMerge(',
    'mergedCells = block.mergedCells',
    'val rowSpan = merge.rowSpan',
    'val columnSpan = merge.columnSpan'
]:
    if marker not in engine:
        raise SystemExit("XLSX merged-cell extraction verification failed: " + marker)
for marker in [
    'if (table.mergedCells.isNotEmpty())',
    'append(" rowspan=\\\"")',
    'append(" colspan=\\\"")',
    'if (coordinate in covered) continue'
]:
    if marker not in model:
        raise SystemExit("Merged-cell Markdown serialization verification failed: " + marker)

# PPTX Markdown extraction orders top-level text, tables and pictures by slide coordinates.
for marker in [
    'data class PositionedNode(val x: Long, val y: Long',
    'local == "sp" || local == "graphicFrame" || local == "pic"',
    'sortedWith(compareBy<PositionedNode> { it.y }.thenBy { it.x }',
    '"graphicFrame" ->',
    '"pic" ->',
    'targets[relationId]',
    'endsWith("/notesSlide")'
]:
    if marker not in engine:
        raise SystemExit("PPTX visual reading-order verification failed: " + marker)

# Legacy XLS must fail explicitly on Android linkage and avoid materializing
# every covered coordinate for merged Markdown output.
for marker in [
    '当前 Android 环境无法加载旧版 Excel 解析组件',
    'val intervals = mutableMapOf<Int, MutableList<IntRange>>()',
    'anchors.containsKey(rowIndex to col)',
    'intervals[rowIndex].orEmpty().none { col in it }',
]:
    if marker not in engine:
        raise SystemExit("Legacy XLS Android/merge verification failed: " + marker)
if 'val covered = block.mergedCells.flatMap' in engine:
    raise SystemExit("Legacy XLS must not expand every merged cell into a Pair")

# Legacy DOC must report Android linkage errors and reject empty text exports.
for marker in [
    'private fun readLegacyWordBlocks(bytes: ByteArray): List<DocBlock>',
    'val blocks = readLegacyWordBlocks(bytes)',
    '旧版 Word 中没有可提取的正文、表格或图片',
    '.replace("\\u0007", "\\n")',
    '.replace("\\u000B", "\\n")',
    '.replace("\\u000C", "\\n")',
    '.replace("\\r\\n", "\\n")',
    ".replace('\\r', '\\n')",
    '旧版 Word 图片数量超过支持上限',
    '旧版 Word 中没有可导出的文字或表格内容',
    '当前 Android 环境无法加载旧版 Word 解析组件',
]:
    if marker not in engine:
        raise SystemExit("Legacy DOC Android compatibility verification failed: " + marker)

# Legacy PPT must not invoke AWT-backed geometry APIs on Android. The current
# binary PPT adapter deliberately extracts text only and degrades with a clear
# message if an AWT-linked POI class cannot be loaded.
for marker in [
    'private fun legacyPptDocument(title: String, bytes: ByteArray): StructuredDocument',
    'slide.shapes.forEach { shape ->',
    '(shape as? HSLFTextShape)?.text',
    "?.replace('\\u000B', '\\n')",
    '?.replace("\\u0000", "")',
    'if (!text.isNullOrEmpty()) {',
    'require(blocks.any { !it.pageBreakBefore && it.text.isNotBlank() })',
    'catch (error: org.apache.poi.EncryptedDocumentException)',
    'catch (error: LinkageError)',
    '当前 Android 环境无法加载旧版 PPT 所需的图形类',
    'private fun legacyPptToPdf(bytes: ByteArray)',
    'return blocksToPdf(blocks)',
    'rowHeights = (0..lastRow).map { rowIndex -> sheet.getRow(rowIndex)?.let { if (it.zeroHeight) 0f else it.heightInPoints } ?: sheet.defaultRowHeightInPoints }))',
]:
    if marker not in engine:
        raise SystemExit("Legacy Office Android compatibility verification failed: " + marker)
for marker in ['legacyShapeCoordinate(', 'legacyGeometryValue(', 'getPageSize', 'getAnchor']:
    if marker in engine:
        raise SystemExit("Android-incompatible legacy PPT geometry API remains: " + marker)

# PPTX success requires real content, not generated slide/section headings.
for marker in [
    'blocks.any { it is DocumentBlock.Paragraph || it is DocumentBlock.Table || it is DocumentBlock.Image }',
    'val noteShapes = parseXml(notesBytes).getElementsByTagNameNS("*", "sp")',
    'setOf("sldNum", "dt", "hdr", "ftr")',
    'val paragraphs = shape.getElementsByTagNameNS("*", "p")',
    '.filter { it.isNotBlank() }.joinToString("\\n")',
]:
    if marker not in engine:
        raise SystemExit("PPTX content/notes verification failed: " + marker)

# PPTX embedded charts export cached categories and series values as Markdown tables.
for marker in [
    'val chartRelationId = chart?.getAttributeNS(',
    'val chartBytes = targets[chartRelationId]',
    'getElementsByTagNameNS("*", "ser")',
    'cachedValues(valueNode, "numCache")',
    'cachedValues(categoryNode, "strCache")',
    'DocumentBlock.Heading("图表数据", 3)',
    'DocumentBlock.Table(listOf(headers) + rows, headerRow = true)'
]:
    if marker not in engine:
        raise SystemExit("PPTX chart extraction verification failed: " + marker)

# PDF OCR must cover scanned pages and raster images embedded in mixed pages,
# while keeping ordinary text-only pages on the lightweight PDFBox path.
for marker in [
    "pageHasImages",
    "rows.isEmpty() || pageHasImages",
    "ChineseTextRecognizerOptions.Builder().build()",
    "recognized.textBlocks.flatMap { it.lines }",
    "bitmap.recycle()",
    "activeRecognizer.process(InputImage.fromBitmap(bitmap, 0))",
    "requestedPixels",
    "10_000_000f / requestedPixels",
    "4096f / maxOf(requestedWidth, requestedHeight)",
    "renderImageWithDPI(pageIndex, ocrDpi, ImageType.RGB)"
]:
    if marker not in engine:
        raise SystemExit("PDF image OCR verification failed: " + marker)
if "isXIncludeAware" in engine or "setXIncludeAware" in engine:
    raise SystemExit("Android XML parser must not call unsupported DocumentBuilderFactory.setXIncludeAware")

if "play-services-mlkit-text-recognition-chinese:16.0.1" not in Path("native-overlay/install_conversion_sources.py").read_text(encoding="utf-8"):
    raise SystemExit("On-demand Chinese OCR dependency is not installed")

# POI R8 suppressions only silence optional desktop-linkage warnings; they are not runtime compatibility proof. Legacy PPT code must avoid AWT-backed geometry calls.
for marker in [
    'proguard-rules.pro',
    '-dontwarn java.awt.**',
    '-dontwarn javax.imageio.**',
    '-dontwarn org.apache.logging.log4j.**',
    '-dontwarn org.osgi.**',
    '-dontwarn aQute.bnd.annotation.**',
    '-dontwarn edu.umd.cs.findbugs.annotations.**',
]:
    if marker not in Path("native-overlay/install_conversion_sources.py").read_text(encoding="utf-8"):
        raise SystemExit("Android POI R8 compatibility rule missing: " + marker)

installer = Path("native-overlay/install_conversion_sources.py").read_text(encoding="utf-8")
for marker in ['"DocumentStructure.kt"', '"ConversionEngine.kt"', '"ConversionHubScreen.kt"']:
    if marker not in installer:
        raise SystemExit("Conversion source installer is missing: " + marker)
for workflow in [".github/workflows/android.yml", ".github/workflows/android-compile-check.yml"]:
    if "install_conversion_sources.py" not in Path(workflow).read_text(encoding="utf-8"):
        raise SystemExit("Android workflow does not install conversion sources: " + workflow)
# Text and CSV adapters must preserve common Unicode encodings and correctly parse
# quoted delimiters, escaped quotes, multiline cells, and malformed quote errors.
for marker in [
    "Charsets.UTF_16LE",
    "Charsets.UTF_16BE",
    "oddZeros > evenZeros * 2",
    "evenZeros > oddZeros * 2",
    "first logical record",
    "inFirstRecordQuotes",
    "quoted && index + 1 < source.length && source[index + 1] == '\\\"'",
    "require(!quoted)",
    "CSV 文件存在未闭合的双引号",
    "CSV 文件中没有可转换的数据"
]:
    if marker not in engine:
        raise SystemExit("TXT/CSV robustness verification failed: " + marker)

print("Conversion verification passed: shared document model, PDF/Office/TXT/CSV/HTML/JSON/XML Markdown exports, source installation, Office conversions and PDF page operations are wired.")
