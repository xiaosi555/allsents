package com.shiwanju.app.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 醒图4统一滑动控件：强调色轨道、低对比未选轨道和清晰的拖动点。 */
@Composable
internal fun XingtuV4StyledSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    touchHeight: Dp = 40.dp,
    onValueChangeFinished: (() -> Unit)? = null
) {
    AppStyledSlider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = modifier.height(touchHeight),
        ringColor = AppColors.Theme,
        activeTrackColor = AppColors.Theme,
        inactiveTrackColor = Color(0xFF3B4248)
    )
}
