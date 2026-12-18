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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared 46dp action dock for Xingtu panels.
 * Short category sets distribute evenly; long sets scroll without compressing labels.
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
        Modifier.fillMaxWidth().height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(sym("xmark"), contentDescription = "关闭", tint = muted, modifier = Modifier.size(20.dp))
        }

        if (tabs.isNotEmpty()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val tabWidths = tabs.map { maxOf(50, it.length * 13 + 8) }
                val requiredWidth = (tabWidths.sum() + (tabs.size - 1).coerceAtLeast(0) * 14).dp
                val needsScroll = requiredWidth > maxWidth
                Row(
                    Modifier.then(
                        if (needsScroll) Modifier.fillMaxHeight().horizontalScroll(scrollState)
                        else Modifier.fillMaxWidth().fillMaxHeight()
                    ),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, label ->
                        val active = selectedTab == label
                        Column(
                            Modifier.widthIn(min = tabWidths[index].dp).fillMaxHeight()
                                .clickable { onTab(label) }.padding(horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                label,
                                color = if (active) accent else muted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Box(
                                Modifier.padding(top = 3.dp).width(18.dp).height(2.dp)
                                    .background(if (active) accent else Color.Transparent)
                            )
                        }
                    }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxHeight())
        }

        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .clickable(enabled = confirmEnabled, onClick = onConfirm),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                sym("checkmark"),
                contentDescription = if (confirmEnabled) "确定" else "处理中",
                tint = if (confirmEnabled) accent else muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
