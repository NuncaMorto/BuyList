package com.buylist.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.RecurrenceMode

@Entity(
    tableName = "buy_items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["status", "priorityRank"]),
        Index(value = ["categoryId"]),
        Index(value = ["status", "kind", "nextDueAt"]),
    ],
)
data class BuyItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val url: String,
    val storeName: String,
    val imageUrl: String?,
    val priceCents: Long?,
    val targetPriceCents: Long? = null,
    val currency: String = "BRL",
    @ColumnInfo(defaultValue = "1")
    val quantity: Int = 1,
    val kind: ItemKind,
    val categoryId: Long?,
    val priorityRank: Int,
    val status: ItemStatus = ItemStatus.ACTIVE,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val recurrenceIntervalDays: Int? = null,
    val lastBoughtAt: Long? = null,
    val nextDueAt: Long? = null,
    val notes: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isOutOfStock: Boolean = false,
    val lastCheckedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
