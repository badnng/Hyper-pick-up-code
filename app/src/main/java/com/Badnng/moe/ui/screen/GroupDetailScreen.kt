package com.Badnng.moe.ui.screen

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.Badnng.moe.ui.theme.Md3eShapes
import com.Badnng.moe.ui.theme.Md3eSpacing
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.Badnng.moe.activity.MainActivity
import com.Badnng.moe.data.db.OrderDatabase
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.helper.GroupScreenshotPaths
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ui.component.ScreenshotCornerPercents
import com.Badnng.moe.ui.component.formatOrderTime
import com.Badnng.moe.ui.component.rememberCustomBrandIcon
import com.Badnng.moe.ui.component.rememberScreenshotAspectRatio
import com.Badnng.moe.ui.component.toRoundedCornerShape
import com.Badnng.moe.viewmodel.OrderViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupDetailScreen(
    group: OrderGroup,
    orders: List<OrderEntity>,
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

    val completedCount = orders.count(OrderEntity::isCompleted)
    val totalCount = orders.size
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f
    val configuration = LocalConfiguration.current
    val screenshotPreviewMaxHeight = remember(configuration.screenHeightDp) {
        (configuration.screenHeightDp * 0.50f).dp.coerceIn(240.dp, 460.dp)
    }
    val screenshotCornerPercents = rememberDisplayCornerPercents()
    val screenshotPaths = remember(context, currentGroup.screenshotPath, currentGroup.screenshotPathsJson, orders) {
        GroupScreenshotPaths.all(currentGroup, orders)
            .filter { ScreenshotStorage.exists(context, it) }
    }
    LaunchedEffect(screenshotPaths) {
        ScreenshotStorage.prefetchDecodedBounds(context, screenshotPaths)
    }
    var fullScreenImagePath by remember(group.id) { mutableStateOf<String?>(null) }
    var originalExpanded by remember(group.id) { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val placementSpec = rememberExpressiveSpatialSpec<IntOffset>()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("订单组详情") },
                navigationIcon = {
                    IconButton(onClick = { performHaptic(); onBack() }) {
                        Icon(
                            imageVector = if (supportingPane) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (supportingPane) "关闭" else "返回",
                        )
                    }
                },
                actions = {
                    if (completedCount < totalCount) {
                        TextButton(onClick = { performHaptic(); onMarkAllCompleted() }) {
                            Icon(Icons.Default.Done, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("全部完成")
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val constrainedModifier = Modifier
            .widthIn(max = Md3eSpacing.MaxContentWidth)
            .fillMaxWidth()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Md3eSpacing.ScreenHorizontal,
                top = innerPadding.calculateTopPadding() + 12.dp,
                end = Md3eSpacing.ScreenHorizontal,
                bottom = bottomPadding + if (supportingPane) 24.dp else 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Md3eSpacing.CardGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(screenshotPaths, key = { _, path -> "groupScreenshot:$path" }) { index, path ->
                Box(modifier = constrainedModifier) {
                    Md3eGroupScreenshot(
                        path = path,
                        screenshotIndex = index,
                        screenshotCount = screenshotPaths.size,
                        maxHeight = screenshotPreviewMaxHeight,
                        corners = screenshotCornerPercents,
                        onClick = { performHaptic(); fullScreenImagePath = path },
                        onShare = { performHaptic(); shareOriginalScreenshot(context, path) },
                    )
                }
            }
            item(key = "groupSummary") {
                Box(modifier = constrainedModifier) {
                    Md3eGroupSummary(currentGroup, completedCount, totalCount, progress)
                }
            }
            item(key = "groupManageActions") {
                Box(modifier = constrainedModifier) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { performHaptic(); showRenameDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(15.dp),
                        ) {
                            Text("重命名分组")
                        }
                        OutlinedButton(
                            onClick = { performHaptic(); showSplitConfirm = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(15.dp),
                        ) {
                            Text("拆分分组")
                        }
                    }
                }
            }
            item { Box(modifier = constrainedModifier) { Md3eGroupSectionTitle("订单列表") } }
            if (orders.isEmpty()) {
                item {
                    Box(modifier = constrainedModifier) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = Md3eShapes.Card,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = "暂无订单",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                }
            } else {
                items(orders, key = OrderEntity::id) { order ->
                    Box(modifier = constrainedModifier.animateItem(placementSpec = placementSpec)) {
                        Md3eGroupOrderItem(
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
            if (currentGroup.orderType == "快递") {
                item { Box(modifier = constrainedModifier) { Md3eGroupSectionTitle("身份码快捷入口") } }
                item {
                    Box(modifier = constrainedModifier) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = { performHaptic(); openTaobaoIdentityEntry(context) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("淘宝身份码")
                            }
                            OutlinedButton(
                                onClick = { performHaptic(); openPddIdentityEntry(context) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("拼多多身份码")
                            }
                        }
                    }
                }
            }
            item { Box(modifier = constrainedModifier) { Md3eGroupSectionTitle("来源信息") } }
            item {
                Box(modifier = constrainedModifier) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = Md3eShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Md3eGroupInfoRow("取件地点", currentGroup.pickupLocation ?: "未指定")
                            Md3eGroupInfoRow("来源应用", currentGroup.sourceApp ?: "未记录")
                            Md3eGroupInfoRow("来源包名", currentGroup.sourcePackage ?: "未记录")
                            Md3eGroupInfoRow("创建时间", formatOrderTime(currentGroup.createdAt))
                            Md3eGroupInfoRow("订单组 ID", currentGroup.id.toString(), monospace = true)
                        }
                    }
                }
            }
            item { Box(modifier = constrainedModifier) { Md3eGroupSectionTitle("原文记录") } }
            item {
                val originalText = currentGroup.recognizedText.ifBlank { "未记录" }
                Box(modifier = constrainedModifier) {
                    Surface(
                        onClick = { performHaptic(); originalExpanded = !originalExpanded },
                        modifier = Modifier.fillMaxWidth(),
                        shape = Md3eShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (originalExpanded) "收起原文" else "展开原文",
                                    style = MaterialTheme.typography.titleMedium,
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
                                    Icon(Icons.Default.ContentCopy, contentDescription = "复制原文")
                                }
                            }
                            SelectionContainer {
                                Text(
                                    text = originalText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        var draftName by remember(currentGroup.id, currentGroup.name) { mutableStateOf(currentGroup.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("重命名分组") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.replace("\n", "") },
                    label = { Text("分组名称") },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    performHaptic()
                    if (draftName.trim().isNotBlank()) {
                        viewModel.renameGroup(currentGroup.id, draftName)
                        showRenameDialog = false
                    } else {
                        Toast.makeText(context, "请输入分组名称", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("取消") }
            },
        )
    }

    if (showSplitConfirm) {
        AlertDialog(
            onDismissRequest = { showSplitConfirm = false },
            title = { Text("拆分此分组？") },
            text = { Text("拆分后不会删除订单，所有取件码将恢复为独立显示，并保留各自状态与原始地址。") },
            confirmButton = {
                TextButton(onClick = {
                    performHaptic()
                    showSplitConfirm = false
                    // 不在此直接 onBack()：分组删除后 observedGroup 变为 null，由上方 LaunchedEffect 统一出栈，避免双导航。
                    viewModel.splitGroup(currentGroup.id)
                }) {
                    Text("确认拆分")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSplitConfirm = false }) { Text("取消") }
            },
        )
    }

    managingOrder?.let { targetOrder ->
        val otherGroups = allIncompleteGroups.filter { it.id != currentGroup.id && !it.isCompleted }
        AlertDialog(
            onDismissRequest = { managingOrder = null },
            title = { Text("调整取件码「${targetOrder.takeoutCode}」") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            performHaptic()
                            viewModel.removeOrderFromGroup(targetOrder.id)
                            managingOrder = null
                            Toast.makeText(context, "已移出分组", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Text("移出此分组（单独显示）")
                    }
                    if (otherGroups.isNotEmpty()) {
                        Text(
                            text = "移动到其他分组：",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        otherGroups.forEach { dest ->
                            OutlinedButton(
                                onClick = {
                                    performHaptic()
                                    viewModel.moveOrderToGroup(targetOrder.id, dest.id)
                                    managingOrder = null
                                    Toast.makeText(context, "已移动到「${dest.name}」", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp),
                            ) {
                                Text(dest.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { managingOrder = null }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eGroupScreenshot(
    path: String,
    screenshotIndex: Int,
    screenshotCount: Int,
    maxHeight: Dp,
    corners: ScreenshotCornerPercents,
    onClick: () -> Unit,
    onShare: () -> Unit,
) {
    val ratio = rememberScreenshotAspectRatio(path)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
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
        if (screenshotCount > 1) {
            Text(
                text = "来源图片 ${screenshotIndex + 1} / $screenshotCount",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("分享原图")
        }
    }
}

@Composable
private fun Md3eGroupSummary(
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Md3eShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (customIcon != null) {
                    Image(customIcon, null, modifier = Modifier.size(44.dp))
                } else {
                    Image(painterResource(fallbackIcon), null, modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${group.brandName ?: group.orderType} · $totalCount 个订单",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (completedCount == totalCount && totalCount > 0) "已完成" else "进行中",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Row {
                Text(
                    text = "完成进度",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$completedCount / $totalCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eGroupOrderItem(
    order: OrderEntity,
    onClick: () -> Unit,
    onMarkCompleted: () -> Unit,
    onManageGroup: () -> Unit,
) {
    val context = LocalContext.current
    val customIcon = rememberCustomBrandIcon(order.brandName, targetSize = 38.dp)
    val fallbackIcon = remember(order.brandName, order.orderType) {
        BrandIconResolver.resolveBuiltinFallbackResId(context, order.brandName, order.orderType)
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = Md3eShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(
                        text = order.takeoutCode,
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontFeatureSettings = "tnum"),
                        color = if (order.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!order.pickupLocation.isNullOrBlank()) {
                    Text(
                        text = order.pickupLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (order.isCompleted) "已完成" else "未完成",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (order.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!order.isCompleted) {
                        IconButton(onClick = onMarkCompleted) {
                            Icon(Icons.Default.Done, contentDescription = "标记完成")
                        }
                    }
                    IconButton(onClick = onManageGroup) {
                        Icon(Icons.Default.MoreVert, contentDescription = "分组操作")
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = "查看识别详情",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Md3eGroupSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 4.dp, top = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun Md3eGroupInfoRow(label: String, value: String, monospace: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            modifier = Modifier.weight(1f),
        )
    }
}

internal fun openTaobaoIdentityEntry(context: Context) {
    (context as? MainActivity)?.clearNotificationLaunchState()
    val packageName = "com.taobao.taobao"
    val target = "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home"
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, ("tbopen://m.taobao.com/tbopen/index.html?h5Url=" + Uri.encode(target)).toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return
    } catch (_: Exception) {
    }
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, target.toUri())
                .setClassName(packageName, "com.taobao.browser.BrowserActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

internal fun openPddIdentityEntry(context: Context) {
    (context as? MainActivity)?.clearNotificationLaunchState()
    val packageName = "com.xunmeng.pinduoduo"
    for (uri in listOf(
        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package",
        "pinduoduo://com.xunmeng.pinduoduo/",
        "pinduoduo://",
    )) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        } catch (_: Exception) {
        }
    }
    try {
        context.packageManager.getLaunchIntentForPackage(packageName)?.let {
            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (_: Exception) {
    }
}
