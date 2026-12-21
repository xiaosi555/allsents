#!/usr/bin/env python3
"""Repair malformed canvas event wiring, object dock routing and local image import."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EDITOR = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/ArticleEditorScreen.kt"
ERROR = ROOT / "editor_selection_v6_patch_error.txt"
if not EDITOR.is_file():
    raise SystemExit(f"Article editor source missing: {EDITOR}")
s = EDITOR.read_text(encoding="utf-8")

def replace_once(old: str, new: str, label: str):
    global s
    count = s.count(old)
    if count != 1:
        ERROR.write_text(f"{label}: expected one anchor, found {count}\n", encoding="utf-8")
        raise SystemExit(f"Selection v6 patch anchor mismatch [{label}]: {count}")
    s = s.replace(old, new, 1)
    print("Selection v6 applied:", label)

# V5's click-listener splice retained the previous listener's closing token.
# That extra }); makes the entire inline editor JavaScript fail to parse, so no
# selection handlers, editor commands, or import-image insertion helpers execute.
replace_once(
    "                       });                             function clearDragTarget(){",
    "                       function clearDragTarget(){",
    "remove stray click-listener terminator left by v5 splice"
)

# Keep explicit activeTextBlock selection in reportSelection. It is essential because
# the first tap intentionally clears the browser Range to prevent opening the keyboard.
report_start = s.find("function reportSelection(){")
if report_start < 0:
    raise SystemExit("Selection v6 cannot find reportSelection")
report_end = s.find("\n                             }", report_start)
report = s[report_start:report_end if report_end >= 0 else report_start + 4000]
if "else if(activeTextBlock&&root.contains(activeTextBlock))" not in report:
    replace_once(
        "else if(blocks.length>1){kind='MULTI_BLOCK';target=blocks[blocks.length-1];}",
        "else if(activeTextBlock&&root.contains(activeTextBlock)){kind=activeTextBlock.dataset.editorLocked==='1'?'COMPONENT':'TEXT_BLOCK';target=activeTextBlock;}\n                               else if(blocks.length>1){kind='MULTI_BLOCK';target=blocks[blocks.length-1];}",
        "report active text block without relying on browser Range"
    )

# Update native callbacks immediately as a second path to the same dock state.
replace_once(
    "{ value -> selectedBlockHtml = value },",
    """{ value ->
                                selectedBlockHtml = value
                                if (value.isNotBlank() && selectedImageHtml.isBlank() && !selectedTextActive) {
                                    selectedDockMode = "COMPONENT"; showToolPopup = false; showCanvasPopup = false
                                } else if (value.isBlank() && selectedImageHtml.isBlank() && !selectedTextActive) {
                                    selectedDockMode = "DEFAULT"; showToolPopup = false; showCanvasPopup = false
                                }
                            },""",
    "component callback routes the dock immediately"
)
replace_once(
    "                                floatingToolbarRequest = \"\"\n                                if (value.isNotBlank()) {",
    """                                floatingToolbarRequest = ""
                                if (value.isNotBlank()) {
                                    selectedDockMode = "IMAGE"; showToolPopup = false; showCanvasPopup = false""",
    "image callback routes the dock immediately"
)
replace_once(
    "{ value -> selectedTextActive = value; floatingToolbarRequest = \"\"; if (value) floatingMenu = \"\" },",
    """{ value ->
                                selectedTextActive = value; floatingToolbarRequest = ""
                                if (value) {
                                    selectedDockMode = "TEXT"; floatingMenu = ""; showToolPopup = false; showCanvasPopup = false
                                } else if (selectedImageHtml.isBlank() && selectedBlockHtml.isBlank()) {
                                    selectedDockMode = "DEFAULT"; showToolPopup = false; showCanvasPopup = false
                                }
                            },""",
    "text callback routes the dock immediately"
)

# Importing a local image should be one WebView transaction and immediately select
# the inserted image. The previous generic insert() depended on a still-valid
# browser selection after returning from the Android document picker.
replace_once(
    "function insertHtml(v){restoreSelection();const s=window.getSelection();",
    """function insertImportedImage(src,alt){
                               const p=document.createElement('p'),img=document.createElement('img');
                               img.src=src;img.alt=alt||'';img.style.cssText='max-width:100%;height:auto;display:block;margin:14px auto';
                               p.appendChild(img);
                               const anchor=activeImage&&activeImage.parentElement?activeImage.parentElement:(activeTextBlock&&activeTextBlock.parentElement?activeTextBlock.parentElement:null);
                               let inserted=false;
                               if(savedRange&&root.contains(savedRange.commonAncestorContainer)){
                                 try{const r=savedRange.cloneRange();r.deleteContents();r.insertNode(p);inserted=true;}
                                 catch(e){}
                               }
                               if(!inserted){if(anchor&&anchor.parentElement)anchor.insertAdjacentElement('afterend',p);else root.appendChild(p);}
                               clearSelectedImage();clearSelectedText();clearSelectedBlocks();
                               activeImage=img;ensureEditorId(img);img.classList.add('selected-image');
                               root.contentEditable='false';savedRange=null;
                               const sel=window.getSelection();if(sel)sel.removeAllRanges();
                               NativeEditor.imageSelected(img.outerHTML);NativeEditor.textSelected('0');NativeEditor.blockSelected('');
                               commitHistory();NativeEditor.changed(root.innerHTML);reportSelection();
                             }
                             function insertHtml(v){restoreSelection();const s=window.getSelection();""",
    "insert image as a selected object and update native dock"
)

# Image selection is owned by the shared MediaStore-backed in-app picker.
# Do not reinstall a system document picker here: that would split the UX again.
if "fun SharedPhotoPickerScreen(" not in (ROOT / "native-overlay/app/src/main/java/com/shiwanju/app/ui/SharedPhotoPicker.kt").read_text(encoding="utf-8"):
    raise SystemExit("Selection v6 requires the shared photo picker source")
if "SharedPhotoPickerScreen(" not in s or "fun handleSharedArticleImages(" not in s:
    raise SystemExit("Selection v6 cannot find shared article image selection wiring")

required = [
    "function insertImportedImage(src,alt)",
    'openSharedPhotoPicker("insert", 40)',
    'openSharedPhotoPicker("replace")',
    'openSharedPhotoPicker("group", pendingImageGroupCount)',
    'selectedDockMode = "TEXT"',
    'selectedDockMode = "IMAGE"',
    'selectedDockMode = "COMPONENT"',
    "function reportSelection()"
]
missing = [token for token in required if token not in s]
if missing:
    ERROR.write_text("Missing final v6 tokens: " + ", ".join(missing) + "\n", encoding="utf-8")
    raise SystemExit("Selection v6 validation failed: " + ", ".join(missing))
EDITOR.write_text(s, encoding="utf-8")
print("Selection v6 applied: valid editor JavaScript, reliable object docks and gallery-compatible local image import.")
