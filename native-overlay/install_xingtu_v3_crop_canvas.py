#!/usr/bin/env python3
"""Install isolated Xingtu 3.0 crop sources into the generated Android source tree."""
from pathlib import Path

root = Path(".")
base = root / "native-overlay/app/src/main/java/com/shiwanju/app/ui/v3/crop"
target = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/v3/crop"
required = ("XingtuCropParams.kt", "XingtuCropCanvas.kt", "XingtuCropEditorDialog.kt", "XingtuCropFile.kt")
if not (root / "source/ShiWanJu-Android/app/build.gradle.kts").is_file():
    raise SystemExit("Android project source tree is missing.")
target.mkdir(parents=True, exist_ok=True)
for name in required:
    source = base / name
    if not source.is_file():
        raise SystemExit("醒图 3.0 crop source is missing: " + str(source))
    (target / name).write_text(source.read_text(encoding="utf-8"), encoding="utf-8")
print("Installed Xingtu crop model, canvas, editor dialog and bounded file exporter.")
