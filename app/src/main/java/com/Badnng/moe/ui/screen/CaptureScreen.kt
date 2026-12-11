package com.Badnng.moe.ui.screen

import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.Badnng.moe.receiver.ScheduledNotificationReceiver
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Inventory2 as OutlinedInventory2
import androidx.compose.material.icons.outlined.TaskAlt as OutlinedTaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.ui.component.Md3eNavigationRailExpandButton
import com.Badnng.moe.ui.screen.settings.SettingsPage
import com.Badnng.moe.ui.theme.Md3eShapes
import com.Badnng.moe.ui.theme.Md3eSpacing
import com.Badnng.moe.ui.theme.rememberExpressiveEffectsSpec
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Badnng.moe.R
import com.Badnng.moe.activity.MainActivity
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.helper.GroupScreenshotPaths
import com.Badnng.moe.helper.NotificationHelper
import com.Badnng.moe.helper.NotificationScheduler
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ui.component.rememberCustomBrandIcon

import com.Badnng.moe.viewmodel.OrderViewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.snapshotFlow

@Composable
fun CaptureScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    reselectTrigger: Int = 0,
    onExpandNavigationRail: (() -> Unit)? = null,
    onEditModeChange: (Boolean) -> Unit = {},
    onNavigateToDetail: (Any) -> Unit = {},
    onScrollStateChange: (Boolean) -> Unit = {}
) {
    val viewModel: OrderViewModel = viewModel()
    val incompleteOrders by viewModel.incompleteOrders.collectAsStateWithLifecycle()
    val completedOrders by viewModel.completedOrders.collectAsStateWithLifecycle()
    val incompleteGroups by viewModel.incompleteGroups.collectAsStateWithLifecycle()
    val completedGroups by viewModel.completedGroups.collectAsStateWithLifecycle()

    CaptureScreenContent(
        incompleteOrders = incompleteOrders,
        completedOrders = completedOrders,
        incompleteOrderGroups = incompleteGroups,
        completedOrderGroups = completedGroups,
        onMarkCompleted = { viewModel.markAsCompleted(it) },
        onMarkMultipleCompleted = { ids ->
            ids.forEach { viewModel.markAsCompleted(it) }
        },
        onDeleteOrder = { viewModel.deleteOrder(it) },
        onDeleteMultiple = { ids ->
            ids.forEach { id ->
                val order = (incompleteOrders + completedOrders).find { it.id == id }
                order?.let { viewModel.deleteOrder(it) }
            }
        },
        onClearAllCompleted = {
            viewModel.deleteCompletedOrders()
            viewModel.deleteCompletedGroups()
        },
        onMarkGroupCompleted = { groupId -> viewModel.markGroupAsCompleted(groupId) },
        onDeleteGroup = { group -> viewModel.deleteGroup(group) },
        onEditModeChange = onEditModeChange,
        onNavigateToDetail = onNavigateToDetail,
        onScrollStateChange = onScrollStateChange,
        onExpandNavigationRail = onExpandNavigationRail,
        reselectTrigger = reselectTrigger,
        modifier = modifier,
        bottomPadding = bottomPadding,
    )
}

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun CaptureScreenContent(
    incompleteOrders: List<OrderEntity>,
    completedOrders: List<OrderEntity>,
    incompleteOrderGroups: List<OrderGroup>,
    completedOrderGroups: List<OrderGroup>,
    onMarkCompleted: (String) -> Unit,
    onMarkMultipleCompleted: (Set<String>) -> Unit,
    onDeleteOrder: (OrderEntity) -> Unit,
    onDeleteMultiple: (Set<String>) -> Unit,
    onClearAllCompleted: () -> Unit,
    onMarkGroupCompleted: (Long) -> Unit,
    onDeleteGroup: (OrderGroup) -> Unit,
    onEditModeChange: (Boolean) -> Unit,
    onNavigateToDetail: (Any) -> Unit,
    onScrollStateChange: (Boolean) -> Unit = {},
    onExpandNavigationRail: (() -> Unit)? = null,
    reselectTrigger: Int = 0,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val viewModel: OrderViewModel = viewModel()
    var showCompletedOnly by remember { mutableStateOf(false) }
    var orderToDelete by remember { mutableStateOf<OrderEntity?>(null) }
    var selectedOrderForQr by remember { mutableStateOf<OrderEntity?>(null) }
    var highlightOrderId by remember { mutableStateOf<String?>(null) }

    var isEditMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var selectedGroupIds by remember { mutableStateOf(setOf<Long>()) }
    var showMultiDeleteConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showMergeGroupDialog by remember { mutableStateOf(false) }
    var expandedGroupId by remember { mutableStateOf<Long?>(null) }

    var showCategoryFilters by remember { mutableStateOf(false) }
    val categoryOptions = remember { listOf("全部", "餐食", "饮品", "快递") }
    var selectedCategory by remember { mutableStateOf("全部") }

    // 获取所有组
    val allGroups = remember(
        showCompletedOnly, selectedCategory, incompleteOrderGroups, completedOrderGroups
    ) {
        val baseGroups = if (showCompletedOnly) completedOrderGroups else incompleteOrderGroups
        if (showCompletedOnly || selectedCategory == "全部") baseGroups
        else baseGroups.filter { it.orderType == selectedCategory }
    }

    // 获取所有订单
    val allOrders = remember(showCompletedOnly, selectedCategory, incompleteOrders, completedOrders) {
        val baseList = if (showCompletedOnly) completedOrders else incompleteOrders
        if (showCompletedOnly || selectedCategory == "全部") baseList
        else baseList.filter { it.orderType == selectedCategory }
    }

    // 直接根据订单的groupId字段来判断是否属于某个组
    val standaloneOrders = remember(allOrders, allGroups) {
        allOrders.filter { order -> order.groupId == null }
    }

    val context = LocalContext.current
    LaunchedEffect(incompleteOrders, completedOrders, incompleteOrderGroups, completedOrderGroups) {
        BrandIconResolver.prewarmCustomIconBitmaps(
            context,
            buildList {
                incompleteOrders.forEach { add(it.brandName) }
                completedOrders.forEach { add(it.brandName) }
                incompleteOrderGroups.forEach { add(it.brandName) }
                completedOrderGroups.forEach { add(it.brandName) }
            },
        )
    }
    // 定时推送状态集中到屏幕级维护：卡片只读自己 requestCode 的派生态，广播到达时定点更新。
    var scheduledCodes by remember { mutableStateOf(emptySet<Int>()) }
    // 每次本地增删定时都递增，IO 扫描完成后若版本已变化会重新触发扫描，避免旧结果覆盖新状态。
    var scheduledSyncVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val requestCode = intent?.getIntExtra("request_code", 0) ?: 0
                if (intent?.hasExtra("request_code") == true) {
                    scheduledCodes = scheduledCodes - requestCode
                    scheduledSyncVersion++
                }
            }
        }
        val filter = IntentFilter(ScheduledNotificationReceiver.ACTION_SCHEDULED_NOTIFICATION_FIRED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val knownScheduledRequestCodes = remember(incompleteOrders, incompleteOrderGroups) {
        buildSet {
            incompleteOrders.forEach { add(NotificationScheduler.getOrderRequestCode(it.id)) }
            incompleteOrderGroups.forEach { add(NotificationScheduler.getGroupRequestCode(it.id)) }
        }
    }
    LaunchedEffect(knownScheduledRequestCodes, scheduledSyncVersion) {
        scheduledCodes = withContext(Dispatchers.IO) {
            knownScheduledRequestCodes.filterTo(mutableSetOf()) { code ->
                NotificationScheduler.isScheduled(context, code)
            }
        }
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val hapticEnabled = remember(prefs) { prefs.getBoolean("haptic_enabled", true) }

    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val spatialSizeSpec = rememberExpressiveSpatialSpec<IntSize>()
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasSelectableItems = standaloneOrders.isNotEmpty() || allGroups.isNotEmpty()

    val completedListState = rememberLazyListState()
    val incompleteListState = rememberLazyListState()
    val activity = context as? MainActivity

    LaunchedEffect(reselectTrigger) {
        if (reselectTrigger > 0) {
            val activeListState = if (showCompletedOnly) completedListState else incompleteListState
            activeListState.animateScrollToItem(0)
            onScrollStateChange(false)
        }
    }

    LaunchedEffect(isEditMode) {
        onEditModeChange(isEditMode)
    }

    // 切换待取/已取时重置滚动状态与多选状态
    LaunchedEffect(showCompletedOnly) {
        onScrollStateChange(false)
        selectedIds = emptySet()
        selectedGroupIds = emptySet()
    }

    // 滚动方向检测：向下滚动时隐藏底栏和FAB，向上滚动时显示
    LaunchedEffect(incompleteListState) {
        var prevIndex = 0
        var prevOffset = 0
        snapshotFlow {
            val idx = incompleteListState.firstVisibleItemIndex
            val off = incompleteListState.firstVisibleItemScrollOffset
            Triple(idx, off, incompleteListState.canScrollForward)
        }.collect { (index, offset, canScrollForward) ->
            if (!showCompletedOnly) {
                if (index != prevIndex || offset != prevOffset) {
                    val down = index > prevIndex || (index == prevIndex && offset > prevOffset)
                    if (down && canScrollForward) onScrollStateChange(true)
                    else if (!down) onScrollStateChange(false)
                    prevIndex = index
                    prevOffset = offset
                }
            }
        }
    }

    LaunchedEffect(completedListState) {
        var prevIndex = 0
        var prevOffset = 0
        snapshotFlow {
            val idx = completedListState.firstVisibleItemIndex
            val off = completedListState.firstVisibleItemScrollOffset
            Triple(idx, off, completedListState.canScrollForward)
        }.collect { (index, offset, canScrollForward) ->
            if (showCompletedOnly) {
                if (index != prevIndex || offset != prevOffset) {
                    val down = index > prevIndex || (index == prevIndex && offset > prevOffset)
                    if (down && canScrollForward) onScrollStateChange(true)
                    else if (!down) onScrollStateChange(false)
                    prevIndex = index
                    prevOffset = offset
                }
            }
        }
    }

    LaunchedEffect(activity?.intentToProcess, incompleteOrders, completedOrders) {
        val intent = activity?.intentToProcess
        if (intent?.hasExtra("highlight_order_id") == true) {
            val orderId = intent.getStringExtra("highlight_order_id")
            val isOrderCompleted = completedOrders.any { it.id == orderId }
            val isOrderIncomplete = incompleteOrders.any { it.id == orderId }

            if (isOrderCompleted || isOrderIncomplete) {
                showCompletedOnly = isOrderCompleted
                highlightOrderId = orderId
                delay(500)
                highlightOrderId = null
                if (intent.getBooleanExtra("show_qr_detail", false) == false) {
                    activity.intentToProcess = null
                }
            }
        }
    }

    LaunchedEffect(activity?.intentToProcess, incompleteOrderGroups, completedOrderGroups) {
        val intent = activity?.intentToProcess
        if (intent?.getBooleanExtra("show_group_detail", false) == true) {
            val groupId = intent.getLongExtra("highlight_group_id", -1L)
            val isCompletedGroup = completedOrderGroups.any { it.id == groupId }
            val isIncompleteGroup = incompleteOrderGroups.any { it.id == groupId }
            if (isCompletedGroup || isIncompleteGroup) {
                showCompletedOnly = isCompletedGroup
                expandedGroupId = groupId
                activity?.intentToProcess = null
            }
        }
    }

    val headerBackgroundColor = MaterialTheme.colorScheme.background
    val headerScrolledColor = MaterialTheme.colorScheme.surfaceContainer

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .nestedScroll(topBarScrollBehavior.nestedScrollConnection)
        ) {
            Surface(
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val fraction = topBarScrollBehavior.state.overlappedFraction.coerceIn(0f, 1f)
                        drawRect(lerp(headerBackgroundColor, headerScrolledColor, fraction))
                    },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MediumFlexibleTopAppBar(
                        modifier = Modifier
                            .widthIn(max = Md3eSpacing.MaxContentWidth)
                            .fillMaxWidth(),
                        title = {
                            val selectedCount = selectedIds.size + selectedGroupIds.size
                            Text(
                                text = when {
                                    !isEditMode -> "澎湃记"
                                    selectedCount > 0 -> "已选择 $selectedCount 项"
                                    else -> "选择项目"
                                },
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                            )
                        },
                        navigationIcon = {
                            if (isEditMode) {
                                IconButton(onClick = {
                                    performHaptic()
                                    isEditMode = false
                                    selectedIds = emptySet()
                                    selectedGroupIds = emptySet()
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "退出管理模式",
                                    )
                                }
                            } else {
                                onExpandNavigationRail?.let { onExpand ->
                                    Md3eNavigationRailExpandButton(onClick = onExpand)
                                }
                            }
                        },
                        actions = {
                            if (isEditMode) {
                                val isAllSelected = hasSelectableItems &&
                                    selectedIds.size == standaloneOrders.size &&
                                    selectedGroupIds.size == allGroups.size
                                TextButton(
                                    enabled = hasSelectableItems,
                                    onClick = {
                                        performHaptic()
                                        if (isAllSelected) {
                                            selectedIds = emptySet()
                                            selectedGroupIds = emptySet()
                                        } else {
                                            selectedIds = standaloneOrders.mapTo(mutableSetOf()) { it.id }
                                            selectedGroupIds = allGroups.mapTo(mutableSetOf()) { it.id }
                                        }
                                    },
                                ) {
                                    Text(if (isAllSelected) "取消全选" else "全选")
                                }
                            } else {
                                IconButton(onClick = {
                                    performHaptic()
                                    isEditMode = true
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.SettingsSuggest,
                                        contentDescription = "管理记录",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        },
                        scrollBehavior = topBarScrollBehavior,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                        ),
                    )

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = Md3eSpacing.MaxContentWidth)
                                .fillMaxWidth()
                                .padding(
                                    start = Md3eSpacing.ScreenHorizontal,
                                    end = Md3eSpacing.ScreenHorizontal,
                                    top = 4.dp,
                                    bottom = 10.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(
                                ButtonGroupDefaults.ConnectedSpaceBetween,
                            ),
                        ) {
                            ToggleButton(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.RadioButton },
                                checked = !showCompletedOnly,
                                enabled = !isEditMode,
                                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                onCheckedChange = {
                                    performHaptic()
                                    if (!showCompletedOnly) {
                                        showCategoryFilters = !showCategoryFilters
                                    } else {
                                        showCompletedOnly = false
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (!showCompletedOnly) {
                                        Icons.Filled.Inventory2
                                    } else {
                                        Icons.Outlined.OutlinedInventory2
                                    },
                                    contentDescription = null,
                                )
                                Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                                Text(
                                    text = "待取 ${incompleteOrders.size}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            ToggleButton(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.RadioButton },
                                checked = showCompletedOnly,
                                enabled = !isEditMode,
                                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                onCheckedChange = {
                                    performHaptic()
                                    showCompletedOnly = true
                                    showCategoryFilters = false
                                },
                            ) {
                                Icon(
                                    imageVector = if (showCompletedOnly) {
                                        Icons.Filled.TaskAlt
                                    } else {
                                        Icons.Outlined.OutlinedTaskAlt
                                    },
                                    contentDescription = null,
                                )
                                Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                                Text(
                                    text = "已取 ${completedOrders.size}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showCategoryFilters && !showCompletedOnly && !isEditMode,
                        enter = expandVertically(
                            animationSpec = spatialSizeSpec,
                        ) + fadeIn(
                            animationSpec = effectsFloatSpec,
                        ),
                        exit = shrinkVertically(
                            animationSpec = spatialSizeSpec,
                        ) + fadeOut(
                            animationSpec = effectsFloatSpec,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = Md3eSpacing.MaxContentWidth)
                                    .fillMaxWidth()
                                    .padding(
                                        start = Md3eSpacing.ScreenHorizontal,
                                        end = Md3eSpacing.ScreenHorizontal,
                                        bottom = 8.dp,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categoryOptions.forEach { category ->
                                    FilterChip(
                                        selected = selectedCategory == category,
                                        onClick = {
                                            performHaptic()
                                            selectedCategory = category
                                        },
                                        label = { Text(category) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = showCompletedOnly,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "listTransition",
                transitionSpec = {
                    fadeIn(animationSpec = effectsFloatSpec) togetherWith fadeOut(animationSpec = effectsFloatSpec)
                }
            ) { currentShowCompletedOnly ->
                val currentStandaloneOrders = standaloneOrders
                val currentAllGroups = allGroups
                val currentState = if (currentShowCompletedOnly) {
                    completedListState
                } else {
                    incompleteListState
                }
                val constrainedRowModifier = Modifier
                    .widthIn(max = Md3eSpacing.MaxContentWidth)
                    .fillMaxWidth()

                Box(modifier = Modifier.fillMaxSize()) {
                    if (currentStandaloneOrders.isEmpty() && currentAllGroups.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (currentShowCompletedOnly) "暂无已取订单" else "暂无待取订单",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = currentState,
                            modifier = Modifier.fillMaxSize().verticalScrollbar(currentState, 6.dp),
                            verticalArrangement = Arrangement.spacedBy(Md3eSpacing.CardGap),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = navigationBarBottom + bottomPadding + if (isEditMode) 112.dp else 32.dp,
                                start = Md3eSpacing.ScreenHorizontal,
                                end = Md3eSpacing.ScreenHorizontal,
                            ),
                        ) {
                            if (currentAllGroups.isNotEmpty()) {
                                if (currentShowCompletedOnly) {
                                    item(key = "completed_groups_header", contentType = "header") {
                                        Text(
                                            text = "已完成订单组",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = constrainedRowModifier
                                                .padding(start = 4.dp, top = 4.dp)
                                                .semantics { heading() },
                                        )
                                    }
                                }
                                items(
                                    items = currentAllGroups,
                                    key = { "group_${it.id}" },
                                    contentType = { "order_group" },
                                ) { group ->
                                    val groupRequestCode = NotificationScheduler.getGroupRequestCode(group.id)
                                    val isScheduledState = remember(groupRequestCode) {
                                        derivedStateOf { groupRequestCode in scheduledCodes }
                                    }
                                    OrderGroupCard(
                                        group = group,
                                        onClick = { onNavigateToDetail(group) },
                                        onOpenOrder = { order -> onNavigateToDetail(order) },
                                        onMarkAllCompleted = { performHaptic(); onMarkGroupCompleted(group.id) },
                                        onDeleteGroup = { performHaptic(); onDeleteGroup(group) },
                                        initiallyExpanded = expandedGroupId == group.id,
                                        onInitialExpandConsumed = {
                                            if (expandedGroupId == group.id) {
                                                expandedGroupId = null
                                            }
                                        },
                                        isEditMode = isEditMode,
                                        isSelectable = isEditMode,
                                        isSelectedProvider = { selectedGroupIds.contains(group.id) },
                                        onSelectionChange = { checked ->
                                            performHaptic()
                                            if (checked) {
                                                selectedGroupIds = selectedGroupIds + group.id
                                            } else {
                                                selectedGroupIds = selectedGroupIds - group.id
                                            }
                                        },
                                        isScheduledProvider = { isScheduledState.value },
                                        onScheduledChange = { scheduled ->
                                            scheduledCodes = if (scheduled) {
                                                scheduledCodes + groupRequestCode
                                            } else {
                                                scheduledCodes - groupRequestCode
                                            }
                                            scheduledSyncVersion++
                                        },
                                        modifier = constrainedRowModifier.animateItem(
                                            placementSpec = spatialOffsetSpec,
                                        ),
                                    )
                                }
                            }

                            if (currentStandaloneOrders.isNotEmpty()) {
                                if (currentShowCompletedOnly) {
                                    item(key = "completed_orders_header", contentType = "header") {
                                        Text(
                                            text = "已完成订单",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = constrainedRowModifier
                                                .padding(start = 4.dp, top = 4.dp)
                                                .semantics { heading() },
                                        )
                                    }
                                }
                                items(
                                    items = currentStandaloneOrders,
                                    key = { it.id },
                                    contentType = { "order" },
                                ) { order ->
                                    val orderRequestCode = NotificationScheduler.getOrderRequestCode(order.id)
                                    val isScheduledState = remember(orderRequestCode) {
                                        derivedStateOf { orderRequestCode in scheduledCodes }
                                    }
                                    OrderCard(
                                        order = order,
                                        onMarkCompleted = { performHaptic(); onMarkCompleted(order.id) },
                                        onDelete = { performHaptic(); orderToDelete = order },
                                        onShowQr = {
                                            performHaptic()
                                            prewarmQrCode(order.qrCodeData)
                                            selectedOrderForQr = order
                                        },
                                        isCompleted = currentShowCompletedOnly,
                                        isHighlighted = highlightOrderId == order.id,
                                        isEditMode = isEditMode,
                                        isSelectedProvider = { selectedIds.contains(order.id) },
                                        onSelectionChange = { checked ->
                                            performHaptic()
                                            if (checked) selectedIds += order.id
                                            else selectedIds -= order.id
                                        },
                                        isScheduledProvider = { isScheduledState.value },
                                        onScheduledChange = { scheduled ->
                                            scheduledCodes = if (scheduled) {
                                                scheduledCodes + orderRequestCode
                                            } else {
                                                scheduledCodes - orderRequestCode
                                            }
                                            scheduledSyncVersion++
                                        },
                                        onNavigateToDetail = onNavigateToDetail,
                                        modifier = constrainedRowModifier.animateItem(
                                            placementSpec = spatialOffsetSpec,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // MD3E 底部悬浮多选操作栏（参考 MiuixSelectionOverlay，避免顶部挤压列表）
        Md3eCaptureSelectionBar(
            isEditMode = isEditMode,
            showCompletedOnly = showCompletedOnly,
            hasCompletedOrders = completedOrders.isNotEmpty(),
            selectedIdsProvider = { selectedIds },
            selectedGroupIdsProvider = { selectedGroupIds },
            onCompleteSelected = {
                performHaptic()
                onMarkMultipleCompleted(selectedIds)
                selectedGroupIds.forEach { groupId -> onMarkGroupCompleted(groupId) }
                selectedIds = emptySet()
                selectedGroupIds = emptySet()
                isEditMode = false
            },
            onDeleteSelected = {
                performHaptic()
                showMultiDeleteConfirm = true
            },
            onMergeSelected = {
                performHaptic()
                showMergeGroupDialog = true
            },
            onClearAllCompleted = {
                performHaptic()
                showClearAllConfirm = true
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (orderToDelete != null) {
            DeleteConfirmDialog(onDismiss = { orderToDelete = null }, onConfirm = { orderToDelete?.let { onDeleteOrder(it) }; orderToDelete = null })
        }

        if (showMultiDeleteConfirm) {
            DeleteConfirmDialog(title = "确认删除所选？", description = "确定要删除选中的 ${selectedIds.size + selectedGroupIds.size} 条记录吗？该操作不可撤销！", onDismiss = { showMultiDeleteConfirm = false }, onConfirm = {
                onDeleteMultiple(selectedIds)
                selectedGroupIds.forEach { groupId ->
                    val group = allGroups.find { it.id == groupId }
                    group?.let { onDeleteGroup(it) }
                }
                selectedIds = emptySet()
                selectedGroupIds = emptySet()
                isEditMode = false
                showMultiDeleteConfirm = false
            })
        }

        if (showClearAllConfirm) {
            DeleteConfirmDialog(title = "确认清空？", description = "确定要清空所有已完成的记录吗？该操作不可撤销！", onDismiss = { showClearAllConfirm = false }, onConfirm = { onClearAllCompleted(); isEditMode = false; showClearAllConfirm = false })
        }

        if (showMergeGroupDialog) {
            MergeGroupDialog(
                existingGroups = incompleteOrderGroups,
                selectedOrderCount = selectedIds.size,
                onDismiss = { showMergeGroupDialog = false },
                onConfirm = { mode, groupName, targetGroupId, iconResName ->
                    performHaptic()
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val db = com.Badnng.moe.data.db.OrderDatabase.getDatabase(context)
                            val orderDao = db.orderDao()
                            val groupDao = db.orderGroupDao()

                            // 收集所有需要合并的订单（仅 standalone 订单）
                            val ordersToMerge = mutableListOf<com.Badnng.moe.data.db.OrderEntity>()

                            for (orderId in selectedIds) {
                                orderDao.getOrderById(orderId)?.let { ordersToMerge.add(it) }
                            }

                            if (ordersToMerge.isEmpty()) return@withContext

                            if (mode == "new" && groupName != null) {
                                // 创建新组
                                val firstOrder = ordersToMerge.first()
                                val newGroup = com.Badnng.moe.data.db.OrderGroup(
                                    name = groupName,
                                    orderType = firstOrder.orderType,
                                    brandName = firstOrder.brandName,
                                    screenshotPath = firstOrder.screenshotPath,
                                    screenshotPathsJson = GroupScreenshotPaths.encode(
                                        ordersToMerge.map(OrderEntity::screenshotPath),
                                    ),
                                    sourceApp = firstOrder.sourceApp,
                                    sourcePackage = firstOrder.sourcePackage,
                                    recognizedText = firstOrder.recognizedText,
                                    createdAt = System.currentTimeMillis(),
                                    iconResName = iconResName,
                                    pickupLocation = ordersToMerge.mapNotNull { it.pickupLocation?.takeIf(String::isNotBlank) }.distinct().singleOrNull(),
                                    isManualGroup = true,
                                )
                                val groupId = groupDao.insertGroup(newGroup)
                                for (order in ordersToMerge) {
                                    orderDao.update(order.copy(groupId = groupId))
                                }
                                groupDao.updateOrderCount(groupId, ordersToMerge.size)
                            } else if (mode == "existing" && targetGroupId != null) {
                                // 添加到已有组
                                groupDao.getGroupById(targetGroupId)?.let { targetGroup ->
                                    groupDao.updateGroup(targetGroup.copy(
                                        screenshotPath = targetGroup.screenshotPath.ifBlank {
                                            ordersToMerge.first().screenshotPath
                                        },
                                        screenshotPathsJson = GroupScreenshotPaths.encode(
                                            GroupScreenshotPaths.all(targetGroup) +
                                                ordersToMerge.map(OrderEntity::screenshotPath),
                                        ),
                                        isManualGroup = true,
                                    ))
                                }
                                for (order in ordersToMerge) {
                                    orderDao.update(order.copy(groupId = targetGroupId))
                                }
                                // 重新计算组的订单数
                                val count = groupDao.getOrderCountInGroup(targetGroupId)
                                groupDao.updateOrderCount(targetGroupId, count)
                            }
                        }
                        selectedIds = emptySet()
                        selectedGroupIds = emptySet()
                        isEditMode = false
                        showMergeGroupDialog = false
                    }
                }
            )
        }

        if (selectedOrderForQr != null) {
            QrCodeDialog(order = selectedOrderForQr!!, onDismiss = { selectedOrderForQr = null })
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eCaptureSelectionBar(
    isEditMode: Boolean,
    showCompletedOnly: Boolean,
    hasCompletedOrders: Boolean,
    selectedIdsProvider: () -> Set<String>,
    selectedGroupIdsProvider: () -> Set<Long>,
    onCompleteSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onMergeSelected: () -> Unit,
    onClearAllCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    AnimatedVisibility(
        visible = isEditMode,
        enter = slideInVertically(animationSpec = spatialOffsetSpec) { it } +
            fadeIn(animationSpec = effectsFloatSpec),
        exit = slideOutVertically(animationSpec = spatialOffsetSpec) { it } +
            fadeOut(animationSpec = effectsFloatSpec),
        modifier = modifier
            .windowInsetsPadding(
                WindowInsets.systemBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Bottom),
            )
            .padding(horizontal = Md3eSpacing.ScreenHorizontal, vertical = 16.dp),
    ) {
        // 选择集合只在这里读取，避免屏幕顶层随每次勾选重组。
        val selectedIds = selectedIdsProvider()
        val selectedGroupIds = selectedGroupIdsProvider()
        val totalSelectedCount = selectedIds.size + selectedGroupIds.size
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = Md3eShapes.FloatingBar,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (totalSelectedCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!showCompletedOnly) {
                            Button(
                                onClick = onCompleteSelected,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text("完成($totalSelectedCount)")
                            }
                        }
                        FilledTonalButton(
                            onClick = onDeleteSelected,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("删除($totalSelectedCount)")
                        }
                    }
                    if (selectedIds.size > 1 && !showCompletedOnly) {
                        OutlinedButton(
                            onClick = onMergeSelected,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text("合并为组(${selectedIds.size})")
                        }
                    }
                } else if (showCompletedOnly && hasCompletedOrders) {
                    FilledTonalButton(
                        onClick = onClearAllCompleted,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("清空全部已完成记录")
                    }
                } else {
                    Text(
                        text = "点击卡片即可选择项目",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QrCodeDialog(order: OrderEntity, onDismiss: () -> Unit) {
    val qrData = order.qrCodeData?.takeIf { it.isNotEmpty() }
    var qrBitmap by remember(qrData) {
        mutableStateOf(qrData?.let { peekQrCode(it, 512) })
    }
    LaunchedEffect(qrData) {
        qrData?.let { qrBitmap = loadQrCode(it, 512) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        modifier = Modifier.fillMaxWidth(0.85f).widthIn(max = 420.dp),
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (order.orderType == "快递") "取件码" else "取餐码",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = order.takeoutCode,
                    style = MaterialTheme.typography.headlineMediumEmphasized.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "请向商家出示此码",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .aspectRatio(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (qrBitmap != null) Color.White else MaterialTheme.colorScheme.surfaceContainer)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = qrBitmap
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "二维码",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            text = "暂无数据",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    )
}

// 可选图标列表：资源名 to 显示名
private val AVAILABLE_GROUP_ICONS = listOf(
    "ic_mcdonalds" to "麦当劳",
    "ic_kfc" to "肯德基",
    "ic_luckin" to "瑞幸",
    "ic_heytea" to "喜茶",
    "ic_starbucks" to "星巴克",
    "ic_chagee" to "霸王茶姬",
    "ic_goodme" to "古茗",
    "ic_mixue" to "蜜雪冰城",
    "ic_cotti" to "库迪",
    "ic_chabaidao" to "茶百道",
    "ic_naixue" to "奈雪的茶",
    "ic_burger_king" to "汉堡王",
    "ic_tastien" to "塔斯汀",
    "ic_sf_express" to "顺丰",
    "ic_cainiao" to "菜鸟",
    "ic_hive_box" to "丰巢",
    "ic_china_post" to "中国邮政",
    "ic_hushang_ayi" to "沪上阿姨",
    "ic_coco" to "CoCo",
    "ic_wallace" to "华莱士",
    "ic_lao_xiang_ji" to "老乡鸡",
    "ic_yidiandian" to "一点点",
    "ic_sto" to "申通",
    "ic_zto" to "中通",
    "ic_yto" to "圆通",
    "ic_yunda" to "韵达",
    "ic_drink" to "饮品",
    "ic_package" to "快递",
    "ic_restaurant" to "餐食"
)

private data class GroupIconOption(
    val resName: String,
    val displayName: String,
    val resId: Int,
)

@Composable
fun MergeGroupDialog(
    existingGroups: List<OrderGroup>,
    selectedOrderCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (mode: String, groupName: String?, targetGroupId: Long?, iconResName: String?) -> Unit
) {
    var mergeMode by remember { mutableStateOf("new") }
    var groupName by remember { mutableStateOf("") }
    var selectedExistingGroupId by remember { mutableStateOf<Long?>(null) }
    var selectedIcon by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    // 资源 ID 一次性预映射，避免网格每个 item 反复 getIdentifier。
    val iconOptions = remember(context) {
        AVAILABLE_GROUP_ICONS.map { (resName, displayName) ->
            GroupIconOption(
                resName = resName,
                displayName = displayName,
                resId = context.resources.getIdentifier(resName, "drawable", context.packageName),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("合并为组") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "将 $selectedOrderCount 条选中记录合并",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mergeMode == "new",
                        onClick = { mergeMode = "new" },
                        label = { Text("创建新组") },
                    )
                    FilterChip(
                        selected = mergeMode == "existing",
                        onClick = { mergeMode = "existing" },
                        label = { Text("添加到已有组") },
                    )
                }

                if (mergeMode == "new") {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("组名称") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 图标选择
                    Text(
                        text = "选择图标",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 200.dp),
                    ) {
                        items(
                            count = iconOptions.size,
                            key = { iconOptions[it].resName },
                            contentType = { "group_icon" },
                        ) { index ->
                            val option = iconOptions[index]
                            val resName = option.resName
                            val displayName = option.displayName
                            val resId = option.resId
                            val isSelected = selectedIcon == resName

                            Surface(
                                onClick = {
                                    selectedIcon = if (isSelected) null else resName
                                },
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected)
                                    MaterialTheme.colorScheme.primaryContainer
                                else
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier.aspectRatio(1f),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    if (resId != 0) {
                                        Icon(
                                            painter = painterResource(id = resId),
                                            contentDescription = displayName,
                                            modifier = Modifier.size(28.dp),
                                            tint = Color.Unspecified,
                                        )
                                    }
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (existingGroups.isEmpty()) {
                        Text(
                            text = "暂无已有组",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            existingGroups.forEach { group ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable { selectedExistingGroupId = group.id }
                                        .then(
                                            if (selectedExistingGroupId == group.id)
                                                Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                                            else Modifier
                                        )
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selectedExistingGroupId == group.id,
                                        onClick = { selectedExistingGroupId = group.id },
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${group.name} (${group.orderCount}单)",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (mergeMode == "new" && groupName.isNotBlank()) {
                        onConfirm("new", groupName, null, selectedIcon)
                    } else if (mergeMode == "existing" && selectedExistingGroupId != null) {
                        onConfirm("existing", null, selectedExistingGroupId, null)
                    }
                },
                enabled = (mergeMode == "new" && groupName.isNotBlank()) ||
                        (mergeMode == "existing" && selectedExistingGroupId != null)
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OrderQuickViewDialog(order: OrderEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isExpress = order.orderType == "快递"
    val label = if (isExpress) "取件码" else "取餐码"

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 460.dp),
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val customIconBitmap = rememberCustomBrandIcon(order.brandName)
                    val brandIconRes = remember(order.brandName, order.orderType) {
                        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
                    }
                    if (customIconBitmap != null) {
                        Image(
                            bitmap = customIconBitmap,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = brandIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = Color.Unspecified
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = order.brandName ?: if (isExpress) "快递" else "取餐码",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = order.takeoutCode,
                    style = MaterialTheme.typography.headlineLargeEmphasized.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )

                if (!order.pickupLocation.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = order.pickupLocation!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "请向商家出示此码",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Text(
                    text = "截图副本",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (ScreenshotStorage.exists(context, order.screenshotPath)) {
                    AsyncImage(
                        model = ScreenshotStorage.imageModel(order.screenshotPath),
                        contentDescription = "原图",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .clip(MaterialTheme.shapes.medium),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = R.drawable.note),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "暂无图片数据",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    )
}

private data class QrCacheKey(val content: String, val size: Int)

// 小容量内存 LRU：只服务于当前点开的二维码，不为列表全量订单预生成。
private val qrCodeCache = LruCache<QrCacheKey, Bitmap>(8)

private val qrCodeWarmupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

internal fun peekQrCode(content: String, size: Int = 512): Bitmap? =
    qrCodeCache.get(QrCacheKey(content, size))

/** 点击二维码入口时先预热，弹层动画开始时通常已命中缓存。 */
internal fun prewarmQrCode(content: String?, size: Int = 512) {
    if (content.isNullOrEmpty() || peekQrCode(content, size) != null) return
    qrCodeWarmupScope.launch {
        loadQrCode(content, size)
    }
}

internal suspend fun loadQrCode(content: String, size: Int = 512): Bitmap? {
    peekQrCode(content, size)?.let { return it }
    return withContext(Dispatchers.Default) {
        qrCodeCache.get(QrCacheKey(content, size)) ?: runCatching {
            generateQrCode(content, size)
        }.getOrNull()?.also { bitmap ->
            qrCodeCache.put(QrCacheKey(content, size), bitmap)
        }
    }
}

fun generateQrCode(content: String, size: Int): Bitmap {
    val hints: MutableMap<EncodeHintType, Any> = EnumMap(EncodeHintType::class.java)
    hints[EncodeHintType.CHARACTER_SET] = "UTF-8"; hints[EncodeHintType.MARGIN] = 0
    val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    val width = bitMatrix.width; val height = bitMatrix.height
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) { pixels[offset + x] = if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    }
    // 二维码只有黑白两色，RGB_565 足够且内存减半。
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565); bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    return bitmap
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun OrderGroupCard(
    group: OrderGroup,
    onClick: () -> Unit,
    onMarkAllCompleted: () -> Unit,
    onDeleteGroup: () -> Unit,
    onOpenOrder: (OrderEntity) -> Unit = {},
    initiallyExpanded: Boolean = false,
    onInitialExpandConsumed: () -> Unit = {},
    isEditMode: Boolean = false,
    isSelectable: Boolean = false,
    isSelectedProvider: () -> Boolean = { false },
    onSelectionChange: (Boolean) -> Unit = {},
    isScheduledProvider: () -> Boolean = { false },
    onScheduledChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val viewModel: OrderViewModel = viewModel()
    // 选择态在卡片内部读取，避免屏幕顶层随勾选集合重组。
    val isSelected = isSelectedProvider()
    val isScheduled = isScheduledProvider()
    val effectsColorSpec = rememberExpressiveEffectsSpec<Color>()
    val groupCardColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = effectsColorSpec,
        label = "md3eGroupCardColor",
    )
    var isExpanded by rememberSaveable(group.id) { mutableStateOf(initiallyExpanded) }
    LaunchedEffect(initiallyExpanded) {
        if (initiallyExpanded) {
            isExpanded = true
            onInitialExpandConsumed()
        }
    }
    val timeStr = remember(group.createdAt) { val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()); sdf.format(Date(group.createdAt)) }
    val groupIconBitmap = rememberCustomBrandIcon(group.brandName, group.iconResName)
    val groupIconRes = remember(group.brandName, group.orderType, group.iconResName) {
        if (group.iconResName != null) {
            val customResId = context.resources.getIdentifier(group.iconResName, "drawable", context.packageName)
            if (customResId != 0) return@remember customResId
        }
        BrandIconResolver.resolveBuiltinFallbackResId(context, group.brandName, group.orderType)
    }

    // 获取组内的订单列表
    val groupOrders by viewModel.getOrdersByGroupId(group.id).collectAsStateWithLifecycle()
    val groupLocation = remember(groupOrders) {
        groupOrders.firstOrNull { !it.pickupLocation.isNullOrBlank() }?.pickupLocation
    }

    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val hapticEnabled = remember(prefs) { prefs.getBoolean("haptic_enabled", true) }

    val performHaptic = {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val spatialSizeSpec = rememberExpressiveSpatialSpec<IntSize>()
    val spatialFloatSpec = rememberExpressiveSpatialSpec<Float>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()

    Card(
        onClick = {
            performHaptic()
            if (isEditMode && isSelectable) {
                onSelectionChange(!isSelected)
            } else {
                onClick()
            }
        },
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = groupCardColor),
        border = if (isEditMode && isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        shape = Md3eShapes.Card,
    ) {
        Column(
            modifier = Modifier.padding(Md3eSpacing.CardPadding),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (groupIconBitmap != null) {
                    Image(bitmap = groupIconBitmap, contentDescription = null, modifier = Modifier.size(32.dp))
                } else {
                    Icon(painter = painterResource(id = groupIconRes), contentDescription = null, modifier = Modifier.size(32.dp), tint = Color.Unspecified)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "包含 ${groupOrders.size} 个取件码",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isEditMode && isSelectable) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                    )
                }
            }

            if (!groupLocation.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = groupLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "时间: $timeStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(8.dp))
            // 展开区按钮（紧跟在基本信息后，参考 Miuix 组卡片结构）
            Surface(
                onClick = {
                    performHaptic()
                    if (!isEditMode) {
                        isExpanded = !isExpanded
                    }
                },
                shape = MaterialTheme.shapes.medium,
                color = if (isExpanded) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (isExpanded) "收起" else "展开查看详情",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (isExpanded) 180f else 0f,
                        animationSpec = spatialFloatSpec,
                        label = "groupArrowRotation",
                    )
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "收起详情" else "展开详情",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp).rotate(arrowRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded && !isEditMode,
                enter = fadeIn(animationSpec = effectsFloatSpec) +
                    expandVertically(animationSpec = spatialSizeSpec, expandFrom = Alignment.Top),
                exit = fadeOut(animationSpec = effectsFloatSpec) +
                    shrinkVertically(animationSpec = spatialSizeSpec, shrinkTowards = Alignment.Top),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (groupOrders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                groupOrders.forEachIndexed { index, order ->
                                    Md3eGroupedOrderRow(
                                        order = order,
                                        onClick = {
                                            performHaptic()
                                            onOpenOrder(order)
                                        },
                                    )
                                    if (index < groupOrders.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isEditMode,
                enter = fadeIn(animationSpec = effectsFloatSpec) + expandVertically(animationSpec = spatialSizeSpec),
                exit = fadeOut(animationSpec = effectsFloatSpec) + shrinkVertically(animationSpec = spatialSizeSpec),
            ) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!group.isCompleted) {
                            Button(
                                onClick = { performHaptic(); onMarkAllCompleted() },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("全部完成")
                            }
                            FilledTonalButton(
                                onClick = { performHaptic(); onDeleteGroup() },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("删除组")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { performHaptic(); onDeleteGroup() },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("删除组")
                            }
                        }
                    }

                    if (!group.isCompleted) {
                        var showGroupTimePicker by remember { mutableStateOf(false) }
                        val groupRequestCode = remember(group.id) { NotificationScheduler.getGroupRequestCode(group.id) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SplitButtonDefaults.LeadingButton(
                                onClick = {
                                    performHaptic()
                                    val notificationGroup = OrderGroup(
                                        id = group.id,
                                        name = group.name,
                                        orderType = group.orderType,
                                        brandName = group.brandName,
                                        screenshotPath = group.screenshotPath,
                                        recognizedText = group.recognizedText,
                                        sourceApp = group.sourceApp
                                    )
                                    NotificationHelper(context).showGroupNotification(notificationGroup, groupOrders)
                                    com.Badnng.moe.wearable.WearableSyncManager
                                        .getInstance(context)
                                        .resendGroupToWatch(notificationGroup, groupOrders)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Icon(Icons.Default.NotificationAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("再次推送实时通知", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            SplitButtonDefaults.TrailingButton(
                                checked = isScheduled,
                                onCheckedChange = {
                                    performHaptic()
                                    if (isScheduled) {
                                        NotificationScheduler.cancel(context, groupRequestCode)
                                        onScheduledChange(false)
                                        Toast.makeText(context, "已取消定时", Toast.LENGTH_SHORT).show()
                                    } else {
                                        showGroupTimePicker = true
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isScheduled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isScheduled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = if (isScheduled) "取消定时推送" else "设置定时推送",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (showGroupTimePicker) {
                            ScheduledNotificationSheet(
                                onDismiss = { showGroupTimePicker = false },
                                onSchedule = { triggerAtMillis ->
                                    NotificationScheduler.scheduleGroup(context, group, triggerAtMillis)
                                    onScheduledChange(true)
                                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
                                    val timeStr2 = String.format("%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
                                    Toast.makeText(context, "已设置 $timeStr2 推送", Toast.LENGTH_SHORT).show()
                                    showGroupTimePicker = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eGroupedOrderRow(
    order: OrderEntity,
    onClick: () -> Unit,
) {
    val timeStr = remember(order.createdAt) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(order.createdAt))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (order.orderType == "快递") "取件码" else (order.brandName ?: "取餐码"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = order.takeoutCode,
                style = MaterialTheme.typography.titleLargeEmphasized.copy(fontFeatureSettings = "tnum"),
                color = if (order.isCompleted) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            if (!order.pickupLocation.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = order.pickupLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "时间: $timeStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (order.isCompleted) {
            Text(
                text = "已完成",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "查看识别详情",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OrderCard(
    order: OrderEntity,
    onMarkCompleted: () -> Unit,
    onDelete: () -> Unit,
    onShowQr: () -> Unit,
    isCompleted: Boolean,
    isHighlighted: Boolean = false,
    isEditMode: Boolean = false,
    isSelectedProvider: () -> Boolean = { false },
    onSelectionChange: (Boolean) -> Unit = {},
    isScheduledProvider: () -> Boolean = { false },
    onScheduledChange: (Boolean) -> Unit = {},
    showRealtimeNotification: Boolean = true,
    modifier: Modifier = Modifier,
    onNavigateToDetail: (Any) -> Unit = {}
) {
    val context = LocalContext.current
    // 选择态在卡片内部读取，避免屏幕顶层随勾选集合重组。
    val isSelected = isSelectedProvider()
    val isScheduled = isScheduledProvider()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val highlightSpec = rememberExpressiveEffectsSpec<Color>()
    val spatialSizeSpec = rememberExpressiveSpatialSpec<IntSize>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()
    val orderCardColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = highlightSpec,
        label = "md3eOrderCardColor",
    )
    val timeStr = remember(order.createdAt) { val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()); sdf.format(Date(order.createdAt)) }
    val orderIconBitmap = rememberCustomBrandIcon(order.brandName)
    val orderIconRes = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }
    val highlightColor by animateColorAsState(
        targetValue = if (isHighlighted || (isEditMode && isSelected)) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = highlightSpec,
        label = "highlight",
    )

    Card(
        onClick = {
            performHaptic()
            if (isEditMode) {
                onSelectionChange(!isSelected)
            } else {
                onNavigateToDetail(order)
            }
        },
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = orderCardColor),
        border = when {
            isHighlighted -> BorderStroke(2.dp, highlightColor)
            isEditMode && isSelected -> BorderStroke(1.5.dp, highlightColor)
            else -> null
        },
        shape = Md3eShapes.Card,
    ) {
        Column(
            modifier = Modifier.padding(Md3eSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (orderIconBitmap != null) {
                        Image(bitmap = orderIconBitmap, contentDescription = null, modifier = Modifier.size(32.dp))
                    } else {
                        Icon(painter = painterResource(id = orderIconRes), contentDescription = null, modifier = Modifier.size(32.dp), tint = Color.Unspecified)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (order.orderType == "快递") "取件码" else (order.brandName ?: "取餐码"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = order.takeoutCode,
                            style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontFeatureSettings = "tnum"),
                            color = if (isCompleted && !showRealtimeNotification) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            textDecoration = if (isCompleted && order.orderType == "快递") {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                        )
                        if (!order.pickupLocation.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = order.pickupLocation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isEditMode) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = null,
                        )
                    } else {
                        if (!order.qrCodeData.isNullOrEmpty()) {
                            IconButton(onClick = onShowQr) {
                                Icon(
                                    Icons.Default.QrCode,
                                    contentDescription = "显示二维码",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        if (isCompleted) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "已完成",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = "时间: $timeStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AnimatedVisibility(
                visible = !isEditMode,
                enter = fadeIn(animationSpec = effectsFloatSpec) + expandVertically(animationSpec = spatialSizeSpec),
                exit = fadeOut(animationSpec = effectsFloatSpec) + shrinkVertically(animationSpec = spatialSizeSpec),
            ) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isCompleted) {
                            Button(
                                onClick = onMarkCompleted,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes(),
                            ) { Text("完成") }
                            FilledTonalButton(
                                onClick = onDelete,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                shapes = ButtonDefaults.shapes(),
                            ) { Text("删除") }
                        } else {
                            FilledTonalButton(
                                onClick = onDelete,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                shapes = ButtonDefaults.shapes(),
                            ) { Text("删除") }
                        }
                    }

                    if (!isCompleted && showRealtimeNotification) {
                        var showTimePicker by remember { mutableStateOf(false) }
                        val orderRequestCode = remember(order.id) { NotificationScheduler.getOrderRequestCode(order.id) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SplitButtonDefaults.LeadingButton(
                                onClick = {
                                    performHaptic()
                                    NotificationHelper(context).showPromotedLiveUpdate(order)
                                    com.Badnng.moe.wearable.WearableSyncManager
                                        .getInstance(context)
                                        .resendOrderToWatch(order)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Icon(Icons.Default.NotificationAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("再次推送实时通知", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            SplitButtonDefaults.TrailingButton(
                                checked = isScheduled,
                                onCheckedChange = {
                                    performHaptic()
                                    if (isScheduled) {
                                        NotificationScheduler.cancel(context, orderRequestCode)
                                        onScheduledChange(false)
                                        Toast.makeText(context, "已取消定时", Toast.LENGTH_SHORT).show()
                                    } else {
                                        showTimePicker = true
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isScheduled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isScheduled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = if (isScheduled) "取消定时推送" else "设置定时推送",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (showTimePicker) {
                            ScheduledNotificationSheet(
                                onDismiss = { showTimePicker = false },
                                onSchedule = { triggerAtMillis ->
                                    NotificationScheduler.schedule(context, order, triggerAtMillis)
                                    onScheduledChange(true)
                                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
                                    val timeStr2 = String.format("%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
                                    Toast.makeText(context, "已设置 $timeStr2 推送", Toast.LENGTH_SHORT).show()
                                    showTimePicker = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeleteConfirmDialog(
    title: String = "确认删除？",
    description: String = "删除后将无法找回此条记录，确定要继续吗？",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(text = title, textAlign = TextAlign.Center)
        },
        text = {
            Text(text = description, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text("删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text("取消")
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
    )
}

@Composable
fun Modifier.verticalScrollbar(state: LazyListState, width: Dp = 6.dp, color: Color = Color.Unspecified): Modifier {
    val resolvedColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.outlineVariant else color
    return this then VerticalScrollbarElement(state, width, resolvedColor)
}

private data class VerticalScrollbarElement(
    val state: LazyListState,
    val width: Dp,
    val color: Color,
) : ModifierNodeElement<VerticalScrollbarNode>() {
    override fun create(): VerticalScrollbarNode = VerticalScrollbarNode(state, width, color)

    override fun update(node: VerticalScrollbarNode) {
        node.state = state
        node.width = width
        node.color = color
        node.invalidateDraw()
    }
}

private class VerticalScrollbarNode(
    var state: LazyListState,
    var width: Dp,
    var color: Color,
) : Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        drawContent()
        val layoutInfo = state.layoutInfo
        if ((state.canScrollForward || state.canScrollBackward) && layoutInfo.visibleItemsInfo.isNotEmpty()) {
            val viewportHeight = size.height; val totalItemsCount = layoutInfo.totalItemsCount
            val gapPx = 12.dp.toPx(); val barWidthPx = width.toPx()
            val averageItemHeight = layoutInfo.visibleItemsInfo.sumOf { it.size } / layoutInfo.visibleItemsInfo.size.toFloat()
            val totalContentHeight = (averageItemHeight * totalItemsCount) + (gapPx * (totalItemsCount - 1)) + layoutInfo.beforeContentPadding + layoutInfo.afterContentPadding
            val scrollOffset = state.firstVisibleItemIndex * (averageItemHeight + gapPx) + state.firstVisibleItemScrollOffset
            val scrollbarHeight = ((viewportHeight / totalContentHeight) * viewportHeight).coerceIn(32.dp.toPx(), viewportHeight)
            val scrollProgress = (scrollOffset / (totalContentHeight - viewportHeight).coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawRoundRect(color = color.copy(alpha = 0.6f), topLeft = Offset(size.width - barWidthPx - 2.dp.toPx(), (viewportHeight - scrollbarHeight) * scrollProgress), size = Size(barWidthPx, scrollbarHeight), cornerRadius = CornerRadius(barWidthPx / 2))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduledNotificationSheet(
    onDismiss: () -> Unit,
    onSchedule: (Long) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    var showCustomTimePicker by remember { mutableStateOf(false) }
    val initialNotificationTime = remember {
        java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.MINUTE, 5)
        }
    }
    val timePickerState = rememberTimePickerState(
        initialHour = initialNotificationTime.get(java.util.Calendar.HOUR_OF_DAY),
        initialMinute = initialNotificationTime.get(java.util.Calendar.MINUTE)
    )

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { true }
    )
    val spatialOffsetSpec = rememberExpressiveSpatialSpec<IntOffset>()
    val effectsFloatSpec = rememberExpressiveEffectsSpec<Float>()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        sheetMaxWidth = 640.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "选择推送时间",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )

            AnimatedContent(
                targetState = showCustomTimePicker,
                transitionSpec = {
                    (fadeIn(animationSpec = effectsFloatSpec) + slideInVertically(
                        initialOffsetY = { it / 4 },
                        animationSpec = spatialOffsetSpec
                    )) togetherWith (fadeOut(animationSpec = effectsFloatSpec) + slideOutVertically(
                        targetOffsetY = { -it / 4 },
                        animationSpec = spatialOffsetSpec
                    )) using SizeTransform(clip = false)
                },
                label = "timePickerSwitch"
            ) { customMode ->
                if (!customMode) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "快速选择",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val presets = listOf(
                            "5 分钟" to 5L,
                            "10 分钟" to 10L,
                            "30 分钟" to 30L,
                            "1 小时" to 60L,
                            "2 小时" to 120L
                        )

                        presets.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { (label, minutes) ->
                                    OutlinedButton(
                                        onClick = {
                                            performHaptic()
                                            val triggerAt = System.currentTimeMillis() + minutes * 60 * 1000
                                            onSchedule(triggerAt)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shapes = ButtonDefaults.shapes()
                                    ) {
                                        Text(label)
                                    }
                                }
                                if (row.size < 2) Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        HorizontalDivider()

                        FilledTonalButton(
                            onClick = { performHaptic(); showCustomTimePicker = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("自定义时间")
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TimePicker(state = timePickerState, modifier = Modifier.fillMaxWidth())

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { performHaptic(); showCustomTimePicker = false },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text("返回")
                            }
                            FilledTonalButton(
                                onClick = {
                                    performHaptic()
                                    val now = java.util.Calendar.getInstance()
                                    val target = java.util.Calendar.getInstance().apply {
                                        set(java.util.Calendar.HOUR_OF_DAY, timePickerState.hour)
                                        set(java.util.Calendar.MINUTE, timePickerState.minute)
                                        set(java.util.Calendar.SECOND, 0)
                                        set(java.util.Calendar.MILLISECOND, 0)
                                    }
                                    if (target.before(now)) {
                                        target.add(java.util.Calendar.DAY_OF_MONTH, 1)
                                    }
                                    onSchedule(target.timeInMillis)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text("确认")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
