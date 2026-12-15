package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal fun ReadestFooterPanel(
    backgroundColor: Color,
    contentColor: Color,
    onClose: () -> Unit,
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
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 14.dp),
            content = {
                Box(Modifier.fillMaxWidth().height(34.dp).padding(bottom = 7.dp)) {
                    Box(
                        Modifier.align(Alignment.Center).width(54.dp).height(28.dp)
                            .pointerInput(onClose) {
                                var dragDistance = 0f
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, amount ->
                                        change.consume()
                                        dragDistance += amount
                                    },
                                    onDragEnd = {
                                        if (dragDistance > 64.dp.toPx()) onClose()
                                        dragDistance = 0f
                                    },
                                    onDragCancel = { dragDistance = 0f }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.width(34.dp).height(4.dp)
                            .background(contentColor.copy(alpha = .32f), RoundedCornerShape(4.dp)))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterEnd).size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭设置面板", tint = contentColor.copy(alpha = .72f))
                    }
                }
                content()
            }
        )
        }
        }
    }
}
