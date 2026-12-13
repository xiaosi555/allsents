from pathlib import Path
from urllib.request import urlopen

ROOT = Path("source/ShiWanJu-Android/app")
GRADLE = ROOT / "build.gradle.kts"
DRAWABLE = ROOT / "src/main/res/drawable-nodpi"
BASE = "https://raw.githubusercontent.com/shalenMathew/Quotes-app/3408dd47d29dba1e885bdcc1d8f4726aa70f77bb/app/src/main/res/drawable/"

assets = {
    "quote_share_paper_bg.jpg": ("theme_paper_bg.jpg", b"\xff\xd8\xff"),
    "quote_share_barcode.png": ("barcode.png", b"\x89PNG\r\n\x1a\n"),
}
DRAWABLE.mkdir(parents=True, exist_ok=True)
for output, (source, signature) in assets.items():
    data = urlopen(BASE + source, timeout=30).read()
    if not data.startswith(signature):
        raise SystemExit(f"Invalid Quotes-app resource: {source}")
    (DRAWABLE / output).write_bytes(data)
    print(f"Installed original Quotes-app resource {output}: {len(data)} bytes")

gradle = GRADLE.read_text(encoding="utf-8")
dependencies = [
    'implementation("dev.chrisbanes.haze:haze-jetpack-compose:0.4.1")',
    'implementation("com.mikepenz.hypnoticcanvas:hypnoticcanvas:0.4.1")',
]
for dependency in dependencies:
    if dependency not in gradle:
        anchor = "dependencies {"
        if anchor not in gradle:
            raise SystemExit("App Gradle dependencies block is missing")
        gradle = gradle.replace(anchor, anchor + "\n    " + dependency, 1)
GRADLE.write_text(gradle, encoding="utf-8")
print("Quotes-app Liquid Glass dependencies installed.")
