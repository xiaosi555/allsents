#!/usr/bin/env python3
"""Make Android's installed text-to-speech providers visible to the Readest module."""
from pathlib import Path
import re

manifest = Path("source/ShiWanJu-Android/app/src/main/AndroidManifest.xml")
if not manifest.is_file():
    raise SystemExit(f"Android manifest missing: {manifest}")

source = manifest.read_text(encoding="utf-8")
action = "android.intent.action.TTS_SERVICE"
query = (
    "    <queries>\n"
    "        <intent>\n"
    f'            <action android:name="{action}" />\n'
    "        </intent>\n"
    "    </queries>\n"
)
if action not in source:
    match = re.search(r"<manifest\\b[^>]*>", source)
    if not match:
        raise SystemExit("Cannot locate manifest root element.")
    if re.search(r"<queries\\b", source):
        raise SystemExit("Manifest already has a queries block but does not declare the TTS service intent.")
    source = source[:match.end()] + "\n" + query + source[match.end():]
    manifest.write_text(source, encoding="utf-8")

verified = manifest.read_text(encoding="utf-8")
if "<queries>" not in verified or action not in verified:
    raise SystemExit("TTS package-visibility query verification failed.")
print("Android package visibility for installed TTS providers verified.")
