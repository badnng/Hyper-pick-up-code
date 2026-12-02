// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.Badnng.moe.ui.miuix.liquid

// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.Badnng.moe.ui.miuix.animation.DampedDragAnimation
import com.Badnng.moe.ui.miuix.animation.InteractiveHighlight
import com.Badnng.moe.ui.miuix.unclippedShadowBounds
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.sensor.rememberDeviceTilt
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.Platform
import top.yukonga.miuix.kmp.utils.platform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

private val LocalIosTabScale = staticCompositionLocalOf { { 1f } }

private val iosIndicatorSpecular: EdgeStroke = EdgeStroke(
    width = 1.dp,
    bevel = 2.0.dp,
    color = Color.White.copy(alpha = 0.12f),
    primary = EdgeLightSource(
        x = 0.5f,
        y = -0.3f,
        z = -0.05f,
        color = Color.White,
        intensity = 1f,
    ),
    secondary = EdgeLightSource(
        x = 0.5f,
        y = 0.8f,
        z = -0.5f,
        color = Color.White,
        intensity = 0.4f,
    ),
    peak = EdgePeak.Axial,
)

// Mirrors HighlightStyle.kt's LIGHT_REF — keep in sync.
private const val LIGHT_REF_X = 0.5f
private const val LIGHT_REF_Y = 0.7f
private const val GRAVITY_DIR_THRESHOLD_SQ = 0.01f // |g_xy| > 0.1, ≈ 6° tilt
private val GRAVITY_ANGLE_STEP_RAD = (3.0 * PI / 180.0).toFloat()

@Composable
private fun rememberQuantizedGravityAngle(): State<Float> {
    val tiltState = rememberDeviceTilt()
    return remember(tiltState) {
        derivedStateOf {
            val tilt = tiltState.value
            val gx = tilt.gravityX
            val gy = tilt.gravityY
            val gMagSq = gx * gx + gy * gy
            if (gMagSq > GRAVITY_DIR_THRESHOLD_SQ) {
                (atan2(gy, gx) / GRAVITY_ANGLE_STEP_RAD).roundToInt() * GRAVITY_ANGLE_STEP_RAD
            } else {
                (-PI / 2).toFloat()
            }
        }
    }
}

/** Tracks gravity for an axial-peak [EdgeStroke]'s lights, with an extra UV-clockwise offset on top. */
@Composable
private fun rememberGravityRotatedStroke(
    base: EdgeStroke,
    extraDegrees: Float = 0f,
    enabled: Boolean = true,
): State<EdgeStroke> {
    if (!enabled) return remember(base) { mutableStateOf(base) }
    val gravityAngle = rememberQuantizedGravityAngle()
    return remember(gravityAngle, base, extraDegrees) {
        derivedStateOf {
            val rad = gravityAngle.value + (extraDegrees * PI / 180.0).toFloat()
            val opposite = rad + PI.toFloat()
            base.copy(
                primary = base.primary.copy(
                    x = LIGHT_REF_X + cos(rad),
                    y = LIGHT_REF_Y + sin(rad),
                ),
                secondary = base.secondary.copy(
                    x = LIGHT_REF_X + cos(opposite),
                    y = LIGHT_REF_Y + sin(opposite),
                ),
            )
        }
    }
}

@Composable
internal fun IosLiquidGlassCircleButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop?,
    isBlurActive: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    indication: Indication? = null,
    content: @Composable () -> Unit,
) {
    val glassEffectsActive = isBlurActive && backdrop != null
    val circleShape = remember { CircleShape }
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val containerColor = if (glassEffectsActive) {
        surfaceContainer.copy(alpha = 0.4f)
    } else {
        surfaceContainer
    }
    val baseStroke = rememberGravityRotatedStroke(
        base = iosIndicatorSpecular,
        extraDegrees = -45f,
        enabled = glassEffectsActive,
    )

    CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .size(size)
                .dropShadow(
                    shape = circleShape,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = 0.2f,
                    ),
                )
                .then(
                    if (glassEffectsActive && backdrop != null) {
                        Modifier
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { circleShape },
                                effects = {
                                    vibrancy()
                                    blur(
                                        4.dp.toPx(),
                                        4.dp.toPx(),
                                    )
                                    lens(
                                        refractionHeight = 24.dp.toPx(),
                                        refractionAmount = 24.dp.toPx(),
                                    )
                                },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                            .edgeStroke(
                                shape = circleShape,
                                stroke = { baseStroke.value },
                                alpha = { 0.75f },
                            )
                    } else {
                        Modifier.background(containerColor, circleShape)
                    },
                )
                .clip(circleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = indication,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
internal fun iosLiquidGlassPopupVisuals(
    isBlurActive: Boolean,
): GlassPopupVisuals {
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val baseStroke = rememberGravityRotatedStroke(
        base = iosIndicatorSpecular,
        extraDegrees = -45f,
        enabled = isBlurActive,
    )
    val material = remember(surfaceContainer) {
        GlassMaterial(
            blurRadius = 4.dp,
            first = GlassColorLayer(
                color = surfaceContainer.copy(alpha = 0.4f),
                mode = GlassColorBlendMode.SrcOver,
            ),
        )
    }
    return GlassPopupDefaults.visuals(
        material = material,
        stroke = baseStroke.value,
        containerColor = surfaceContainer,
    )
}

/**
 * Bar geometry written during the measure pass only. Drag callbacks and draw lambdas read these
 * plain fields after layout, so the width never has to round-trip through Composition state.
 */
private class LiquidBarLayoutMetrics {
    var totalWidthPx = 0f
    var contentWidthPx = 0f
    var tabWidthPx = 0f
}

/** Rubber-band translation of the whole bar while dragging past its ends. */
private fun liquidPanelOffsetPx(
    dragOffsetPx: Float,
    totalWidthPx: Float,
    rubberBandPx: Float,
): Float {
    if (totalWidthPx <= 0f) return 0f
    val fraction = (dragOffsetPx / totalWidthPx).coerceIn(-1f, 1f)
    return rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
}

@Composable
internal fun IosLiquidGlassNavigationBar(
    items: List<NavigationItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    backdrop: LayerBackdrop?,
    isBlurActive: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val glassEffectsActive = isBlurActive && backdrop != null
    val pillShape = remember { CircleShape }
    val accentColor = MiuixTheme.colorScheme.primary
    val tabContentColor = MiuixTheme.colorScheme.onSurface
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val containerColor = if (glassEffectsActive) {
        surfaceContainer.copy(alpha = 0.4f)
    } else {
        surfaceContainer
    }

    val tabsBackdrop = if (glassEffectsActive) rememberLayerBackdrop() else null
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val tabsCount = items.size

    val barMetrics = remember { LiquidBarLayoutMetrics() }

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }

    class DampedDragHolder {
        var instance: DampedDragAnimation? = null
    }

    val holder = remember { DampedDragHolder() }

    val dampedDrag = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                val tabWidth = barMetrics.tabWidthPx
                val totalWidth = barMetrics.totalWidthPx
                if (tabWidth == 0f) return@DampedDragAnimation false
                val currentValue = anim.value
                val indicatorX = currentValue * tabWidth
                val pad = with(density) { 4.dp.toPx() }
                val globalTouchX = if (isLtr) {
                    pad + indicatorX + offset.x
                } else {
                    totalWidth - pad - tabWidth - indicatorX + offset.x
                }
                globalTouchX in 0f..totalWidth
            },
            onDragStarted = {},
            onDragStopped = {
                val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                if (currentIndex != targetIndex) {
                    currentIndex = targetIndex
                } else {
                    animateToValue(targetIndex.toFloat())
                }
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                val tabWidth = barMetrics.tabWidthPx
                if (tabWidth > 0f) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            },
        ).also { holder.instance = it }
    }

    LaunchedEffect(selectedIndex) {
        if (currentIndex != selectedIndex) currentIndex = selectedIndex
    }
    val onItemClickUpdated by rememberUpdatedState(onItemClick)
    LaunchedEffect(dampedDrag) {
        snapshotFlow { currentIndex }.drop(1).collectLatest { index ->
            dampedDrag.animateToValue(index.toFloat())
            onItemClickUpdated(index)
        }
    }

    val interactiveHighlight = remember(animationScope, isLtr) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { layerSize, _ ->
                val panelOffset = liquidPanelOffsetPx(
                    dragOffsetPx = offsetAnimation.value,
                    totalWidthPx = barMetrics.totalWidthPx,
                    rubberBandPx = rubberBandPx,
                )
                Offset(
                    x = if (isLtr) {
                        (dampedDrag.value + 0.5f) * barMetrics.tabWidthPx + panelOffset
                    } else {
                        layerSize.width - (dampedDrag.value + 0.5f) * barMetrics.tabWidthPx + panelOffset
                    },
                    y = layerSize.height / 2f,
                )
            },
        )
    }

    val baseStroke = rememberGravityRotatedStroke(
        base = iosIndicatorSpecular,
        extraDegrees = -45f,
        enabled = glassEffectsActive,
    )
    val pillStroke = rememberGravityRotatedStroke(
        base = iosIndicatorSpecular,
        extraDegrees = 90f,
        enabled = glassEffectsActive,
    )

    val combinedBackdrop = if (backdrop != null && tabsBackdrop != null) {
        rememberCombinedBackdrop(backdrop, tabsBackdrop)
    } else {
        null
    }

    val navBarBottomPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val bottomPaddingValue = when (platform()) {
        Platform.IOS -> 20.dp

        else -> {
            if (navBarBottomPadding != 0.dp) 8.dp + navBarBottomPadding else 36.dp
        }
    }

    val tabsContent: @Composable RowScope.() -> Unit = {
        val tabScale = LocalIosTabScale.current
        items.forEachIndexed { index, item ->
            Column(
                modifier = Modifier
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = { currentIndex = index },
                    )
                    .semantics { selected = index == currentIndex }
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val s = tabScale()
                        scaleX = s
                        scaleY = s
                    },
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                horizontalAlignment = CenterHorizontally,
            ) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    imageVector = item.icon,
                    // Decorative: the adjacent label names the item; avoids TalkBack double-read.
                    contentDescription = null,
                )
                Text(
                    text = item.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val horizontalCutoutInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal)
    val horizontalPadding = animateDpAsState(
        targetValue = if (trailingAction != null) 16.dp else 40.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f),
        label = "iosBarHorizontalPadding",
    )
    val showGlassMirror = glassEffectsActive && backdrop != null && tabsBackdrop != null

    Column(
        modifier = modifier
            .windowInsetsPadding(horizontalCutoutInsets)
            .fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(bottom = bottomPaddingValue)
                .layout { measurable, constraints ->
                    // Animate side clearance in the layout pass so showing/hiding trailingAction
                    // does not restart this bar's composition on every frame.
                    val paddingPx = horizontalPadding.value.roundToPx()
                    val contentWidth = (constraints.maxWidth - paddingPx * 2).coerceAtLeast(0)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = contentWidth, maxWidth = contentWidth),
                    )
                    layout(constraints.maxWidth, placeable.height) {
                        placeable.place(paddingPx, 0)
                    }
                }
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Layout(
                modifier = Modifier.weight(1f),
                content = {
                    CompositionLocalProvider(LocalContentColor provides tabContentColor) {
                        Row(
                            modifier = Modifier
                                .selectableGroup()
                                .graphicsLayer {
                                    translationX = liquidPanelOffsetPx(
                                        dragOffsetPx = offsetAnimation.value,
                                        totalWidthPx = barMetrics.totalWidthPx,
                                        rubberBandPx = rubberBandPx,
                                    )
                                }
                                .dropShadow(
                                    shape = pillShape,
                                    shadow = Shadow(
                                        radius = 10.dp,
                                        color = Color.Black,
                                        alpha = 0.2f,
                                    ),
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                )
                                .then(
                                    if (glassEffectsActive && backdrop != null) {
                                        Modifier
                                            .drawBackdrop(
                                                backdrop = backdrop,
                                                shape = { pillShape },
                                                effects = {
                                                    vibrancy()
                                                    blur(
                                                        4.dp.toPx(),
                                                        4.dp.toPx(),
                                                    )
                                                    lens(
                                                        refractionHeight = 24.dp.toPx(),
                                                        refractionAmount = 24.dp.toPx(),
                                                    )
                                                },
                                                layerBlock = {
                                                    val width = size.width.coerceAtLeast(1f)
                                                    val s = lerp(1f, 1f + 16.dp.toPx() / width, dampedDrag.pressProgress)
                                                    scaleX = s
                                                    scaleY = s
                                                },
                                                onDrawSurface = { drawRect(containerColor) },
                                            )
                                            .edgeStroke(
                                                shape = pillShape,
                                                stroke = { baseStroke.value },
                                                alpha = { 0.75f },
                                            )
                                    } else {
                                        Modifier
                                            .background(containerColor, pillShape)
                                    },
                                )
                                .then(if (glassEffectsActive) interactiveHighlight.modifier else Modifier)
                                .height(64.dp)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = tabsContent,
                        )
                    }

                    if (glassEffectsActive && backdrop != null && tabsBackdrop != null) {
                        CompositionLocalProvider(
                            LocalIosTabScale provides { lerp(1f, 1.2f, dampedDrag.pressProgress) },
                            LocalContentColor provides accentColor,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clearAndSetSemantics {}
                                    .alpha(0f)
                                    .layerBackdrop(tabsBackdrop)
                                    .graphicsLayer {
                                        translationX = liquidPanelOffsetPx(
                                            dragOffsetPx = offsetAnimation.value,
                                            totalWidthPx = barMetrics.totalWidthPx,
                                            rubberBandPx = rubberBandPx,
                                        )
                                    }
                                    .drawBackdrop(
                                        backdrop = backdrop,
                                        shape = { pillShape },
                                        effects = {
                                            vibrancy()
                                            blur(4.dp.toPx(), 4.dp.toPx())
                                            lens(
                                                refractionHeight = 24.dp.toPx(),
                                                refractionAmount = 24.dp.toPx(),
                                            )
                                        },
                                        onDrawSurface = { drawRect(containerColor) },
                                    )
                                    .then(interactiveHighlight.modifier)
                                    .height(56.dp)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                content = tabsContent,
                            )
                        }
                    }

                    if (glassEffectsActive && combinedBackdrop != null) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .then(interactiveHighlight.gestureModifier)
                                .then(dampedDrag.modifier)
                                .drawBackdrop(
                                    backdrop = combinedBackdrop,
                                    shape = { pillShape },
                                    effects = {
                                        val progress = dampedDrag.pressProgress
                                        lens(
                                            refractionHeight = 10.dp.toPx() * progress,
                                            refractionAmount = 14.dp.toPx() * progress,
                                            depthEffect = true,
                                            chromaticAberration = 0.5f,
                                        )
                                    },
                                    layerBlock = {
                                        scaleX = dampedDrag.scaleX
                                        scaleY = dampedDrag.scaleY
                                        val v = dampedDrag.velocity / 10f
                                        scaleX /= 1f - (v * 0.75f).coerceIn(-0.2f, 0.2f)
                                        scaleY *= 1f - (v * 0.25f).coerceIn(-0.2f, 0.2f)
                                    },
                                    onDrawSurface = {
                                        val progress = dampedDrag.pressProgress
                                        drawRect(
                                            color = if (!isDark) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.1f),
                                            alpha = 1f - progress,
                                        )
                                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                                    },
                                )
                                .edgeStroke(
                                    shape = pillShape,
                                    stroke = { pillStroke.value },
                                    alpha = { dampedDrag.pressProgress },
                                )
                                .innerShadow(shape = pillShape) {
                                    val progress = dampedDrag.pressProgress
                                    if (progress <= 0f) {
                                        null
                                    } else {
                                        InnerShadow(
                                            radius = 8.dp * progress,
                                            color = Color.Black.copy(alpha = 0.15f),
                                            alpha = progress,
                                        )
                                    }
                                }
                                .height(56.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .then(dampedDrag.modifier)
                                .clip(pillShape)
                                .background(accentColor.copy(alpha = 0.15f), pillShape)
                                .height(56.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            CompositionLocalProvider(LocalContentColor provides accentColor) {
                                Row(
                                    modifier = Modifier
                                        .clearAndSetSemantics {}
                                        .layout { measurable, constraints ->
                                            // Measure the mirror strip at full bar width and shift it in
                                            // placement, so the selected tab lines up with the pill without
                                            // reading width state in composition.
                                            val contentWidthPx = barMetrics.contentWidthPx.roundToInt()
                                            val placeable = measurable.measure(
                                                Constraints.fixed(contentWidthPx, constraints.maxHeight),
                                            )
                                            layout(constraints.maxWidth, constraints.maxHeight) {
                                                val progressOffset = dampedDrag.value * barMetrics.tabWidthPx
                                                val x = if (isLtr) {
                                                    -progressOffset
                                                } else {
                                                    constraints.maxWidth - contentWidthPx + progressOffset
                                                }
                                                placeable.place(x.roundToInt(), 0)
                                            }
                                        }
                                        .height(56.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    content = tabsContent,
                                )
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val width = constraints.maxWidth
                val barHeight = 64.dp.roundToPx()
                val pillHeight = 56.dp.roundToPx()
                val edgePadding = 4.dp.roundToPx()
                val contentWidth = (width - edgePadding * 2).coerceAtLeast(0)
                val tabWidth = if (tabsCount > 0) contentWidth.toFloat() / tabsCount else 0f

                // Layout-phase geometry, consumed by drag callbacks and draw lambdas.
                barMetrics.totalWidthPx = width.toFloat()
                barMetrics.contentWidthPx = contentWidth.toFloat()
                barMetrics.tabWidthPx = tabWidth

                var nextChild = 0
                val barPlaceable = measurables[nextChild++].measure(Constraints.fixed(width, barHeight))
                val mirrorPlaceable = if (showGlassMirror) {
                    measurables[nextChild++].measure(Constraints.fixed(width, pillHeight))
                } else {
                    null
                }
                val pillWidth = (tabWidth + edgePadding * 2f).roundToInt()
                val pillPlaceable = measurables[nextChild].measure(Constraints.fixed(pillWidth, pillHeight))

                layout(width, barHeight) {
                    barPlaceable.place(0, 0)
                    if (mirrorPlaceable != null) {
                        mirrorPlaceable.place(0, (barHeight - pillHeight) / 2)
                    }
                    val progressOffset = dampedDrag.value * tabWidth
                    val panelOffset = liquidPanelOffsetPx(
                        dragOffsetPx = offsetAnimation.value,
                        totalWidthPx = width.toFloat(),
                        rubberBandPx = rubberBandPx,
                    )
                    val pillX = if (isLtr) {
                        progressOffset + panelOffset
                    } else {
                        width - pillWidth - progressOffset + panelOffset
                    }
                    pillPlaceable.place(pillX.roundToInt(), (barHeight - pillHeight) / 2)
                }
            }

            val trailingClearance = 24.dp
            Box(modifier = Modifier.unclippedShadowBounds(trailingClearance)) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = trailingAction != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.72f) + expandHorizontally(
                        expandFrom = Alignment.Start,
                        clip = false,
                    ),
                    exit = fadeOut() + scaleOut(targetScale = 0.72f) + shrinkHorizontally(
                        shrinkTowards = Alignment.Start,
                        clip = false,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(trailingClearance),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(modifier = Modifier.width(12.dp))
                        trailingAction?.invoke()
                    }
                }
            }
        }
    }
}
