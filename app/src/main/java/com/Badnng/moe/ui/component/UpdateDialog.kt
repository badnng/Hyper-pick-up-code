package com.Badnng.moe.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.helper.UpdateHelper
import com.Badnng.moe.helper.UpdateInfo
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import com.Badnng.moe.ui.theme.NonPredictiveBackInterceptor
import kotlinx.coroutines.delay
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

// ═══════════════════════════════════════════
//  兼容层：自动切换 Miuix / MD3E
// ═══════════════════════════════════════════

/**
 * 更新确认弹窗（自动适配 Miuix / MD3E）
 */
@Composable
fun UpdateSheet(
    show: Boolean,
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    val isMiuix = rememberMiuixStyle()
    if (isMiuix) {
        MiuixUpdateSheet(show = show, updateInfo = updateInfo, onDismiss = onDismiss, onInstall = onInstall)
    } else if (show) {
        Md3eUpdateSheet(updateInfo = updateInfo, onDismiss = onDismiss, onInstall = onInstall)
    }
}

/**
 * 更新进度弹窗（自动适配 Miuix / MD3E）
 * @param progress 进度 0f..1f，null 表示不确定状态
 */
@Composable
fun UpdateProgressSheet(
    show: Boolean,
    updateInfo: UpdateInfo,
    progress: Float?,
    isPaused: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit
) {
    val isMiuix = rememberMiuixStyle()
    if (isMiuix) {
        MiuixUpdateProgressSheet(
            show = show,
            updateInfo = updateInfo,
            progress = progress?.coerceIn(0f, 1f),
            isPaused = isPaused,
            onPause = onPause,
            onResume = onResume,
            onDismiss = onDismiss,
        )
    } else if (show) {
        Md3eUpdateProgressSheet(
            updateInfo = updateInfo,
            progress = progress?.coerceIn(0f, 1f),
            isPaused = isPaused,
            onPause = onPause,
            onResume = onResume,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun QuarkUpdateDownloadButton(modifier: Modifier = Modifier, enabled: Boolean = true) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val preferences = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    }
    Box(modifier.fillMaxWidth()) {
        LocalAppUi.current.updateDownloadButton("复制口令并打开夸克下载", enabled) {
            if (preferences.getBoolean("haptic_enabled", true)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            UpdateHelper.copyAndOpenQuarkDownload(context)
        }
    }
}

@Composable
internal fun MiuixUpdateDownloadButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    GlassDialogButton(
        onClick = onClick,
        enabled = enabled,
        role = GlassDialogButtonRole.Primary,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) {
        MiuixText(text, style = MiuixTheme.textStyles.button, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Md3eUpdateDownloadButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shapes = ButtonDefaults.shapes(),
    ) {
        Text(text, textAlign = TextAlign.Center)
    }
}

// ═══════════════════════════════════════════
//  Miuix 实现
// ═══════════════════════════════════════════

@Composable
private fun MiuixUpdateSheet(
    show: Boolean,
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    val releaseNotesHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.30f)
        .coerceIn(160.dp, 360.dp)
    val listState = rememberLazyListState()

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = androidx.compose.ui.graphics.Color.Transparent,
        progressiveBlur = true,
        title = "发现新版本",
        allowDismiss = true,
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
        CompositionLocalProvider(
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
                        text = updateInfo.versionName,
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                    )
                }
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(releaseNotesHeight)
                            .padding(bottom = 12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            MiuixText(
                                text = updateInfo.releaseNotes,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                                lineHeight = 20.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    QuarkUpdateDownloadButton(Modifier.padding(bottom = 12.dp))
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassDialogButton(
                            onClick = { dismiss?.invoke() },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText("取消", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = onInstall,
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText("更新", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixUpdateProgressSheet(
    show: Boolean,
    updateInfo: UpdateInfo,
    progress: Float?,
    isPaused: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit
) {
    val releaseNotesHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.30f)
        .coerceIn(160.dp, 360.dp)
    val listState = rememberLazyListState()

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = androidx.compose.ui.graphics.Color.Transparent,
        progressiveBlur = true,
        title = "正在更新",
        allowDismiss = false,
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
        CompositionLocalProvider(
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
                        text = updateInfo.versionName,
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                    )
                }
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(releaseNotesHeight)
                            .padding(bottom = 12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            MiuixText(
                                text = updateInfo.releaseNotes,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                                lineHeight = 20.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    MiuixUpdateProgressSection(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassDialogButton(
                            onClick = { dismiss?.invoke() },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText("后台更新", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = { if (isPaused) onResume() else onPause() },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText(if (isPaused) "继续" else "暂停", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }
        }
    }
}

/** Miuix 进度叶节点：动画只影响进度条，不带动整张弹层重组。 */
@Composable
private fun MiuixUpdateProgressSection(progress: Float?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixText(
            text = if (progress == null) "正在获取更新信息..." else "${(progress * 100).toInt()}%",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(start = 4.dp)
        )
        MiuixAnimatedProgressBar(progress = progress)
    }
}

@Composable
private fun MiuixAnimatedProgressBar(progress: Float?) {
    if (progress == null) {
        MiuixProgressBar(progress = null)
    } else {
        val animatedProgress by animateFloatAsState(
            targetValue = progress,
            animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "updateDownloadProgress",
        )
        MiuixProgressBar(progress = animatedProgress.coerceIn(0f, 1f))
    }
}

@Composable
private fun MiuixProgressBar(progress: Float?) {
    MiuixLinearProgressIndicator(
        progress = progress,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp)),
        height = 8.dp,
    )
}

// ═══════════════════════════════════════════
//  MD3E 实现
// ═══════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eUpdateSheet(
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    val largeFont = LocalDensity.current.fontScale >= 1.2f
    val releaseNotesHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.30f)
        .coerceIn(160.dp, 360.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    var installEnabled by remember(updateInfo.versionCode) { mutableStateOf(false) }

    // 避免“检查更新”按钮的同一次触摸抬起事件落到刚出现的更新按钮上。
    LaunchedEffect(updateInfo.versionCode) {
        delay(400)
        installEnabled = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        sheetMaxWidth = 640.dp,
    ) {
        NonPredictiveBackInterceptor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "发现新版本",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = updateInfo.versionName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(releaseNotesHeight),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            QuarkUpdateDownloadButton(enabled = installEnabled)
            if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                sheetState.hide()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("暂不更新", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = {
                            installEnabled = false
                            coroutineScope.launch {
                                sheetState.hide()
                                onInstall()
                            }
                        },
                        enabled = installEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("立即更新", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                sheetState.hide()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("暂不更新", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            installEnabled = false
                            coroutineScope.launch {
                                sheetState.hide()
                                onInstall()
                            }
                        },
                        enabled = installEnabled,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("立即更新", maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eUpdateProgressSheet(
    updateInfo: UpdateInfo,
    progress: Float?,
    isPaused: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit
) {
    val largeFont = LocalDensity.current.fontScale >= 1.2f
    val releaseNotesHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.30f)
        .coerceIn(160.dp, 360.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        sheetMaxWidth = 640.dp,
    ) {
        NonPredictiveBackInterceptor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "正在更新",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = updateInfo.versionName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(releaseNotesHeight),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when {
                        isPaused -> "下载已暂停"
                        progress == null -> "正在连接下载服务器..."
                        else -> "${(progress * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Md3eAnimatedProgressBar(progress = progress)
            }
            if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                sheetState.hide()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("后台更新", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = if (isPaused) onResume else onPause,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(if (isPaused) "继续" else "暂停", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                sheetState.hide()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text("后台更新")
                    }
                    Button(
                        onClick = if (isPaused) onResume else onPause,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(if (isPaused) "继续" else "暂停")
                    }
                }
            }
        }
    }
}

/** MD3E 进度叶节点：progress 走 lambda 在 Draw 阶段读取，动画不重组弹层。 */
@Composable
private fun Md3eAnimatedProgressBar(progress: Float?) {
    if (progress == null) {
        LinearWavyProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    } else {
        val animatedProgress = animateFloatAsState(
            targetValue = progress,
            animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "updateDownloadProgress",
        )
        LinearWavyProgressIndicator(
            progress = { animatedProgress.value },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}
