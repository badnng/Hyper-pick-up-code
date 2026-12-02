package com.Badnng.moe.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class GroupCompletionWriterTest {

    @Test
    fun writesGroupBeforeOrdersWithTheSameTimestamp() = runBlocking {
        val calls = mutableListOf<Triple<String, Long, Long>>()
        val completedAt = 1_700_000_000_000L

        writeGroupCompletion(
            groupId = 42L,
            completedAt = completedAt,
            markGroupCompleted = { groupId, time -> calls += Triple("group", groupId, time) },
            markAllOrdersCompleted = { groupId, time -> calls += Triple("orders", groupId, time) },
        )

        assertEquals(
            listOf(
                Triple("group", 42L, completedAt),
                Triple("orders", 42L, completedAt),
            ),
            calls,
        )
    }

    @Test
    fun doesNotWriteOrdersWhenGroupWriteFails() = runBlocking {
        var ordersWrites = 0

        try {
            writeGroupCompletion(
                groupId = 42L,
                completedAt = 1L,
                markGroupCompleted = { _, _ -> error("group write failed") },
                markAllOrdersCompleted = { _, _ -> ordersWrites += 1 },
            )
            fail("group write failure must propagate")
        } catch (expected: IllegalStateException) {
            assertEquals("group write failed", expected.message)
        }

        assertEquals(0, ordersWrites)
    }
}
