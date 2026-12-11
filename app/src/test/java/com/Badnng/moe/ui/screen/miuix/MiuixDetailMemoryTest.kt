package com.Badnng.moe.ui.screen.miuix

import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class MiuixDetailMemoryTest {

    @Test
    fun orderLookupUsesExactIdAndNeverFallsBackToFirstItem() {
        val first = order(id = "order-a")
        val second = order(id = "order-b")
        val orders = listOf(first, second)

        assertSame(second, orders.findOrderInMemory("order-b"))
        assertNull(orders.findOrderInMemory("order-missing"))
    }

    @Test
    fun groupLookupUsesExactIdAndNeverFallsBackToFirstItem() {
        val first = group(id = 11L)
        val second = group(id = 22L)
        val groups = listOf(first, second)

        assertSame(second, groups.findGroupInMemory(22L))
        assertNull(groups.findGroupInMemory(33L))
    }

    @Test
    fun resolveDetailInitialReturnsMemoryHitWithoutLoading() = runBlocking {
        val cached = order(id = "order-a")
        var loadCalls = 0

        val resolved = resolveDetailInitial(cached) {
            loadCalls += 1
            order(id = "order-from-db")
        }

        assertSame(cached, resolved)
        assertEquals(0, loadCalls)
    }

    @Test
    fun resolveDetailInitialLoadsOnlyOnMiss() = runBlocking {
        val loaded = order(id = "order-from-db")
        var loadCalls = 0

        val resolved = resolveDetailInitial<OrderEntity>(null) {
            loadCalls += 1
            loaded
        }

        assertSame(loaded, resolved)
        assertEquals(1, loadCalls)
    }

    @Test
    fun resolveDetailInitialKeepsNullWhenColdLoadMisses() = runBlocking {
        var loadCalls = 0

        val resolved = resolveDetailInitial<OrderEntity>(null) {
            loadCalls += 1
            null
        }

        assertNull(resolved)
        assertEquals(1, loadCalls)
    }

    @Test
    fun resolveDetailInitialPropagatesLoaderFailure() = runBlocking {
        try {
            resolveDetailInitial<OrderEntity>(null) { error("db unavailable") }
            fail("loader failure must not be swallowed")
        } catch (expected: IllegalStateException) {
            assertEquals("db unavailable", expected.message)
        }
    }

    private fun order(id: String): OrderEntity = OrderEntity(
        id = id,
        takeoutCode = "A1",
        screenshotPath = "",
        recognizedText = "",
    )

    private fun group(id: Long): OrderGroup = OrderGroup(
        id = id,
        name = "test-group-$id",
        orderType = "餐食",
        screenshotPath = "",
        recognizedText = "",
    )
}
