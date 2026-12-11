package com.Badnng.moe.recognition

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException
import com.Badnng.moe.ocr.MultiRecognitionResult
import com.Badnng.moe.ocr.EngineRecognitionSummary
import com.Badnng.moe.ocr.OcrCropTrace
import com.Badnng.moe.ocr.OcrDiagnosticSnapshotCodec
import com.Badnng.moe.ocr.OcrDiagnosticsPreferences
import com.Badnng.moe.ocr.OcrTraceLine
import com.Badnng.moe.ocr.RecognitionResult
import com.Badnng.moe.ocr.TextRecognitionHelper
import com.Badnng.moe.privacy.PrivacyConsent
import com.Badnng.moe.rules.RecognitionRuleEngine
import com.Badnng.moe.rules.LuckinQrRule
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class RoutedRecognitionResult(
    val orders: List<RecognitionResult>,
    val metadata: RecognitionExecutionMetadata,
) {
    val usedOfflineFallback: Boolean get() = metadata.usedOfflineFallback
    val onlineError: String? get() = metadata.errorSummary
}

private data class OfflineImageRecognition(
    val orders: List<RecognitionResult>,
    val ocrDiagnosticData: String?,
    val rawFullText: String,
)

/** 离线识别输入：裁掉黑边后的图 + 相对原图的偏移（用于把裁剪框画回原图）。 */
private data class PreparedOfflineBitmap(
    val bitmap: Bitmap,
    val offsetX: Int,
    val offsetY: Int,
)

class RecognitionRouter(context: Context) {
    private val appContext = context.applicationContext
    private val settings = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    suspend fun recognizeImage(
        bitmap: Bitmap,
        sourceApp: String? = null,
        sourcePackage: String? = null,
        trigger: RecognitionTrigger = RecognitionTrigger.IMPORTED_IMAGE,
    ): RoutedRecognitionResult = withContext(Dispatchers.Default) {
        // 图片识别的规则匹配、词汇两步引擎与 PaddleOCR 推理都是 CPU 密集段，
        // 统一在 Default 执行；条码扫描内部仍按 ML Kit 要求切 Main。
        BrandFeatureRecognition.apply(
            appContext, recognizeImageInternal(bitmap, sourceApp, sourcePackage, trigger),
        )
    }

    private suspend fun recognizeImageInternal(
        bitmap: Bitmap,
        sourceApp: String? = null,
        sourcePackage: String? = null,
        trigger: RecognitionTrigger = RecognitionTrigger.IMPORTED_IMAGE,
    ): RoutedRecognitionResult {
        val startedAt = SystemClock.elapsedRealtime()
        if (!OnlineRecognitionPreferences.isOnline(appContext)) {
            val offlineResult = offlineRecognizeImage(bitmap, sourceApp, sourcePackage, trigger)
            return RoutedRecognitionResult(
                orders = offlineResult.orders,
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.OFFLINE,
                    inputType = RecognitionInputType.IMAGE,
                    trigger = trigger,
                    durationMs = SystemClock.elapsedRealtime() - startedAt,
                    ocrDiagnosticData = offlineResult.ocrDiagnosticData,
                ),
            )
        }

        var provider: OnlineRecognitionProvider? = null
        var model: OnlineRecognitionModel? = null
        var barcodeMs: Long? = null
        var barcodeStartedAt: Long? = null
        var onlineStartedAt: Long? = null
        var onlineMs: Long? = null
        var ocrStartedAt: Long? = null
        var ocrMs: Long? = null
        var parallelOcrResult: Result<OfflineImageRecognition>? = null
        return try {
            requirePrivacyConsent()
            val selectedProvider = OnlineRecognitionPreferences.provider(appContext)
            val selectedModel = OnlineRecognitionPreferences.model(appContext, selectedProvider)
            provider = selectedProvider
            model = selectedModel
            val barcodeStarted = SystemClock.elapsedRealtime()
            barcodeStartedAt = barcodeStarted
            val barcodeMatch = scanBarcode(bitmap)
            barcodeMs = SystemClock.elapsedRealtime() - barcodeStarted
            val qrCode = barcodeMatch?.value
            val qrBrand = barcodeMatch?.brand
            val onlineStarted = SystemClock.elapsedRealtime()
            onlineStartedAt = onlineStarted
            ocrStartedAt = onlineStarted
            // 第二阶段：在线请求与本地 OCR 并行。supervisorScope 保证 OCR 初始化/识别的
            // 业务失败不会取消在线请求；两边业务异常分别封装为 Result，
            // CancellationException 单独重抛（禁止 runCatching 吞外部取消）。
            // Router 已扫过条码，在线并行时传 skipBarcodeScan=true 与已知二维码，避免重复扫描。
            val (onlineOutcome, ocrOutcome) = supervisorScope {
                val onlineDeferred = async {
                    val deferredStartedAt = SystemClock.elapsedRealtime()
                    val deferredResult: Result<List<RecognitionResult>> = try {
                        val onlineOrders = OnlineRecognitionClient(appContext).recognizeImage(
                            bitmap = bitmap,
                            provider = selectedProvider,
                            model = selectedModel,
                            mimoBillingMode = OnlineRecognitionPreferences.mimoBillingMode(appContext),
                            barcodeBrandHint = qrBrand?.name,
                        )
                        if (onlineOrders.isEmpty()) {
                            val message = qrBrand?.let { "在线识别未返回${it.name}二维码订单" }
                                ?: "在线识别未返回有效订单"
                            throw OnlineRecognitionException(message)
                        }
                        Result.success(onlineOrders)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                    deferredResult to (SystemClock.elapsedRealtime() - deferredStartedAt)
                }
                val ocrDeferred = async {
                    val deferredStartedAt = SystemClock.elapsedRealtime()
                    val deferredResult: Result<OfflineImageRecognition> = try {
                        Result.success(
                            offlineRecognizeImage(
                                bitmap = bitmap,
                                sourceApp = sourceApp,
                                sourcePackage = sourcePackage,
                                trigger = trigger,
                                skipBarcodeScan = true,
                                knownQrCode = qrCode,
                            ),
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        // OCR 侧的 Error 也只降级该分支，不能拖垮已经成功的在线结果。
                        Result.failure(error)
                    }
                    deferredResult to (SystemClock.elapsedRealtime() - deferredStartedAt)
                }
                val onlinePair = onlineDeferred.await()
                val ocrPair = ocrDeferred.await()
                // 原生 OCR 不可中断时，等待结束后仍须在合并/回退前检查父协程取消。
                currentCoroutineContext().ensureActive()
                onlinePair to ocrPair
            }
            onlineMs = onlineOutcome.second
            ocrMs = ocrOutcome.second
            parallelOcrResult = ocrOutcome.first
            val onlineError = onlineOutcome.first.exceptionOrNull()
            if (onlineError != null) {
                // 在线失败/空订单：交给外层 catch(Exception) 走既有回退路径；
                // 回退直接复用 parallelOcrResult，不再串行重跑 OCR。
                throw (onlineError as? Exception) ?: OnlineRecognitionException("在线识别失败")
            }
            val orders = onlineOutcome.first.getOrThrow()
            val ocrSuccess = ocrOutcome.first.getOrNull()
            if (ocrSuccess == null) {
                // OCR 失败而在线成功：降级保留在线订单与模型已有 fullText（无则为空），
                // 不整体失败、不标 usedOfflineFallback；日志不含正文/码值。
                val ocrErrorKind = ocrOutcome.first.exceptionOrNull()?.javaClass?.simpleName ?: "unknown"
                Log.w(
                    TAG,
                    "parallel OCR failed while online succeeded; keeping online result " +
                        "errorKind=$ocrErrorKind ocrMs=${ocrOutcome.second}",
                )
            }
            val ocrRawText = ocrSuccess?.rawFullText.orEmpty()
            // 页面级 fullText 合并：仅补空白的在线 fullText，不按位置合并品牌/二维码，
            // 不混入任何离线候选订单；后续仍走既有条码/自定义地点/品牌后处理。
            val ordersWithFullText = if (ocrSuccess != null && ocrRawText.isNotBlank()) {
                orders.map { order ->
                    if (order.fullText.isBlank()) order.copy(fullText = ocrRawText) else order
                }
            } else {
                orders
            }
            val totalMs = SystemClock.elapsedRealtime() - startedAt
            val result = RoutedRecognitionResult(
                orders = applyCustomPickupLocations(mergeBarcodeResult(ordersWithFullText, qrCode, qrBrand)),
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.ONLINE,
                    inputType = RecognitionInputType.IMAGE,
                    trigger = trigger,
                    providerKey = selectedProvider.key,
                    modelId = selectedModel.id,
                    durationMs = totalMs,
                    ocrDiagnosticData = ocrSuccess?.ocrDiagnosticData,
                ),
            )
            logOnlineOutcome(
                inputType = RecognitionInputType.IMAGE,
                trigger = trigger,
                providerKey = selectedProvider.key,
                modelId = selectedModel.id,
                barcodeMs = barcodeMs,
                onlineMs = onlineMs,
                ocrMs = ocrMs,
                totalMs = totalMs,
                outcome = "success",
                errorKind = if (ocrSuccess == null) "ocr_failed" else "none",
            )
            result
        } catch (error: CancellationException) {
            // 外部取消（父协程/页面/服务销毁）：只记录归因后向上抛，
            // 不 Toast、不启动离线 OCR；在线自身 callTimeout 由客户端作为
            // 普通 IOException 抛出，仍走下面的 Exception 回退分支。
            val now = SystemClock.elapsedRealtime()
            logOnlineOutcome(
                inputType = RecognitionInputType.IMAGE,
                trigger = trigger,
                providerKey = provider?.key,
                modelId = model?.id,
                barcodeMs = barcodeMs ?: barcodeStartedAt?.let { now - it },
                onlineMs = onlineMs ?: onlineStartedAt?.let { now - it },
                ocrMs = ocrMs ?: ocrStartedAt?.let { now - it },
                totalMs = now - startedAt,
                outcome = "cancelled",
                errorKind = "cancelled",
            )
            throw error
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            val failedOnlineMs = onlineMs
                ?: onlineStartedAt?.let { SystemClock.elapsedRealtime() - it }
            val secrets = diagnosticSecrets(provider)
            val message = RecognitionDiagnosticRedactor.redact(error.message ?: "在线识别失败", secrets)
                ?: "在线识别失败"
            notifyOfflineFallback()
            // 在线失败时优先复用并行完成的离线结果；若 OCR 也失败，则用全新 helper
            // 按原串行路径再试一次，给瞬态初始化失败恢复机会，而不是直接吞掉在线错误。
            // 重试仍失败才向外抛离线异常，与既有“离线识别失败外抛”语义一致。
            val offlineResult = parallelOcrResult?.getOrNull()
                ?: offlineRecognizeImage(bitmap, sourceApp, sourcePackage, trigger)
            val totalMs = SystemClock.elapsedRealtime() - startedAt
            val result = RoutedRecognitionResult(
                orders = offlineResult.orders,
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.ONLINE,
                    inputType = RecognitionInputType.IMAGE,
                    trigger = trigger,
                    providerKey = provider?.key,
                    modelId = model?.id,
                    usedOfflineFallback = true,
                    errorSummary = message,
                    errorDetail = RecognitionDiagnosticRedactor.redact(
                        (error as? OnlineRecognitionException)?.diagnosticDetail,
                        secrets,
                    ),
                    durationMs = totalMs,
                    ocrDiagnosticData = offlineResult.ocrDiagnosticData,
                ),
            )
            logOnlineOutcome(
                inputType = RecognitionInputType.IMAGE,
                trigger = trigger,
                providerKey = provider?.key,
                modelId = model?.id,
                barcodeMs = barcodeMs,
                onlineMs = failedOnlineMs,
                ocrMs = ocrMs,
                totalMs = totalMs,
                outcome = "fallback",
                errorKind = onlineErrorKind(error),
            )
            result
        }
    }

    suspend fun recognizeText(
        text: String,
        source: RecognitionTextSource = RecognitionTextSource.General,
        trigger: RecognitionTrigger = source.defaultTrigger(),
    ): RoutedRecognitionResult = BrandFeatureRecognition.apply(
        appContext, recognizeTextInternal(text, source, trigger), text,
    )

    private suspend fun recognizeTextInternal(
        text: String,
        source: RecognitionTextSource = RecognitionTextSource.General,
        trigger: RecognitionTrigger = source.defaultTrigger(),
    ): RoutedRecognitionResult {
        val startedAt = SystemClock.elapsedRealtime()
        if (shouldBlockText(text, source)) {
            return RoutedRecognitionResult(
                orders = emptyList(),
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.OFFLINE,
                    inputType = RecognitionInputType.TEXT,
                    trigger = trigger,
                    durationMs = SystemClock.elapsedRealtime() - startedAt,
                ),
            )
        }

        if (!OnlineRecognitionPreferences.isOnline(appContext)) {
            return RoutedRecognitionResult(
                orders = offlineRecognizeText(text, source),
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.OFFLINE,
                    inputType = RecognitionInputType.TEXT,
                    trigger = trigger,
                    durationMs = SystemClock.elapsedRealtime() - startedAt,
                ),
            )
        }

        var provider: OnlineRecognitionProvider? = null
        var model: OnlineRecognitionModel? = null
        var onlineStartedAt: Long? = null
        var onlineMs: Long? = null
        return try {
            requirePrivacyConsent()
            val selectedProvider = OnlineRecognitionPreferences.provider(appContext)
            val selectedModel = OnlineRecognitionPreferences.model(appContext, selectedProvider)
            provider = selectedProvider
            model = selectedModel
            val onlineStarted = SystemClock.elapsedRealtime()
            onlineStartedAt = onlineStarted
            val orders = OnlineRecognitionClient(appContext).recognizeText(
                text = text,
                provider = selectedProvider,
                model = selectedModel,
                mimoBillingMode = OnlineRecognitionPreferences.mimoBillingMode(appContext),
            )
            onlineMs = SystemClock.elapsedRealtime() - onlineStarted
            val totalMs = SystemClock.elapsedRealtime() - startedAt
            val result = RoutedRecognitionResult(
                orders = applyCustomPickupLocations(orders = orders, sourceText = text),
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.ONLINE,
                    inputType = RecognitionInputType.TEXT,
                    trigger = trigger,
                    providerKey = selectedProvider.key,
                    modelId = selectedModel.id,
                    durationMs = totalMs,
                ),
            )
            logOnlineOutcome(
                inputType = RecognitionInputType.TEXT,
                trigger = trigger,
                providerKey = selectedProvider.key,
                modelId = selectedModel.id,
                barcodeMs = null,
                onlineMs = onlineMs,
                totalMs = totalMs,
                outcome = "success",
                errorKind = "none",
            )
            result
        } catch (error: CancellationException) {
            // 外部取消：只记录归因后向上抛，不 Toast、不启动离线识别；
            // 在线自身 callTimeout 是普通在线异常，仍走下面的回退分支。
            val now = SystemClock.elapsedRealtime()
            logOnlineOutcome(
                inputType = RecognitionInputType.TEXT,
                trigger = trigger,
                providerKey = provider?.key,
                modelId = model?.id,
                barcodeMs = null,
                onlineMs = onlineMs ?: onlineStartedAt?.let { now - it },
                totalMs = now - startedAt,
                outcome = "cancelled",
                errorKind = "cancelled",
            )
            throw error
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            val failedOnlineMs = onlineMs
                ?: onlineStartedAt?.let { SystemClock.elapsedRealtime() - it }
            val secrets = diagnosticSecrets(provider)
            val message = RecognitionDiagnosticRedactor.redact(error.message ?: "在线识别失败", secrets)
                ?: "在线识别失败"
            notifyOfflineFallback()
            val offlineOrders = offlineRecognizeText(text, source)
            val totalMs = SystemClock.elapsedRealtime() - startedAt
            val result = RoutedRecognitionResult(
                orders = offlineOrders,
                metadata = RecognitionExecutionMetadata(
                    mode = RecognitionMode.ONLINE,
                    inputType = RecognitionInputType.TEXT,
                    trigger = trigger,
                    providerKey = provider?.key,
                    modelId = model?.id,
                    usedOfflineFallback = true,
                    errorSummary = message,
                    errorDetail = RecognitionDiagnosticRedactor.redact(
                        (error as? OnlineRecognitionException)?.diagnosticDetail,
                        secrets,
                    ),
                    durationMs = totalMs,
                ),
            )
            logOnlineOutcome(
                inputType = RecognitionInputType.TEXT,
                trigger = trigger,
                providerKey = provider?.key,
                modelId = model?.id,
                barcodeMs = null,
                onlineMs = failedOnlineMs,
                totalMs = totalMs,
                outcome = "fallback",
                errorKind = onlineErrorKind(error),
            )
            result
        }
    }

    suspend fun recognizeTextOffline(
        text: String,
        source: RecognitionTextSource = RecognitionTextSource.General,
        trigger: RecognitionTrigger = source.defaultTrigger(),
    ): RoutedRecognitionResult = BrandFeatureRecognition.apply(
        appContext, recognizeTextOfflineInternal(text, source, trigger), text,
    )

    private suspend fun recognizeTextOfflineInternal(
        text: String,
        source: RecognitionTextSource = RecognitionTextSource.General,
        trigger: RecognitionTrigger = source.defaultTrigger(),
    ): RoutedRecognitionResult {
        val startedAt = SystemClock.elapsedRealtime()
        val orders = if (shouldBlockText(text, source)) {
            emptyList()
        } else {
            offlineRecognizeText(text, source)
        }
        return RoutedRecognitionResult(
            orders = orders,
            metadata = RecognitionExecutionMetadata(
                mode = RecognitionMode.OFFLINE,
                inputType = RecognitionInputType.TEXT,
                trigger = trigger,
                durationMs = SystemClock.elapsedRealtime() - startedAt,
            ),
        )
    }

    private fun shouldBlockText(text: String, source: RecognitionTextSource): Boolean {
        if (!source.supportsCustomBlocking) return false
        val blocked = RecognitionBlockedWordsPreferences.firstMatch(appContext, text) != null
        if (blocked) {
            Log.i(TAG, "Text recognition skipped by custom block word: source=$source")
        }
        return blocked
    }

    private fun requirePrivacyConsent() {
        if (!PrivacyConsent.isCurrentPolicyAccepted(settings)) {
            throw OnlineRecognitionException("尚未同意《澎湃记用户协议与隐私说明》")
        }
    }

    private suspend fun offlineRecognizeImage(
        bitmap: Bitmap,
        sourceApp: String?,
        sourcePackage: String?,
        trigger: RecognitionTrigger,
        skipBarcodeScan: Boolean = false,
        knownQrCode: String? = null,
    ): OfflineImageRecognition {
        val prepared = prepareOfflineBitmap(bitmap, trigger)
        val recognitionBitmap = prepared.bitmap
        if (!RecognitionRuleEngine.isInitialized) {
            RecognitionRuleEngine.initialize(appContext)
        }
        val helper = TextRecognitionHelper(appContext)
        return try {
            if (!helper.paddleOcr.isInitialized) helper.initOcr()
            val (singleResult, ocrResult) = helper.recognizeAll(
                recognitionBitmap,
                sourceApp,
                sourcePackage,
                existingOcr = null,
                skipBarcodeScan = skipBarcodeScan,
                knownQrCode = knownQrCode,
            )
            // 词汇引擎优先：引擎识别出多个码时（分享快递列表图等），直接生成多订单，
            // 不再被 SimpleRule 模板结果覆盖（模板只在引擎无结果时兜底）。
            val engineResult = ocrResult.engineResult
            // 页面级裁决：只把引擎选中的候选建成订单（默认单码），避免「数据一杂就多框」；
            // 全部候选仍写进诊断摘要（codeCount / codes）便于排查。
            val selectedEngineCodes = engineResult?.let { er -> er.selectedCodes.ifEmpty { er.codes } }.orEmpty()
            val ordersFromEngine = engineResult != null && selectedEngineCodes.isNotEmpty()
            val orders = if (ordersFromEngine) {
                selectedEngineCodes.map { code ->
                    RecognitionResult(
                        code = code.code,
                        qr = singleResult.qr,
                        type = engineResult.pageType,
                        brand = engineResult.brand?.name,
                        fullText = ocrResult.rawFullText,
                        pickupLocation = null,
                    )
                }
            } else {
                val hasExpressKeyword = singleResult.fullText.contains("取件") ||
                    singleResult.fullText.contains("取货") ||
                    singleResult.fullText.contains("快递") ||
                    singleResult.fullText.contains("驿站") ||
                    singleResult.fullText.contains("菜鸟")
                val usesSimpleRulePack = com.Badnng.moe.rules.SimpleRuleRuntime.current().schemaVersion ==
                    com.Badnng.moe.rules.SimpleRulePack.SCHEMA_VERSION
                val multiResult = if (usesSimpleRulePack || hasExpressKeyword || singleResult.type == "快递") {
                    helper.recognizeMultipleCodesFromResult(
                        rawFullText = ocrResult.rawFullText,
                        textBlocks = ocrResult.textBlocks,
                        mergedText = ocrResult.mergedText,
                        sourceApp = sourceApp,
                        sourcePkg = sourcePackage,
                        qrData = singleResult.qr,
                        simpleRuleMatches = ocrResult.simpleRuleMatches,
                    )
                } else {
                    MultiRecognitionResult(emptyList(), false)
                }
                when {
                    multiResult.orders.isNotEmpty() -> multiResult.orders
                    singleResult.code != null -> listOf(singleResult)
                    else -> listOf(singleResult)
                }
            }
            // 自定义屏蔽词：引擎已按区域跳过；这里兜住模板/多条码分支——
            // 码所在行命中屏蔽词时同样不建单，避免从被屏蔽的区域里捞出一个码。
            val blockedWords = if (ordersFromEngine) emptyList() else RecognitionBlockedWordsPreferences.load(appContext)
            val visibleOrders = if (blockedWords.isEmpty()) {
                orders
            } else {
                orders.filterNot { order ->
                    val code = order.code
                    code != null && code.isNotBlank() && ocrResult.textBlocks.any { block ->
                        block.text.contains(code) &&
                            RecognitionBlockedWordsPolicy.containsAny(block.text, blockedWords)
                    }
                }
            }
            val engineSummary = engineResult?.let {
                EngineRecognitionSummary(
                    pageType = it.pageType,
                    brand = it.brand?.name,
                    keywordHitCount = it.keywordHits.size,
                    cropCount = it.crops.size,
                    codeCount = it.codes.size,
                    codes = it.codes.map { c -> c.code },
                    totalMs = it.totalMs,
                    imageWidth = it.imageWidth,
                    imageHeight = it.imageHeight,
                    sourceWidth = bitmap.width,
                    sourceHeight = bitmap.height,
                    offsetX = prepared.offsetX,
                    offsetY = prepared.offsetY,
                    blockedRegionCount = it.blockedRegionCount,
                    crops = it.cropTraces.map { trace ->
                        OcrCropTrace(
                            index = trace.clusterIndex,
                            left = trace.rect.left,
                            top = trace.rect.top,
                            right = trace.rect.right,
                            bottom = trace.rect.bottom,
                            anchor = trace.anchor,
                            pass2Ms = trace.pass2Ms,
                            lines = trace.lines.map { line -> OcrTraceLine(line.text, line.confidence) },
                            code = trace.code,
                            codeConfidence = trace.codeConfidence,
                            score = trace.score,
                            selected = trace.selected,
                        )
                    },
                )
            }
            // 引擎摘要总是保存（诊断可见提取了哪些码）；OCR 明细仍受「识别详情」开关控制
            val diagnosticData = OcrDiagnosticSnapshotCodec.encodeWithEngine(
                ocr = if (OcrDiagnosticsPreferences.shouldCapture(appContext)) ocrResult.diagnosticResult else null,
                engine = engineSummary,
            )
            OfflineImageRecognition(
                orders = applyCustomPickupLocations(visibleOrders),
                ocrDiagnosticData = diagnosticData,
                rawFullText = ocrResult.rawFullText,
            )
        } finally {
            helper.close()
            if (prepared.bitmap !== bitmap && !prepared.bitmap.isRecycled) {
                prepared.bitmap.recycle()
            }
        }
    }

    /**
     * 离线识别前的轻量裁剪：只裁掉左右黑边，纵向不裁。
     * 裁剪会让 OCR 坐标相对原图产生水平偏移，偏移要随诊断一起保存，
     * 否则「识别流程排查」页把裁剪框画回原图时会错位。
     */
    private fun prepareOfflineBitmap(bitmap: Bitmap, trigger: RecognitionTrigger): PreparedOfflineBitmap {
        // 分享/导入的图片不一定是完整系统截图，顶部和底部都可能紧贴有效内容。
        // 旧逻辑固定裁掉顶部 150px，并且只保留 81% 高度，会直接丢失列表首尾项目。
        // 离线识别仍保留水平方向的轻量裁剪，用于排除截图两侧黑边，但不再裁掉纵向内容。
        val sideRatio = when (trigger) {
            RecognitionTrigger.IMPORTED_IMAGE -> 0.02f
            RecognitionTrigger.SHARED_IMAGE -> 0.02f
            RecognitionTrigger.SCREEN_CAPTURE -> 0.04f
            else -> 0f
        }
        val sideMargin = (bitmap.width * sideRatio).toInt()
        val targetWidth = bitmap.width - sideMargin * 2
        val cropped = if (sideMargin > 0 && targetWidth > 0 && targetWidth < bitmap.width) {
            Bitmap.createBitmap(bitmap, sideMargin, 0, targetWidth, bitmap.height)
        } else {
            bitmap
        }
        return PreparedOfflineBitmap(
            bitmap = cropped,
            offsetX = if (cropped === bitmap) 0 else sideMargin,
            offsetY = 0,
        )
    }

    private suspend fun offlineRecognizeText(text: String, source: RecognitionTextSource): List<RecognitionResult> {
        if (!RecognitionRuleEngine.isInitialized) {
            RecognitionRuleEngine.initialize(appContext)
        }
        val helper = TextRecognitionHelper(appContext)
        return try {
            val orders = helper.recognizeFromText(text, when (source) {
                RecognitionTextSource.Sms -> com.Badnng.moe.rules.SimpleRuleSource.SMS
                RecognitionTextSource.Notification -> com.Badnng.moe.rules.SimpleRuleSource.NOTIFICATION
                RecognitionTextSource.General -> com.Badnng.moe.rules.SimpleRuleSource.TEXT
            })
            applyCustomPickupLocations(orders, text)
        } finally {
            helper.close()
        }
    }

    private fun applyCustomPickupLocations(
        orders: List<RecognitionResult>,
        sourceText: String? = null,
    ): List<RecognitionResult> {
        // 在各识别引擎返回后统一应用，保留原始识别地址并将规范化地点写入 pickupLocation。
        val groups = PickupLocationGroupStore.load(settings)
        val legacyLocations = settings.getString(RecognitionPickupLocationPolicy.SETTINGS_KEY, "").orEmpty()
        return orders.map { order ->
            val rawCandidate = order.rawPickupLocation ?: order.pickupLocation
            val resolved = PickupLocationAliasResolver.resolve(
                rawText = sourceText ?: order.fullText,
                recognizedLocation = rawCandidate,
                groups = groups,
                legacyConfiguredLocations = legacyLocations,
            )
            order.copy(
                pickupLocation = resolved.canonicalLocation,
                rawPickupLocation = resolved.rawLocation ?: rawCandidate,
            )
        }
    }

    private suspend fun scanBarcode(bitmap: Bitmap): BarcodeMatch? {
        val scanner = runCatching { BarcodeScanning.getClient() }.getOrNull() ?: return null
        val values = try {
            val barcodes = withContext(Dispatchers.Main) {
                scanner.process(InputImage.fromBitmap(bitmap, 0)).await()
            }
            barcodes.mapNotNull { barcode ->
                barcode.rawValue?.trim()?.takeIf { value ->
                    value.isNotEmpty() &&
                        !value.startsWith("http://", ignoreCase = true) &&
                        !value.startsWith("https://", ignoreCase = true)
                }
            }.distinct()
        } catch (error: CancellationException) {
            // 条码扫描含挂起等待，外部取消必须透传，不得当作无码继续走在线/离线。
            throw error
        } catch (_: Exception) {
            emptyList()
        } finally {
            scanner.close()
        }
        if (values.isEmpty()) return null

        // 图片中可能同时存在多个二维码。规则命中的品牌二维码优先于普通二维码，
        // 避免 ML Kit 返回顺序导致瑞幸二维码没有参与在线结果校正。
        for (value in values) {
            val brand = findBarcodeBrand(value)
            if (brand != null) return BarcodeMatch(value, brand)
        }
        return BarcodeMatch(values.first(), null)
    }

    /**
     * 路由侧分段归因日志（P0-0）：只记结构化数值与类别。
     * encodeMs/requestMs/parseMs/reasoningControl 由 OnlineRecognitionClient 侧日志提供，
     * 路由侧不重复记录；未测得的阶段记 -1。禁止记录码值、图片、正文与密钥，
     * 因此不带 error.message 全文，失败原因只落到 errorKind 类别。
     */
    private fun logOnlineOutcome(
        inputType: RecognitionInputType,
        trigger: RecognitionTrigger,
        providerKey: String?,
        modelId: String?,
        barcodeMs: Long?,
        onlineMs: Long?,
        ocrMs: Long? = null,
        totalMs: Long,
        outcome: String,
        errorKind: String,
    ) {
        val safeModelId = modelId
            ?.trim()
            ?.map { char -> if (char.isWhitespace()) '_' else char }
            ?.joinToString("")
            ?.ifBlank { "unknown" }
            ?: "none"
        val barcodeField = barcodeMs?.let { "barcodeMs=$it " }.orEmpty()
        val ocrField = ocrMs?.let { "ocrMs=$it " }.orEmpty()
        Log.i(
            TAG,
            "online-recognition input=${inputType.key} trigger=${trigger.key} " +
                "provider=${providerKey ?: "none"} model=$safeModelId " +
                barcodeField +
                "onlineMs=${onlineMs ?: -1} " +
                ocrField +
                "totalMs=$totalMs outcome=$outcome errorKind=$errorKind",
        )
    }

    /**
     * 仅按异常类型/HTTP 状态做类别归因，不输出异常消息原文。
     * 客户端对 2xx 响应解析失败时以 httpStatus=2xx 重新抛出，故 2xx 归 parse_error；
     * 在线 callTimeout 表现为 SocketTimeoutException/TimeoutException 或消息含 timeout
     * 的 IOException，归 timeout（仍走既有离线回退）；其余在线异常归 unknown。
     */
    private fun onlineErrorKind(error: Exception): String {
        if (error is CancellationException) return "cancelled"
        if (error is OnlineRecognitionException) {
            error.errorKind?.let { return it }
            val status = error.httpStatus
            if (status != null) {
                return if (status in 200..299) "parse_error" else "http_error"
            }
        }
        if (error is SocketTimeoutException || error is TimeoutException) return "timeout"
        if (error is IOException) {
            val message = error.message?.lowercase() ?: return "unknown"
            if ("timeout" in message || "timed out" in message) return "timeout"
        }
        return "unknown"
    }

    private fun diagnosticSecrets(provider: OnlineRecognitionProvider?): List<String> =
        provider?.let { selectedProvider ->
            SecureApiKeyStore(appContext).get(selectedProvider)?.let { secret -> listOf(secret) }
        }.orEmpty()

    private suspend fun findBarcodeBrand(value: String): BarcodeBrandMatch? {
        if (LuckinQrRule.matches(value)) {
            return BarcodeBrandMatch(LuckinQrRule.BRAND_NAME, LuckinQrRule.CATEGORY)
        }
        if (!RecognitionRuleEngine.isInitialized) {
            RecognitionRuleEngine.initialize(appContext)
        }
        return RecognitionRuleEngine.getAllBrands().firstNotNullOfOrNull { brand ->
            val pattern = brand.qrPattern ?: return@firstNotNullOfOrNull null
            if (runCatching { Regex(pattern).matches(value) }.getOrDefault(false)) {
                BarcodeBrandMatch(brand.name, brand.category)
            } else {
                null
            }
        }
    }

    private fun mergeBarcodeResult(
        orders: List<RecognitionResult>,
        qrCode: String?,
        qrBrand: BarcodeBrandMatch?,
    ): List<RecognitionResult> {
        if (orders.isEmpty() || qrCode == null) return orders
        val targetIndex = if (qrBrand == null) {
            0
        } else {
            orders.indexOfFirst { result ->
                result.brand?.let { brand ->
                    brand == qrBrand.name ||
                        RecognitionRuleEngine.getBrandByName(brand)?.name == qrBrand.name
                } == true
            }.takeIf { it >= 0 } ?: 0
        }
        return orders.mapIndexed { index, result ->
            if (index == targetIndex) {
                result.copy(
                    qr = qrCode,
                    type = qrBrand?.category ?: result.type,
                    brand = qrBrand?.name ?: result.brand,
                )
            } else {
                result
            }
        }
    }

    private suspend fun notifyOfflineFallback() {
        val now = SystemClock.elapsedRealtime()
        val shouldNotify = synchronized(RecognitionRouter::class.java) {
            if (now - lastFallbackToastAt < FALLBACK_TOAST_INTERVAL_MS) {
                false
            } else {
                lastFallbackToastAt = now
                true
            }
        }
        if (shouldNotify) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    appContext,
                    "在线识别失败，已切换为离线识别",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private companion object {
        const val TAG = "RecognitionRouter"
        const val FALLBACK_TOAST_INTERVAL_MS = 30_000L
        var lastFallbackToastAt = 0L
    }

    private data class BarcodeBrandMatch(
        val name: String,
        val category: String,
    )

    private data class BarcodeMatch(
        val value: String,
        val brand: BarcodeBrandMatch?,
    )
}

private fun RecognitionTextSource.defaultTrigger(): RecognitionTrigger = when (this) {
    RecognitionTextSource.General -> RecognitionTrigger.PROCESS_TEXT
    RecognitionTextSource.Sms -> RecognitionTrigger.SMS
    RecognitionTextSource.Notification -> RecognitionTrigger.NOTIFICATION
}
