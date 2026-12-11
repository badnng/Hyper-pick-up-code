package com.Badnng.moe.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickupLocationGroupingTest {
    @Test
    fun legacyCommaSeparatedLocationsMigrateIntoGroupsAndRoundTripJson() {
        val migrated = PickupLocationGroupStore.migrateFromLegacy("南门驿站, 北门快递柜, 南门驿站 ")
        assertEquals(listOf("南门驿站", "北门快递柜"), migrated.map { it.name })
        assertEquals(migrated.size, migrated.map { it.id }.distinct().size)
        assertTrue(migrated.all { it.aliases.isEmpty() })

        val withAliases = PickupLocationGroupStore.addAlias(migrated, migrated.first().id, "南门菜鸟")
        val encoded = PickupLocationGroupStore.encodeGroups(withAliases)
        val decoded = PickupLocationGroupStore.decodeGroups(encoded)

        assertEquals(2, decoded.size)
        assertEquals("南门驿站", decoded[0].name)
        assertEquals(listOf("南门菜鸟"), decoded[0].aliases)
        assertEquals("北门快递柜", decoded[1].name)
    }

    @Test
    fun aliasResolverMapsMultipleAliasesToCanonicalAndPreservesRawAddress() {
        val groups = listOf(
            PickupLocationGroup(
                id = "area-a",
                name = "A区驿站",
                aliases = listOf("软件园A区菜鸟", "A区3号楼丰巢", "A区小卖部"),
            ),
            PickupLocationGroup(
                id = "area-b",
                name = "B区驿站",
                aliases = listOf("软件园B区菜鸟"),
            ),
        )

        val resolvedA = PickupLocationAliasResolver.resolve(
            rawText = "凭取件码 1-2-3344 到 软件园 A区 菜鸟 取件",
            recognizedLocation = "软件园A区菜鸟2号架",
            groups = groups,
        )
        assertEquals("A区驿站", resolvedA.canonicalLocation)
        assertEquals("软件园A区菜鸟2号架", resolvedA.rawLocation)

        val resolvedB = PickupLocationAliasResolver.resolve(
            rawText = "包裹已放到软件园B区菜鸟驿站",
            recognizedLocation = "软件园B区菜鸟",
            groups = groups,
        )
        assertEquals("B区驿站", resolvedB.canonicalLocation)
        assertEquals("软件园B区菜鸟", resolvedB.rawLocation)
    }

    @Test
    fun longestMatchingAliasWinsAndSameBrandDifferentAreasAreNotMerged() {
        val groups = listOf(
            PickupLocationGroup(id = "generic", name = "菜鸟驿站", aliases = emptyList()),
            PickupLocationGroup(id = "specific", name = "西门菜鸟驿站", aliases = listOf("西门菜鸟")),
        )

        val resolvedSpecific = PickupLocationAliasResolver.resolve(
            rawText = "请到西门菜鸟驿站取件",
            recognizedLocation = "西门菜鸟驿站",
            groups = groups,
        )
        assertEquals("西门菜鸟驿站", resolvedSpecific.canonicalLocation)

        val ungroupedDifferentArea = PickupLocationAliasResolver.resolve(
            rawText = "请到东区3号楼兔喜驿站取件",
            recognizedLocation = "东区3号楼兔喜驿站",
            groups = listOf(
                PickupLocationGroup(id = "west", name = "西区站点", aliases = listOf("西区5号楼兔喜驿站")),
            ),
        )
        assertEquals("东区3号楼兔喜驿站", ungroupedDifferentArea.canonicalLocation)
        assertEquals("东区3号楼兔喜驿站", ungroupedDifferentArea.rawLocation)
    }

    @Test
    fun groupOperationsSupportRenameMergeSplitAndDelete() {
        var groups = listOf(
            PickupLocationGroup(id = "g1", name = "A区东门", aliases = listOf("东门菜鸟", "东门丰巢")),
            PickupLocationGroup(id = "g2", name = "A区北门", aliases = listOf("北门超市")),
        )

        groups = PickupLocationGroupStore.renameGroup(groups, "g1", "A区生活区", keepOldNameAsAlias = true)
        val renamed = groups.first { it.id == "g1" }
        assertEquals("A区生活区", renamed.name)
        assertTrue("A区东门" in renamed.aliases)

        groups = PickupLocationGroupStore.mergeGroups(groups, sourceGroupId = "g2", targetGroupId = "g1")
        assertEquals(1, groups.size)
        assertTrue(groups.first().aliases.containsAll(listOf("东门菜鸟", "东门丰巢", "A区东门", "A区北门", "北门超市")))

        groups = PickupLocationGroupStore.splitAliasToNewGroup(
            groups = groups,
            sourceGroupId = "g1",
            alias = "北门超市",
            newGroupName = "北门超市",
            newGroupId = "g3",
        )
        assertEquals(2, groups.size)
        assertFalse("北门超市" in groups.first { it.id == "g1" }.aliases)
        assertEquals("北门超市", groups.first { it.id == "g3" }.name)

        groups = PickupLocationGroupStore.deleteGroup(groups, "g3")
        assertEquals(listOf("g1"), groups.map { it.id })
    }

    @Test
    fun suggestionEngineClustersNearbyAddressesAndSkipsDifferentAreasWithSameBrand() {
        val addresses = listOf(
            "学府路12号菜鸟驿站",
            "学府路12号丰巢快递柜",
            "东湖商业街88号菜鸟驿站",
            "西郊工业园5号菜鸟驿站",
            "已归组地址",
        )
        val existingGroups = listOf(
            PickupLocationGroup(id = "g1", name = "已有地点", aliases = listOf("已归组地址")),
        )

        val suggestions = PickupLocationSuggestionEngine.suggestMerges(addresses, existingGroups)

        assertEquals(1, suggestions.size)
        val cluster = suggestions.first()
        assertEquals(
            setOf("学府路12号菜鸟驿站", "学府路12号丰巢快递柜"),
            cluster.candidateAddresses.toSet(),
        )
        assertFalse(cluster.candidateAddresses.contains("东湖商业街88号菜鸟驿站"))
        assertFalse(cluster.candidateAddresses.contains("西郊工业园5号菜鸟驿站"))
        assertFalse(cluster.candidateAddresses.contains("已归组地址"))
    }

    @Test
    fun suggestionEngineReturnsEmptyWhenOnlyBrandTokensOverlap() {
        val addresses = listOf(
            "朝阳路菜鸟驿站",
            "海淀区菜鸟驿站",
            "丰台区丰巢快递柜",
            "大兴区丰巢柜",
        )

        val suggestions = PickupLocationSuggestionEngine.suggestMerges(addresses, emptyList())
        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun resolverReturnsNullCanonicalWhenNoLocationRecognized() {
        val resolved = PickupLocationAliasResolver.resolve(
            rawText = "您的外卖已送达，取餐码 A108",
            recognizedLocation = "   ",
            groups = listOf(PickupLocationGroup("g1", "南门", listOf("南门驿站"))),
        )
        assertNull(resolved.canonicalLocation)
        assertNull(resolved.rawLocation)
    }
}
