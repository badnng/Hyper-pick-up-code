package com.Badnng.moe.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrReadingOrderTest {
    @Test
    fun groupsByVisualLineAndSortsInNaturalReadingOrder() {
        val regions = listOf(
            region("右", 0.99f, 200f, 104f, 230f, 124f),
            region("第二行", 0.98f, 12f, 142f, 92f, 164f),
            region("左", 0.97f, 10f, 100f, 40f, 120f),
        )

        val lines = OcrReadingOrder.groupIntoLines(regions)

        assertEquals(listOf(listOf("左", "右"), listOf("第二行")), lines.map { line -> line.map { it.text } })
        assertEquals("左右\n第二行", OcrReadingOrder.buildFullText(lines))
    }

    @Test
    fun removesRecognitionResultsBelowNinetyPercent() {
        // 2026-09-13 的 C01-Dev 有意把 OCR_MIN_CONFIDENCE 从 0.93 下调到 0.90，
        // 用例仍停留在 0.93 的旧阈值，导致基线一直红：这里按 0.90 的语义重写。
        val regions = listOf(
            region("保留", 0.90f, 10f, 10f, 60f, 30f),
            region("删除", 0.8999f, 70f, 10f, 120f, 30f),
        )

        val lines = OcrReadingOrder.groupIntoLines(regions)

        assertEquals(listOf(listOf("保留")), lines.map { line -> line.map { it.text } })
    }

    @Test
    fun keepsNearbyButNonOverlappingRowsSeparate() {
        val regions = listOf(
            region("第一行", 0.99f, 10f, 10f, 100f, 30f),
            region("第二行", 0.99f, 10f, 34f, 100f, 54f),
        )

        val lines = OcrReadingOrder.groupIntoLines(regions)

        assertEquals(2, lines.size)
    }

    private fun region(
        text: String,
        confidence: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) = OcrTextRegion(text, confidence, left, top, right, bottom)
}
