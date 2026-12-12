package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HistoryEntity::class,
        LabelArchiveEntity::class,
        HistoryGroupEntity::class,
        HistoryGroupItemEntity::class,
        UserCategoryOverrideEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun labelArchiveDao(): LabelArchiveDao
    abstract fun historyGroupDao(): HistoryGroupDao
    abstract fun userCategoryOverrideDao(): UserCategoryOverrideDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `label_archive` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `normalizedKey` TEXT NOT NULL,
                        `displayLabel` TEXT NOT NULL,
                        `assignedIconKey` TEXT NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `lastCanonicalAmount` TEXT NOT NULL,
                        `lastDetailNote` TEXT NOT NULL,
                        `firstUsedAtMillis` INTEGER NOT NULL,
                        `lastUsedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_label_archive_normalizedKey` ON `label_archive` (`normalizedKey`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `calculation_history` ADD COLUMN `deletedAtMillis` INTEGER DEFAULT NULL"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `history_groups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `deletedAtMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_history_groups_uuid` ON `history_groups` (`uuid`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `history_group_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `groupUuid` TEXT NOT NULL,
                        `historyUuid` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        `removedAtMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_history_group_items_groupUuid_historyUuid` ON `history_group_items` (`groupUuid`, `historyUuid`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_history_group_items_groupUuid` ON `history_group_items` (`groupUuid`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_history_group_items_historyUuid` ON `history_group_items` (`historyUuid`)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_category_overrides` (
                        `normalizedNote` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedNote`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_calculation_history_deletedAtMillis_createdAtMillis_id` ON `calculation_history` (`deletedAtMillis`, `createdAtMillis`, `id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_calculation_history_createdAtMillis_id` ON `calculation_history` (`createdAtMillis`, `id`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notlu_hesap_ledger.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
