from pathlib import Path
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.request import urlopen

ROOT = Path("source/ShiWanJu-Android/app")
GRADLE = ROOT / "build.gradle.kts"
DRAWABLE = ROOT / "src/main/res/drawable-nodpi"
BASE = "https://raw.githubusercontent.com/shalenMathew/Quotes-app/3408dd47d29dba1e885bdcc1d8f4726aa70f77bb/app/src/main/res/drawable/"

assets = {
    "quote_share_paper_bg.jpg": ("theme_paper_bg.jpg", b"\xff\xd8\xff"),
    "quote_share_barcode.png": ("barcode.png", b"\x89PNG\r\n\x1a\n"),
    "quote_share_good_memories.jpg": ("sample_good_memories_2.jpg", b"\xff\xd8\xff"),
    "quote_share_artisan_default.jpg": ("sample_yt_2.jpeg", b"\xff\xd8\xff"),
    "quote_share_twitter_default.png": ("quotes_logo.png", b"\x89PNG\r\n\x1a\n"),
}
DRAWABLE.mkdir(parents=True, exist_ok=True)
# Copy tintable logo2 and the ShiWanJu launcher artwork into Android resources.
VECTOR_SOURCE = Path("native-overlay/app/src/main/res/drawable")
VECTOR_TARGET = ROOT / "src/main/res/drawable"
VECTOR_TARGET.mkdir(parents=True, exist_ok=True)
logo_vector = VECTOR_SOURCE / "quote_share_logo2.xml"
if not logo_vector.is_file():
    raise SystemExit(f"Missing share branding vector: {logo_vector}")
(VECTOR_TARGET / "quote_share_logo2.xml").write_bytes(logo_vector.read_bytes())
print("Installed tintable logo2 vector")

# Use the exact generated default launcher icon (green background + original logo)
# for the Twitter Card avatar instead of a hand-drawn approximation.
launcher_icon = ROOT / "src/main/res/mipmap-xxxhdpi/ic_launcher.png"
if not launcher_icon.is_file():
    raise SystemExit(f"Missing generated default launcher icon: {launcher_icon}")
icon_target = ROOT / "src/main/res/drawable-nodpi/quote_share_app_icon.png"
icon_target.write_bytes(launcher_icon.read_bytes())
print(f"Installed exact default launcher avatar: {icon_target} ({icon_target.stat().st_size} bytes)")
def download_asset(source, attempts=5):
    last_error = None
    for attempt in range(attempts):
        try:
            with urlopen(BASE + source, timeout=30) as response:
                data = response.read()
            return data
        except (HTTPError, URLError, TimeoutError, OSError) as error:
            last_error = error
            # GitHub raw occasionally returns transient 5xx/connection errors.
            # Retry only the download; do not hide invalid or missing assets.
            if isinstance(error, HTTPError) and error.code not in (408, 429, 500, 502, 503, 504):
                raise
            if attempt + 1 < attempts:
                delay = min(2 ** attempt, 16)
                print(f"Temporary download error for {source}: {error}; retrying in {delay}s ({attempt + 2}/{attempts})")
                sleep(delay)
    raise RuntimeError(f"Could not download Quotes-app resource {source} after {attempts} attempts: {last_error}") from last_error


for output, (source, signature) in assets.items():
    data = download_asset(source)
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

# The upstream Liquid Glass stack is built against Compose 1.8.x, which requires
# compileSdk 35 and AGP 8.6+. Keep targetSdk unchanged; only raise compileSdk.
import re
app_gradle = GRADLE.read_text(encoding="utf-8")
app_gradle, compile_count = re.subn(r"(?m)(compileSdk\s*=\s*)34\b", r"\g<1>35", app_gradle, count=1)
if compile_count != 1 and not re.search(r"(?m)compileSdk\s*=\s*35\b", app_gradle):
    raise SystemExit("Could not upgrade app compileSdk to 35")
GRADLE.write_text(app_gradle, encoding="utf-8")

project = ROOT.parent
plugin_files = list(project.rglob("*.gradle")) + list(project.rglob("*.gradle.kts")) + list(project.rglob("*.toml"))
plugin_updated = False
for path in plugin_files:
    content = path.read_text(encoding="utf-8")
    if "8.5.2" in content:
        path.write_text(content.replace("8.5.2", "8.6.1"), encoding="utf-8")
        plugin_updated = True
if not plugin_updated:
    if not any("8.6.1" in path.read_text(encoding="utf-8") for path in plugin_files):
        raise SystemExit("Could not locate Android Gradle Plugin version 8.5.2/8.6.1")
print("Quotes-app Liquid Glass dependencies installed; compileSdk 35 / AGP 8.6.1 configured.")
