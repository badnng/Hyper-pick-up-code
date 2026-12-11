package com.Badnng.moe.helper

import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.recognition.PickupLocationAliasResolver
import com.Badnng.moe.recognition.PickupLocationGroup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PlannedAutoGroupUpdate(
    val existingGroup: OrderGroup,
    val updatedGroup: OrderGroup,
    val memberOrders: List<OrderEntity>,
)

data class PlannedAutoGroupCreation(
    val newGroup: OrderGroup,
    val memberOrders: List<OrderEntity>,
)

data class AutoGroupingPlan(
    val updates: List<PlannedAutoGroupUpdate>,
    val creations: List<PlannedAutoGroupCreation>,
    val detachedOrderIds: List<String>,
    val dissolvedGroups: List<OrderGroup>,
    val normalizedOrderLocations: Map<String, String?>,
)

object PickupLocationGroupingPlanner {
    const val AUTO_GROUP_ENABLED_KEY = "auto_group_enabled"
    const val AUTO_GROUP_BY_LOCATION_KEY = "auto_group_by_location_enabled"
    const val AUTO_GROUP_BY_LOCATION_DEFAULT = true

    fun plan(
        allOrders: List<OrderEntity>,
        allGroups: List<OrderGroup>,
        autoGroupEnabled: Boolean,
        autoGroupByLocationEnabled: Boolean,
        locationGroups: List<PickupLocationGroup>,
        legacyConfiguredLocations: String = "",
        dayFormatter: (Long) -> String = ::defaultDayFormat,
    ): AutoGroupingPlan {
        if (!autoGroupEnabled) {
            return AutoGroupingPlan(
                updates = emptyList(),
                creations = emptyList(),
                detachedOrderIds = emptyList(),
                dissolvedGroups = emptyList(),
                normalizedOrderLocations = emptyMap(),
            )
        }

        val manualGroupIds = allGroups.filter { it.isManualGroup }.mapTo(HashSet()) { it.id }
        val existingAutoGroups = allGroups.filter { !it.isCompleted && !it.isManualGroup }
        val existingAutoGroupIds = existingAutoGroups.mapTo(HashSet()) { it.id }

        val eligibleOrders = allOrders.filter { order ->
            !order.isCompleted && order.groupId !in manualGroupIds
        }

        val normalizedOrderLocations = LinkedHashMap<String, String?>()

        data class Bucket(
            val key: String,
            val dayName: String,
            val groupName: String,
            val canonicalLocation: String?,
            val orders: MutableList<OrderEntity> = mutableListOf(),
        )

        val buckets = LinkedHashMap<String, Bucket>()
        val ungroupedOrders = mutableListOf<OrderEntity>()

        for (order in eligibleOrders) {
            val dayName = dayFormatter(order.createdAt)
            // 自动分组只处理快递取件码；餐饮等订单不混入，同理关闭按地点分组时也只按日合快递。
            if (order.orderType != "快递") {
                if (order.groupId in existingAutoGroupIds) {
                    ungroupedOrders += order
                }
                continue
            }
            if (autoGroupByLocationEnabled) {
                val explicitLocation = order.pickupLocation?.trim()
                    ?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }
                val resolved = when {
                    explicitLocation != null -> PickupLocationAliasResolver.resolve(
                        // 已有明确地点时只做别名规范化，不再用原文覆盖用户保存的地点。
                        rawText = "",
                        recognizedLocation = explicitLocation,
                        groups = locationGroups,
                        legacyConfiguredLocations = legacyConfiguredLocations,
                    ).canonicalLocation
                    // 当前地点为空但保留原始地址，表示用户已明确清空，不在重分组时把原始地址写回。
                    order.rawPickupLocation != null -> null
                    else -> PickupLocationAliasResolver.resolve(
                        rawText = order.fullText ?: order.recognizedText,
                        recognizedLocation = null,
                        groups = locationGroups,
                        legacyConfiguredLocations = legacyConfiguredLocations,
                    ).canonicalLocation
                }?.trim()?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }

                if (resolved != null && resolved != order.pickupLocation) {
                    normalizedOrderLocations[order.id] = resolved
                }

                if (resolved == null) {
                    // 未识别到地点的记录绝不混入同一组，保持单条显示或手动分组。
                    ungroupedOrders += order
                } else {
                    val locKey = PickupLocationAliasResolver.normalizeForMatch(resolved)
                    val bucketKey = "$dayName|$locKey"
                    val bucket = buckets.getOrPut(bucketKey) {
                        Bucket(
                            key = bucketKey,
                            dayName = dayName,
                            groupName = "$resolved · $dayName",
                            canonicalLocation = resolved,
                        )
                    }
                    bucket.orders += order
                }
            } else {
                val bucket = buckets.getOrPut(dayName) {
                    Bucket(
                        key = dayName,
                        dayName = dayName,
                        groupName = dayName,
                        canonicalLocation = null,
                    )
                }
                bucket.orders += order
            }
        }

        val usedGroupIds = HashSet<Long>()
        val updates = mutableListOf<PlannedAutoGroupUpdate>()
        val creations = mutableListOf<PlannedAutoGroupCreation>()
        val groupedOrderIds = HashSet<String>()

        buckets.values.forEach { bucket ->
            if (bucket.orders.size < 2) {
                ungroupedOrders.addAll(bucket.orders)
                return@forEach
            }

            val memberOrders = bucket.orders.sortedBy { it.createdAt }
            memberOrders.forEach { groupedOrderIds += it.id }

            val latest = memberOrders.maxByOrNull { it.createdAt } ?: return@forEach
            val dominantOrderType = memberOrders
                .groupingBy { it.orderType }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?: latest.orderType
            val commonBrand = memberOrders
                .mapNotNull { it.brandName?.trim()?.takeIf(String::isNotBlank) }
                .distinct()
                .singleOrNull()

            val matchedExisting = existingAutoGroups.firstOrNull { group ->
                if (group.id in usedGroupIds) return@firstOrNull false
                if (autoGroupByLocationEnabled) {
                    val loc = bucket.canonicalLocation.orEmpty()
                    group.name == bucket.groupName ||
                        (
                            group.pickupLocation != null &&
                                PickupLocationAliasResolver.normalizeForMatch(group.pickupLocation) ==
                                PickupLocationAliasResolver.normalizeForMatch(loc) &&
                                group.name.endsWith(bucket.dayName)
                            )
                } else {
                    group.orderType == "快递" && group.name == bucket.dayName
                }
            }

            if (matchedExisting != null) {
                usedGroupIds += matchedExisting.id
                val mergedScreenshots = GroupScreenshotPaths.encode(
                    GroupScreenshotPaths.all(matchedExisting, memberOrders),
                )
                val updated = matchedExisting.copy(
                    name = bucket.groupName,
                    orderType = dominantOrderType,
                    brandName = commonBrand,
                    pickupLocation = bucket.canonicalLocation,
                    screenshotPath = matchedExisting.screenshotPath.ifBlank { latest.screenshotPath },
                    screenshotPathsJson = mergedScreenshots,
                    recognizedText = latest.fullText?.takeIf { it.isNotBlank() }
                        ?: matchedExisting.recognizedText,
                    sourceApp = latest.sourceApp ?: matchedExisting.sourceApp,
                    sourcePackage = latest.sourcePackage ?: matchedExisting.sourcePackage,
                    orderCount = memberOrders.size,
                )
                updates += PlannedAutoGroupUpdate(
                    existingGroup = matchedExisting,
                    updatedGroup = updated,
                    memberOrders = memberOrders,
                )
            } else {
                val created = OrderGroup(
                    name = bucket.groupName,
                    orderType = dominantOrderType,
                    brandName = commonBrand,
                    screenshotPath = latest.screenshotPath,
                    screenshotPathsJson = GroupScreenshotPaths.encode(
                        memberOrders.map(OrderEntity::screenshotPath),
                    ),
                    sourceApp = latest.sourceApp,
                    sourcePackage = latest.sourcePackage,
                    recognizedText = latest.fullText?.takeIf { it.isNotBlank() } ?: "",
                    createdAt = latest.createdAt,
                    isCompleted = false,
                    orderCount = memberOrders.size,
                    pickupLocation = bucket.canonicalLocation,
                    isManualGroup = false,
                )
                creations += PlannedAutoGroupCreation(
                    newGroup = created,
                    memberOrders = memberOrders,
                )
            }
        }

        val detachedOrderIds = ungroupedOrders
            .filter { it.id !in groupedOrderIds && it.groupId != null && it.groupId !in manualGroupIds }
            .map { it.id }

        val dissolvedGroups = existingAutoGroups.filter { it.id !in usedGroupIds }

        return AutoGroupingPlan(
            updates = updates,
            creations = creations,
            detachedOrderIds = detachedOrderIds,
            dissolvedGroups = dissolvedGroups,
            normalizedOrderLocations = normalizedOrderLocations,
        )
    }

    private fun defaultDayFormat(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
}
