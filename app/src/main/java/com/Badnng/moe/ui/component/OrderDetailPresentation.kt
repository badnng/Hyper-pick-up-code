package com.Badnng.moe.ui.component

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.ocr.EngineRecognitionSummary
import com.Badnng.moe.ocr.OcrDiagnosticSnapshotCodec
import com.Badnng.moe.recognition.OnlineRecognitionProvider
import com.Badnng.moe.recognition.RecognitionInputType
import com.Badnng.moe.recognition.RecognitionMode
import com.Badnng.moe.recognition.RecognitionTrigger
import com.Badnng.moe.recognition.RecognitionDiagnosticRedactor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val LEGACY_DIAGNOSTIC_VALUE = "旧版数据未记录"
const val UNRECORDED_VALUE = "未记录"

fun brandFeatureLabel(order: OrderEntity): String? =
    com.Badnng.moe.recognition.BrandFeatureRecognition.diagnosticLabel(
        order.ocrDiagnosticData, order.takeoutCode, order.brandName,
    )

fun displayablePickupLocation(value: String?): String? = value?.trim()?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }

fun displayableRawPickupLocation(order: OrderEntity): String? {
    val raw = displayablePickupLocation(order.rawPickupLocation) ?: return null
    val current = displayablePickupLocation(order.pickupLocation)
    return if (current != null && raw.equals(current, ignoreCase = true)) null else raw
}

data class OrderDetailUiState(
    val order: OrderEntity,
    val fullTextExpanded: Boolean,
    val technicalExpanded: Boolean,
    val screenshotExists: Boolean,
    val screenshotAspectRatio: Float,
    val screenshotPreviewMaxHeight: Dp,
    val screenshotCornerPercents: ScreenshotCornerPercents,
    val bottomSpacing: Dp,
    /**
     * 顶栏高度：必须以 LazyColumn 的 contentPadding 让出来，不能当作外补边压在下层容器上。
     * 压在外层会让列表视口从顶栏下沿开始，内容滑到那里就被裁掉、永远进不到顶栏下面，
     * 顶栏的 ProgressiveBlur 也就没东西可模糊（表现为「往上滑的信息没有被模糊」）。
     */
    val topSpacing: Dp = 0.dp,
    val ocrDebugState: OcrDebugUiState? = null,
    val hideLowConfidenceOcr: Boolean = true,
    val brandFeatureLabel: String? = null,
    /** 识别流程排查（原图 → 二次截图 → 提取结果）；无引擎摘要时为 null */
    val ocrTrace: OcrTraceUiState? = null,
)

/** 「识别流程排查」页要展示的数据：引擎摘要 + 原图位置。 */
data class OcrTraceUiState(
    val summary: EngineRecognitionSummary,
    val screenshotPath: String,
    val screenshotAvailable: Boolean,
)

data class ScreenshotCornerPercents(
    val topLeft: Int = 4,
    val topRight: Int = 4,
    val bottomRight: Int = 4,
    val bottomLeft: Int = 4,
)

fun ScreenshotCornerPercents.toRoundedCornerShape(): RoundedCornerShape = RoundedCornerShape(
    topStart = CornerSize(topLeft),
    topEnd = CornerSize(topRight),
    bottomEnd = CornerSize(bottomRight),
    bottomStart = CornerSize(bottomLeft),
)

data class OrderDetailActions(
    val onCopyCode: () -> Unit,
    val onCopyOriginal: () -> Unit,
    val onCopyDiagnostics: () -> Unit,
    val onCopyOcrDebug: () -> Unit,
    val onOpenOcrTrace: () -> Unit,
    val onToggleOcrLowConfidence: () -> Unit,
    val onToggleFullText: () -> Unit,
    val onToggleTechnical: () -> Unit,
    val onShowImage: () -> Unit,
    val onShareScreenshot: () -> Unit,
    val performHaptic: () -> Unit,
    val onEditPickupLocation: () -> Unit = {},
)

fun recognitionModeLabel(order: OrderEntity): String {
    val mode = RecognitionMode.fromKey(order.recognitionMode) ?: return LEGACY_DIAGNOSTIC_VALUE
    return if (mode == RecognitionMode.ONLINE && order.recognitionUsedOfflineFallback == true) {
        "在线识别 → 离线降级"
    } else {
        mode.displayName
    }
}

fun recognitionInputLabel(order: OrderEntity): String =
    RecognitionInputType.fromKey(order.recognitionInputType)?.displayName ?: LEGACY_DIAGNOSTIC_VALUE

fun recognitionTriggerLabel(order: OrderEntity): String =
    RecognitionTrigger.fromKey(order.recognitionTrigger)?.displayName ?: LEGACY_DIAGNOSTIC_VALUE

fun recognitionProviderLabel(order: OrderEntity): String {
    return when (RecognitionMode.fromKey(order.recognitionMode)) {
        RecognitionMode.OFFLINE, RecognitionMode.MANUAL -> "不适用"
        RecognitionMode.ONLINE -> order.recognitionProvider?.let {
            OnlineRecognitionProvider.entries.firstOrNull { provider -> provider.key == it }?.displayName ?: it
        } ?: LEGACY_DIAGNOSTIC_VALUE
        null -> LEGACY_DIAGNOSTIC_VALUE
    }
}

fun recognitionModelLabel(order: OrderEntity): String {
    return when (RecognitionMode.fromKey(order.recognitionMode)) {
        RecognitionMode.OFFLINE, RecognitionMode.MANUAL -> "不适用"
        RecognitionMode.ONLINE -> order.recognitionModel ?: LEGACY_DIAGNOSTIC_VALUE
        null -> LEGACY_DIAGNOSTIC_VALUE
    }
}

fun recognitionDurationLabel(order: OrderEntity): String = order.recognitionDurationMs?.let { duration ->
    if (duration >= 1_000L) {
        String.format(Locale.ROOT, "%d ms（%.2f s）", duration, duration / 1_000f)
    } else {
        "$duration ms"
    }
} ?: LEGACY_DIAGNOSTIC_VALUE

fun recognitionFallbackLabel(order: OrderEntity): String = when (order.recognitionUsedOfflineFallback) {
    true -> "是"
    false -> "否"
    null -> LEGACY_DIAGNOSTIC_VALUE
}

fun recognitionErrorSummaryLabel(order: OrderEntity): String =
    recognitionOptionalValue(order, order.recognitionError)

fun recognitionErrorDetailLabel(order: OrderEntity): String =
    recognitionOptionalValue(order, order.recognitionErrorDetail)

fun orderOriginalText(order: OrderEntity): String? {
    order.fullText?.takeIf { it.isNotBlank() }?.let { return it }
    return order.recognizedText.takeIf {
        it.isNotBlank() && it !in GENERIC_RECOGNIZED_TEXT
    }
}

private val ORDER_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

fun formatOrderTime(value: Long?): String = value?.let {
    Instant.ofEpochMilli(it)
        .atZone(ZoneId.systemDefault())
        .format(ORDER_TIME_FORMATTER.withLocale(Locale.getDefault()))
} ?: "未完成"

object OrderDiagnosticReportFormatter {
    fun build(
        order: OrderEntity,
        appVersion: String,
        deviceName: String,
        androidVersion: String,
        screenshotExists: Boolean,
        knownSecrets: Collection<String> = emptyList(),
    ): String {
        val report = buildString {
            appendLine("澎湃记识别诊断 v1")
            appendLine("应用版本: $appVersion")
            appendLine("设备: $deviceName")
            appendLine("Android: $androidVersion")
            appendLine()
            appendLine("[订单]")
            appendLine("订单 ID: ${order.id}")
            appendLine("分组 ID: ${order.groupId ?: "无"}")
            appendLine("状态: ${if (order.isCompleted) "已完成" else "未完成"}")
            appendLine("创建时间: ${formatOrderTime(order.createdAt)}")
            appendLine("完成时间: ${formatOrderTime(order.completedAt)}")
            appendLine("类型: ${order.orderType}")
            appendLine("品牌: ${order.brandName.orUnrecordedValue()}")
            brandFeatureLabel(order)?.let { appendLine("品牌判定依据: $it") }
            appendLine("取餐码/取件码: ${order.takeoutCode}")
            appendLine("取件位置: ${displayablePickupLocation(order.pickupLocation).orUnrecordedValue()}")
            appendLine()
            appendLine("[来源]")
            appendLine("来源应用: ${order.sourceApp.orUnrecordedValue()}")
            appendLine("来源包名: ${order.sourcePackage.orUnrecordedValue()}")
            appendLine("触发方式: ${recognitionTriggerLabel(order)}")
            appendLine("输入类型: ${recognitionInputLabel(order)}")
            appendLine()
            appendLine("[识别执行]")
            appendLine("识别路径: ${recognitionModeLabel(order)}")
            appendLine("供应商: ${recognitionProviderLabel(order)}")
            appendLine("模型: ${recognitionModelLabel(order)}")
            appendLine("总耗时: ${recognitionDurationLabel(order)}")
            appendLine("离线降级: ${recognitionFallbackLabel(order)}")
            appendLine("错误摘要: ${recognitionErrorSummaryLabel(order)}")
            appendLine("错误详情:")
            appendLine(recognitionErrorDetailLabel(order))
            val engine = OcrDiagnosticSnapshotCodec.decodeEngine(order.ocrDiagnosticData)
            if (engine != null) {
                appendLine()
                appendLine("[词汇引擎]")
                appendLine("页面类型: ${engine.pageType.ifBlank { UNRECORDED_VALUE }}")
                appendLine("品牌: ${engine.brand.orUnrecordedValue()}")
                appendLine("关键词命中: ${engine.keywordHitCount}")
                appendLine("裁剪区: ${engine.cropCount}")
                appendLine("屏蔽区域: ${engine.blockedRegionCount}")
                appendLine("识别码数: ${engine.codeCount}")
                appendLine("识别码: ${engine.codes.joinToString("、").ifBlank { "无" }}")
                appendLine("引擎耗时: ${engine.totalMs} ms")
            }
            appendLine()
            appendLine("[二维码原始数据]")
            appendLine(order.qrCodeData.orUnrecordedValue())
            appendLine()
            appendLine("[原文]")
            appendLine(
                orderOriginalText(order) ?: if (order.recognitionMode == null) {
                    LEGACY_DIAGNOSTIC_VALUE
                } else {
                    UNRECORDED_VALUE
                },
            )
            appendLine()
            appendLine("[截图]")
            appendLine("文件存在: ${if (screenshotExists) "是" else "否"}")
            appendLine("路径: ${order.screenshotPath.ifBlank { "无" }}")
        }.trimEnd()
        return RecognitionDiagnosticRedactor.redact(report, knownSecrets).orEmpty()
    }
}

private fun recognitionOptionalValue(order: OrderEntity, value: String?): String =
    value?.takeIf(String::isNotBlank)
        ?: if (order.recognitionMode == null) LEGACY_DIAGNOSTIC_VALUE else "无"

private fun String?.orUnrecordedValue(): String = this?.takeIf { it.isNotBlank() } ?: UNRECORDED_VALUE

private val GENERIC_RECOGNIZED_TEXT = setOf(
    "自动识别",
    "分享识别",
    "图片识别",
    "手动输入",
)
