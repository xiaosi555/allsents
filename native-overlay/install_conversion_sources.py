#!/usr/bin/env python3
"""Install conversion hub/engine and shared document model into extracted Android project."""
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui"
TARGET = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"
FILES = (
    "DocumentStructure.kt",
    "ConversionEngine.kt",
    "ConversionHubScreen.kt",
)

if not (ROOT / "source/ShiWanJu-Android/app/build.gradle.kts").is_file():
    raise SystemExit("Extracted Android project is missing; cannot install conversion sources.")

# Use the Google Play services-delivered Chinese OCR model rather than
# bundling model assets into the APK. This keeps the install package small;
# the model is downloaded by ML Kit when OCR is first needed.
gradle = ROOT / "source/ShiWanJu-Android/app/build.gradle.kts"
gradle_text = gradle.read_text(encoding="utf-8")
ocr_dependency = 'implementation("com.google.android.gms:play-services-mlkit-text-recognition-chinese:16.0.1")'
if ocr_dependency not in gradle_text:
    import re
    gradle_text, count = re.subn(
        r'(?m)^dependencies\s*\{',
        lambda match: match.group(0) + "\n    " + ocr_dependency,
        gradle_text,
        count=1
    )
    if count != 1:
        raise SystemExit("Could not locate app dependencies block for ML Kit Chinese OCR")
    gradle.write_text(gradle_text, encoding="utf-8")
    print("Added on-demand Chinese OCR dependency (unbundled model).")

# HSSF is the binary XLS reader; keep the existing OOXML adapters.
legacy_xls_dependency = 'implementation("org.apache.poi:poi:5.5.1")'
if legacy_xls_dependency not in gradle_text:
    import re
    gradle_text, count = re.subn(
        r'(?m)^dependencies\s*\{',
        lambda match: match.group(0) + "\n    " + legacy_xls_dependency,
        gradle_text, count=1
    )
    if count != 1:
        raise SystemExit("Could not locate dependencies block for binary XLS reader")
    gradle.write_text(gradle_text, encoding="utf-8")

# POI's desktop-oriented optional references (AWT/ImageIO, Log4j annotations and OSGi)
# are not available on Android. These classes are not used by the conversion adapters;
# suppress only their optional linkage warnings instead of bundling large desktop APIs.
proguard = ROOT / "source/ShiWanJu-Android/app/proguard-rules.pro"
proguard_text = proguard.read_text(encoding="utf-8") if proguard.exists() else ""
poi_rules = """
# Apache POI desktop-only optional APIs are not present on Android.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.osgi.**
-dontwarn aQute.bnd.annotation.**
-dontwarn edu.umd.cs.findbugs.annotations.**
"""
if "-dontwarn java.awt.**" not in proguard_text:
    proguard.parent.mkdir(parents=True, exist_ok=True)
    proguard.write_text(proguard_text.rstrip() + "\n" + poi_rules.lstrip(), encoding="utf-8")
    installed_rules = proguard.read_text(encoding="utf-8")
    if "\\n-dontwarn" in installed_rules or "-dontwarn java.awt.**" not in installed_rules:
        raise SystemExit("POI R8 rules were not written as valid newline-separated directives")
    print("Added Android-only optional POI linkage suppressions to proguard-rules.pro.")

gradle_text = gradle.read_text(encoding="utf-8")
if "proguard-rules.pro" not in gradle_text:
    import re
    gradle_text, count = re.subn(
        r'proguardFiles\(([^)]*)\)',
        lambda match: 'proguardFiles(' + match.group(1).rstrip() + ', "proguard-rules.pro")',
        gradle_text,
        count=1
    )
    if count != 1:
        raise SystemExit("Could not attach proguard-rules.pro to Android build type")
    gradle.write_text(gradle_text, encoding="utf-8")

TARGET.mkdir(parents=True, exist_ok=True)
for name in FILES:
    src = SOURCE / name
    if not src.is_file():
        raise SystemExit(f"Required conversion source is missing: {src}")
    content = src.read_text(encoding="utf-8")
    if "package com.shiwanju.app.ui" not in content:
        raise SystemExit(f"Unexpected Kotlin package in {name}")
    if name == "DocumentStructure.kt" and "data class StructuredDocument" not in content:
        raise SystemExit("DocumentStructure.kt does not declare StructuredDocument")
    if name == "ConversionEngine.kt" and "fun managePdf(" not in content:
        raise SystemExit("ConversionEngine.kt is missing PDF page management")
    if name == "ConversionHubScreen.kt" and (
        'ConversionTool("pdf_md"' not in content or 'ConversionTool("csv_md"' not in content
    ):
        raise SystemExit("ConversionHubScreen.kt is missing structured Markdown tools")
    shutil.copy2(src, TARGET / name)
    print(f"Installed {name} -> {TARGET / name}")

legacy_office_dependency = 'implementation("org.apache.poi:poi-scratchpad:5.5.1")'
if legacy_office_dependency not in gradle_text:
    import re
    gradle_text, count = re.subn(
        r'(?m)^dependencies\s*\{',
        lambda match: match.group(0) + '\n    ' + legacy_office_dependency,
        gradle_text, count=1
    )
    if count != 1:
        raise SystemExit("Could not locate dependencies block for binary DOC/PPT reader")
    gradle.write_text(gradle_text, encoding="utf-8")
