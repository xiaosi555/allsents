from pathlib import Path
import re

gradle = Path("source/ShiWanJu-Android/app/build.gradle.kts")
if not gradle.is_file():
    raise SystemExit(f"Android app Gradle file not found: {gradle}")

source = gradle.read_text(encoding="utf-8")
pattern = re.compile(r'(?m)^(\\s*applicationId\\s*=\\s*)["\\'][^"\\']+["\\']')
updated, count = pattern.subn(r'\\1"com.allsents.app"', source)
if count != 1:
    raise SystemExit(f"Expected exactly one applicationId declaration, found {count}; refusing unsafe package change.")

gradle.write_text(updated, encoding="utf-8")
if 'applicationId = "com.allsents.app"' not in updated:
    raise SystemExit("Failed to verify applicationId update.")
print("Android applicationId set to com.allsents.app")
