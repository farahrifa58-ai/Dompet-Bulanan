package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BudgetProfileEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        WalletEntity::class,
        RecurringTemplateEntity::class,
        MonthlyConfigEntity::class,
        MonthlyScheduleEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun budgetProfileDao(): BudgetProfileDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun walletDao(): WalletDao
    abstract fun recurringTemplateDao(): RecurringTemplateDao
    abstract fun monthlyConfigDao(): MonthlyConfigDao
    abstract fun monthlyScheduleDao(): MonthlyScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monthly_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `estimatedAmount` INTEGER NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `walletName` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastPaidYearMonth` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptImagePath TEXT DEFAULT NULL")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budget_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `yearMonth` TEXT NOT NULL,
                        `initialBalance` INTEGER NOT NULL,
                        `monthlyLimit` INTEGER NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `budget_profiles` (`id`, `name`, `yearMonth`, `initialBalance`, `monthlyLimit`, `colorHex`, `isDefault`)
                    VALUES (1, 'Keuangan Bulanan A', '', 0, 3000000, 4279080072, 1)
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `recurring_templates` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `monthly_schedules` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "atur_uang_bulanan.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
