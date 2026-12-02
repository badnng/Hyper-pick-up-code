package com.Badnng.moe.recognition

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import com.Badnng.moe.ocr.RecognitionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OnlineRecognitionClient(context: Context) {
    private val appContext = context.applicationContext
    private val apiKeyStore = SecureApiKeyStore(appContext)
    private val isDebuggable =
        appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val systemPrompt by lazy { OnlineRecognitionPreferences.effectivePrompt(appContext) }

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
        // 缩放 + JPEG + Base64 是纯 CPU 的重活，必须在进入 request() 的 IO 段之前切走主线程。
        val imageDataUrl = withContext(Dispatchers.Default) { bitmap.toImageDataUrl() }
        return request(
            provider = provider,
            model = model,
            mimoBillingMode = mimoBillingMode,
            imageDataUrl = imageDataUrl,
            sourceText = null,
            imageHint = barcodeBrandHint?.let(::buildBarcodeBrandHint),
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
            throw OnlineRecognitionException("获取 ${provider.displayName} 模型失败：网络请求失败，请检查网络连接")
        }
        if (status !in 200..299) {
            val detail = when (status) {
                401, 403 -> "API 密钥无效或无权读取模型目录"
                404, 405, 501 -> "当前接口不提供模型目录"
                else -> "HTTP $status"
            }
            throw OnlineRecognitionException("获取 ${provider.displayName} 模型失败：$detail")
        }
        val models = OnlineRecognitionModelDirectory.parse(
            provider, body, index, mimoBillingMode, customBaseUrl,
        )
        currentCoroutineContext().ensureActive()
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

    private suspend fun request(
        provider: OnlineRecognitionProvider,
        model: OnlineRecognitionModel,
        mimoBillingMode: MimoBillingMode,
        imageDataUrl: String?,
        sourceText: String?,
        imageHint: String?,
    ): List<RecognitionResult> = withContext(Dispatchers.IO) {
        val startedAt = SystemClock.elapsedRealtime()
        val inputType = if (imageDataUrl != null) "image" else "text"
        Log.i(
            TAG,
            "request start: provider=${provider.displayName}, model=${model.id}, " +
                "input=$inputType, textLength=${sourceText?.length ?: 0}",
        )

        try {
            val requestModel = OnlineRecognitionPreferences.enrichModel(
                appContext, provider, model, allowMetadataDiskRead = true, mimoBillingMode = mimoBillingMode,
            )
            OnlineRecognitionModelDirectory.validateForRequest(requestModel, imageDataUrl != null)
            val apiKey = apiKeyStore.get(provider)
                ?.takeIf { it.isNotBlank() }
                ?: throw OnlineRecognitionException("尚未配置 ${provider.displayName} API 密钥")
            val kind = apiKind(provider, requestModel)
            val requestUrl = endpoint(provider, mimoBillingMode, kind)
            val body = when (kind) {
                ApiKind.RESPONSES -> {
                    createResponsesBody(requestModel, imageDataUrl, sourceText, imageHint, provider)
                }
                ApiKind.ANTHROPIC -> {
                    createAnthropicMessagesBody(requestModel, imageDataUrl, sourceText, imageHint)
                }
                ApiKind.CHAT -> {
                    createChatCompletionsBody(requestModel, imageDataUrl, sourceText, imageHint)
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

            HTTP_CLIENT.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                logFullPayload("response body", responseText)
                val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                Log.i(
                    TAG,
                    "response: provider=${provider.displayName}, model=${model.id}, " +
                        "http=${response.code}, elapsedMs=$elapsedMs, bodyLength=${responseText.length}",
                )
                if (!response.isSuccessful) {
                    Log.w(TAG, "error response: ${responseText.logSnippet()}")
                    throw OnlineRecognitionException(
                        message = httpErrorMessage(response.code, provider),
                        diagnosticDetail = responseText,
                        httpStatus = response.code,
                    )
                }
                try {
                    val content = when (kind) {
                        ApiKind.RESPONSES -> extractResponsesContent(responseText)
                        ApiKind.ANTHROPIC -> extractAnthropicContent(responseText)
                        ApiKind.CHAT -> extractChatContent(responseText)
                    }
                    Log.d(TAG, "model content: ${content.logSnippet()}")
                    parseRecognitionContent(content, sourceText).also(::logRecognitionResults)
                } catch (error: OnlineRecognitionException) {
                    if (error.diagnosticDetail != null) throw error
                    throw OnlineRecognitionException(
                        message = error.message ?: "在线识别响应处理失败",
                        diagnosticDetail = responseText,
                        httpStatus = response.code,
                    )
                }
            }
        } catch (error: Exception) {
            val elapsedMs = SystemClock.elapsedRealtime() - startedAt
            Log.e(
                TAG,
                "request failed: provider=${provider.displayName}, model=${model.id}, " +
                    "input=$inputType, elapsedMs=$elapsedMs, error=${error.message}",
                error,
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
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userContent))
            )
            .put("stream", false)
            .apply {
                when {
                    model.id.startsWith("mimo-") -> put("max_completion_tokens", 1200)
                    else -> put("max_tokens", 1200)
                }
                when (model.reasoningControl) {
                    ReasoningControl.THINKING_DISABLED -> {
                        put("thinking", JSONObject().put("type", "disabled"))
                    }
                    ReasoningControl.OPENCODE_COMBINED -> {
                        // OpenCode Go 网关：同时携带两种关闭思考参数，
                        // 兼容 OpenAI 风格与 DeepSeek/Qwen 风格的网关实现。
                        put("reasoning_effort", "none")
                        put("enable_thinking", false)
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
            .put("max_tokens", 1200)
            .put("system", systemPrompt)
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
            .put("instructions", systemPrompt)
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
                    put("max_output_tokens", 1200)
                    put("store", false)
                }
                when (model.reasoningControl) {
                    ReasoningControl.OPENAI_EFFORT_NONE,
                    ReasoningControl.MINIMAX_EFFORT_NONE -> {
                        put("reasoning", JSONObject().put("effort", "none"))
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
            }
        }

        completedText?.takeIf { it.isNotBlank() }?.let { return it }
        completedResponse?.let(::extractResponsesJsonContent)?.let { return it }
        return deltas.toString().takeIf { it.isNotBlank() }
            ?: throw OnlineRecognitionException("供应商的流式响应中没有识别内容")
    }

    private fun extractResponsesJsonContent(root: JSONObject): String? {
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
                add(
                    RecognitionResult(
                        code = code,
                        qr = null,
                        type = normalizeType(item.optNullableString("type").orEmpty()),
                        brand = item.optNullableString("brand"),
                        fullText = item.optNullableString("fullText", "full_text") ?: sourceText,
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
        val scale = (MAX_LONG_EDGE.toFloat() / maxOf(width, height)).coerceAtMost(1f)
        val scaled = if (scale < 1f) {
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
        private const val MAX_LOG_TEXT_LENGTH = 2_000
        private const val MAX_LOG_CHUNK_LENGTH = 3_000
        private const val MAX_LONG_EDGE = 2048
        private const val JPEG_QUALITY = 60
        private const val MAX_BARCODE_BRAND_HINT_LENGTH = 40
        private const val ANTHROPIC_VERSION = "2023-06-01"

        // OpenCode 要求客户端提供自身专属的 user agent（不能用通用 SDK/HTTP 库名），
        // 并随每段对话发送稳定的 x-opencode-session。
        private const val OPENCODE_USER_AGENT = "HyperNote/1.0 (Android)"
        private const val OPENCODE_SESSION_PREFS = "opencode_session"
        private const val OPENCODE_SESSION_KEY = "session_id"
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
) : Exception(message)
