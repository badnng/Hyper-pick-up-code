package com.Badnng.moe.ui.component

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp as lerpFloat
import com.Badnng.moe.ui.miuix.rememberMiuixBlurAllowed
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.NumberPickerDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

private const val SYMMETRIC_PROGRESSIVE_BLUR_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float2 direction;
uniform float maxRadius;
uniform float clearHalfBand;

half4 main(float2 coord) {
    float h = max(resolution.y, 1.0);
    float ny = clamp(coord.y / h, 0.0, 1.0);
    float distFromCenter = abs(ny - 0.5);
    float span = max(0.5 - clearHalfBand, 0.001);
    float t = clamp((distFromCenter - clearHalfBand) / span, 0.0, 1.0);
    float strength = t * t * (3.0 - 2.0 * t);
    float radius = maxRadius * strength;
    half4 result;
    if (radius < 0.25) {
        result = content.eval(coord);
    } else {
        float sigma = max(radius * 0.45, 0.5);
        float invTwoSigmaSq = 1.0 / (2.0 * sigma * sigma);
        half4 acc = content.eval(coord);
        float wSum = 1.0;
        for (int i = 1; i <= 7; i++) {
            float offset = float(i) * (radius / 7.0);
            float w = exp(-(offset * offset) * invTwoSigmaSq);
            acc += (content.eval(coord + direction * offset) + content.eval(coord - direction * offset)) * half(w);
            wSum += 2.0 * w;
        }
        result = acc / half(wSum);
    }
    if (direction.y > 0.5) {
        float topFade = smoothstep(0.0, 0.14, ny);
        float bottomFade = smoothstep(0.0, 0.14, 1.0 - ny);
        result *= half(topFade * bottomFade);
    }
    return result;
}
"""

/**
 * 为 TimePicker 上下候选区施加对称双通道 AGSL 渐进模糊：
 * 中心选中带保持完全清晰，上下两侧越靠近边缘模糊越柔和并自然淡出。
 */
fun Modifier.miuixTimePickerTopProgressiveBlur(
    enabled: Boolean = true,
    maxBlurRadius: Dp = 5.5.dp,
    fadeEndFraction: Float = 0.36f,
): Modifier = composed {
    val blurAllowed = enabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        rememberMiuixBlurAllowed()
    val density = LocalDensity.current
    val maxBlurPx = with(density) { maxBlurRadius.toPx() }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val clearHalfBand = (0.5f - fadeEndFraction).coerceIn(0.08f, 0.28f)

    val progressiveEffect = remember(blurAllowed, containerSize, maxBlurPx, clearHalfBand) {
        if (!blurAllowed || containerSize.width <= 0 || containerSize.height <= 0 || maxBlurPx <= 0.5f) {
            null
        } else {
            val w = containerSize.width.toFloat()
            val h = containerSize.height.toFloat()
            val hShader = RuntimeShader(SYMMETRIC_PROGRESSIVE_BLUR_AGSL).apply {
                setFloatUniform("resolution", w, h)
                setFloatUniform("direction", 1f, 0f)
                setFloatUniform("maxRadius", maxBlurPx)
                setFloatUniform("clearHalfBand", clearHalfBand)
            }
            val vShader = RuntimeShader(SYMMETRIC_PROGRESSIVE_BLUR_AGSL).apply {
                setFloatUniform("resolution", w, h)
                setFloatUniform("direction", 0f, 1f)
                setFloatUniform("maxRadius", maxBlurPx)
                setFloatUniform("clearHalfBand", clearHalfBand)
            }
            val hEffect = AndroidRenderEffect.createRuntimeShaderEffect(hShader, "content")
            val vEffect = AndroidRenderEffect.createRuntimeShaderEffect(vShader, "content")
            AndroidRenderEffect.createChainEffect(vEffect, hEffect).asComposeRenderEffect()
        }
    }

    this
        .onSizeChanged { size ->
            if (size != containerSize) {
                containerSize = size
            }
        }
        .graphicsLayer {
            renderEffect = progressiveEffect
        }
}

/**
 * 两位数字独立分位滚动选择器（4 列时间选择器的单侧 2 列组件）：
 * - 十位列（如小时 0..2、分钟 0..5）可独立上下滑动；
 * - 个位列可独立滑动，且底层按完整范围（如小时 0..23、分钟 0..59）滚动并仅展示个位数字：
 *   跨过 09↔10、19↔20、23↔00、59↔00 时自动联动十位进位/借位，并同步触发十位的模糊替换；
 * - 每一列均保留上下候选行（配合外层对称渐进模糊）+ 中间行 Apple numericText 风格逐位模糊替换。
 */
@Composable
fun MiuixProgressiveNumberPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    range: IntRange = 0..59,
    visibleItemCount: Int = 5,
    wrapAround: Boolean = true,
    selectedTextColor: Color = MiuixTheme.colorScheme.onSurface,
    unselectedTextColor: Color = MiuixTheme.colorScheme.onSurfaceSecondary,
    textStyle: TextStyle = MiuixTheme.textStyles.title1,
    itemHeight: Dp = NumberPickerDefaults.ItemHeight,
    maxDigitTransitionBlur: Dp = 6.dp,
) {
    require(visibleItemCount % 2 == 1 && visibleItemCount >= 3) {
        "visibleItemCount must be odd and at least 3, but was $visibleItemCount"
    }
    require(range.first <= range.last && range.first >= 0 && range.last <= 99) {
        "range must be within 0..99 and non-empty, but was $range"
    }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val coercedValue = value.coerceIn(range)
    val itemCount = range.last - range.first + 1
    val minTens = range.first / 10
    val maxTens = range.last / 10
    val tensRange = minTens..maxTens
    val currentTens = (coercedValue / 10).coerceIn(tensRange)
    val currentOnes = (coercedValue % 10).coerceIn(0, 9)

    // 共享个位列的实时滚动状态（同步读取，零协程帧延迟、零组合期重组）
    val onesScrollState = remember { DigitWheelScrollState() }
    val tensScrollState = remember { DigitWheelScrollState() }

    val resolvedTextStyle = remember(textStyle) {
        val base = if (textStyle.fontWeight == null) {
            textStyle.copy(fontWeight = FontWeight.SemiBold)
        } else {
            textStyle
        }
        base.copy(fontFeatureSettings = "tnum")
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val digitWidth = remember(resolvedTextStyle, density) {
        val maxWidthPx = (0..9).maxOf { digit ->
            textMeasurer.measure(digit.toString(), style = resolvedTextStyle).size.width
        }
        with(density) { maxWidthPx.toDp() }
    }

    val displayValue = coercedValue.toString().padStart(2, '0')
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight * visibleItemCount)
            .semantics {
                contentDescription = "$displayValue, ${range.first} - ${range.last}"
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixProgressiveDigitPicker(
            value = currentTens,
            onValueChange = { newTens ->
                val targetOnesMin = if (newTens == minTens) range.first % 10 else 0
                val targetOnesMax = if (newTens == maxTens) range.last % 10 else 9
                val clampedOnes = currentOnes.coerceIn(targetOnesMin, targetOnesMax)
                val nextValue = (newTens * 10 + clampedOnes).coerceIn(range)
                if (nextValue != coercedValue) {
                    currentOnValueChange(nextValue)
                }
            },
            range = tensRange,
            digitTransform = { it.coerceIn(0, 9) },
            visibleItemCount = visibleItemCount,
            wrapAround = wrapAround && (tensRange.last - tensRange.first + 1) >= 3,
            enabled = enabled,
            selectedTextColor = selectedTextColor,
            unselectedTextColor = unselectedTextColor,
            textStyle = resolvedTextStyle,
            digitWidth = digitWidth,
            itemHeight = itemHeight,
            maxDigitTransitionBlur = maxDigitTransitionBlur,
            contentAlignment = Alignment.CenterEnd,
            scrollState = tensScrollState,
            externalCarryDigitsSource = {
                val onesOff = onesScrollState.totalOffset
                if (abs(onesOff) <= 0.0005f) {
                    null
                } else {
                    val baseOff = floor(onesOff).toInt()
                    val curIdx = coercedValue - range.first
                    val fromRaw = curIdx + baseOff
                    val toRaw = fromRaw + 1
                    val fromIdx = if (wrapAround) {
                        ((fromRaw % itemCount) + itemCount) % itemCount
                    } else {
                        fromRaw.coerceIn(0, itemCount - 1)
                    }
                    val toIdx = if (wrapAround) {
                        ((toRaw % itemCount) + itemCount) % itemCount
                    } else {
                        toRaw.coerceIn(0, itemCount - 1)
                    }
                    val fromTens = ((range.first + fromIdx) / 10).coerceIn(tensRange)
                    val toTens = ((range.first + toIdx) / 10).coerceIn(tensRange)
                    ExternalTensDigits(fromTens = fromTens, toTens = toTens)
                }
            },
            externalCarryProgressProvider = {
                val onesOff = onesScrollState.totalOffset
                (onesOff - floor(onesOff)).coerceIn(0f, 1f)
            },
            modifier = Modifier.weight(1f),
        )
        MiuixProgressiveDigitPicker(
            value = coercedValue,
            onValueChange = { nextFullValue ->
                val clamped = nextFullValue.coerceIn(range)
                if (clamped != coercedValue) {
                    currentOnValueChange(clamped)
                }
            },
            range = range,
            digitTransform = { (it % 10).coerceIn(0, 9) },
            visibleItemCount = visibleItemCount,
            wrapAround = wrapAround && itemCount >= 3,
            enabled = enabled,
            selectedTextColor = selectedTextColor,
            unselectedTextColor = unselectedTextColor,
            textStyle = resolvedTextStyle,
            digitWidth = digitWidth,
            itemHeight = itemHeight,
            maxDigitTransitionBlur = maxDigitTransitionBlur,
            contentAlignment = Alignment.CenterStart,
            scrollState = onesScrollState,
            modifier = Modifier.weight(1f),
        )
    }
}

private class DigitWheelScrollState {
    var dragOffset by mutableFloatStateOf(0f)
    val flingAnimatable = Animatable(0f)
    val totalOffset: Float
        get() = dragOffset + flingAnimatable.value
}

private data class ExternalTensDigits(
    val fromTens: Int,
    val toTens: Int,
)

/**
 * 独立单数字滚轮：保留上下候选行 + 中间行 Apple numericText 风格 Blur-Replace。
 */
@Composable
private fun MiuixProgressiveDigitPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    digitTransform: (Int) -> Int,
    visibleItemCount: Int,
    wrapAround: Boolean,
    enabled: Boolean,
    selectedTextColor: Color,
    unselectedTextColor: Color,
    textStyle: TextStyle,
    digitWidth: Dp,
    itemHeight: Dp,
    maxDigitTransitionBlur: Dp,
    contentAlignment: Alignment,
    scrollState: DigitWheelScrollState,
    externalCarryDigitsSource: (() -> ExternalTensDigits?)? = null,
    externalCarryProgressProvider: (() -> Float)? = null,
    modifier: Modifier = Modifier,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val itemCount = range.last - range.first + 1
    val coercedValue = value.coerceIn(range)
    val currentIndex = coercedValue - range.first
    val halfVisibleCount = visibleItemCount / 2
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val blurAllowed = rememberMiuixBlurAllowed()
    val initialItemHeightPx = with(density) { itemHeight.roundToPx() }
    val maxDigitBlurPx = with(density) { maxDigitTransitionBlur.toPx() }

    var isDragging by remember { mutableStateOf(false) }
    var isUserScrolling by remember { mutableStateOf(false) }
    var itemHeightPx by remember(itemHeight, density) { mutableIntStateOf(initialItemHeightPx) }

    LaunchedEffect(coercedValue, range) {
        if (!isDragging) {
            scrollState.dragOffset = 0f
            scrollState.flingAnimatable.snapTo(0f)
        }
    }

    val effectiveIndex by remember(currentIndex, itemCount, wrapAround, scrollState) {
        computedStateOf {
            val rawIndex = currentIndex + scrollState.totalOffset.fastRoundToInt()
            if (wrapAround) {
                ((rawIndex % itemCount) + itemCount) % itemCount
            } else {
                rawIndex.coerceIn(0, itemCount - 1)
            }
        }
    }

    var lastHapticIndex by remember(range) { mutableIntStateOf(currentIndex) }
    LaunchedEffect(range) {
        snapshotFlow { effectiveIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (index != lastHapticIndex) {
                    if (isUserScrolling) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    lastHapticIndex = index
                }
            }
    }

    val draggableState = rememberDraggableState { delta ->
        if (itemHeightPx > 0) {
            val newOffset = scrollState.dragOffset - delta / itemHeightPx
            scrollState.dragOffset = if (wrapAround) {
                newOffset
            } else {
                newOffset.coerceIn(
                    -(currentIndex.toFloat()),
                    (itemCount - 1 - currentIndex).toFloat(),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clipToBounds()
            .onSizeChanged { size ->
                val measured = size.height / visibleItemCount
                if (measured > 0 && measured != itemHeightPx) {
                    itemHeightPx = measured
                }
            }
            .then(
                if (enabled && itemCount > 1) {
                    Modifier.draggable(
                        orientation = Orientation.Vertical,
                        state = draggableState,
                        onDragStarted = {
                            scrollState.flingAnimatable.stop()
                            scrollState.dragOffset += scrollState.flingAnimatable.value
                            scrollState.flingAnimatable.snapTo(0f)
                            isDragging = true
                            isUserScrolling = true
                        },
                        onDragStopped = { velocity ->
                            isDragging = false
                            if (itemHeightPx > 0) {
                                val currentDragOffset = scrollState.dragOffset
                                scrollState.dragOffset = 0f
                                scrollState.flingAnimatable.snapTo(currentDragOffset)

                                val velocityInItems = -velocity / itemHeightPx
                                val decay = exponentialDecay<Float>(frictionMultiplier = 2f)
                                if (!wrapAround) {
                                    val min = -(currentIndex.toFloat())
                                    val max = (itemCount - 1 - currentIndex).toFloat()
                                    scrollState.flingAnimatable.updateBounds(min, max)
                                }
                                scrollState.flingAnimatable.animateDecay(velocityInItems, decay)
                                scrollState.flingAnimatable.updateBounds(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
                                val snappedTarget = scrollState.flingAnimatable.value.fastRoundToInt().toFloat()
                                scrollState.flingAnimatable.animateTo(
                                    targetValue = snappedTarget,
                                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f),
                                )
                                val offsetInt = scrollState.flingAnimatable.value.fastRoundToInt()
                                val newIndex = if (wrapAround) {
                                    ((currentIndex + offsetInt) % itemCount + itemCount) % itemCount
                                } else {
                                    (currentIndex + offsetInt).coerceIn(0, itemCount - 1)
                                }
                                val newValue = range.first + newIndex
                                if (newValue != coercedValue) {
                                    currentOnValueChange(newValue)
                                }
                                isUserScrolling = false
                                scrollState.flingAnimatable.snapTo(0f)
                            }
                        },
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = contentAlignment,
    ) {
        if (itemHeightPx > 0) {
            val roundedOffsetState = remember(scrollState) {
                computedStateOf { scrollState.totalOffset.fastRoundToInt() }
            }
            val roundedOffset by roundedOffsetState
            val baseOffsetState = remember(scrollState) {
                computedStateOf { floor(scrollState.totalOffset).toInt() }
            }
            val baseOffset by baseOffsetState
            // 仅在离散的 fromTens/toTens 变化时更新，连续 progress 全程留在绘制期读取（零每帧重组）
            val externalCarryDigitsState = remember(externalCarryDigitsSource, isUserScrolling) {
                computedStateOf {
                    if (!isUserScrolling && externalCarryDigitsSource != null) {
                        externalCarryDigitsSource()
                    } else {
                        null
                    }
                }
            }
            val externalCarryDigits by externalCarryDigitsState
            val halfSpan = halfVisibleCount + 0.5f
            val isCompactCyclic = wrapAround && itemCount < visibleItemCount
            val uniqueHalfLimit = if (isCompactCyclic) itemCount / 2f else halfSpan
            val centerTravelPx = itemHeightPx * 0.38f
            val blurHaloPadding = 8.dp

            Box(
                modifier = Modifier
                    .width(digitWidth + 6.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                // 1. 背景层：上下候选数字（中心 [0..0.84] 完全隐藏，[0.84..1.04] 平滑淡入，杜绝与中心层叠影）
                val activeCarry = externalCarryDigits
                val isNonWrapCarryJump = activeCarry != null &&
                    !wrapAround &&
                    activeCarry.fromTens != activeCarry.toTens &&
                    activeCarry.toTens != activeCarry.fromTens + 1

                val activeCenterIndex = if (activeCarry != null) {
                    (activeCarry.fromTens - range.first).coerceIn(0, itemCount - 1)
                } else {
                    currentIndex + roundedOffset
                }

                for (i in -halfVisibleCount - 1..halfVisibleCount + 1) {
                    key("candidate_$i") {
                        val rawItemIndex = activeCenterIndex + i
                        val itemIndex = if (wrapAround) {
                            ((rawItemIndex % itemCount) + itemCount) % itemCount
                        } else {
                            rawItemIndex
                        }
                        if (wrapAround || itemIndex in 0..<itemCount) {
                            val digitText = digitTransform(range.first + itemIndex).toString()
                            val textColor = remember(i, halfSpan, selectedTextColor, unselectedTextColor, scrollState) {
                                ColorProducer {
                                    val carry = externalCarryDigitsState.value
                                    val frac = when {
                                        carry == null -> scrollState.totalOffset - roundedOffsetState.value
                                        carry.fromTens == carry.toTens -> 0f
                                        !wrapAround && carry.toTens != carry.fromTens + 1 -> 0f
                                        else -> externalCarryProgressProvider?.invoke() ?: 0f
                                    }
                                    val distanceFromCenter = i.toFloat() - frac
                                    val normalizedDistance = (abs(distanceFromCenter) / halfSpan).coerceIn(0f, 1f)
                                    lerpColor(selectedTextColor, unselectedTextColor, normalizedDistance)
                                }
                            }

                            Text(
                                text = digitText,
                                color = textColor,
                                style = textStyle,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.graphicsLayer {
                                    val carry = externalCarryDigitsState.value
                                    val p = if (carry != null) {
                                        externalCarryProgressProvider?.invoke() ?: 0f
                                    } else {
                                        0f
                                    }
                                    val frac = when {
                                        carry == null -> scrollState.totalOffset - roundedOffsetState.value
                                        carry.fromTens == carry.toTens -> 0f
                                        !wrapAround && carry.toTens != carry.fromTens + 1 -> 0f
                                        else -> p
                                    }
                                    val distanceFromCenter = i.toFloat() - frac
                                    val absDist = abs(distanceFromCenter)
                                    val normalizedDistance = (absDist / halfSpan).coerceIn(0f, 1f)
                                    val baseAlpha = (1f - normalizedDistance) * (1f - normalizedDistance * 0.45f)
                                    // 中心避让区 [0..0.84] 彻底隐藏，与中心 Blur-Replace 错峰交接
                                    val centerWindowT = ((absDist - 0.84f) / 0.20f).coerceIn(0f, 1f)
                                    val centerClearance = centerWindowT * centerWindowT * (3f - 2f * centerWindowT)
                                    // 紧凑循环列（如小时十位 0/1/2）在 1.08..1.48 行处提前淡出，既保证上下都有衔接数字又绝不出现重复数字
                                    val outerUniqueFade = if (isCompactCyclic) {
                                        val fadeStart = uniqueHalfLimit - 0.42f
                                        val fadeEnd = uniqueHalfLimit - 0.02f
                                        val t = ((fadeEnd - absDist) / (fadeEnd - fadeStart)).coerceIn(0f, 1f)
                                        t * t * (3f - 2f * t)
                                    } else {
                                        1f
                                    }
                                    // 非循环跳回时候选行随进度柔和淡出，避免硬切
                                    val jumpFade = if (isNonWrapCarryJump) (1f - p).pow(1.4f) else 1f
                                    val finalAlpha = baseAlpha * centerClearance * outerUniqueFade * jumpFade
                                    this.alpha = if (finalAlpha <= 0.005f) 0f else finalAlpha
                                    val scale = 1f - 0.18f * normalizedDistance
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = distanceFromCenter * itemHeightPx
                                },
                            )
                        }
                    }
                }

                // 2. 中心选中层：Apple numericText 风格单数字 Blur-Replace
                if (activeCarry != null) {
                    CenterNumericBlurReplaceSlot(
                        fromDigit = activeCarry.fromTens,
                        toDigit = activeCarry.toTens,
                        fromValid = true,
                        toValid = true,
                        digitWidth = digitWidth,
                        blurHaloPadding = blurHaloPadding,
                        textColor = selectedTextColor,
                        textStyle = textStyle,
                        progressProvider = { externalCarryProgressProvider?.invoke() ?: 0f },
                        travelPx = centerTravelPx,
                        maxBlurPx = maxDigitBlurPx,
                        blurAllowed = blurAllowed,
                    )
                } else {
                    val fromRawCenter = currentIndex + baseOffset
                    val toRawCenter = fromRawCenter + 1
                    val fromCenterIdx = if (wrapAround) {
                        ((fromRawCenter % itemCount) + itemCount) % itemCount
                    } else {
                        fromRawCenter
                    }
                    val toCenterIdx = if (wrapAround) {
                        ((toRawCenter % itemCount) + itemCount) % itemCount
                    } else {
                        toRawCenter
                    }
                    val fromCenterValid = wrapAround || fromCenterIdx in 0..<itemCount
                    val toCenterValid = wrapAround || toCenterIdx in 0..<itemCount

                    if (fromCenterValid || toCenterValid) {
                        val fromDigit = digitTransform(range.first + fromCenterIdx.coerceIn(0, itemCount - 1))
                        val toDigit = digitTransform(range.first + toCenterIdx.coerceIn(0, itemCount - 1))

                        CenterNumericBlurReplaceSlot(
                            fromDigit = fromDigit,
                            toDigit = toDigit,
                            fromValid = fromCenterValid,
                            toValid = toCenterValid,
                            digitWidth = digitWidth,
                            blurHaloPadding = blurHaloPadding,
                            textColor = selectedTextColor,
                            textStyle = textStyle,
                            progressProvider = { (scrollState.totalOffset - baseOffsetState.value).coerceIn(0f, 1f) },
                            travelPx = centerTravelPx,
                            maxBlurPx = maxDigitBlurPx,
                            blurAllowed = blurAllowed,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterNumericBlurReplaceSlot(
    fromDigit: Int,
    toDigit: Int,
    fromValid: Boolean,
    toValid: Boolean,
    digitWidth: Dp,
    blurHaloPadding: Dp,
    textColor: Color,
    textStyle: TextStyle,
    progressProvider: () -> Float,
    travelPx: Float,
    maxBlurPx: Float,
    blurAllowed: Boolean,
) {
    Box(
        modifier = Modifier.width(digitWidth),
        contentAlignment = Alignment.Center,
    ) {
        if (fromValid && toValid && fromDigit == toDigit) {
            Text(
                text = fromDigit.toString(),
                color = textColor,
                style = textStyle,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            val paddedWidth = digitWidth + blurHaloPadding * 2
            if (fromValid) {
                Box(
                    modifier = Modifier
                        .requiredWidth(paddedWidth)
                        .graphicsLayer {
                            val p = progressProvider()
                            val exitT = (p / 0.78f).coerceIn(0f, 1f)
                            val a = (1f - exitT).pow(1.6f)
                            alpha = if (a <= 0.005f) 0f else a
                            translationY = -exitT * travelPx
                            val s = lerpFloat(1f, 0.84f, exitT)
                            scaleX = s
                            scaleY = s
                            val blurPx = maxBlurPx * exitT.pow(1.15f)
                            renderEffect = if (blurAllowed && a > 0.005f && blurPx >= 0.5f) {
                                BlurEffect(blurPx * 0.85f, blurPx, TileMode.Decal)
                            } else {
                                null
                            }
                        }
                        .padding(blurHaloPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = fromDigit.toString(),
                        color = textColor,
                        style = textStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (toValid) {
                Box(
                    modifier = Modifier
                        .requiredWidth(paddedWidth)
                        .graphicsLayer {
                            val p = progressProvider()
                            val enterT = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
                            val inv = 1f - enterT
                            val a = enterT.pow(0.85f)
                            alpha = if (a <= 0.005f) 0f else a
                            translationY = inv * travelPx
                            val s = lerpFloat(1f, 0.84f, inv)
                            scaleX = s
                            scaleY = s
                            val blurPx = maxBlurPx * inv.pow(1.55f)
                            renderEffect = if (blurAllowed && a > 0.005f && blurPx >= 0.5f) {
                                BlurEffect(blurPx * 0.85f, blurPx, TileMode.Decal)
                            } else {
                                null
                            }
                        }
                        .padding(blurHaloPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = toDigit.toString(),
                        color = textColor,
                        style = textStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
