package com.Badnng.moe.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.Badnng.moe.ui.theme.Md3eShapes
import com.Badnng.moe.ui.theme.Md3eSpacing
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.Badnng.moe.activity.MainActivity
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.helper.GroupScreenshotPaths
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ui.component.ScreenshotCornerPercents
import com.Badnng.moe.ui.component.formatOrderTime
import com.Badnng.moe.ui.component.toRoundedCornerShape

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
    val completedCount = orders.count(OrderEntity::isCompleted)
    val totalCount = orders.size
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f
    val configuration = LocalConfiguration.current
    val screenshotPreviewMaxHeight = remember(configuration.screenHeightDp) {
        (configuration.screenHeightDp * 0.50f).dp.coerceIn(240.dp, 460.dp)
    }
    val screenshotCornerPercents = rememberDisplayCornerPercents()
    val screenshotPaths = remember(context, group.screenshotPath, group.screenshotPathsJson, orders) {
        GroupScreenshotPaths.all(group, orders)
            .filter { ScreenshotStorage.exists(context, it) }
    }
    var fullScreenImagePath by remember(group.id) { mutableStateOf<String?>(null) }
    var originalExpanded by remember(group.id) { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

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
                    Md3eGroupSummary(group, completedCount, totalCount, progress)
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
                    Box(modifier = constrainedModifier) {
                        Md3eGroupOrderItem(
                            order = order,
                            onClick = { performHaptic(); onOpenOrder(order) },
                            onMarkCompleted = {
                                performHaptic()
                                onMarkOrderCompleted(order)
                            },
                        )
                    }
                }
            }
            if (group.orderType == "快递") {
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
                            Md3eGroupInfoRow("来源应用", group.sourceApp ?: "未记录")
                            Md3eGroupInfoRow("来源包名", group.sourcePackage ?: "未记录")
                            Md3eGroupInfoRow("创建时间", formatOrderTime(group.createdAt))
                            Md3eGroupInfoRow("订单组 ID", group.id.toString(), monospace = true)
                        }
                    }
                }
            }
            item { Box(modifier = constrainedModifier) { Md3eGroupSectionTitle("原文记录") } }
            item {
                val originalText = group.recognizedText.ifBlank { "未记录" }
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
    val context = LocalContext.current
    val ratio = remember(context, path) {
        ScreenshotStorage.decodeBounds(context, path)
            ?.let { (width, height) -> width.toFloat() / height.coerceAtLeast(1) }
            ?: (4f / 3f)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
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
    val customIcon = remember(group.brandName) {
        BrandIconResolver.resolveCustomIconBitmap(context, group.brandName)
    }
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
                    Image(customIcon.asImageBitmap(), null, modifier = Modifier.size(44.dp))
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
) {
    val context = LocalContext.current
    val customIcon = remember(order.brandName) {
        BrandIconResolver.resolveCustomIconBitmap(context, order.brandName)
    }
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
                Image(customIcon.asImageBitmap(), null, modifier = Modifier.size(38.dp))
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
