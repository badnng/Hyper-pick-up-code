package com.Badnng.moe.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.RoundedCorner
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ocr.OcrDiagnosticSnapshotCodec
import com.Badnng.moe.ocr.OcrDiagnosticsPreferences
import com.Badnng.moe.ocr.PaddleOcrHelper
import com.Badnng.moe.recognition.SecureApiKeyStore
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.component.OcrDebugUiState
import com.Badnng.moe.ui.component.OcrTraceUiState
import com.Badnng.moe.ui.component.OrderDetailActions
import com.Badnng.moe.ui.component.OrderDetailUiState
import com.Badnng.moe.ui.component.OrderDiagnosticReportFormatter
import com.Badnng.moe.ui.component.ScreenshotCornerPercents
import com.Badnng.moe.ui.component.brandFeatureLabel
import com.Badnng.moe.ui.component.orderOriginalText
import com.Badnng.moe.ui.component.rememberScreenshotAspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OrderDetailHost(
    order: OrderEntity,
    bottomSpacing: Dp,
    modifier: Modifier = Modifier,
    /**
     * 顶栏占用的高度。必须由列表的 contentPadding 让出来（见 [OrderDetailUiState.topSpacing]），
     * 传进来后内容才能滑到顶栏下面并被顶栏的 ProgressiveBlur 采样。
     */
    topSpacing: Dp = 0.dp,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val haptic = LocalHapticFeedback.current
    val preferences = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    }
    val screenshotExists = remember(context, order.screenshotPath) {
        ScreenshotStorage.exists(context, order.screenshotPath)
    }
    val screenshotAspectRatio = rememberScreenshotAspectRatio(
        location = order.screenshotPath,
        available = screenshotExists,
    )
    val screenshotPreviewMaxHeight = remember(configuration.screenHeightDp) {
        (configuration.screenHeightDp * 0.50f).dp.coerceIn(240.dp, 460.dp)
    }
    val screenshotCornerPercents = rememberDisplayCornerPercents()
    val ocrDebugEnabled = remember(context, order.id) {
        preferences.getBoolean(OcrDiagnosticsPreferences.DETAILS_ENABLED_KEY, false)
    }
    val ocrDebugState = remember(order.id, order.ocrDiagnosticData, screenshotExists, ocrDebugEnabled) {
        if (!ocrDebugEnabled || !screenshotExists) {
            null
        } else if (order.ocrDiagnosticData.isNullOrBlank()) {
            OcrDebugUiState(errorMessage = "该订单未保存 OCR 调试数据")
        } else {
            OcrDiagnosticSnapshotCodec.decode(order.ocrDiagnosticData)?.let { result ->
                OcrDebugUiState(result = result)
            } ?: OcrDebugUiState(errorMessage = "OCR 调试数据无法解析")
        }
    }
    val ocrTrace = remember(order.id, order.ocrDiagnosticData, screenshotExists) {
        OcrDiagnosticSnapshotCodec.decodeEngine(order.ocrDiagnosticData)?.let { summary ->
            OcrTraceUiState(
                summary = summary,
                screenshotPath = order.screenshotPath,
                screenshotAvailable = screenshotExists,
            )
        }
    }
    var fullTextExpanded by remember(order.id) { mutableStateOf(false) }
    var technicalExpanded by remember(order.id) { mutableStateOf(false) }
    var hideLowConfidenceOcr by remember(order.id) { mutableStateOf(true) }
    var showFullScreen by remember(order.id) { mutableStateOf(false) }
    var showOcrTrace by remember(order.id) { mutableStateOf(false) }
    fun copy(label: String, value: String) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(label, value))
    }

    val performHaptic = {
        if (preferences.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val scope = rememberCoroutineScope()
    val brandFeature = remember(order.ocrDiagnosticData, order.takeoutCode, order.brandName) {
        brandFeatureLabel(order)
    }

    LocalAppUi.current.orderDetailContent(
        OrderDetailUiState(
            order = order,
            fullTextExpanded = fullTextExpanded,
            technicalExpanded = technicalExpanded,
            screenshotExists = screenshotExists,
            screenshotAspectRatio = screenshotAspectRatio,
            screenshotPreviewMaxHeight = screenshotPreviewMaxHeight,
            screenshotCornerPercents = screenshotCornerPercents,
            bottomSpacing = bottomSpacing,
            topSpacing = topSpacing,
            ocrDebugState = ocrDebugState,
            hideLowConfidenceOcr = hideLowConfidenceOcr,
            brandFeatureLabel = brandFeature,
            ocrTrace = ocrTrace,
        ),
        OrderDetailActions(
            onCopyCode = { copy("取餐码", order.takeoutCode) },
            onCopyOriginal = {
                orderOriginalText(order)?.let { copy("识别原文", it) }
            },
            onCopyDiagnostics = {
                scope.launch {
                    val appContext = context.applicationContext
                    val report = withContext(Dispatchers.IO) {
                        val knownSecrets = SecureApiKeyStore(appContext).exportApiKeys().values.toList()
                        OrderDiagnosticReportFormatter.build(
                            order = order,
                            appVersion = OrderDiagnosticEnvironment.appVersion(appContext),
                            deviceName = OrderDiagnosticEnvironment.deviceName,
                            androidVersion = OrderDiagnosticEnvironment.androidVersion,
                            screenshotExists = screenshotExists,
                            knownSecrets = knownSecrets,
                        )
                    }
                    copy("澎湃记识别诊断", report)
                }
            },
            onCopyOcrDebug = {
                ocrDebugState?.result?.let { result ->
                    copy("本地 OCR 原始结果", formatOcrDebugResult(result))
                }
            },
            onOpenOcrTrace = {
                if (ocrTrace != null) showOcrTrace = true
            },
            onToggleOcrLowConfidence = {
                hideLowConfidenceOcr = !hideLowConfidenceOcr
            },
            onToggleFullText = { fullTextExpanded = !fullTextExpanded },
            onToggleTechnical = { technicalExpanded = !technicalExpanded },
            onShowImage = { if (screenshotExists) showFullScreen = true },
            onShareScreenshot = {
                if (screenshotExists) {
                    shareOriginalScreenshot(context, order.screenshotPath)
                }
            },
            performHaptic = performHaptic,
        ),
        modifier,
    )

    if (showFullScreen && screenshotExists) {
        FullScreenImageDialog(order.screenshotPath) {
            showFullScreen = false
        }
    }

    if (showOcrTrace) {
        ocrTrace?.let { trace ->
            LocalAppUi.current.ocrTracePage(trace) { showOcrTrace = false }
        }
    }
}

internal fun shareOriginalScreenshot(context: Context, location: String) {
    val uri = ScreenshotStorage.shareUri(context, location)
    if (uri == null) {
        Toast.makeText(context, "原图不可用", Toast.LENGTH_SHORT).show()
        return
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = ScreenshotStorage.mimeType(context, location)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, "识别截图原图", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "分享原图"))
    }.onFailure {
        Toast.makeText(context, "没有可用的分享应用", Toast.LENGTH_SHORT).show()
    }
}

private object OrderDiagnosticEnvironment {
    @Volatile
    private var appVersionCache: String? = null

    fun appVersion(context: Context): String {
        appVersionCache?.let { return it }
        return synchronized(this) {
            appVersionCache ?: runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty().ifBlank { "未知" }.also { appVersionCache = it }
        }
    }

    val deviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
    val androidVersion: String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}

private fun formatOcrDebugResult(result: PaddleOcrHelper.DiagnosticResult): String = buildString {
    appendLine("PP-OCRv6 Tiny 原始识别结果")
    appendLine("检测耗时: ${result.detectionTimeMs} ms")
    appendLine("识别耗时: ${result.recognitionTimeMs} ms")
    appendLine("总耗时: ${result.totalTimeMs} ms")
    appendLine()
    result.textBlocks.forEachIndexed { index, block ->
        val confidence = String.format(
            Locale.US,
            "%.2f%%",
            block.confidence.coerceIn(0f, 1f) * 100f,
        )
        appendLine("${index + 1}. ${block.text}\t准确率=$confidence")
    }
}.trimEnd()

@Composable
internal fun rememberDisplayCornerPercents(): ScreenshotCornerPercents {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    var corners by remember(view) { mutableStateOf(ScreenshotCornerPercents()) }

    LaunchedEffect(view, configuration.screenWidthDp, configuration.screenHeightDp) {
        withFrameNanos { }
        val insets = view.rootWindowInsets
        val windowWidth = view.width.takeIf { it > 0 }
            ?: view.resources.displayMetrics.widthPixels.coerceAtLeast(1)

        fun percent(position: Int): Int {
            val radius = insets?.getRoundedCorner(position)?.radius ?: 0
            return if (radius > 0) {
                (radius * 100f / windowWidth).roundToInt().coerceIn(2, 24)
            } else {
                4
            }
        }

        corners = ScreenshotCornerPercents(
            topLeft = percent(RoundedCorner.POSITION_TOP_LEFT),
            topRight = percent(RoundedCorner.POSITION_TOP_RIGHT),
            bottomRight = percent(RoundedCorner.POSITION_BOTTOM_RIGHT),
            bottomLeft = percent(RoundedCorner.POSITION_BOTTOM_LEFT),
        )
    }
    return corners
}
