package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal fun ReadestFooterPanel(
    backgroundColor: Color,
    contentColor: Color,
    content: @Composable ColumnScope.() -> Unit
 ) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxPanelHeight = (screenHeight * 0.78f).coerceAtLeast(280.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = backgroundColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        tonalElevation = 3.dp,
        shadowElevation = 14.dp
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                primary = contentColor,
                background = backgroundColor,
                onBackground = contentColor,
                surface = backgroundColor,
                surfaceVariant = backgroundColor.copy(alpha = .96f),
                onSurface = contentColor,
                onSurfaceVariant = contentColor.copy(alpha = .68f),
                outlineVariant = contentColor.copy(alpha = .24f),
                secondaryContainer = contentColor.copy(alpha = .14f),
                onSecondaryContainer = contentColor
            )
        ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 168.dp, max = maxPanelHeight)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
            content = {
                content()
            }
        )
        }
        }
    }
}
