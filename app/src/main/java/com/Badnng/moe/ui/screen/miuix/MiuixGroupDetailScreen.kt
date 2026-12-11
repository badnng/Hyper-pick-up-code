package com.Badnng.moe.ui.screen.miuix

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.Badnng.moe.data.db.OrderDatabase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.helper.GroupScreenshotPaths
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.component.ScreenshotCornerPercents
import com.Badnng.moe.ui.component.formatOrderTime
import com.Badnng.moe.ui.component.rememberCustomBrandIcon
import com.Badnng.moe.ui.component.rememberFirstScreenshotAspectRatio
import com.Badnng.moe.ui.component.rememberScreenshotAspectRatio
import com.Badnng.moe.ui.component.toRoundedCornerShape
import com.Badnng.moe.ui.miuix.MiuixBlurredBar
import com.Badnng.moe.ui.miuix.MiuixTopBar
import com.Badnng.moe.ui.miuix.miuixReadableCardShadow
import com.Badnng.moe.ui.miuix.miuixScrollModifiers
import com.Badnng.moe.ui.miuix.rememberMiuixBackdrop
import com.Badnng.moe.ui.miuix.rememberMiuixConcentricCardCornerRadius
import com.Badnng.moe.ui.screen.FullScreenImageDialog
import com.Badnng.moe.ui.screen.rememberDisplayCornerPercents
import com.Badnng.moe.ui.screen.shareOriginalScreenshot
import com.Badnng.moe.ui.screen.openPddIdentityEntry
import com.Badnng.moe.ui.screen.openTaobaoIdentityEntry
import com.Badnng.moe.viewmodel.OrderViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiuixGroupDetailScreen(
    group: OrderGroup,
    orders: List<OrderEntity>,
    completedCount: Int,
    totalCount: Int,
    // 全屏统一由 MiuixHomeScreen 持有的 activity 作用域实例传入：本页在双栏面板、
    // NavDisplay 入口与一镜到底叠加层三处共用同一份实现，内部再新建会拿到多个实例。
    orderViewModel: OrderViewModel,
    onBack: () -> Unit,
    onMarkAllCompleted: () -> Unit,
    onMarkOrderCompleted: (OrderEntity) -> Unit,
    onOpenOrder: (OrderEntity) -> Unit,
    supportingPane: Boolean = false,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val preferences = remember(context) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
    val hapticEnabled = remember(preferences) {
        preferences.getBoolean("haptic_enabled", true)
    }
    val performHaptic = {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val db = remember(context) { OrderDatabase.getDatabase(context) }
    val observedGroup by db.orderGroupDao()
        .observeGroupById(group.id)
        .collectAsStateWithLifecycle(initialValue = group)
    val currentGroup = observedGroup ?: group
    val allIncompleteGroups by orderViewModel.incompleteGroups.collectAsStateWithLifecycle()
    LaunchedEffect(observedGroup) {
        if (observedGroup == null) {
            onBack()
        }
    }
    var showRenameDialog by remember(group.id) { mutableStateOf(false) }
    var showSplitConfirm by remember(group.id) { mutableStateOf(false) }
    var managingOrder by remember(group.id) { mutableStateOf<OrderEntity?>(null) }

    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberMiuixBackdrop()
    val blurEnabled = backdrop != null
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenshotPreviewMaxHeight = remember(configuration.screenHeightDp) {
        (configuration.screenHeightDp * 0.50f).dp.coerceIn(240.dp, 460.dp)
    }
    val screenshotCornerPercents = rememberDisplayCornerPercents()
    var expandedTopBarHeightPx by remember(group.id) { mutableIntStateOf(0) }
    val screenshotPaths = remember(context, currentGroup.screenshotPath, currentGroup.screenshotPathsJson, orders) {
        GroupScreenshotPaths.all(currentGroup, orders)
            .filter { ScreenshotStorage.exists(context, it) }
    }
    LaunchedEffect(screenshotPaths) {
        ScreenshotStorage.prefetchDecodedBounds(context, screenshotPaths)
    }
    var fullScreenImagePath by remember(group.id) { mutableStateOf<String?>(null) }
    var originalExpanded by remember(group.id) { mutableStateOf(false) }
    var isScreenshotStackActive by remember(group.id) { mutableStateOf(false) }
    var rootOriginInRoot by remember(group.id) { mutableStateOf(Offset.Zero) }
    var activeStackOverlay by remember(group.id) { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f
    // 订单列表增删/移动时的位移动画规格（空间动画走 defaultSpatialSpec）；
    // 只做 placement：不给子项加 animateContentSize，避免完成态高度变化让 CardMorph
    // 登记矩形逐帧变化、与转场起点尺寸不一致（placement 位移会被登记的位置如实反映）。
    val itemPlacementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOriginInRoot = it.positionInRoot() },
    ) {
        Scaffold(
        topBar = {
            Box(Modifier.onSizeChanged { size ->
                if (size.height > expandedTopBarHeightPx) expandedTopBarHeightPx = size.height
            }) {
                MiuixBlurredBar(
                    backdrop = backdrop,
                    blurEnabled = blurEnabled,
                    progressive = true,
                    collapseProgress = { topAppBarScrollBehavior.state.collapsedFraction },
                ) {
                    MiuixTopBar(
                        title = "订单组详情",
                        color = Color.Transparent,
                        scrollBehavior = topAppBarScrollBehavior,
                        expandedTitleTopPadding = if (supportingPane) 0.dp else 12.dp,
                        navigationIcon = {
                            LocalAppUi.current.topBarBackButton(onBack, supportingPane)
                        },
                        actions = {
                            if (completedCount < totalCount) {
                                com.Badnng.moe.ui.miuix.MiuixTopBarGlassIconButton(
                                    onClick = { performHaptic(); onMarkAllCompleted() },
                                ) {
                                    Icon(
                                        MiuixIcons.Symbol.Ok.vector(),
                                        contentDescription = "全部完成",
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val topBarHeight = if (expandedTopBarHeightPx > 0) {
            with(density) { expandedTopBarHeightPx.toDp() }
        } else {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 120.dp
        }
        Box(
            modifier = if (backdrop != null) {
                Modifier.fillMaxSize().layerBackdrop(backdrop)
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixScrollModifiers(topAppBarScrollBehavior),
                userScrollEnabled = !isScreenshotStackActive,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = maxOf(innerPadding.calculateTopPadding(), topBarHeight) + 12.dp,
                    bottom = bottomPadding + if (supportingPane) 24.dp else 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (screenshotPaths.isNotEmpty()) {
                    item(key = "groupScreenshotStack") {
                        MiuixGroupScreenshotStack(
                            paths = screenshotPaths,
                            maxHeight = screenshotPreviewMaxHeight,
                            corners = screenshotCornerPercents,
                            rootOriginProvider = { rootOriginInRoot },
                            isActiveProvider = { isScreenshotStackActive },
                            onHaptic = performHaptic,
                            onActiveChange = { isScreenshotStackActive = it },
                            onOverlayChange = { activeStackOverlay = it },
                            onOpenFullScreen = { path ->
                                performHaptic()
                                fullScreenImagePath = path
                            },
                            onShare = { path ->
                                performHaptic()
                                shareOriginalScreenshot(context, path)
                            },
                        )
                    }
                }
                item(key = "groupSummary") {
                    MiuixGroupSummary(
                        group = currentGroup,
                        completedCount = completedCount,
                        totalCount = totalCount,
                        progress = progress,
                    )
                }
                item(key = "groupManageActions") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "重命名分组",
                            onClick = { performHaptic(); showRenameDialog = true },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "拆分分组",
                            onClick = { performHaptic(); showSplitConfirm = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item { SmallTitle(text = "订单列表") }
                if (orders.isEmpty()) {
                    item {
                        Card(modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow()) {
                            Text(
                                text = "暂无订单",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(orders, key = OrderEntity::id) { order ->
                        // 子订单卡片同样登记一镜到底：这一页可能正由叠加层绘制（组卡片铺开后落在这里），
                        // 点开后是叠在它上面的第二条会话。点击本身仍走 onOpenOrder，由调用方决定
                        // 「能 morph 就 morph、否则按原来的方式开详情」。
                        val itemCornerRadius = rememberMiuixConcentricCardCornerRadius()
                        Box(
                            modifier = Modifier
                                .animateItem(placementSpec = itemPlacementSpec)
                                .padding(horizontal = 12.dp),
                        ) {
                            // 转场登记框紧贴卡片本身，避免把边距也画成卡片底色。
                            CardMorphCard(
                                morphKey = orderMorphKey(order.id),
                                payload = order,
                                cornerRadius = itemCornerRadius,
                            ) {
                                MiuixGroupOrderItem(
                                    order = order,
                                    onClick = { performHaptic(); onOpenOrder(order) },
                                    onMarkCompleted = {
                                        performHaptic()
                                        onMarkOrderCompleted(order)
                                    },
                                    cornerRadius = itemCornerRadius,
                                    onManageGroup = {
                                        performHaptic()
                                        managingOrder = order
                                    },
                                )
                            }
                        }
                    }
                }
                if (currentGroup.orderType == "快递") {
                    item { SmallTitle(text = "身份码快捷入口") }
                    item {
                        Card(modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow()) {
                            ArrowPreference(
                                title = "淘宝身份码",
                                summary = "打开淘宝菜鸟身份码",
                                onClick = { performHaptic(); openTaobaoIdentityEntry(context) },
                            )
                            ArrowPreference(
                                title = "拼多多身份码",
                                summary = "打开拼多多快递身份码",
                                onClick = { performHaptic(); openPddIdentityEntry(context) },
                            )
                        }
                    }
                }
                item { SmallTitle(text = "来源信息") }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MiuixGroupInfoRow("取件地点", currentGroup.pickupLocation ?: "未指定")
                            MiuixGroupInfoRow("来源应用", currentGroup.sourceApp ?: "未记录")
                            MiuixGroupInfoRow("来源包名", currentGroup.sourcePackage ?: "未记录")
                            MiuixGroupInfoRow("创建时间", formatOrderTime(currentGroup.createdAt))
                            MiuixGroupInfoRow("订单组 ID", currentGroup.id.toString(), monospace = true)
                        }
                    }
                }
                item { SmallTitle(text = "原文记录") }
                item {
                    val originalText = currentGroup.recognizedText.ifBlank { "未记录" }
                    Card(
                        modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow(),
                        onClick = { performHaptic(); originalExpanded = !originalExpanded },
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (originalExpanded) "收起原文" else "展开原文",
                                    style = MiuixTheme.textStyles.headline2,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        performHaptic()
                                        context.getSystemService(ClipboardManager::class.java)
                                            ?.setPrimaryClip(ClipData.newPlainText("组识别原文", originalText))
                                    },
                                ) {
                                    Icon(MiuixIcons.Symbol.Copy.vector(), contentDescription = "复制原文")
                                }
                            }
                            Spacer(Modifier.size(8.dp))
                            SelectionContainer {
                                Text(
                                    text = originalText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = if (originalExpanded) Int.MAX_VALUE else 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        // 拖拽与抛卡动画期间将卡片堆渲染在整个页面的最顶层（高于顶栏、按钮与下方所有列表项），彻底不被任何元素遮挡
        if (isScreenshotStackActive) {
            Box(modifier = Modifier.fillMaxSize().zIndex(999f)) {
                activeStackOverlay?.invoke()
            }
        }
    }

    fullScreenImagePath?.let { path ->
        FullScreenImageDialog(path) { fullScreenImagePath = null }
    }

    if (showRenameDialog) {
        var showDialog by remember(currentGroup.id) { mutableStateOf(true) }
        var draftName by remember(currentGroup.id, currentGroup.name) { mutableStateOf(currentGroup.name) }
        WindowDialog(
            title = "重命名分组",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = { showRenameDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = draftName,
                    onValueChange = { draftName = it.replace("\n", "") },
                    label = "分组名称",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = "取消",
                        onClick = { performHaptic(); showDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "确定",
                        onClick = {
                            performHaptic()
                            if (draftName.trim().isNotBlank()) {
                                orderViewModel.renameGroup(currentGroup.id, draftName)
                                showDialog = false
                            } else {
                                Toast.makeText(context, "请输入分组名称", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    if (showSplitConfirm) {
        var showDialog by remember(currentGroup.id) { mutableStateOf(true) }
        var splitConfirmed by remember(currentGroup.id) { mutableStateOf(false) }
        WindowDialog(
            title = "拆分此分组？",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = {
                showSplitConfirm = false
                if (splitConfirmed) {
                    // 拆分在 IO 协程里删组行，完成后由上方 observedGroup==null 的 LaunchedEffect 统一出栈；
                    // 这里再调 onBack 会与那次重复触发（双栏下可能多弹一层）。
                    orderViewModel.splitGroup(currentGroup.id)
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "拆分后不会删除订单，所有取件码将恢复为独立显示，并保留各自状态与原始地址。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = "取消",
                        onClick = { performHaptic(); showDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "确认拆分",
                        onClick = {
                            performHaptic()
                            splitConfirmed = true
                            showDialog = false
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    managingOrder?.let { targetOrder ->
        var showDialog by remember(targetOrder.id) { mutableStateOf(true) }
        val otherGroups = allIncompleteGroups.filter { it.id != currentGroup.id && !it.isCompleted }
        WindowDialog(
            title = "调整取件码「${targetOrder.takeoutCode}」",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = { managingOrder = null },
        ) {
            Column(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        text = "移出此分组（单独显示）",
                        onClick = {
                            performHaptic()
                            orderViewModel.removeOrderFromGroup(targetOrder.id)
                            showDialog = false
                            Toast.makeText(context, "已移出分组", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    if (otherGroups.isNotEmpty()) {
                        Text(
                            text = "移动到其他分组：",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        otherGroups.forEach { dest ->
                            TextButton(
                                text = dest.name,
                                onClick = {
                                    performHaptic()
                                    orderViewModel.moveOrderToGroup(targetOrder.id, dest.id)
                                    showDialog = false
                                    Toast.makeText(context, "已移动到「${dest.name}」", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                TextButton(
                    text = "取消",
                    onClick = { performHaptic(); showDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MiuixGroupScreenshotStack(
    paths: List<String>,
    maxHeight: Dp,
    corners: ScreenshotCornerPercents,
    rootOriginProvider: () -> Offset,
    isActiveProvider: () -> Boolean,
    onHaptic: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onOverlayChange: ((@Composable () -> Unit)?) -> Unit,
    onOpenFullScreen: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    if (paths.size == 1) {
        MiuixSingleGroupScreenshot(
            path = paths.first(),
            maxHeight = maxHeight,
            corners = corners,
            onClick = { onOpenFullScreen(paths.first()) },
            onShare = { onShare(paths.first()) },
        )
        return
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var currentIndex by remember(paths) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, paths.lastIndex)
    // 同步状态驱动：拖拽期 0 协程开销直接写入，动效期仅在 graphicsLayer 绘制阶段读取，零每帧重组
    var dragProgress by remember(paths) { mutableFloatStateOf(0f) }
    var dragXProgress by remember(paths) { mutableFloatStateOf(0f) }
    var tuckProgress by remember(paths) { mutableFloatStateOf(0f) }
    // -1 = 上滑/左滑（切下一张），+1 = 下滑/右滑（切上一张），仅在换向时变更
    var activeDirection by remember(paths) { mutableIntStateOf(-1) }
    var isSettling by remember(paths) { mutableStateOf(false) }
    var isTouching by remember(paths) { mutableStateOf(false) }
    var isTuckingBack by remember(paths) { mutableStateOf(false) }
    var settleJob by remember(paths) { mutableStateOf<Job?>(null) }
    // 0 = 无待提交翻页, 1 = 正在翻向下一张（上/左抛）, -1 = 正在翻向上一张（下/右抛）
    var pendingStep by remember(paths) { mutableIntStateOf(0) }
    // 记录上次拖拽结束时间，避免连续快速滑动期间或刚结束瞬间误触打开大图
    var lastDragEndUptimeMs by remember(paths) { mutableStateOf(0L) }
    val syncActiveState = { onActiveChange(isTouching || isSettling) }

    // 统一堆叠卡片尺寸：按首图比例约束在预览框内，避免翻页时容器跳动
    val stackRatio = rememberFirstScreenshotAspectRatio(paths, fallback = 9f / 16f)
        .coerceIn(0.45f, 1.6f)

    val cardShape = corners.toRoundedCornerShape()
    val backOffsetPx = with(density) { 12.dp.toPx() }
    val diagonalPeekXPx = with(density) { 12.dp.toPx() }
    val maxBlurPx = with(density) { 14.dp.toPx() }
    val surfaceBg = MiuixTheme.colorScheme.surfaceContainer
    val isLightSurface = MiuixTheme.colorScheme.surface.luminance() >= 0.5f
    val shadowBaseAlpha = if (isLightSurface) 0.14f else 0.30f

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val usableWidth = (maxWidth - 32.dp).coerceAtLeast(160.dp)
            val cardWidth = minOf(usableWidth, maxHeight * stackRatio)
            val cardHeight = (cardWidth / stackRatio).coerceAtMost(maxHeight)
            val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
            val cardHeightPx = with(density) { cardHeight.toPx() }.coerceAtLeast(1f)
            val stackBoxHeight = cardHeight + 28.dp
            var deckOriginInRoot by remember(paths) { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stackBoxHeight),
                contentAlignment = Alignment.Center,
            ) {
                val count = paths.size
                val maxTossYPx = cardHeightPx * 0.86f
                val maxShiftXPx = cardWidthPx * 0.40f
                val maxBackShiftXPx = cardWidthPx * 0.22f
                val maxTiltDeg = 10.5f

                // 稳定的 3 层卡片渲染：纯视觉无点击事件（避免顶层 Overlay 拦截连续滑动触摸），所有每帧动画值均在绘制期读取
                val renderDeckCards: @Composable () -> Unit = remember(paths, cardWidth, cardHeight, cardShape, surfaceBg, shadowBaseAlpha) {
                    {
                        val curIdx = currentIndex.coerceIn(0, paths.lastIndex)
                        val prevIdx = (curIdx - 1 + count) % count
                        val nextIdx = (curIdx + 1) % count
                        val thirdIdx = (curIdx + 2) % count
                        val isGoingPrev = pendingStep == -1 || (pendingStep == 0 && activeDirection > 0)
                        val incomingIdx = if (isGoingPrev) prevIdx else nextIdx
                        val peekSign = if (isGoingPrev) -1f else 1f
                        val tucking = isTuckingBack

                        // 1. 第三层底座（仅 >=3 张时可见，静置时不叠阴影，升位时平滑过渡到第二层微弱阴影）
                        if (count >= 3) {
                            key("stack-third-$thirdIdx") {
                                StackedScreenshotCard(
                                    path = paths[thirdIdx],
                                    shape = cardShape,
                                    surfaceBg = surfaceBg,
                                    shadowBaseAlpha = shadowBaseAlpha,
                                    shadowAlpha = {
                                        val reveal = if (isTuckingBack) 1f else abs(dragProgress).coerceIn(0f, 1f)
                                        0.18f * reveal
                                    },
                                    blurPx = {
                                        val reveal = if (isTuckingBack) 1f else abs(dragProgress).coerceIn(0f, 1f)
                                        maxBlurPx * (0.85f - 0.30f * reveal)
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(0.5f)
                                        .graphicsLayer {
                                            val pull = abs(dragProgress).coerceIn(0f, 1f)
                                            val reveal = if (isTuckingBack) 1f else pull
                                            val energy = sin(pull * PI).toFloat()
                                            val s = 0.85f + 0.06f * reveal
                                            scaleX = s
                                            scaleY = s
                                            translationX = -dragXProgress * (maxBackShiftXPx * 0.50f)
                                            translationY = backOffsetPx * (1.85f - 0.85f * reveal)
                                            rotationZ = -dragXProgress * (maxTiltDeg * 0.45f) - peekSign * 2.2f * energy
                                            alpha = 0.72f + 0.16f * reveal
                                        },
                                )
                            }
                        }

                        // 2. 底层接棒卡片（静置时微弱阴影避免多层叠黑，上升至顶层时平滑过渡到完整阴影）
                        key("stack-incoming-$incomingIdx") {
                            StackedScreenshotCard(
                                path = paths[incomingIdx],
                                shape = cardShape,
                                surfaceBg = surfaceBg,
                                shadowBaseAlpha = shadowBaseAlpha,
                                shadowAlpha = {
                                    val reveal = if (isTuckingBack) 1f else abs(dragProgress).coerceIn(0f, 1f)
                                    0.18f + 0.82f * reveal
                                },
                                blurPx = {
                                    val reveal = if (isTuckingBack) 1f else abs(dragProgress).coerceIn(0f, 1f)
                                    maxBlurPx * (0.58f * (1f - reveal)).coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (tucking) 4f else 2f)
                                    .graphicsLayer {
                                        val pull = abs(dragProgress).coerceIn(0f, 1f)
                                        val reveal = if (isTuckingBack) 1f else pull
                                        val energy = sin(pull * PI).toFloat()
                                        val s = 0.91f + 0.09f * reveal
                                        scaleX = s
                                        scaleY = s
                                        translationX = -dragXProgress * maxBackShiftXPx +
                                            if (isTuckingBack) 0f else peekSign * diagonalPeekXPx * energy
                                        translationY = backOffsetPx * (1f - reveal)
                                        rotationZ = -dragXProgress * (maxTiltDeg * 0.92f) +
                                            if (isTuckingBack) 0f else peekSign * 5.2f * energy
                                        alpha = 0.88f + 0.12f * reveal
                                    },
                            )
                        }

                        // 3. 当前最前卡片（拖出时保持独立清晰阴影，切到背面回插时立刻淡出阴影避免与新前卡阴影叠加）
                        key("stack-front-$curIdx") {
                            StackedScreenshotCard(
                                path = paths[curIdx],
                                shape = cardShape,
                                surfaceBg = surfaceBg,
                                shadowBaseAlpha = shadowBaseAlpha,
                                shadowAlpha = {
                                    if (isTuckingBack) {
                                        (1f - tuckProgress * 2.4f).coerceIn(0f, 1f)
                                    } else {
                                        1f
                                    }
                                },
                                blurPx = {
                                    val pull = abs(dragProgress).coerceIn(0f, 1f)
                                    maxBlurPx * (0.14f * pull + 0.44f * tuckProgress).coerceIn(0f, 0.85f)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (tucking) 1.5f else 4f)
                                    .graphicsLayer {
                                        val p = dragProgress
                                        val dxNorm = dragXProgress
                                        val tuck = tuckProgress
                                        val pull = abs(p).coerceIn(0f, 1f)
                                        val s = (1f - 0.05f * pull) * (1f - 0.04f * tuck)
                                        scaleX = s
                                        scaleY = s
                                        translationX = dxNorm * maxShiftXPx
                                        translationY = p * maxTossYPx + backOffsetPx * tuck
                                        rotationX = (-p * 7.5f).coerceIn(-9f, 9f)
                                        rotationZ = dxNorm * maxTiltDeg + p * (if (dxNorm >= 0f) 2.2f else -2.2f)
                                        cameraDistance = 16f * density.density
                                        alpha = 1f - 0.12f * tuck
                                    },
                            )
                        }
                    }
                }

                // 仅在尺寸/列表变化时注册一次稳定的顶层 Overlay 闭包，并在 offset 布局期实时读取最新坐标避免一镜到底展开后的旧坐标偏移
                DisposableEffect(paths, cardWidth, cardHeight, renderDeckCards) {
                    onOverlayChange {
                        Box(
                            modifier = Modifier
                                .offset {
                                    val localOffset = deckOriginInRoot - rootOriginProvider()
                                    IntOffset(
                                        localOffset.x.roundToInt(),
                                        localOffset.y.roundToInt(),
                                    )
                                }
                                .size(cardWidth, cardHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            renderDeckCards()
                        }
                    }
                    onDispose { onOverlayChange(null) }
                }

                // 原位统一手势接收框：单循环同时仲裁滑动与点击，支持任意时刻打断上一轮动画连续滑动，并彻底杜绝滑动误触点击
                Box(
                    modifier = Modifier
                        .size(cardWidth, cardHeight)
                        .onGloballyPositioned { deckOriginInRoot = it.positionInRoot() }
                        .pointerInput(paths, cardWidthPx, cardHeightPx) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val downPos = down.position
                                val downUptimeMs = down.uptimeMillis
                                val wasAnimatingOnDown = isSettling || (settleJob?.isActive == true) || pendingStep != 0
                                val velocityTracker = VelocityTracker().apply {
                                    addPosition(down.uptimeMillis, down.position)
                                }

                                var dragging = false
                                var cancelled = false
                                var rawX = 0f
                                var rawY = 0f
                                var lastStepP = 0f
                                var maxPullStrength = 0f
                                // 0 = 未锁定, 1 = 纵向主轴, 2 = 横向主轴（左右滑同样触发抛卡翻页）
                                var axisLock = 0
                                var lastPos = downPos

                                isTouching = true
                                syncActiveState()

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        lastPos = change.position
                                        if (!change.pressed) {
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            break
                                        }
                                        if (change.isConsumed && !dragging) {
                                            cancelled = true
                                            break
                                        }
                                        val delta = change.position - change.previousPosition
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                                        if (!dragging) {
                                            val totalDx = change.position.x - downPos.x
                                            val totalDy = change.position.y - downPos.y
                                            if (hypot(totalDx, totalDy) > touchSlop) {
                                                dragging = true
                                                // 支持连续快速滑动：同步立即打断上一轮抛卡/回弹并提交待切索引，零异步竞态
                                                val runningJob = settleJob
                                                if (runningJob?.isActive == true) {
                                                    runningJob.cancel()
                                                    settleJob = null
                                                    isSettling = false
                                                    if (pendingStep != 0) {
                                                        val activeIdx = currentIndex.coerceIn(0, paths.lastIndex)
                                                        currentIndex = (activeIdx + pendingStep + paths.size) % paths.size
                                                        pendingStep = 0
                                                        isTuckingBack = false
                                                        dragProgress = 0f
                                                        dragXProgress = 0f
                                                        tuckProgress = 0f
                                                        rawX = totalDx
                                                        rawY = totalDy
                                                    } else {
                                                        isTuckingBack = false
                                                        tuckProgress = 0f
                                                        rawY = dragProgress * (cardHeightPx * 0.72f) + totalDy
                                                        rawX = dragXProgress * (cardWidthPx * 0.72f) + totalDx
                                                    }
                                                } else {
                                                    isTuckingBack = false
                                                    tuckProgress = 0f
                                                    rawX = totalDx
                                                    rawY = totalDy
                                                }
                                            }
                                        } else {
                                            rawX += delta.x
                                            rawY += delta.y
                                        }

                                        if (dragging) {
                                            change.consume()
                                            if (axisLock == 0 && (abs(rawX) > 12f || abs(rawY) > 12f)) {
                                                axisLock = if (abs(rawY) >= abs(rawX)) 1 else 2
                                            }
                                            val linearP = when (axisLock) {
                                                2 -> rawX / (cardWidthPx * 0.68f)
                                                else -> rawY / (cardHeightPx * 0.72f)
                                            }
                                            // 超过 0.95 后柔和阻尼拉伸，拽得越重拉得越开、松手抛/回弹更有层次
                                            val nextP = if (abs(linearP) <= 0.95f) {
                                                linearP
                                            } else {
                                                sign(linearP) * (0.95f + (abs(linearP) - 0.95f) * 0.30f).coerceAtMost(1.25f)
                                            }
                                            lastStepP = nextP - dragProgress
                                            val nextDxNorm = (rawX / (cardWidthPx * 0.72f)).coerceIn(-1.25f, 1.25f)
                                            maxPullStrength = maxOf(maxPullStrength, abs(nextP), abs(nextDxNorm) * 0.85f)
                                            if (nextP > 0.001f && activeDirection <= 0) {
                                                activeDirection = 1
                                            } else if (nextP < -0.001f && activeDirection >= 0) {
                                                activeDirection = -1
                                            }
                                            // 同步更新，零协程开销、零异步错序
                                            dragProgress = nextP
                                            dragXProgress = nextDxNorm
                                        }
                                    }
                                } finally {
                                    if (dragging) {
                                        lastDragEndUptimeMs = SystemClock.uptimeMillis()
                                        val velocity = velocityTracker.calculateVelocity()
                                        val axisVelNorm = if (axisLock == 2) {
                                            velocity.x / cardWidthPx.coerceAtLeast(1f)
                                        } else {
                                            velocity.y / cardHeightPx.coerceAtLeast(1f)
                                        }
                                        settleJob?.cancel()
                                        // 先同步置位 isSettling 再释放 isTouching，彻底消除松手瞬间 Overlay 卸载又重建导致的 1 帧阴影闪烁叠加
                                        isSettling = true
                                        isTouching = false
                                        syncActiveState()

                                        val newJob = scope.launch {
                                            val activeIdx = currentIndex.coerceIn(0, paths.lastIndex)
                                            val cur = dragProgress
                                            val curX = dragXProgress
                                            val pullIntensity = maxOf(
                                                abs(cur),
                                                abs(curX) * 0.85f,
                                                maxPullStrength,
                                                (abs(axisVelNorm) * 0.25f).coerceAtMost(1.35f),
                                                (abs(lastStepP) * 6f).coerceAtMost(1.3f),
                                            ).coerceIn(0f, 1.35f)
                                            val strengthRatio = (pullIntensity / 1.35f).coerceIn(0f, 1f)
                                            // 利落且柔和的回拉弹簧：到达顶点立刻带初速度回拉不停顿，高阻尼收尾不飘
                                            val tuckDamping = (0.88f - 0.14f * strengthRatio).coerceIn(0.74f, 0.88f)
                                            val tuckStiffness = 195f + 75f * strengthRatio
                                            val cancelDamping = (0.90f - 0.24f * strengthRatio).coerceIn(0.66f, 0.90f)
                                            val cancelStiffness = 165f + 70f * strengthRatio
                                            val fastUp = (axisVelNorm < -1.0f && cur < -0.02f) || (lastStepP < -0.035f && cur < -0.04f)
                                            val fastDown = (axisVelNorm > 1.0f && cur > 0.02f) || (lastStepP > 0.035f && cur > 0.04f)
                                            val commitUp = cur <= -0.15f || fastUp
                                            val commitDown = cur >= 0.15f || fastDown
                                            try {
                                                if (commitUp || commitDown) {
                                                    val tossDir = if (commitUp) -1f else 1f
                                                    val step = if (commitUp) 1 else -1
                                                    activeDirection = if (commitUp) -1 else 1
                                                    pendingStep = step
                                                    isTuckingBack = false
                                                    tuckProgress = 0f

                                                    // 第一段：仅在尚未拉到顶点时快速顺势抛出；若已拉出足够距离则零停顿直接回拉
                                                    val apexY = tossDir * (0.92f + 0.12f * strengthRatio)
                                                    val remaining = (abs(apexY) - abs(cur)).coerceAtLeast(0f)
                                                    if (abs(cur) < 0.82f && remaining > 0.04f) {
                                                        val apexX = (curX * 1.12f + (if (abs(curX) < 0.06f) -tossDir * 0.10f else 0f))
                                                            .coerceIn(-1.12f, 1.12f)
                                                        val tossOutMs = (remaining * 135f).toInt().coerceIn(55, 130)
                                                        val tossOutEasing = CubicBezierEasing(0.15f, 0.65f, 0.45f, 0.96f)
                                                        val startY = dragProgress
                                                        val startX = dragXProgress
                                                        coroutineScope {
                                                            launch {
                                                                animate(
                                                                    initialValue = startY,
                                                                    targetValue = apexY,
                                                                    animationSpec = tween(
                                                                        durationMillis = tossOutMs,
                                                                        easing = tossOutEasing,
                                                                    ),
                                                                ) { value, _ -> dragProgress = value }
                                                            }
                                                            launch {
                                                                animate(
                                                                    initialValue = startX,
                                                                    targetValue = apexX,
                                                                    animationSpec = tween(
                                                                        durationMillis = tossOutMs,
                                                                        easing = tossOutEasing,
                                                                    ),
                                                                ) { value, _ -> dragXProgress = value }
                                                            }
                                                        }
                                                    }

                                                    // 顶点不停顿立刻切到背面并带回拉初速度流畅收回，消除连续滑动僵直感
                                                    isTuckingBack = true
                                                    onHaptic()
                                                    val pullBackVelocity = -tossDir * (2.6f + 2.4f * strengthRatio)
                                                    val backStartY = dragProgress
                                                    val backStartX = dragXProgress
                                                    coroutineScope {
                                                        launch {
                                                            animate(
                                                                initialValue = backStartY,
                                                                targetValue = 0f,
                                                                initialVelocity = pullBackVelocity,
                                                                animationSpec = spring(
                                                                    dampingRatio = tuckDamping,
                                                                    stiffness = tuckStiffness,
                                                                ),
                                                            ) { value, _ -> dragProgress = value }
                                                        }
                                                        launch {
                                                            animate(
                                                                initialValue = backStartX,
                                                                targetValue = 0f,
                                                                initialVelocity = -backStartX * (2.2f + 1.8f * strengthRatio),
                                                                animationSpec = spring(
                                                                    dampingRatio = tuckDamping,
                                                                    stiffness = tuckStiffness,
                                                                ),
                                                            ) { value, _ -> dragXProgress = value }
                                                        }
                                                        launch {
                                                            animate(
                                                                initialValue = 0f,
                                                                targetValue = 1f,
                                                                initialVelocity = 2.0f + 1.4f * strengthRatio,
                                                                animationSpec = spring(
                                                                    dampingRatio = tuckDamping,
                                                                    stiffness = tuckStiffness,
                                                                ),
                                                            ) { value, _ -> tuckProgress = value }
                                                        }
                                                    }
                                                    if (pendingStep == step) {
                                                        pendingStep = 0
                                                        isTuckingBack = false
                                                        currentIndex = (activeIdx + step + paths.size) % paths.size
                                                        dragProgress = 0f
                                                        dragXProgress = 0f
                                                        tuckProgress = 0f
                                                    }
                                                } else {
                                                    pendingStep = 0
                                                    isTuckingBack = false
                                                    tuckProgress = 0f
                                                    // 未过阈值松手回弹：跟手轻快，拽得越重回弹越明显
                                                    val startY = dragProgress
                                                    val startX = dragXProgress
                                                    coroutineScope {
                                                        launch {
                                                            animate(
                                                                initialValue = startY,
                                                                targetValue = 0f,
                                                                initialVelocity = -cur * (1.2f + 2.2f * pullIntensity),
                                                                animationSpec = spring(
                                                                    dampingRatio = cancelDamping,
                                                                    stiffness = cancelStiffness,
                                                                ),
                                                            ) { value, _ -> dragProgress = value }
                                                        }
                                                        launch {
                                                            animate(
                                                                initialValue = startX,
                                                                targetValue = 0f,
                                                                initialVelocity = -curX * (1.2f + 2.2f * pullIntensity),
                                                                animationSpec = spring(
                                                                    dampingRatio = cancelDamping,
                                                                    stiffness = cancelStiffness,
                                                                ),
                                                            ) { value, _ -> dragXProgress = value }
                                                        }
                                                    }
                                                }
                                            } finally {
                                                if (settleJob === coroutineContext[Job]) {
                                                    settleJob = null
                                                    isSettling = false
                                                    isTuckingBack = false
                                                    syncActiveState()
                                                }
                                            }
                                        }
                                        settleJob = newJob
                                    } else {
                                        isTouching = false
                                        syncActiveState()
                                        // 仅在静止状态下、非动画期间、且距离上次滑动结束超过保护冷却期时才响应点击查看大图
                                        val inBounds = lastPos.x in 0f..size.width.toFloat() &&
                                            lastPos.y in 0f..size.height.toFloat()
                                        val cooldownPassed = (downUptimeMs - lastDragEndUptimeMs) > 280L
                                        if (!cancelled &&
                                            inBounds &&
                                            !wasAnimatingOnDown &&
                                            !isSettling &&
                                            pendingStep == 0 &&
                                            cooldownPassed &&
                                            abs(dragProgress) < 0.03f &&
                                            abs(dragXProgress) < 0.03f
                                        ) {
                                            onOpenFullScreen(paths[currentIndex.coerceIn(0, paths.lastIndex)])
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (isActiveProvider()) 0f else 1f },
                        contentAlignment = Alignment.Center,
                    ) {
                        renderDeckCards()
                    }
                }

                // 右侧竖排圆点指示器（与 HyperOS 堆叠小组件一致）
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f))
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    paths.indices.forEach { idx ->
                        val active = idx == safeIndex
                        val dotHeight by animateDpAsState(
                            targetValue = if (active) 14.dp else 5.dp,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                            label = "stackIndicatorDotHeight",
                        )
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(dotHeight)
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        MiuixTheme.colorScheme.primary
                                    } else {
                                        MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.35f)
                                    },
                                )
                                .clickable {
                                    if (!isSettling && idx != safeIndex) {
                                        currentIndex = idx
                                        onHaptic()
                                    }
                                },
                        )
                    }
                }
            }
        }

        Text(
            text = "来源图片 ${safeIndex + 1} / ${paths.size} · 上下或左右滑动切换",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(top = 6.dp),
        )
        TextButton(
            text = "分享当前原图",
            onClick = { onShare(paths[safeIndex]) },
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

@Composable
private fun StackedScreenshotCard(
    path: String,
    shape: RoundedCornerShape,
    surfaceBg: Color,
    shadowBaseAlpha: Float,
    shadowAlpha: () -> Float = { 1f },
    blurPx: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // 独立原生 dropShadow 阴影层：完全贴合卡片真实圆角 shape，零台阶断层，且可随动画阶段零重组动态调节透明度
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shadowAlpha().coerceIn(0f, 1f) }
                .dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = 12.dp,
                        offset = DpOffset(0.dp, 4.dp),
                        color = Color.Black,
                        alpha = shadowBaseAlpha,
                    ),
                ),
        )
        // 卡片本体：独立裁剪与背景，不裁剪外侧柔光阴影
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(surfaceBg),
        ) {
            // 仅对圆角框内部的图像层施加模糊，保证卡片外缘圆角始终利落不溢出
            AsyncImage(
                model = ScreenshotStorage.imageModel(path),
                contentDescription = "组来源截图，点击查看大图",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val b = blurPx()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && b > 0.5f) {
                            renderEffect = BlurEffect(b, b, TileMode.Clamp)
                        } else if (renderEffect != null) {
                            renderEffect = null
                        }
                    },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun MiuixSingleGroupScreenshot(
    path: String,
    maxHeight: Dp,
    corners: ScreenshotCornerPercents,
    onClick: () -> Unit,
    onShare: () -> Unit,
) {
    val ratio = rememberScreenshotAspectRatio(path)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            // 等价于原 BoxWithConstraints 的 min(maxWidth, maxHeight * ratio)：
            // widthIn 先把可用宽度压到「由预览最大高度反推的宽度上限」，aspectRatio 再按宽度定高。
            AsyncImage(
                model = ScreenshotStorage.imageModel(path),
                contentDescription = "组来源截图，点击查看大图",
                modifier = Modifier
                    .widthIn(max = maxHeight * ratio)
                    .aspectRatio(ratio)
                    .clip(corners.toRoundedCornerShape())
                    .clickable(onClick = onClick),
                contentScale = ContentScale.Fit,
            )
        }
        TextButton(
            text = "分享原图",
            onClick = onShare,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

@Composable
private fun MiuixGroupSummary(
    group: OrderGroup,
    completedCount: Int,
    totalCount: Int,
    progress: Float,
) {
    val context = LocalContext.current
    val customIcon = rememberCustomBrandIcon(group.brandName, targetSize = 44.dp)
    val fallbackIcon = remember(group.brandName, group.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, group.brandName, group.orderType)
    }
    Card(modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (customIcon != null) {
                    Image(
                        bitmap = customIcon,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                    )
                } else {
                    Image(
                        painter = painterResource(fallbackIcon),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MiuixTheme.textStyles.title1,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${group.brandName ?: group.orderType} · $totalCount 个订单",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Text(
                    text = if (completedCount == totalCount && totalCount > 0) "已完成" else "进行中",
                    color = MiuixTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "完成进度",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$completedCount / $totalCount",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                height = 8.dp,
            )
        }
    }
}

@Composable
internal fun MiuixGroupOrderItem(
    order: OrderEntity,
    onClick: () -> Unit,
    onMarkCompleted: () -> Unit,
    contentModifier: Modifier = Modifier.padding(GroupOrderContentPadding),
    cornerRadius: Dp = rememberMiuixConcentricCardCornerRadius(),
    onManageGroup: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val customIcon = rememberCustomBrandIcon(order.brandName, targetSize = 38.dp)
    val fallbackIcon = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }
    val shadowEnabled = orderMorphKey(order.id) !in LocalCardMorphActiveKeys.current
    Card(
        modifier = Modifier.fillMaxWidth().miuixReadableCardShadow(shadowEnabled, cornerRadius = cornerRadius),
        cornerRadius = cornerRadius,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(contentModifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (customIcon != null) {
                Image(customIcon, null, modifier = Modifier.size(38.dp))
            } else {
                Image(painterResource(fallbackIcon), null, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = order.brandName ?: order.orderType,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                SelectionContainer {
                    Text(
                        text = order.takeoutCode,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (order.isCompleted) {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            MiuixTheme.colorScheme.primary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!order.pickupLocation.isNullOrBlank()) {
                    Text(
                        text = order.pickupLocation,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (order.isCompleted) "已完成" else "未完成",
                    style = MiuixTheme.textStyles.body2,
                    color = if (order.isCompleted) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MiuixTheme.colorScheme.primary
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!order.isCompleted) {
                        IconButton(onClick = onMarkCompleted) {
                            Icon(MiuixIcons.Symbol.Ok.vector(), contentDescription = "标记完成")
                        }
                    }
                    if (onManageGroup != null) {
                        IconButton(onClick = onManageGroup) {
                            Icon(MiuixIcons.Symbol.More.vector(), contentDescription = "分组操作")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixGroupInfoRow(label: String, value: String, monospace: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            modifier = Modifier.weight(1f),
        )
    }
}
