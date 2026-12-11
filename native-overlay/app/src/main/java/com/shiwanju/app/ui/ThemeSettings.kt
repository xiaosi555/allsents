package com.shiwanju.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context


/** Temporary homepage gradient selector; persisted only for visual tuning. */
internal object HomeGradientStyle {
    val mode = mutableIntStateOf(0)
    private const val PREFS = "home_gradient_tuning"
    private const val KEY_MODE = "mode"

    fun load(context: Context) {
        mode.intValue = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_MODE, 0).coerceIn(0, 3)
    }

    fun select(context: Context, value: Int) {
        val safeValue = value.coerceIn(0, 3)
        mode.intValue = safeValue
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_MODE, safeValue).apply()
    }
}

private data class ThemeOption(val name: String, val hex: String)

private val themeOptions = listOf(
    ThemeOption("原版绿", "#01CC7A"), ThemeOption("珊瑚红", "#FF6B6B"),
    ThemeOption("海洋蓝", "#2688D9"), ThemeOption("电光紫", "#8B5CF6"),
    ThemeOption("活力橙", "#FF8A24"), ThemeOption("翡翠绿", "#16A66A"),
    ThemeOption("湖水青", "#16B8B0"), ThemeOption("玫瑰粉", "#F06292"),
    ThemeOption("柠檬黄", "#F4D21F"), ThemeOption("靛蓝", "#4656C9")
)

@Composable
fun ThemeSettingsPage(vm: AppViewModel) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    LaunchedEffect(Unit) { HomeGradientStyle.load(context) }
    LaunchedEffect(vm.appearanceMode, systemDark) {
        AppColors.setAppearanceMode(vm.appearanceMode, systemDark)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionIcon(Icons.Default.Palette)
                Text("主题色", color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppColors.MyCard).padding(16.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Box(Modifier.fillMaxWidth().height(145.dp).clip(RoundedCornerShape(18.dp)).background(AppColors.MyBg), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxWidth(.82f).clip(RoundedCornerShape(13.dp)).background(AppColors.MyCard).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { index ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(if (index < 2) AppColors.Theme.copy(alpha = .10f) else AppColors.Field).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).clip(RoundedCornerShape(5.dp)).background(if (index < 2) AppColors.Theme else AppColors.MyDim))
                                Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(Modifier.fillMaxWidth(.9f).height(7.dp).clip(CircleShape).background(if (index < 2) AppColors.Theme.copy(alpha = .22f) else Color.LightGray.copy(alpha = .5f)))
                                    Box(Modifier.fillMaxWidth(.65f).height(7.dp).clip(CircleShape).background(if (index < 2) AppColors.Theme.copy(alpha = .22f) else Color.LightGray.copy(alpha = .5f)))
                                }
                            }
                        }
                    }
                }
                themeOptions.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { option ->
                            val selected = vm.themeColor.equals(option.hex, true)
                            Column(Modifier.weight(1f).clickable { vm.selectThemeColor(option.hex) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(11.dp)).background(Color(android.graphics.Color.parseColor(option.hex))).padding(3.dp), contentAlignment = Alignment.Center) {
                                    if (selected) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(Color.Transparent).padding(2.dp)) {
                                        Text("✦", Modifier.align(Alignment.Center), color = Color.White, fontSize = 24.sp)
                                    }
                                }
                                Text(option.name, color = if (selected) AppColors.Theme else AppColors.MyText, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                        repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionIcon(Icons.Default.Contrast)
                Text("外观模式", color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf("system" to "跟随系统", "light" to "亮色", "dark" to "暗色").forEach { (mode, label) ->
                    val selected = vm.appearanceMode == mode
                    Box(
                        Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (selected) AppColors.Theme.copy(alpha = .09f) else AppColors.MyCard)
                            .then(if (selected) Modifier.background(AppColors.Theme.copy(alpha = .06f), RoundedCornerShape(12.dp)) else Modifier)
                            .clickable { vm.selectAppearanceMode(mode, systemDark) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (selected) AppColors.Theme else AppColors.MyText, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionIcon(Icons.Default.Contrast)
                Text("主页渐变效果（调试）", color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppColors.MyCard).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("渐变范围固定在横幅底部 35%，选择不同过渡曲线进行对比。", color = AppColors.MyDim, fontSize = 11.sp)
                listOf(
                    "柔和渐入" to 0,
                    "均匀过渡" to 1,
                    "缓慢加深" to 2,
                    "后段加深" to 3
                ).forEach { (label, mode) ->
                    val selected = HomeGradientStyle.mode.intValue == mode
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (selected) AppColors.Theme.copy(alpha = 0.10f) else AppColors.Field)
                            .clickable { HomeGradientStyle.select(context, mode) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(Modifier.width(54.dp).height(28.dp).clip(RoundedCornerShape(5.dp))) {
                            val previewTint = androidx.compose.ui.graphics.lerp(AppColors.Theme, Color.Black, 0.22f)
                            val previewStops = when (mode) {
                                1 -> arrayOf(
                                    0f to Color.Transparent, 0.30f to Color.Transparent,
                                    0.48f to AppColors.MyBg.copy(alpha = 0.012f),
                                    0.64f to AppColors.MyBg.copy(alpha = 0.055f),
                                    0.79f to AppColors.MyBg.copy(alpha = 0.25f),
                                    0.92f to AppColors.MyBg.copy(alpha = 0.78f), 1f to AppColors.MyBg
                                )
                                2 -> arrayOf(
                                    0f to Color.Transparent, 0.34f to Color.Transparent,
                                    0.50f to AppColors.MyBg.copy(alpha = 0.008f),
                                    0.66f to AppColors.MyBg.copy(alpha = 0.035f),
                                    0.82f to AppColors.MyBg.copy(alpha = 0.30f),
                                    0.94f to AppColors.MyBg.copy(alpha = 0.88f), 1f to AppColors.MyBg
                                )
                                3 -> arrayOf(
                                    0f to Color.Transparent, 0.28f to Color.Transparent,
                                    0.46f to AppColors.MyBg.copy(alpha = 0.018f),
                                    0.64f to AppColors.MyBg.copy(alpha = 0.075f),
                                    0.80f to AppColors.MyBg.copy(alpha = 0.22f),
                                    0.91f to AppColors.MyBg.copy(alpha = 0.82f), 1f to AppColors.MyBg
                                )
                                else -> arrayOf(
                                    0f to Color.Transparent, 0.32f to Color.Transparent,
                                    0.49f to AppColors.MyBg.copy(alpha = 0.010f),
                                    0.66f to AppColors.MyBg.copy(alpha = 0.045f),
                                    0.81f to AppColors.MyBg.copy(alpha = 0.27f),
                                    0.93f to AppColors.MyBg.copy(alpha = 0.84f), 1f to AppColors.MyBg
                                )
                            }
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent, 0.34f to Color.Transparent,
                                    0.62f to previewTint.copy(alpha = 0.025f),
                                    0.80f to previewTint.copy(alpha = 0.11f),
                                    0.92f to previewTint.copy(alpha = 0.035f), 1f to Color.Transparent
                                )
                            )))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = previewStops)))
                        }
                        Text(label, Modifier.weight(1f), color = if (selected) AppColors.Theme else AppColors.MyText, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        if (selected) Text("✓", color = AppColors.Theme, fontSize = 17.sp)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionIcon(Icons.Default.Widgets)
                Text("图标", color = AppColors.MyText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            IconSettingsSection(vm)
        }
    }
}

@Composable
private fun SectionIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)).background(AppColors.Theme.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = AppColors.Theme, modifier = Modifier.size(23.dp))
    }
}
