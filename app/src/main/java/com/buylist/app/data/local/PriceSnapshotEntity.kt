package com.buylist.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "price_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = BuyItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["itemId", "recordedAt"]),
    ],
)
data class PriceSnapshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val itemId: Long,
    val priceCents: Long,
    val currency: String = "BRL",
    val recordedAt: Long,
)

@Dao
interface PriceSnapshotDao {
    @Query("SELECT * FROM price_snapshots ORDER BY recordedAt ASC")
    fun observeAll(): Flow<List<PriceSnapshotEntity>>

    @Query("SELECT * FROM price_snapshots WHERE itemId = :itemId ORDER BY recordedAt ASC")
    fun observeForItem(itemId: Long): Flow<List<PriceSnapshotEntity>>

    @Query("SELECT * FROM price_snapshots WHERE itemId = :itemId ORDER BY recordedAt DESC LIMIT 1")
    suspend fun getLatestForItem(itemId: Long): PriceSnapshotEntity?

    @Query("SELECT * FROM price_snapshots ORDER BY recordedAt ASC")
    suspend fun getAllSnapshot(): List<PriceSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: PriceSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<PriceSnapshotEntity>)
}
