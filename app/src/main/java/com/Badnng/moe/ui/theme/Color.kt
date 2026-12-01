package com.Badnng.moe.ui.theme

import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.CorePalette

data class Md3Preset(
    val seed: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
)

private fun Int.toMd3Preset(): Md3Preset {
    val palette = CorePalette.of(this)
    return Md3Preset(
        seed = Color(this),
        primary = Color(palette.a1.tone(40)),
        secondary = Color(palette.a2.tone(40)),
        tertiary = Color(palette.a3.tone(40)),
    )
}

val Md3Presets = listOf(
    0xFF6750A4.toInt().toMd3Preset(), // Purple
    0xFF4355B9.toInt().toMd3Preset(), // Indigo
    0xFF0061A4.toInt().toMd3Preset(), // Blue
    0xFF006A60.toInt().toMd3Preset(), // Teal
    0xFF386A20.toInt().toMd3Preset(), // Green
    0xFF7D5700.toInt().toMd3Preset(), // Yellow
    0xFF8B5000.toInt().toMd3Preset(), // Orange
    0xFFBA1A1A.toInt().toMd3Preset(), // Red
    0xFF984061.toInt().toMd3Preset(), // Pink
    0xFF605D62.toInt().toMd3Preset(), // Neutral
    0xFF00629E.toInt().toMd3Preset(), // Cyan
)

val MiuixKeyColorLabels: List<String> = listOf(
    "默认",
    "蓝色",
    "紫色",
    "红色",
    "橙色",
    "绿色",
    "青色",
)

val MiuixKeyColorPresets: List<Color?> = listOf(
    null,               // 默认：跟随系统莫奈壁纸取色
    Color(0xFF1976D2),  // 蓝色
    Color(0xFF7B1FA2),  // 紫色
    Color(0xFFD32F2F),  // 红色
    Color(0xFFFF6F00),  // 橙色
    Color(0xFF388E3C),  // 绿色
    Color(0xFF00838F),  // 青色
)

object MiuixThemePreviewColors {
    val WallpaperTop = Color(0xFF406FFF)
    val WallpaperBottom = Color(0xFF58B9FA)
    val LightBubbleSurface = Color(0x33FFFFFF)
    val LightBubbleBar = Color(0x991F55B8)
    val DarkBubbleSurface = Color(0x33000000)
    val DarkBubbleBar = Color(0x59FFFFFF)
    val DefaultMiuixSeed = Color(0xFF3482FF)
}
