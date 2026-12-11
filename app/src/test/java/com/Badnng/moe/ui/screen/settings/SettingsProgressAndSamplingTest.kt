package com.Badnng.moe.ui.screen.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsProgressAndSamplingTest {

    @Test
    fun downloadProgressPercent_bucketsToWholePercent() {
        assertNull(downloadProgressPercent(null))
        assertEquals(0, downloadProgressPercent(0f))
        assertEquals(50, downloadProgressPercent(0.5f))
        assertEquals(50, downloadProgressPercent(0.504f))
        assertEquals(99, downloadProgressPercent(0.999f))
        assertEquals(100, downloadProgressPercent(1f))
    }

    @Test
    fun downloadProgressPercent_clampsOutOfRangeValues() {
        assertEquals(0, downloadProgressPercent(-0.2f))
        assertEquals(100, downloadProgressPercent(1.4f))
    }

    @Test
    fun sponsorInSampleSize_keepsDecodedWidthAtLeastTarget() {
        assertEquals(1, sponsorInSampleSize(sourceWidth = 1000, targetWidth = 1000))
        assertEquals(2, sponsorInSampleSize(sourceWidth = 3000, targetWidth = 1000))
        assertEquals(4, sponsorInSampleSize(sourceWidth = 4000, targetWidth = 1000))
        assertEquals(4, sponsorInSampleSize(sourceWidth = 6000, targetWidth = 1000))
        assertEquals(1, sponsorInSampleSize(sourceWidth = 500, targetWidth = 1000))
        assertEquals(1, sponsorInSampleSize(sourceWidth = 0, targetWidth = 1000))
        assertEquals(1, sponsorInSampleSize(sourceWidth = 1000, targetWidth = 0))
    }
}
