package com.buylist.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [BuyItemEntity::class, CategoryEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(BuyListConverters::class)
abstract class BuyListDatabase : RoomDatabase() {
    abstract fun buyItemDao(): BuyItemDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val DATABASE_NAME = "buylist.db"

        fun create(context: Context): BuyListDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BuyListDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
