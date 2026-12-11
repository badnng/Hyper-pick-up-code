package com.Badnng.moe.ocr

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 词汇引擎诊断摘要的编解码：新字段（裁剪链路）必须能往返，
 * 旧订单里没有这些键的 JSON 也必须能正常读取（否则升级后历史详情会整块消失）。
 */
class EngineRecognitionSummaryTest {

    @Test
    fun roundTripKeepsCropTrace() {
        val summary = EngineRecognitionSummary(
            pageType = "快递",
            brand = "菜鸟",
            keywordHitCount = 6,
            cropCount = 2,
            codeCount = 2,
            codes = listOf("1-2-28028", "1-8-29016"),
            totalMs = 1234L,
            imageWidth = 1060,
            imageHeight = 1280,
            sourceWidth = 1150,
            sourceHeight = 1280,
            offsetX = 45,
            offsetY = 0,
            crops = listOf(
                OcrCropTrace(
                    index = 0,
                    left = 100,
                    top = 200,
                    right = 900,
                    bottom = 380,
                    anchor = "取件码1-2-28028",
                    pass2Ms = 180L,
                    lines = listOf(
                        OcrTraceLine("取件码1-2-28028", 0.991f),
                        OcrTraceLine("韵达快递465287927099121", 0.983f),
                    ),
                    code = "1-2-28028",
                    codeConfidence = 0.991f,
                    score = 128,
                    selected = true,
                ),
                OcrCropTrace(
                    index = 1,
                    left = 100,
                    top = 420,
                    right = 900,
                    bottom = 600,
                    anchor = null,
                    pass2Ms = 172L,
                    lines = emptyList(),
                    code = null,
                    codeConfidence = null,
                    score = 0,
                    selected = false,
                ),
            ),
        )

        val decoded = EngineRecognitionSummary.fromJson(summary.toJson())

        assertEquals("快递", decoded.pageType)
        assertEquals("菜鸟", decoded.brand)
        assertEquals(6, decoded.keywordHitCount)
        assertEquals(listOf("1-2-28028", "1-8-29016"), decoded.codes)
        assertEquals(1150, decoded.sourceWidth)
        assertEquals(45, decoded.offsetX)
        assertEquals(2, decoded.crops.size)

        val first = decoded.crops[0]
        assertEquals(0, first.index)
        assertEquals(200, first.top)
        assertEquals(800, first.width)
        assertEquals(180, first.height)
        assertEquals("取件码1-2-28028", first.anchor)
        assertEquals("1-2-28028", first.code)
        assertEquals(0.991f, first.codeConfidence ?: 0f, 0.0001f)
        assertEquals(2, first.lines.size)
        assertTrue(first.selected)

        val second = decoded.crops[1]
        assertNull(second.anchor)
        assertNull(second.code)
        assertNull(second.codeConfidence)
        assertTrue(second.lines.isEmpty())
    }

    @Test
    fun legacyJsonWithoutCropFieldsStillDecodes() {
        val legacy = JSONObject(
            """
            {
              "pageType": "餐食",
              "brand": null,
              "keywordHitCount": 1,
              "cropCount": 1,
              "codeCount": 1,
              "codes": ["1234"],
              "totalMs": 900
            }
            """.trimIndent(),
        )

        val decoded = EngineRecognitionSummary.fromJson(legacy)

        assertEquals("餐食", decoded.pageType)
        assertNull(decoded.brand)
        assertEquals(1, decoded.cropCount)
        assertEquals(listOf("1234"), decoded.codes)
        assertEquals(0, decoded.imageWidth)
        assertEquals(0, decoded.offsetX)
        assertTrue(decoded.crops.isEmpty())
    }

    @Test
    fun decodeClampsLineCountAndTextLength() {
        val lines = (0 until 25).joinToString(separator = ",") { index ->
            """{"text":"${"码".repeat(90)}$index","confidence":0.95}"""
        }
        val json = JSONObject(
            """
            {
              "pageType": "快递",
              "keywordHitCount": 1,
              "cropCount": 1,
              "codeCount": 1,
              "codes": ["1-2-28028"],
              "totalMs": 100,
              "crops": [
                {
                  "index": 0,
                  "left": 10,
                  "top": 20,
                  "right": 30,
                  "bottom": 40,
                  "anchor": null,
                  "pass2Ms": 10,
                  "code": "1-2-28028",
                  "score": 90,
                  "selected": true,
                  "lines": [$lines]
                }
              ]
            }
            """.trimIndent(),
        )

        val decoded = EngineRecognitionSummary.fromJson(json)

        assertEquals(1, decoded.crops.size)
        val crop = decoded.crops[0]
        assertEquals(10, crop.lines.size)
        assertEquals(60, crop.lines[0].text.length)
    }
}
