package com.Badnng.moe.helper

import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.recognition.PickupLocationGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickupLocationGroupingPlannerTest {
    private fun order(
        id: String,
        code: String = "CODE-$id",
        orderType: String = "快递",
        brand: String? = "菜鸟",
        location: String? = null,
        rawLocation: String? = location,
        groupId: Long? = null,
        isCompleted: Boolean = false,
        createdAt: Long = 1_700_000_000_000L,
        fullText: String? = null,
    ) = OrderEntity(
        id = id,
        takeoutCode = code,
        screenshotPath = "",
        recognizedText = fullText ?: "",
        isCompleted = isCompleted,
        createdAt = createdAt,
        orderType = orderType,
        brandName = brand,
        fullText = fullText,
        pickupLocation = location,
        rawPickupLocation = rawLocation,
        groupId = groupId,
    )

    private val fixedDay: (Long) -> String = { "2026-12-03" }

    @Test
    fun sameLocationDifferentMerchantsGroupTogetherWhileDifferentLocationsSplit() {
        val orders = listOf(
            order(id = "o1", orderType = "快递", brand = "中通", location = "A区驿站"),
            order(id = "o2", orderType = "快递", brand = "圆通", location = "A区驿站"),
            order(id = "o3", orderType = "快递", brand = "中通", location = "B区驿站"),
            order(id = "o4", orderType = "快递", brand = "顺丰", location = "B区驿站"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = emptyList(),
            dayFormatter = fixedDay,
        )

        assertEquals(2, plan.creations.size)
        val groupA = plan.creations.first { it.newGroup.pickupLocation == "A区驿站" }
        val groupB = plan.creations.first { it.newGroup.pickupLocation == "B区驿站" }

        assertEquals(listOf("o1", "o2"), groupA.memberOrders.map { it.id })
        assertEquals("A区驿站 · 2026-12-03", groupA.newGroup.name)
        assertEquals(listOf("o3", "o4"), groupB.memberOrders.map { it.id })
        assertEquals("B区驿站 · 2026-12-03", groupB.newGroup.name)
    }

    @Test
    fun unlocatedOrdersNeverGroupTogetherOrIntoLocatedGroup() {
        val orders = listOf(
            order(id = "u1", location = null, rawLocation = null),
            order(id = "u2", location = "   ", rawLocation = ""),
            order(id = "l1", location = "南门驿站"),
            order(id = "l2", location = "南门驿站"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = emptyList(),
            dayFormatter = fixedDay,
        )

        assertEquals(1, plan.creations.size)
        assertEquals(listOf("l1", "l2"), plan.creations.single().memberOrders.map { it.id })
        assertFalse(plan.creations.single().memberOrders.any { it.id == "u1" || it.id == "u2" })
    }

    @Test
    fun normalizedAliasesFromLocationGroupsMergeSameAreaExpressOrdersAndExcludeFoodOrders() {
        val locationGroups = listOf(
            PickupLocationGroup(
                id = "loc-a",
                name = "科技园A区",
                aliases = listOf("A区1号丰巢", "A区小卖部驿站"),
            ),
        )
        val orders = listOf(
            order(id = "o1", brand = "丰巢", location = "A区1号丰巢", rawLocation = "A区1号丰巢"),
            order(id = "o2", brand = "菜鸟", location = "A区小卖部驿站", rawLocation = "A区小卖部驿站"),
            order(id = "o3", brand = "美团", orderType = "餐食", location = "科技园A区", rawLocation = "科技园A区"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = locationGroups,
            dayFormatter = fixedDay,
        )

        assertEquals(1, plan.creations.size)
        assertEquals("科技园A区", plan.creations.single().newGroup.pickupLocation)
        assertEquals(listOf("o1", "o2"), plan.creations.single().memberOrders.map { it.id })
        assertFalse(plan.creations.single().memberOrders.any { it.id == "o3" })
        assertEquals("科技园A区", plan.normalizedOrderLocations["o1"])
        assertEquals("科技园A区", plan.normalizedOrderLocations["o2"])
        assertFalse(plan.normalizedOrderLocations.containsKey("o3"))
    }

    @Test
    fun manualSavedFreeTextLocationIsNotOverwrittenByFullTextAlias() {
        val locationGroups = listOf(
            PickupLocationGroup(
                id = "loc-a",
                name = "科技园A区",
                aliases = listOf("A区1号丰巢"),
            ),
        )
        val orders = listOf(
            order(
                id = "m1",
                location = "宿舍前台",
                rawLocation = "A区1号丰巢",
                fullText = "包裹已放到A区1号丰巢，请到科技园A区取件",
            ),
            order(
                id = "m2",
                location = "宿舍前台",
                rawLocation = "A区1号丰巢",
                fullText = "包裹已放到A区1号丰巢，请到科技园A区取件",
            ),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = locationGroups,
            dayFormatter = fixedDay,
        )

        assertEquals(1, plan.creations.size)
        assertEquals("宿舍前台", plan.creations.single().newGroup.pickupLocation)
        assertEquals(listOf("m1", "m2"), plan.creations.single().memberOrders.map { it.id })
        assertFalse(plan.normalizedOrderLocations.containsKey("m1"))
        assertFalse(plan.normalizedOrderLocations.containsKey("m2"))
    }

    @Test
    fun clearedPickupLocationIsNotResurrectedFromRawDuringRegroup() {
        val locationGroups = listOf(
            PickupLocationGroup(
                id = "loc-a",
                name = "科技园A区",
                aliases = listOf("A区1号丰巢"),
            ),
        )
        val orders = listOf(
            order(
                id = "c1",
                location = null,
                rawLocation = "A区1号丰巢",
                fullText = "包裹已放到A区1号丰巢，请到科技园A区取件",
            ),
            order(
                id = "c2",
                location = null,
                rawLocation = "A区1号丰巢",
                fullText = "包裹已放到A区1号丰巢，请到科技园A区取件",
            ),
            // 原本两个地点字段都为空、用户手动清空后由 ViewModel 写入的空字符串标记。
            order(
                id = "c3",
                location = null,
                rawLocation = "",
                fullText = "包裹已放到A区1号丰巢，请到科技园A区取件",
            ),
            order(id = "l1", location = "南门驿站"),
            order(id = "l2", location = "南门驿站"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = locationGroups,
            dayFormatter = fixedDay,
        )

        assertEquals(1, plan.creations.size)
        assertEquals(listOf("l1", "l2"), plan.creations.single().memberOrders.map { it.id })
        assertFalse(plan.normalizedOrderLocations.containsKey("c1"))
        assertFalse(plan.normalizedOrderLocations.containsKey("c2"))
        assertFalse(plan.normalizedOrderLocations.containsKey("c3"))
    }

    @Test
    fun manualGroupsArePreservedUntouchedByAutoGrouping() {
        val manualGroup = OrderGroup(
            id = 42L,
            name = "自定义手动组",
            orderType = "快递",
            screenshotPath = "",
            recognizedText = "",
            isManualGroup = true,
        )
        val orders = listOf(
            order(id = "m1", location = null, groupId = 42L),
            order(id = "m2", location = "南门", groupId = 42L),
            order(id = "a1", location = "南门"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = listOf(manualGroup),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = emptyList(),
            dayFormatter = fixedDay,
        )

        assertTrue(plan.creations.isEmpty())
        assertTrue(plan.updates.isEmpty())
        assertTrue(plan.dissolvedGroups.isEmpty())
        assertTrue(plan.detachedOrderIds.isEmpty())
    }

    @Test
    fun shrinkingAutoGroupDissolvesAndDetachesRemainingOrder() {
        val oldAutoGroup = OrderGroup(
            id = 7L,
            name = "南门 · 2026-12-03",
            orderType = "快递",
            screenshotPath = "",
            recognizedText = "",
            pickupLocation = "南门",
            isManualGroup = false,
            orderCount = 2,
        )
        val orders = listOf(
            order(id = "o1", location = "南门", groupId = 7L, isCompleted = true),
            order(id = "o2", location = "南门", groupId = 7L, isCompleted = false),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = listOf(oldAutoGroup),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = true,
            locationGroups = emptyList(),
            dayFormatter = fixedDay,
        )

        assertEquals(listOf(7L), plan.dissolvedGroups.map { it.id })
        assertEquals(listOf("o2"), plan.detachedOrderIds)
        assertTrue(plan.updates.isEmpty())
        assertTrue(plan.creations.isEmpty())
    }

    @Test
    fun disablingLocationGroupingFallsBackToLegacyDayExpressGrouping() {
        val orders = listOf(
            order(id = "e1", orderType = "快递", location = "南门"),
            order(id = "e2", orderType = "快递", location = "北门"),
            order(id = "f1", orderType = "餐食", location = "南门"),
        )

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = orders,
            allGroups = emptyList(),
            autoGroupEnabled = true,
            autoGroupByLocationEnabled = false,
            locationGroups = emptyList(),
            dayFormatter = fixedDay,
        )

        assertEquals(1, plan.creations.size)
        assertEquals("2026-12-03", plan.creations.single().newGroup.name)
        assertEquals(listOf("e1", "e2"), plan.creations.single().memberOrders.map { it.id })
    }
}
