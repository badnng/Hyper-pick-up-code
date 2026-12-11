package com.Badnng.moe.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.Badnng.moe.data.db.OrderDao
import com.Badnng.moe.data.db.OrderDatabase
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.data.db.OrderGroupDao
import com.Badnng.moe.data.repository.OrderGroupRepository
import com.Badnng.moe.data.repository.OrderRepository
import com.Badnng.moe.helper.DailyExpressGroupingHelper
import com.Badnng.moe.helper.NotificationHelper
import com.Badnng.moe.data.repository.OrderCompletionService
import com.Badnng.moe.recognition.PickupLocationAliasResolver
import com.Badnng.moe.recognition.PickupLocationGroup
import com.Badnng.moe.wearable.WearableSyncManager
import com.Badnng.moe.wearable.WearableSyncSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OrderViewModel(application: Application) : AndroidViewModel(application), WearableSyncSource {

    private val database: OrderDatabase
    private val orderDao: OrderDao
    private val orderGroupDao: OrderGroupDao
    private val repository: OrderRepository
    private val groupRepository: OrderGroupRepository
    private val notificationHelper = NotificationHelper(application)
    private val completionService = OrderCompletionService(application)

    private val _orders = MutableStateFlow<List<OrderEntity>>(emptyList())
    val orders: StateFlow<List<OrderEntity>> = _orders.asStateFlow()

    private val _incompleteOrders = MutableStateFlow<List<OrderEntity>>(emptyList())
    override val incompleteOrders: StateFlow<List<OrderEntity>> = _incompleteOrders.asStateFlow()

    private val _completedOrders = MutableStateFlow<List<OrderEntity>>(emptyList())
    override val completedOrders: StateFlow<List<OrderEntity>> = _completedOrders.asStateFlow()

    private val _orderGroups = MutableStateFlow<List<OrderGroup>>(emptyList())
    val orderGroups: StateFlow<List<OrderGroup>> = _orderGroups.asStateFlow()

    private val _incompleteGroups = MutableStateFlow<List<OrderGroup>>(emptyList())
    val incompleteGroups: StateFlow<List<OrderGroup>> = _incompleteGroups.asStateFlow()

    private val _completedGroups = MutableStateFlow<List<OrderGroup>>(emptyList())
    val completedGroups: StateFlow<List<OrderGroup>> = _completedGroups.asStateFlow()

    // 列表重组和详情转场镜像共用最新值，不能每次调用都从空列表重新订阅。
    private val groupOrderFlows = mutableMapOf<Long, StateFlow<List<OrderEntity>>>()

    init {
        database = OrderDatabase.getDatabase(application)
        orderDao = database.orderDao()
        orderGroupDao = database.orderGroupDao()
        repository = OrderRepository(orderDao)
        groupRepository = OrderGroupRepository(orderGroupDao)

        viewModelScope.launch {
            repository.getAllOrders().collect { orders ->
                _orders.value = orders
            }
        }

        viewModelScope.launch {
            repository.getIncompleteOrders().collect { orders ->
                _incompleteOrders.value = orders
            }
        }

        viewModelScope.launch {
            repository.getCompletedOrders().collect { orders ->
                _completedOrders.value = orders
            }
        }

        viewModelScope.launch {
            groupRepository.getAllGroups().collect { groups ->
                _orderGroups.value = groups
            }
        }

        viewModelScope.launch {
            groupRepository.getIncompleteGroups().collect { groups ->
                _incompleteGroups.value = groups
            }
        }

        viewModelScope.launch {
            groupRepository.getCompletedGroups().collect { groups ->
                _completedGroups.value = groups
            }
        }

        // ★ 手表同步：向 Application 级 manager 注入数据源并启动。
        // 延迟到后台线程执行：XMS 类加载/初始化在 Main 线程触碰会与 SDK 回调线程的
        // 初始化锁竞争（trace 实测冷启动时主线程被阻塞约 3.3s，期间 UI 无法交互）。
        viewModelScope.launch(Dispatchers.Default) {
            WearableSyncManager.getInstance(application).attachSource(this@OrderViewModel)
        }
    }

    fun addOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.insertOrder(order)
            notificationHelper.showPromotedLiveUpdate(order, order.brandName)
        }
    }

    fun markAsCompleted(orderId: String) {
        viewModelScope.launch {
            markAsCompletedFromWearable(orderId)
        }
    }

    /**
     * 组详情单条完成：写入范围与旧实现一致，只更新该订单行。
     * 挂 viewModelScope 并用 NonCancellable 锁住写段，用户快速返回详情页不会丢掉这次更新。
     */
    fun markOrderAsCompleted(orderId: String) {
        viewModelScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                orderDao.markAsCompleted(orderId, System.currentTimeMillis())
            }
        }
    }

    /**
     * 组详情「全部完成」：两次 DAO 写入必须同生共死。
     *
     * 页面退出取消的只是 rememberCoroutineScope；这里写入挂在 viewModelScope 上并用
     * NonCancellable + IO 锁住，全部落库后回到主线程再回调关闭详情，严格保持
     * 「写完再关页」的时序，同时避免快速返回导致组与成员只写一半。
     */
    fun markGroupAndAllOrdersCompleted(groupId: Long, onCompleted: () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                groupRepository.markGroupAndAllOrdersCompleted(groupId)
                // 写段不可取消，收尾也放在写段内切回主线程：
                // 即使用户在写入期间退出页面导致外层 job 被取消，也不会漏掉关闭回调。
                withContext(Dispatchers.Main.immediate) { onCompleted() }
            }
        }
    }

    override suspend fun markAsCompletedFromWearable(orderId: String): Boolean =
        completionService.completeOrder(orderId)

    /**
     * ViewModel 被销毁时解绑手表同步数据源，避免 Application 级单例
     * [WearableSyncManager] 永久持有已清理的 OrderViewModel（泄漏）。
     */
    override fun onCleared() {
        WearableSyncManager.getInstance(getApplication<Application>()).detachSource()
        super.onCleared()
    }

    fun deleteOrder(order: OrderEntity) {
        viewModelScope.launch {
            val groupId = order.groupId
            repository.deleteOrder(order)
            notificationHelper.cancelNotification(order.id)
            if (groupId != null) checkAndDissolveGroup(groupId)
        }
    }

    fun deleteCompletedOrders() {
        viewModelScope.launch {
            repository.deleteCompletedOrders()
        }
    }

    fun updateOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.updateOrder(order)
        }
    }

    suspend fun insertGroup(group: OrderGroup): Long {
        return groupRepository.insertGroup(group)
    }

    fun getOrdersByGroupId(groupId: Long): StateFlow<List<OrderEntity>> =
        groupOrderFlows.getOrPut(groupId) {
            groupRepository.getOrdersByGroupId(groupId).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
                initialValue = _orders.value.filter { it.groupId == groupId }
                    .sortedByDescending { it.createdAt },
            )
        }

    fun markGroupAsCompleted(groupId: Long) {
        viewModelScope.launch {
            groupRepository.markGroupAsCompleted(groupId)
            groupRepository.markAllOrdersInGroupCompleted(groupId)
            notificationHelper.cancelGroupNotification(groupId)
        }
    }

    fun markAllOrdersInGroupCompleted(groupId: Long) {
        viewModelScope.launch {
            groupRepository.markAllOrdersInGroupCompleted(groupId)
        }
    }

    fun deleteGroup(group: OrderGroup) {
        viewModelScope.launch {
            groupRepository.deleteGroup(group)
            notificationHelper.cancelGroupNotification(group.id)
        }
    }

    fun deleteCompletedGroups() {
        viewModelScope.launch {
            groupRepository.deleteCompletedGroups()
        }
    }

    suspend fun checkAndDissolveGroup(groupId: Long) {
        completionService.reconcileGroup(groupId)
    }

    fun removeOrderFromGroup(orderId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val order = orderDao.getOrderById(orderId) ?: return@launch
            val oldGroupId = order.groupId ?: return@launch
            orderDao.updateOrderGroup(orderId, null)
            completionService.reconcileGroup(oldGroupId)
            if (!order.isCompleted) {
                notificationHelper.showPromotedLiveUpdate(order.copy(groupId = null), order.brandName)
            }
        }
    }

    fun moveOrderToGroup(orderId: String, targetGroupId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val order = orderDao.getOrderById(orderId) ?: return@launch
            val oldGroupId = order.groupId
            if (oldGroupId == targetGroupId) return@launch
            val targetGroup = orderGroupDao.getGroupById(targetGroupId) ?: return@launch
            database.withTransaction {
                orderDao.updateOrderGroup(orderId, targetGroupId)
                orderGroupDao.setManualGroup(targetGroupId, true)
                val targetOrders = orderDao.getOrdersInGroup(targetGroupId).filterNot { it.isCompleted }
                orderGroupDao.updateOrderCount(targetGroupId, targetOrders.size)
            }
            val updatedTargetOrders = orderDao.getOrdersInGroup(targetGroupId).filterNot { it.isCompleted }
            if (updatedTargetOrders.size >= 2) {
                updatedTargetOrders.forEach { notificationHelper.cancelNotification(it.id) }
                notificationHelper.showGroupNotification(
                    targetGroup.copy(orderCount = updatedTargetOrders.size, isManualGroup = true),
                    updatedTargetOrders,
                )
            }
            if (oldGroupId != null) {
                completionService.reconcileGroup(oldGroupId)
            }
        }
    }

    fun splitGroup(groupId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val group = orderGroupDao.getGroupById(groupId) ?: return@launch
            val members = orderDao.getOrdersInGroup(groupId)
            database.withTransaction {
                orderDao.detachGroupMembers(groupId)
                orderGroupDao.deleteGroup(group)
            }
            notificationHelper.cancelGroupNotification(groupId)
            members.filterNot { it.isCompleted }.forEach { member ->
                notificationHelper.showPromotedLiveUpdate(member.copy(groupId = null), member.brandName)
            }
        }
    }

    fun renameGroup(groupId: Long, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            orderGroupDao.renameGroup(groupId, cleanName, isManualGroup = true)
            val updatedGroup = orderGroupDao.getGroupById(groupId) ?: return@launch
            val pending = orderDao.getOrdersInGroup(groupId).filterNot { it.isCompleted }
            if (pending.size >= 2) {
                notificationHelper.showGroupNotification(updatedGroup, pending)
            }
        }
    }

    fun updateOrderPickupLocation(
        orderId: String,
        newLocation: String?,
        regroupAfter: Boolean = true,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val order = orderDao.getOrderById(orderId) ?: return@launch
            val cleanNew = newLocation?.trim()?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }
            // 两者原本都为空时写入非 null 空字符串，标记用户已明确清空，避免重分组从原文复活地点。
            val preservedRaw = order.rawPickupLocation ?: order.pickupLocation ?: ""
            orderDao.updateOrderPickupLocation(orderId, cleanNew, preservedRaw)
            if (regroupAfter) {
                regroupPendingOrdersInternal()
            }
        }
    }

    fun regroupPendingOrders() {
        viewModelScope.launch(Dispatchers.IO) {
            regroupPendingOrdersInternal()
        }
    }

    suspend fun applyLocationRulesToExistingOrders(
        groups: List<PickupLocationGroup>,
    ): Map<String, String?> = withContext(Dispatchers.IO) {
        val allOrders = orderDao.getAllOrdersList()
        val previousLocations = LinkedHashMap<String, String?>()
        allOrders.filter { !it.isCompleted }.forEach { order ->
            val rawCandidate = order.rawPickupLocation ?: order.pickupLocation
            val resolved = PickupLocationAliasResolver.resolve(
                rawText = order.fullText ?: order.recognizedText,
                recognizedLocation = rawCandidate,
                groups = groups,
            ).canonicalLocation?.trim()?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }
            if (resolved != null && resolved != order.pickupLocation) {
                previousLocations[order.id] = order.pickupLocation
                orderDao.updateOrderPickupLocation(order.id, resolved, rawCandidate)
            }
        }
        regroupPendingOrdersInternal()
        previousLocations
    }

    suspend fun restoreOrderLocations(previousLocations: Map<String, String?>) = withContext(Dispatchers.IO) {
        previousLocations.forEach { (orderId, prevLocation) ->
            val order = orderDao.getOrderById(orderId) ?: return@forEach
            orderDao.updateOrderPickupLocation(orderId, prevLocation, order.rawPickupLocation)
        }
        regroupPendingOrdersInternal()
    }

    private suspend fun regroupPendingOrdersInternal() {
        val previousGroupIds = orderGroupDao.getAllGroupsList().map { it.id }.toSet()
        DailyExpressGroupingHelper.regroupPendingExpressByDay(orderDao, orderGroupDao, getApplication())
        val currentGroups = orderGroupDao.getAllGroupsList()
        val currentGroupIds = currentGroups.map { it.id }.toSet()
        (previousGroupIds - currentGroupIds).forEach { removedGroupId ->
            notificationHelper.cancelGroupNotification(removedGroupId)
        }
        val allOrders = orderDao.getAllOrdersList()
        currentGroups.filter { !it.isCompleted }.forEach { group ->
            val pending = allOrders.filter { it.groupId == group.id && !it.isCompleted }
                .sortedByDescending { it.createdAt }
            if (pending.size >= 2) {
                notificationHelper.showGroupNotification(group.copy(orderCount = pending.size), pending)
            }
        }
    }
}
