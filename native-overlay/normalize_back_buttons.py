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
            i += 1; continue
        if block_comment:
            if ch == "*" and nxt == "/": block_comment = False; i += 2; continue
            i += 1; continue
        if quoted:
            if escaped: escaped = False
            elif ch == "\\": escaped = True
            elif ch == '"': quoted = False
            i += 1; continue
        if ch == "/" and nxt == "/": line_comment = True; i += 2; continue
        if ch == "/" and nxt == "*": block_comment = True; i += 2; continue
        if ch == '"': quoted = True; i += 1; continue
        if ch == opening: depth += 1
        elif ch == closing:
            depth -= 1
            if depth == 0: return i
        i += 1
    return -1

def callback_expression(args):
    m = re.search(r"\bonClick\s*=", args)
    if not m: return None
    start = m.end()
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
    cursor = 0
    pieces = []
    replacements = 0
    while True:
        start = source.find("IconButton(", cursor)
        if start < 0:
            pieces.append(source[cursor:])
            break
        pieces.append(source[cursor:start])
        open_paren = source.find("(", start)
        close_paren = matching(source, open_paren, "(", ")")
        if close_paren < 0:
            raise SystemExit(f"Unbalanced IconButton arguments in {path}")
        body_start = close_paren + 1
        while body_start < len(source) and source[body_start].isspace(): body_start += 1
        if body_start >= len(source) or source[body_start] != "{":
            pieces.append(source[start:close_paren + 1])
            cursor = close_paren + 1
            continue
        body_end = matching(source, body_start, "{", "}")
        if body_end < 0:
            raise SystemExit(f"Unbalanced IconButton body in {path}")
        whole = source[start:body_end + 1]
        if "ArrowBack" not in whole:
            pieces.append(whole)
            cursor = body_end + 1
            continue
        args = source[open_paren + 1:close_paren]
        callback = callback_expression(args)
        if not callback:
            raise SystemExit(f"Cannot safely read back-button callback in {path}: {whole[:180]}")
        pieces.append(f"UnifiedBackButton(onClick = {callback})")
        replacements += 1
        cursor = body_end + 1
    updated = "".join(pieces)
    if replacements:
        path.write_text(updated, encoding="utf-8")
        changed.append((str(path.relative_to(ROOT)), replacements))

if not changed:
    raise SystemExit("No ArrowBack IconButton found; refusing to claim the back controls were unified.")
# At least one real screen source must now call the shared icon-only component.
if not any("UnifiedBackButton(onClick" in (UI / rel).read_text(encoding="utf-8") for rel, _ in changed):
    raise SystemExit("Shared back-button call-site verification failed.")
print("Unified icon-only back button applied:", changed)
