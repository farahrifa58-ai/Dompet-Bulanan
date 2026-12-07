package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettings
import com.example.data.local.WalletEntity
import com.example.domain.BalanceCalculator
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class FinanceRepository(
    private val db: AppDatabase,
    private val prefs: PreferencesManager
) {
    private val budgetProfileDao = db.budgetProfileDao()
    private val transactionDao = db.transactionDao()
    private val categoryDao = db.categoryDao()
    private val walletDao = db.walletDao()
    private val templateDao = db.recurringTemplateDao()
    private val monthlyConfigDao = db.monthlyConfigDao()
    private val monthlyScheduleDao = db.monthlyScheduleDao()

    val allBudgetProfiles: Flow<List<BudgetProfileEntity>> = budgetProfileDao.getAllProfiles()
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    val allWallets: Flow<List<WalletEntity>> = walletDao.getAllWallets()
    val allTemplates: Flow<List<RecurringTemplateEntity>> = templateDao.getAllTemplates()
    val allMonthlyConfigs: Flow<List<MonthlyConfigEntity>> = monthlyConfigDao.getAllConfigs()
    val allMonthlySchedules: Flow<List<MonthlyScheduleEntity>> = monthlyScheduleDao.getAllSchedules()
    val userSettings: Flow<UserSettings> = prefs.userSettingsFlow

    suspend fun seedDefaultsIfNeeded() {
        val snapshotSettings = prefs.getSnapshot()
        val legacySynced = prefs.isLegacyProfileSynced()

        db.withTransaction {
            if (budgetProfileDao.count() == 0) {
                budgetProfileDao.insertProfile(
                    BudgetProfileEntity(
                        id = 1L,
                        name = "Keuangan Bulanan A",
                        yearMonth = "",
                        initialBalance = snapshotSettings.defaultInitialBalance,
                        monthlyLimit = snapshotSettings.defaultMonthlyLimit,
                        colorHex = 0xFF0D9488,
                        isDefault = true
                    )
                )
            } else if (!legacySynced) {
                val p1 = budgetProfileDao.getById(1L)
                if (p1 != null && p1.initialBalance == 0L && p1.monthlyLimit == 3_000_000L) {
                    val cal = Calendar.getInstance()
                    val configs = monthlyConfigDao.getAllConfigsOnce()
                    val migratedInitial = if (configs.isNotEmpty()) {
                        BalanceCalculator.computeMonthOpeningBalance(
                            year = cal.get(Calendar.YEAR),
                            monthZeroBased = cal.get(Calendar.MONTH),
                            transactions = emptyList(),
                            monthlyConfigs = configs,
                            defaultInitialBalance = snapshotSettings.defaultInitialBalance
                        )
                    } else {
                        snapshotSettings.defaultInitialBalance
                    }
                    val migratedLimit = if (configs.isNotEmpty()) {
                        BalanceCalculator.resolveMonthlyLimit(
                            year = cal.get(Calendar.YEAR),
                            monthZeroBased = cal.get(Calendar.MONTH),
                            monthlyConfigs = configs,
                            defaultMonthlyLimit = snapshotSettings.defaultMonthlyLimit
                        )
                    } else {
                        snapshotSettings.defaultMonthlyLimit
                    }
                    if (migratedInitial != p1.initialBalance || migratedLimit != p1.monthlyLimit) {
                        budgetProfileDao.updateProfile(
                            p1.copy(
                                initialBalance = migratedInitial,
                                monthlyLimit = migratedLimit
                            )
                        )
                    }
                }
            }

            if (categoryDao.count() == 0) {
                categoryDao.insertAll(defaultCategories())
            }
            if (walletDao.count() == 0) {
                walletDao.insertAll(defaultWallets())
            }
            if (templateDao.count() == 0) {
                val cats = categoryDao.getAllCategoriesOnce()
                val wallets = walletDao.getAllWalletsOnce()
                val billsCategory = cats.firstOrNull { it.name == "Tagihan & Listrik" } ?: cats.first()
                val bankWallet = wallets.firstOrNull { it.name == "Rekening Bank" } ?: wallets.first()
                val ewallet = wallets.firstOrNull { it.name == "E-Wallet/QRIS" } ?: wallets.first()

                templateDao.insertAll(
                    listOf(
                        RecurringTemplateEntity(
                            title = "Listrik PLN",
                            amount = 250_000L,
                            categoryId = billsCategory.id,
                            categoryName = billsCategory.name,
                            walletId = bankWallet.id,
                            walletName = bankWallet.name,
                            note = "Tagihan listrik bulanan PLN",
                            dayOfMonth = 5,
                            profileId = 1L
                        ),
                        RecurringTemplateEntity(
                            title = "Internet WiFi",
                            amount = 350_000L,
                            categoryId = billsCategory.id,
                            categoryName = billsCategory.name,
                            walletId = bankWallet.id,
                            walletName = bankWallet.name,
                            note = "Tagihan internet rumah bulanan",
                            dayOfMonth = 10,
                            profileId = 1L
                        ),
                        RecurringTemplateEntity(
                            title = "Cicilan",
                            amount = 750_000L,
                            categoryId = billsCategory.id,
                            categoryName = billsCategory.name,
                            walletId = bankWallet.id,
                            walletName = bankWallet.name,
                            note = "Pembayaran cicilan bulanan",
                            dayOfMonth = 15,
                            profileId = 1L
                        ),
                        RecurringTemplateEntity(
                            title = "BPJS Kesehatan",
                            amount = 150_000L,
                            categoryId = billsCategory.id,
                            categoryName = billsCategory.name,
                            walletId = ewallet.id,
                            walletName = ewallet.name,
                            note = "Iuran BPJS Kesehatan bulanan",
                            dayOfMonth = 10,
                            profileId = 1L
                        )
                    )
                )
            }
        }
        if (!legacySynced) {
            prefs.markLegacyProfileSynced()
        }
    }

    suspend fun insertBudgetProfile(profile: BudgetProfileEntity): Long {
        return budgetProfileDao.insertProfile(profile)
    }

    suspend fun updateBudgetProfile(profile: BudgetProfileEntity) {
        budgetProfileDao.updateProfile(profile)
        if (profile.isDefault) {
            val ym = Formatters.currentYearMonthKey()
            monthlyConfigDao.upsertConfig(
                MonthlyConfigEntity(
                    yearMonth = ym,
                    initialBalance = profile.initialBalance,
                    monthlyLimit = profile.monthlyLimit
                )
            )
            prefs.setDefaultTargets(profile.initialBalance, profile.monthlyLimit)
        }
    }

    suspend fun deleteBudgetProfileAndData(profileId: Long) {
        db.withTransaction {
            transactionDao.deleteByProfileId(profileId)
            monthlyScheduleDao.deleteByProfileId(profileId)
            templateDao.deleteByProfileId(profileId)
            budgetProfileDao.deleteById(profileId)
        }
    }

    suspend fun setActiveProfileId(profileId: Long) = prefs.setActiveProfileId(profileId)

    suspend fun getTransactionById(id: Long): TransactionEntity? {
        return transactionDao.getById(id)
    }

    suspend fun addTransaction(transaction: TransactionEntity): Long {
        return transactionDao.insertTransaction(transaction)
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        transactionDao.updateTransaction(transaction)
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun addCategory(
        name: String,
        type: TransactionType,
        iconKey: String = "category",
        colorHex: Long = 0xFF0D9488
    ): Long {
        return categoryDao.insertCategory(
            CategoryEntity(
                name = name.trim(),
                type = type,
                iconKey = iconKey,
                colorHex = colorHex,
                isDefault = false
            )
        )
    }

    suspend fun addRecurringTemplate(template: RecurringTemplateEntity): Long {
        return templateDao.insertTemplate(template)
    }

    suspend fun deleteRecurringTemplate(id: Long) {
        templateDao.deleteById(id)
    }

    suspend fun upsertMonthlySchedule(schedule: MonthlyScheduleEntity): Long {
        return monthlyScheduleDao.insertSchedule(schedule)
    }

    suspend fun updateMonthlySchedule(schedule: MonthlyScheduleEntity) {
        monthlyScheduleDao.updateSchedule(schedule)
    }

    suspend fun deleteMonthlySchedule(id: Long) {
        monthlyScheduleDao.deleteById(id)
    }

    suspend fun getAllSchedulesOnce(): List<MonthlyScheduleEntity> {
        return monthlyScheduleDao.getAllSchedulesOnce()
    }

    suspend fun saveProfileTargets(profileId: Long, initialBalance: Long, monthlyLimit: Long) {
        val profile = budgetProfileDao.getById(profileId)
        if (profile != null) {
            budgetProfileDao.updateProfile(
                profile.copy(
                    initialBalance = initialBalance,
                    monthlyLimit = monthlyLimit
                )
            )
        }
        if (profile?.isDefault == true || profileId == 1L) {
            val ym = Formatters.currentYearMonthKey()
            saveMonthlyConfig(ym, initialBalance, monthlyLimit)
        }
    }

    suspend fun saveMonthlyConfig(yearMonth: String, initialBalance: Long, monthlyLimit: Long) {
        monthlyConfigDao.upsertConfig(
            MonthlyConfigEntity(
                yearMonth = yearMonth,
                initialBalance = initialBalance,
                monthlyLimit = monthlyLimit
            )
        )
        if (yearMonth == Formatters.currentYearMonthKey()) {
            prefs.setDefaultTargets(initialBalance, monthlyLimit)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) = prefs.setDarkMode(enabled)

    suspend fun setManagementMode(mode: ManagementMode) = prefs.setManagementMode(mode)

    suspend fun completeOnboarding(
        mode: ManagementMode,
        initialBalance: Long,
        monthlyLimit: Long
    ) {
        prefs.completeOnboarding(mode, initialBalance, monthlyLimit)
        monthlyConfigDao.upsertConfig(
            MonthlyConfigEntity(
                yearMonth = Formatters.currentYearMonthKey(),
                initialBalance = initialBalance,
                monthlyLimit = monthlyLimit
            )
        )
        val p1 = budgetProfileDao.getById(1L)
        if (p1 != null) {
            budgetProfileDao.updateProfile(
                p1.copy(initialBalance = initialBalance, monthlyLimit = monthlyLimit)
            )
        }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        prefs.setReminder(enabled, hour, minute)
    }

    suspend fun setAppSound(soundKey: String) = prefs.setAppSound(soundKey)

    suspend fun setSystemSound(uri: String, title: String) = prefs.setSystemSound(uri, title)

    suspend fun setGoogleAccount(email: String?, displayName: String?) {
        prefs.setGoogleAccount(email, displayName)
    }

    suspend fun setLastDriveBackupMillis(millis: Long) {
        prefs.setLastDriveBackupMillis(millis)
    }

    suspend fun getSettingsSnapshot(): UserSettings = prefs.getSnapshot()

    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) {
        prefs.setAutoCloudBackupEnabled(enabled)
    }

    suspend fun setPendingAutoCloudBackup(pending: Boolean) {
        prefs.setPendingAutoCloudBackup(pending)
    }

    suspend fun exportSnapshotData(): BackupSnapshotData {
        return BackupSnapshotData(
            settings = prefs.getSnapshot(),
            transactions = transactionDao.getAllTransactionsOnce(),
            categories = categoryDao.getAllCategoriesOnce(),
            wallets = walletDao.getAllWalletsOnce(),
            templates = templateDao.getAllTemplatesOnce(),
            monthlyConfigs = monthlyConfigDao.getAllConfigsOnce(),
            monthlySchedules = monthlyScheduleDao.getAllSchedulesOnce(),
            budgetProfiles = budgetProfileDao.getAllProfilesOnce()
        )
    }

    suspend fun restoreFromBackup(data: BackupSnapshotData) {
        val restoredProfiles = data.budgetProfiles.ifEmpty {
            listOf(
                BudgetProfileEntity(
                    id = 1L,
                    name = "Keuangan Bulanan A",
                    yearMonth = "",
                    initialBalance = data.settings.defaultInitialBalance,
                    monthlyLimit = data.settings.defaultMonthlyLimit,
                    colorHex = 0xFF0D9488,
                    isDefault = true
                )
            )
        }
        db.withTransaction {
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            walletDao.deleteAll()
            templateDao.deleteAll()
            monthlyConfigDao.deleteAll()
            monthlyScheduleDao.deleteAll()
            budgetProfileDao.deleteAll()

            budgetProfileDao.insertAll(restoredProfiles)
            val catsToInsert = data.categories.ifEmpty { defaultCategories() }
            val walletsToInsert = data.wallets.ifEmpty { defaultWallets() }
            categoryDao.insertAll(catsToInsert)
            walletDao.insertAll(walletsToInsert)
            if (data.templates.isNotEmpty()) {
                templateDao.insertAll(data.templates)
            }
            if (data.monthlyConfigs.isNotEmpty()) {
                monthlyConfigDao.insertAll(data.monthlyConfigs)
            }
            if (data.monthlySchedules.isNotEmpty()) {
                monthlyScheduleDao.insertAll(data.monthlySchedules)
            }
            if (data.transactions.isNotEmpty()) {
                transactionDao.insertAll(data.transactions)
            }
        }
        prefs.setManagementMode(data.settings.managementMode)
        prefs.setDefaultTargets(
            data.settings.defaultInitialBalance,
            data.settings.defaultMonthlyLimit
        )
        prefs.setDarkMode(data.settings.isDarkMode)
        val defaultProf = restoredProfiles.firstOrNull { it.isDefault } ?: restoredProfiles.first()
        prefs.setActiveProfileId(defaultProf.id)
    }

    companion object {
        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Makan & Minum", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFF0D9488, isDefault = true),
            CategoryEntity(name = "Transportasi", type = TransactionType.EXPENSE, iconKey = "directions_car", colorHex = 0xFF0284C7, isDefault = true),
            CategoryEntity(name = "Belanja Harian", type = TransactionType.EXPENSE, iconKey = "shopping_bag", colorHex = 0xFFF59E0B, isDefault = true),
            CategoryEntity(name = "Tagihan & Listrik", type = TransactionType.EXPENSE, iconKey = "bolt", colorHex = 0xFF8B5CF6, isDefault = true),
            CategoryEntity(name = "Kesehatan", type = TransactionType.EXPENSE, iconKey = "medical_services", colorHex = 0xFFE11D48, isDefault = true),
            CategoryEntity(name = "Hiburan", type = TransactionType.EXPENSE, iconKey = "movie", colorHex = 0xFFEC4899, isDefault = true),
            CategoryEntity(name = "Lainnya", type = TransactionType.EXPENSE, iconKey = "more_horiz", colorHex = 0xFF64748B, isDefault = true),
            CategoryEntity(name = "Gaji", type = TransactionType.INCOME, iconKey = "payments", colorHex = 0xFF0D9488, isDefault = true),
            CategoryEntity(name = "Bonus", type = TransactionType.INCOME, iconKey = "card_giftcard", colorHex = 0xFF10B981, isDefault = true),
            CategoryEntity(name = "Usaha/Freelance", type = TransactionType.INCOME, iconKey = "work", colorHex = 0xFF0284C7, isDefault = true),
            CategoryEntity(name = "Investasi", type = TransactionType.INCOME, iconKey = "trending_up", colorHex = 0xFF6366F1, isDefault = true),
            CategoryEntity(name = "Lainnya", type = TransactionType.INCOME, iconKey = "more_horiz", colorHex = 0xFF64748B, isDefault = true)
        )

        fun defaultWallets(): List<WalletEntity> = listOf(
            WalletEntity(name = "Dompet Tunai", iconKey = "wallet", initialBalance = 0L, isDefault = true),
            WalletEntity(name = "Rekening Bank", iconKey = "account_balance", initialBalance = 0L, isDefault = true),
            WalletEntity(name = "E-Wallet/QRIS", iconKey = "qr_code_2", initialBalance = 0L, isDefault = true)
        )
    }
}

data class BackupSnapshotData(
    val settings: UserSettings,
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val wallets: List<WalletEntity>,
    val templates: List<RecurringTemplateEntity>,
    val monthlyConfigs: List<MonthlyConfigEntity>,
    val monthlySchedules: List<MonthlyScheduleEntity> = emptyList(),
    val budgetProfiles: List<BudgetProfileEntity> = emptyList()
)
