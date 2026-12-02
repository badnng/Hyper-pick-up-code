package com.Badnng.moe.data.repository

/**
 * 订单组「全部完成」的两次 DAO 写入序列：先写组、再写组内成员，且共用同一个完成时间。
 *
 * 调用方负责取消保护（NonCancellable）：页面退出时只应取消等待，不能在两次写入之间
 * 把协程掐断，否则组已完成、成员仍未完成，就是半写状态。
 */
internal suspend fun writeGroupCompletion(
    groupId: Long,
    completedAt: Long,
    markGroupCompleted: suspend (Long, Long) -> Unit,
    markAllOrdersCompleted: suspend (Long, Long) -> Unit,
) {
    markGroupCompleted(groupId, completedAt)
    markAllOrdersCompleted(groupId, completedAt)
}
