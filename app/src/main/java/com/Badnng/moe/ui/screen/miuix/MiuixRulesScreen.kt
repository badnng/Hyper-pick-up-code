package com.Badnng.moe.ui.screen.miuix

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.component.SimpleRuleCenterContent
import com.Badnng.moe.ui.component.SimpleRuleCenterPage
import com.Badnng.moe.ui.component.rememberSimpleRuleCenterState
import com.Badnng.moe.ui.miuix.MiuixBlurredBar
import com.Badnng.moe.ui.miuix.MiuixTopBar
import com.Badnng.moe.ui.miuix.miuixScrollModifiers
import com.Badnng.moe.ui.miuix.rememberMiuixBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop

@Composable
fun MiuixRulesScreen(
    bottomLayoutInfo: MiuixHomeBottomLayoutInfo,
    onExpandNavigationRail: (() -> Unit)? = null,
    onNavigateToSubPage: (SimpleRuleCenterPage) -> Unit = {},
    onShowMenu: ((position: androidx.compose.ui.geometry.Offset, rename: (() -> Unit)?, delete: (() -> Unit)?, export: (() -> Unit)?) -> Unit)? = null,
    onModalVisibilityChange: (Boolean) -> Unit = {},
) {
    val state = rememberSimpleRuleCenterState()
    val backdrop = rememberMiuixBackdrop()
    val scrollBehavior = MiuixScrollBehavior()

    DisposableEffect(Unit) {
        onModalVisibilityChange(false)
        onDispose { onModalVisibilityChange(false) }
    }

    val navigationRailActive = com.Badnng.moe.ui.miuix.LocalMiuixNavigationRailActive.current
    val railTitleAlpha = com.Badnng.moe.ui.miuix.LocalMiuixTopBarTitleAlpha.current

    Scaffold(
        topBar = {
            MiuixBlurredBar(
                backdrop = backdrop,
                blurEnabled = backdrop != null,
                collapseProgress = { scrollBehavior.state.collapsedFraction },
            ) {
                if (navigationRailActive) {
                    top.yukonga.miuix.kmp.glass.GlassTopAppBar(
                        title = "规则",
                        expandable = false,
                        progressiveBlur = false,
                        backdrop = null,
                        scrollBehavior = scrollBehavior,
                        titleAlpha = railTitleAlpha,
                        backgroundAlpha = { 0f },
                    )
                } else {
                    com.Badnng.moe.ui.miuix.MiuixTopBarButtonOverlay {
                        TopAppBar(
                            title = "规则",
                            color = Color.Transparent,
                            scrollBehavior = scrollBehavior,
                            centerObstructionStart = com.Badnng.moe.ui.miuix.LocalMiuixTopBarCenterObstructionStart.current,
                            navigationIcon = {
                                onExpandNavigationRail?.let { MiuixNavigationRailExpandButton(onClick = it) }
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        SimpleRuleCenterContent(
            state = state,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = bottomLayoutInfo.pageContentBottomPadding,
            ),
            isMiuix = true,
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .miuixScrollModifiers(scrollBehavior),
            onOpenPage = onNavigateToSubPage,
        )
    }
}

@Composable
fun MiuixRuleSubPageScreen(
    page: SimpleRuleCenterPage,
    supportingPane: Boolean = false,
    onBack: () -> Unit,
    onNavigate: (SimpleRuleCenterPage) -> Unit,
    onReplace: (SimpleRuleCenterPage) -> Unit,
) {
    val state = rememberSimpleRuleCenterState(page)
    val backdrop = rememberMiuixBackdrop()
    val scrollBehavior = MiuixScrollBehavior()
    val blurEnabled = backdrop != null

    Scaffold(
        topBar = {
            MiuixBlurredBar(
                backdrop = backdrop,
                blurEnabled = blurEnabled,
                collapseProgress = { scrollBehavior.state.collapsedFraction },
            ) {
                MiuixTopBar(
                    title = state.title,
                    color = Color.Transparent,
                    scrollBehavior = scrollBehavior,
                    expandedTitleTopPadding = if (supportingPane) 0.dp else 12.dp,
                    navigationIcon = {
                        LocalAppUi.current.topBarBackButton(onBack, supportingPane)
                    },
                )
            }
        },
    ) { innerPadding ->
        val navigationBarPadding = WindowInsets.navigationBars
            .exclude(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
        SimpleRuleCenterContent(
            state = state,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = navigationBarPadding + 24.dp,
            ),
            isMiuix = true,
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .miuixScrollModifiers(scrollBehavior),
            onOpenPage = onNavigate,
            onReplacePage = onReplace,
            onBackPage = onBack,
        )
    }
}
