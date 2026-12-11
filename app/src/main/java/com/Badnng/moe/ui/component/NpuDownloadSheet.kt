package com.Badnng.moe.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.npu.NpuLibLoader
import com.Badnng.moe.npu.NpuModelDownloader
import com.Badnng.moe.npu.NpuSupport
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import com.Badnng.moe.ui.theme.NonPredictiveBackInterceptor
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication

/**
 * NPU 资源下载 BottomSheet(自动适配 Miuix / MD3E)
 *
 * @param show 是否显示
 * @param isMiuix 是否使用 Miuix 样式
 * @param arch 白名单内的 HTP 架构号
 * @param progress 下载进度列表
 * @param isDownloading 是否正在下载
 * @param onDownload 点击下载按钮
 * @param onDismiss 关闭回调
 */
@Composable
fun NpuDownloadSheet(
    show: Boolean,
    isMiuix: Boolean,
    arch: Int?,
    progress: List<NpuModelDownloader.FileProgress>,
    isDownloading: Boolean,
    isUpdate: Boolean = false,
    remoteVersion: String? = null,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (arch == null) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }
    }

    if (isMiuix) {
        MiuixNpuDownloadSheet(
            show = show,
            arch = arch,
            progress = progress,
            isDownloading = isDownloading,
            isUpdate = isUpdate,
            remoteVersion = remoteVersion,
            onDownload = onDownload,
            onDismiss = onDismiss,
            performHaptic = performHaptic,
        )
    } else if (show) {
        Md3eNpuDownloadSheet(
            arch = arch,
            progress = progress,
            isDownloading = isDownloading,
            isUpdate = isUpdate,
            remoteVersion = remoteVersion,
            onDownload = onDownload,
            onDismiss = onDismiss,
            performHaptic = performHaptic,
        )
    }
}

// ═══════════════════════════════════════════
//  Miuix 实现
// ═══════════════════════════════════════════

@Composable
private fun MiuixNpuDownloadSheet(
    show: Boolean,
    arch: Int,
    progress: List<NpuModelDownloader.FileProgress>,
    isDownloading: Boolean,
    isUpdate: Boolean,
    remoteVersion: String?,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
    performHaptic: () -> Unit,
) {
    val listState = rememberLazyListState()

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = androidx.compose.ui.graphics.Color.Transparent,
        progressiveBlur = true,
        title = if (isUpdate) "更新 NPU 运行库" else "下载 NPU 加速资源",
        allowDismiss = !isDownloading,
        enableNestedScroll = true,
        onDismissRequest = onDismiss,
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
            else listState.firstVisibleItemScrollOffset.toFloat()
        },
    ) { contentPadding ->
        val dismiss = LocalDismissState.current
        val indicationColor = MiuixTheme.colorScheme.onBackground
        val miuixIndication = remember(indicationColor) { MiuixIndication(color = indicationColor) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides miuixIndication
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 12.dp,
                    bottom = 12.dp,
                ),
            ) {
                item {
                    MiuixText(
                        text = npuDownloadSummary(arch, isUpdate, remoteVersion),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                    )
                }

                // 文件列表
                itemsIndexed(
                    items = progress,
                    key = { _, item -> item.fileName },
                    contentType = { _, _ -> NPU_DOWNLOAD_FILE_CONTENT_TYPE },
                ) { index, item ->
                    NpuDownloadFileItem(
                        fileName = item.fileName,
                        progress = item.fraction,
                        status = item.status,
                        bytesRead = item.bytesRead,
                        totalBytes = item.totalBytes,
                    )
                    if (index < progress.size - 1) {
                        Spacer(Modifier.height(8.dp))
                    }
                }

                // 如果还没开始下载,显示待下载文件列表
                if (progress.isEmpty()) {
                    item {
                        NpuPendingFileList(arch)
                    }
                }

                item {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassDialogButton(
                            onClick = { performHaptic(); dismiss?.invoke() },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                            enabled = !isDownloading,
                        ) {
                            MiuixText(
                                if (isDownloading) (if (isUpdate) "更新中..." else "下载中...") else "取消",
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                        GlassDialogButton(
                            onClick = { performHaptic(); onDownload() },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                            enabled = !isDownloading,
                        ) {
                            MiuixText(
                                when {
                                    isDownloading -> if (isUpdate) "更新中..." else "下载中..."
                                    isUpdate -> "开始更新"
                                    else -> "开始下载"
                                },
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NpuDownloadFileItem(
    fileName: String,
    progress: Float,
    status: NpuModelDownloader.FileProgress.Status,
    bytesRead: Long,
    totalBytes: Long,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiuixText(
                    text = fileName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                MiuixText(
                    text = when (status) {
                        NpuModelDownloader.FileProgress.Status.PENDING -> "等待中"
                        NpuModelDownloader.FileProgress.Status.DOWNLOADING -> "${(progress * 100).toInt()}%"
                        NpuModelDownloader.FileProgress.Status.DONE -> "完成"
                        NpuModelDownloader.FileProgress.Status.FAILED -> "失败"
                        NpuModelDownloader.FileProgress.Status.SKIPPED -> "已存在"
                    },
                    fontSize = 12.sp,
                    color = when (status) {
                        NpuModelDownloader.FileProgress.Status.DONE,
                        NpuModelDownloader.FileProgress.Status.SKIPPED -> MiuixTheme.colorScheme.primary
                        NpuModelDownloader.FileProgress.Status.FAILED -> MiuixTheme.colorScheme.error
                        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
            }

            if (status == NpuModelDownloader.FileProgress.Status.DOWNLOADING ||
                status == NpuModelDownloader.FileProgress.Status.DONE ||
                status == NpuModelDownloader.FileProgress.Status.SKIPPED) {
                MiuixLinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                    height = 6.dp,
                )
            }

            if (status == NpuModelDownloader.FileProgress.Status.DOWNLOADING && totalBytes > 0) {
                MiuixText(
                    text = "${formatBytes(bytesRead)} / ${formatBytes(totalBytes)}",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun NpuPendingFileList(arch: Int) {
    val files = npuFileList(arch)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        files.forEach { (name, size) ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixText(
                        text = name,
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    MiuixText(
                        text = size,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════
//  MD3E 实现
// ═══════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eNpuDownloadSheet(
    arch: Int,
    progress: List<NpuModelDownloader.FileProgress>,
    isDownloading: Boolean,
    isUpdate: Boolean,
    remoteVersion: String?,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
    performHaptic: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    // 面板最长占屏幕 80%,超出部分交给文件列表自己滚动,避免窄屏/大字体下按钮被顶出屏。
    // 注意不要给根 Column 加 fillMaxHeight:那会把 sheet 撑到高度上限,未展开时也占掉大半屏。
    val sheetMaxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.8f)
        .coerceAtLeast(320.dp)

    ModalBottomSheet(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        sheetMaxWidth = 640.dp,
    ) {
        NonPredictiveBackInterceptor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .heightIn(max = sheetMaxHeight)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isUpdate) "更新 NPU 运行库" else "下载 NPU 加速资源",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = npuDownloadSummary(arch, isUpdate, remoteVersion),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 文件列表:只有这一段可滚动,标题与按钮固定不动
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (progress.isNotEmpty()) {
                    progress.forEach { item ->
                        Md3eNpuDownloadFileItem(item)
                    }
                } else {
                    NpuPendingFileListMd3e(arch)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        performHaptic()
                        coroutineScope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = ButtonDefaults.shapes(),
                    enabled = !isDownloading
                ) {
                    Text(if (isDownloading) (if (isUpdate) "更新中..." else "下载中...") else "取消")
                }
                Button(
                    onClick = { performHaptic(); onDownload() },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = ButtonDefaults.shapes(),
                    enabled = !isDownloading
                ) {
                    Text(
                        when {
                            isDownloading -> if (isUpdate) "更新中..." else "下载中..."
                            isUpdate -> "开始更新"
                            else -> "开始下载"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Md3eNpuDownloadFileItem(item: NpuModelDownloader.FileProgress) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.fileName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = when (item.status) {
                        NpuModelDownloader.FileProgress.Status.PENDING -> "等待中"
                        NpuModelDownloader.FileProgress.Status.DOWNLOADING -> "${(item.fraction * 100).toInt()}%"
                        NpuModelDownloader.FileProgress.Status.DONE -> "完成"
                        NpuModelDownloader.FileProgress.Status.FAILED -> "失败"
                        NpuModelDownloader.FileProgress.Status.SKIPPED -> "已存在"
                    },
                    fontSize = 12.sp,
                    color = when (item.status) {
                        NpuModelDownloader.FileProgress.Status.DONE,
                        NpuModelDownloader.FileProgress.Status.SKIPPED -> MaterialTheme.colorScheme.primary
                        NpuModelDownloader.FileProgress.Status.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (item.status == NpuModelDownloader.FileProgress.Status.DOWNLOADING ||
                item.status == NpuModelDownloader.FileProgress.Status.DONE ||
                item.status == NpuModelDownloader.FileProgress.Status.SKIPPED) {
                if (item.fraction > 0) {
                    LinearWavyProgressIndicator(
                        progress = { item.fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                } else {
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun NpuPendingFileListMd3e(arch: Int) {
    val files = npuFileList(arch)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        files.forEach { (name, size) ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = size,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val NPU_DOWNLOAD_FILE_CONTENT_TYPE = "npu_download_file"

/** 架构专属文件大小未知时的占位符 —— 未知优于显示错误的 "0 B"。 */
private const val NPU_UNKNOWN_SIZE = "—"

private fun npuFileSizes(arch: Int): List<Pair<String, Long?>> = listOf(
    "libQnnHtp.so",
    "libQnnSystem.so",
    "libQnnHtpV${arch}Stub.so",
    NpuLibLoader.skelName(arch),
).map { name -> name to NpuLibLoader.expectedSizeOf(name, arch) } +
    (NpuSupport.DET_CTX_NAME to NpuLibLoader.archFileSizes(arch)?.detCtx)

private fun npuFileList(arch: Int): List<Pair<String, String>> =
    npuFileSizes(arch).map { (name, size) -> name to (size?.let(::formatBytes) ?: NPU_UNKNOWN_SIZE) }

private fun npuDownloadSummary(
    arch: Int,
    isUpdate: Boolean = false,
    remoteVersion: String? = null,
): String {
    if (isUpdate) {
        val versionSuffix = remoteVersion?.takeIf { it.isNotBlank() }?.let { "至 $it" }.orEmpty()
        return "正在校验并更新骁龙 NPU 运行库$versionSuffix，已为最新的文件将自动跳过"
    }
    val sizes = npuFileSizes(arch)
    val total = sizes.sumOf { (_, size) -> size ?: return "骁龙 NPU 加速需要下载以下资源" }
    return "骁龙 NPU 加速需要下载以下资源(约 ${formatBytes(total)})"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.size - 1)
    return String.format("%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
