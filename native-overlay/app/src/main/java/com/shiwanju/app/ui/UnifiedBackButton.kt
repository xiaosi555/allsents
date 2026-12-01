package com.shiwanju.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp

/**
 * Shared icon-only back control. Keep the visual treatment identical on every page;
 * the control intentionally has no visible text label.
 */
@androidx.compose.runtime.Composable
fun UnifiedBackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Outlined.ArrowBack,
            contentDescription = "返回",
            tint = AppColors.MyDim,
            modifier = Modifier.size(22.dp)
        )
    }
}
