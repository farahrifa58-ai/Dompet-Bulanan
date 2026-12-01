package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.TransactionType

@Entity(tableName = "budget_profiles")
data class BudgetProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val yearMonth: String = "",
    val initialBalance: Long = 0L,
    val monthlyLimit: Long = 3_000_000L,
    val colorHex: Long = 0xFF0D9488,
    val isDefault: Boolean = false
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val amount: Long,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val walletName: String,
    val timestampMillis: Long,
    val note: String,
    val receiptImagePath: String? = null,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false
)

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String,
    val initialBalance: Long = 0L,
    val isDefault: Boolean = false
)

@Entity(tableName = "recurring_templates")
data class RecurringTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amount: Long,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val walletName: String,
    val note: String,
    val dayOfMonth: Int = 1,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L
)

@Entity(tableName = "monthly_configs")
data class MonthlyConfigEntity(
    @PrimaryKey val yearMonth: String,
    val initialBalance: Long,
    val monthlyLimit: Long
)

@Entity(tableName = "monthly_schedules")
data class MonthlyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val dueDayOfMonth: Int,
    val estimatedAmount: Long,
    val categoryId: Long,
    val categoryName: String,
    val walletId: Long,
    val walletName: String,
    val note: String = "",
    val isActive: Boolean = true,
    val lastPaidYearMonth: String? = null,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L
)
