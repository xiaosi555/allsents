from pathlib import Path
import re

root = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui")
hub = (root / "ConversionHubScreen.kt").read_text(encoding="utf-8")
engine = (root / "ConversionEngine.kt").read_text(encoding="utf-8")
ids = re.findall(r'ConversionTool\("([^"]+)"', hub)
dispatch = set(re.findall(r'"([a-z_]+)"\s*->', engine))
missing = [task for task in ids if task not in dispatch]
if missing:
    raise SystemExit("Conversion tasks missing engine dispatch: " + ", ".join(missing))
for marker in ['Text("开始转换"', "ConversionEngine.convert(context, uri, taskId)", "ActivityResultContracts.CreateDocument", "systemBarsPadding()"]:
    if marker not in hub:
        raise SystemExit("Conversion UI verification failed: " + marker)
if hub.count(".systemBarsPadding()") < 2:
    raise SystemExit("Both conversion hub and task page must respect system bars")
engine = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/ConversionEngine.kt").read_text(encoding="utf-8")
for marker in ["pdfLayouts(", "makeLayoutDocx(", "wordTable(", "docxBlocks(", "rowsToPdf(", "blocksToPdf(", "pptToPdf(", "xlsxSheets(", "imageBytes = it"]:
    if marker not in engine:
        raise SystemExit("Structured conversion verification failed: " + marker)
if '"word_pdf" -> docxToPdf(input)' not in engine or '"excel_pdf" -> rowsToPdf(xlsxSheets(input))' not in engine:
    raise SystemExit("Office-to-PDF conversion is not using structured rendering")
if 'com.tom-roush:pdfbox-android:2.0.27.0' not in Path("source/ShiWanJu-Android/app/build.gradle.kts").read_text(encoding="utf-8"):
    raise SystemExit("PDFBox Android dependency was not installed")
proguard = Path("source/ShiWanJu-Android/app/proguard-rules.pro")
if not proguard.is_file() or "-dontwarn com.gemalto.jp2.**" not in proguard.read_text(encoding="utf-8"):
    raise SystemExit("Optional PDFBox JPEG2000 R8 rule was not installed")
print("Conversion verification passed: all tools dispatch; PDF layout, multi-sheet XLSX, DOCX tables/images, and Office PDF rendering are wired.")
