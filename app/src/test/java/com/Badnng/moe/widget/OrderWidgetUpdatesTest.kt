package com.Badnng.moe.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class OrderWidgetUpdatesTest {
    @Test
    fun versionsAreMonotonicAndOnlyOlderWorkIsSuperseded() {
        val generation = WidgetRefreshGeneration()
        assertFalse(generation.isSuperseded(-1L)) // 升级前入队、没有版本数据的 Work 必须照常刷新
        assertFalse(generation.isSuperseded(0L))
        assertEquals(1L, generation.markCompleted())
        assertTrue(generation.isSuperseded(0L))
        assertFalse(generation.isSuperseded(1L))
        assertEquals(2L, generation.markCompleted())
        assertTrue(generation.isSuperseded(1L))
    }

    @Test
    fun processRestartResetsCounterAndNeverSkipsPersistedWork() {
        val beforeRestart = WidgetRefreshGeneration()
        repeat(5) { beforeRestart.markCompleted() }
        assertTrue(beforeRestart.isSuperseded(0L))

        // 进程重启后计数归零；旧 Work 携带的版本更大，只能重刷，不能被误跳过。
        val afterRestart = WidgetRefreshGeneration()
        assertFalse(afterRestart.isSuperseded(5L))
        assertFalse(afterRestart.isSuperseded(0L))
        assertEquals(1L, afterRestart.markCompleted())
        assertTrue(afterRestart.isSuperseded(0L))
        assertFalse(afterRestart.isSuperseded(5L))
    }

    @Test
    fun concurrentCompletionsProduceUniqueIncreasingVersions() {
        val generation = WidgetRefreshGeneration()
        val threads = 8
        val perThread = 200
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val versions = Collections.synchronizedList(mutableListOf<Long>())
        repeat(threads) {
            pool.execute {
                start.await()
                repeat(perThread) { versions += generation.markCompleted() }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(threads * perThread, versions.size)
        assertEquals(versions.size, versions.toSet().size)
        assertEquals((1L..(threads * perThread).toLong()).toList(), versions.sorted())
    }
}
