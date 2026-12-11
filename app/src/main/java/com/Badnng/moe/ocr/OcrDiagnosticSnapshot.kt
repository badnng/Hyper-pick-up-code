package com.Badnng.moe.ocr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object OcrDiagnosticsPreferences {
    const val DETAILS_ENABLED_KEY = "ocr_debug_details_enabled"
    const val MIN_CONFIDENCE = OCR_MIN_CONFIDENCE

    fun shouldCapture(context: Context): Boolean = preferences(context)
        .getBoolean(DETAILS_ENABLED_KEY, false)

    private fun preferences(context: Context) =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
}

object OcrDiagnosticSnapshotCodec {
    /**
     * 编码完整诊断快照（OCR 明细 + 词汇引擎摘要）。
     * OCR 明细受「识别详情」开关控制；词汇引擎摘要任何引擎识别都保存，
     * 保证订单/分组能看到引擎到底提取了哪些码（解决「组没有诊断信息」）。
     */
    fun encodeWithEngine(
        ocr: PaddleOcrHelper.DiagnosticResult?,
        engine: EngineRecognitionSummary?,
    ): String? {
        if (ocr == null && engine == null) return null
        val root = JSONObject().apply { put("version", FORMAT_VERSION) }
        if (ocr != null) root.put("ocr", encodeOcrObject(ocr))
        if (engine != null) root.put("engine", engine.toJson())
        return root.toString()
    }

    fun encode(result: PaddleOcrHelper.DiagnosticResult): String = JSONObject().apply {
        put("version", FORMAT_VERSION)
        put("ocr", encodeOcrObject(result))
    }.toString()

    private fun encodeOcrObject(result: PaddleOcrHelper.DiagnosticResult): JSONObject = JSONObject().apply {
        put("imageWidth", result.imageWidth)
        put("imageHeight", result.imageHeight)
        put("detectionTimeMs", result.detectionTimeMs)
        put("recognitionTimeMs", result.recognitionTimeMs)
        put("totalTimeMs", result.totalTimeMs)
        put("textBlocks", JSONArray().apply {
            result.textBlocks.forEach { block ->
                put(JSONObject().apply {
                    put("text", block.text)
                    put("confidence", block.confidence.toDouble())
                    put("recognitionTimeMs", block.recognitionTimeMs ?: JSONObject.NULL)
                    put("points", JSONArray().apply {
                        block.points.forEach { point ->
                            put(JSONArray().apply {
                                put(point.x.toDouble())
                                put(point.y.toDouble())
                            })
                        }
                    })
                })
            }
        })
    }

    fun decode(value: String?): PaddleOcrHelper.DiagnosticResult? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(value)
            val ocr = if (root.has("ocr")) root.getJSONObject("ocr") else root
            val blocksJson = ocr.getJSONArray("textBlocks")
            val blocks = buildList {
                for (index in 0 until blocksJson.length()) {
                    val block = blocksJson.getJSONObject(index)
                    val pointsJson = block.getJSONArray("points")
                    val points = buildList {
                        for (pointIndex in 0 until pointsJson.length()) {
                            val point = pointsJson.getJSONArray(pointIndex)
                            if (point.length() >= 2) {
                                add(
                                    PaddleOcrHelper.DiagnosticPoint(
                                        x = point.getDouble(0).toFloat(),
                                        y = point.getDouble(1).toFloat(),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        PaddleOcrHelper.DiagnosticTextBlock(
                            text = block.optString("text"),
                            confidence = block.optDouble("confidence", 0.0).toFloat(),
                            points = points,
                            recognitionTimeMs = if (block.isNull("recognitionTimeMs")) {
                                null
                            } else {
                                block.optLong("recognitionTimeMs")
                            },
                        ),
                    )
                }
            }
            PaddleOcrHelper.DiagnosticResult(
                textBlocks = blocks,
                imageWidth = ocr.getInt("imageWidth").coerceAtLeast(1),
                imageHeight = ocr.getInt("imageHeight").coerceAtLeast(1),
                detectionTimeMs = ocr.optLong("detectionTimeMs"),
                recognitionTimeMs = ocr.optLong("recognitionTimeMs"),
                totalTimeMs = ocr.optLong("totalTimeMs"),
            )
        }.getOrNull()
    }

    /** 读取快照中的词汇引擎摘要（无则返回 null）。 */
    fun decodeEngine(value: String?): EngineRecognitionSummary? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(value)
            if (!root.has("engine")) null else EngineRecognitionSummary.fromJson(root.getJSONObject("engine"))
        }.getOrNull()
    }

    private const val FORMAT_VERSION = 1
}

/** 词汇引擎识别摘要（随订单诊断保存，用于展示引擎定位/裁剪/提取结果）。 */
data class EngineRecognitionSummary(
    val pageType: String,
    val brand: String?,
    val keywordHitCount: Int,
    val cropCount: Int,
    val codeCount: Int,
    val codes: List<String>,
    val totalMs: Long,
    /** Pass1 输入图（裁剪后）的尺寸；裁剪框坐标都在这个坐标系里 */
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    /** OCR 之前的原图尺寸与偏移：离线识别会先裁掉左右黑边，还原到原图要加回偏移 */
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    /** 裁剪链路明细（仅「识别详情」调试开关打开时记录） */
    val crops: List<OcrCropTrace> = emptyList(),
    /** 命中自定义屏蔽词而整块跳过的区域数 */
    val blockedRegionCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pageType", pageType)
        put("brand", brand ?: JSONObject.NULL)
        put("keywordHitCount", keywordHitCount)
        put("cropCount", cropCount)
        put("codeCount", codeCount)
        put("codes", JSONArray(codes))
        put("totalMs", totalMs)
        put("imageWidth", imageWidth)
        put("imageHeight", imageHeight)
        put("sourceWidth", sourceWidth)
        put("sourceHeight", sourceHeight)
        put("offsetX", offsetX)
        put("offsetY", offsetY)
        put("blockedRegionCount", blockedRegionCount)
        if (crops.isNotEmpty()) {
            put("crops", JSONArray().apply {
                crops.take(MAX_CROPS).forEach { put(it.toJson()) }
            })
        }
    }

    companion object {
        private const val MAX_CROPS = 12

        fun fromJson(json: JSONObject): EngineRecognitionSummary = EngineRecognitionSummary(
            pageType = json.optString("pageType", ""),
            brand = if (json.isNull("brand")) null else json.optString("brand"),
            keywordHitCount = json.optInt("keywordHitCount", 0),
            cropCount = json.optInt("cropCount", 0),
            codeCount = json.optInt("codeCount", 0),
            codes = buildList {
                val arr = json.optJSONArray("codes")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            },
            totalMs = json.optLong("totalMs", 0L),
            imageWidth = json.optInt("imageWidth", 0),
            imageHeight = json.optInt("imageHeight", 0),
            sourceWidth = json.optInt("sourceWidth", 0),
            sourceHeight = json.optInt("sourceHeight", 0),
            offsetX = json.optInt("offsetX", 0),
            offsetY = json.optInt("offsetY", 0),
            blockedRegionCount = json.optInt("blockedRegionCount", 0),
            crops = buildList {
                val arr = json.optJSONArray("crops") ?: return@buildList
                for (i in 0 until arr.length().coerceAtMost(MAX_CROPS)) {
                    arr.optJSONObject(i)?.let { add(OcrCropTrace.fromJson(it)) }
                }
            },
        )
    }
}

/** 诊断用：裁剪区内一行识别结果（文本 + 置信度）。 */
data class OcrTraceLine(
    val text: String,
    val confidence: Float,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("text", text)
        put("confidence", confidence.toDouble())
    }

    companion object {
        internal const val MAX_TEXT = 60

        fun fromJson(json: JSONObject): OcrTraceLine = OcrTraceLine(
            text = json.optString("text").take(MAX_TEXT),
            confidence = json.optDouble("confidence", 0.0).toFloat(),
        )
    }
}

/** 诊断用：一次「框选 → Pass2 二次识别 → 提取」的链路记录。 */
data class OcrCropTrace(
    val index: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val anchor: String?,
    val pass2Ms: Long,
    val lines: List<OcrTraceLine>,
    val code: String?,
    val codeConfidence: Float?,
    val score: Int,
    val selected: Boolean,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)

    fun toJson(): JSONObject = JSONObject().apply {
        put("index", index)
        put("left", left)
        put("top", top)
        put("right", right)
        put("bottom", bottom)
        put("anchor", anchor ?: JSONObject.NULL)
        put("pass2Ms", pass2Ms)
        put("code", code ?: JSONObject.NULL)
        put("codeConfidence", codeConfidence?.toDouble() ?: JSONObject.NULL)
        put("score", score)
        put("selected", selected)
        put("lines", JSONArray().apply {
            lines.take(MAX_LINES).forEach { put(it.toJson()) }
        })
    }

    companion object {
        internal const val MAX_LINES = 10

        fun fromJson(json: JSONObject): OcrCropTrace = OcrCropTrace(
            index = json.optInt("index", 0),
            left = json.optInt("left", 0),
            top = json.optInt("top", 0),
            right = json.optInt("right", 0),
            bottom = json.optInt("bottom", 0),
            anchor = if (json.isNull("anchor")) null else json.optString("anchor").takeIf { it.isNotBlank() },
            pass2Ms = json.optLong("pass2Ms", 0L),
            lines = buildList {
                val arr = json.optJSONArray("lines") ?: return@buildList
                for (i in 0 until arr.length().coerceAtMost(MAX_LINES)) {
                    arr.optJSONObject(i)?.let { add(OcrTraceLine.fromJson(it)) }
                }
            },
            code = if (json.isNull("code")) null else json.optString("code").takeIf { it.isNotBlank() },
            codeConfidence = if (json.isNull("codeConfidence")) null else json.optDouble("codeConfidence").toFloat(),
            score = json.optInt("score", 0),
            selected = json.optBoolean("selected", false),
        )
    }
}
