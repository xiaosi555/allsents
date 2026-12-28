#!/usr/bin/env python3
from pathlib import Path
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

dependency = 'implementation("com.google.android.gms:play-services-mlkit-text-recognition-chinese:16.0.2")'
gradle = GRADLE.read_text(encoding="utf-8")
if dependency not in gradle:
    anchor = "dependencies {"
    position = gradle.find(anchor)
    if position < 0:
        raise SystemExit("Could not locate app dependencies block for Chinese ML Kit OCR.")
    insert_at = position + len(anchor)
    gradle = gradle[:insert_at] + "\n    " + dependency + gradle[insert_at:]
    GRADLE.write_text(gradle, encoding="utf-8")

manifest = MANIFEST.read_text(encoding="utf-8")
meta = '<meta-data android:name="com.google.mlkit.vision.DEPENDENCIES" android:value="ocr_chinese" />'
if "com.google.mlkit.vision.DEPENDENCIES" not in manifest:
    app_start = manifest.find("<application")
    app_end = manifest.find(">", app_start)
    if app_start < 0 or app_end < 0:
        raise SystemExit("Could not locate application tag for ML Kit OCR model declaration.")
    manifest = manifest[:app_end + 1] + "\n        " + meta + manifest[app_end + 1:]
    MANIFEST.write_text(manifest, encoding="utf-8")
print("Installed Chinese on-device OCR with Google Play services model delivery (no bundled OCR model).")
