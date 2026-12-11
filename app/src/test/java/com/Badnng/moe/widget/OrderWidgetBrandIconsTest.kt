package com.Badnng.moe.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderWidgetBrandIconsTest {
    @Test
    fun cacheKeyIncludesFileIdentityAndSampleSize() {
        val base = widgetBrandIconCacheKey("/icons/a.png", 100L, 2048L, 2)
        assertEquals("/icons/a.png|100|2048|2", base)
        assertNotEquals(base, widgetBrandIconCacheKey("/icons/b.png", 100L, 2048L, 2))
        assertNotEquals(base, widgetBrandIconCacheKey("/icons/a.png", 101L, 2048L, 2))
        assertNotEquals(base, widgetBrandIconCacheKey("/icons/a.png", 100L, 2049L, 2))
        assertNotEquals(base, widgetBrandIconCacheKey("/icons/a.png", 100L, 2048L, 4))
    }

    @Test
    fun sampleSizeIsPowerOfTwoAndKeepsDecodedEdgeAtLeastTarget() {
        assertEquals(1, widgetBrandIconSampleSize(64, 64))
        assertEquals(1, widgetBrandIconSampleSize(127, 32))
        assertEquals(2, widgetBrandIconSampleSize(128, 128))
        assertEquals(2, widgetBrandIconSampleSize(224, 224))
        assertEquals(4, widgetBrandIconSampleSize(256, 256))
        assertEquals(8, widgetBrandIconSampleSize(512, 512))
        assertEquals(16, widgetBrandIconSampleSize(1024, 512))
        assertEquals(1, widgetBrandIconSampleSize(0, 0))
    }

    @Test
    fun thumbnailCacheIsLruAndKeepsConcurrentWinner() {
        val cache = WidgetThumbnailCache<String>(2)
        assertNull(cache.putIfAbsent("a", "first"))
        assertNull(cache.putIfAbsent("b", "second"))
        assertEquals("first", cache["a"]) // 读取 a 后 b 成为最旧项
        assertNull(cache.putIfAbsent("c", "third"))
        assertNull(cache["b"])
        assertEquals("first", cache["a"])
        assertEquals("third", cache["c"])
        assertEquals("first", cache.putIfAbsent("a", "duplicate"))
        assertEquals("first", cache["a"])
    }
}
