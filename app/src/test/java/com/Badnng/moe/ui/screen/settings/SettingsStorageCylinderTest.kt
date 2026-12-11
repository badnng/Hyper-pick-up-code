package com.Badnng.moe.ui.screen.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-2 Step 2 的纯 JVM 数值校验：静态布局、填充段计算与手势命中必须同源。
 * 只覆盖纯函数，不依赖 Android framework / Compose runtime。
 */
class SettingsStorageCylinderTest {

    private fun chart(
        weights: List<Long> = listOf(10L, 20L, 30L, 40L, 50L, 60L),
    ): CylinderChartLayout = computeCylinderChartLayout(
        widthPx = 1080,
        heightPx = 1296,
        density = 3f,
        weights = weights,
    )

    @Test
    fun fullFill_hitsFirstAndLastSegment() {
        val layout = chart().staticLayout
        val segments = computeSegmentBounds(layout, 1f)

        assertEquals(layout.itemCount, segments.size)
        assertEquals(
            segments.first().index,
            hitTestSegment(layout, 1f, segments.first().centerY) ?: -1,
        )
        assertEquals(
            segments.last().index,
            hitTestSegment(layout, 1f, segments.last().centerY) ?: -1,
        )
    }

    @Test
    fun fullFill_segmentBoundaryBelongsToUpperSegment() {
        val layout = chart().staticLayout
        val segments = computeSegmentBounds(layout, 1f)

        for (index in 0 until segments.lastIndex) {
            // 段边界沿用闭区间 top..bottom，firstOrNull 命中上方的段。
            assertEquals(
                segments[index].index,
                hitTestSegment(layout, 1f, segments[index].bottom) ?: -1,
            )
        }
        assertEquals(
            segments.last().index,
            hitTestSegment(layout, 1f, segments.last().bottom) ?: -1,
        )
    }

    @Test
    fun fillProgressZeroHalfAndOne_keepContiguousMonotonicSegments() {
        val layout = chart().staticLayout
        val zero = computeSegmentBounds(layout, 0f)
        val half = computeSegmentBounds(layout, 0.5f)
        val full = computeSegmentBounds(layout, 1f)

        assertEquals(layout.itemCount, zero.size)
        assertEquals(layout.itemCount, half.size)
        assertEquals(layout.itemCount, full.size)

        val zeroTotal = zero.fold(0f) { acc, segment -> acc + (segment.bottom - segment.top) }
        val halfTotal = half.fold(0f) { acc, segment -> acc + (segment.bottom - segment.top) }
        val fullTotal = full.fold(0f) { acc, segment -> acc + (segment.bottom - segment.top) }
        assertTrue(zeroTotal <= halfTotal + 0.5f)
        assertTrue(halfTotal <= fullTotal + 0.5f)
        assertEquals(layout.top, full.first().top, 0.5f)
        assertEquals(layout.bottom, full.last().bottom, 0.01f)
        assertEquals(
            layout.collapsedSliceHeight,
            zero.first().bottom - zero.first().top,
            0.01f,
        )

        for (index in 0 until zero.lastIndex) {
            assertEquals(zero[index].bottom, zero[index + 1].top, 0.001f)
            assertEquals(half[index].bottom, half[index + 1].top, 0.001f)
            assertEquals(full[index].bottom, full[index + 1].top, 0.001f)
        }
    }

    @Test
    fun collapsedAndHalfFill_hitEverySegmentCenter() {
        val layout = chart().staticLayout

        for (progress in listOf(0f, 0.5f)) {
            val segments = computeSegmentBounds(layout, progress)
            for (segment in segments) {
                assertEquals(
                    segment.index,
                    hitTestSegment(layout, progress, segment.centerY) ?: -1,
                )
            }
        }
    }

    @Test
    fun emptyAndSingleItemLayoutsAreHandled() {
        val empty = chart(emptyList())
        assertEquals(0, empty.staticLayout.itemCount)
        assertTrue(computeSegmentBounds(empty.staticLayout, 1f).isEmpty())
        assertNull(hitTestSegment(empty.staticLayout, 1f, 0f))

        val single = chart(listOf(42L))
        val filled = computeSegmentBounds(single.staticLayout, 1f)
        assertEquals(1, filled.size)
        assertEquals(0, hitTestSegment(single.staticLayout, 1f, filled.first().centerY) ?: -1)
        assertEquals(single.staticLayout.top, filled.first().top, 0.5f)
        assertEquals(single.staticLayout.bottom, filled.last().bottom, 0.01f)

        val collapsed = computeSegmentBounds(single.staticLayout, 0f)
        assertEquals(1, collapsed.size)
        assertEquals(
            0,
            hitTestSegment(single.staticLayout, 0f, collapsed.first().centerY) ?: -1,
        )
    }

    @Test
    fun blankArea_doesNotHit() {
        val layout = chart().staticLayout
        val full = computeSegmentBounds(layout, 1f)
        assertNull(hitTestSegment(layout, 1f, full.first().top - 1f))
        assertNull(hitTestSegment(layout, 1f, full.last().bottom + 1f))
        assertNull(hitTestSegment(layout, 1f, layout.bottom + 100f))

        // 填充为 0 时彩色段全部堆在底部，圆柱顶部是空白区。
        assertNull(hitTestSegment(layout, 0f, layout.top))
    }

    @Test
    fun hitTestMatchesDrawSegmentsForEverySampleY() {
        val layout = chart().staticLayout

        for (progress in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val segments = computeSegmentBounds(layout, progress)
            val top = segments.first().top
            val bottom = segments.last().bottom
            var y = top
            while (y <= bottom + 0.001f) {
                val expected = segments.firstOrNull { y in it.top..it.bottom }?.index
                assertEquals(
                    "progress=$progress y=$y",
                    expected ?: -1,
                    hitTestSegment(layout, progress, y) ?: -1,
                )
                y += 1f
            }
        }
    }
}
