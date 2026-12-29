#!/usr/bin/env python3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"

def patch(name, replacements):
    path = UI / name
    source = path.read_text(encoding="utf-8")
    for old, new in replacements:
        # The native overlay may already contain this exact change before the
        # installer runs. Treat that state as success so the build remains
        # idempotent across overlay copies and workflow retries.
        if new in source:
            continue
        count = source.count(old)
        if count != 1:
            raise SystemExit(f"{name}: expected one anchor or an already-applied patch, found {count}: {old[:100]!r}")
        source = source.replace(old, new, 1)
    path.write_text(source, encoding="utf-8")

patch("ReadestLibraryPage.kt", [
    (
        "    var selectedBook by remember { mutableStateOf<ReadestBook?>(null) }",
        "    var selectedBook by remember { mutableStateOf<ReadestBook?>(null) }\n    var requestedPosition by remember { mutableStateOf<Int?>(null) }\n    var requestedPage by remember { mutableStateOf<Int?>(null) }"
    ),
    (
        "            selectedBook = books.firstOrNull { it.uri == requestedUri }\n            prefs.edit().remove(\"open_book_uri\").apply()",
        "            selectedBook = books.firstOrNull { it.uri == requestedUri }\n            requestedPosition = if (selectedBook != null) prefs.getInt(\"open_book_position\", -1).takeIf { it >= 0 } else null\n            requestedPage = if (selectedBook != null) prefs.getInt(\"open_book_page\", -1).takeIf { it >= 0 } else null\n            prefs.edit().remove(\"open_book_uri\").remove(\"open_book_position\").remove(\"open_book_page\").apply()"
    )
])

# Normalize declarations before applying any follow-up state patches. Older
# source archives may already contain these declarations in a second block.
library_path = UI / "ReadestLibraryPage.kt"
library_lines = library_path.read_text(encoding="utf-8").splitlines()
seen = set()
deduplicated = []
for line in library_lines:
    stripped = line.strip()
    if stripped.startswith("var requestedPosition by remember") or stripped.startswith("var requestedPage by remember") or stripped.startswith("var requestedLine by remember"):
        if stripped in seen:
            continue
        seen.add(stripped)
    deduplicated.append(line)
library_path.write_text("\n".join(deduplicated) + "\n", encoding="utf-8")

patch("ReadestReaderScreen.kt", [
    (
        "    originalHtml: String? = null,\n    originalFormat: String? = null,\n    onBack: () -> Unit",
        "    originalHtml: String? = null,\n    originalFormat: String? = null,\n    initialPosition: Int? = null,\n    initialLine: Int? = null,\n    onBack: () -> Unit"
    ),
    (
        "    LaunchedEffect(bookUri, scroll.maxValue) {\n        val savedFraction = ReadestLocalStore.progressFraction(context, bookUri)\n        val legacyPosition = ReadestLocalStore.progress(context, bookUri)\n        if (!restored && (scroll.maxValue > 0 || (savedFraction == null && legacyPosition == 0) || savedFraction == 0f)) {\n            val fraction = savedFraction ?: if (scroll.maxValue > 0) {\n                (legacyPosition.toFloat() / scroll.maxValue).coerceIn(0f, 1f)\n            } else 0f\n            scroll.scrollTo((fraction * scroll.maxValue).roundToInt().coerceIn(0, scroll.maxValue))",
        "    LaunchedEffect(bookUri, scroll.maxValue, documentParsingComplete, initialPosition) {\n        val savedFraction = ReadestLocalStore.progressFraction(context, bookUri)\n        val legacyPosition = ReadestLocalStore.progress(context, bookUri)\n        if (!restored && (initialPosition != null && documentParsingComplete || scroll.maxValue > 0 || (savedFraction == null && legacyPosition == 0) || savedFraction == 0f)) {\n            if (initialPosition != null && (!documentParsingComplete || (initialPosition > 0 && scroll.maxValue == 0))) return@LaunchedEffect\n            val fraction = if (initialPosition != null) 0f else savedFraction ?: if (scroll.maxValue > 0) {\n                (legacyPosition.toFloat() / scroll.maxValue).coerceIn(0f, 1f)\n            } else 0f\n            if (initialPosition != null) scroll.scrollTo(initialPosition.coerceIn(0, scroll.maxValue))\n            else scroll.scrollTo((fraction * scroll.maxValue).roundToInt().coerceIn(0, scroll.maxValue))"
    )
])
def ensure_call(marker, old, new, alternatives=()):
    path = UI / "ReadestLibraryPage.kt"
    source = path.read_text(encoding="utf-8")
    if marker in source:
        return
    for candidate in (old, *alternatives):
        if source.count(candidate) == 1:
            path.write_text(source.replace(candidate, new, 1), encoding="utf-8")
            return
    raise SystemExit(f"ReadestLibraryPage.kt: expected one call-site anchor or {marker!r}")

ensure_call(
    "initialPosition = requestedPosition",
    "                originalFormat = originalFormat,\n                onBack = { selectedBook = null }",
    "                originalFormat = originalFormat,\n                initialPosition = requestedPosition,\n                onBack = { selectedBook = null }"
)
patch("ReadestLibraryPage.kt", [
    (
        "    var requestedPage by remember { mutableStateOf<Int?>(null) }",
        "    var requestedPage by remember { mutableStateOf<Int?>(null) }\n    var requestedLine by remember { mutableStateOf<Int?>(null) }"
    ),
    (
        "            requestedPage = if (selectedBook != null) prefs.getInt(\"open_book_page\", -1).takeIf { it >= 0 } else null\n            prefs.edit().remove(\"open_book_uri\").remove(\"open_book_position\").remove(\"open_book_page\").apply()",
        "            requestedPage = if (selectedBook != null) prefs.getInt(\"open_book_page\", -1).takeIf { it >= 0 } else null\n            requestedLine = if (selectedBook != null) prefs.getInt(\"open_book_line\", -1).takeIf { it >= 0 } else null\n            prefs.edit().remove(\"open_book_uri\").remove(\"open_book_position\").remove(\"open_book_page\").remove(\"open_book_line\").apply()"
    )
])

ensure_call(
    "initialLine = requestedLine",
    "                initialPosition = requestedPosition,\n                onBack = { selectedBook = null }",
    "                initialPosition = requestedPosition,\n                initialLine = requestedLine,\n                onBack = { selectedBook = null; requestedPosition = null; requestedPage = null; requestedLine = null }",
    alternatives=("                initialPosition = requestedPosition,\n                onBack = { selectedBook = null; requestedPosition = null; requestedPage = null }",)
)

# A normal manual library selection must not inherit a previous search target.
def ensure_manual_open_reset():
    path = UI / "ReadestLibraryPage.kt"
    source = path.read_text(encoding="utf-8")
    marker = "onOpen = { book ->\n                requestedPosition = null"
    if marker in source:
        return
    old = "onOpen = { book ->\n                selectedBook = book"
    new = "onOpen = { book ->\n                requestedPosition = null\n                requestedPage = null\n                requestedLine = null\n                selectedBook = book"
    if source.count(old) != 1:
        raise SystemExit("ReadestLibraryPage.kt: manual book-open anchor missing")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")

ensure_manual_open_reset()

ensure_call(
    "initialPage = requestedPage",
    "            ReadestFixedLayoutScreen(title = currentBook.title, uri = currentBook.uri, format = currentBook.format, onBack = { selectedBook = null })",
    "            ReadestFixedLayoutScreen(title = currentBook.title, uri = currentBook.uri, format = currentBook.format, initialPage = requestedPage, onBack = { selectedBook = null; requestedPosition = null; requestedPage = null; requestedLine = null })"
)

patch("ReadestFixedLayoutScreen.kt", [
    (
        "    format: String,\n    onBack: () -> Unit",
        "    format: String,\n    initialPage: Int? = null,\n    onBack: () -> Unit"
    ),
    (
        "    var page by remember(uri) { mutableIntStateOf(0) }",
        "    var page by remember(uri) { mutableIntStateOf(initialPage?.coerceAtLeast(0) ?: 0) }"
    )
])

# Source archives from different revisions may already carry one or more of
# these state declarations. Keep exactly one declaration per reader target.
library_path = UI / "ReadestLibraryPage.kt"
library_lines = library_path.read_text(encoding="utf-8").splitlines()
seen = set()
deduplicated = []
for line in library_lines:
    stripped = line.strip()
    if stripped.startswith("var requestedPosition by remember") or stripped.startswith("var requestedPage by remember") or stripped.startswith("var requestedLine by remember"):
        if stripped in seen:
            continue
        seen.add(stripped)
    deduplicated.append(line)
library_path.write_text("\n".join(deduplicated) + "\n", encoding="utf-8")

print("Reader bookmark/annotation position routing installed.")
