from pathlib import Path

p = Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/OfficialAccountPage.kt")
s = p.read_text(encoding="utf-8")
anchor = "fun OfficialAccountPage(onBack: () -> Unit) {"
if s.count(anchor) != 1:
    raise SystemExit("OfficialAccountPage anchor missing")
if "import androidx.compose.ui.graphics.luminance" not in s:
    s = s.replace("import androidx.compose.ui.graphics.Color", "import androidx.compose.ui.graphics.luminance\nimport androidx.compose.ui.graphics.Color", 1)
s = s.replace(anchor, anchor + "\n    val officialDark = AppColors.MyBg.luminance() < 0.5f", 1)
# Preserve every existing light color; only choose semantic colors in dark mode.
colors = {
    "Color(0xFFF0F0F0)": "AppColors.MyBg",
    "Color.White": "AppColors.MyCard",
    "Color(0xFF191919)": "AppColors.MyText",
    "Color(0xFF171717)": "AppColors.MyText",
    "Color(0xFF202020)": "AppColors.MyText",
    "Color(0xFF292929)": "AppColors.MyText",
    "Color.Gray": "AppColors.MyDim",
    "Color.LightGray": "AppColors.MyDim",
    "Color(0xFFB8B8B8)": "AppColors.MyDim",
    "Color(0xFFEFEFEF)": "AppColors.MyLine",
    "Color(0xFFE8F3E8)": "AppColors.MyCard",
    "Color(0xFF8AAB98)": "AppColors.MyDim",
    "Color(0xFF9A6A28)": "AppColors.MyDim",
}
start = s.index(anchor)
head, body = s[:start], s[start:]
changed = 0
for old, dark in colors.items():
    n = body.count(old)
    if n:
        body = body.replace(old, "(if (officialDark) " + dark + " else " + old + ")")
        changed += n
if changed == 0:
    raise SystemExit("No legacy light palette found; refusing no-op")
p.write_text(head + body, encoding="utf-8")
print("Official dark-only palette replacements:", changed)
