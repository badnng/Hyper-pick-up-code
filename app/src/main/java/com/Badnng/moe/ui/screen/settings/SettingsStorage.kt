package com.Badnng.moe.ui.screen.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.helper.AppLogger
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.helper.UpdateHelper
import com.Badnng.moe.ui.miuix.MiuixReadableCard as MiuixCard
import com.Badnng.moe.ui.miuix.MiuixSettingsLazyColumn
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixInfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val STORAGE_CONTENT_MAX_WIDTH_DP = 760

// 参考 HyperOS 存储空间 & Melox 统计页的 3D 圆柱配色体系（自上而下彩虹渐变）
private val CYLINDER_COLOR_YELLOW = Color(0xFFFCD231)
private val CYLINDER_COLOR_ORANGE = Color(0xFFFF963A)
private val CYLINDER_COLOR_RED = Color(0xFFFB4D46)
private val CYLINDER_COLOR_PURPLE = Color(0xFFD13FEE)
private val CYLINDER_COLOR_BLUE = Color(0xFF3193FB)
private val CYLINDER_COLOR_SLATE_LIGHT = Color(0xFF9DA2BC)
private val CYLINDER_COLOR_SLATE_DARK = Color(0xFF666F8E)
private val CYLINDER_SHELL_LIGHT = Color(0xFFECEEF4)
private val CYLINDER_SHELL_DARK = Color(0xFF262A34)

private const val ELLIPSE_CONTROL_POINT = 0.5522848f
private const val ELLIPSE_HEIGHT_RATIO = 0.19f
private const val CHART_GROUP_WIDTH_RATIO = 0.84f
private const val CHART_GROUP_HEIGHT_RATIO = 0.62f
private const val CYLINDER_WIDTH_SHARE = 0.40f
private const val LEGEND_GAP_SHARE = 0.11f
private const val LEGEND_WIDTH_SHARE = 0.49f
private const val MIN_SEGMENT_HEIGHT_TO_WIDTH_RATIO = 0.055f
private val STORAGE_CYLINDER_HEIGHT = 486.dp

private enum class StorageItemId(
    val label: String,
    val accentColor: Color,
) {
    Screenshots("识别截图", CYLINDER_COLOR_YELLOW),
    Cache("临时缓存", CYLINDER_COLOR_ORANGE),
    Downloads("更新安装包", CYLINDER_COLOR_RED),
    Logs("诊断日志", CYLINDER_COLOR_PURPLE),
    RetainedData("应用数据", CYLINDER_COLOR_BLUE),
    App("应用本体", CYLINDER_COLOR_SLATE_LIGHT),
}

private enum class CleanupCategory(
    val itemId: StorageItemId,
    val title: String,
    val description: String,
    val icon: ImageVector,
) {
    Cache(
        itemId = StorageItemId.Cache,
        title = "临时缓存",
        description = "运行缓存和临时处理文件，可自动重新生成",
        icon = Icons.Default.Cached,
    ),
    Screenshots(
        itemId = StorageItemId.Screenshots,
        title = "识别截图",
        description = "识别时保留的原始图片，不影响已有订单",
        icon = Icons.Default.Image,
    ),
    Logs(
        itemId = StorageItemId.Logs,
        title = "诊断日志",
        description = "运行、识别、更新和崩溃日志及其压缩包",
        icon = Icons.Default.Description,
    ),
    Downloads(
        itemId = StorageItemId.Downloads,
        title = "更新安装包",
        description = "已下载或未完成的应用更新文件",
        icon = Icons.Default.SystemUpdateAlt,
    ),
}

private data class StorageBucket(
    val size: Long = 0L,
    val fileCount: Int = 0,
)

private data class StorageSnapshot(
    val app: StorageBucket = StorageBucket(),
    val retainedData: StorageBucket = StorageBucket(),
    val cache: StorageBucket = StorageBucket(),
    val screenshots: StorageBucket = StorageBucket(),
    val logs: StorageBucket = StorageBucket(),
    val downloads: StorageBucket = StorageBucket(),
) {
    val cleanableSize: Long
        get() = cache.size + screenshots.size + logs.size + downloads.size

    val totalSize: Long
        get() = app.size + retainedData.size + cleanableSize

    fun bucket(category: CleanupCategory): StorageBucket = when (category) {
        CleanupCategory.Cache -> cache
        CleanupCategory.Screenshots -> screenshots
        CleanupCategory.Logs -> logs
        CleanupCategory.Downloads -> downloads
    }

    fun sizeOf(id: StorageItemId): Long = when (id) {
        StorageItemId.App -> app.size
        StorageItemId.RetainedData -> retainedData.size
        StorageItemId.Screenshots -> screenshots.size
        StorageItemId.Cache -> cache.size
        StorageItemId.Logs -> logs.size
        StorageItemId.Downloads -> downloads.size
    }
}

private data class StorageClearResult(
    val success: Boolean,
    val message: String,
)

private data class CylinderStatisticItem(
    val id: StorageItemId?,
    val label: String,
    val valueText: String,
    val percentText: String,
    val weight: Long,
    val color: Color,
)

internal data class CylinderSegment(
    val index: Int,
    val top: Float,
    val bottom: Float,
) {
    val centerY: Float
        get() = (top + bottom) / 2f
}

/**
 * 与填充进度无关的静态布局：只由 items 权重、容器尺寸与 density 决定。
 * 绘制、手势命中和数值测试都从这里出发，保证三者 100% 同源。
 */
internal data class CylinderStaticLayout(
    val left: Float,
    val width: Float,
    val top: Float,
    val bottom: Float,
    val fullHeight: Float,
    val collapsedSliceHeight: Float,
    val activeIndices: List<Int>,
    val targetHeights: List<Float>,
    val minimumSegmentHeight: Float,
    val itemCount: Int,
) {
    val right: Float
        get() = left + width
}

/** 圆柱组件在布局期需要的全部尺寸，全部由 [computeCylinderChartLayout] 纯函数算出。 */
internal data class CylinderChartLayout(
    val staticLayout: CylinderStaticLayout,
    val ellipseHeight: Float,
    val cylinderTop: Float,
    val cylinderBodyHeight: Float,
    val legendLeftPx: Float,
    val legendTopPx: Float,
    val legendWidthPx: Float,
    val legendHeightPx: Float,
)

private enum class CylinderGestureAxis {
    UNDECIDED,
    VERTICAL,
    HORIZONTAL,
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun StorageSettingsContent(
    performHaptic: () -> Unit,
    prefs: android.content.SharedPreferences,
    topPadding: Dp = 0.dp,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMiuix = rememberMiuixStyle()
    var snapshot by remember { mutableStateOf(StorageSnapshot()) }
    var isLoading by remember { mutableStateOf(true) }
    var cleaningCategory by remember { mutableStateOf<CleanupCategory?>(null) }
    var isCleaningAll by remember { mutableStateOf(false) }
    var selectedItemId by remember { mutableStateOf<StorageItemId?>(null) }

    suspend fun refreshSnapshot() {
        val next = withContext(Dispatchers.IO) { readStorageSnapshot(context) }
        snapshot = next
        if (selectedItemId != null && next.sizeOf(selectedItemId!!) <= 0L) {
            selectedItemId = null
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        refreshSnapshot()
    }

    fun clearCategory(category: CleanupCategory) {
        if (cleaningCategory != null || isCleaningAll || snapshot.bucket(category).size == 0L) return
        performHaptic()
        cleaningCategory = category
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    clearStorageCategory(context, category)
                }
            }.getOrElse {
                StorageClearResult(false, "清理失败，请稍后重试")
            }
            runCatching { refreshSnapshot() }
            cleaningCategory = null
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
        }
    }

    fun clearAllCleanable() {
        if (cleaningCategory != null || isCleaningAll || snapshot.cleanableSize <= 0L) return
        performHaptic()
        isCleaningAll = true
        val beforeCleanable = snapshot.cleanableSize
        scope.launch {
            var allSucceeded = true
            var skippedDownloading = false
            withContext(Dispatchers.IO) {
                CleanupCategory.entries.forEach { category ->
                    if (snapshot.bucket(category).size > 0L) {
                        if (category == CleanupCategory.Downloads && UpdateHelper.isDownloading) {
                            skippedDownloading = true
                        } else {
                            val res = runCatching { clearStorageCategory(context, category) }
                                .getOrElse { StorageClearResult(false, "") }
                            if (!res.success) allSucceeded = false
                        }
                    }
                }
            }
            runCatching { refreshSnapshot() }
            val freed = (beforeCleanable - snapshot.cleanableSize).coerceAtLeast(0L)
            isCleaningAll = false
            val toastMessage = when {
                freed > 0L && skippedDownloading -> "已释放 ${formatFileSize(freed)}（下载中的更新已跳过）"
                freed > 0L && allSucceeded -> "已释放 ${formatFileSize(freed)} 空间"
                freed > 0L -> "已释放 ${formatFileSize(freed)}，部分文件未能删除"
                skippedDownloading -> "更新文件正在下载，暂时无法清理"
                else -> "没有可释放的存储空间"
            }
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleSelect(id: StorageItemId?) {
        selectedItemId = if (selectedItemId == id) null else id
    }

    val overviewSection: @Composable () -> Unit = {
        StorageHeroCylinderSection(
            snapshot = snapshot,
            isLoading = isLoading,
            isMiuix = isMiuix,
            cleaningCategory = cleaningCategory,
            isCleaningAll = isCleaningAll,
            selectedItemId = selectedItemId,
            onSelectItem = { selectedItemId = it },
        )
    }
    val cleanupSection: @Composable () -> Unit = {
        StorageCleanupList(
            snapshot = snapshot,
            cleaningCategory = cleaningCategory,
            isCleaningAll = isCleaningAll,
            selectedItemId = selectedItemId,
            isMiuix = isMiuix,
            onSelectItem = ::toggleSelect,
            onClear = ::clearCategory,
        )
    }
    val retainedSection: @Composable () -> Unit = {
        StorageRetainedList(
            snapshot = snapshot,
            selectedItemId = selectedItemId,
            isMiuix = isMiuix,
            onSelectItem = ::toggleSelect,
        )
    }
    val sections = listOf(overviewSection, cleanupSection, retainedSection)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = 96.dp + navBottom

    Box(modifier = Modifier.fillMaxSize()) {
        if (isMiuix) {
            MiuixSettingsLazyColumn(
                sections = sections,
                contentPadding = PaddingValues(top = topPadding, bottom = listBottomPadding),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(topPadding))
                sections.forEach { it() }
                Spacer(Modifier.height(listBottomPadding))
            }
        }

        StorageBottomCleanupBar(
            snapshot = snapshot,
            isLoading = isLoading,
            isBusy = cleaningCategory != null || isCleaningAll,
            isCleaningAll = isCleaningAll,
            isMiuix = isMiuix,
            onClearAll = ::clearAllCleanable,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageBottomCleanupBar(
    snapshot: StorageSnapshot,
    isLoading: Boolean,
    isBusy: Boolean,
    isCleaningAll: Boolean,
    isMiuix: Boolean,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaceBg = if (isMiuix) {
        MiuixTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val hasCleanable = !isLoading && snapshot.cleanableSize > 0L
    val buttonLabel = when {
        isLoading -> "正在扫描存储空间..."
        isCleaningAll -> "正在清理..."
        hasCleanable -> "清理空间 ${formatFileSize(snapshot.cleanableSize)}"
        else -> "无需清理"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        surfaceBg.copy(alpha = 0f),
                        surfaceBg.copy(alpha = 0.92f),
                        surfaceBg,
                    ),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = STORAGE_CONTENT_MAX_WIDTH_DP.dp)
                .fillMaxWidth(),
        ) {
            if (isMiuix) {
                MiuixButton(
                    onClick = { if (hasCleanable && !isBusy) onClearAll() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    cornerRadius = 16.dp,
                    colors = if (hasCleanable) {
                        MiuixButtonDefaults.buttonColorsPrimary()
                    } else {
                        MiuixButtonDefaults.buttonColors()
                    },
                ) {
                    if (isCleaningAll) {
                        MiuixInfiniteProgressIndicator(
                            size = 18.dp,
                            strokeWidth = 2.dp,
                            orbitingDotSize = 3.dp,
                            color = MiuixTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    MiuixText(
                        text = buttonLabel,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (hasCleanable) {
                            MiuixTheme.colorScheme.onPrimary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onClearAll,
                    enabled = hasCleanable && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    if (isCleaningAll) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageHeroCylinderSection(
    snapshot: StorageSnapshot,
    isLoading: Boolean,
    isMiuix: Boolean,
    cleaningCategory: CleanupCategory?,
    isCleaningAll: Boolean,
    selectedItemId: StorageItemId?,
    onSelectItem: (StorageItemId?) -> Unit,
) {
    val darkSurface = if (isMiuix) {
        MiuixTheme.colorScheme.surface.luminance() < 0.5f
    } else {
        MaterialTheme.colorScheme.surface.luminance() < 0.5f
    }
    val retainedTotal = snapshot.app.size + snapshot.retainedData.size
    val summaryLine = if (isLoading) {
        "正在统计存储占用..."
    } else {
        "已使用 ${formatFileSize(snapshot.totalSize)}  |  可释放 ${formatFileSize(snapshot.cleanableSize)}  |  保留 ${formatFileSize(retainedTotal)}"
    }

    val chartItems = remember(snapshot, isLoading, darkSurface) {
        val total = snapshot.totalSize
        StorageItemId.entries.map { id ->
            val size = snapshot.sizeOf(id)
            val pct = if (total > 0L) (size * 100.0 / total) else 0.0
            val pctText = when {
                isLoading || size <= 0L -> ""
                pct < 1.0 -> "<1%"
                else -> "${pct.roundToInt()}%"
            }
            val color = if (id == StorageItemId.App && darkSurface) {
                CYLINDER_COLOR_SLATE_DARK
            } else {
                id.accentColor
            }
            CylinderStatisticItem(
                id = id,
                label = id.label,
                valueText = if (isLoading) "0 B" else formatFileSize(size),
                percentText = pctText,
                weight = size,
                color = color,
            )
        }
    }

    StorageCenteredContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp),
        ) {
            StorageText(
                text = summaryLine,
                isMiuix = isMiuix,
                secondary = true,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = if (isMiuix) 24.dp else 20.dp),
            )

            Spacer(Modifier.height(22.dp))

            StorageCylinderChart(
                items = chartItems,
                isLoading = isLoading,
                cleaningCategory = cleaningCategory,
                isCleaningAll = isCleaningAll,
                selectedItemId = selectedItemId,
                darkSurface = darkSurface,
                isMiuix = isMiuix,
                onSelectItem = onSelectItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(STORAGE_CYLINDER_HEIGHT),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageCylinderChart(
    items: List<CylinderStatisticItem>,
    isLoading: Boolean,
    cleaningCategory: CleanupCategory?,
    isCleaningAll: Boolean,
    selectedItemId: StorageItemId?,
    darkSurface: Boolean,
    isMiuix: Boolean,
    onSelectItem: (StorageItemId?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val localDensity = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val lineProgress = remember { Animatable(0f) }

    // 只把 State 交给 Draw 与手势回调读取，组合期不解包、也不作为 remember key。
    val fillProgressState = animateFloatAsState(
        targetValue = if (isLoading) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 240f),
        label = "storageCylinderFill",
    )

    val selectedIndex = remember(items, selectedItemId) {
        if (selectedItemId == null) -1 else items.indexOfFirst { it.id == selectedItemId }
    }
    val latestSelectedIndex = rememberUpdatedState(selectedIndex)

    val itemAlphaStates = items.mapIndexed { index, item ->
        key(item.id?.name ?: "placeholder_$index") {
            animateFloatAsState(
                targetValue = when {
                    selectedIndex < 0 || selectedIndex == index -> 1f
                    darkSurface -> 0.20f
                    else -> 0.15f
                },
                animationSpec = tween(durationMillis = 150),
                label = "storageCylinderAlpha",
            )
        }
    }

    val weights = remember(items) { items.map { it.weight } }
    val latestItems = rememberUpdatedState(items)
    val latestWeights = rememberUpdatedState(weights)
    val latestSelectedItemId = rememberUpdatedState(selectedItemId)
    val latestOnSelectItem = rememberUpdatedState(onSelectItem)
    val latestIsLoading = rememberUpdatedState(isLoading)

    // 布局阶段写入的普通持有者：不是 Compose State，避免 Layout → Composition 反向写。
    // 只保存 LayoutCoordinates，相对坐标在 Draw 期用 localPositionOf 现算，随滚动/位移始终同源。
    val chartCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val legendCoordinates = remember(items.map { it.id }) { HashMap<Int, LayoutCoordinates>() }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) {
            lineProgress.animateTo(0f, tween(durationMillis = 100))
        } else {
            lineProgress.snapTo(0f)
            lineProgress.animateTo(1f, tween(durationMillis = 160))
        }
    }

    val shellColor = if (darkSurface) CYLINDER_SHELL_DARK else CYLINDER_SHELL_LIGHT

    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPlaced { chartCoordinates[0] = it }
                    .drawWithCache {
                        val chart = computeCylinderChartLayout(
                            widthPx = size.width.roundToInt(),
                            heightPx = size.height.roundToInt(),
                            density = density,
                            weights = weights,
                        )
                        val staticLayout = chart.staticLayout
                        val left = staticLayout.left
                        val right = staticLayout.right
                        val ellipseHeight = chart.ellipseHeight
                        val curveDepth = ellipseHeight / 2f
                        val centerX = left + staticLayout.width / 2f
                        val radiusX = staticLayout.width / 2f
                        val leftLighten = if (darkSurface) 0.04f else 0.05f
                        val rightDarken = if (darkSurface) 0.08f else 0.06f
                        val capDarken = if (darkSurface) 0.10f else 0.07f
                        val shellBrush = Brush.horizontalGradient(
                            colors = listOf(
                                lerp(shellColor, Color.White, if (darkSurface) 0.04f else 0.45f),
                                lerp(shellColor, Color.White, if (darkSurface) 0.02f else 0.28f),
                                shellColor,
                                lerp(shellColor, Color.Black, if (darkSurface) 0.10f else 0.04f),
                                lerp(shellColor, Color.Black, if (darkSurface) 0.16f else 0.07f),
                            ),
                            startX = left,
                            endX = right,
                        )
                        val shellTopBrush = Brush.horizontalGradient(
                            colors = listOf(
                                lerp(shellColor, Color.White, if (darkSurface) 0.03f else 0.35f),
                                shellColor,
                                lerp(shellColor, Color.Black, if (darkSurface) 0.08f else 0.04f),
                            ),
                            startX = left,
                            endX = right,
                        )
                        // 渐变只存不透明颜色；透明度在 drawPath/drawOval 的 alpha 参数里乘入，
                        // SrcOver 下与旧实现 copy(alpha = ...) 数学等价。
                        val bodyBrushes = items.map { item ->
                            Brush.horizontalGradient(
                                colors = listOf(
                                    lerp(item.color, Color.White, leftLighten),
                                    lerp(item.color, Color.White, leftLighten * 0.55f),
                                    item.color,
                                    lerp(item.color, Color.Black, rightDarken * 0.45f),
                                    lerp(item.color, Color.Black, rightDarken),
                                ),
                                startX = left,
                                endX = right,
                            )
                        }
                        val capBrushes = items.map { item ->
                            Brush.horizontalGradient(
                                colors = listOf(
                                    lerp(item.color, Color.Black, capDarken * 0.55f),
                                    lerp(item.color, Color.Black, capDarken * 0.72f),
                                    lerp(item.color, Color.Black, capDarken),
                                ),
                                startX = left,
                                endX = right,
                            )
                        }
                        val elbowInsetPx = 20.dp.toPx()
                        val elbowMinGapPx = 8.dp.toPx()
                        val lineWidthPx = 1.5.dp.toPx()
                        val slicePath = Path()

                        fun buildSlicePath(topY: Float, bottomY: Float) {
                            slicePath.rewind()
                            slicePath.moveTo(left, topY)
                            slicePath.lineTo(left, bottomY)
                            slicePath.cubicTo(
                                left,
                                bottomY + ELLIPSE_CONTROL_POINT * curveDepth,
                                centerX - ELLIPSE_CONTROL_POINT * radiusX,
                                bottomY + curveDepth,
                                centerX,
                                bottomY + curveDepth,
                            )
                            slicePath.cubicTo(
                                centerX + ELLIPSE_CONTROL_POINT * radiusX,
                                bottomY + curveDepth,
                                right,
                                bottomY + ELLIPSE_CONTROL_POINT * curveDepth,
                                right,
                                bottomY,
                            )
                            slicePath.lineTo(right, topY)
                            slicePath.cubicTo(
                                right,
                                topY + ELLIPSE_CONTROL_POINT * curveDepth,
                                centerX + ELLIPSE_CONTROL_POINT * radiusX,
                                topY + curveDepth,
                                centerX,
                                topY + curveDepth,
                            )
                            slicePath.cubicTo(
                                centerX - ELLIPSE_CONTROL_POINT * radiusX,
                                topY + curveDepth,
                                left,
                                topY + ELLIPSE_CONTROL_POINT * curveDepth,
                                left,
                                topY,
                            )
                            slicePath.close()
                        }

                        onDrawBehind {
                            if (staticLayout.width <= 1f) return@onDrawBehind
                            val fillProgress = fillProgressState.value.coerceIn(0f, 1f)
                            val segments = computeSegmentBounds(staticLayout, fillProgress)
                            if (segments.isEmpty()) return@onDrawBehind

                            // 1. 圆柱浅灰玻璃外柱壳（HyperOS 存储空间扫描态 / 空闲区底座）
                            val shellBottom = chart.cylinderTop + chart.cylinderBodyHeight
                            val topColoredY = segments.first().top
                            if (topColoredY > chart.cylinderTop + 0.5f) {
                                buildSlicePath(chart.cylinderTop, shellBottom)
                                drawPath(path = slicePath, brush = shellBrush)
                                drawOval(
                                    brush = shellTopBrush,
                                    topLeft = Offset(left, chart.cylinderTop - ellipseHeight / 2f),
                                    size = Size(staticLayout.width, ellipseHeight),
                                )
                            }

                            // 2. 自底向上绘制各分类彩色圆柱段，并在最顶段绘制椭圆顶盖
                            val topSegmentIndex = segments.first().index
                            for (segmentPos in segments.indices.reversed()) {
                                val segment = segments[segmentPos]
                                val itemAlpha = itemAlphaStates[segment.index].value
                                buildSlicePath(segment.top, segment.bottom)
                                drawPath(
                                    path = slicePath,
                                    brush = bodyBrushes[segment.index],
                                    alpha = itemAlpha,
                                )
                                if (segment.index == topSegmentIndex) {
                                    drawOval(
                                        brush = capBrushes[segment.index],
                                        topLeft = Offset(left, segment.top - ellipseHeight / 2f),
                                        size = Size(staticLayout.width, ellipseHeight),
                                        alpha = itemAlpha,
                                    )
                                }
                            }

                            // 3. 选中时绘制折线引导线：圆柱右缘中点 -> 折点 -> 图例圆点
                            val currentSelectedIndex = latestSelectedIndex.value
                            val selectedSegment = segments.firstOrNull { it.index == currentSelectedIndex }
                            val chartCoords = chartCoordinates[0]
                            val legendCoords = legendCoordinates[currentSelectedIndex]
                            val legendCenter = if (chartCoords != null &&
                                legendCoords != null &&
                                chartCoords.isAttached &&
                                legendCoords.isAttached
                            ) {
                                // 同一坐标树内现算相对圆柱左上角的圆点中心。
                                chartCoords.localPositionOf(legendCoords, Offset.Zero) + Offset(
                                    legendCoords.size.width / 2f,
                                    legendCoords.size.height / 2f,
                                )
                            } else {
                                null
                            }
                            val lineAlpha = lineProgress.value
                            if (selectedSegment != null && legendCenter != null && lineAlpha > 0f) {
                                val accentColor = items[currentSelectedIndex].color
                                val start = Offset(staticLayout.right, selectedSegment.centerY)
                                val elbow = Offset(
                                    x = (legendCenter.x - elbowInsetPx)
                                        .coerceAtLeast(start.x + elbowMinGapPx),
                                    y = legendCenter.y,
                                )
                                val diagonalProgress = (lineAlpha / 0.72f).coerceIn(0f, 1f)
                                val horizontalProgress =
                                    ((lineAlpha - 0.72f) / 0.28f).coerceIn(0f, 1f)
                                val diagonalEnd = lerpOffset(start, elbow, diagonalProgress)
                                drawLine(
                                    color = accentColor,
                                    start = start,
                                    end = diagonalEnd,
                                    strokeWidth = lineWidthPx,
                                    cap = StrokeCap.Round,
                                )
                                if (diagonalProgress >= 1f) {
                                    drawLine(
                                        color = accentColor,
                                        start = elbow,
                                        end = lerpOffset(elbow, legendCenter, horizontalProgress),
                                        strokeWidth = lineWidthPx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        val pointerDensity = density
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestIsLoading.value) return@awaitEachGesture
                            val gestureItems = latestItems.value
                            val chart = computeCylinderChartLayout(
                                widthPx = size.width,
                                heightPx = size.height,
                                density = pointerDensity,
                                weights = latestWeights.value,
                            )
                            val staticLayout = chart.staticLayout
                            val fillProgress = fillProgressState.value.coerceIn(0f, 1f)
                            val segments = computeSegmentBounds(staticLayout, fillProgress)
                            if (segments.isEmpty()) return@awaitEachGesture
                            val touchTop = segments.first().top
                            val touchBottom = segments.last().bottom
                            val capRadius = staticLayout.width * 0.11f
                            val startedInCylinder =
                                down.position.x in staticLayout.left..staticLayout.right &&
                                    down.position.y in
                                    (touchTop - capRadius)..(touchBottom + capRadius)
                            if (!startedInCylinder) {
                                if (latestSelectedItemId.value != null) {
                                    val up = awaitPointerEvent()
                                    if (up.changes.none { it.pressed }) {
                                        latestOnSelectItem.value(null)
                                    }
                                }
                                return@awaitEachGesture
                            }

                            val initialIndex = hitTestSegment(
                                staticLayout,
                                fillProgress,
                                down.position.y.coerceIn(touchTop, touchBottom),
                            )
                            val initialId = initialIndex?.let { gestureItems.getOrNull(it)?.id }
                            if (initialId == null) return@awaitEachGesture

                            var currentId = initialId
                            var accumulatedDrag = Offset.Zero
                            var gestureAxis = CylinderGestureAxis.UNDECIDED
                            var draggedVertically = false

                            while (true) {
                                if (latestIsLoading.value) break
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                accumulatedDrag += change.position - change.previousPosition
                                if (gestureAxis == CylinderGestureAxis.UNDECIDED &&
                                    maxOf(abs(accumulatedDrag.x), abs(accumulatedDrag.y)) >
                                    viewConfiguration.touchSlop
                                ) {
                                    gestureAxis = if (abs(accumulatedDrag.y) > abs(accumulatedDrag.x)) {
                                        CylinderGestureAxis.VERTICAL
                                    } else {
                                        CylinderGestureAxis.HORIZONTAL
                                    }
                                }
                                when (gestureAxis) {
                                    CylinderGestureAxis.VERTICAL -> {
                                        val firstVertical = !draggedVertically
                                        draggedVertically = true
                                        val currentProgress =
                                            fillProgressState.value.coerceIn(0f, 1f)
                                        val currentSegments = computeSegmentBounds(
                                            staticLayout,
                                            currentProgress,
                                        )
                                        if (currentSegments.isEmpty()) break
                                        val currentTop = currentSegments.first().top
                                        val currentBottom = currentSegments.last().bottom
                                        val hitIdx = hitTestSegment(
                                            staticLayout,
                                            currentProgress,
                                            change.position.y.coerceIn(currentTop, currentBottom),
                                        )
                                        val hitId = hitIdx?.let { gestureItems.getOrNull(it)?.id }
                                        if (hitId != null && hitId != currentId) {
                                            currentId = hitId
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove,
                                            )
                                            latestOnSelectItem.value(currentId)
                                        } else if (firstVertical) {
                                            // 首次进入 VERTICAL 时同步一次当前段，避免同值重复写入。
                                            latestOnSelectItem.value(currentId)
                                        }
                                        change.consume()
                                    }
                                    CylinderGestureAxis.HORIZONTAL -> break
                                    CylinderGestureAxis.UNDECIDED -> Unit
                                }
                            }

                            if (!draggedVertically && gestureAxis == CylinderGestureAxis.UNDECIDED) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnSelectItem.value(
                                    if (latestSelectedItemId.value == initialId) null else initialId,
                                )
                            }
                        }
                    },
            )

            Column(
                modifier = Modifier,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                items.forEachIndexed { index, item ->
                    val isItemBusy = isLoading ||
                        (isCleaningAll && item.weight > 0L &&
                            item.id != StorageItemId.App &&
                            item.id != StorageItemId.RetainedData) ||
                        (cleaningCategory != null && cleaningCategory.itemId == item.id)
                    val canFocus = !isLoading && item.weight > 0L && item.id != null
                    val itemDescription = "${item.label}, ${item.valueText}"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = canFocus,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectItem(if (selectedItemId == item.id) null else item.id)
                            }
                            // alpha 只在 layer 绘制阶段读取，避免选中动画期间重组图例行。
                            .graphicsLayer { alpha = itemAlphaStates[index].value }
                            .semantics(mergeDescendants = true) {
                                contentDescription = itemDescription
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .onPlaced { coordinates ->
                                            // 只记录坐标对象；圆点中心在 Draw 期相对圆柱现算，
                                            // 不再随滚动每帧触发 onGloballyPositioned 反向写。
                                            legendCoordinates[index] = coordinates
                                        }
                                        .background(item.color, CircleShape),
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                StorageText(
                                    text = item.label,
                                    isMiuix = isMiuix,
                                    secondary = true,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                )
                                if (item.percentText.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StorageText(
                                        text = item.percentText,
                                        isMiuix = isMiuix,
                                        secondary = true,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            StorageText(
                                text = item.valueText,
                                isMiuix = isMiuix,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 15.dp),
                                maxLines = 1,
                            )
                        }
                        if (isItemBusy) {
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isMiuix) {
                                MiuixInfiniteProgressIndicator(
                                    size = 18.dp,
                                    strokeWidth = 2.dp,
                                    orbitingDotSize = 3.dp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            } else {
                                LoadingIndicator(modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        // 布局阶段直接量出真实图表尺寸并放置图例，不再 onSizeChanged 回写组合期状态。
        val canvasPlaceable = measurables[0].measure(constraints)
        val widthPx = canvasPlaceable.width
        val heightPx = canvasPlaceable.height
        val chart = computeCylinderChartLayout(
            widthPx = widthPx,
            heightPx = heightPx,
            density = localDensity.density,
            weights = weights,
        )
        val legendWidthPx = chart.legendWidthPx.roundToInt().coerceAtLeast(0)
        val legendHeightPx = chart.legendHeightPx.roundToInt().coerceAtLeast(0)
        val legendPlaceable = measurables[1].measure(
            Constraints.fixed(legendWidthPx, legendHeightPx),
        )
        layout(widthPx, heightPx) {
            canvasPlaceable.placeRelative(0, 0)
            legendPlaceable.placeRelative(
                chart.legendLeftPx.roundToInt(),
                chart.legendTopPx.roundToInt(),
            )
        }
    }
}

/**
 * 纯静态布局：只随 items 权重、容器尺寸和 density 变化，与填充进度无关。
 * 返回的 top/bottom 是圆柱壳体的上下边界；彩色段由 [computeSegmentBounds] 现算。
 */
internal fun buildCylinderStaticLayout(
    widthPx: Int,
    heightPx: Int,
    cylinderLeft: Float,
    cylinderWidth: Float,
    top: Float,
    bottomInset: Float,
    weights: List<Long>,
): CylinderStaticLayout {
    val itemCount = weights.size
    if (itemCount == 0 || widthPx <= 0 || heightPx <= 0) {
        return CylinderStaticLayout(
            left = 0f,
            width = 0f,
            top = 0f,
            bottom = 0f,
            fullHeight = 0f,
            collapsedSliceHeight = 0f,
            activeIndices = emptyList(),
            targetHeights = emptyList(),
            minimumSegmentHeight = 0f,
            itemCount = itemCount,
        )
    }
    val width = min(cylinderWidth, widthPx.toFloat()).coerceAtLeast(1f)
    val left = cylinderLeft.coerceIn(
        minimumValue = 0f,
        maximumValue = (widthPx - width).coerceAtLeast(0f),
    )
    val bottom = (heightPx - bottomInset).coerceAtLeast(top + itemCount)
    val fullHeight = (bottom - top).coerceAtLeast(itemCount.toFloat())

    val activeIndices = weights.indices.filter { weights[it] > 0L }
    val collapsedSliceHeight = min(width * 0.08f, fullHeight / (itemCount * 3.5f))
    if (activeIndices.isEmpty()) {
        return CylinderStaticLayout(
            left = left,
            width = width,
            top = top,
            bottom = bottom,
            fullHeight = fullHeight,
            collapsedSliceHeight = collapsedSliceHeight,
            activeIndices = emptyList(),
            targetHeights = emptyList(),
            minimumSegmentHeight = 0f,
            itemCount = itemCount,
        )
    }

    val minimumSegmentHeight = min(
        width * MIN_SEGMENT_HEIGHT_TO_WIDTH_RATIO,
        fullHeight / activeIndices.size,
    )
    val proportionalHeight =
        (fullHeight - minimumSegmentHeight * activeIndices.size).coerceAtLeast(0f)
    val totalWeight = activeIndices.sumOf { weights[it].coerceAtLeast(0L) }.coerceAtLeast(1L)
    val targetHeights = activeIndices.mapIndexed { pos, index ->
        if (pos == activeIndices.lastIndex) {
            val used = activeIndices.take(pos).sumOf { prevIndex ->
                val previousTarget = minimumSegmentHeight +
                    proportionalHeight * (weights[prevIndex].toFloat() / totalWeight.toFloat())
                previousTarget.toDouble()
            }.toFloat()
            (fullHeight - used).coerceAtLeast(minimumSegmentHeight)
        } else {
            minimumSegmentHeight +
                proportionalHeight * (weights[index].toFloat() / totalWeight.toFloat())
        }
    }
    return CylinderStaticLayout(
        left = left,
        width = width,
        top = top,
        bottom = bottom,
        fullHeight = fullHeight,
        collapsedSliceHeight = collapsedSliceHeight,
        activeIndices = activeIndices,
        targetHeights = targetHeights,
        minimumSegmentHeight = minimumSegmentHeight,
        itemCount = itemCount,
    )
}

/**
 * 纯函数：按当前填充进度计算彩色段。绘制和 [hitTestSegment] 都调用它，
 * 保证视觉分段与手势命中 100% 同源。
 */
internal fun computeSegmentBounds(
    staticLayout: CylinderStaticLayout,
    fillProgress: Float,
): List<CylinderSegment> {
    if (staticLayout.itemCount == 0 || staticLayout.width <= 0f) return emptyList()
    val progress = fillProgress.coerceIn(0f, 1f)

    if (staticLayout.activeIndices.isEmpty()) {
        // 仍在扫描或总占用为 0：在底部绘制多层彩色薄圆盘。
        val stackHeight = staticLayout.collapsedSliceHeight * staticLayout.itemCount
        var curTop = staticLayout.bottom - stackHeight
        return List(staticLayout.itemCount) { index ->
            val segmentBottom =
                (curTop + staticLayout.collapsedSliceHeight).coerceAtMost(staticLayout.bottom)
            CylinderSegment(
                index = index,
                top = curTop,
                bottom = segmentBottom,
            ).also { curTop = it.bottom }
        }
    }

    val animatedHeights = staticLayout.targetHeights.map { targetHeight ->
        staticLayout.collapsedSliceHeight +
            (targetHeight - staticLayout.collapsedSliceHeight) * progress
    }
    val totalAnimatedHeight = animatedHeights.sum().coerceAtMost(staticLayout.fullHeight)
    var curTop = (staticLayout.bottom - totalAnimatedHeight).coerceAtLeast(staticLayout.top)
    return staticLayout.activeIndices.mapIndexed { pos, originalIndex ->
        val segmentBottom = if (pos == staticLayout.activeIndices.lastIndex) {
            staticLayout.bottom
        } else {
            (curTop + animatedHeights[pos]).coerceAtMost(staticLayout.bottom)
        }
        CylinderSegment(
            index = originalIndex,
            top = curTop,
            bottom = segmentBottom,
        ).also { curTop = it.bottom }
    }
}

/**
 * 纯函数：在 [y] 处命中的分类原始 index。段边界沿用 `top..bottom` 闭区间，
 * 与绘制使用的分段完全一致；y 在彩色段范围外时返回 null（由调用方决定是否夹取）。
 */
internal fun hitTestSegment(
    staticLayout: CylinderStaticLayout,
    fillProgress: Float,
    y: Float,
): Int? {
    val segments = computeSegmentBounds(staticLayout, fillProgress)
    if (segments.isEmpty()) return null
    if (y < segments.first().top || y > segments.last().bottom) return null
    return segments.firstOrNull { y in it.top..it.bottom }?.index
}

/**
 * 纯函数：一次算出圆柱绘制与图例布局所需的全部尺寸。
 * [weights] 与 `items.map { it.weight }` 一一对应，不依赖 Compose 状态。
 */
internal fun computeCylinderChartLayout(
    widthPx: Int,
    heightPx: Int,
    density: Float,
    weights: List<Long>,
): CylinderChartLayout {
    val itemCount = weights.size
    val groupWidthPx = min(
        widthPx * CHART_GROUP_WIDTH_RATIO,
        heightPx * CHART_GROUP_HEIGHT_RATIO,
    ).coerceAtLeast(1f)
    val cylinderWidthPx = groupWidthPx * CYLINDER_WIDTH_SHARE
    val legendGapPx = groupWidthPx * LEGEND_GAP_SHARE
    val legendWidthPx = groupWidthPx * LEGEND_WIDTH_SHARE
    val groupLeftPx = ((widthPx - groupWidthPx) / 2f).coerceAtLeast(0f)
    val ellipseHeightPx = cylinderWidthPx * ELLIPSE_HEIGHT_RATIO
    val cylinderBodyHeight = (
        heightPx - ellipseHeightPx - 8f * density
        ).coerceAtLeast(itemCount.toFloat())
    val cylinderTop = ((heightPx - cylinderBodyHeight) / 2f)
        .coerceAtLeast(ellipseHeightPx / 2f)
    val legendTopPx = (cylinderTop - ellipseHeightPx / 2f).coerceAtLeast(0f)
    val staticLayout = buildCylinderStaticLayout(
        widthPx = widthPx,
        heightPx = heightPx,
        cylinderLeft = groupLeftPx,
        cylinderWidth = cylinderWidthPx,
        top = cylinderTop,
        bottomInset = (heightPx - cylinderTop - cylinderBodyHeight).coerceAtLeast(0f),
        weights = weights,
    )
    return CylinderChartLayout(
        staticLayout = staticLayout,
        ellipseHeight = ellipseHeightPx,
        cylinderTop = cylinderTop,
        cylinderBodyHeight = cylinderBodyHeight,
        legendLeftPx = groupLeftPx + cylinderWidthPx + legendGapPx,
        legendTopPx = legendTopPx,
        legendWidthPx = legendWidthPx,
        legendHeightPx = cylinderBodyHeight + ellipseHeightPx,
    )
}

@Composable
private fun StorageCleanupList(
    snapshot: StorageSnapshot,
    cleaningCategory: CleanupCategory?,
    isCleaningAll: Boolean,
    selectedItemId: StorageItemId?,
    isMiuix: Boolean,
    onSelectItem: (StorageItemId) -> Unit,
    onClear: (CleanupCategory) -> Unit,
) {
    StorageSectionTitle("可清理内容", isMiuix)
    StorageCenteredContainer {
        if (isMiuix) {
            MiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Column {
                    CleanupCategory.entries.forEachIndexed { index, category ->
                        StorageCleanupRow(
                            category = category,
                            bucket = snapshot.bucket(category),
                            isCleaning = cleaningCategory == category || (isCleaningAll && snapshot.bucket(category).size > 0L),
                            anotherCategoryIsCleaning = (cleaningCategory != null && cleaningCategory != category) || isCleaningAll,
                            isHighlighted = selectedItemId == category.itemId,
                            isMiuix = true,
                            onRowClick = { onSelectItem(category.itemId) },
                            onClear = { onClear(category) },
                        )
                        if (index != CleanupCategory.entries.lastIndex) {
                            MiuixHorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp),
                                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.22f),
                            )
                        }
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    CleanupCategory.entries.forEachIndexed { index, category ->
                        StorageCleanupRow(
                            category = category,
                            bucket = snapshot.bucket(category),
                            isCleaning = cleaningCategory == category || (isCleaningAll && snapshot.bucket(category).size > 0L),
                            anotherCategoryIsCleaning = (cleaningCategory != null && cleaningCategory != category) || isCleaningAll,
                            isHighlighted = selectedItemId == category.itemId,
                            isMiuix = false,
                            onRowClick = { onSelectItem(category.itemId) },
                            onClear = { onClear(category) },
                        )
                        if (index != CleanupCategory.entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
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
private fun StorageCleanupRow(
    category: CleanupCategory,
    bucket: StorageBucket,
    isCleaning: Boolean,
    anotherCategoryIsCleaning: Boolean,
    isHighlighted: Boolean,
    isMiuix: Boolean,
    onRowClick: () -> Unit,
    onClear: () -> Unit,
) {
    val accent = category.itemId.accentColor
    // 高亮色只在绘制阶段读取，避免动画期间每次换色都重组整行。
    val rowBgState = animateColorAsState(
        targetValue = if (isHighlighted) accent.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "storageCleanupRowHighlight",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind { drawRect(rowBgState.value) }
            .clickable(enabled = bucket.size > 0L, onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StorageIconContainer(
            icon = category.icon,
            accentColor = accent,
            isMiuix = isMiuix,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            StorageText(
                text = category.title,
                isMiuix = isMiuix,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            StorageText(
                text = category.description,
                isMiuix = isMiuix,
                secondary = true,
                fontSize = 12.sp,
            )
            StorageText(
                text = "${formatFileSize(bucket.size)} · ${bucket.fileCount} 个文件",
                isMiuix = isMiuix,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (bucket.size > 0L) {
                    if (isMiuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary
                } else {
                    if (isMiuix) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                },
            )
        }
        Spacer(Modifier.width(12.dp))
        when {
            isCleaning -> {
                if (isMiuix) {
                    MiuixIcon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = "正在清理${category.title}",
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    LoadingIndicator(
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            bucket.size == 0L -> StorageText(
                text = "无需清理",
                isMiuix = isMiuix,
                secondary = true,
                fontSize = 12.sp,
            )
            isMiuix -> MiuixButton(
                onClick = { if (!anotherCategoryIsCleaning) onClear() },
                cornerRadius = 15.dp,
                colors = MiuixButtonDefaults.buttonColors(),
            ) {
                MiuixIcon(
                    imageVector = MiuixIcons.Symbol.Delete.vector(),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                MiuixText("清理")
            }
            else -> FilledTonalButton(
                onClick = onClear,
                enabled = !anotherCategoryIsCleaning,
                modifier = Modifier.heightIn(min = 48.dp),
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("清理")
            }
        }
    }
}

@Composable
private fun StorageRetainedList(
    snapshot: StorageSnapshot,
    selectedItemId: StorageItemId?,
    isMiuix: Boolean,
    onSelectItem: (StorageItemId) -> Unit,
) {
    StorageSectionTitle("保留内容", isMiuix)
    StorageCenteredContainer {
        if (isMiuix) {
            MiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Column {
                    StorageRetainedRow(
                        icon = Icons.Default.Android,
                        itemId = StorageItemId.App,
                        title = "应用本体",
                        description = "基础安装包与功能组件",
                        bucket = snapshot.app,
                        isHighlighted = selectedItemId == StorageItemId.App,
                        isMiuix = true,
                        onRowClick = { onSelectItem(StorageItemId.App) },
                    )
                    MiuixHorizontalDivider(
                        modifier = Modifier.padding(start = 76.dp),
                        color = MiuixTheme.colorScheme.outline.copy(alpha = 0.22f),
                    )
                    StorageRetainedRow(
                        icon = Icons.Default.Storage,
                        itemId = StorageItemId.RetainedData,
                        title = "应用数据",
                        description = "订单、设置、API 密钥、自定义图标和识别规则",
                        bucket = snapshot.retainedData,
                        isHighlighted = selectedItemId == StorageItemId.RetainedData,
                        isMiuix = true,
                        onRowClick = { onSelectItem(StorageItemId.RetainedData) },
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    StorageRetainedRow(
                        icon = Icons.Default.Android,
                        itemId = StorageItemId.App,
                        title = "应用本体",
                        description = "基础安装包与功能组件",
                        bucket = snapshot.app,
                        isHighlighted = selectedItemId == StorageItemId.App,
                        isMiuix = false,
                        onRowClick = { onSelectItem(StorageItemId.App) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 76.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                    StorageRetainedRow(
                        icon = Icons.Default.Storage,
                        itemId = StorageItemId.RetainedData,
                        title = "应用数据",
                        description = "订单、设置、API 密钥、自定义图标和识别规则",
                        bucket = snapshot.retainedData,
                        isHighlighted = selectedItemId == StorageItemId.RetainedData,
                        isMiuix = false,
                        onRowClick = { onSelectItem(StorageItemId.RetainedData) },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun StorageRetainedRow(
    icon: ImageVector,
    itemId: StorageItemId,
    title: String,
    description: String,
    bucket: StorageBucket,
    isHighlighted: Boolean,
    isMiuix: Boolean,
    onRowClick: () -> Unit,
) {
    val accent = itemId.accentColor
    val rowBg by animateColorAsState(
        targetValue = if (isHighlighted) accent.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "storageRetainedRowHighlight",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(enabled = bucket.size > 0L, onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StorageIconContainer(icon = icon, accentColor = accent, isMiuix = isMiuix)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            StorageText(
                text = title,
                isMiuix = isMiuix,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            StorageText(
                text = description,
                isMiuix = isMiuix,
                secondary = true,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        StorageText(
            text = formatFileSize(bucket.size),
            isMiuix = isMiuix,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StorageIconContainer(
    icon: ImageVector,
    accentColor: Color,
    isMiuix: Boolean,
) {
    val background = accentColor.copy(alpha = 0.14f)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(if (isMiuix) RoundedCornerShape(15.dp) else MaterialTheme.shapes.large)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (isMiuix) {
            MiuixIcon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(23.dp),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun StorageSectionTitle(text: String, isMiuix: Boolean) {
    StorageCenteredContainer {
        if (isMiuix) {
            MiuixText(
                text = text,
                modifier = Modifier.padding(start = 28.dp, top = 18.dp, bottom = 6.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            Text(
                text = text,
                modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun StorageCenteredContainer(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = STORAGE_CONTENT_MAX_WIDTH_DP.dp)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageText(
    text: String,
    isMiuix: Boolean,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    if (isMiuix) {
        MiuixText(
            text = text,
            modifier = modifier,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            color = when {
                color != Color.Unspecified -> color
                secondary -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                else -> MiuixTheme.colorScheme.onSurface
            },
        )
    } else {
        val style = when {
            fontSize >= 28.sp -> MaterialTheme.typography.headlineMediumEmphasized.copy(fontFeatureSettings = "tnum")
            fontSize >= 18.sp -> MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
            fontSize >= 16.sp -> MaterialTheme.typography.bodyLarge
            fontSize >= 14.sp -> MaterialTheme.typography.bodyMedium
            else -> MaterialTheme.typography.bodySmall
        }
        Text(
            text = text,
            modifier = modifier,
            style = style,
            fontWeight = fontWeight ?: style.fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            color = when {
                color != Color.Unspecified -> color
                secondary -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

private fun readStorageSnapshot(context: Context): StorageSnapshot {
    val appInfo = context.applicationInfo
    val apkFiles = buildList {
        add(File(appInfo.sourceDir))
        appInfo.splitSourceDirs?.forEach { add(File(it)) }
    }
    val app = StorageBucket(
        size = apkFiles.sumOf { getFolderSize(it) },
        fileCount = apkFiles.count { it.exists() },
    )

    val internalCache = context.cacheDir
    val externalCache = context.externalCacheDir
    val screenshotDir = File(context.filesDir, "screenshots")
    val logsDir = File(context.filesDir, "logs")
    val downloadsDir = File(context.filesDir, "downloads")

    val cache = bucketOf(internalCache, externalCache)
    val legacyScreenshots = bucketOf(screenshotDir)
    val managedScreenshots = ScreenshotStorage.readStats(context)
    val screenshots = StorageBucket(
        size = managedScreenshots.size,
        fileCount = managedScreenshots.fileCount,
    )
    val logs = bucketOf(logsDir)
    val downloads = bucketOf(downloadsDir)
    val internalDataSize = getFolderSize(context.filesDir.parentFile)
    val internalDataFileCount = countFiles(context.filesDir.parentFile)
    val internalCacheFileCount = countFiles(internalCache)
    val retainedDataSize = (
        internalDataSize - getFolderSize(internalCache) - legacyScreenshots.size - logs.size - downloads.size
    ).coerceAtLeast(0L)
    val retainedDataFileCount = (
        internalDataFileCount - internalCacheFileCount - legacyScreenshots.fileCount -
            logs.fileCount - downloads.fileCount
    ).coerceAtLeast(0)

    return StorageSnapshot(
        app = app,
        retainedData = StorageBucket(
            size = retainedDataSize,
            fileCount = retainedDataFileCount,
        ),
        cache = cache,
        screenshots = screenshots,
        logs = logs,
        downloads = downloads,
    )
}

private fun bucketOf(vararg files: File?): StorageBucket = StorageBucket(
    size = files.sumOf { getFolderSize(it) },
    fileCount = files.sumOf { countFiles(it) },
)

private fun countFiles(file: File?): Int {
    if (file == null || !file.exists()) return 0
    if (file.isFile) return 1
    return file.listFiles()?.sumOf(::countFiles) ?: 0
}

private suspend fun clearStorageCategory(
    context: Context,
    category: CleanupCategory,
): StorageClearResult = when (category) {
    CleanupCategory.Cache -> {
        val success = clearDirectories(context.cacheDir, context.externalCacheDir)
        StorageClearResult(success, if (success) "临时缓存已清理" else "部分缓存无法清理")
    }
    CleanupCategory.Screenshots -> {
        val success = ScreenshotStorage.deleteAll(context)
        StorageClearResult(success, if (success) "识别截图已清理" else "部分截图无法清理")
    }
    CleanupCategory.Logs -> {
        val success = AppLogger.clearLogs(context)
        StorageClearResult(success, if (success) "诊断日志已清理" else "部分日志无法清理")
    }
    CleanupCategory.Downloads -> {
        if (UpdateHelper.isDownloading) {
            StorageClearResult(false, "更新文件正在下载，暂时无法清理")
        } else {
            val success = clearDirectories(File(context.filesDir, "downloads"))
            StorageClearResult(success, if (success) "更新安装包已清理" else "部分更新文件无法清理")
        }
    }
}

private fun clearDirectories(vararg directories: File?): Boolean {
    var success = true
    directories.filterNotNull().forEach { directory ->
        directory.listFiles()?.forEach { child ->
            if (!child.deleteRecursively()) success = false
        }
    }
    return success
}
