package com.Badnng.moe.ui.miuix

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.Badnng.moe.ui.LocalIsMiuixUi
import com.Badnng.moe.ui.component.BlurState
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlurEffect
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.blur.textureBlurEffect
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

@Composable
fun rememberMiuixStyle(): Boolean {
    val providedStyle = LocalIsMiuixUi.current
    if (providedStyle != null) return providedStyle

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var uiStyle by remember { mutableStateOf(prefs.getString("ui_style", "miuix") ?: "miuix") }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == "ui_style") uiStyle = p.getString(key, "miuix") ?: "miuix"
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return uiStyle == "miuix"
}

@Composable
fun rememberMiuixBackdrop(): LayerBackdrop? {
    return rememberAllowedMiuixBackdrop(rememberMiuixBlurAllowed())
}

@Composable
fun rememberMiuixIconColorMixingBackdrop(): LayerBackdrop? {
    return rememberAllowedMiuixBackdrop(rememberMiuixIconColorMixingAllowed())
}

@Composable
private fun rememberAllowedMiuixBackdrop(allowed: Boolean): LayerBackdrop? {
    if (!allowed || !isRenderEffectSupported() || !isRuntimeShaderSupported()) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
}

/**
 * 无模糊降级用的空 [Backdrop]，供 `GlassSegmentedTabRow` 等非空参数组件在模糊关闭时占位。
 * 配合 `surfaceAlpha = 0f` 使用，不会绘制任何背景采样内容。
 */
val EmptyMiuixBackdrop: Backdrop = object : Backdrop {
    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) = Unit
}

/**
 * 整页背景采样层，供 `GlassDialog`、`GlassBottomSheet`、`GlassDropdownPreference`、
 * `GlassIconDropdownMenu` 等浮层组件采样页面内容。
 */
val LocalPageBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 为整页提供透明宿主 [Scaffold]（承载 `MiuixPopupHost`）与隔离的整页采样层 [LocalPageBackdrop]。
 * `layerBackdrop` 必须挂在内层 [Box] 而非外层 [Scaffold]，避免弹窗把自己录进采样层造成递归渲染。
 */
@Composable
fun MiuixPageBackdropBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pageBackdrop = rememberMiuixBackdrop()
    CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier,
                        ),
                ) {
                    content()
                }
                // 遮罩必须是采样内容层的兄弟节点，避免把遮罩自身录进 layerBackdrop 造成递归渲染。
                MiuixPageScrim(backdrop = pageBackdrop)
            }
        }
    }
}

/**
 * 页面级遮罩。父级 [MiuixPageBackdropBox] 只把它作为兄弟节点挂载，不读取逐帧进度；
 * 进度只在这里通过 [MiuixModalScrim] 的 lambda 暴露给 Draw 阶段。
 */
@Composable
private fun MiuixPageScrim(backdrop: LayerBackdrop?) {
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { BlurState.progress.floatValue.coerceIn(0f, 1f) }
            .collectLatest { rawProgress ->
                if (rawProgress <= 0.003f) {
                    if (animatedProgress.value > 0.003f) {
                        // BottomSheet 退出卸载瞬间（onDetach 清零）或完全滑出屏幕时，
                        // 给残余模糊、半透明暗幕与背景缩放补一段平滑收尾淡出，避免硬切消失。
                        val durationMs = (120 + (animatedProgress.value * 120f).roundToInt())
                            .coerceIn(120, 200)
                        animatedProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = durationMs,
                                easing = FastOutSlowInEasing,
                            ),
                        )
                    } else {
                        animatedProgress.snapTo(0f)
                    }
                } else {
                    // 弹窗在屏内展开、拖拽、回弹期间保持 1:1 零延迟跟手
                    animatedProgress.snapTo(rawProgress)
                }
            }
    }
    val progress = remember { { animatedProgress.value.coerceIn(0f, 1f) } }
    MiuixModalScrim(
        backdrop = backdrop,
        progress = progress,
    )
}

/**
 * [collapseProgress] 从展开时的 0 变到完全收起时的 1，仅在绘制阶段读取。
 * 不提供折叠进度的固定顶栏保持正常亮度。
 */
@Composable
fun MiuixBlurredBar(
    backdrop: LayerBackdrop?,
    blurEnabled: Boolean,
    progressive: Boolean = true,
    blurRadius: Float = if (progressive) 18f else 20f,
    blendAlpha: Float = if (progressive) 0.14f else 0.8f,
    featherHeight: Dp = 36.dp,
    collapseProgress: () -> Float = { 0f },
    content: @Composable () -> Unit,
) {
    val lowEndDevice = rememberMiuixDevicePerformanceTier() == MiuixDevicePerformanceTier.Low
    val activeBackdrop = if (blurEnabled && !lowEndDevice) backdrop else null
    val blurModifier = if (activeBackdrop != null) {
        if (progressive) {
            // miuix-blur 按像素半径选择采样倍率：限制上限到 52px，
            // 避免高密度屏进入过高降采样倍率导致小字号文字在模糊过渡区出现采样伪影。
            val maxRadius = minOf(18f, 52f / LocalDensity.current.density)
            val colorScheme = MiuixTheme.colorScheme
            val isLightSurface = colorScheme.surface.luminance() >= 0.5f
            val veilColor = colorScheme.surface
            val dimColor = if (isLightSurface) colorScheme.onSurface else colorScheme.surface
            val gradient = remember {
                ProgressiveBlur.Top.copy(
                    startFraction = 0.08f,
                    endFraction = 1f,
                    curve = 0.72f,
                )
            }
            Modifier
                .fillMaxWidth()
                .drawBackdrop(
                    backdrop = activeBackdrop,
                    shape = { RectangleShape },
                    // 与 effects 共用渐变，保留库的全分辨率清晰端采样。
                    progressiveGradient = gradient,
                    effects = {
                        // 浅色保留白色半透明薄雾保证文字可读性，收起时不再降为 0。
                        val collapsed = collapseProgress().coerceIn(0f, 1f)
                        val baseBlendColors = if (isLightSurface) {
                            listOf(
                                BlendColorEntry(
                                    color = colorScheme.surface.copy(alpha = 0.46f - 0.08f * collapsed),
                                ),
                                BlendColorEntry(
                                    color = dimColor.copy(alpha = (blendAlpha * 0.25f).coerceIn(0f, 0.05f) * collapsed),
                                    mode = BlurBlendMode.Multiply,
                                ),
                            )
                        } else {
                            listOf(
                                BlendColorEntry(
                                    color = colorScheme.surface.copy(alpha = 0.54f - 0.16f * collapsed),
                                ),
                                BlendColorEntry(
                                    color = dimColor.copy(alpha = blendAlpha.coerceIn(0f, 1f) * collapsed),
                                    mode = BlurBlendMode.Multiply,
                                ),
                            )
                        }
                        progressiveTextureBlurEffect(
                            blurRadiusX = blurRadius.coerceIn(0f, maxRadius),
                            gradient = gradient,
                            noiseCoefficient = 0f,
                            colors = BlurColors(
                                blendColors = baseBlendColors,
                            ),
                        )
                    },
                )
                .drawWithCache {
                    // 浅色叠加柔和的白色半透明纵向渐变，深色叠加主题底色渐变，
                    // 拖尾区平滑淡出到完全透明，强化渐进过渡观感与文字可读性。
                    val topAlpha = if (isLightSurface) 0.44f else 0.36f
                    val veilBrush = Brush.verticalGradient(
                        0f to veilColor.copy(alpha = topAlpha),
                        0.34f to veilColor.copy(alpha = topAlpha * 0.86f),
                        0.64f to veilColor.copy(alpha = topAlpha * 0.48f),
                        0.85f to veilColor.copy(alpha = topAlpha * 0.15f),
                        1f to Color.Transparent,
                        endY = size.height,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = veilBrush)
                    }
                }
        } else {
            Modifier
                .fillMaxWidth()
                .textureBlur(
                    backdrop = activeBackdrop,
                    shape = RectangleShape,
                    blurRadius = blurRadius,
                    colors = BlurDefaults.blurColors(
                        blendColors = listOf(
                            BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(blendAlpha)),
                        ),
                    ),
                )
        }
    } else if (lowEndDevice) {
        val colorScheme = MiuixTheme.colorScheme
        val surfaceColor = colorScheme.surface
        val dimColor = if (surfaceColor.luminance() < 0.5f) surfaceColor else colorScheme.onSurface
        Modifier
            .fillMaxWidth()
            .drawWithCache {
                // 低档只绘制主题色透明度渐变，不录制、采样背景，也不创建模糊效果。
                fun overlayGradient(color: Color) = Brush.verticalGradient(
                    0f to color.copy(alpha = 0.96f),
                    0.15f to color.copy(alpha = 0.94f),
                    0.5f to color.copy(alpha = 0.86f),
                    0.72f to color.copy(alpha = 0.55f),
                    0.9f to color.copy(alpha = 0.12f),
                    1f to color.copy(alpha = 0f),
                    endY = size.height,
                )
                val surfaceGradient = overlayGradient(surfaceColor)
                val dimGradient = overlayGradient(dimColor)
                onDrawBehind {
                    drawRect(surfaceGradient)
                    // 收起时只叠一层浅灰色，进度留在绘制阶段读取。
                    val dimAlpha = blendAlpha.coerceIn(0f, 0.1f) * collapseProgress().coerceIn(0f, 1f)
                    if (dimAlpha > 0f) drawRect(dimGradient, alpha = dimAlpha)
                }
            }
    } else {
        // 系统关闭模糊等其他情况仍由外层提供完整表面，覆盖顶栏和 TabRow。
        Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if ((activeBackdrop != null && progressive) || lowEndDevice) {
                        // 只延长背景的绘制范围，顶栏测量高度、列表顶距和点击区域保持原样。
                        // 在测量阶段跟随折叠高度，不把逐帧尺寸写回组合状态。
                        Modifier.layout { measurable, constraints ->
                            val featherPx = featherHeight.roundToPx().coerceAtLeast(0)
                            val placeable = measurable.measure(constraints.offset(vertical = featherPx))
                            layout(placeable.width, placeable.height - featherPx) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(blurModifier),
        )
        CompositionLocalProvider(
            LocalMiuixTopBarBackdrop provides activeBackdrop,
            LocalMiuixTopBarCollapseProgress provides collapseProgress,
        ) {
            content()
        }
    }
}

/**
 * Miuix 弹层共用的全屏背景。设备允许时使用 Backdrop 模糊；低性能设备或平台不支持
 * RenderEffect 时使用灰色半透明遮罩，避免每个页面各自维护一套降级逻辑。
 *
 * [progress] 只在组合期读取布尔门控，所有连续值都在 Draw 阶段读取，拖拽期间不会驱动
 * 宿主或本组件逐帧重组。
 */
@Composable
fun MiuixModalScrim(
    backdrop: LayerBackdrop?,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    applyBackdropScale: Boolean = true,
) {
    val visible by remember(progress) { computedStateOf { progress() > 0.003f } }
    if (!visible) return

    // 主题色只随主题变化，组合期读取安全；进度相关的亮度、饱和度与透明度全部下沉 Draw 期。
    val isDarkTheme = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val baseBrightness = if (isDarkTheme) -0.05f else -0.06f
    val tintAlpha = if (isDarkTheme) 0.34f else 0.22f
    val backdropSurfaceColor = MiuixTheme.colorScheme.surface

    if (backdrop != null) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        onDrawBackdrop = { drawBackdrop ->
                            // 底层真实页面保持 1:1 不缩放，只在模糊采样层做向中心微缩（1.0 -> 0.94），
                            // 外沿先铺满页面 surface 底色后再进模糊管线，彻底无黑边且保留 HyperOS 景深缩放感
                            val p = progress().coerceIn(0f, 1f)
                            val blurScale = if (applyBackdropScale) 1f - 0.06f * p else 1f
                            drawRect(backdropSurfaceColor)
                            scale(scaleX = blurScale, scaleY = blurScale) {
                                drawBackdrop()
                            }
                        },
                        effects = {
                            val p = progress().coerceIn(0f, 1f)
                            val blurCurve = Math.pow(p.toDouble(), 0.92).toFloat()
                            val r = 36f * blurCurve
                            textureBlurEffect(
                                blurRadiusX = r,
                                blurRadiusY = r,
                                colors = BlurColors(
                                    brightness = baseBrightness * blurCurve,
                                    contrast = 1f + 0.10f * blurCurve,
                                    saturation = 1f + 0.05f * blurCurve,
                                ),
                            )
                        },
                    )
                    .graphicsLayer {
                        alpha = (progress().coerceIn(0f, 1f) / 0.06f).coerceIn(0f, 1f)
                    },
            )
            // 半透明颜色覆盖层绘制在模糊层之上，避免纯模糊过于通透
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = progress().coerceIn(0f, 1f)
                        val scrimCurve = Math.pow(p.toDouble(), 0.55).toFloat() *
                            (p / 0.06f).coerceIn(0f, 1f)
                        drawRect(Color.Black, alpha = tintAlpha * scrimCurve)
                    },
            )
        }
    } else {
        val fallbackAlpha = if (isDarkTheme) 0.34f else 0.26f
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawBehind {
                    val p = progress().coerceIn(0f, 1f)
                    val scrimCurve = Math.pow(p.toDouble(), 0.55).toFloat() *
                        (p / 0.06f).coerceIn(0f, 1f)
                    drawRect(Color(0xFF5A5A5A), alpha = fallbackAlpha * scrimCurve)
                },
        )
    }
}

/**
 * 统一的 Miuix 无限旋转加载指示器。显式传入 `size`/`strokeWidth`/`orbitingDotSize`，
 * 避免仅传 `Modifier.size(...)` 时外框放大但圆环与圆点仍按默认尺寸绘制导致比例失调。
 */
@Composable
fun MiuixLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    strokeWidth: Dp = 2.8.dp,
    orbitingDotSize: Dp = 4.5.dp,
    color: Color = MiuixTheme.colorScheme.primary,
) {
    InfiniteProgressIndicator(
        modifier = modifier,
        color = color,
        size = size,
        strokeWidth = strokeWidth,
        orbitingDotSize = orbitingDotSize,
    )
}

/**
 * 为 `AnimatedVisibility` 或 `graphicsLayer { alpha = ... }` 等会产生离屏合成裁切层的过渡动画
 * 预留四周阴影外扩空间：外层向父级报告未扩展的原始尺寸，内层对内容重新回缩 [clearance] 内边距，
 * 保证圆形与胶囊阴影在 `0 < alpha < 1` 过渡期间不会被裁成圆方或正方形。
 */
fun Modifier.unclippedShadowBounds(clearance: Dp = 28.dp): Modifier =
    this.layout { measurable, constraints ->
        val padPx = clearance.roundToPx()
        val expandedConstraints = constraints.offset(
            horizontal = padPx * 2,
            vertical = padPx * 2,
        )
        val placeable = measurable.measure(expandedConstraints)
        val width = (placeable.width - padPx * 2).coerceAtLeast(0)
        val height = (placeable.height - padPx * 2).coerceAtLeast(0)
        layout(width, height) {
            placeable.placeRelative(-padPx, -padPx)
        }
    }

@Composable
fun ShadowSafeAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition,
    exit: ExitTransition,
    clearance: Dp = 28.dp,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    Box(modifier = modifier.unclippedShadowBounds(clearance)) {
        AnimatedVisibility(
            visible = visible,
            enter = enter,
            exit = exit,
        ) {
            Box(modifier = Modifier.padding(clearance)) {
                content()
            }
        }
    }
}

@Composable
fun MiuixTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    expandedTitleTopPadding: Dp = 0.dp,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    MiuixTopBarButtonOverlay {
        MiuixTopBarContent(
            title = title,
            scrollBehavior = scrollBehavior,
            modifier = modifier,
            color = color,
            expandedTitleTopPadding = expandedTitleTopPadding,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

@Composable
private fun MiuixTopBarContent(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier,
    color: Color,
    expandedTitleTopPadding: Dp,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    if (expandedTitleTopPadding <= 0.dp) {
        TopAppBar(
            title = title,
            modifier = modifier,
            color = color,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
        )
        return
    }

    val extraTitleSpace = remember(scrollBehavior, expandedTitleTopPadding) {
        { expandedTitleTopPadding * (1f - scrollBehavior.state.collapsedFraction.coerceIn(0f, 1f)) }
    }
    Box(modifier.fillMaxWidth()) {
        // TopAppBar 未开放大标题顶部间距。保留原标题的测量、折叠和无障碍语义，
        // 只把可见的大标题下移；bottomContent 同步占位，让 Scaffold 带动正文下移。
        TopAppBar(
            title = title,
            color = color,
            largeTitleColor = Color.Transparent,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = {
                Spacer(
                    Modifier.layout { measurable, constraints ->
                        val height = extraTitleSpace().roundToPx()
                            .coerceIn(constraints.minHeight, constraints.maxHeight)
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = height, maxHeight = height),
                        )
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    },
                )
            },
        )
        Box(
            Modifier
                .matchParentSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                .padding(horizontal = TopAppBarDefaults.TitlePadding),
        ) {
            Text(
                text = title,
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = MiuixTheme.textStyles.title1.fontSize,
                fontWeight = FontWeight.Normal,
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .offset {
                        IntOffset(
                            x = 0,
                            y = TopAppBarDefaults.CollapsedHeight.roundToPx() +
                                scrollBehavior.state.heightOffset.roundToInt() +
                                extraTitleSpace().roundToPx(),
                        )
                    }
                    .graphicsLayer {
                        alpha = 1f - (scrollBehavior.state.collapsedFraction * 3f).coerceIn(0f, 1f)
                    },
            )
        }
    }
}

fun Modifier.miuixScrollModifiers(
    scrollBehavior: ScrollBehavior,
): Modifier = this
    .scrollEndHaptic()
    .overScrollVertical()
    .nestedScroll(scrollBehavior.nestedScrollConnection)
    .fillMaxHeight()

@Composable
fun MiuixPageContainer(
    backdrop: LayerBackdrop?,
    lazyListState: LazyListState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    content: LazyListScope.() -> Unit,
) {
    Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.miuixScrollModifiers(scrollBehavior),
            contentPadding = contentPadding,
        ) {
            content()
        }
        VerticalScrollBar(
            adapter = rememberScrollBarAdapter(lazyListState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            trackPadding = contentPadding,
        )
    }
}

/**
 * 设置二级页共用的懒加载容器。每个 [sections] 元素对应一个独立 Lazy item，
 * 只拆页面区块，不拆区块内部的 Miuix Card。
 */
@Composable
fun MiuixSettingsLazyColumn(
    sections: List<@Composable () -> Unit>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        sections.forEachIndexed { index, section ->
            item(key = index) { section() }
        }
    }
}
