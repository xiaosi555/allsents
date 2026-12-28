#!/usr/bin/env python3
from pathlib import Path
import re
import shutil

ROOT = Path(__file__).resolve().parents[1]
PROJECT = ROOT / "source/ShiWanJu-Android/app"
SOURCE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/GlobalSearchOcr.kt"
TARGET = PROJECT / "src/main/java/com/shiwanju/app/ui/GlobalSearchOcr.kt"
GRADLE = PROJECT / "build.gradle.kts"
MANIFEST = PROJECT / "src/main/AndroidManifest.xml"

if not GRADLE.is_file() or not MANIFEST.is_file():
    raise SystemExit("Android app Gradle or manifest file is missing.")
if not SOURCE.is_file():
    raise SystemExit("GlobalSearchOcr.kt is missing.")

TARGET.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(SOURCE, TARGET)

gradle = GRADLE.read_text(encoding="utf-8")
dependency = 'implementation("com.google.android.gms:play-services-mlkit-text-recognition-chinese:16.0.2")'
if dependency not in gradle:
    gradle, count = re.subn(
        r'(?m)^dependencies\\s*\\{',
        lambda match: match.group(0) + "\\n    " + dependency,
        gradle,
        count=1
    )
    if count != 1:
        raise SystemExit("Could not locate app dependencies block for Chinese ML Kit OCR.")
    GRADLE.write_text(gradle, encoding="utf-8")

manifest = MANIFEST.read_text(encoding="utf-8")
meta = '<meta-data android:name="com.google.mlkit.vision.DEPENDENCIES" android:value="ocr_chinese" />'
if "com.google.mlkit.vision.DEPENDENCIES" not in manifest:
    manifest, count = re.subn(r'(<application\\b[\\s\\S]*?>)', lambda match: match.group(1) + "\\n        " + meta, manifest, count=1)
    if count != 1:
        raise SystemExit("Could not locate application tag for ML Kit OCR model declaration.")
else:
    manifest = re.sub(
        r'<meta-data\\b(?=[^>]*android:name="com\\.google\\.mlkit\\.vision\\.DEPENDENCIES")[^>]*/>',
        meta,
        manifest
    )
MANIFEST.write_text(manifest, encoding="utf-8")
print("Installed Chinese on-device OCR with Google Play services model delivery (no bundled OCR model).")
