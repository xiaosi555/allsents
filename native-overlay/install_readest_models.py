#!/usr/bin/env python3
"""Install standalone Readest Kotlin model/parser sources into the extracted Android project."""
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui"
TARGET = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui"
FILES = ("ReadestDocumentModel.kt", "ReadestMarkdownParser.kt", "ReadestTypography.kt", "ReadestTocEntry.kt", "ReadestDocumentLoader.kt", "ReadestDocumentChunkIndex.kt")

if not (ROOT / "source/ShiWanJu-Android/app/build.gradle.kts").is_file():
    raise SystemExit("Extracted Android project is missing; cannot install Readest sources.")
TARGET.mkdir(parents=True, exist_ok=True)
for name in FILES:
    src = SOURCE / name
    if not src.is_file():
        raise SystemExit(f"Required Readest source is missing: {src}")
    content = src.read_text(encoding="utf-8")
    if "package com.shiwanju.app.ui" not in content:
        raise SystemExit(f"Unexpected Kotlin package in {name}")
    if name == "ReadestDocumentModel.kt" and "enum class ReadestBlockType" not in content:
        raise SystemExit("ReadestDocumentModel.kt does not declare ReadestBlockType")
    if name == "ReadestMarkdownParser.kt" and "fun readestParseMarkdown" not in content:
        raise SystemExit("ReadestMarkdownParser.kt does not declare readestParseMarkdown")
    if name == "ReadestTypography.kt" and "data class ReadestTypographyMetrics" not in content:
        raise SystemExit("ReadestTypography.kt does not declare ReadestTypographyMetrics")
    if name == "ReadestTocEntry.kt" and "data class ReadestTocEntry" not in content:
        raise SystemExit("ReadestTocEntry.kt does not declare ReadestTocEntry")
    if name == "ReadestDocumentLoader.kt" and "internal object ReadestDocumentLoader" not in content:
        raise SystemExit("ReadestDocumentLoader.kt does not declare the format-aware loader")
    shutil.copy2(src, TARGET / name)
    print(f"Installed {name} -> {TARGET / name}")
