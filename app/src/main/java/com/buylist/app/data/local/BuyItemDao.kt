package com.buylist.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BuyItemDao {
    @Query("SELECT * FROM buy_items WHERE status = 'ACTIVE' ORDER BY priorityRank ASC, createdAt DESC")
    fun observeActiveQueue(): Flow<List<BuyItemEntity>>

    @Query(
        """
        SELECT * FROM buy_items
        WHERE status = 'BOUGHT' AND kind = 'RECURRING'
        ORDER BY CASE WHEN nextDueAt IS NULL THEN 1 ELSE 0 END, nextDueAt ASC, updatedAt DESC
        """,
    )
    fun observeBoughtRecurring(): Flow<List<BuyItemEntity>>

    @Query("SELECT * FROM buy_items WHERE status = 'BOUGHT' AND kind != 'RECURRING' ORDER BY lastBoughtAt DESC, updatedAt DESC")
    fun observeBoughtHistory(): Flow<List<BuyItemEntity>>

    @Query("SELECT * FROM buy_items WHERE status = 'ARCHIVED' ORDER BY updatedAt DESC")
    fun observeArchivedItems(): Flow<List<BuyItemEntity>>

    @Query("SELECT * FROM buy_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BuyItemEntity?

    @Query("SELECT MAX(priorityRank) FROM buy_items WHERE status = 'ACTIVE'")
    suspend fun getMaxPriorityRank(): Int?

    @Query("SELECT MIN(priorityRank) FROM buy_items WHERE status = 'ACTIVE'")
    suspend fun getMinPriorityRank(): Int?

    @Query("SELECT * FROM buy_items WHERE status = 'BOUGHT' AND kind = 'RECURRING'")
    suspend fun getBoughtRecurringSnapshot(): List<BuyItemEntity>

    @Upsert
    suspend fun upsert(item: BuyItemEntity): Long

    @Update
    suspend fun update(item: BuyItemEntity)

    @Query("DELETE FROM buy_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE buy_items SET priorityRank = :rank WHERE id = :id")
    suspend fun updatePriorityRank(id: Long, rank: Int)

    @Transaction
    suspend fun reorderItems(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            updatePriorityRank(id = id, rank = index)
        }
    }
}
