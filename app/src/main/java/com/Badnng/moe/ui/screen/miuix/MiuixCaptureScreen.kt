package com.Badnng.moe.ui.screen.miuix

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.material.GlassShadows
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationAdd
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.ui.component.BlurState
import com.Badnng.moe.ui.component.miuixBottomSheetBlurTracker
import com.Badnng.moe.ui.component.rememberCustomBrandIcon
import com.Badnng.moe.ui.miuix.EmptyMiuixBackdrop
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.miuixScrollModifiers
import com.Badnng.moe.ui.miuix.miuixReadableCardShadow
import com.Badnng.moe.ui.miuix.rememberMiuixConcentricCardCornerRadius
import com.Badnng.moe.ui.miuix.rememberMiuixNestedCardCornerRadius
import com.Badnng.moe.ui.miuix.unclippedShadowBounds
import com.Badnng.moe.ui.screen.loadQrCode
import com.Badnng.moe.ui.screen.openTaobaoIdentityEntry
import com.Badnng.moe.ui.screen.openPddIdentityEntry
import com.Badnng.moe.ui.screen.peekQrCode
import com.Badnng.moe.ui.screen.prewarmQrCode
import com.Badnng.moe.viewmodel.OrderViewModel
import com.Badnng.moe.ui.theme.NonPredictiveBackInterceptor
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import com.Badnng.moe.ui.miuix.MiuixTopBarButtonOverlay
import com.Badnng.moe.ui.miuix.MiuixTopBarGlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Add as GlassAdd
import top.yukonga.miuix.kmp.icon.glass.Delete as GlassDelete
import top.yukonga.miuix.kmp.icon.glass.Ok as GlassOk
import top.yukonga.miuix.kmp.icon.glass.Scan as GlassScan
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Alarm
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.ExpandMore
import top.yukonga.miuix.kmp.icon.extended.Location
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Scan
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiuixCaptureScreen(
    viewModel: OrderViewModel,
    bottomLayoutInfo: MiuixHomeBottomLayoutInfo,
    onExpandNavigationRail: (() -> Unit)? = null,
    onScrollStateChange: (Boolean) -> Unit = {},
    onEditModeChange: (Boolean) -> Unit = {},
    onAddClick: () -> Unit = {},
    navAlignment: String = "center",
    useFloatingNavBar: Boolean = false,
    /** 手机端在列表末尾预留工具栏的滚动避让空间，大屏沿用现有布局。 */
    reserveToolbarSpace: Boolean = true,
    /** 当悬浮玻璃底栏通过独立右侧按钮承接快捷操作时，隐藏原有的右下角悬浮工具栏。 */
    hideQuickActionToolbar: Boolean = false,
    onQrDialogVisibilityChange: (Boolean) -> Unit = {},
    onNavigateToOrderDetail: (String) -> Unit = {},
    onNavigateToGroupDetail: (Long) -> Unit = {},
    /** 一镜到底转场时底部悬浮元素（「添加 + 身份码」工具栏）的淡出系数：1 = 正常显示，0 = 完全隐去。 */
    bottomFade: () -> Float = { 1f },
    /**
     * 订单组卡片的展开态（由主页持有并下发）。
     *
     * 必须由外部持有：同一张组卡片在「列表」和「一镜到底叠加层」里存在两份 Compose 实例，
     * 叠加层那份是注册进来的 lambda 被重新组合出来的，实例私有的 rememberSaveable 不共享，
     * 会画出收起态卡片（转场时用户会看到卡片只剩几行）。
     */
    expandedGroupIds: Set<Long> = emptySet(),
    onExpandedGroupsChange: (Set<Long>) -> Unit = {}
) {
    val context = LocalContext.current
    val incompleteOrders by viewModel.incompleteOrders.collectAsStateWithLifecycle()
    val completedOrders by viewModel.completedOrders.collectAsStateWithLifecycle()
    val incompleteGroups by viewModel.incompleteGroups.collectAsStateWithLifecycle()
    val completedGroups by viewModel.completedGroups.collectAsStateWithLifecycle()

    LaunchedEffect(incompleteOrders, completedOrders, incompleteGroups, completedGroups) {
        BrandIconResolver.prewarmCustomIconBitmaps(
            context,
            buildList {
                incompleteOrders.forEach { add(it.brandName) }
                completedOrders.forEach { add(it.brandName) }
                incompleteGroups.forEach { add(it.brandName) }
                completedGroups.forEach { add(it.brandName) }
            },
        )
    }

    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val hapticEnabled = remember(prefs) { prefs.getBoolean("haptic_enabled", true) }

    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Tab 状态: 0=待取, 1=已取
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedOrderForQr by remember { mutableStateOf<OrderEntity?>(null) }
    val showQrCode: (OrderEntity) -> Unit = { order ->
        // 弹层动画开始前就在后台预热，命中 LRU 时首帧直出。
        prewarmQrCode(order.qrCodeData)
        onQrDialogVisibilityChange(true)
        selectedOrderForQr = order
    }
    DisposableEffect(Unit) {
        onDispose { onQrDialogVisibilityChange(false) }
    }

    // 分类筛选（待取 tab 点击展开子 TabRow）
    var showCategoryTabs by remember { mutableStateOf(false) }
    val categoryTabs = listOf("全部", "餐食", "饮品", "快递")
    var selectedCategoryIndex by remember { mutableIntStateOf(0) }
    val selectedCategory = categoryTabs[selectedCategoryIndex]

    // 过滤后的数据
    val filteredIncompleteGroups = remember(incompleteGroups, selectedCategory) {
        if (selectedCategory == "全部") incompleteGroups
        else incompleteGroups.filter { it.orderType == selectedCategory }
    }
    val filteredIncompleteOrders = remember(incompleteOrders, selectedCategory) {
        if (selectedCategory == "全部") incompleteOrders
        else incompleteOrders.filter { it.orderType == selectedCategory }
    }
    // 待取列表与多选可选项共享同一份实例，保持下游 remember 的 O(1) 引用短路。
    val standaloneIncompleteOrders = remember(filteredIncompleteOrders) {
        filteredIncompleteOrders.filter { it.groupId == null }
    }
    val standaloneCompletedOrders = remember(completedOrders) {
        completedOrders.filter { it.groupId == null }
    }

    val animatingGroups = remember { mutableStateMapOf<Long, Boolean>() }
    // 高度动画直接推动后续行；期间移除 animateItem，清除旧位移，不能只把 placementSpec 设为 null。
    val groupExpansionRunning = animatingGroups.isNotEmpty()

    val currentSelectableOrders = if (selectedTab == 0) {
        standaloneIncompleteOrders
    } else {
        standaloneCompletedOrders
    }
    val currentSelectableGroups = if (selectedTab == 0) {
        filteredIncompleteGroups
    } else {
        completedGroups
    }
    val currentOrderIds = remember(currentSelectableOrders) {
        currentSelectableOrders.mapTo(mutableSetOf()) { it.id }
    }
    val currentGroupIds = remember(currentSelectableGroups) {
        currentSelectableGroups.mapTo(mutableSetOf()) { it.id }
    }

    // 多选模式状态集中管理（支持返回键退出、切 Tab 清空、失效 ID 自动清理）
    val selectionState = rememberMiuixCaptureSelectionState(
        selectedTab = selectedTab,
        currentOrderIds = currentOrderIds,
        currentGroupIds = currentGroupIds,
        onEditModeChange = onEditModeChange,
    )
    val isEditMode = selectionState.isEditMode

    val density = LocalDensity.current
    var homeToolbarHeightPx by remember(useFloatingNavBar) { mutableIntStateOf(0) }
    // 悬浮工具栏是 Scaffold 兄弟覆盖层，innerPadding 不含其高度；这里只把实测值留给
    // 列表末尾占位项在测量阶段读取，组合期不再反向读取高度。
    val toolbarReserveFallbackPx = with(density) { (if (useFloatingNavBar) 152.dp else 56.dp).roundToPx() }
    val toolbarReserveSpacingPx = with(density) {
        MiuixHomeBottomLayoutDefaults.ContentSpacing.roundToPx()
    }
    var selectionOverlayHeightPx by remember { mutableIntStateOf(0) }
    val selectionOverlayHeight = if (selectionOverlayHeightPx > 0) {
        with(density) { selectionOverlayHeightPx.toDp() }
    } else {
        MiuixHomeBottomLayoutDefaults.EstimatedEditToolbarHeight
    }
    val editActionBottomPadding = bottomLayoutInfo.editActionBottomPadding
    val editContentBottomPadding = editActionBottomPadding +
        selectionOverlayHeight +
        MiuixHomeBottomLayoutDefaults.ContentSpacing
    val pageContentBottomPadding = if (isEditMode) {
        editContentBottomPadding
    } else if (reserveToolbarSpace && selectedTab == 0) {
        // 工具栏高度由列表末尾的占位项在布局期补足，这里只保留工具栏底部间距。
        bottomLayoutInfo.toolbarBottomPadding
    } else {
        bottomLayoutInfo.pageContentBottomPadding
    }

    val topAppBarScrollBehavior = MiuixScrollBehavior()

    // 顶栏采样层统一受 Miuix 视觉性能策略控制。
    val backdrop = com.Badnng.moe.ui.miuix.rememberMiuixBackdrop()
    val blurEnabled = backdrop != null
    val lazyListState = rememberLazyListState()
    val isContentScrolled by remember(topAppBarScrollBehavior, lazyListState) {
        derivedStateOf {
            topAppBarScrollBehavior.state.contentOffset < -1f ||
                topAppBarScrollBehavior.state.overscrollOffset < -1f ||
                lazyListState.canScrollBackward
        }
    }
    val isListScrolling by remember {
        derivedStateOf { lazyListState.isScrollInProgress }
    }
    LaunchedEffect(isListScrolling) {
        onScrollStateChange(isListScrolling)
    }
    DisposableEffect(Unit) {
        onDispose { onScrollStateChange(false) }
    }

    val navigationRailActive = com.Badnng.moe.ui.miuix.LocalMiuixNavigationRailActive.current
    val railTitleAlpha = com.Badnng.moe.ui.miuix.LocalMiuixTopBarTitleAlpha.current
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            val captureBottomTabs: @Composable () -> Unit = {
                // Alpha 动画只在这个顶栏 lambda 内读取，不驱动整页重组；也不给 TabRow 整体套 alpha。
                val tabSurfaceAlpha by animateFloatAsState(
                    targetValue = if (blurEnabled && isContentScrolled) 1f else 0f,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
                    label = "captureTabSurfaceAlpha",
                )
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassSegmentedTabRow(
                        tabs = listOf("待取", "已取"),
                        selectedIndex = selectedTab,
                        onSelect = { tabIndex ->
                            performHaptic()
                            if (tabIndex == 0 && selectedTab == 0) {
                                showCategoryTabs = !showCategoryTabs
                            } else {
                                selectedTab = tabIndex
                                if (tabIndex == 1) showCategoryTabs = false
                            }
                        },
                        backdrop = backdrop ?: EmptyMiuixBackdrop,
                        surfaceAlpha = tabSurfaceAlpha,
                        shadow = GlassShadows.Regular,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.20f),
                                spotColor = Color.Black.copy(alpha = 0.28f),
                            ),
                    )
                    // 分类子 TabRow（二次点击「待取」展开，使用中性色独立胶囊样式）
                    AnimatedVisibility(
                        visible = showCategoryTabs && selectedTab == 0,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        GlassTabRow(
                            tabs = categoryTabs,
                            selectedIndex = selectedCategoryIndex,
                            onSelect = {
                                performHaptic()
                                selectedCategoryIndex = it
                            },
                            backdrop = backdrop,
                            surfaceAlpha = tabSurfaceAlpha,
                            height = GlassTabRowDefaults.NeutralHeight,
                            tabGap = 12.dp,
                            colors = GlassTabRowDefaults.neutralColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            com.Badnng.moe.ui.miuix.MiuixBlurredBar(
                backdrop = backdrop,
                blurEnabled = blurEnabled,
                progressive = true,
                featherHeight = 44.dp,
                collapseProgress = {
                    if (navigationRailActive) {
                        if (isContentScrolled) 1f else 0f
                    } else {
                        topAppBarScrollBehavior.state.collapsedFraction
                    }
                },
            ) {
                Column {
                    val topBarTitle = when {
                        !isEditMode -> "澎湃记"
                        selectionState.selectedCount > 0 -> "已选择 ${selectionState.selectedCount} 项"
                        else -> "选择项目"
                    }
                    val hasSelectableItems = currentOrderIds.isNotEmpty() || currentGroupIds.isNotEmpty()
                    val isAllSelected = selectionState.isAllSelected(currentOrderIds, currentGroupIds)
                    if (navigationRailActive) {
                        MiuixTopBarButtonOverlay {
                            GlassTopAppBar(
                                title = topBarTitle,
                                expandable = false,
                                progressiveBlur = false,
                                backdrop = null,
                                scrollBehavior = topAppBarScrollBehavior,
                                titleAlpha = { if (isEditMode) 1f else railTitleAlpha() },
                                backgroundAlpha = { 0f },
                                navigationIcon = {
                                    if (isEditMode) {
                                        MiuixEditModeCloseButton(
                                            alwaysShowGlass = isContentScrolled,
                                            onExit = {
                                                performHaptic()
                                                selectionState.exit()
                                            },
                                        )
                                    }
                                },
                                actions = {
                                    MiuixEditModeActionButton(
                                        isEditMode = isEditMode,
                                        isAllSelected = isAllSelected,
                                        hasSelectableItems = hasSelectableItems,
                                        alwaysShowGlass = isContentScrolled,
                                        onEnterEditMode = {
                                            performHaptic()
                                            selectionState.enter()
                                        },
                                        onToggleSelectAll = {
                                            performHaptic()
                                            selectionState.toggleSelectAll(currentOrderIds, currentGroupIds)
                                        },
                                    )
                                },
                            )
                        }
                    } else {
                        MiuixTopBarButtonOverlay {
                            TopAppBar(
                                title = topBarTitle,
                                color = Color.Transparent,
                                scrollBehavior = topAppBarScrollBehavior,
                                centerObstructionStart = com.Badnng.moe.ui.miuix.LocalMiuixTopBarCenterObstructionStart.current,
                                navigationIcon = {
                                    if (isEditMode) {
                                        MiuixEditModeCloseButton(
                                            onExit = {
                                                performHaptic()
                                                selectionState.exit()
                                            },
                                        )
                                    } else {
                                        onExpandNavigationRail?.let {
                                            MiuixNavigationRailExpandButton(onClick = it)
                                        }
                                    }
                                },
                                actions = {
                                    // 普通态进入多选，多选态一键全选/取消全选
                                    MiuixEditModeActionButton(
                                        isEditMode = isEditMode,
                                        isAllSelected = isAllSelected,
                                        hasSelectableItems = hasSelectableItems,
                                        onEnterEditMode = {
                                            performHaptic()
                                            selectionState.enter()
                                        },
                                        onToggleSelectAll = {
                                            performHaptic()
                                            selectionState.toggleSelectAll(currentOrderIds, currentGroupIds)
                                        },
                                    )
                                }
                            )
                        }
                    }
                    captureBottomTabs()
                }
            }
        },
    ) { innerPadding ->
        // 将 backdrop 应用到内容区域，这样顶栏才能采样到背后的内容
        val contentModifier = if (backdrop != null) {
            Modifier.fillMaxSize().layerBackdrop(backdrop)
        } else {
            Modifier.fillMaxSize()
        }

        val cardCornerRadius = rememberMiuixConcentricCardCornerRadius()
        Box(modifier = contentModifier) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .miuixScrollModifiers(topAppBarScrollBehavior),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = pageContentBottomPadding,
                start = 12.dp,
                end = 12.dp
            )
        ) {
            if (selectedTab == 0) {
                // 待取页面
                if (filteredIncompleteGroups.isNotEmpty()) {
                    items(
                        items = filteredIncompleteGroups,
                        key = { "group_${it.id}" },
                        contentType = { "order_group" },
                    ) { group ->
                        val isSelectedProvider = remember(group.id) {
                            { selectionState.isGroupSelected(group.id) }
                        }
                        MiuixSelectableRow(
                            isEditMode = isEditMode,
                            isSelectedProvider = isSelectedProvider,
                            onToggleSelect = {
                                performHaptic()
                                selectionState.toggleGroup(group.id)
                            },
                            modifier = Modifier
                                .then(
                                    if (groupExpansionRunning) Modifier else Modifier.animateItem(
                                        placementSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                                    )
                                )
                                .padding(bottom = 12.dp),
                        ) {
                            CardMorphCard(
                                morphKey = groupMorphKey(group.id),
                                payload = group,
                                cornerRadius = cardCornerRadius,
                            ) {
                                MiuixOrderGroupCard(
                                    group = group,
                                    viewModel = viewModel,
                                    isExpanded = group.id in expandedGroupIds,
                                    onExpansionAnimationChange = { running ->
                                        if (running) animatingGroups[group.id] = true
                                        else animatingGroups.remove(group.id)
                                    },
                                    onExpandedChange = { expanded ->
                                        animatingGroups[group.id] = true
                                        onExpandedGroupsChange(
                                            if (expanded) expandedGroupIds + group.id
                                            else expandedGroupIds - group.id
                                        )
                                    },
                                    onClick = {
                                        if (isEditMode) {
                                            performHaptic()
                                            selectionState.toggleGroup(group.id)
                                        } else {
                                            onNavigateToGroupDetail(group.id)
                                        }
                                    },
                                    onOpenOrder = { order -> onNavigateToOrderDetail(order.id) },
                                    onMarkAllCompleted = {
                                        performHaptic()
                                        viewModel.markGroupAsCompleted(group.id)
                                    },
                                    onDeleteGroup = {
                                        performHaptic()
                                        viewModel.deleteGroup(group)
                                    },
                                    isEditMode = isEditMode,
                                    isSelectedProvider = isSelectedProvider,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // 单个订单（不属于任何组的）
                if (standaloneIncompleteOrders.isNotEmpty()) {
                    items(items = standaloneIncompleteOrders, key = { it.id }, contentType = { "order" }) { order ->
                        val isSelectedProvider = remember(order.id) {
                            { selectionState.isOrderSelected(order.id) }
                        }
                        MiuixSelectableRow(
                            isEditMode = isEditMode,
                            isSelectedProvider = isSelectedProvider,
                            onToggleSelect = {
                                performHaptic()
                                selectionState.toggleOrder(order.id)
                            },
                            modifier = Modifier
                                .then(
                                    if (groupExpansionRunning) Modifier else Modifier.animateItem(
                                        placementSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                                    )
                                )
                                .padding(bottom = 12.dp),
                        ) {
                            CardMorphCard(
                                morphKey = orderMorphKey(order.id),
                                payload = order,
                                cornerRadius = cardCornerRadius,
                            ) {
                                MiuixOrderCard(
                                    order = order,
                                    onClick = {
                                        if (isEditMode) {
                                            performHaptic()
                                            selectionState.toggleOrder(order.id)
                                        } else {
                                            onNavigateToOrderDetail(order.id)
                                        }
                                    },
                                    onMarkCompleted = {
                                        performHaptic()
                                        viewModel.markAsCompleted(order.id)
                                    },
                                    onDelete = {
                                        performHaptic()
                                        viewModel.deleteOrder(order)
                                    },
                                    onShowQr = { showQrCode(order) },
                                    isEditMode = isEditMode,
                                    isSelectedProvider = isSelectedProvider,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // 空状态
                if (standaloneIncompleteOrders.isEmpty() && filteredIncompleteGroups.isEmpty()) {
                    item(key = "incomplete_empty", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂无待取订单",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }

                // 悬浮工具栏高度在布局期由占位项补足，组合期不再反向读取 onSizeChanged。
                if (reserveToolbarSpace && !isEditMode) {
                    item(key = "toolbar_scroll_reserve", contentType = "toolbar_reserve") {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val measuredPx = if (homeToolbarHeightPx > 0) {
                                        homeToolbarHeightPx
                                    } else {
                                        toolbarReserveFallbackPx
                                    }
                                    val reservePx = measuredPx + toolbarReserveSpacingPx
                                    val placeable = measurable.measure(
                                        Constraints.fixed(constraints.maxWidth, reservePx),
                                    )
                                    layout(constraints.maxWidth, reservePx) {
                                        placeable.place(0, 0)
                                    }
                                },
                        )
                    }
                }
            } else {
                // 已取页面
                if (completedGroups.isNotEmpty()) {
                    item(key = "completed_groups_header", contentType = "header") {
                        SmallTitle(text = "已完成订单组")
                    }
                    items(
                        items = completedGroups,
                        key = { "completed_group_${it.id}" },
                        contentType = { "order_group" },
                    ) { group ->
                        val isSelectedProvider = remember(group.id) {
                            { selectionState.isGroupSelected(group.id) }
                        }
                        MiuixSelectableRow(
                            isEditMode = isEditMode,
                            isSelectedProvider = isSelectedProvider,
                            onToggleSelect = {
                                performHaptic()
                                selectionState.toggleGroup(group.id)
                            },
                            modifier = Modifier
                                .then(
                                    if (groupExpansionRunning) Modifier else Modifier.animateItem(
                                        placementSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                                    )
                                )
                                .padding(bottom = 12.dp),
                        ) {
                            CardMorphCard(
                                morphKey = groupMorphKey(group.id),
                                payload = group,
                                cornerRadius = cardCornerRadius,
                            ) {
                                MiuixOrderGroupCard(
                                    group = group,
                                    viewModel = viewModel,
                                    isExpanded = group.id in expandedGroupIds,
                                    onExpansionAnimationChange = { running ->
                                        if (running) animatingGroups[group.id] = true
                                        else animatingGroups.remove(group.id)
                                    },
                                    onExpandedChange = { expanded ->
                                        animatingGroups[group.id] = true
                                        onExpandedGroupsChange(
                                            if (expanded) expandedGroupIds + group.id
                                            else expandedGroupIds - group.id
                                        )
                                    },
                                    onClick = {
                                        if (isEditMode) {
                                            performHaptic()
                                            selectionState.toggleGroup(group.id)
                                        }
                                    },
                                    onOpenOrder = { order -> onNavigateToOrderDetail(order.id) },
                                    onMarkAllCompleted = { },
                                    onDeleteGroup = {
                                        performHaptic()
                                        viewModel.deleteGroup(group)
                                    },
                                    isCompleted = true,
                                    isEditMode = isEditMode,
                                    isSelectedProvider = isSelectedProvider
                                )
                            }
                        }
                    }
                }

                if (standaloneCompletedOrders.isNotEmpty()) {
                    item(key = "completed_orders_header", contentType = "header") {
                        SmallTitle(text = "已完成订单")
                    }
                    items(
                        items = standaloneCompletedOrders,
                        key = { "completed_${it.id}" },
                        contentType = { "order" },
                    ) { order ->
                        val isSelectedProvider = remember(order.id) {
                            { selectionState.isOrderSelected(order.id) }
                        }
                        MiuixSelectableRow(
                            isEditMode = isEditMode,
                            isSelectedProvider = isSelectedProvider,
                            onToggleSelect = {
                                performHaptic()
                                selectionState.toggleOrder(order.id)
                            },
                            modifier = Modifier
                                .then(
                                    if (groupExpansionRunning) Modifier else Modifier.animateItem(
                                        placementSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                                    )
                                )
                                .padding(bottom = 12.dp),
                        ) {
                            MiuixOrderCard(
                                order = order,
                                onClick = {
                                    if (isEditMode) {
                                        performHaptic()
                                        selectionState.toggleOrder(order.id)
                                    }
                                },
                                onMarkCompleted = { },
                                onDelete = {
                                    performHaptic()
                                    viewModel.deleteOrder(order)
                                },
                                onShowQr = { showQrCode(order) },
                                isCompleted = true,
                                isEditMode = isEditMode,
                                isSelectedProvider = isSelectedProvider
                            )
                        }
                    }
                }

                // 空状态
                if (standaloneCompletedOrders.isEmpty() && completedGroups.isEmpty()) {
                    item(key = "completed_empty", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂无已取订单",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }
            }
        }
        VerticalScrollBar(
            adapter = rememberScrollBarAdapter(lazyListState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            trackPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = if (isEditMode) editContentBottomPadding else bottomLayoutInfo.pageContentBottomPadding,
            ),
        )
        }
    }

    // HyperOS 风格单层底部悬浮多选操作栏与删除确认弹窗
    MiuixSelectionOverlay(
        state = selectionState,
        selectedTab = selectedTab,
        backdrop = backdrop,
        bottomPadding = editActionBottomPadding,
        onOverlayHeightPxChange = { selectionOverlayHeightPx = it },
        onPerformHaptic = performHaptic,
        onCompleteSelected = { selectionState.completeSelected(viewModel) },
        onDeleteSelected = {
            selectionState.deleteSelected(
                viewModel = viewModel,
                allOrders = incompleteOrders + completedOrders,
                allGroups = incompleteGroups + completedGroups,
            )
        },
    )

    // 主页：添加 + 身份码按钮
    // 悬浮底栏开启时：竖排，跟随底栏位置
    // 悬浮底栏关闭时：横排，靠右
    val isVertical = useFloatingNavBar
    val targetToolbarBias = when {
        !useFloatingNavBar -> 1f
        navAlignment == "left" -> -1f
        else -> 1f
    }
    val animatedToolbarBias by animateFloatAsState(
        targetValue = targetToolbarBias,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 260f),
        label = "homeToolbarBias"
    )
    val toolbarAlignment = if (useFloatingNavBar) {
        BiasAlignment(animatedToolbarBias, 1f)
    } else {
        Alignment.BottomEnd
    }
    val toolbarPadding = if (useFloatingNavBar) {
        PaddingValues(
            start = 24.dp,
            end = 24.dp,
            bottom = bottomLayoutInfo.toolbarBottomPadding
        )
    } else {
        PaddingValues(end = 16.dp, bottom = bottomLayoutInfo.toolbarBottomPadding)
    }

    val shadowClearance = 28.dp
    Box(
        modifier = Modifier
            .align(toolbarAlignment)
            .padding(toolbarPadding)
            .unclippedShadowBounds(shadowClearance)
            // 工具栏贴在屏幕底部，卡片一镜到底铺开时容器底边会扫过它、把图标切一半留在容器外，
            // 所以跟着底栏一起淡出。用 graphicsLayer 的 lambda 读系数：只在绘制阶段生效，
            // 不会让工具栏每帧重组；外层已通过 unclippedShadowBounds 扩展合成画布，不会裁切阴影。
            .graphicsLayer { alpha = bottomFade() },
    ) {
        AnimatedVisibility(
            visible = !hideQuickActionToolbar && !isEditMode && selectedTab == 0 && !isListScrolling && selectedOrderForQr == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.padding(shadowClearance)) {
                GlassFloatingToolbar(
                    modifier = Modifier.onSizeChanged { homeToolbarHeightPx = it.height },
                    backdrop = backdrop,
                    cornerRadius = 20.dp,
                    outSidePadding = PaddingValues(0.dp),
                ) {
            if (isVertical) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                IconButton(onClick = { performHaptic(); onAddClick() }) {
                    Icon(
                        imageVector = MiuixIcons.Glass.GlassAdd,
                        contentDescription = "添加",
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(onClick = { performHaptic(); openTaobaoIdentityEntry(context) }) {
                    Box {
                        Icon(
                            imageVector = MiuixIcons.Glass.GlassScan,
                            contentDescription = "淘宝身份码",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .align(Alignment.BottomEnd)
                                .background(Color(0xFFFF8A00), CircleShape)
                        )
                    }
                }
                IconButton(onClick = { performHaptic(); openPddIdentityEntry(context) }) {
                    Box {
                        Icon(
                            imageVector = MiuixIcons.Glass.GlassScan,
                            contentDescription = "拼多多身份码",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .align(Alignment.BottomEnd)
                                .background(Color(0xFFE53935), CircleShape)
                        )
                    }
                }
                }
            } else {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = { performHaptic(); onAddClick() }) {
                        Icon(
                            imageVector = MiuixIcons.Glass.GlassAdd,
                            contentDescription = "添加",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    IconButton(onClick = { performHaptic(); openTaobaoIdentityEntry(context) }) {
                        Box {
                            Icon(
                                imageVector = MiuixIcons.Glass.GlassScan,
                                contentDescription = "淘宝身份码",
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(Color(0xFFFF8A00), CircleShape)
                            )
                        }
                    }
                    IconButton(onClick = { performHaptic(); openPddIdentityEntry(context) }) {
                        Box {
                            Icon(
                                imageVector = MiuixIcons.Glass.GlassScan,
                                contentDescription = "拼多多身份码",
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(Color(0xFFE53935), CircleShape)
                            )
                        }
                    }
                }
            }
        }
            }
        }
    }

    selectedOrderForQr?.let { order ->
        MiuixQrCodeBottomSheet(
            order = order,
            performHaptic = performHaptic,
            onMarkCompleted = { viewModel.markAsCompleted(order.id) },
            onDismiss = {
                selectedOrderForQr = null
                onQrDialogVisibilityChange(false)
            },
        )
    }
    } // Box
}

@Composable
private fun MiuixQrCodeBottomSheet(
    order: OrderEntity,
    performHaptic: () -> Unit,
    onMarkCompleted: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val qrData = order.qrCodeData?.takeIf { it.isNotEmpty() }
    var qrBitmap by remember(qrData) {
        mutableStateOf(qrData?.let { peekQrCode(it, 512) })
    }
    LaunchedEffect(qrData) {
        qrData?.let { qrBitmap = loadQrCode(it, 512) }
    }
    val brandIconRes = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }
    var showSheet by remember(order.id) { mutableStateOf(true) }
    var completeAfterDismiss by remember(order.id) { mutableStateOf(false) }
    val customBrandIcon = rememberCustomBrandIcon(order.brandName)

    val scrollState = rememberScrollState()

    GlassBottomSheet(
        show = showSheet,
        backdrop = LocalPageBackdrop.current,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = Color.Transparent,
        title = "取餐二维码",
        allowDismiss = true,
        enableNestedScroll = true,
        onDismissRequest = { showSheet = false },
        onDismissFinished = {
            if (completeAfterDismiss && !order.isCompleted) {
                onMarkCompleted()
            }
            onDismiss()
        },
        scrollOffset = { scrollState.value.toFloat() },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .navigationBarsPadding()
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (customBrandIcon != null) {
                    Image(
                        bitmap = customBrandIcon,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    Icon(
                        painter = painterResource(brandIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = Color.Unspecified,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = order.brandName ?: "取餐码",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "取餐码",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = order.takeoutCode,
                color = MiuixTheme.colorScheme.primary,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 320.dp)
                    .aspectRatio(1f)
                    .background(Color.White, RoundedCornerShape(15.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = qrBitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "二维码",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Text(
                        text = "二维码生成失败",
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = {
                        performHaptic()
                        showSheet = false
                    },
                    role = GlassDialogButtonRole.Normal,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "关闭",
                        style = MiuixTheme.textStyles.button,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                GlassDialogButton(
                    onClick = {
                        performHaptic()
                        completeAfterDismiss = true
                        showSheet = false
                    },
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.weight(1f),
                    enabled = !order.isCompleted,
                ) {
                    Text(
                        text = "已完成",
                        style = MiuixTheme.textStyles.button,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixOrderGroupCard(
    group: OrderGroup,
    viewModel: OrderViewModel,
    onClick: () -> Unit,
    onOpenOrder: (OrderEntity) -> Unit,
    onMarkAllCompleted: () -> Unit,
    onDeleteGroup: () -> Unit = {},
    isCompleted: Boolean = false,
    isEditMode: Boolean = false,
    isSelectedProvider: () -> Boolean = { false },
    /** 展开态由外部持有：列表卡片与一镜到底叠加层里的镜像卡片必须共用同一份状态。 */
    isExpanded: Boolean = group.id in LocalCardMorphExpandedGroups.current,
    onExpandedChange: (Boolean) -> Unit = {},
    onExpansionAnimationChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isSelected = isSelectedProvider()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val hapticEnabled = remember(prefs) { prefs.getBoolean("haptic_enabled", true) }
    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val groupOrders by viewModel.getOrdersByGroupId(group.id).collectAsStateWithLifecycle()
    val shadowEnabled = groupMorphKey(group.id) !in LocalCardMorphActiveKeys.current

    // 定时状态
    val groupRequestCode = remember(group.id) { com.Badnng.moe.helper.NotificationScheduler.getGroupRequestCode(group.id) }
    var isScheduled by remember { mutableStateOf(com.Badnng.moe.helper.NotificationScheduler.isScheduled(context, groupRequestCode)) }
    var showTimePicker by remember { mutableStateOf(false) }

    val brandIconRes = remember(group.brandName, group.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, group.brandName, group.orderType)
    }

    val groupIconBitmap = rememberCustomBrandIcon(group.brandName, group.iconResName)

    // 展开态改由主页下发（见 LocalCardMorphExpandedGroups）：同一张卡在列表与叠加层里有
    // 两份 Compose 实例，实例私有的 rememberSaveable 不共享，叠加层那份永远画收起态。

    val cardCornerRadius = rememberMiuixConcentricCardCornerRadius()
    val subCardCornerRadius = rememberMiuixNestedCardCornerRadius(cardCornerRadius)
    val toggleBarCornerRadius = (cardCornerRadius - 10.dp).coerceIn(12.dp, 20.dp)
    val baseCardColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedCardColor = lerp(baseCardColor, MiuixTheme.colorScheme.primary, 0.14f)
    val groupCardColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) selectedCardColor else baseCardColor,
        label = "groupCardSelectedColor",
    )

    Card(
        modifier = modifier.fillMaxWidth().miuixReadableCardShadow(enabled = shadowEnabled, cornerRadius = cardCornerRadius),
        cornerRadius = cardCornerRadius,
        colors = CardDefaults.defaultColors(groupCardColor),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            // 顶部：图标 + 组名
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (groupIconBitmap != null) {
                    Image(
                        bitmap = groupIconBitmap,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(id = brandIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = Color.Unspecified
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = group.name,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 包含订单数
            Text(
                text = "包含 ${groupOrders.size} 个取件码",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )

            // 取件位置（从组内订单中获取第一个非空位置）
            val location = groupOrders.firstOrNull { !it.pickupLocation.isNullOrBlank() }?.pickupLocation
            if (!location.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = MiuixIcons.Regular.Location,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MiuixTheme.colorScheme.primary.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = location,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 按钮和展开区共用容器，内容间距由子卡片进度收回，避免最后一帧突然跳高。
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .squircleSurface(
                            if (isExpanded) MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                            else Color.Transparent,
                            toggleBarCornerRadius,
                        )
                        .clickable {
                            performHaptic()
                            if (!isEditMode) onExpandedChange(!isExpanded)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (isExpanded) "收起" else "展开查看详情",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.primary
                        )
                        val arrowRotation = animateFloatAsState(
                            targetValue = if (isExpanded) 180f else 0f
                        )
                        Icon(
                            MiuixIcons.Regular.ExpandMore,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { rotationZ = arrowRotation.value }
                        )
                    }
                }

                MiuixGroupExpansion(
                    expanded = isExpanded && !isEditMode,
                    items = groupOrders,
                    itemKey = { it.id },
                    onAnimationStateChange = onExpansionAnimationChange,
                ) { order, contentModifier ->
                    CardMorphCard(
                        morphKey = orderMorphKey(order.id),
                        payload = order,
                        cornerRadius = subCardCornerRadius,
                    ) {
                        MiuixGroupOrderItem(
                            order = order,
                            contentModifier = contentModifier,
                            onClick = { performHaptic(); onOpenOrder(order) },
                            onMarkCompleted = {
                                performHaptic()
                                viewModel.markAsCompleted(order.id)
                            },
                            cornerRadius = subCardCornerRadius,
                        )
                    }
                }
            }

            // 操作按钮（非编辑模式下显示；上方 8.dp 间距放进动画容器内部，
            // 避免多选收起最后一帧时外层 Column 间距突然撤销导致底部跳缩）。
            AnimatedVisibility(
                visible = !isEditMode,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Top,
                    clip = false,
                ) + fadeIn(
                    animationSpec = tween(durationMillis = 140, delayMillis = 110),
                ) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(durationMillis = 140, delayMillis = 110),
                ),
                exit = fadeOut(
                    animationSpec = tween(durationMillis = 80),
                ) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(durationMillis = 80),
                ) + shrinkVertically(
                    animationSpec = tween(durationMillis = 200, delayMillis = 60, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top,
                    clip = false,
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 把这 8dp 间距放进 AnimatedVisibility 内部：在 expand/shrink 中平滑过渡到 0px，
                    // 不会等到动画结束后突然撤掉而造成底部跳缩。
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isCompleted) {
                            Button(
                                onClick = onMarkAllCompleted,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColorsPrimary()
                            ) {
                                Text(
                                    text = "全部完成",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                        Button(
                            onClick = onDeleteGroup,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors()
                        ) {
                            Text(
                                text = "删除组",
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    // 再次推送实时通知 + 定时按钮
                    if (!isCompleted) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val notificationHelper = com.Badnng.moe.helper.NotificationHelper(context)
                        Row(
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    performHaptic()
                                    notificationHelper.showGroupNotification(group, groupOrders)
                                    com.Badnng.moe.wearable.WearableSyncManager
                                        .getInstance(context)
                                        .resendGroupToWatch(group, groupOrders)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColorsPrimary()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "再次推送实时通知",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .height(44.dp)
                                    .width(44.dp)
                                    .squircleSurface(
                                        if (isScheduled) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                                        16.dp,
                                    )
                                    .clickable {
                                        performHaptic()
                                        if (isScheduled) {
                                            com.Badnng.moe.helper.NotificationScheduler.cancel(context, groupRequestCode)
                                            isScheduled = false
                                            android.widget.Toast.makeText(context, "已取消定时", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            showTimePicker = true
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Regular.Alarm,
                                    contentDescription = "定时",
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 定时选择弹窗
    com.Badnng.moe.ui.component.MiuixScheduledNotificationSheet(
        show = showTimePicker,
        onDismiss = { showTimePicker = false },
        onSchedule = { triggerAtMillis ->
            com.Badnng.moe.helper.NotificationScheduler.scheduleGroup(context, group, triggerAtMillis)
            isScheduled = true
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
            val timeStr2 = String.format("%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
            android.widget.Toast.makeText(context, "已设置 $timeStr2 推送", android.widget.Toast.LENGTH_SHORT).show()
            showTimePicker = false
        }
    )
}

@Composable
private fun MiuixOrderCard(
    order: OrderEntity,
    onClick: () -> Unit,
    onMarkCompleted: () -> Unit,
    onDelete: () -> Unit,
    onShowQr: () -> Unit,
    isCompleted: Boolean = false,
    isEditMode: Boolean = false,
    isSelectedProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isSelected = isSelectedProvider()
    val timeStr = remember(order.createdAt) {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        sdf.format(Date(order.createdAt))
    }
    // 一镜到底转场的起点由外层 CardMorphCard 登记（几何 + 卡片内容），这里只管点击本身。
    val handleCardClick: () -> Unit = { onClick() }
    val shadowEnabled = orderMorphKey(order.id) !in LocalCardMorphActiveKeys.current

    val brandIconRes = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }

    // 定时状态
    val orderRequestCode = remember(order.id) { com.Badnng.moe.helper.NotificationScheduler.getOrderRequestCode(order.id) }
    var isScheduled by remember { mutableStateOf(com.Badnng.moe.helper.NotificationScheduler.isScheduled(context, orderRequestCode)) }
    var showTimePicker by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val hapticEnabled = remember(prefs) { prefs.getBoolean("haptic_enabled", true) }
    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val orderIconBitmap = rememberCustomBrandIcon(order.brandName)

    val cardCornerRadius = rememberMiuixConcentricCardCornerRadius()
    val baseCardColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedCardColor = lerp(baseCardColor, MiuixTheme.colorScheme.primary, 0.14f)
    val orderCardColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) selectedCardColor else baseCardColor,
        label = "orderCardSelectedColor",
    )

    Card(
        modifier = modifier.fillMaxWidth().miuixReadableCardShadow(enabled = shadowEnabled, cornerRadius = cardCornerRadius),
        cornerRadius = cardCornerRadius,
        colors = CardDefaults.defaultColors(orderCardColor),
        onClick = handleCardClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 顶部：图标 + 取餐码 + 二维码按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (orderIconBitmap != null) {
                        Image(
                            bitmap = orderIconBitmap,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = brandIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = Color.Unspecified
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (order.orderType == "快递") "取件码" else (order.brandName ?: "取餐码"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Text(
                            text = order.takeoutCode,
                            style = MiuixTheme.textStyles.title1,
                            fontWeight = FontWeight.ExtraBold,
                            color = MiuixTheme.colorScheme.primary
                        )
                        // 取件位置
                        if (!order.pickupLocation.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = MiuixIcons.Regular.Location,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MiuixTheme.colorScheme.primary.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = order.pickupLocation,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                // QR码按钮
                if (!order.qrCodeData.isNullOrEmpty()) {
                    IconButton(onClick = {
                        performHaptic()
                        onShowQr()
                    }) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Scan,
                            contentDescription = "二维码",
                            modifier = Modifier.size(24.dp),
                            tint = MiuixTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // 时间
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "时间: $timeStr",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )

            // 操作按钮（非编辑模式且未完成时显示）
            AnimatedVisibility(
                visible = !isEditMode && !isCompleted,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Top,
                    clip = false,
                ) + fadeIn(
                    animationSpec = tween(durationMillis = 140, delayMillis = 110),
                ) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(durationMillis = 140, delayMillis = 110),
                ),
                exit = fadeOut(
                    animationSpec = tween(durationMillis = 80),
                ) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(durationMillis = 80),
                ) + shrinkVertically(
                    animationSpec = tween(durationMillis = 200, delayMillis = 60, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top,
                    clip = false,
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onMarkCompleted,
                        modifier = Modifier.weight(1f).height(44.dp),
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        Text(
                            text = "完成",
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    Button(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).height(44.dp),
                        colors = ButtonDefaults.buttonColors()
                    ) {
                        Text(
                            text = "删除",
                            color = MiuixTheme.colorScheme.error,
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                // 再次推送实时通知 + 定时按钮
                val notificationHelper = com.Badnng.moe.helper.NotificationHelper(context)
                Row(
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            notificationHelper.showPromotedLiveUpdate(order)
                            com.Badnng.moe.wearable.WearableSyncManager
                                .getInstance(context)
                                .resendOrderToWatch(order)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "再次推送实时通知",
                            color = Color.White,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .width(44.dp)
                            .squircleSurface(
                                if (isScheduled) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                                16.dp,
                            )
                            .clickable {
                                performHaptic()
                                if (isScheduled) {
                                    com.Badnng.moe.helper.NotificationScheduler.cancel(context, orderRequestCode)
                                    isScheduled = false
                                    android.widget.Toast.makeText(context, "已取消定时", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    showTimePicker = true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Alarm,
                            contentDescription = "定时",
                            modifier = Modifier.size(20.dp),
                            tint = Color.White
                        )
                    }
                }
                }
            }
        }
    }

    // 定时选择弹窗
    com.Badnng.moe.ui.component.MiuixScheduledNotificationSheet(
        show = showTimePicker,
        onDismiss = { showTimePicker = false },
        onSchedule = { triggerAtMillis ->
            com.Badnng.moe.helper.NotificationScheduler.schedule(context, order, triggerAtMillis)
            isScheduled = true
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
            val timeStr2 = String.format("%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
            android.widget.Toast.makeText(context, "已设置 $timeStr2 推送", android.widget.Toast.LENGTH_SHORT).show()
            showTimePicker = false
        }
    )
}
