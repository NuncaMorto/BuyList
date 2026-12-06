package com.buylist.app.data.local

import androidx.room.TypeConverter
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.RecurrenceMode

class BuyListConverters {
    @TypeConverter
    fun fromItemKind(value: ItemKind): String = value.name

    @TypeConverter
    fun toItemKind(value: String): ItemKind =
        runCatching { ItemKind.valueOf(value) }.getOrDefault(ItemKind.NEED)

    @TypeConverter
    fun fromItemStatus(value: ItemStatus): String = value.name

    @TypeConverter
    fun toItemStatus(value: String): ItemStatus =
        runCatching { ItemStatus.valueOf(value) }.getOrDefault(ItemStatus.ACTIVE)

    @TypeConverter
    fun fromRecurrenceMode(value: RecurrenceMode): String = value.name

    @TypeConverter
    fun toRecurrenceMode(value: String): RecurrenceMode =
        runCatching { RecurrenceMode.valueOf(value) }.getOrDefault(RecurrenceMode.NONE)
}
