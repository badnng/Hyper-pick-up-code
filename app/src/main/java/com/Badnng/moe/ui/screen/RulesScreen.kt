package com.Badnng.moe.ui.screen

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.component.Md3eNavigationRailExpandButton
import com.Badnng.moe.ui.component.SimpleRuleCenterContent
import com.Badnng.moe.ui.component.SimpleRuleCenterPage
import com.Badnng.moe.ui.component.SimpleRuleCenterState
import com.Badnng.moe.ui.component.rememberSimpleRuleCenterState
import com.Badnng.moe.ui.theme.rememberExpressiveEffectsSpec
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RulesScreen(
    modifier: Modifier = Modifier,
    onExpandNavigationRail: (() -> Unit)? = null,
    onSubPageChange: (Boolean) -> Unit = {},
    onShowMenu: ((position: androidx.compose.ui.geometry.Offset, rename: (() -> Unit)?, delete: (() -> Unit)?, export: (() -> Unit)?) -> Unit)? = null,
    onDismissMenu: (() -> Unit)? = null,
) {
    val state = rememberSimpleRuleCenterState()
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val rootScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val subPageScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    // 标题由页面内容在同一份状态中决定；规则包加载前显示通用标题。
    val isSubPage = state.canGoBack
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var predictiveBackEnabled by remember {
        mutableStateOf(prefs.getBoolean("predictive_back_enabled", true))
    }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isPredictiveBackInProgress by remember { mutableStateOf(false) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "predictive_back_enabled") {
                predictiveBackEnabled = prefs.getBoolean(key, true)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val backProgressProvider: () -> Float = { backProgress }
    val backSwipeEdgeProvider: () -> Int = { backSwipeEdge }
    val predictiveBorderColor = MaterialTheme.colorScheme.outlineVariant

    PredictiveBackHandler(
        enabled = predictiveBackEnabled && isSubPage,
    ) { backEvent: Flow<BackEventCompat> ->
        isPredictiveBackInProgress = true
        try {
            backEvent.collect { event ->
                backProgress = event.progress
                backSwipeEdge = event.swipeEdge
            }
            state.back()
        } catch (e: CancellationException) {
            // 手势取消时保持原状态，不做返回
        } finally {
            isPredictiveBackInProgress = false
            backProgress = 0f
        }
    }

    BackHandler(enabled = !predictiveBackEnabled && isSubPage) { state.back() }
    SideEffect(isSubPage) { onSubPageChange(isSubPage) }
    DisposableEffect(Unit) {
        onDispose { onSubPageChange(false) }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(rootScrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                MediumFlexibleTopAppBar(
                    title = {
                        Text(
                            text = if (isSubPage) state.title else "规则",
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                        )
                    },
                    navigationIcon = {
                        if (isSubPage) {
                            IconButton(onClick = { performHaptic(); state.back() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                            }
                        } else {
                            onExpandNavigationRail?.let { Md3eNavigationRailExpandButton(onClick = it) }
                        }
                    },
                    scrollBehavior = rootScrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            },
        ) { innerPadding ->
            SimpleRuleCenterContent(
                state = state,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = navigationBarBottom + 112.dp,
                ),
                isMiuix = false,
                modifier = Modifier.fillMaxSize(),
                onBackPage = { state.back() },
                pageOverride = if (isSubPage) SimpleRuleCenterPage.Root else null,
            )
        }

        AnimatedVisibility(
            visible = isSubPage,
            enter = slideInHorizontally(
                animationSpec = spatialOffsetSpec,
            ) { it } + fadeIn(animationSpec = effectsFloatSpec),
            exit = slideOutHorizontally(
                animationSpec = spatialOffsetSpec,
            ) { it } + fadeOut(animationSpec = effectsFloatSpec),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val progress = backProgressProvider()
                        val scale = if (isPredictiveBackInProgress) 1f - progress * 0.08f else 1f
                        scaleX = scale
                        scaleY = scale
                        translationX = if (isPredictiveBackInProgress) {
                            val multiplier = if (backSwipeEdgeProvider() == BackEventCompat.EDGE_LEFT) 1f else -1f
                            progress * 100f * multiplier
                        } else {
                            0f
                        }
                        shape = RoundedCornerShape(
                            (if (isPredictiveBackInProgress) progress * 32f else 0f).dp,
                        )
                        clip = true
                    }
                    .drawWithContent {
                        drawContent()
                        if (isPredictiveBackInProgress) {
                            val progress = backProgressProvider()
                            if (progress > 0f) {
                                val strokeWidth = 1.dp.toPx()
                                val radius = (progress * 32).dp.toPx()
                                drawRoundRect(
                                    color = predictiveBorderColor.copy(alpha = progress),
                                    topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                                    size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                    cornerRadius = CornerRadius(
                                        (radius - strokeWidth / 2f).coerceAtLeast(0f),
                                    ),
                                    style = Stroke(strokeWidth),
                                )
                            }
                        }
                    }
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(subPageScrollBehavior.nestedScrollConnection),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        MediumFlexibleTopAppBar(
                            title = { Text(state.title) },
                            navigationIcon = {
                                IconButton(onClick = { performHaptic(); state.back() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                                }
                            },
                            scrollBehavior = subPageScrollBehavior,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        )
                    },
                ) { innerPadding ->
                    AnimatedContent(
                        targetState = state.stack.size to state.page,
                        transitionSpec = {
                            val forward = targetState.first > initialState.first
                            if (forward) {
                                (slideInHorizontally(spatialOffsetSpec) { it } + fadeIn(effectsFloatSpec)) togetherWith
                                    (slideOutHorizontally(spatialOffsetSpec) { -it / 4 } + fadeOut(effectsFloatSpec))
                            } else {
                                (slideInHorizontally(spatialOffsetSpec) { -it / 4 } + fadeIn(effectsFloatSpec)) togetherWith
                                    (slideOutHorizontally(spatialOffsetSpec) { it } + fadeOut(effectsFloatSpec))
                            }
                        },
                        label = "md3eRuleSubPage",
                    ) { (_, page) ->
                        val subPageBottomInset = WindowInsets.navigationBars
                            .exclude(WindowInsets.ime)
                            .asPaddingValues()
                            .calculateBottomPadding()
                        SimpleRuleCenterContent(
                            state = state,
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding() + 8.dp,
                                bottom = subPageBottomInset + 32.dp,
                            ),
                            isMiuix = false,
                            modifier = Modifier.fillMaxSize(),
                            onBackPage = { state.back() },
                            pageOverride = page,
                        )
                    }
                }
            }
        }
    }
}
