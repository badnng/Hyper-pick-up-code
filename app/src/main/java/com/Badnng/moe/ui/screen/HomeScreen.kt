package com.Badnng.moe.ui.screen

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.view.accessibility.AccessibilityManager
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Home as OutlinedHome
import androidx.compose.material.icons.outlined.Info as OutlinedInfo
import androidx.compose.material.icons.outlined.Settings as OutlinedSettings
import androidx.compose.material.icons.outlined.Tune as OutlinedTune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Badnng.moe.activity.MainActivity
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.ui.component.AddOrderBottomSheet
import com.Badnng.moe.ui.theme.Md3eWindowWidthClass
import com.Badnng.moe.ui.theme.rememberExpressiveEffectsSpec
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import com.Badnng.moe.ui.theme.rememberMd3eWindowWidthClass
import com.Badnng.moe.viewmodel.OrderViewModel
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.launch
import com.Badnng.moe.ui.screen.settings.SettingsScreen
import com.Badnng.moe.ui.screen.settings.SettingsPage
import com.Badnng.moe.ui.screen.settings.SubPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

/**
 * 辅助函数：支持 rememberSaveable 的 PagerState
 * 确保折叠屏展开/折叠时页面状态不丢失
 */
@Composable
fun rememberSaveablePagerState(pageCount: () -> Int): PagerState {
    val currentPage = rememberSaveable { mutableIntStateOf(0) }
    val latestPageCount by rememberUpdatedState(pageCount)
    val pagerState = remember {
        PagerState(
            currentPage = currentPage.value,
            pageCount = { latestPageCount() },
        )
    }

    // 首次加载时从保存的状态恢复页面位置
    LaunchedEffect(Unit) {
        if (pagerState.currentPage != currentPage.value) {
            pagerState.scrollToPage(currentPage.value, 0f)
        }
    }

    // 只保存已经停稳的页面。窗口失焦可能中断拖动，currentPage 此时只是临时页，
    // 若直接保存会在恢复窗口时跳到相邻页面。
    LaunchedEffect(pagerState.settledPage) {
        if (currentPage.value != pagerState.settledPage) {
            currentPage.intValue = pagerState.settledPage
        }
    }

    return pagerState
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    intentToProcess: Intent? = null
) {
    val isMiuix = com.Badnng.moe.ui.miuix.rememberMiuixStyle()
    val pagerState = rememberSaveablePagerState(pageCount = { 4 })

    if (isMiuix) {
        com.Badnng.moe.ui.screen.miuix.MiuixHomeScreen(
            modifier = modifier,
            intentToProcess = intentToProcess,
            pagerState = pagerState
        )
        return
    }
    val coroutineScope = rememberCoroutineScope()
    var showBottomSheet by rememberSaveable { mutableStateOf(false) }
    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var homeReselectTrigger by remember { mutableIntStateOf(0) }
    val viewModel: OrderViewModel = viewModel()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val orderGroups by viewModel.orderGroups.collectAsStateWithLifecycle()
    var selectedOrderForQr by remember { mutableStateOf<OrderEntity?>(null) }
    var detailOrder by remember { mutableStateOf<OrderEntity?>(null) }
    var detailGroup by remember { mutableStateOf<OrderGroup?>(null) }
    var settingsDetailStack by remember { mutableStateOf<List<SettingsPage>>(emptyList()) }
    var rulesSubPageOpen by remember { mutableStateOf(false) }
    var isFromNotification by rememberSaveable { mutableStateOf(false) }
    var isManaging by rememberSaveable { mutableStateOf(false) }
    var groupOrders by remember { mutableStateOf<List<OrderEntity>>(emptyList()) }

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isPredictiveBackInProgress by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var hapticEnabled by remember { mutableStateOf(prefs.getBoolean("haptic_enabled", true)) }
    var predictiveBackEnabled by remember {
        mutableStateOf(prefs.getBoolean("predictive_back_enabled", true))
    }
    var amoledPureBlack by remember { mutableStateOf(prefs.getBoolean("amoled_pure_black", false)) }
    var useFloatingNavBar by remember {
        mutableStateOf(prefs.getBoolean("use_floating_nav_bar", false))
    }
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.screenHeightDp > configuration.screenWidthDp
    val widthClass = rememberMd3eWindowWidthClass()

    // 折叠屏开合检测
    val windowInfoTracker = remember(context) { WindowInfoTracker.getOrCreate(context) }
    val layoutInfo by windowInfoTracker.windowLayoutInfo(context)
        .collectAsStateWithLifecycle(initialValue = null)
    val foldingFeature = layoutInfo?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull()
    val isFolded = foldingFeature?.state == FoldingFeature.State.HALF_OPENED
    val isFoldableExpanded = foldingFeature != null && !isFolded
    val isLargeScreen = widthClass == Md3eWindowWidthClass.Expanded ||
        (widthClass == Md3eWindowWidthClass.Medium && (!isPortrait || isFoldableExpanded))
    val useSideNavigation = isLargeScreen
    val compactNavigationRail = useSideNavigation && widthClass != Md3eWindowWidthClass.Expanded
    val isTalkBackEnabled = remember(context) {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.isTouchExplorationEnabled == true
    }
    val navigationRailState = rememberWideNavigationRailState(
        initialValue = if (compactNavigationRail) {
            WideNavigationRailValue.Collapsed
        } else {
            WideNavigationRailValue.Expanded
        },
    )
    val navigationRailExpanded =
        navigationRailState.targetValue == WideNavigationRailValue.Expanded
    val navigationRailOverlayVisible = navigationRailExpanded ||
        navigationRailState.currentValue == WideNavigationRailValue.Expanded
    var selectedTopLevelPage by rememberSaveable {
        mutableIntStateOf(pagerState.currentPage)
    }
    var directTopLevelTransition by remember {
        mutableStateOf<Md3eDirectTopLevelTransition?>(null)
    }
    val directTopLevelTransitionProgress = remember { Animatable(0f) }

    LaunchedEffect(useSideNavigation, compactNavigationRail) {
        when {
            !useSideNavigation -> navigationRailState.collapse()
            compactNavigationRail -> navigationRailState.collapse()
            else -> navigationRailState.expand()
        }
    }
    LaunchedEffect(isLargeScreen) {
        if (!isLargeScreen && pagerState.currentPage != selectedTopLevelPage) {
            pagerState.scrollToPage(selectedTopLevelPage)
        }
    }
    LaunchedEffect(pagerState.currentPage, isLargeScreen) {
        if (!isLargeScreen && selectedTopLevelPage != pagerState.currentPage) {
            selectedTopLevelPage = pagerState.currentPage
        }
    }
    val imeBottomPadding = WindowInsets.ime.getBottom(LocalDensity.current)
    val isImeVisible = imeBottomPadding > 0 && LocalWindowInfo.current.isWindowFocused

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            when (key) {
                "haptic_enabled" -> hapticEnabled = p.getBoolean(key, true)
                "predictive_back_enabled" -> predictiveBackEnabled = p.getBoolean(key, true)
                "amoled_pure_black" -> amoledPureBlack = p.getBoolean(key, false)
                "use_floating_nav_bar" -> useFloatingNavBar = p.getBoolean(key, false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val onExpandNavigationRail: (() -> Unit)? = if (
        compactNavigationRail && !navigationRailOverlayVisible
    ) {
        {
            performHaptic()
            coroutineScope.launch { navigationRailState.expand() }
        }
    } else {
        null
    }
    val spatialDpSpec = rememberExpressiveSpatialSpec<Dp>()
    val spatialFloatSpec = rememberExpressiveSpatialSpec<Float>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val compactNavigationRailOffset = animateDpAsState(
        targetValue = if (navigationRailExpanded) {
            0.dp
        } else {
            -MD3E_COLLAPSED_NAVIGATION_RAIL_WIDTH
        },
        animationSpec = spatialDpSpec,
        label = "compactNavigationRailOffset",
    )
    val dockFabBesideFloatingBar = !isLargeScreen && useFloatingNavBar

    LaunchedEffect(detailGroup) {
        detailGroup?.let { group ->
            viewModel.getOrdersByGroupId(group.id).collect { orders ->
                groupOrders = orders
            }
        }
    }


    PredictiveBackHandler(
        enabled = predictiveBackEnabled &&
            (settingsDetailStack.isNotEmpty() || detailOrder != null || detailGroup != null)
    ) { backEvent: Flow<androidx.activity.BackEventCompat> ->
        isPredictiveBackInProgress = true
        try {
            backEvent.collect { event ->
                backProgress = event.progress
                backSwipeEdge = event.swipeEdge
            }
            when {
                settingsDetailStack.isNotEmpty() -> settingsDetailStack = settingsDetailStack.dropLast(1)
                detailOrder != null -> detailOrder = null
                detailGroup != null -> detailGroup = null
            }
        } catch (e: CancellationException) {
            // 手势取消时状态尚未提交，无需恢复详情对象。
        } finally {
            isPredictiveBackInProgress = false
            backProgress = 0f
        }
    }

    BackHandler(
        enabled = !predictiveBackEnabled &&
            (settingsDetailStack.isNotEmpty() || detailOrder != null || detailGroup != null)
    ) {
        when {
            settingsDetailStack.isNotEmpty() -> settingsDetailStack = settingsDetailStack.dropLast(1)
            detailOrder != null -> detailOrder = null
            detailGroup != null -> detailGroup = null
        }
    }

    val activity = context as? MainActivity

    // 主页面按返回键时，从最近任务移除卡片
    BackHandler(
        enabled = settingsDetailStack.isEmpty() && !rulesSubPageOpen && detailOrder == null && detailGroup == null,
    ) {
        activity?.finishAndRemoveTask()
    }
    BackHandler(enabled = fabMenuExpanded) {
        fabMenuExpanded = false
    }
    BackHandler(enabled = compactNavigationRail && navigationRailExpanded && !rulesSubPageOpen) {
        coroutineScope.launch { navigationRailState.collapse() }
    }

    LaunchedEffect(intentToProcess, orders) {
        if (intentToProcess?.getBooleanExtra("show_qr_detail", false) == true) {
            val orderId = intentToProcess.getStringExtra("order_id")
            val order = orders.find { it.id == orderId }
            if (order != null) {
                selectedOrderForQr = order
                isFromNotification = intentToProcess.getBooleanExtra("from_notification", false)
                activity?.intentToProcess = null
            }
        }
        if (intentToProcess?.hasExtra("highlight_order_id") == true) {
            detailOrder = null // 自动关闭详情页回到列表
            detailGroup = null
            settingsDetailStack = emptyList()
            if (isLargeScreen) {
                selectedTopLevelPage = 0
            } else {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(
                        page = 0,
                        animationSpec = spatialFloatSpec,
                    )
                }
            }
        }
    }

    LaunchedEffect(intentToProcess, orderGroups) {
        if (intentToProcess?.getBooleanExtra("show_group_detail", false) == true) {
            detailOrder = null
            detailGroup = null
            settingsDetailStack = emptyList()
            if (isLargeScreen) {
                selectedTopLevelPage = 0
            } else {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(
                        page = 0,
                        animationSpec = spatialFloatSpec,
                    )
                }
            }
        }
    }

    // 从更新下载通知进入时，跳转到关于页
    LaunchedEffect(intentToProcess) {
        if (intentToProcess?.getBooleanExtra("show_update_download", false) == true) {
            if (isLargeScreen) {
                selectedTopLevelPage = 3
            } else {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(
                        page = 3,
                        animationSpec = spatialFloatSpec,
                    )
                }
            }
            activity?.intentToProcess = null
        }
    }

    val backgroundColor = MaterialTheme.colorScheme.background
    val isDarkPalette = backgroundColor.luminance() < 0.5f
    val usePureBlackHomeBackground = amoledPureBlack && isDarkPalette
    val homeBackgroundColor = if (usePureBlackHomeBackground) Color.Black else backgroundColor

    var isScrollingDown by remember { mutableStateOf(false) }
    val hideChromeOnScroll = isScrollingDown && !isTalkBackEnabled
    val isUiHidden = settingsDetailStack.isNotEmpty() ||
        rulesSubPageOpen ||
        detailOrder != null ||
        detailGroup != null ||
        isManaging

    // 切换页面时重置滚动状态，确保底栏和FAB正确显示
    LaunchedEffect(selectedTopLevelPage) {
        isScrollingDown = false
        fabMenuExpanded = false
    }

    // 全屏菜单状态
    var showMenu by remember { mutableStateOf(false) }
    var menuPosition by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var menuRename by remember { mutableStateOf<(() -> Unit)?>(null) }
    var menuDelete by remember { mutableStateOf<(() -> Unit)?>(null) }
    var menuExport by remember { mutableStateOf<(() -> Unit)?>(null) }

    val navigateToTopLevel: (Int) -> Unit = { page ->
        if (directTopLevelTransition == null) {
            performHaptic()
            if (page == selectedTopLevelPage) {
                if (page == 0) homeReselectTrigger++
            } else {
                selectedTopLevelPage = page
                if (compactNavigationRail) {
                    coroutineScope.launch { navigationRailState.collapse() }
                }
                if (!isLargeScreen && page != pagerState.currentPage) {
                    val sourcePage = pagerState.currentPage
                    if (kotlin.math.abs(page - sourcePage) > 1) {
                        directTopLevelTransition = Md3eDirectTopLevelTransition(
                            sourcePage = sourcePage,
                            targetPage = page,
                        )
                        coroutineScope.launch {
                            directTopLevelTransitionProgress.snapTo(0f)
                            try {
                                directTopLevelTransitionProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spatialFloatSpec,
                                )
                                // 目标页完全覆盖后再同步 Pager，避免跨页滚动渲染中间页面。
                                pagerState.scrollToPage(page)
                                withFrameNanos { }
                            } finally {
                                directTopLevelTransition = null
                                directTopLevelTransitionProgress.snapTo(0f)
                            }
                        }
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                page = page,
                                animationSpec = spatialFloatSpec,
                            )
                        }
                    }
                }
            }
        }
    }

    val openSettingsDetail: (SettingsPage) -> Unit = { page ->
        detailOrder = null
        detailGroup = null
        settingsDetailStack = listOf(page)
    }
    val pageContent: @Composable (Int) -> Unit = { page ->
        when (page) {
            0 -> CaptureScreen(
                modifier = Modifier.fillMaxSize(),
                bottomPadding = if (isLargeScreen) 24.dp else 100.dp,
                reselectTrigger = homeReselectTrigger,
                onExpandNavigationRail = onExpandNavigationRail,
                onEditModeChange = { isManaging = it },
                onScrollStateChange = { isScrollingDown = it },
                onNavigateToDetail = { detailItem ->
                    settingsDetailStack = emptyList()
                    when (detailItem) {
                        is OrderEntity -> {
                            detailGroup = null
                            detailOrder = detailItem
                        }
                        is OrderGroup -> {
                            detailOrder = null
                            detailGroup = detailItem
                        }
                        is SettingsPage -> {
                            detailOrder = null
                            detailGroup = null
                            settingsDetailStack = listOf(detailItem)
                        }
                    }
                },
            )
            1 -> RulesScreen(
                modifier = Modifier.fillMaxSize(),
                onExpandNavigationRail = onExpandNavigationRail,
                onSubPageChange = { rulesSubPageOpen = it },
                onShowMenu = { position, rename, delete, export ->
                    menuPosition = position
                    menuRename = rename
                    menuDelete = delete
                    menuExport = export
                    showMenu = true
                },
                onDismissMenu = { showMenu = false },
            )
            2 -> SettingsScreen(
                modifier = Modifier.fillMaxSize(),
                onExpandNavigationRail = onExpandNavigationRail,
                onNavigateToSubPage = openSettingsDetail,
            )
            3 -> SettingsScreen(
                modifier = Modifier.fillMaxSize(),
                rootPage = SettingsPage.About,
                onExpandNavigationRail = onExpandNavigationRail,
                rootContentTopPadding = WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding() + 24.dp,
                rootContentBottomPadding = if (isLargeScreen) 24.dp else 100.dp,
                onNavigateToSubPage = openSettingsDetail,
            )
        }
    }

    val currentDetailTarget = when {
        settingsDetailStack.isNotEmpty() -> Md3eHomeDetailTarget.Settings(
            page = settingsDetailStack.last(),
            depth = settingsDetailStack.size,
        )
        detailOrder != null -> Md3eHomeDetailTarget.Order(
            order = detailOrder!!,
            depth = if (detailGroup != null) 2 else 1,
        )
        detailGroup != null -> Md3eHomeDetailTarget.Group(detailGroup!!)
        else -> null
    }
    val hasDetailPane = useSideNavigation && currentDetailTarget != null
    // 折叠屏等较窄大屏（< 1080dp）打开右侧详情分栏时，三栏并排空间不足，强制收起侧边栏；
    // 平板横屏（>= 1080dp）保持用户侧边栏状态不动。
    val forceCollapseRailForDetailPane = useSideNavigation &&
        !compactNavigationRail &&
        configuration.screenWidthDp < 1080
    var railExpandedBeforeDetailPane by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(forceCollapseRailForDetailPane, hasDetailPane) {
        if (forceCollapseRailForDetailPane && hasDetailPane) {
            if (railExpandedBeforeDetailPane == null) {
                railExpandedBeforeDetailPane =
                    navigationRailState.targetValue == WideNavigationRailValue.Expanded
            }
            navigationRailState.collapse()
        } else {
            railExpandedBeforeDetailPane?.let { wasExpanded ->
                if (wasExpanded && !compactNavigationRail) {
                    navigationRailState.expand()
                }
            }
            railExpandedBeforeDetailPane = null
        }
    }
    LaunchedEffect(forceCollapseRailForDetailPane, hasDetailPane, navigationRailState.targetValue) {
        if (forceCollapseRailForDetailPane &&
            hasDetailPane &&
            navigationRailState.targetValue == WideNavigationRailValue.Expanded
        ) {
            navigationRailState.collapse()
        }
    }
    val homeDetailContent: @Composable (Md3eHomeDetailTarget) -> Unit = { target ->
        Md3eHomeDetailContent(
            target = target,
            groupOrders = groupOrders,
            supportingPane = useSideNavigation,
            performHaptic = performHaptic,
            onSettingsBack = {
                performHaptic()
                settingsDetailStack = settingsDetailStack.dropLast(1)
            },
            onSettingsNavigate = { page ->
                settingsDetailStack = settingsDetailStack + page
            },
            onOrderBack = { detailOrder = null },
            onGroupBack = { detailGroup = null },
            onOpenGroupOrder = { order -> detailOrder = order },
            onMarkGroupCompleted = { group ->
                val completedAt = System.currentTimeMillis()
                groupOrders = groupOrders.map {
                    if (it.isCompleted) it else it.copy(isCompleted = true, completedAt = completedAt)
                }
                detailGroup = group.copy(
                    isCompleted = true,
                    completedAt = completedAt,
                    orderCount = groupOrders.size,
                )
                viewModel.markGroupAsCompleted(group.id)
            },
            onMarkOrderCompleted = { order ->
                groupOrders = groupOrders.map {
                    if (it.id == order.id) {
                        it.copy(isCompleted = true, completedAt = System.currentTimeMillis())
                    } else {
                        it
                    }
                }
                viewModel.markAsCompleted(order.id)
            },
        )
    }

    Box(modifier = modifier.fillMaxSize().background(homeBackgroundColor)) {
    Row(modifier = Modifier.fillMaxSize()) {
        if (useSideNavigation && !compactNavigationRail) {
            Md3eHomeNavigationRail(
                state = navigationRailState,
                selectedPage = selectedTopLevelPage,
                onNavigate = navigateToTopLevel,
                onToggle = performHaptic,
                allowToggle = !(forceCollapseRailForDetailPane && hasDetailPane),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(homeBackgroundColor),
        ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = homeBackgroundColor,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Md3eHomeBottomBar(
                    visible = !useSideNavigation &&
                        !isUiHidden &&
                        !isFolded &&
                        !isImeVisible &&
                        !hideChromeOnScroll,
                    useFloatingNavBar = useFloatingNavBar,
                    dockFabBesideFloatingBar = dockFabBesideFloatingBar,
                    selectedTopLevelPage = selectedTopLevelPage,
                    widthClass = widthClass,
                    onNavigate = navigateToTopLevel,
                )
            },
        ) { _ ->
            Md3eSupportingPaneLayout(
                detailTarget = if (useSideNavigation) currentDetailTarget else null,
                detailContent = homeDetailContent,
            ) {
                if (isLargeScreen) {
                    AnimatedContent(
                        targetState = selectedTopLevelPage,
                        transitionSpec = {
                            fadeIn(animationSpec = effectsFloatSpec) togetherWith
                                fadeOut(animationSpec = effectsFloatSpec)
                        },
                        label = "md3eTopLevelPage",
                    ) { page ->
                        pageContent(page)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                    ) {
                        val transition = directTopLevelTransition
                        val transitionDirection = if (
                            transition != null && transition.targetPage > transition.sourcePage
                        ) {
                            1f
                        } else {
                            -1f
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = if (transition == null) {
                                        0f
                                    } else {
                                        -transitionDirection *
                                            directTopLevelTransitionProgress.value * size.width
                                    }
                                },
                            beyondViewportPageCount = 1,
                            userScrollEnabled = false,
                        ) { page ->
                            pageContent(page)
                        }

                        if (transition != null) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        translationX = transitionDirection *
                                            (1f - directTopLevelTransitionProgress.value) * size.width
                                    }
                                    .background(homeBackgroundColor),
                            ) {
                                pageContent(transition.targetPage)
                            }
                        }
                    }
                }
            }
        }

        // MD3E 快捷菜单使用标准 scrim，不调用 Miuix 模糊组件。
        Md3eQuickMenuOverlay(
            showMenu = showMenu,
            menuPosition = menuPosition,
            menuRename = menuRename,
            menuExport = menuExport,
            menuDelete = menuDelete,
            onDismiss = { showMenu = false },
        )

        Md3eHomeFab(
            visible = selectedTopLevelPage == 0 && !isUiHidden && !hideChromeOnScroll && !isImeVisible,
            isLargeScreen = isLargeScreen,
            dockFabBesideFloatingBar = dockFabBesideFloatingBar,
            expanded = fabMenuExpanded,
            onToggle = {
                performHaptic()
                fabMenuExpanded = !fabMenuExpanded
            },
            onAddRecord = {
                performHaptic()
                fabMenuExpanded = false
                showBottomSheet = true
            },
            onOpenTaobao = {
                performHaptic()
                fabMenuExpanded = false
                openTaobaoIdentityEntry(context)
            },
            onOpenPdd = {
                performHaptic()
                fabMenuExpanded = false
                openPddIdentityEntry(context)
            },
            modifier = Modifier.align(Alignment.BottomEnd),
        )

        Md3eMobileDetailOverlay(
            visible = !useSideNavigation && currentDetailTarget != null,
            detailTarget = currentDetailTarget,
            backProgress = { backProgress },
            backSwipeEdge = { backSwipeEdge },
            showPredictiveBorder = isPredictiveBackInProgress,
            detailContent = homeDetailContent,
        )

        AddOrderBottomSheet(
            show = showBottomSheet,
            viewModel = viewModel,
            onDismiss = { showBottomSheet = false },
            isMiuix = false,
        )

        if (selectedOrderForQr != null) {
            QrCodeDialog(order = selectedOrderForQr!!, onDismiss = {
                selectedOrderForQr = null
                if (isFromNotification) { 
                    activity?.moveTaskToBack(true)
                    isFromNotification = false 
                }
            })
        }
    }
    }

    if (compactNavigationRail) {
        AnimatedVisibility(
            visible = navigationRailOverlayVisible,
            enter = fadeIn(animationSpec = effectsFloatSpec),
            exit = fadeOut(animationSpec = effectsFloatSpec),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        coroutineScope.launch { navigationRailState.collapse() }
                    },
            )
        }
        Md3eHomeNavigationRail(
            state = navigationRailState,
            selectedPage = selectedTopLevelPage,
            onNavigate = navigateToTopLevel,
            onToggle = performHaptic,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(compactNavigationRailOffset.value.roundToPx(), 0) }
                .fillMaxHeight(),
        )
    }
}
}

private val MD3E_COLLAPSED_NAVIGATION_RAIL_WIDTH = 96.dp

private data class Md3eDirectTopLevelTransition(
    val sourcePage: Int,
    val targetPage: Int,
)

private data class Md3eNavigationDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val md3eNavigationDestinations = listOf(
    Md3eNavigationDestination("主页", Icons.Filled.Home, Icons.Outlined.OutlinedHome),
    Md3eNavigationDestination("规则", Icons.Filled.Tune, Icons.Outlined.OutlinedTune),
    Md3eNavigationDestination("设置", Icons.Filled.Settings, Icons.Outlined.OutlinedSettings),
    Md3eNavigationDestination("关于", Icons.Filled.Info, Icons.Outlined.OutlinedInfo),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eHomeNavigationRail(
    state: WideNavigationRailState,
    selectedPage: Int,
    onNavigate: (Int) -> Unit,
    onToggle: () -> Unit,
    allowToggle: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val spatialFloatSpec = rememberExpressiveSpatialSpec<Float>()
    val expanded = state.targetValue == WideNavigationRailValue.Expanded
    val header: @Composable () -> Unit = {
        Box(
            modifier = Modifier.width(MD3E_COLLAPSED_NAVIGATION_RAIL_WIDTH),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                onClick = {
                    if (allowToggle) {
                        onToggle()
                        scope.launch { state.toggle() }
                    }
                },
                enabled = allowToggle,
                modifier = Modifier.size(56.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(
                    alpha = if (allowToggle) 1f else 0.45f,
                ),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(
                    alpha = if (allowToggle) 1f else 0.45f,
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (expanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Default.Menu,
                        contentDescription = if (expanded) "收起侧边栏" else "展开侧边栏",
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
    val content: @Composable () -> Unit = {
        md3eNavigationDestinations.forEachIndexed { index, destination ->
            val selected = selectedPage == index
            WideNavigationRailItem(
                selected = selected,
                onClick = { onNavigate(index) },
                icon = {
                    AnimatedContent(
                        targetState = selected,
                        transitionSpec = {
                            (fadeIn(
                                animationSpec = effectsFloatSpec,
                            ) + scaleIn(
                                animationSpec = spatialFloatSpec,
                                initialScale = 0.82f,
                            )) togetherWith (fadeOut(
                                animationSpec = effectsFloatSpec,
                            ) + scaleOut(
                                animationSpec = spatialFloatSpec,
                                targetScale = 0.82f,
                            ))
                        },
                        label = "md3eRailItemIcon",
                    ) { active ->
                        Icon(
                            imageVector = if (active) {
                                destination.selectedIcon
                            } else {
                                destination.unselectedIcon
                            },
                            contentDescription = destination.label,
                        )
                    }
                },
                label = { Text(destination.label) },
                railExpanded = expanded,
            )
        }
    }

    WideNavigationRail(
        modifier = modifier,
        state = state,
        header = header,
        contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eFloatingNavigationBar(
    selectedPage: Int,
    onNavigate: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .height(64.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 3.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            md3eNavigationDestinations.forEachIndexed { index, destination ->
                Md3eFloatingNavigationItem(
                    destination = destination,
                    selected = selectedPage == index,
                    onClick = { onNavigate(index) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.Md3eFloatingNavigationItem(
    destination: Md3eNavigationDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spatialSpec = rememberExpressiveSpatialSpec<Float>(fast = true)
    val effectsSpec = rememberExpressiveEffectsSpec<Float>(fast = true)
    val animatedWeight by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1f,
        animationSpec = spatialSpec,
        label = "md3eNavigationItemWeight",
    )
    val selectedProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = effectsSpec,
        label = "md3eNavigationItemSelection",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spatialSpec,
        label = "md3eNavigationItemIconScale",
    )
    val containerColor = androidx.compose.ui.graphics.lerp(
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0f),
        MaterialTheme.colorScheme.secondaryContainer,
        selectedProgress,
    )
    val contentColor = androidx.compose.ui.graphics.lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.onSecondaryContainer,
        selectedProgress,
    )

    Surface(
        modifier = Modifier
            .weight(animatedWeight)
            .fillMaxHeight(),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        fadeIn(animationSpec = effectsSpec) togetherWith
                            fadeOut(animationSpec = effectsSpec)
                    },
                    label = "md3eNavigationItemIcon",
                ) { active ->
                    Icon(
                        imageVector = if (active) {
                            destination.selectedIcon
                        } else {
                            destination.unselectedIcon
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = destination.label,
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Md3eStandardNavigationBar(
    selectedPage: Int,
    widthClass: Md3eWindowWidthClass,
    onNavigate: (Int) -> Unit,
) {
    NavigationBar(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        md3eNavigationDestinations.forEachIndexed { index, destination ->
            val selected = selectedPage == index
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(index) },
                icon = {
                    Icon(
                        imageVector = if (selected) {
                            destination.selectedIcon
                        } else {
                            destination.unselectedIcon
                        },
                        contentDescription = null,
                    )
                },
                label = { Text(destination.label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun Md3eHomeBottomBar(
    visible: Boolean,
    useFloatingNavBar: Boolean,
    dockFabBesideFloatingBar: Boolean,
    selectedTopLevelPage: Int,
    widthClass: Md3eWindowWidthClass,
    onNavigate: (Int) -> Unit,
) {
    val spatialDpSpec = rememberExpressiveSpatialSpec<Dp>()
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val floatingBarStartPadding by animateDpAsState(
        targetValue = if (dockFabBesideFloatingBar && selectedTopLevelPage == 0) 16.dp else 24.dp,
        animationSpec = spatialDpSpec,
        label = "md3eFloatingBarStartPadding",
    )
    val floatingBarEndPadding by animateDpAsState(
        targetValue = if (dockFabBesideFloatingBar && selectedTopLevelPage == 0) 84.dp else 24.dp,
        animationSpec = spatialDpSpec,
        label = "md3eFloatingBarEndPadding",
    )

    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = effectsFloatSpec,
        ) + slideInVertically(
            animationSpec = spatialOffsetSpec,
        ) { it },
        exit = fadeOut(
            animationSpec = effectsFloatSpec,
        ) + slideOutVertically(
            animationSpec = spatialOffsetSpec,
        ) { it },
    ) {
        AnimatedContent(
            targetState = useFloatingNavBar,
            transitionSpec = {
                fadeIn(animationSpec = effectsFloatSpec) togetherWith
                    fadeOut(animationSpec = effectsFloatSpec)
            },
            label = "md3eBottomBarStyle",
        ) { floating ->
            if (floating) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.systemBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Bottom),
                        )
                        .padding(
                            start = floatingBarStartPadding,
                            end = floatingBarEndPadding,
                            top = 16.dp,
                            bottom = 16.dp,
                        ),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Md3eFloatingNavigationBar(
                        selectedPage = selectedTopLevelPage,
                        onNavigate = onNavigate,
                    )
                }
            } else {
                Md3eStandardNavigationBar(
                    selectedPage = selectedTopLevelPage,
                    widthClass = widthClass,
                    onNavigate = onNavigate,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eHomeFab(
    visible: Boolean,
    isLargeScreen: Boolean,
    dockFabBesideFloatingBar: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddRecord: () -> Unit,
    onOpenTaobao: () -> Unit,
    onOpenPdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spatialDpSpec = rememberExpressiveSpatialSpec<Dp>()
    val spatialFloatSpec = rememberExpressiveSpatialSpec<Float>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val largeFont = LocalDensity.current.fontScale >= 1.2f
    val bottomBarHeight = if (largeFont) 72.dp else 64.dp
    val targetFabAboveBottomBarPadding = when {
        isLargeScreen -> 24.dp
        dockFabBesideFloatingBar -> 4.dp
        else -> bottomBarHeight + 24.dp
    }
    val fabAboveBottomBarPadding by animateDpAsState(
        targetValue = targetFabAboveBottomBarPadding,
        animationSpec = spatialDpSpec,
        label = "md3eFabBottomPadding",
    )
    val fabHorizontalPadding by animateDpAsState(
        targetValue = if (dockFabBesideFloatingBar) 0.dp else 16.dp,
        animationSpec = spatialDpSpec,
        label = "md3eFabHorizontalPadding",
    )

    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = scaleIn(animationSpec = spatialFloatSpec) + fadeIn(animationSpec = effectsFloatSpec),
        exit = scaleOut(animationSpec = spatialFloatSpec) + fadeOut(animationSpec = effectsFloatSpec),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom),
                )
                .padding(horizontal = fabHorizontalPadding)
                .padding(bottom = fabAboveBottomBarPadding),
        ) {
            FloatingActionButtonMenu(
                expanded = expanded,
                button = {
                    ToggleFloatingActionButton(
                        checked = expanded,
                        onCheckedChange = { onToggle() },
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = if (expanded) "收起快捷操作" else "展开快捷操作",
                        )
                    }
                },
            ) {
                FloatingActionButtonMenuItem(
                    onClick = onAddRecord,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("添加记录") },
                )
                FloatingActionButtonMenuItem(
                    onClick = onOpenTaobao,
                    icon = {
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = null)
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(Color(0xFFFF8A00), CircleShape),
                            )
                        }
                    },
                    text = { Text("淘宝身份码") },
                )
                FloatingActionButtonMenuItem(
                    onClick = onOpenPdd,
                    icon = {
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = null)
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(Color(0xFFE53935), CircleShape),
                            )
                        }
                    },
                    text = { Text("拼多多身份码") },
                )
            }
        }
    }
}

@Composable
private fun Md3eQuickMenuOverlay(
    showMenu: Boolean,
    menuPosition: Offset,
    menuRename: (() -> Unit)?,
    menuExport: (() -> Unit)?,
    menuDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val spatialFloatSpec = rememberExpressiveSpatialSpec<Float>()
    val scrimAlpha = animateFloatAsState(
        targetValue = if (showMenu) 0.32f else 0f,
        animationSpec = effectsFloatSpec,
        label = "rulesMenuScrim",
    )
    val cardAlpha = animateFloatAsState(
        targetValue = if (showMenu) 1f else 0f,
        animationSpec = effectsFloatSpec,
        label = "rulesMenuAlpha",
    )
    val cardScale = animateFloatAsState(
        targetValue = if (showMenu) 1f else 0.9f,
        animationSpec = spatialFloatSpec,
        label = "rulesMenuScale",
    )
    val menuVisible by remember { computedStateOf { scrimAlpha.value > 0f } }
    if (!menuVisible) return

    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val cardMaxHeightPx = with(density) { 160.dp.toPx() }
    val scrimColor = MaterialTheme.colorScheme.scrim

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawRect(scrimColor, alpha = scrimAlpha.value) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismiss() },
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val x = md3eQuickMenuCardX(menuPosition.x, placeable.width, screenWidthPx)
                    val y = md3eQuickMenuCardY(menuPosition.y, cardMaxHeightPx, screenHeightPx)
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(x, y)
                    }
                }
                .widthIn(max = 280.dp)
                .graphicsLayer {
                    alpha = cardAlpha.value
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                },
        ) {
            val menuItems = buildList {
                if (menuRename != null) add("rename")
                if (menuExport != null) add("export")
                if (menuDelete != null) add("delete")
            }
            Column {
                menuItems.forEachIndexed { index, item ->
                    val isFirst = index == 0
                    val isLast = index == menuItems.lastIndex
                    val shape = when {
                        isFirst && isLast -> RoundedCornerShape(16.dp)
                        isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                        else -> RoundedCornerShape(0.dp)
                    }
                    Surface(
                        onClick = {
                            onDismiss()
                            when (item) {
                                "rename" -> menuRename?.invoke()
                                "export" -> menuExport?.invoke()
                                "delete" -> menuDelete?.invoke()
                            }
                        },
                        shape = shape,
                        color = Color.Transparent,
                    ) {
                        val (icon, label, color) = when (item) {
                            "rename" -> Triple(Icons.Default.Edit, "重命名", MaterialTheme.colorScheme.onSurface)
                            "export" -> Triple(Icons.Default.FileUpload, "导出规则", MaterialTheme.colorScheme.onSurface)
                            "delete" -> Triple(Icons.Default.Delete, "删除", MaterialTheme.colorScheme.error)
                            else -> Triple(Icons.Default.Edit, "", Color.Unspecified)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, null, tint = color)
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = color)
                        }
                    }
                }
            }
        }
    }
}

internal fun md3eQuickMenuCardX(anchorX: Float, cardWidthPx: Int, screenWidthPx: Float): Int {
    val maxX = (screenWidthPx - cardWidthPx).coerceAtLeast(0f)
    return anchorX.coerceIn(0f, maxX).roundToInt()
}

internal fun md3eQuickMenuCardY(
    anchorY: Float,
    cardMaxHeightPx: Float,
    screenHeightPx: Float,
): Int {
    val y = if (anchorY + cardMaxHeightPx > screenHeightPx) {
        // 下方空间不够，卡片显示在长按位置上方
        (anchorY - cardMaxHeightPx).coerceAtLeast(0f)
    } else {
        anchorY
    }
    return y.roundToInt()
}

private sealed interface Md3eHomeDetailTarget {
    val depth: Int
    val contentKey: Any

    data class Settings(
        val page: SettingsPage,
        override val depth: Int,
    ) : Md3eHomeDetailTarget {
        override val contentKey: Any = "settings:$page:$depth"
    }

    data class Order(
        val order: OrderEntity,
        override val depth: Int = 1,
    ) : Md3eHomeDetailTarget {
        override val contentKey: Any = "order:${order.id}"
    }

    data class Group(val group: OrderGroup) : Md3eHomeDetailTarget {
        override val depth: Int = 1
        override val contentKey: Any = "group:${group.id}"
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eSupportingPaneLayout(
    detailTarget: Md3eHomeDetailTarget?,
    detailContent: @Composable (Md3eHomeDetailTarget) -> Unit,
    mainContent: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val spatialDpSpec = rememberExpressiveSpatialSpec<Dp>()
        val detailPaneWidth = (maxWidth * 0.42f).coerceIn(360.dp, 600.dp)
        var retainedTarget by remember { mutableStateOf(detailTarget) }
        if (detailTarget != null) {
            SideEffect { retainedTarget = detailTarget }
        }
        val renderedTarget = detailTarget ?: retainedTarget
        val paneOpen = detailTarget != null
        val paneWidth by animateDpAsState(
            targetValue = if (paneOpen) detailPaneWidth + 1.dp else 0.dp,
            animationSpec = spatialDpSpec,
            label = "md3eDetailPaneWidth",
        )

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                mainContent()
            }
            if (paneWidth > 0.dp) {
                Row(
                    modifier = Modifier
                        .width(paneWidth)
                        .fillMaxHeight()
                        .clipToBounds(),
                ) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .requiredWidth(detailPaneWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background),
                    ) {
                        renderedTarget?.let { target ->
                            Md3eAnimatedDetailContent(target, detailContent)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eMobileDetailOverlay(
    visible: Boolean,
    detailTarget: Md3eHomeDetailTarget?,
    backProgress: () -> Float,
    backSwipeEdge: () -> Int,
    showPredictiveBorder: Boolean,
    detailContent: @Composable (Md3eHomeDetailTarget) -> Unit,
) {
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    var retainedTarget by remember { mutableStateOf(detailTarget) }
    if (detailTarget != null) {
        SideEffect { retainedTarget = detailTarget }
    }
    val renderedTarget = detailTarget ?: retainedTarget
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            animationSpec = spatialOffsetSpec,
            initialOffsetX = { it },
        ) + fadeIn(animationSpec = effectsFloatSpec),
        exit = slideOutHorizontally(
            animationSpec = spatialOffsetSpec,
            targetOffsetX = { it },
        ) + fadeOut(animationSpec = effectsFloatSpec),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = backProgress()
                    val scale = 1f - progress * 0.08f
                    scaleX = scale
                    scaleY = scale
                    val multiplier = if (backSwipeEdge() == BackEventCompat.EDGE_LEFT) 1f else -1f
                    translationX = progress * 100f * multiplier
                    shape = RoundedCornerShape((progress * 32).dp)
                    clip = true
                }
                .drawWithContent {
                    drawContent()
                    if (showPredictiveBorder) {
                        val progress = backProgress()
                        if (progress > 0f) {
                            val strokeWidth = 1.dp.toPx()
                            val radius = (progress * 32).dp.toPx()
                            drawRoundRect(
                                color = borderColor.copy(alpha = progress),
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
            renderedTarget?.let { target ->
                Md3eAnimatedDetailContent(target, detailContent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eAnimatedDetailContent(
    target: Md3eHomeDetailTarget,
    detailContent: @Composable (Md3eHomeDetailTarget) -> Unit,
) {
    val spatialSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsSpec = rememberExpressiveEffectsSpec<Float>()
    AnimatedContent(
        targetState = target,
        contentKey = { it.contentKey },
        transitionSpec = {
            when {
                targetState.depth > initialState.depth -> {
                    (slideInHorizontally(spatialSpec) { it } + fadeIn(effectsSpec)) togetherWith
                        (slideOutHorizontally(spatialSpec) { -it / 4 } + fadeOut(effectsSpec))
                }
                targetState.depth < initialState.depth -> {
                    (slideInHorizontally(spatialSpec) { -it / 4 } + fadeIn(effectsSpec)) togetherWith
                        (slideOutHorizontally(spatialSpec) { it } + fadeOut(effectsSpec))
                }
                else -> fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
            }
        },
        label = "md3eDetailNavigation",
    ) { renderedTarget ->
        detailContent(renderedTarget)
    }
}

@Composable
private fun Md3eHomeDetailContent(
    target: Md3eHomeDetailTarget,
    groupOrders: List<OrderEntity>,
    supportingPane: Boolean,
    performHaptic: () -> Unit,
    onSettingsBack: () -> Unit,
    onSettingsNavigate: (SettingsPage) -> Unit,
    onOrderBack: () -> Unit,
    onGroupBack: () -> Unit,
    onOpenGroupOrder: (OrderEntity) -> Unit,
    onMarkGroupCompleted: (OrderGroup) -> Unit,
    onMarkOrderCompleted: (OrderEntity) -> Unit,
) {
    when (target) {
        is Md3eHomeDetailTarget.Settings -> SubPage(
            title = target.page.md3eTitle(),
            page = target.page,
            performHaptic = performHaptic,
            onNavigate = onSettingsNavigate,
            onBack = onSettingsBack,
            isMiuix = false,
            supportingPane = supportingPane,
        )
        is Md3eHomeDetailTarget.Order -> OrderDetailScreen(
            order = target.order,
            onBack = onOrderBack,
            supportingPane = supportingPane,
        )
        is Md3eHomeDetailTarget.Group -> GroupDetailScreen(
            group = target.group,
            orders = groupOrders,
            onBack = onGroupBack,
            onMarkAllCompleted = { onMarkGroupCompleted(target.group) },
            onMarkOrderCompleted = onMarkOrderCompleted,
            onOpenOrder = onOpenGroupOrder,
            supportingPane = supportingPane,
        )
    }
}

private fun SettingsPage.md3eTitle(): String = when (this) {
    SettingsPage.Main -> "设置"
    SettingsPage.Preference -> "偏好设置"
    SettingsPage.Permission -> "权限与保活"
    SettingsPage.Screenshot -> "截图方式"
    SettingsPage.Recognition -> "识别方式"
    SettingsPage.CustomPrompt -> "自定义 Prompt"
    SettingsPage.KeepAlive -> "保活设置"
    SettingsPage.WearableSync -> "手表同步"
    SettingsPage.Storage -> "清理空间"
    SettingsPage.About -> "关于"
    SettingsPage.Backup -> "备份与恢复"
    SettingsPage.Sponsor -> "赞助"
    SettingsPage.NotificationApps -> "通知识别应用管理"
    SettingsPage.Credits -> "致谢"
    SettingsPage.Developer -> "开发者选项"
}
