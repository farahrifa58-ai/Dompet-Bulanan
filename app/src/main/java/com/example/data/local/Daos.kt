package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetProfileDao {
    @Query("SELECT * FROM budget_profiles ORDER BY isDefault DESC, id ASC")
    fun getAllProfiles(): Flow<List<BudgetProfileEntity>>

    @Query("SELECT * FROM budget_profiles ORDER BY isDefault DESC, id ASC")
    suspend fun getAllProfilesOnce(): List<BudgetProfileEntity>

    @Query("SELECT * FROM budget_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BudgetProfileEntity?

    @Query("SELECT COUNT(*) FROM budget_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: BudgetProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<BudgetProfileEntity>)

    @Update
    suspend fun updateProfile(profile: BudgetProfileEntity)

    @Query("DELETE FROM budget_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budget_profiles")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(item: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(item: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE profileId = :profileId")
    suspend fun deleteByProfileId(profileId: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isDefault DESC, id ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY isDefault DESC, id ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    fun getAllWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    suspend fun getAllWalletsOnce(): List<WalletEntity>

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: WalletEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallets: List<WalletEntity>)

    @Update
    suspend fun updateWallet(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface RecurringTemplateDao {
    @Query("SELECT * FROM recurring_templates ORDER BY id ASC")
    fun getAllTemplates(): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates ORDER BY id ASC")
    suspend fun getAllTemplatesOnce(): List<RecurringTemplateEntity>

    @Query("SELECT COUNT(*) FROM recurring_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: RecurringTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<RecurringTemplateEntity>)

    @Query("DELETE FROM recurring_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_templates WHERE profileId = :profileId")
    suspend fun deleteByProfileId(profileId: Long)

    @Query("DELETE FROM recurring_templates")
    suspend fun deleteAll()
}

@Dao
interface MonthlyConfigDao {
    @Query("SELECT * FROM monthly_configs ORDER BY yearMonth DESC")
    fun getAllConfigs(): Flow<List<MonthlyConfigEntity>>

    @Query("SELECT * FROM monthly_configs ORDER BY yearMonth DESC")
    suspend fun getAllConfigsOnce(): List<MonthlyConfigEntity>

    @Query("SELECT * FROM monthly_configs WHERE yearMonth = :yearMonth LIMIT 1")
    fun getConfigFlow(yearMonth: String): Flow<MonthlyConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: MonthlyConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(configs: List<MonthlyConfigEntity>)

    @Query("DELETE FROM monthly_configs")
    suspend fun deleteAll()
}

@Dao
interface MonthlyScheduleDao {
    @Query("SELECT * FROM monthly_schedules ORDER BY dueDayOfMonth ASC, id ASC")
    fun getAllSchedules(): Flow<List<MonthlyScheduleEntity>>

    @Query("SELECT * FROM monthly_schedules ORDER BY dueDayOfMonth ASC, id ASC")
    suspend fun getAllSchedulesOnce(): List<MonthlyScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: MonthlyScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<MonthlyScheduleEntity>)

    @Update
    suspend fun updateSchedule(schedule: MonthlyScheduleEntity)

    @Query("DELETE FROM monthly_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM monthly_schedules WHERE profileId = :profileId")
    suspend fun deleteByProfileId(profileId: Long)

    @Query("DELETE FROM monthly_schedules")
    suspend fun deleteAll()
}
