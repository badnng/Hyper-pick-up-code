package com.Badnng.moe.ui.component

import com.Badnng.moe.ocr.RecognitionResult
import com.Badnng.moe.recognition.RecognitionExecutionMetadata
import com.Badnng.moe.recognition.RecognitionInputType
import com.Badnng.moe.recognition.RecognitionMode
import com.Badnng.moe.recognition.RecognitionTrigger
import com.Badnng.moe.recognition.RoutedRecognitionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-1 手动导入：把识别结果搬回 Main 之后的状态映射必须与改前逐字段一致。
 * 这里只覆盖纯函数，不依赖 Android framework。
 */
class ImportedImageOutcomeTest {

    private val metadata = RecognitionExecutionMetadata(
        mode = RecognitionMode.OFFLINE,
        inputType = RecognitionInputType.IMAGE,
        trigger = RecognitionTrigger.IMPORTED_IMAGE,
        durationMs = 42L,
    )

    private fun routed(vararg orders: RecognitionResult): RoutedRecognitionResult =
        RoutedRecognitionResult(orders = orders.toList(), metadata = metadata)

    private fun order(
        code: String?,
        qr: String? = null,
        type: String = "餐食",
        brand: String? = null,
        fullText: String = "",
        pickupLocation: String? = null,
    ): RecognitionResult = RecognitionResult(
        code = code,
        qr = qr,
        type = type,
        brand = brand,
        fullText = fullText,
        pickupLocation = pickupLocation,
    )

    @Test
    fun `primary is first deduplicated code and additional keeps original order`() {
        val outcome = buildImportedImageOutcome(
            routedResult = routed(
                order(code = "A123", brand = "麦当劳"),
                order(code = "A123", brand = "重复码", type = "饮品"),
                order(code = null, brand = "无码"),
                order(code = "B456", brand = "肯德基"),
                order(code = "C789", brand = "瑞幸"),
            ),
            screenshotPath = "/sdcard/a.png",
        )

        assertEquals("A123", outcome.primary?.code)
        assertEquals("麦当劳", outcome.primary?.brand)
        assertEquals(listOf("B456", "C789"), outcome.additionalResults.map { it.code })
        assertEquals(3, outcome.successfulCodeCount)
        assertEquals("/sdcard/a.png", outcome.screenshotPath)
        assertSame(metadata, outcome.metadata)
    }

    @Test
    fun `primary falls back to first raw order when no code was recognized`() {
        val onlyOrder = order(code = null, qr = "https://example.com/qr", type = "快递", brand = null)
        val outcome = buildImportedImageOutcome(
            routedResult = routed(onlyOrder),
            screenshotPath = null,
        )

        assertSame(onlyOrder, outcome.primary)
        assertNull(outcome.primary?.code)
        assertTrue(outcome.additionalResults.isEmpty())
        assertEquals(0, outcome.successfulCodeCount)
        assertNull(outcome.screenshotPath)
    }

    @Test
    fun `empty recognition keeps metadata and reports no primary`() {
        val outcome = buildImportedImageOutcome(
            routedResult = routed(),
            screenshotPath = null,
        )

        assertNull(outcome.primary)
        assertTrue(outcome.additionalResults.isEmpty())
        assertEquals(0, outcome.successfulCodeCount)
        assertSame(metadata, outcome.metadata)
    }

    @Test
    fun `primary fields are carried verbatim so UI can clear stale values`() {
        // 原逻辑是 result?.let { brandName = it.brand }，brand 为 null 时必须照样覆盖，
        // 因此映射层不能把 null 当成“没有结果”。
        val primary = order(
            code = "K001",
            qr = "raw-qr",
            type = "饮品",
            brand = null,
            fullText = "取餐码 K001",
            pickupLocation = "一楼吧台",
        )
        val outcome = buildImportedImageOutcome(
            routedResult = routed(primary),
            screenshotPath = null,
        )

        assertEquals("K001", outcome.primary?.code)
        assertEquals("raw-qr", outcome.primary?.qr)
        assertEquals("饮品", outcome.primary?.type)
        assertNull(outcome.primary?.brand)
        assertEquals("取餐码 K001", outcome.primary?.fullText)
        assertEquals("一楼吧台", outcome.primary?.pickupLocation)
    }

    @Test
    fun `only the code bearing orders become additional results`() {
        val outcome = buildImportedImageOutcome(
            routedResult = routed(
                order(code = null),
                order(code = "E001"),
                order(code = null),
                order(code = "E002"),
            ),
            screenshotPath = null,
        )

        assertEquals("E001", outcome.primary?.code)
        assertEquals(listOf("E002"), outcome.additionalResults.map { it.code })
        assertEquals(2, outcome.successfulCodeCount)
    }
}
