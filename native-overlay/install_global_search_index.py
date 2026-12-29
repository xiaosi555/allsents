from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"
SOURCE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/GlobalSearchIndex.kt"
TARGET = UI / SOURCE.name
if not SOURCE.is_file():
    raise SystemExit("GlobalSearchIndex.kt is missing")
TARGET.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(SOURCE, TARGET)
print("Persistent SQLite reader search cache installed.")
