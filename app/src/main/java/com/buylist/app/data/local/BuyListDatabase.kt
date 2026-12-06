package com.buylist.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BuyItemEntity::class, CategoryEntity::class],
    version = 2,
    exportSchema = false,
)
@TypeConverters(BuyListConverters::class)
abstract class BuyListDatabase : RoomDatabase() {
    abstract fun buyItemDao(): BuyItemDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val DATABASE_NAME = "buylist.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE buy_items ADD COLUMN quantity INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun create(context: Context): BuyListDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BuyListDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
