package com.Badnng.moe.ui.screen.miuix

import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup

/**
 * 详情路由的首帧数据：只从主页 OrderViewModel 的内存流按 ID 精确查找。
 *
 * 未命中必须返回 null（留给冷恢复的异步查询），不能用列表首项兜底——那会把
 * 「进程恢复后还没收到 Flow」伪装成「找到了另一条订单」。
 */
internal fun List<OrderEntity>.findOrderInMemory(orderId: String): OrderEntity? =
    firstOrNull { it.id == orderId }

internal fun List<OrderGroup>.findGroupInMemory(groupId: Long): OrderGroup? =
    firstOrNull { it.id == groupId }

/**
 * 详情首帧解析：内存命中直接返回快照，连一次 IO 都不发；
 * 未命中才执行 [load]，且 [load] 返回 null 时保持 null（页面不渲染，不伪造占位）。
 */
internal suspend fun <T> resolveDetailInitial(
    initial: T?,
    load: suspend () -> T?,
): T? = initial ?: load()
