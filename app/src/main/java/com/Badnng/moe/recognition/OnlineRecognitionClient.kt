package com.Badnng.moe.recognition

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import com.Badnng.moe.ocr.RecognitionResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.sqrt
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OnlineRecognitionClient(context: Context) {
    private val appContext = context.applicationContext
    private val apiKeyStore = SecureApiKeyStore(appContext)
    private val isDebuggable =
        appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private enum class ApiKind {
        RESPONSES,
        CHAT,
        ANTHROPIC,
    }

    suspend fun recognizeImage(
        bitmap: Bitmap,
        provider: OnlineRecognitionProvider,
        model: OnlineRecognitionModel,
        mimoBillingMode: MimoBillingMode,
        barcodeBrandHint: String? = null,
    ): List<RecognitionResult> {
        val totalStartedAtMs = SystemClock.elapsedRealtime()
        // 缩放 + JPEG + Base64 是纯 CPU 的重活，必须在进入 request() 的 IO 段之前切走主线程。
        val imageDataUrl = try {
            withContext(Dispatchers.Default) { bitmap.toImageDataUrl() }
        } catch (error: CancellationException) {
            val elapsedMs = SystemClock.elapsedRealtime() - totalStartedAtMs
            logSegmentedOutcome(
                provider = provider,
                modelId = model.id,
                protocol = "UNKNOWN",
                reasoningControl = model.reasoningControl.name,
                customPrompt = OnlineRecognitionPreferences.customPrompt(appContext) != null,
                encodeMs = elapsedMs,
                base64Bytes = 0,
                requestMs = 0,
                parseMs = 0,
                totalMs = elapsedMs,
                outcome = "cancelled",
            )
            throw error
        }
        val encodeMs = SystemClock.elapsedRealtime() - totalStartedAtMs
        return request(
            provider = provider,
            model = model,
            mimoBillingMode = mimoBillingMode,
            imageDataUrl = imageDataUrl,
            sourceText = null,
            imageHint = barcodeBrandHint?.let(::buildBarcodeBrandHint),
            encodeMs = encodeMs,
            totalStartedAtMs = totalStartedAtMs,
        )
    }

    suspend fun recognizeText(
        text: String,
        provider: OnlineRecognitionProvider,
        model: OnlineRecognitionModel,
        mimoBillingMode: MimoBillingMode,
    ): List<RecognitionResult> = request(
        provider = provider,
        model = model,
        mimoBillingMode = mimoBillingMode,
        imageDataUrl = null,
        sourceText = text,
        imageHint = null,
        encodeMs = 0,
        totalStartedAtMs = SystemClock.elapsedRealtime(),
    )

    suspend fun fetchCustomModels(baseUrl: String): List<OnlineRecognitionModel> =
        fetchModels(OnlineRecognitionProvider.CUSTOM, customBaseUrl = baseUrl)

    suspend fun fetchModels(
        provider: OnlineRecognitionProvider,
        mimoBillingMode: MimoBillingMode = OnlineRecognitionPreferences.mimoBillingMode(appContext),
        customBaseUrl: String = OnlineRecognitionPreferences.customBaseUrl(appContext),
    ): List<OnlineRecognitionModel> = withContext(Dispatchers.IO) {
        val apiKey = apiKeyStore.get(provider)?.takeIf { it.isNotBlank() }
            ?: throw OnlineRecognitionException("请先填写 ${provider.displayName} API 密钥")
        val requestIdentity = OnlineRecognitionPreferences.modelCacheIdentity(
            appContext, provider, mimoBillingMode, customBaseUrl, apiKey,
        ) ?: throw OnlineRecognitionException("请先填写有效的 API 请求地址")
        val selectedProviderAtStart = OnlineRecognitionPreferences.provider(appContext)
        val configuredIdentityAtStart = currentModelCacheIdentity(provider)
        // 公共能力索引与供应商目录并行加载；模型是否可选仍由供应商返回的 ID 决定。
        val metadata = async { ModelsDevMetadataRepository(appContext).load() }
        val request = Request.Builder()
            .url(OnlineRecognitionModelDirectory.modelsUrl(provider, mimoBillingMode, customBaseUrl))
            .get()
            .apply {
                if (provider == OnlineRecognitionProvider.MIMO) {
                    header("api-key", apiKey)
                } else {
                    header("Authorization", "Bearer $apiKey")
                }
                if (provider.isOpenCode()) {
                    header("User-Agent", openCodeUserAgent())
                    header("x-opencode-session", openCodeSessionId())
                }
            }
            .build()
        val providerResponse = try {
            Result.success(MODEL_HTTP_CLIENT.newCall(request).awaitModelDirectory())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure<Pair<Int, String>>(error)
        }
        currentCoroutineContext().ensureActive()
        // 供应商目录暂时不可用时，公共索引仍需缓存以补充已保存模型的能力与协议。
        val index = metadata.await()
        currentCoroutineContext().ensureActive()
        val (status, body) = providerResponse.getOrElse {
            Log.w(
                TAG,
                "model directory request failed: provider=${provider.key} host=${request.url.host} " +
                    "error=${it.message}",
            )
            throw OnlineRecognitionException("获取 ${provider.displayName} 模型失败：网络请求失败，请检查网络连接")
        }
        Log.i(
            TAG,
            "model directory response: provider=${provider.key} host=${request.url.host} status=$status " +
                "bodyBytes=${body.length} metadataAvailable=${index != null}",
        )
        if (status !in 200..299) {
            val detail = when (status) {
                401, 403 -> "API 密钥无效或无权读取模型目录"
                404, 405, 501 -> "当前接口不提供模型目录"
                else -> "HTTP $status"
            }
            throw OnlineRecognitionException("获取 ${provider.displayName} 模型失败：$detail")
        }
        val models = try {
            OnlineRecognitionModelDirectory.parse(
                provider, body, index, mimoBillingMode, customBaseUrl,
            )
        } catch (error: Exception) {
            Log.w(
                TAG,
                "model directory parse failed: provider=${provider.key} status=$status " +
                    "bodyBytes=${body.length} metadataAvailable=${index != null} error=${error.message}",
            )
            throw error
        }
        currentCoroutineContext().ensureActive()
        Log.i(
            TAG,
            "model directory parsed: provider=${provider.key} count=${models.size} " +
                "ids=${models.joinToString(",") { it.id }.take(240)}",
        )
        if (requestIdentity != OnlineRecognitionPreferences.modelCacheIdentity(
                appContext, provider, mimoBillingMode, customBaseUrl,
            ) || configuredIdentityAtStart != currentModelCacheIdentity(provider) ||
            selectedProviderAtStart != OnlineRecognitionPreferences.provider(appContext)
        ) {
            throw CancellationException("模型目录配置已变更")
        }
        // 始终写到请求开始时的身份，不会把旧密钥/旧地址的响应写入新配置。
        OnlineRecognitionPreferences.saveCachedModelsForIdentity(appContext, requestIdentity, models)
        models
    }

    private fun currentModelCacheIdentity(provider: OnlineRecognitionProvider): String? =
        OnlineRecognitionPreferences.modelCacheIdentity(
            appContext, provider, OnlineRecognitionPreferences.mimoBillingMode(appContext),
            OnlineRecognitionPreferences.customBaseUrl(appContext),
        )

    private suspend fun Call.awaitModelDirectory(): Pair<Int, String> =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            if (!continuation.isActive) return
                            it.code to it.body?.string().orEmpty()
                        }
                        if (continuation.isActive) continuation.resume(result)
                    } catch (error: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
                }
            })
        }

    /**
     * 识别请求可取消 await：与模型目录共用 enqueue 机制但职责独立，
     * 避免目录策略变更波及识别链路（反之亦然）。
     * 必须在 OkHttp 回调内、[Response.use] 关闭响应前完整读完响应体再恢复协程，
     * 使等待响应头与慢响应体两个阶段都受协程取消控制：
     * 取消时 [cancel] 中止 Call，回调内因 isActive 守卫不会再恢复已取消的协程，
     * 且 use 保证成功/HTTP 错误/读取异常/取消四条路径都关闭 Response。
     */
    private suspend fun Call.awaitRecognitionResponse(): Pair<Int, String> =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            if (!continuation.isActive) return@suspendCancellableCoroutine
            enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        // 取消回调与响应回调可能并发；即使协程已取消，use 仍负责关闭响应。
                        if (!continuation.isActive) return@use
                        try {
                            // 必须在 response.use 内读完整个 body，再恢复协程。
                            val result = resp.code to resp.body?.string().orEmpty()
                            if (continuation.isActive) continuation.resume(result)
                        } catch (error: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                    }
                }
            })
        }

    /**
     * P0-0 分段基线日志：一条结构化日志承载全部归因字段。
     * 只记录数值与错误类别——不记录图片/Base64 内容、码值、Prompt 正文或密钥，
     * 也不改变任何请求参数与结果契约。
     */
    private fun logSegmentedOutcome(
        provider: OnlineRecognitionProvider,
        modelId: String,
        protocol: String,
        reasoningControl: String,
        customPrompt: Boolean,
        encodeMs: Long,
        base64Bytes: Int,
        requestMs: Long,
        parseMs: Long,
        totalMs: Long,
        outcome: String,
    ) {
        val safeModelId = modelId.trim().map { char ->
            if (char.isWhitespace()) '_' else char
        }.joinToString("").ifBlank { "unknown" }
        Log.i(
            TAG,
            "online-recognition provider=${provider.key} model=$safeModelId protocol=$protocol " +
                "reasoningControl=$reasoningControl customPrompt=$customPrompt encodeMs=$encodeMs " +
                "base64Bytes=$base64Bytes requestMs=$requestMs parseMs=$parseMs totalMs=$totalMs " +
                "outcome=$outcome",
        )
    }

    private fun isRecognitionTimeout(error: Throwable): Boolean =
        error is SocketTimeoutException ||
            error is InterruptedIOException ||
            error.message?.contains("timeout", ignoreCase = true) == true

    private suspend fun request(
        provider: OnlineRecognitionProvider,
        model: OnlineRecognitionModel,
        mimoBillingMode: MimoBillingMode,
        imageDataUrl: String?,
        sourceText: String?,
        imageHint: String?,
        encodeMs: Long = 0,
        totalStartedAtMs: Long = SystemClock.elapsedRealtime(),
    ): List<RecognitionResult> = withContext(Dispatchers.IO) {
        val startedAt = SystemClock.elapsedRealtime()
        val inputType = if (imageDataUrl != null) "image" else "text"
        Log.i(
            TAG,
            "request start: provider=${provider.displayName}, model=${model.id}, " +
                "input=$inputType, textLength=${sourceText?.length ?: 0}",
        )
        // P0-0 分段日志的上下文：只取数值/枚举，不取图片、码值、Prompt 正文或密钥。
        // Base64 字节数即 data URL 逗号后字符数（ASCII 一字符一字节）；文本路径记 0。
        val base64Bytes = imageDataUrl?.substringAfter(',', "")?.length ?: 0
        // 同一次设置快照同时决定 Prompt 正文、customPrompt 日志和输出上限，
        // 避免用户恰好在请求构造期间修改 Prompt 时出现“全文 Prompt + 600 上限”。
        val customPrompt = OnlineRecognitionPreferences.customPrompt(appContext)
        val customPromptUsed = customPrompt != null
        val promptText = customPrompt ?: OnlineRecognitionPreferences.defaultPrompt(appContext)
        var protocol = "UNKNOWN"
        var reasoningControl = model.reasoningControl.name
        var callStartedAtMs = 0L
        var requestMs = 0L
        var parseMs = 0L
        var outcome = "failed"

        try {
            val requestModel = OnlineRecognitionPreferences.enrichModel(
                appContext, provider, model, allowMetadataDiskRead = true, mimoBillingMode = mimoBillingMode,
            )
            reasoningControl = requestModel.reasoningControl.name
            OnlineRecognitionModelDirectory.validateForRequest(requestModel, imageDataUrl != null)
            val apiKey = apiKeyStore.get(provider)
                ?.takeIf { it.isNotBlank() }
                ?: throw OnlineRecognitionException("尚未配置 ${provider.displayName} API 密钥")
            val kind = apiKind(provider, requestModel)
            protocol = kind.name
            val requestUrl = endpoint(provider, mimoBillingMode, kind)
            // 输出上限只由请求开始时快照的 customPromptUsed 决定（内置短输出 600 /
            // 旧自定义 Prompt 兼容上限 1200）。三个 body 构造函数统一使用同一 promptText，
            // 不再分别读取设置，也不为此二次请求。
            // OpenCode Go 的模型普遍带思考，reasoning 计入输出上限；600 会被思考耗尽，
            // 返回 response.incomplete(max_output_tokens)。这里单独给足空间。
            val outputTokenLimit = when {
                provider == OnlineRecognitionProvider.OPENCODE_GO -> OPENCODE_MAX_OUTPUT_TOKENS
                customPromptUsed -> CUSTOM_PROMPT_MAX_OUTPUT_TOKENS
                else -> BUILT_IN_PROMPT_MAX_OUTPUT_TOKENS
            }
            val body = when (kind) {
                ApiKind.RESPONSES -> {
                    createResponsesBody(
                        requestModel, imageDataUrl, sourceText, imageHint, provider, promptText, outputTokenLimit,
                    )
                }
                ApiKind.ANTHROPIC -> {
                    createAnthropicMessagesBody(
                        requestModel, imageDataUrl, sourceText, imageHint, promptText, outputTokenLimit,
                    )
                }
                ApiKind.CHAT -> {
                    createChatCompletionsBody(
                        requestModel, imageDataUrl, sourceText, imageHint, promptText, outputTokenLimit,
                    )
                }
            }
            logFullPayload("request url", requestUrl)
            logFullPayload("request body", body.toString())
            val request = Request.Builder()
                .url(requestUrl)
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Content-Type", "application/json")
                .apply {
                    // OpenCode 要求客户端用自身专属 UA 标识，并在每段对话携带稳定的
                    // 会话 ID，否则会被当作通用 SDK 流量，路由与提示词缓存都无法优化。
                    // 三种端点（chat/completions、responses、messages）共用同一网关，统一下发。
                    if (provider.isOpenCode()) {
                        header("User-Agent", openCodeUserAgent())
                        header("x-opencode-session", openCodeSessionId())
                    }
                }
                .apply {
                    if (kind == ApiKind.ANTHROPIC) {
                        header("x-api-key", apiKey)
                        header("Authorization", "Bearer $apiKey")
                        header("anthropic-version", ANTHROPIC_VERSION)
                    } else if (provider == OnlineRecognitionProvider.MIMO) {
                        header("api-key", apiKey)
                    } else {
                        header("Authorization", "Bearer $apiKey")
                    }
                }
                .build()

            // 可取消识别请求：awaitRecognitionResponse 在响应关闭前读完整响应体，
            // Response 由其 use 关闭；HTTP 错误也在读完响应体后按状态码在外层归因。
            // OpenCode Go 的 DeepSeek V4.1 Flash 走 Responses WebSocket；失败时回退同一
            // Responses HTTP 端点，避免单点协议故障直接降级到离线识别。
            var directContent: String? = null
            callStartedAtMs = SystemClock.elapsedRealtime()
            val (statusCode, responseText) = if (requestModel.responsesWebSocket && provider.isOpenCode()) {
                try {
                    val received = withTimeoutOrNull(RECOGNITION_CALL_TIMEOUT_MS) {
                        recognizeResponsesWebSocket(apiKey, body, requestModel)
                    } ?: run {
                        currentCoroutineContext().ensureActive()
                        throw OnlineRecognitionException("Responses WebSocket 超时")
                    }
                    requestMs = SystemClock.elapsedRealtime() - callStartedAtMs
                    directContent = received
                    Log.i(
                        TAG,
                        "responses websocket completed: model=${requestModel.id}, " +
                            "elapsedMs=$requestMs, contentLength=${received.length}",
                    )
                    HTTP_OK to received
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    requestMs = SystemClock.elapsedRealtime() - callStartedAtMs
                    Log.w(
                        TAG,
                        "responses websocket failed, falling back to HTTP: model=${requestModel.id}, " +
                            "elapsedMs=$requestMs, error=${error.message}",
                    )
                    directContent = null
                    RECOGNITION_HTTP_CLIENT.newCall(request).awaitRecognitionResponse()
                }
            } else {
                RECOGNITION_HTTP_CLIENT.newCall(request).awaitRecognitionResponse().also {
                    requestMs = SystemClock.elapsedRealtime() - callStartedAtMs
                }
            }
            logFullPayload("response body", responseText)
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt
            Log.i(
                TAG,
                "response: provider=${provider.displayName}, model=${model.id}, " +
                    "http=$statusCode, elapsedMs=$elapsedMs, bodyLength=${responseText.length}",
            )
            if (statusCode !in 200..299) {
                outcome = "http_error"
                Log.w(TAG, "error response: ${responseText.logSnippet()}")
                throw OnlineRecognitionException(
                    message = httpErrorMessage(statusCode, provider),
                    diagnosticDetail = responseText,
                    httpStatus = statusCode,
                )
            }
            val parseStartedAtMs = SystemClock.elapsedRealtime()
            try {
                val content = directContent ?: when (kind) {
                    ApiKind.RESPONSES -> extractResponsesContent(responseText)
                    ApiKind.ANTHROPIC -> extractAnthropicContent(responseText)
                    ApiKind.CHAT -> extractChatContent(responseText)
                }
                val results = parseRecognitionContent(content, sourceText)
                // 只统计内容提取与 JSON 解析，避免既有结果日志的 I/O 进入 parseMs。
                parseMs = SystemClock.elapsedRealtime() - parseStartedAtMs
                Log.d(TAG, "model content: ${content.logSnippet()}")
                logRecognitionResults(results)
                outcome = "success"
                logSegmentedOutcome(
                    provider = provider,
                    modelId = requestModel.id,
                    protocol = protocol,
                    reasoningControl = reasoningControl,
                    customPrompt = customPromptUsed,
                    encodeMs = encodeMs,
                    base64Bytes = base64Bytes,
                    requestMs = requestMs,
                    parseMs = parseMs,
                    totalMs = SystemClock.elapsedRealtime() - totalStartedAtMs,
                    outcome = outcome,
                )
                results
            } catch (error: CancellationException) {
                parseMs = SystemClock.elapsedRealtime() - parseStartedAtMs
                outcome = "cancelled"
                throw error
            } catch (error: OnlineRecognitionException) {
                parseMs = SystemClock.elapsedRealtime() - parseStartedAtMs
                outcome = error.errorKind ?: "parse_error"
                if (error.diagnosticDetail != null) throw error
                throw OnlineRecognitionException(
                    message = error.message ?: "在线识别响应处理失败",
                    diagnosticDetail = responseText,
                    httpStatus = statusCode,
                    errorKind = error.errorKind,
                )
            } catch (error: Exception) {
                parseMs = SystemClock.elapsedRealtime() - parseStartedAtMs
                outcome = "parse_error"
                throw error
            }
        } catch (error: CancellationException) {
            // 外部取消不属于在线失败：打 cancelled 分段日志后原样向外抛出，不转离线回退。
            if (callStartedAtMs > 0L && requestMs == 0L) {
                requestMs = SystemClock.elapsedRealtime() - callStartedAtMs
            }
            logSegmentedOutcome(
                provider = provider,
                modelId = model.id,
                protocol = protocol,
                reasoningControl = reasoningControl,
                customPrompt = customPromptUsed,
                encodeMs = encodeMs,
                base64Bytes = base64Bytes,
                requestMs = requestMs,
                parseMs = parseMs,
                totalMs = SystemClock.elapsedRealtime() - totalStartedAtMs,
                outcome = "cancelled",
            )
            throw error
        } catch (error: Exception) {
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt
            Log.e(
                TAG,
                "request failed: provider=${provider.displayName}, model=${model.id}, " +
                    "input=$inputType, elapsedMs=$elapsedMs, error=${error.message}",
                error,
            )
            if (callStartedAtMs > 0L && requestMs == 0L) {
                requestMs = SystemClock.elapsedRealtime() - callStartedAtMs
            }
            if (outcome == "failed") {
                outcome = when {
                    error is OnlineRecognitionException && error.errorKind != null -> error.errorKind
                    isRecognitionTimeout(error) -> "timeout"
                    error is OnlineRecognitionException && error.httpStatus != null -> "http_error"
                    else -> "failed"
                }
            }
            logSegmentedOutcome(
                provider = provider,
                modelId = model.id,
                protocol = protocol,
                reasoningControl = reasoningControl,
                customPrompt = customPromptUsed,
                encodeMs = encodeMs,
                base64Bytes = base64Bytes,
                requestMs = requestMs,
                parseMs = parseMs,
                totalMs = SystemClock.elapsedRealtime() - totalStartedAtMs,
                outcome = outcome,
            )
            throw error
        }
    }

    private fun logRecognitionResults(results: List<RecognitionResult>) {
        Log.i(TAG, "parsed results: count=${results.size}, codes=${results.map { it.code }}")
        results.forEachIndexed { index, result ->
            Log.d(
                TAG,
                "result[$index]: code=${result.code}, type=${result.type}, brand=${result.brand}, " +
                    "pickupLocation=${result.pickupLocation}, fullText=${result.fullText.logSnippet()}",
            )
        }
    }

    private fun String.logSnippet(): String =
        if (length <= MAX_LOG_TEXT_LENGTH) this else take(MAX_LOG_TEXT_LENGTH) + "...[truncated]"

    private fun logFullPayload(label: String, value: String) {
        if (!isDebuggable) return
        val chunks = value.chunked(MAX_LOG_CHUNK_LENGTH).ifEmpty { listOf("") }
        chunks.forEachIndexed { index, chunk ->
            Log.d(TAG, "$label [${index + 1}/${chunks.size}]: $chunk")
        }
    }

    private fun createChatCompletionsBody(
        model: OnlineRecognitionModel,
        imageDataUrl: String?,
        sourceText: String?,
        imageHint: String?,
        promptText: String,
        outputTokenLimit: Int,
    ): JSONObject {
        val userContent = if (imageDataUrl != null) {
            JSONArray()
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", imageDataUrl))
                )
                .put(JSONObject().put("type", "text").put("text", imageRequestPrompt(imageHint)))
        } else {
            TEXT_REQUEST_PROMPT + sourceText.orEmpty()
        }
        return JSONObject()
            .put("model", model.id)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", promptText))
                    .put(JSONObject().put("role", "user").put("content", userContent))
            )
            .put("stream", false)
            .apply {
                when {
                    model.id.startsWith("mimo-") -> put("max_completion_tokens", outputTokenLimit)
                    else -> put("max_tokens", outputTokenLimit)
                }
                when (model.reasoningControl) {
                    ReasoningControl.THINKING_DISABLED -> {
                        put("thinking", JSONObject().put("type", "disabled"))
                    }
                    ReasoningControl.OPENCODE_COMBINED -> {
                        // OpenCode Go 网关：同时携带多种关闭思考参数，兼容 OpenAI 风格
                        // 与 DeepSeek/Qwen/GLM 风格；目录声明的最低档优先，避免枚举被拒。
                        model.reasoningEffort?.let { put("reasoning_effort", it) }
                        put("enable_thinking", false)
                        put("thinking", JSONObject().put("type", "disabled"))
                    }
                    else -> Unit
                }
            }
    }

    private fun createAnthropicMessagesBody(
        model: OnlineRecognitionModel,
        imageDataUrl: String?,
        sourceText: String?,
        imageHint: String?,
        promptText: String,
        outputTokenLimit: Int,
    ): JSONObject {
        val userContent = JSONArray()
        if (imageDataUrl != null) {
            val (mediaType, base64Data) = parseImageDataUrl(imageDataUrl)
            userContent.put(
                JSONObject()
                    .put("type", "image")
                    .put(
                        "source",
                        JSONObject()
                            .put("type", "base64")
                            .put("media_type", mediaType)
                            .put("data", base64Data),
                    )
            )
            userContent.put(
                JSONObject()
                    .put("type", "text")
                    .put("text", imageRequestPrompt(imageHint))
            )
        } else {
            userContent.put(
                JSONObject()
                    .put("type", "text")
                    .put("text", TEXT_REQUEST_PROMPT + sourceText.orEmpty())
            )
        }
        return JSONObject()
            .put("model", model.id)
            .put("max_tokens", outputTokenLimit)
            .put("system", promptText)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", userContent)
                )
            )
            .put("stream", false)
            .apply {
                if (model.reasoningControl == ReasoningControl.ANTHROPIC_DISABLED) {
                    put("thinking", JSONObject().put("type", "disabled"))
                }
            }
    }

    private fun createResponsesBody(
        model: OnlineRecognitionModel,
        imageDataUrl: String?,
        sourceText: String?,
        imageHint: String?,
        provider: OnlineRecognitionProvider,
        promptText: String,
        outputTokenLimit: Int,
    ): JSONObject {
        val content = JSONArray()
        if (imageDataUrl != null) {
            content.put(
                JSONObject()
                    .put("type", "input_image")
                    .put("image_url", imageDataUrl)
                    .apply {
                        if (provider == OnlineRecognitionProvider.OPENAI) put("detail", "high")
                    }
            )
            content.put(
                JSONObject()
                    .put("type", "input_text")
                    .put("text", imageRequestPrompt(imageHint))
            )
        } else {
            content.put(
                JSONObject()
                    .put("type", "input_text")
                    .put("text", TEXT_REQUEST_PROMPT + sourceText.orEmpty())
            )
        }

        return JSONObject()
            .put("model", model.id)
            .put("instructions", promptText)
            .put(
                "input",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", content)
                )
            )
            .put("stream", false)
            .apply {
                if (provider != OnlineRecognitionProvider.CUSTOM) {
                    put("max_output_tokens", outputTokenLimit)
                    put("store", false)
                }
                when (model.reasoningControl) {
                    ReasoningControl.OPENAI_EFFORT_NONE,
                    ReasoningControl.MINIMAX_EFFORT_NONE -> {
                        // OpenCode Go 目录给出最低可用档（多为 low）；未声明时退回 none。
                        val effort = if (provider == OnlineRecognitionProvider.OPENCODE_GO) {
                            model.reasoningEffort ?: "none"
                        } else {
                            "none"
                        }
                        put("reasoning", JSONObject().put("effort", effort))
                    }
                    else -> Unit
                }
            }
    }

    private fun apiKind(
        provider: OnlineRecognitionProvider,
        model: OnlineRecognitionModel,
    ): ApiKind = when (provider) {
        OnlineRecognitionProvider.OPENAI,
        OnlineRecognitionProvider.MINIMAX,
        -> ApiKind.RESPONSES
        OnlineRecognitionProvider.CUSTOM -> {
            if (OnlineRecognitionPreferences.customRequestMode(appContext) ==
                CustomRequestMode.RESPONSES
            ) {
                ApiKind.RESPONSES
            } else {
                ApiKind.CHAT
            }
        }
        OnlineRecognitionProvider.OPENCODE_GO ->
            ApiKind.valueOf(OnlineRecognitionModelDirectory.openCodeApiKind(model).name)
        else -> ApiKind.CHAT
    }

    private fun endpoint(
        provider: OnlineRecognitionProvider,
        mimoBillingMode: MimoBillingMode,
        apiKind: ApiKind,
    ): String = when (provider) {
        OnlineRecognitionProvider.MIMO -> when (mimoBillingMode) {
            MimoBillingMode.PAY_AS_YOU_GO -> "https://api.xiaomimimo.com/v1/chat/completions"
            MimoBillingMode.TOKEN_PLAN -> "https://token-plan-cn.xiaomimimo.com/v1/chat/completions"
        }
        OnlineRecognitionProvider.ZHIPU -> "https://open.bigmodel.cn/api/paas/v4/chat/completions"
        OnlineRecognitionProvider.OPENAI -> "https://api.openai.com/v1/responses"
        OnlineRecognitionProvider.MOONSHOT -> "https://api.moonshot.cn/v1/chat/completions"
        OnlineRecognitionProvider.MINIMAX -> if (apiKind == ApiKind.RESPONSES) {
            "https://api.minimax.cn/v1/responses"
        } else {
            "https://api.minimax.cn/v1/chat/completions"
        }
        OnlineRecognitionProvider.OPENCODE_GO -> when (apiKind) {
            ApiKind.RESPONSES -> "https://opencode.ai/inference/go/openai/v1/responses"
            ApiKind.ANTHROPIC -> "https://opencode.ai/inference/go/anthropic/v1/messages"
            ApiKind.CHAT -> "https://opencode.ai/inference/go/openai/v1/chat/completions"
        }
        OnlineRecognitionProvider.DEEPSEEK -> "https://api.deepseek.com/chat/completions"
        OnlineRecognitionProvider.CUSTOM -> {
            val baseUrl = normalizeCustomBaseUrl(
                OnlineRecognitionPreferences.customBaseUrl(appContext)
            )
            val mode = OnlineRecognitionPreferences.customRequestMode(appContext)
            "$baseUrl/${mode.endpoint}"
        }
    }

    /**
     * OpenCode Go 要求客户端用自身专属 UA 标识，
     * 并在每段对话中携带稳定的会话 ID，用于路由优化与提示词缓存。
     */
    private fun OnlineRecognitionProvider.isOpenCode(): Boolean =
        this == OnlineRecognitionProvider.OPENCODE_GO

    private fun openCodeUserAgent(): String = OPENCODE_USER_AGENT

    /**
     * 会话 ID 首次生成后持久化，保证同一安装的所有请求都携带同一个稳定值。
     * 读取命中内存缓存后无磁盘 IO；仅首次在 IO 线程写一次。
     */
    private fun openCodeSessionId(): String {
        val preferences = appContext.getSharedPreferences(
            OPENCODE_SESSION_PREFS,
            Context.MODE_PRIVATE,
        )
        preferences.getString(OPENCODE_SESSION_KEY, null)
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        val generated = UUID.randomUUID().toString()
        preferences.edit().putString(OPENCODE_SESSION_KEY, generated).apply()
        Log.i(TAG, "generated OpenCode session id: $generated")
        return generated
    }

    private fun normalizeCustomBaseUrl(value: String): String =
        OnlineRecognitionModelDirectory.normalizeCustomBaseUrl(value)

    private fun extractChatContent(responseText: String): String {
        val root = runCatching { JSONObject(responseText) }
            .getOrElse { throw OnlineRecognitionException("供应商返回了无法解析的数据") }
        // 截断优先于残缺内容提取：finish_reason=length（及同类 max_tokens）表示
        // 已触顶被截断，残缺文本不可当结果解析，按解析失败包装交 Router 回退，
        // 不重试、不二次请求。
        val finishReason = root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optString("finish_reason")
        if (finishReason == "length" || finishReason == "max_tokens") {
            throw OnlineRecognitionException("供应商输出已截断（达到输出上限）", errorKind = "truncated")
        }
        return root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.takeIf { it.isNotBlank() }
            ?: throw OnlineRecognitionException("供应商没有返回识别内容")
    }

    private fun extractAnthropicContent(responseText: String): String {
        val root = runCatching { JSONObject(responseText) }
            .getOrElse { throw OnlineRecognitionException("供应商返回了无法解析的数据") }
        // stop_reason=max_tokens 同 Chat 的 finish_reason=length：已截断，
        // 部分文本不可当结果解析，按解析失败包装交 Router 回退，不重试/二次请求。
        if (root.optString("stop_reason") == "max_tokens") {
            throw OnlineRecognitionException("供应商输出已截断（达到输出上限）", errorKind = "truncated")
        }
        val content = root.optJSONArray("content")
            ?: throw OnlineRecognitionException("供应商没有返回识别内容")
        val text = buildString {
            for (index in 0 until content.length()) {
                val block = content.optJSONObject(index) ?: continue
                if (block.optString("type") == "text") {
                    append(block.optString("text"))
                }
            }
        }
        return text.takeIf { it.isNotBlank() }
            ?: throw OnlineRecognitionException("供应商没有返回识别内容")
    }

    private fun extractResponsesContent(responseText: String): String {
        if (responseText.lineSequence().any { it.trimStart().startsWith("data:") }) {
            return extractResponsesSseContent(responseText)
        }
        val root = runCatching { JSONObject(responseText) }
            .getOrElse { throw OnlineRecognitionException("供应商返回了无法解析的数据") }
        return extractResponsesJsonContent(root)
            ?: throw OnlineRecognitionException("供应商没有返回识别内容")
    }

    private fun extractResponsesSseContent(responseText: String): String {
        val deltas = StringBuilder()
        var completedText: String? = null
        var completedResponse: JSONObject? = null

        responseText.lineSequence().forEach { rawLine ->
            val line = rawLine.trimStart()
            if (!line.startsWith("data:")) return@forEach
            val data = line.removePrefix("data:").trim()
            if (data.isEmpty() || data == "[DONE]") return@forEach
            val event = runCatching { JSONObject(data) }.getOrNull() ?: return@forEach
            when (event.optString("type")) {
                "response.output_text.delta" -> deltas.append(event.optString("delta"))
                "response.output_text.done" -> event.optString("text")
                    .takeIf { it.isNotBlank() }
                    ?.let { completedText = it }
                "response.completed" -> completedResponse = event.optJSONObject("response")
                // 流式不在本轮扩围：仅对可明确识别的 response.incomplete 事件抛截断，
                // 不改动既有 delta/completed 缓冲解析。
                "response.incomplete" -> throw OnlineRecognitionException(
                    "供应商输出已截断（达到输出上限）",
                    errorKind = "truncated",
                )
            }
        }

        completedText?.takeIf { it.isNotBlank() }?.let { return it }
        completedResponse?.let(::extractResponsesJsonContent)?.let { return it }
        return deltas.toString().takeIf { it.isNotBlank() }
            ?: throw OnlineRecognitionException("供应商的流式响应中没有识别内容")
    }

    /**
     * OpenCode Go 的 Responses WebSocket：同一进程内复用一条连接，单轮识别发送
     * response.create 并收集 output_text 增量。不发送 previous_response_id——
     * 每次识别都是独立请求，没有可复用的会话上下文。
     */
    private suspend fun recognizeResponsesWebSocket(
        apiKey: String,
        body: JSONObject,
        model: OnlineRecognitionModel,
    ): String {
        val payload = JSONObject().put("type", "response.create").apply {
            for (key in body.keys()) {
                // 与 OpenCode 的 WebSocket 通道一致：由传输层决定流式行为。
                if (key == "stream" || key == "stream_options" || key == "background") continue
                put(key, body.get(key))
            }
        }
        return responsesWebSocketSession.request(
            apiKey = apiKey,
            sessionId = openCodeSessionId(),
            modelId = model.id,
            payload = payload.toString(),
        )
    }

    private fun parseRecognitionContent(content: String, originalText: String?): List<RecognitionResult> {
        val jsonText = content
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
            .let { cleaned ->
                val objectStart = cleaned.indexOf('{')
                val objectEnd = cleaned.lastIndexOf('}')
                if (objectStart >= 0 && objectEnd > objectStart) {
                    cleaned.substring(objectStart, objectEnd + 1)
                } else {
                    cleaned
                }
            }
        val root = runCatching { JSONObject(jsonText) }
            .getOrElse { throw OnlineRecognitionException("在线识别结果格式不正确") }
        val orders = root.optJSONArray("orders")
            ?: throw OnlineRecognitionException("在线识别结果缺少订单列表")
        val sourceText = root.optNullableString("source_text") ?: originalText.orEmpty()
        val seenCodes = mutableSetOf<String>()

        return buildList {
            for (index in 0 until orders.length()) {
                val item = orders.optJSONObject(index) ?: continue
                val code = item.optNullableString("code") ?: continue
                if (!isPlausibleCode(code) || !seenCodes.add(code)) continue
                // P0-4 空全文最小保护：模型省略/返回空白 fullText 时不把空白当全文。
                // 文本路径经 sourceText 回退原始输入；图片路径无原始文本时保持现有
                // 非空 String 空串契约（展示文本是否覆盖由消费层 isNotBlank 判空决定）。
                add(
                    RecognitionResult(
                        code = code,
                        qr = null,
                        type = normalizeType(item.optNullableString("type").orEmpty()),
                        brand = item.optNullableString("brand"),
                        fullText = item.optNullableString("fullText", "full_text")
                            ?.takeIf { it.isNotBlank() }
                            ?: sourceText.takeIf { it.isNotBlank() }
                            ?: "",
                        pickupLocation = item.optNullableString(
                            "pickupLocation",
                            "pickup_location",
                        ),
                    )
                )
            }
        }
    }

    private fun JSONObject.optNullableString(vararg names: String): String? {
        for (name in names) {
            if (!has(name) || isNull(name)) continue
            val value = optString(name).trim()
            if (value.isNotBlank() && !value.equals("null", ignoreCase = true)) return value
        }
        return null
    }

    private fun normalizeType(type: String): String = when {
        type.contains("快递") || type.contains("包裹") -> "快递"
        type.contains("饮") || type.contains("奶茶") || type.contains("咖啡") -> "饮品"
        else -> "餐食"
    }

    private fun isPlausibleCode(code: String): Boolean {
        if (code.length !in 2..32 || code.contains("http", ignoreCase = true)) return false
        return code.any { it.isLetterOrDigit() } && code.none { it == '\n' || it == '\r' }
    }

    private fun imageRequestPrompt(imageHint: String?): String = buildString {
        append(IMAGE_REQUEST_PROMPT)
        imageHint?.takeIf { it.isNotBlank() }?.let {
            append('\n')
            append(it)
        }
    }

    private fun parseImageDataUrl(dataUrl: String): Pair<String, String> {
        if (dataUrl.startsWith("data:")) {
            val comma = dataUrl.indexOf(',')
            if (comma > 4) {
                val mediaType = dataUrl.substring(5, comma).substringBefore(';')
                    .ifBlank { "image/jpeg" }
                return mediaType to dataUrl.substring(comma + 1)
            }
        }
        return "image/jpeg" to dataUrl
    }

    private fun buildBarcodeBrandHint(brand: String): String {
        val safeBrand = brand
            .filterNot { it == '\n' || it == '\r' || it == '\u0000' }
            .take(MAX_BARCODE_BRAND_HINT_LENGTH)
        return "设备端二维码规则已确认该图片包含「$safeBrand」二维码。" +
            "请仍以图片中明确可见的信息提取取餐码，并将品牌填写为「$safeBrand」；" +
            "不要把二维码原始数据直接当作取餐码。"
    }

    private fun Bitmap.toImageDataUrl(): String {
        // 长边仍以 2048 封顶，另加面积上限约 2.1 MP（Double 计算避免大图宽高乘积溢出）。
        // 面积封顶仅在长边缩放后像素超过上限时生效，等价于宽高比 <2 的图片实际降像素；
        // 手机截图/长截图（宽高比 >=2）结果与原最长边 2048 策略一致。扫码用原图不受影响，
        // JPEG 质量与 OpenAI detail:high 保持不变。
        val longEdgeScale = (MAX_LONG_EDGE.toDouble() / maxOf(width, height).toDouble()).coerceAtMost(1.0)
        val scaledWidthAfterLongEdge = width.toDouble() * longEdgeScale
        val scaledHeightAfterLongEdge = height.toDouble() * longEdgeScale
        val areaAfterLongEdge = scaledWidthAfterLongEdge * scaledHeightAfterLongEdge
        val areaScale = if (areaAfterLongEdge > MAX_IMAGE_PIXELS.toDouble()) {
            sqrt(MAX_IMAGE_PIXELS.toDouble() / areaAfterLongEdge)
        } else {
            1.0
        }
        // areaScale 是相对于“长边缩放后”面积的二次因子，必须与 longEdgeScale 相乘；
        // 取 min 会让 4:3/方形图停留在长边缩放后的面积，无法落实 2.1 MP 上限。
        val scale = (longEdgeScale * areaScale).coerceAtMost(1.0)
        val scaled = if (scale < 1.0) {
            Bitmap.createScaledBitmap(
                this,
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            this
        }
        val jpeg = ByteArrayOutputStream().use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            output.toByteArray()
        }
        if (scaled !== this) scaled.recycle()
        return "data:image/jpeg;base64,${Base64.encodeToString(jpeg, Base64.NO_WRAP)}"
    }

    private fun httpErrorMessage(code: Int, provider: OnlineRecognitionProvider): String = when (code) {
        401, 403 -> "${provider.displayName} API 密钥无效或无权访问该模型"
        402 -> "${provider.displayName} 账户余额不足"
        404 -> "${provider.displayName} 当前无法使用所选模型"
        408 -> "${provider.displayName} 请求超时"
        429 -> "${provider.displayName} 请求过于频繁或额度已用完"
        in 500..599 -> "${provider.displayName} 服务暂时不可用"
        else -> "${provider.displayName} 请求失败（HTTP $code）"
    }

    companion object {
        private const val TAG = "OnlineRecognition"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun extractResponsesJsonContent(root: JSONObject): String? {
            // 非流式 Responses 截断：status=incomplete 或 incomplete_details 非 null
            // （含 reason=max_output_tokens 等）均表示已触顶被截断，残缺 output 不可解析，
            // 按解析失败包装交 Router 回退，不重试、不二次请求。SSE 的已完成 response
            // 走同一判定，不影响 completed/in_progress 正常路径。
            if (root.optString("status") == "incomplete" ||
                (root.has("incomplete_details") && !root.isNull("incomplete_details"))
            ) {
                throw OnlineRecognitionException("供应商输出已截断（达到输出上限）", errorKind = "truncated")
            }
            root.optString("output_text").takeIf { it.isNotBlank() }?.let { return it }

            val text = buildString {
                val output = root.optJSONArray("output") ?: return@buildString
                for (index in 0 until output.length()) {
                    val content = output.optJSONObject(index)?.optJSONArray("content") ?: continue
                    for (contentIndex in 0 until content.length()) {
                        content.optJSONObject(contentIndex)
                            ?.optString("text")
                            ?.takeIf { it.isNotBlank() }
                            ?.let { append(it) }
                    }
                }
            }
            return text.takeIf { it.isNotBlank() }
        }

        private fun responsesWebSocketError(event: JSONObject): String {
            val message = event.optString("message").takeIf { it.isNotBlank() }
                ?: event.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: "Responses WebSocket 返回错误"
            val status = event.optInt("status", 0).takeIf { it in 400..599 }
            return if (status != null) "$message（HTTP $status）" else message
        }
        private const val MAX_LOG_TEXT_LENGTH = 2_000
        private const val MAX_LOG_CHUNK_LENGTH = 3_000
        private const val MAX_LONG_EDGE = 2048
        // 面积上限约 2.1 MP：在长边 2048 封顶之上再封顶像素总数。
        // 仅宽高比 <2 的图片会出现实际降像素；宽高比 >=2 与原 2048 长边结果一致。
        private const val MAX_IMAGE_PIXELS = 2_100_000L
        private const val JPEG_QUALITY = 60
        private const val MAX_BARCODE_BRAND_HINT_LENGTH = 40
        private const val ANTHROPIC_VERSION = "2023-06-01"
        // 第二阶段短输出上限：内置 Prompt 600；旧自定义 Prompt 为兼容既有
        // fullText/全文习惯保留 1200。CUSTOM Responses 仍不发送 max_output_tokens，
        // 该上限仅经请求开始时的 customPromptUsed 快照传入 body 构造函数。
        private const val BUILT_IN_PROMPT_MAX_OUTPUT_TOKENS = 600
        private const val CUSTOM_PROMPT_MAX_OUTPUT_TOKENS = 1200
        // OpenCode Go 的推理模型把 reasoning token 计入输出上限；600 会在生成答案前耗尽。
        private const val OPENCODE_MAX_OUTPUT_TOKENS = 8_192

        // OpenCode 要求客户端提供自身专属的 user agent（不能用通用 SDK/HTTP 库名），
        // 并随每段对话发送稳定的 x-opencode-session。
        private const val OPENCODE_USER_AGENT = "HyperNote/1.0 (Android)"
        private const val OPENCODE_SESSION_PREFS = "opencode_session"
        private const val OPENCODE_SESSION_KEY = "session_id"
        // OpenCode Go 的 DeepSeek V4.1 Flash 1017 专用 Responses WebSocket 端点；
        // 握手必须带稳定 session 与协议版本头（服务端返回 400 时会提示 requires a session）。
        private const val OPENCODE_RESPONSES_WEBSOCKET_URL =
            "wss://opencode.ai/inference/go/openai/v1/responses"
        private const val OPENCODE_RESPONSES_WEBSOCKET_BETA = "responses_websockets=2026-02-06"
        private const val HTTP_OK = 200
        private val HTTP_CLIENT = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(75, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        private val MODEL_HTTP_CLIENT = HTTP_CLIENT.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
        // WebSocket 连接由外层 withTimeoutOrNull 控制总时长；读超时置 0 避免长响应被提前断开。
        // 注意：OkHttp 的 RealWebSocket 内部会强制 EventListener.NONE，外层挂的
        // EventListener 收不到 WebSocket 握手的 DNS/TCP/TLS 事件；握手耗时只能用
        // onOpen 的 handshakeMs 统计，无法再细分。
        private val WEBSOCKET_HTTP_CLIENT = HTTP_CLIENT.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()

        /**
         * 进程内复用的 Responses WebSocket。串行执行：同一时刻只有一个在途响应，
         * 连接在响应之间保持打开，避免每次识别重新做 DNS/TCP/TLS/Upgrade。
         */
        private class ResponsesWebSocketSession {
            private val mutex = Mutex()
            private val pending = AtomicReference<WsPending?>(null)

            @Volatile
            private var socket: WebSocket? = null

            @Volatile
            private var fingerprint: Int? = null

            @Volatile
            private var connectStartedAt = 0L

            suspend fun request(
                apiKey: String,
                sessionId: String,
                modelId: String,
                payload: String,
            ): String = mutex.withLock {
                ensureConnected(apiKey, sessionId, modelId)
                val current = WsPending(CompletableDeferred())
                pending.set(current)
                try {
                    val accepted = socket?.send(payload) == true
                    if (!accepted) throw OnlineRecognitionException("Responses WebSocket 发送失败")
                    current.deferred.await()
                } catch (cancelled: CancellationException) {
                    closeLocked()
                    throw cancelled
                } finally {
                    pending.compareAndSet(current, null)
                }
            }

            private fun ensureConnected(apiKey: String, sessionId: String, modelId: String) {
                val key = (apiKey + "\n" + sessionId).hashCode()
                if (socket != null && fingerprint == key) {
                    Log.i(TAG, "responses websocket reuse: model=$modelId")
                    return
                }
                closeLocked()
                val request = Request.Builder()
                    .url(OPENCODE_RESPONSES_WEBSOCKET_URL)
                    .header("Authorization", "Bearer $apiKey")
                    .header("x-opencode-session", sessionId)
                    .header("User-Agent", OPENCODE_USER_AGENT)
                    .header("openai-beta", OPENCODE_RESPONSES_WEBSOCKET_BETA)
                    .build()
                connectStartedAt = SystemClock.elapsedRealtime()
                socket = WEBSOCKET_HTTP_CLIENT.newWebSocket(request, WsListener(this, modelId))
                fingerprint = key
                Log.i(TAG, "responses websocket connecting: model=$modelId")
            }

            fun onOpen(webSocket: WebSocket, modelId: String) {
                if (socket !== webSocket) return
                Log.i(
                    TAG,
                    "responses websocket open: model=$modelId, " +
                        "handshakeMs=${SystemClock.elapsedRealtime() - connectStartedAt}",
                )
            }

            fun onMessage(text: String) {
                val current = pending.get() ?: return
                val event = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (event.optString("type")) {
                    "response.output_text.delta" -> current.collected.append(event.optString("delta"))
                    "response.completed" -> {
                        val content = try {
                            event.optJSONObject("response")?.let { extractResponsesJsonContent(it) }
                                ?: current.collected.toString()
                        } catch (error: OnlineRecognitionException) {
                            complete(current, error)
                            return
                        }
                        complete(current, content = content)
                    }
                    "response.incomplete" -> complete(
                        current,
                        OnlineRecognitionException("供应商输出已截断（达到输出上限）", errorKind = "truncated"),
                    )
                    "response.failed", "error" -> complete(
                        current,
                        OnlineRecognitionException(
                            responsesWebSocketError(event),
                            diagnosticDetail = event.toString(),
                        ),
                    )
                }
            }

            fun onFailure(webSocket: WebSocket, error: Throwable) {
                if (socket !== webSocket) return
                socket = null
                fingerprint = null
                val current = pending.getAndSet(null) ?: return
                current.deferred.completeExceptionally(
                    OnlineRecognitionException("Responses WebSocket 连接失败：${error.message ?: "网络错误"}"),
                )
            }

            fun onClosed(webSocket: WebSocket, reason: String) {
                if (socket !== webSocket) return
                socket = null
                fingerprint = null
                val current = pending.getAndSet(null) ?: return
                if (current.collected.isNotBlank()) {
                    current.deferred.complete(current.collected.toString())
                } else {
                    current.deferred.completeExceptionally(
                        OnlineRecognitionException("Responses WebSocket 提前关闭：$reason"),
                    )
                }
            }

            private fun complete(
                current: WsPending,
                error: OnlineRecognitionException? = null,
                content: String? = null,
            ) {
                if (!pending.compareAndSet(current, null)) return
                if (error != null) {
                    current.deferred.completeExceptionally(error)
                } else {
                    current.deferred.complete(content.orEmpty())
                }
            }

            private fun closeLocked() {
                socket?.close(1000, "client close")
                socket = null
                fingerprint = null
                pending.getAndSet(null)?.deferred?.completeExceptionally(
                    OnlineRecognitionException("Responses WebSocket 已关闭"),
                )
            }
        }

        private class WsPending(val deferred: CompletableDeferred<String>) {
            val collected = StringBuilder()
        }

        private class WsListener(
            private val session: ResponsesWebSocketSession,
            private val modelId: String,
        ) : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) =
                session.onOpen(webSocket, modelId)

            override fun onMessage(webSocket: WebSocket, text: String) = session.onMessage(text)

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                session.onFailure(webSocket, t)

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) =
                session.onClosed(webSocket, reason)
        }

        private val responsesWebSocketSession = ResponsesWebSocketSession()

        // 识别专用超时基线占位：正式值应由 P0-0 实测推导
        // call = clamp(p95 * 1.5, 15s, 30s)。
        // 基线未测前先取区间上限 30s 占位，避免预设过短超时把“慢但成功”的请求误判为
        // 超时回退；第二阶段短输出已落地，是否收紧必须使用新输出样本重新评估，
        // 不能把旧 1200 tokens + fullText 的样本直接当作新链路的定值依据。
        // 后续只需改此单一常量即可回滚/调参：connect = call/2、read = call、write <= call。
        // 用毫秒保存，未来基线得到 15s 等奇数秒值时也不会因整除损失连接超时精度。
        private const val RECOGNITION_CALL_TIMEOUT_MS = 30_000L

        // 识别专用 object 级单例：与模型目录 client 同为 companion 单例，
        // 保留 OkHttp 连接池与连接复用，不按请求新建 client；不改变 MODEL_HTTP_CLIENT。
        private val RECOGNITION_HTTP_CLIENT = HTTP_CLIENT.newBuilder()
            .connectTimeout(RECOGNITION_CALL_TIMEOUT_MS / 2, TimeUnit.MILLISECONDS)
            .readTimeout(RECOGNITION_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(RECOGNITION_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(RECOGNITION_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()

        private const val IMAGE_REQUEST_PROMPT =
            "识别图片中的全部有效取餐码或快递取件码，严格按照指定 JSON 返回。"
        private const val TEXT_REQUEST_PROMPT =
            "识别以下文本中的全部有效取餐码或快递取件码，严格按照指定 JSON 返回。文本：\n"
    }
}

class OnlineRecognitionException(
    message: String,
    val diagnosticDetail: String? = null,
    val httpStatus: Int? = null,
    /** 可选的稳定归因类别；仅用于日志与 metadata，不改变异常提示或回退契约。 */
    val errorKind: String? = null,
) : Exception(message)
