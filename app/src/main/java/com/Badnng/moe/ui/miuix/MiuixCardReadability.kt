package com.Badnng.moe.ui.miuix

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val MiuixCardShadowRadius = 7.dp
internal val MiuixCardShadowOffsetY = 2.dp
internal const val MiuixCardShadowAlpha = 0.11f

/**
 * 计算与设备屏幕物理圆角同心对齐的卡片圆角：
 * 读取设备屏幕圆角并减去列表水平边距（默认 12.dp），同时限制在 [minCornerRadius, maxCornerRadius]。
 * 直屏或低圆角设备自动回退到 Miuix 默认的 16.dp。
 */
@Composable
fun rememberMiuixConcentricCardCornerRadius(
    inset: Dp = 12.dp,
    minCornerRadius: Dp = 16.dp,
    maxCornerRadius: Dp = 32.dp,
): Dp {
    val screenCornerRadius = rememberNavSystemCornerRadius()
    if (screenCornerRadius <= 0.dp) return minCornerRadius
    return (screenCornerRadius - inset).coerceIn(minCornerRadius, maxCornerRadius)
}

/** 根据外层卡片圆角推导内嵌子卡片圆角，随屏幕物理圆角自适应协调缩放。 */
fun rememberMiuixNestedCardCornerRadius(
    outerCornerRadius: Dp,
    minCornerRadius: Dp = 16.dp,
    maxCornerRadius: Dp = 26.dp,
): Dp = (outerCornerRadius - 6.dp).coerceIn(minCornerRadius, maxCornerRadius)

/** 给浅色页面上的 Miuix 卡片一层柔和的底部阴影，保留卡片原有的 squircle 裁剪。 */
@Composable
fun Modifier.miuixReadableCardShadow(
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
): Modifier {
    val colors = MiuixTheme.colorScheme
    if (!enabled || colors.surface.luminance() < 0.5f) return this

    return this.dropShadow(
        shape = RoundedCornerShape(cornerRadius),
        shadow = Shadow(
            radius = MiuixCardShadowRadius,
            offset = DpOffset(0.dp, MiuixCardShadowOffsetY),
            color = colors.onSurface,
            alpha = MiuixCardShadowAlpha,
        ),
    )
}

/** 设置页统一使用的卡片，沿用 Miuix Card 的点击和内容行为。 */
@Composable
fun MiuixReadableCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shadowedModifier = modifier.miuixReadableCardShadow()
    if (onClick == null) {
        Card(modifier = shadowedModifier, content = content)
    } else {
        Card(modifier = shadowedModifier, onClick = onClick, content = content)
    }
}
