#!/usr/bin/env python3
"""Prune Xingtu 3.0 to the two supported editor domains: text and images.

This runs only against the generated V3 Kotlin file, after all shared editor,
selection, image, crop and canvas-runtime patches have been applied.
"""
from pathlib import Path
import re

V3 = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/v3/ArticleEditorScreenV3.kt")
if not V3.is_file():
    raise SystemExit("醒图 3.0 text/image pruning: generated editor is missing")
s = V3.read_text(encoding="utf-8")

def matching_brace(source, opening):
    depth = 0
    quote = None
    triple = False
    escaped = False
    line_comment = False
    block_comment = False
    i = opening
    while i < len(source):
        ch = source[i]
        nxt = source[i + 1] if i + 1 < len(source) else ""
        if line_comment:
            if ch == "\n":
                line_comment = False
            i += 1
            continue
        if block_comment:
            if ch == "*" and nxt == "/":
                block_comment = False
                i += 2
            else:
                i += 1
            continue
        if quote:
            if triple:
                if source.startswith('"""', i):
                    quote = None
                    triple = False
                    i += 3
                else:
                    i += 1
                continue
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == quote:
                quote = None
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
        if source.startswith('"""', i):
            quote = '"'
            triple = True
            i += 3
            continue
        if ch in ('"', "'"):
            quote = ch
            i += 1
            continue
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    raise SystemExit("醒图 3.0 text/image pruning: unbalanced Kotlin block")

def remove_braced_marker(source, marker, label, required=True):
    count = source.count(marker)
    if count == 0 and not required:
        return source
    if count != 1:
        raise SystemExit(f"{label}: expected one marker, found {count}")
    start = source.index(marker)
    opening = source.find("{", start)
    if opening < 0:
        raise SystemExit(f"{label}: opening brace not found")
    end = matching_brace(source, opening)
    line_start = source.rfind("\n", 0, start) + 1
    line_end = source.find("\n", end)
    if line_end < 0:
        line_end = len(source)
    return source[:line_start] + source[line_end + (line_end < len(source)):]

def remove_function(source, marker, label, required=False):
    return remove_braced_marker(source, marker, label, required)

def replace_if_else_with_else_body(source, marker, label):
    if source.count(marker) != 1:
        raise SystemExit(f"{label}: expected one if/else block")
    start = source.index(marker)
    opening = source.find("{", start)
    if_end = matching_brace(source, opening)
    cursor = if_end
    while cursor < len(source) and source[cursor].isspace():
        cursor += 1
    if not source.startswith("else", cursor):
        raise SystemExit(f"{label}: matching else branch not found")
    else_open = source.find("{", cursor)
    else_end = matching_brace(source, else_open)
    body = source[else_open + 1:else_end - 1]
    line_start = source.rfind("\n", 0, start) + 1
    return source[:line_start] + body + source[else_end:]

def replace_enum(source, marker, replacement):
    if source.count(marker) != 1:
        raise SystemExit("EditorPanel enum is missing or ambiguous")
    start = source.index(marker)
    opening = source.index("{", start)
    end = matching_brace(source, opening)
    return source[:start] + replacement + source[end:]

# The two primary navigation entries are explicit; no category dispatcher remains.
dock_pattern = re.compile(
    r"if\s*\(!previewMode\s*&&\s*!showToolPopup\)\s*\{\s*"
    r"Row\(\s*Modifier\.fillMaxWidth\(\)\.height\(50\.dp\)"
)
matches = list(dock_pattern.finditer(s))
if len(matches) != 1:
    raise SystemExit(f"primary dock: expected one 3.0 category dock, found {len(matches)}")
dock_start = matches[0].start()
dock_open = s.find("{", dock_start)
dock_end = matching_brace(s, dock_open)
two_item_dock = r'''if (!previewMode && !showToolPopup) {
                Row(
                    Modifier.fillMaxWidth().height(50.dp).background(Color(0xFF181818)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(EditorPanel.TEXT to "文字", EditorPanel.IMAGE to "图片").forEach { item ->
                        TextButton(
                            onClick = {
                                activePanel = item.first
                                showCanvasPopup = false
                                floatingMenu = ""
                                selectedDockMode = "DEFAULT"
                                floatingToolbarRequest = ""
                                showToolPopup = true
                                toolPanelHeightDp = if (item.first == EditorPanel.TEXT) 330f else 240f
                                if (item.first == EditorPanel.TEXT) runJs("setText2SelectionPreview(false);")
                            },
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)
                        ) {
                            Text(item.second, color = if (activePanel == item.first || (item.first == EditorPanel.TEXT && activePanel == EditorPanel.TEXT2)) AppColors.Theme else Color(0xFFAAAAAA), fontSize = 14.sp)
                        }
                    }
                }
            }'''
s = s[:dock_start] + two_item_dock + s[dock_end:]

# Remove the legacy 13-panel dock; the two-item text/image dock above is the only primary navigation.
legacy_dock_comment = "// Persistent primary navigation: keep it in the editor's main Box, not only inside the tool Dialog."
if legacy_dock_comment in s:
    legacy_if = s.find("if (!previewMode) {", s.index(legacy_dock_comment))
    if legacy_if < 0:
        raise SystemExit("legacy primary dock wrapper is missing")
    legacy_end = matching_brace(s, s.index("{", legacy_if))
    line_start = s.rfind("\n", 0, legacy_if) + 1
    line_end = s.find("\n", legacy_end)
    if line_end < 0: line_end = legacy_end
    s = s[:line_start] + s[line_end + (line_end < len(s)):]
if "EditorPanel.values().filterNot" in s:
    raise SystemExit("legacy EditorPanel.values() primary navigation remains")

# Remove contextual toolbar shortcuts that would reopen deleted component/layer categories.
s = re.sub(
    r'TextButton\(contentPadding = PaddingValues\(horizontal = 3\.dp, vertical = 0\.dp\), onClick = \{ activePanel = EditorPanel\.(?:COMPONENT|LAYER) \}\) \{ Text\("更多 ⋯", color = accent, fontSize = 11\.sp\) \}',
    "",
    s,
)

# Replace the secondary sheet header so it contains only text/image context.
header_marker = "Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 9.dp)"
if s.count(header_marker) != 1:
    raise SystemExit("secondary panel header: expected one header row")
header_start = s.index(header_marker)
header_open = s.index("{", header_start)
header_end = matching_brace(s, header_open)
header = r'''Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { if (activePanel == EditorPanel.TEXT2) runJs("setText2SelectionPreview(false);"); showToolPopup = false }) {
                            Icon(Icons.Outlined.Check, contentDescription = "确定", tint = AppColors.Theme)
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            when (activePanel) {
                                EditorPanel.IMAGE_CROP -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    listOf("比例", "尺寸", "旋转", "翻转", "校正", "辅助线").forEach { tab ->
                                        TextButton(onClick = { imageCropMainTab = tab }) { Text(tab, color = if (imageCropMainTab == tab) AppColors.Theme else Color.White, fontSize = 12.sp) }
                                    }
                                }
                                EditorPanel.IMAGE_COLOR -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    listOf("光效", "色彩", "HSL", "曲线", "细节").forEach { tab ->
                                        TextButton(onClick = { imageColorMainTab = tab }) { Text(tab, color = if (imageColorMainTab == tab) AppColors.Theme else Color.White, fontSize = 12.sp) }
                                    }
                                }
                                else -> Text(if (activePanel == EditorPanel.IMAGE) "图片编辑" else if (activePanel == EditorPanel.TEXT2) "文字高级编辑" else "文字编辑", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(onClick = { if (activePanel == EditorPanel.TEXT2) runJs("setText2SelectionPreview(false);"); showToolPopup = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "关闭功能窗口", tint = Color.White)
                        }
                    }'''
s = s[:header_start] + header + s[header_end:]

# Remove every non-text/image branch from all active-panel dispatchers.
when_marker = "when (activePanel) {"
markers = [m.start() for m in re.finditer(re.escape(when_marker), s)]
if not markers:
    raise SystemExit("activePanel dispatcher is missing")
allowed = {"TEXT", "TEXT2", "IMAGE", "IMAGE_COLOR", "IMAGE_CROP"}
for marker_pos in reversed(markers):
    when_open = s.index("{", marker_pos)
    when_end = matching_brace(s, when_open)
    names = ("TITLE", "LAYOUT", "CARD", "COMPONENT", "SVG", "STYLE", "LAYER", "CANVAS", "DOCUMENT", "TEMPLATE", "APPEARANCE")
    for name in names:
        pattern = re.compile(r"EditorPanel\." + name + r"\s*->\s*\{")
        found = list(pattern.finditer(s, when_open, when_end))
        if len(found) > 1:
            raise SystemExit(f"activePanel {name}: ambiguous branches ({len(found)})")
        if found:
            pos = found[0].start()
            op = s.find("{", pos)
            en = matching_brace(s, op)
            line_start = s.rfind("\n", 0, pos) + 1
            line_end = s.find("\n", en)
            if line_end < 0: line_end = en
            s = s[:line_start] + s[line_end + (line_end < len(s)):]
            # Recalculate the current dispatcher end after deleting the branch.
            when_end = matching_brace(s, s.index("{", marker_pos))
# Verify every activePanel dispatcher has only text/image panel branches.
for marker_pos in [m.start() for m in re.finditer(re.escape(when_marker), s)]:
    when_open = s.index("{", marker_pos)
    when_end = matching_brace(s, when_open)
    remaining = re.findall(r"EditorPanel\.([A-Z0-9_]+)\s*->", s[when_open:when_end])
    extra = set(remaining) - allowed
    if extra:
        raise SystemExit("non-text/image panel branches remain: " + ", ".join(sorted(extra)))

# Replace the article list with the editor branch and remove document/template surfaces.
s = replace_if_else_with_else_body(s, "if (showArticleList) {", "article list")
s = remove_braced_marker(s, "if (showMoreTools) {", "document/template/export overflow menu", required=False)
s = s.replace("if (!webReady || showArticleList) return@LaunchedEffect", "if (!webReady) return@LaunchedEffect")
s = re.sub(r"(?m)^\s*showArticleList -> showArticleList = false\n", "", s)
s = remove_braced_marker(s, "fun newArticle() {", "document new article action", required=False)
s = remove_braced_marker(s, "fun openArticle(article: ArticleDocument) {", "document open article action", required=False)
s = remove_braced_marker(s, "LaunchedEffect(initialArticleId) {", "document route switching effect", required=False)
s = remove_braced_marker(s, "val layoutImagePicker = rememberLauncherForActivityResult", "layout-only image picker", required=False)

launch_start = s.find("    val stylePackageExporter = rememberLauncherForActivityResult")
launch_end = s.find("    val imageGroupPicker = rememberLauncherForActivityResult", launch_start)
if launch_start >= 0 and launch_end > launch_start:
    s = s[:launch_start] + s[launch_end:]
elif launch_start >= 0:
    raise SystemExit("template/document launchers: image-group picker boundary missing")
html_start = s.find("    val htmlImporter = rememberLauncherForActivityResult")
html_end = s.find("    fun copyPlainText() {", html_start)
if html_start >= 0 and html_end > html_start:
    s = s[:html_start] + s[html_end:]
elif html_start >= 0:
    raise SystemExit("HTML/Markdown launchers: copy helper boundary missing")

derived_start = s.find("    val categories = vm.data.styles")
derived_end = s.find("    val previewBitmap = remember", derived_start)
if derived_start >= 0 and derived_end > derived_start:
    media_match = re.search(r"(?m)^    val filteredMediaAssets = .*\n", s[derived_start:derived_end])
    media_line = media_match.group(0) if media_match else ""
    s = s[:derived_start] + media_line + s[derived_end:]
elif derived_start >= 0:
    raise SystemExit("document/template derived-state boundary missing")
s = re.sub(r"(?m)^    val currentArticle = vm\.data\.articles\.firstOrNull \{ it\.id == articleId \}\n", "", s)
s = remove_function(s, "private fun sanitizeArticleHtml(", "document HTML sanitizer", required=False)
s = re.sub(r"(?m)^private fun formatArticleTimestamp[^\n]*\n", "", s)

# Remove category-only dialogs and management surfaces. Image crop, image alt,
# network image, text link, find/replace and asset preview remain.
for marker, label in [
    ("if (showDeleteConfirm != null) {", "article delete confirmation"),
    ("if (showRevisionList) {", "revision list"),
    ("if (revisionPreview != null) {", "revision preview"),
    ("if (showHtmlImportPreview) {", "HTML import preview"),
    ("if (templatePreview != null) {", "template preview"),
    ("if (editingTemplate != null) {", "template editor"),
    ("if (editingTemplateContent != null) {", "template content editor"),
    ("if (deletingTemplate != null) {", "template deletion"),
    ("if (fullTemplateConfirm != null) {", "template apply confirmation"),
    ("if (showLayoutBuilder) {", "layout builder"),
    ("if (showBlockProperties) {", "block style properties"),
    ("if (showArticlePackagePreview) {", "article package import"),
    ("if (showCompatibilityReport) {", "document compatibility report"),
    ("if (showArticleInfo) {", "article metadata editor"),
]:
    s = remove_braced_marker(s, marker, label, required=False)

# Remove the canvas insertion launcher: it was the entry point for the deleted
# component/layout/document tool families, not a text/image editing surface.
s = remove_braced_marker(s, "if (showCanvasPopup && !previewMode) {", "canvas category launcher", required=False)

# Remove layer/template/layout-only declarations and helper implementations.
s = remove_function(s, "fun refreshLayerItems() {", "layer refresh helper", required=False)
s = remove_function(s, "private fun captureTemplateThumbnail(", "template thumbnail helper", required=False)
s = remove_function(s, "private fun articleCompatibilityWarnings(", "document compatibility helper", required=False)
s = remove_function(s, "private fun articleHtmlToMarkdown(", "document markdown export helper", required=False)
s = remove_function(s, "private fun markdownToArticleHtml(", "document markdown import helper", required=False)
s = remove_function(s, "private fun markdownInlineToHtml(", "document markdown inline helper", required=False)
s = re.sub(r"(?m)^private fun escapeMarkdownText[^\\n]*\\n", "", s)

# Remove data structures exclusively owned by deleted categories.
s = re.sub(r"(?ms)^private data class EditorLayerItem\(\n.*?^\)\n", "", s)

# Reduce the panel enum itself to the three panels required by text and image editing.
s = replace_enum(s, "private enum class EditorPanel", """private enum class EditorPanel(val label: String) {
    TEXT("文字"), TEXT2("文字高级"), IMAGE("图片"), IMAGE_COLOR("图片调色"), IMAGE_CROP("图片裁剪")
}""")

# Remove the template subpanel set and the layer-only effect.
s = re.sub(r"(?m)^private val templateSubPanels\s*=.*\n", "", s)
s = re.sub(r"(?ms)^\s*LaunchedEffect\(activePanel,\s*webReady(?:,\s*html)?\)\s*\{\s*if \(activePanel == EditorPanel\.LAYER && webReady\) refreshLayerItems\(\)\s*\}\s*", "", s)

# Remove state declarations that belong only to deleted categories.
state_names = [
    "showTemplateSubnav", "showTextSubnav", "showComponentSubnav", "showLayoutSubnav",
    "showComponentSubnav", "showLayoutSubnav", "templateSubPanel",
    "showArticleList", "searchText", "articleFilter", "showDeleteConfirm",
    "showRevisionList", "revisionPreview", "showArticleInfo", "articleInfoSnapshot",
    "fullTemplateConfirm", "showCompatibilityReport", "showHtmlImportPreview",
    "pendingImportedHtml", "showArticlePackagePreview", "pendingArticlePackageRaw",
    "compatibilityWarnings", "pendingExportHtml", "pendingExportMarkdown",
    "pendingExportArticleJson", "pendingExportStyleJson",
    "layerItems", "showBlockProperties", "showLayoutBuilder",
    "layoutBuilderColumns", "layoutBuilderGap", "layoutBuilderRatios",
    "layoutBuilderBackground", "layoutBuilderImageAssetId",
    "blockPadding", "blockMargin", "blockWidth", "blockBackground",
    "blockBorder", "blockBorderWidth", "blockBorderStyle", "blockRadius",
    "blockShadow", "blockAlign", "blockOpacity",
    "templateSearchText", "templateLibraryTab", "favoriteTemplatesOnly",
    "templateTagFilter", "templateKindFilter", "templateSortByName",
    "templatePreview", "editingTemplate", "editingTemplateContent",
    "templateHtmlDraft", "deletingTemplate", "activeCategory",
]
for name in dict.fromkeys(state_names):
    # Remove only a single-line declaration when no live code references the symbol.
    lines = s.splitlines(True)
    occurrences = len(re.findall(r"\b" + re.escape(name) + r"\b", s))
    if occurrences == 1:
        lines = [line for line in lines if not re.search(r"\b" + re.escape(name) + r"\b", line)]
        s = "".join(lines)

# Remove unused category enum if the Stage B script generated it.
s = re.sub(r"(?s)\nprivate enum class EditorCategory\(val label: String\)\s*\{.*?\n\}\s*", "\n", s)

# Remove obsolete references from panel routing and ensure no deleted panel IDs survive.
deleted_ids = ("TITLE", "LAYOUT", "CARD", "COMPONENT", "SVG", "STYLE", "LAYER", "CANVAS", "DOCUMENT", "TEMPLATE", "APPEARANCE")
leftovers = []
for name in deleted_ids:
    if re.search(r"EditorPanel\." + name + r"\b", s):
        leftovers.append(name)
if leftovers:
    details = []
    for name in leftovers:
        for match in re.finditer(r"EditorPanel\." + name + r"\b", s):
            line = s.count("\n", 0, match.start()) + 1
            details.append(f"{name}@{line}: " + s[max(0, match.start()-100):match.end()+100].replace("\n", " "))
    raise SystemExit("deleted panel references remain after pruning: " + "; ".join(details))

# The only category labels and active panel branches must be text/image.
if not re.search(r"EditorPanel\.TEXT\s+to\s+\"文字\"", s) or not re.search(r"EditorPanel\.IMAGE\s+to\s+\"图片\"", s):
    raise SystemExit("two-item text/image navigation verification failed")
if re.search(r"EditorCategory|EditorPanel\.(TITLE|LAYOUT|CARD|COMPONENT|SVG|STYLE|LAYER|CANVAS|DOCUMENT|TEMPLATE|APPEARANCE)\b", s):
    raise SystemExit("deleted category code references remain")
if not all(token in s for token in ("EditorPanel.TEXT ->", "EditorPanel.TEXT2 ->", "EditorPanel.IMAGE ->", "Text2EditorPanel(", "cropSelectedImagePixels(", "applyCustomImageCrop()")):
    raise SystemExit("required text/image editor implementation was removed")

V3.write_text(s, encoding="utf-8")
print("Verified: Xingtu 3.0 source pruned to text and image panels; component/layout/layer/style/template/document panel implementations and their dedicated dialogs/helpers removed.")
