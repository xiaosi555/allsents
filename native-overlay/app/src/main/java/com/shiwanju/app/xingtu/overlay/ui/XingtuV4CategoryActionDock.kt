package com.shiwanju.app.xingtu.overlay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiwanju.app.ui.XingtuV4DockIcon
import com.shiwanju.app.ui.xingtuV4IconForLabel

/**
 * Shared photo-editor action dock: cancel on the left, tool tabs in the center,
 * confirm on the right. Keep both icon hit targets identical across panels.
 */
@Composable
fun XingtuV4CategoryActionDock(
    tabs: List<String>,
    selectedTab: String,
    onTab: (String) -> Unit,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    accent: Color,
    muted: Color,
    confirmEnabled: Boolean = true,
) {
    val scrollState = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.width(52.dp).height(48.dp).clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(sym("xmark"), contentDescription = "取消", tint = Color.White, modifier = Modifier.size(20.dp))
        }

        if (tabs.isNotEmpty()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val textEditorTabLabels = setOf("字体", "字形", "样式", "排版", "透明度")
                val tabWidths = tabs.map { label ->
                    if (label in textEditorTabLabels) maxOf(40, label.length * 10 + 8)
                    else maxOf(50, label.length * 14 + 8)
                }
                val requiredWidth = (tabWidths.sum() + (tabs.size - 1).coerceAtLeast(0) * 12).dp
                val needsScroll = requiredWidth > maxWidth
                Row(
                    Modifier.then(
                        if (needsScroll) Modifier.fillMaxHeight().horizontalScroll(scrollState)
                        else Modifier.fillMaxWidth().fillMaxHeight()
                    ),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(12.dp) else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, label ->
                        val active = selectedTab == label
                        val textEditorTabs = label in textEditorTabLabels
                        Column(
                            Modifier.widthIn(min = tabWidths[index].dp).fillMaxHeight()
                                .clickable { onTab(label) }.padding(horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (textEditorTabs) {
                                XingtuV4DockIcon(
                                    xingtuV4IconForLabel(label),
                                    if (active) accent else muted,
                                    Modifier.size(15.dp)
                                )
                            }
                            Text(
                                label,
                                color = if (active) accent else muted,
                                fontSize = if (textEditorTabs) 10.sp else 14.sp,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Box(
                                Modifier.padding(top = 2.dp).width(16.dp).height(2.dp)
                                    .background(if (active) accent else Color.Transparent)
                            )
                        }
                    }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxHeight())
        }

        IconButton(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.width(52.dp).height(48.dp)
        ) {
            Icon(
                sym("checkmark"),
                contentDescription = if (confirmEnabled) "确定" else "处理中",
                tint = if (confirmEnabled) Color.White else muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
