from pathlib import Path
import re
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/MyScreens.kt")
s=p.read_text(encoding="utf-8")
s=s.replace('.shadow(1.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))','.clip(RoundedCornerShape(12.dp))')
s=s.replace('import androidx.compose.ui.draw.shadow\n','')
s=s.replace('vm.data.history.forEach { h ->','vm.data.history.forEach { h ->')
s=re.sub(r'(?m)^(\s*)ListRow\(h\.name\.ifEmpty.*\n',r'\1ListRow(h.name.ifEmpty { h.title.ifEmpty { "未命名往期" } }, run { val textCount = com.shiwanju.app.engine.TextUtil.splitEntries(h.titles.ifBlank { h.title }).size; val linkCount = com.shiwanju.app.engine.TextUtil.splitEntries(h.links.ifBlank { h.link }).size; val imageCount = com.shiwanju.app.engine.TextUtil.splitEntries(h.images.ifBlank { h.image }).size; listOfNotNull(if (textCount > 0) "文字版 " + textCount + "条" else if (h.name.contains("文字版") && h.content.isNotBlank()) "文字版" else null, if (linkCount > 0) "链接版 " + linkCount + "条" else null, if (imageCount > 0) "图片版 " + imageCount + "条" else null).joinToString(" · ").ifEmpty { "暂无内容" } }) { editKey = h.id }\n',s)
s=s.replace('Field("图片地址（每行一个）", images, { images = it }, 3, "留空则使用文字版往期")','')
p.write_text(s,encoding="utf-8")
print("My page card and text-history UI refinements complete")
# Guard the history summary against counting wrapped text lines as separate records.
if "TextUtil.splitEntries(h.titles.ifBlank { h.title })" not in s or "TextUtil.splitEntries(h.links.ifBlank { h.link })" not in s or "TextUtil.splitEntries(h.images.ifBlank { h.image })" not in s:
    raise SystemExit("History summary must count imported records using splitEntries")
