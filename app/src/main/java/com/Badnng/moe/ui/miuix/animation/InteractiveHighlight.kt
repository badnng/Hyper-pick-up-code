// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.Badnng.moe.ui.miuix.animation

// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {

    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private var pointerPosition by mutableStateOf(Offset.Zero)

    // 径向渐变的颜色停靠点固定，进度 alpha 由 drawRect(alpha = ...) 在绘制时乘进去。
    // 这样 Brush 只跟 center/radius 有关，按压动画期间不会每帧重建 gradient + shader。
    private var spotBrush: Brush? = null
    private var spotBrushCenter: Offset = Offset.Unspecified
    private var spotBrushRadius: Float = Float.NaN

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0f) {
            val highlightAlpha = 0.04f * progress
            drawRect(
                color = Color.White,
                alpha = highlightAlpha,
                blendMode = BlendMode.Plus,
            )
            val pos = position(size, pointerPosition)
            val radius = (size.minDimension * 1.2f).coerceAtLeast(1f)
            val center = Offset(
                x = pos.x.coerceIn(0f, size.width),
                y = pos.y.coerceIn(0f, size.height),
            )
            drawRect(
                brush = spotBrushFor(center, radius),
                alpha = highlightAlpha,
                blendMode = BlendMode.Plus,
            )
        }
        drawContent()
    }

    private fun spotBrushFor(center: Offset, radius: Float): Brush {
        val cached = spotBrush
        if (cached != null && center == spotBrushCenter && radius == spotBrushRadius) return cached
        return Brush.radialGradient(
            colorStops = HighlightGradientStops,
            center = center,
            radius = radius,
        ).also {
            spotBrush = it
            spotBrushCenter = center
            spotBrushRadius = radius
        }
    }

    val gestureModifier: Modifier = Modifier.pointerInput(animationScope) {
        inspectDragGestures(
            onDragStart = { down ->
                pointerPosition = down.position
                animationScope.launch {
                    pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec)
                }
            },
            onDragEnd = { release() },
            onDragCancel = { release() },
        ) { change, _ ->
            pointerPosition = change.position
        }
    }

    private fun release() {
        animationScope.launch {
            pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec)
        }
    }
}

/** 高光径向渐变固定停靠点：白 → 白 → 全透明白，alpha 由绘制参数统一乘。 */
private val HighlightGradientStops = arrayOf(
    0.0f to Color.White,
    0.5f to Color.White,
    1.0f to Color.White.copy(alpha = 0f),
)

