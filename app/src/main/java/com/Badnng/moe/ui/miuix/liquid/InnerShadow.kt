// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.Badnng.moe.ui.miuix.liquid

// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class InnerShadow(
    val radius: Dp = 24.dp,
    val offset: DpOffset = DpOffset(0.dp, radius),
    val color: Color = Color.Black.copy(alpha = 0.15f),
    val alpha: Float = 1f,
    val blendMode: BlendMode = DrawScope.DefaultBlendMode,
) {
    companion object {
        @Stable
        val Default: InnerShadow = InnerShadow()
    }
}

fun Modifier.innerShadow(
    shape: Shape,
    shadow: () -> InnerShadow?,
): Modifier = this then InnerShadowElement(shape, shadow)

private class InnerShadowElement(
    val shape: Shape,
    val shadow: () -> InnerShadow?,
) : ModifierNodeElement<InnerShadowNode>() {

    override fun create(): InnerShadowNode = InnerShadowNode(shape, shadow)

    override fun update(node: InnerShadowNode) {
        node.shape = shape
        node.shadow = shadow
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "innerShadow"
        properties["shape"] = shape
        properties["shadow"] = shadow
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InnerShadowElement) return false
        if (shape != other.shape) return false
        if (shadow != other.shadow) return false
        return true
    }

    override fun hashCode(): Int {
        var result = shape.hashCode()
        result = 31 * result + shadow.hashCode()
        return result
    }
}

private class InnerShadowNode(
    var shape: Shape,
    var shadow: () -> InnerShadow?,
) : Modifier.Node(),
    DrawModifierNode {

    override val shouldAutoInvalidate: Boolean = false

    private var graphicsContext: GraphicsContext? = null
    private var shadowLayer: GraphicsLayer? = null
    private val paint = Paint()
    private val clipPath = Path()

    // 形状 / 尺寸 / 布局方向 / 密度不变时复用 Outline。内阴影的 radius、alpha、color 常被动画驱动，
    // 每帧都会走到 draw；而 shape.createOutline() 每次都会新建 Outline 与其内部的 Rect/RoundRect。
    // 这些输入里只要有一个变了才重建（密度会影响按 dp 定义的圆角换算）。
    private var cachedOutline: Outline? = null
    private var cachedOutlineShape: Shape? = null
    private var cachedOutlineSize: Size = Size.Unspecified
    private var cachedOutlineLayoutDirection: LayoutDirection = LayoutDirection.Ltr
    private var cachedOutlineDensity: Float = Float.NaN
    private var cachedOutlineFontScale: Float = Float.NaN

    private var prevRadius = Float.NaN

    override fun ContentDrawScope.draw() {
        drawContent()

        val shadow = shadow() ?: return
        // 按压态会把 alpha 从 1 连续动画到 0；为不可见的一层做整条 layer.record + 模糊纯属浪费。
        if (shadow.alpha <= 0f) return

        // GraphicsLayer 延迟到真正要画阴影时才向 owner 申请：只有 alpha > 0 的内阴影才占用离屏层。
        val layer = shadowLayer ?: run {
            val context = graphicsContext ?: requireGraphicsContext().also { graphicsContext = it }
            context.createGraphicsLayer().apply {
                compositingStrategy = CompositingStrategy.Offscreen
            }.also { shadowLayer = it }
        }

        val radius = shadow.radius.toPx()
        val offsetX = shadow.offset.x.toPx()
        val offsetY = shadow.offset.y.toPx()

        val outline = resolveOutline()
        clipPath.rewind()
        when (outline) {
            is Outline.Rectangle -> clipPath.addRect(outline.rect)
            is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
            is Outline.Generic -> clipPath.addPath(outline.path)
        }

        paint.color = shadow.color
        layer.alpha = shadow.alpha
        layer.blendMode = shadow.blendMode
        if (prevRadius != radius) {
            layer.renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
            prevRadius = radius
        }

        layer.record {
            drawContext.canvas.let { canvas ->
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawOutline(outline, paint)
                canvas.translate(offsetX, offsetY)
                canvas.drawOutline(outline, ShadowMaskPaint)
                canvas.translate(-offsetX, -offsetY)
                canvas.restore()
            }
        }

        drawContext.canvas.let { canvas ->
            canvas.save()
            canvas.clipPath(clipPath)
            drawLayer(layer)
            canvas.restore()
        }
    }

    private fun ContentDrawScope.resolveOutline(): Outline {
        val cached = cachedOutline
        if (
            cached != null &&
            cachedOutlineShape === shape &&
            cachedOutlineSize == size &&
            cachedOutlineLayoutDirection == layoutDirection &&
            cachedOutlineDensity == density &&
            cachedOutlineFontScale == fontScale
        ) {
            return cached
        }
        return shape.createOutline(size, layoutDirection, this).also {
            cachedOutline = it
            cachedOutlineShape = shape
            cachedOutlineSize = size
            cachedOutlineLayoutDirection = layoutDirection
            cachedOutlineDensity = density
            cachedOutlineFontScale = fontScale
        }
    }

    override fun onAttach() {
        graphicsContext = requireGraphicsContext()
    }

    override fun onDetach() {
        shadowLayer?.let { layer ->
            (graphicsContext ?: requireGraphicsContext()).releaseGraphicsLayer(layer)
            shadowLayer = null
        }
        graphicsContext = null
    }
}

private val ShadowMaskPaint: Paint = Paint().apply {
    blendMode = BlendMode.Clear
}

