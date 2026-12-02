package com.Badnng.moe.ui.miuix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiuixTopBarGlassTargetTest {
    @Test
    fun alwaysShowGlassIgnoresCollapseProgress() {
        listOf(-1f, 0f, 0.18f, 0.35f, 0.52f, 1f, 2f).forEach { progress ->
            assertEquals(1f, miuixTopBarGlassTarget(progress, true), 0f)
        }
    }

    @Test
    fun targetIsZeroBeforeTransitionStarts() {
        assertEquals(0f, miuixTopBarGlassTarget(0f, false), 0f)
        assertEquals(0f, miuixTopBarGlassTarget(0.1f, false), 0f)
        assertEquals(0f, miuixTopBarGlassTarget(0.18f, false), 0f)
    }

    @Test
    fun targetIsOneAfterTransitionEnds() {
        assertEquals(1f, miuixTopBarGlassTarget(0.52f, false), 1e-6f)
        assertEquals(1f, miuixTopBarGlassTarget(0.8f, false), 0f)
        assertEquals(1f, miuixTopBarGlassTarget(1f, false), 0f)
    }

    @Test
    fun targetUsesSmoothstepAcrossTransition() {
        // 映射区间 0.18–0.52，raw 0.25 / 0.5 / 0.75 对应 smoothstep 0.15625 / 0.5 / 0.84375。
        assertEquals(0.15625f, miuixTopBarGlassTarget(0.265f, false), 1e-6f)
        assertEquals(0.5f, miuixTopBarGlassTarget(0.35f, false), 1e-6f)
        assertEquals(0.84375f, miuixTopBarGlassTarget(0.435f, false), 1e-6f)
    }

    @Test
    fun outOfRangeCollapseValuesAreClamped() {
        assertEquals(0f, miuixTopBarGlassTarget(-10f, false), 0f)
        assertEquals(1f, miuixTopBarGlassTarget(10f, false), 0f)
    }

    @Test
    fun targetStaysWithinUnitRangeAndIsMonotonic() {
        var previous = 0f
        var step = 0
        while (step <= 100) {
            val collapse = step / 100f
            val target = miuixTopBarGlassTarget(collapse, false)
            assertTrue("target=$target at collapse=$collapse", target in 0f..1f)
            assertTrue("target decreased at collapse=$collapse", target >= previous)
            previous = target
            step++
        }
    }

    @Test
    fun transitionIsSymmetricAroundMidpoint() {
        val midpoint = 0.35f
        var step = 0
        while (step <= 50) {
            val offset = step / 50f * 0.17f
            val lower = miuixTopBarGlassTarget(midpoint - offset, false)
            val upper = miuixTopBarGlassTarget(midpoint + offset, false)
            assertEquals(1f, lower + upper, 1e-5f)
            step++
        }
    }

    @Test
    fun curveIsFlatAtBothBoundaries() {
        // smoothstep 两端导数为 0：边界内 1% 位置的进度变化远小于线性插值的 1%。
        val nearStart = miuixTopBarGlassTarget(0.18f + 0.34f * 0.01f, false)
        val nearEnd = miuixTopBarGlassTarget(0.52f - 0.34f * 0.01f, false)
        assertTrue("nearStart=$nearStart", nearStart < 0.001f)
        assertTrue("nearEnd=$nearEnd", 1f - nearEnd < 0.001f)
    }
}
