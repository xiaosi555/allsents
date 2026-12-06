package com.shiwanju.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ReadestFooterPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp),
        shadowElevation = 5.dp
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 360.dp)
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
            content = content
        )
    }
}
