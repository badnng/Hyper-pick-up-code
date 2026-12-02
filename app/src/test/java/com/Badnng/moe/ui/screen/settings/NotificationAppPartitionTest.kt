package com.Badnng.moe.ui.screen.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationAppPartitionTest {
    @Test
    fun partitionsByExplicitEnabledFlagAndKeepsRelativeOrder() {
        val apps = listOf(
            "a" to "A",
            "b" to "B",
            "c" to "C",
            "d" to "D",
        )
        val enabled = mapOf("a" to false, "b" to true, "c" to true)

        val (active, inactive) = partitionNotificationApps(apps, enabled)

        assertEquals(listOf("b" to "B", "c" to "C"), active)
        assertEquals(listOf("a" to "A", "d" to "D"), inactive)
    }

    @Test
    fun missingOrFalseEntriesAreInactive() {
        val apps = listOf("a" to "A", "b" to "B")
        val (active, inactive) = partitionNotificationApps(apps, emptyMap())

        assertEquals(emptyList<Pair<String, String>>(), active)
        assertEquals(apps, inactive)
    }
}
