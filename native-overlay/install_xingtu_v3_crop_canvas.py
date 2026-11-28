#!/usr/bin/env python3
"""Install the isolated Xingtu 3.0 crop canvas into the generated Android source tree."""
from pathlib import Path
root = Path(".")
source = root / "native-overlay/app/src/main/java/com/shiwanju/app/ui/v3/crop/XingtuCropCanvas.kt"
target = root / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/v3/crop/XingtuCropCanvas.kt"
if not source.is_file():
    raise SystemExit("醒图 3.0 crop canvas source is missing: " + str(source))
if not (root / "source/ShiWanJu-Android/app/build.gradle.kts").is_file():
    raise SystemExit("Android project source tree is missing.")
target.parent.mkdir(parents=True, exist_ok=True)
target.write_text(source.read_text(encoding="utf-8"), encoding="utf-8")
installed = target.read_text(encoding="utf-8")
for token in ("fun XingtuCropCanvas(", "detectDragGestures", "drawPath(shade", "private fun updateRect("):
    if token not in installed:
        raise SystemExit("Crop canvas verification failed: " + token)
print("Installed isolated Xingtu 3.0 crop canvas: image preview, dimmed outside area, thirds grid, corner/edge/move gestures.")
