package com.Badnng.moe.ui.screen.miuix

import android.app.Application
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.Badnng.moe.data.db.OrderDatabase
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.helper.GroupScreenshotPaths
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.component.ScreenshotCornerPercents
import com.Badnng.moe.ui.component.formatOrderTime
import com.Badnng.moe.ui.component.toRoundedCornerShape
import com.Badnng.moe.ui.miuix.MiuixBlurredBar
import com.Badnng.moe.ui.miuix.MiuixTopBar
import com.Badnng.moe.ui.miuix.miuixReadableCardShadow
import com.Badnng.moe.ui.miuix.miuixScrollModifiers
import com.Badnng.moe.ui.miuix.rememberMiuixBackdrop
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
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MiuixGroupDetailScreen(
    group: OrderGroup,
    orders: List<OrderEntity>,
    completedCount: Int,
    totalCount: Int,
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
    val orderViewModelFactory = remember(context) {
        ViewModelProvider.AndroidViewModelFactory.getInstance(
            context.applicationContext as Application,
        )
    }
    val viewModel: OrderViewModel = viewModel(factory = orderViewModelFactory)
    val db = remember(context) { OrderDatabase.getDatabase(context) }
    val observedGroup by db.orderGroupDao()
        .observeGroupById(group.id)
        .collectAsStateWithLifecycle(initialValue = group)
    val currentGroup = observedGroup ?: group
    val allIncompleteGroups by viewModel.incompleteGroups.collectAsStateWithLifecycle()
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
    var fullScreenImagePath by remember(group.id) { mutableStateOf<String?>(null) }
    var originalExpanded by remember(group.id) { mutableStateOf(false) }
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f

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
                                IconButton(onClick = { performHaptic(); onMarkAllCompleted() }) {
                                    Icon(MiuixIcons.Regular.Ok, "全部完成")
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = maxOf(innerPadding.calculateTopPadding(), topBarHeight) + 12.dp,
                    bottom = bottomPadding + if (supportingPane) 24.dp else 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(screenshotPaths, key = { _, path -> "groupScreenshot:$path" }) { index, path ->
                    MiuixGroupScreenshot(
                        path = path,
                        screenshotIndex = index,
                        screenshotCount = screenshotPaths.size,
                        maxHeight = screenshotPreviewMaxHeight,
                        corners = screenshotCornerPercents,
                        onClick = { performHaptic(); fullScreenImagePath = path },
                        onShare = { performHaptic(); shareOriginalScreenshot(context, path) },
                    )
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
                        Box(Modifier.padding(horizontal = 12.dp)) {
                            // 转场登记框紧贴卡片本身，避免把边距也画成卡片底色。
                            CardMorphCard(morphKey = orderMorphKey(order.id), payload = order) {
                                MiuixGroupOrderItem(
                                    order = order,
                                    onClick = { performHaptic(); onOpenOrder(order) },
                                    onMarkCompleted = {
                                        performHaptic()
                                        onMarkOrderCompleted(order)
                                    },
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
                                    Icon(MiuixIcons.Regular.Copy, contentDescription = "复制原文")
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
                                viewModel.renameGroup(currentGroup.id, draftName)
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
                    viewModel.splitGroup(currentGroup.id)
                    onBack()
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
                            viewModel.removeOrderFromGroup(targetOrder.id)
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
                                    viewModel.moveOrderToGroup(targetOrder.id, dest.id)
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
private fun MiuixGroupScreenshot(
    path: String,
    screenshotIndex: Int,
    screenshotCount: Int,
    maxHeight: Dp,
    corners: ScreenshotCornerPercents,
    onClick: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val ratio = remember(context, path) {
        ScreenshotStorage.decodeBounds(context, path)
            ?.let { (width, height) -> width.toFloat() / height.coerceAtLeast(1) }
            ?: (4f / 3f)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val previewWidth = minOf(maxWidth, maxHeight * ratio)
            AsyncImage(
                model = ScreenshotStorage.imageModel(path),
                contentDescription = "组来源截图，点击查看大图",
                modifier = Modifier
                    .width(previewWidth)
                    .height(previewWidth / ratio)
                    .clip(corners.toRoundedCornerShape())
                    .clickable(onClick = onClick),
                contentScale = ContentScale.Fit,
            )
        }
        if (screenshotCount > 1) {
            Text(
                text = "来源图片 ${screenshotIndex + 1} / $screenshotCount",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 8.dp),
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
    val customIcon = remember(group.brandName) {
        BrandIconResolver.resolveCustomIconBitmap(context, group.brandName)
    }
    val fallbackIcon = remember(group.brandName, group.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, group.brandName, group.orderType)
    }
    Card(modifier = Modifier.padding(horizontal = 12.dp).miuixReadableCardShadow()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (customIcon != null) {
                    Image(
                        bitmap = customIcon.asImageBitmap(),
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
    onManageGroup: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val customIcon = remember(order.brandName) {
        BrandIconResolver.resolveCustomIconBitmap(context, order.brandName)
    }
    val fallbackIcon = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }
    val shadowEnabled = orderMorphKey(order.id) !in LocalCardMorphActiveKeys.current
    Card(modifier = Modifier.fillMaxWidth().miuixReadableCardShadow(shadowEnabled), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().then(contentModifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (customIcon != null) {
                Image(customIcon.asImageBitmap(), null, modifier = Modifier.size(38.dp))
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
                            Icon(MiuixIcons.Regular.Ok, contentDescription = "标记完成")
                        }
                    }
                    if (onManageGroup != null) {
                        IconButton(onClick = onManageGroup) {
                            Icon(MiuixIcons.Regular.More, contentDescription = "分组操作")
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
