package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        RentalMonitorEntity::class,
        CashTransactionEntity::class,
        ArchiveEntryEntity::class,
        KasbonEntity::class,
        SyncEventEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AlifiaDatabase : RoomDatabase() {
    abstract fun alifiaDao(): AlifiaDao

    companion object {
        @Volatile
        private var INSTANCE: AlifiaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN addonIngredientProductId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN addonCostPrice INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN totalSoldQty INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE rental_monitors ADD COLUMN totalSessions INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rental_monitors ADD COLUMN totalRevenue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rental_monitors ADD COLUMN warnedFiveMin INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rental_monitors ADD COLUMN notifiedTimeUp INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE cash_transactions ADD COLUMN costAmount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cash_transactions ADD COLUMN monitorId INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kasbon_entries` (
                        `id` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `costAmount` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `settledAtMillis` INTEGER NOT NULL,
                        `settledMethod` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_events` (
                        `eventId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `synced` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AlifiaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlifiaDatabase::class.java,
                    "alifia_station_v12.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
