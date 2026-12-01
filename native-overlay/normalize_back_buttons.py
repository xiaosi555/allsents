from pathlib import Path
import re
import shutil

ROOT = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app")
UI = ROOT / "ui"
OVERLAY = Path("native-overlay/app/src/main/java/com/shiwanju/app/ui/UnifiedBackButton.kt")
TARGET = UI / "UnifiedBackButton.kt"
if not OVERLAY.is_file():
    raise SystemExit("Shared back-button source is missing from the repository overlay.")
TARGET.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(OVERLAY, TARGET)

def matching(text, start, opening, closing):
    depth = 0
    quoted = False
    escaped = False
    line_comment = False
    block_comment = False
    i = start
    while i < len(text):
        ch = text[i]
        nxt = text[i + 1] if i + 1 < len(text) else ""
        if line_comment:
            if ch == "\n": line_comment = False
            i += 1
            continue
        if block_comment:
            if ch == "*" and nxt == "/":
                block_comment = False
                i += 2
                continue
            i += 1
            continue
        if quoted:
            if escaped: escaped = False
            elif ch == "\\": escaped = True
            elif ch == '"': quoted = False
            i += 1
            continue
        if ch == "/" and nxt == "/":
            line_comment = True
            i += 2
            continue
        if ch == "/" and nxt == "*":
            block_comment = True
            i += 2
            continue
        if ch == '"':
            quoted = True
            i += 1
            continue
        if ch == opening: depth += 1
        elif ch == closing:
            depth -= 1
            if depth == 0: return i
        i += 1
    return -1

def callback_expression(args):
    m = re.search(r"\bonClick\s*=", args)
    start = m.end() if m else 0
    while start < len(args) and args[start].isspace(): start += 1
    if start >= len(args): return None
    if args[start] == "{":
        end = matching(args, start, "{", "}")
        return args[start:end + 1].strip() if end >= 0 else None
    end = start
    while end < len(args) and args[end] != ",": end += 1
    return args[start:end].strip()

changed = []
for path in sorted(UI.glob("*.kt")):
    if path == TARGET: continue
    source = path.read_text(encoding="utf-8")
    ranges = []
    cursor = 0
    while True:
        arrow = source.find("ArrowBack", cursor)
        if arrow < 0: break
        line_start = source.rfind("\n", 0, arrow) + 1
        if source[line_start:arrow].lstrip().startswith("import "):
            cursor = arrow + len("ArrowBack")
            continue
        start = source.rfind("IconButton(", 0, arrow)
        if start < 0:
            cursor = arrow + len("ArrowBack")
            continue
        open_paren = source.find("(", start)
        close_paren = matching(source, open_paren, "(", ")")
        if close_paren < 0:
            raise SystemExit(f"Cannot parse back-button arguments in {path}: {source[start:start+160]}")
        body_start = close_paren + 1
        while body_start < len(source) and source[body_start].isspace(): body_start += 1
        if body_start >= len(source) or source[body_start] != "{":
            cursor = arrow + len("ArrowBack")
            continue
        body_end = matching(source, body_start, "{", "}")
        if body_end < 0 or not (body_start <= arrow <= body_end):
            cursor = arrow + len("ArrowBack")
            continue
        args = source[open_paren + 1:close_paren]
        callback = callback_expression(args)
        if not callback:
            raise SystemExit(f"Cannot read back-button callback in {path}: {source[start:body_end+1][:180]}")
        ranges.append((start, body_end + 1, f"UnifiedBackButton(onClick = {callback})"))
        cursor = body_end + 1
    if ranges:
        # Remove duplicate matches and apply from right to left so offsets stay valid.
        unique = sorted(set(ranges), key=lambda item: item[0], reverse=True)
        for start, end, replacement in unique:
            source = source[:start] + replacement + source[end:]
        path.write_text(source, encoding="utf-8")
        changed.append((str(path.relative_to(ROOT)), len(unique)))

if not changed:
    raise SystemExit("No screen back-button controls were found; refusing to claim the buttons were unified.")
print("Unified icon-only back button applied:", changed)
