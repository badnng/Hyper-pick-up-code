package com.Badnng.moe.helper

import android.content.Context
import com.Badnng.moe.data.db.OrderDao
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.data.db.OrderGroupDao
import com.Badnng.moe.recognition.PickupLocationGroupStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyGroupingResult(
    val group: OrderGroup?,
    val groupOrders: List<OrderEntity>,
    val singleOrdersToNotify: List<OrderEntity>,
    val groups: List<OrderGroup> = listOfNotNull(group),
)

object DailyExpressGroupingHelper {
    suspend fun regroupPendingExpressByDay(
        orderDao: OrderDao,
        groupDao: OrderGroupDao,
        context: Context? = null,
    ) {
        val prefs = context?.applicationContext?.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val autoGroupEnabled = prefs?.getBoolean(PickupLocationGroupingPlanner.AUTO_GROUP_ENABLED_KEY, true) ?: true
        if (!autoGroupEnabled) return

        val autoGroupByLocationEnabled = prefs?.getBoolean(
            PickupLocationGroupingPlanner.AUTO_GROUP_BY_LOCATION_KEY,
            PickupLocationGroupingPlanner.AUTO_GROUP_BY_LOCATION_DEFAULT,
        ) ?: PickupLocationGroupingPlanner.AUTO_GROUP_BY_LOCATION_DEFAULT

        val locationGroups = prefs?.let(PickupLocationGroupStore::load).orEmpty()
        val legacyConfiguredLocations = prefs?.getString(PickupLocationGroupStore.LEGACY_KEY, "").orEmpty()

        val allOrders = orderDao.getAllOrdersList()
        val allGroups = groupDao.getAllGroupsList()

        val plan = PickupLocationGroupingPlanner.plan(
            allOrders = allOrders,
            allGroups = allGroups,
            autoGroupEnabled = autoGroupEnabled,
            autoGroupByLocationEnabled = autoGroupByLocationEnabled,
            locationGroups = locationGroups,
            legacyConfiguredLocations = legacyConfiguredLocations,
        )

        val orderById = allOrders.associateBy { it.id }.toMutableMap()

        plan.normalizedOrderLocations.forEach { (orderId, canonicalLocation) ->
            val current = orderById[orderId] ?: return@forEach
            val rawLocation = current.rawPickupLocation ?: current.pickupLocation
            val updatedOrder = current.copy(
                pickupLocation = canonicalLocation,
                rawPickupLocation = rawLocation,
            )
            orderDao.updateOrderPickupLocation(orderId, canonicalLocation, rawLocation)
            orderById[orderId] = updatedOrder
        }

        // 先解除待解散组的成员关联，再删除组，避免外键 ON DELETE CASCADE 误删订单。
        plan.dissolvedGroups.forEach { dissolved ->
            orderDao.detachGroupMembers(dissolved.id)
            groupDao.deleteGroup(dissolved)
        }

        plan.detachedOrderIds.forEach { orderId ->
            orderDao.updateOrderGroup(orderId, null)
        }

        plan.updates.forEach { update ->
            groupDao.updateGroup(update.updatedGroup)
            update.memberOrders.forEach { member ->
                val latestMember = orderById[member.id] ?: member
                if (latestMember.groupId != update.updatedGroup.id) {
                    orderDao.updateOrderGroup(latestMember.id, update.updatedGroup.id)
                }
            }
            groupDao.updateOrderCount(update.updatedGroup.id, update.memberOrders.size)
        }

        plan.creations.forEach { creation ->
            val newGroupId = groupDao.insertGroup(creation.newGroup)
            creation.memberOrders.forEach { member ->
                orderDao.updateOrderGroup(member.id, newGroupId)
            }
            groupDao.updateOrderCount(newGroupId, creation.memberOrders.size)
        }
    }

    suspend fun applyForToday(
        orderDao: OrderDao,
        groupDao: OrderGroupDao,
        newlyInsertedOrders: List<OrderEntity>,
        screenshotPath: String,
        recognizedText: String,
        sourceApp: String?,
        sourcePackage: String?,
        defaultBrand: String?,
        context: Context? = null,
    ): DailyGroupingResult {
        if (newlyInsertedOrders.isEmpty()) {
            return DailyGroupingResult(null, emptyList(), emptyList(), emptyList())
        }

        regroupPendingExpressByDay(orderDao, groupDao, context)

        val refreshedInserted = newlyInsertedOrders.mapNotNull { orderDao.getOrderById(it.id) }
        val groupedIds = refreshedInserted.mapNotNull { it.groupId }.distinct()
        if (groupedIds.isEmpty()) {
            return DailyGroupingResult(null, emptyList(), refreshedInserted, emptyList())
        }

        val allOrders = orderDao.getAllOrdersList()
        val affectedGroups = groupedIds.mapNotNull { groupDao.getGroupById(it) }
        val primaryGroup = affectedGroups.firstOrNull()
        val primaryGroupOrders = if (primaryGroup != null) {
            allOrders.filter { it.groupId == primaryGroup.id }.sortedByDescending { it.createdAt }
        } else {
            emptyList()
        }
        val singleOrders = refreshedInserted.filter { it.groupId == null }

        return DailyGroupingResult(
            group = primaryGroup,
            groupOrders = primaryGroupOrders,
            singleOrdersToNotify = singleOrders,
            groups = affectedGroups,
        )
    }

    private fun getDayRange(timeMillis: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return start to cal.timeInMillis
    }
}
