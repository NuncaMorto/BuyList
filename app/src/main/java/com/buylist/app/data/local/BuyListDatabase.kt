package com.buylist.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BuyItemEntity::class, CategoryEntity::class, PriceSnapshotEntity::class],
    version = 4,
    exportSchema = false,
)
@TypeConverters(BuyListConverters::class)
abstract class BuyListDatabase : RoomDatabase() {
    abstract fun buyItemDao(): BuyItemDao
    abstract fun categoryDao(): CategoryDao
    abstract fun priceSnapshotDao(): PriceSnapshotDao

    companion object {
        const val DATABASE_NAME = "buylist.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE buy_items ADD COLUMN quantity INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE buy_items ADD COLUMN targetPriceCents INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `itemId` INTEGER NOT NULL,
                        `priceCents` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `recordedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`itemId`) REFERENCES `buy_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_price_snapshots_itemId_recordedAt` ON `price_snapshots` (`itemId`, `recordedAt`)",
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE buy_items ADD COLUMN isOutOfStock INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE buy_items ADD COLUMN lastCheckedAt INTEGER")
            }
        }

        fun create(context: Context): BuyListDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BuyListDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
