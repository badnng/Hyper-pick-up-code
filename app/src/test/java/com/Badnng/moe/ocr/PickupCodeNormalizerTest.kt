package com.Badnng.moe.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 码值清洗与候选挑选的回归用例。
 * 来源：真实截图里「取单口令 “32.摇滚万岁”」被引号裹住导致校验失败，
 * 同一裁剪区只剩一个「9」被当成码建单。
 */
class PickupCodeNormalizerTest {

    @Test
    fun quotedSloganIsUnwrapped() {
        assertEquals("32.摇滚万岁", PickupCodeNormalizer.normalize("“32.摇滚万岁”"))
        // OCR 经常只认到左引号
        assertEquals("32.摇滚万岁", PickupCodeNormalizer.normalize("“32.摇滚万岁"))
        // 半边右引号
        assertEquals("32.摇滚万岁", PickupCodeNormalizer.normalize("32.摇滚万岁”"))
    }

    @Test
    fun asciiQuotesAreUnwrapped() {
        assertEquals("32.摇滚万岁", PickupCodeNormalizer.normalize("\"32.摇滚万岁\""))
        assertEquals("1-2-28028", PickupCodeNormalizer.normalize("\"1-2-28028\""))
        assertEquals("1-2-28028", PickupCodeNormalizer.normalize("“1-2-28028”"))
    }

    @Test
    fun quotesWithSurroundingPunctuationAreUnwrapped() {
        assertEquals("1-2-28028", PickupCodeNormalizer.normalize("“1-2-28028” 。"))
        assertEquals("8710", PickupCodeNormalizer.normalize("“8710”。"))
    }

    @Test
    fun timeDateAndPhoneAreRejected() {
        assertNull(PickupCodeNormalizer.normalize("11:51"))
        assertNull(PickupCodeNormalizer.normalize("2025-05-30"))
        assertNull(PickupCodeNormalizer.normalize("13800138000"))
        assertNull(PickupCodeNormalizer.normalize("2025"))
    }

    @Test
    fun shortDigitCodeStillAllowedWhenAlone() {
        assertEquals("9", PickupCodeNormalizer.normalize("9"))
        assertEquals("8710", PickupCodeNormalizer.normalize("8710"))
    }

    @Test
    fun pickBestPrefersMeaningfulCandidateOverBareDigit() {
        val best = pickBestPickupCode(
            listOf(
                PickupCodeCandidate(code = "9", confidence = 0.926f, labeled = false),
                PickupCodeCandidate(code = "32.摇滚万岁", confidence = 0.9892f, labeled = false),
            ),
        )
        assertEquals("32.摇滚万岁", best?.code)
    }

    @Test
    fun pickBestDropsBareDigitEvenWhenItHasHigherConfidence() {
        val best = pickBestPickupCode(
            listOf(
                PickupCodeCandidate(code = "9", confidence = 0.99f, labeled = false),
                PickupCodeCandidate(code = "1-2-28028", confidence = 0.91f, labeled = false),
            ),
        )
        assertEquals("1-2-28028", best?.code)
    }

    @Test
    fun pickBestFallsBackToShortDigitsWhenNothingElseExists() {
        val best = pickBestPickupCode(
            listOf(
                PickupCodeCandidate(code = "9", confidence = 0.926f, labeled = false),
                PickupCodeCandidate(code = "36", confidence = 0.95f, labeled = false),
            ),
        )
        // 全是短数字（真实叫号页）时仍按置信度取，退化不能把结果变空
        assertEquals("36", best?.code)
    }

    @Test
    fun pickBestKeepsLabeledEvidencePriority() {
        val best = pickBestPickupCode(
            listOf(
                PickupCodeCandidate(code = "9", confidence = 0.92f, labeled = true),
                PickupCodeCandidate(code = "32.摇滚万岁", confidence = 0.99f, labeled = false),
            ),
        )
        assertEquals("9", best?.code)
    }

    @Test
    fun pickBestReturnsNullForEmptyInput() {
        assertNull(pickBestPickupCode(emptyList()))
    }
}
