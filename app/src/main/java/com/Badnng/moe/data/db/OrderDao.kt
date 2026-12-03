package com.Badnng.moe.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Insert
    suspend fun insert(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(order: OrderEntity)

    @Update
    suspend fun update(order: OrderEntity)

    @Delete
    suspend fun delete(order: OrderEntity)

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getOrderById(id: String): OrderEntity?

    @Query("SELECT * FROM orders WHERE id = :id")
    fun observeOrderById(id: String): Flow<OrderEntity?>

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun getAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE isCompleted = 0 ORDER BY createdAt DESC")
    fun getIncompleteOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE isCompleted = 1 ORDER BY completedAt DESC")
    fun getCompletedOrders(): Flow<List<OrderEntity>>

    @Query("SELECT takeoutCode FROM orders WHERE fullText = :fullText AND takeoutCode != ''")
    suspend fun getRecognizedCodesByText(fullText: String): List<String>

    @Query("UPDATE orders SET isCompleted = 1, completedAt = :completedTime WHERE id = :orderId")
    suspend fun markAsCompleted(orderId: String, completedTime: Long)

    @Query("DELETE FROM orders WHERE isCompleted = 1")
    suspend fun deleteCompletedOrders()

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    suspend fun getAllOrdersList(): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE groupId = :groupId ORDER BY createdAt DESC")
    suspend fun getOrdersInGroup(groupId: Long): List<OrderEntity>

    @Query("UPDATE orders SET groupId = NULL WHERE groupId = :groupId")
    suspend fun detachGroupMembers(groupId: Long)

    @Query("UPDATE orders SET groupId = :groupId WHERE id = :orderId")
    suspend fun updateOrderGroup(orderId: String, groupId: Long?)

    @Query("UPDATE orders SET pickupLocation = :pickupLocation, rawPickupLocation = :rawPickupLocation WHERE id = :orderId")
    suspend fun updateOrderPickupLocation(
        orderId: String,
        pickupLocation: String?,
        rawPickupLocation: String?,
    )
}
