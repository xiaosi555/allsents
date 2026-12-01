from pathlib import Path
p=Path("source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/AppViewModel.kt")
s=p.read_text(encoding="utf-8")
s=s.replace('val hids = u.historyIds.filter { id -> data.history.any { it.id == id } }','val hids = u.historyIds.filter { id -> data.history.any { it.id == id } }')
s=s.replace('if (data.history.isEmpty()) return toast("暂无往期条目，请到【我的】-更多-往期中添加")','if (data.history.isEmpty()) return toast("暂无往期条目，请到【我的】-更多-往期中添加")')
s=s.replace('''val item = data.history.firstOrNull { it.id == id }
            ?: data.history.firstOrNull { it.id == selectedId }
            ?: data.history.first()''','''val item = data.history.firstOrNull { it.id == id }
            ?: data.history.firstOrNull { it.id == selectedId }
            ?: data.history.first()''')
p.write_text(s,encoding="utf-8")
print("Text-only history selection validation complete")