package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupSerializer
import com.example.backup.CloudSignInAttempt
import com.example.backup.FirebaseCloudBackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ReceiptImageStorage
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettings
import com.example.data.local.WalletEntity
import com.example.data.repository.FinanceRepository
import com.example.domain.AppNotificationSound
import com.example.domain.BackupPreview
import com.example.domain.BalanceCalculator
import com.example.domain.BudgetAlertLevel
import com.example.domain.BudgetAlertState
import com.example.domain.CategoryBreakdown
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.PeriodFilterType
import com.example.domain.PeriodSummary
import com.example.domain.TransactionType
import com.example.domain.WalletSummary
import com.example.export.PdfExporter
import com.example.export.XlsxExporter
import com.example.notification.DailyReminderReceiver
import com.example.notification.DailyReminderScheduler
import com.example.notification.NotificationSoundHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

data class FilterState(
    val periodType: PeriodFilterType = PeriodFilterType.MONTHLY,
    val specificDateMillis: Long = System.currentTimeMillis(),
    val rangeStartMillis: Long = System.currentTimeMillis() - 6L * 86_400_000L,
    val rangeEndMillis: Long = System.currentTimeMillis(),
    val selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val selectedMonthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH),
    val selectedCategoryName: String? = null,
    val selectedWalletId: Long? = null,
    val selectedProfileId: Long? = null,
    val searchQuery: String = ""
)

enum class ExportKind {
    EXCEL,
    PDF
}

data class ExportOutput(
    val file: File,
    val kind: ExportKind,
    val mimeType: String,
    val displayName: String
)

enum class PendingCloudAction {
    BACKUP,
    RESTORE
}

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val budgetProfiles: List<BudgetProfileEntity> = emptyList(),
    val activeProfile: BudgetProfileEntity? = null,
    val categories: List<CategoryEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val templates: List<RecurringTemplateEntity> = emptyList(),
    val homeTemplates: List<RecurringTemplateEntity> = emptyList(),
    val monthlySchedules: List<MonthlyScheduleEntity> = emptyList(),
    val homeMonthlySchedules: List<MonthlyScheduleEntity> = emptyList(),
    val walletSummaries: List<WalletSummary> = emptyList(),
    val homeSummary: PeriodSummary = emptyPeriodSummary(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val todayTransactions: List<TransactionEntity> = emptyList(),
    val todayExpense: Long = 0L,
    val todayIncome: Long = 0L,
    val filterState: FilterState = FilterState(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val filteredSummary: PeriodSummary = emptyPeriodSummary(),
    val categoryBreakdown: List<CategoryBreakdown> = emptyList(),
    val backupPreview: BackupPreview? = null,
    val latestExport: ExportOutput? = null,
    val pendingCloudAction: PendingCloudAction? = null,
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

private fun emptyPeriodSummary() = PeriodSummary(
    periodLabel = Formatters.formatMonthYear(
        Calendar.getInstance().get(Calendar.YEAR),
        Calendar.getInstance().get(Calendar.MONTH)
    ),
    totalIncome = 0L,
    totalExpense = 0L,
    initialBalance = 0L,
    monthlyLimit = 3_000_000L,
    remainingBalance = 0L,
    remainingBudget = 3_000_000L,
    safeDailyAllowance = 0L,
    daysRemaining = 1,
    usagePercentage = 0f,
    alertState = BudgetAlertState(BudgetAlertLevel.SAFE, 0, 3_000_000L, 0L)
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PreferencesManager(application)
    private val db = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(db, prefs)
    private val cloudBackup = FirebaseCloudBackupManager(application)

    private val filterFlow = MutableStateFlow(FilterState())
    private val transientFlow = MutableStateFlow(TransientState())
    private val autoBackupMutex = Mutex()
    private var autoBackupJob: Job? = null

    private data class TransientState(
        val backupPreview: BackupPreview? = null,
        val latestExport: ExportOutput? = null,
        val pendingCloudAction: PendingCloudAction? = null,
        val isBusy: Boolean = false,
        val snackbarMessage: String? = null
    )

    init {
        viewModelScope.launch {
            repository.seedDefaultsIfNeeded()
            DailyReminderScheduler.rescheduleAllActiveAlarms(getApplication())
            val currentCloudUser = cloudBackup.currentAccountInfo()
            if (currentCloudUser != null) {
                repository.setGoogleAccount(currentCloudUser.email, currentCloudUser.displayName)
                val initialSettings = repository.getSettingsSnapshot()
                if (initialSettings.autoCloudBackupEnabled &&
                    initialSettings.hasPendingCloudBackup &&
                    initialSettings.lastDriveBackupMillis != null
                ) {
                    scheduleAutoCloudBackup()
                }
            } else {
                repository.setGoogleAccount(null, null)
            }
        }
    }

    private val coreDataFlow = combine(
        repository.allTransactions,
        repository.allCategories,
        repository.allWallets,
        repository.allTemplates,
        repository.allMonthlyConfigs,
        repository.allMonthlySchedules,
        repository.allBudgetProfiles
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreDataBundle(
            transactions = arr[0] as List<TransactionEntity>,
            categories = arr[1] as List<CategoryEntity>,
            wallets = arr[2] as List<WalletEntity>,
            templates = arr[3] as List<RecurringTemplateEntity>,
            monthlyConfigs = arr[4] as List<MonthlyConfigEntity>,
            monthlySchedules = arr[5] as List<MonthlyScheduleEntity>,
            budgetProfiles = arr[6] as List<BudgetProfileEntity>
        )
    }

    private data class CoreDataBundle(
        val transactions: List<TransactionEntity>,
        val categories: List<CategoryEntity>,
        val wallets: List<WalletEntity>,
        val templates: List<RecurringTemplateEntity>,
        val monthlyConfigs: List<MonthlyConfigEntity>,
        val monthlySchedules: List<MonthlyScheduleEntity>,
        val budgetProfiles: List<BudgetProfileEntity>
    )

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        repository.userSettings,
        filterFlow,
        transientFlow
    ) { core, settings, filter, transient ->
        val transactions = core.transactions
        val categories = core.categories
        val wallets = core.wallets
        val templates = core.templates
        val monthlyConfigs = core.monthlyConfigs
        val monthlySchedules = core.monthlySchedules
        val profiles = core.budgetProfiles

        val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: profiles.firstOrNull()
        val activeProfileId = activeProfile?.id ?: 1L
        val homeProfileTx = transactions.filter { it.profileId == activeProfileId }

        val nowCal = Calendar.getInstance()
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH)
        val (curStart, curEnd) = Formatters.monthRangeMillis(curYear, curMonth)
        val curInitial = if (activeProfile != null) {
            BalanceCalculator.computeProfileMonthOpeningBalance(
                profile = activeProfile,
                year = curYear,
                monthZeroBased = curMonth,
                allTransactions = transactions,
                monthlyConfigs = monthlyConfigs
            )
        } else {
            BalanceCalculator.computeMonthOpeningBalance(
                year = curYear,
                monthZeroBased = curMonth,
                transactions = homeProfileTx,
                monthlyConfigs = monthlyConfigs,
                defaultInitialBalance = settings.defaultInitialBalance
            )
        }
        val curLimit = if (activeProfile != null) {
            BalanceCalculator.resolveProfileMonthlyLimit(
                profile = activeProfile,
                year = curYear,
                monthZeroBased = curMonth,
                monthlyConfigs = monthlyConfigs
            )
        } else {
            BalanceCalculator.resolveMonthlyLimit(
                year = curYear,
                monthZeroBased = curMonth,
                monthlyConfigs = monthlyConfigs,
                defaultMonthlyLimit = settings.defaultMonthlyLimit
            )
        }

        val curMonthTx = homeProfileTx.filter { it.timestampMillis in curStart..curEnd }
        val homeSummary = buildSummary(
            label = Formatters.formatMonthYear(curYear, curMonth),
            txs = curMonthTx,
            initialBalance = curInitial,
            monthlyLimit = curLimit,
            year = curYear,
            monthZeroBased = curMonth,
            mode = settings.managementMode
        )

        val todayStart = Formatters.startOfDayMillis(nowCal.timeInMillis)
        val todayEnd = Formatters.endOfDayMillis(nowCal.timeInMillis)
        val todayTx = homeProfileTx.filter { it.timestampMillis in todayStart..todayEnd }
        val todayIncome = todayTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val todayExpense = todayTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        val walletSummaries = wallets.map { w ->
            val wTx = homeProfileTx.filter { it.walletId == w.id }
            WalletSummary(
                walletId = w.id,
                walletName = w.name,
                iconKey = w.iconKey,
                initialBalance = w.initialBalance,
                totalIncome = wTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                totalExpense = wTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }

        val homeTemplates = templates.filter { it.profileId == activeProfileId }
        val homeSchedules = monthlySchedules.filter { it.profileId == activeProfileId }

        val selectedFilterProfile = filter.selectedProfileId?.let { pid ->
            profiles.firstOrNull { it.id == pid }
        }
        val profileScopedTx = if (selectedFilterProfile != null) {
            transactions.filter { it.profileId == selectedFilterProfile.id }
        } else {
            transactions
        }

        val (periodStart, periodEnd, periodLabel) = resolvePeriodBounds(filter)
        val periodStartCal = Calendar.getInstance().apply { timeInMillis = periodStart }
        val pYear = if (filter.periodType == PeriodFilterType.MONTHLY) filter.selectedYear else periodStartCal.get(Calendar.YEAR)
        val pMonth = if (filter.periodType == PeriodFilterType.MONTHLY) filter.selectedMonthZeroBased else periodStartCal.get(Calendar.MONTH)
        val monthOpening = if (selectedFilterProfile != null) {
            BalanceCalculator.computeProfileMonthOpeningBalance(
                profile = selectedFilterProfile,
                year = pYear,
                monthZeroBased = pMonth,
                allTransactions = transactions,
                monthlyConfigs = monthlyConfigs
            )
        } else {
            BalanceCalculator.computeAllProfilesMonthOpeningBalance(
                profiles = profiles,
                year = pYear,
                monthZeroBased = pMonth,
                allTransactions = transactions,
                monthlyConfigs = monthlyConfigs,
                fallbackDefaultBalance = settings.defaultInitialBalance
            )
        }
        val periodInitial = if (filter.periodType == PeriodFilterType.MONTHLY) {
            monthOpening
        } else {
            val (mStart, _) = Formatters.monthRangeMillis(pYear, pMonth)
            val intraMonthPrior = profileScopedTx.filter { it.timestampMillis >= mStart && it.timestampMillis < periodStart }
            val priorInc = intraMonthPrior.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val priorExp = intraMonthPrior.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            monthOpening + priorInc - priorExp
        }
        val periodLimit = if (selectedFilterProfile != null) {
            BalanceCalculator.resolveProfileMonthlyLimit(
                profile = selectedFilterProfile,
                year = pYear,
                monthZeroBased = pMonth,
                monthlyConfigs = monthlyConfigs
            )
        } else if (profiles.isNotEmpty()) {
            profiles.sumOf { p ->
                BalanceCalculator.resolveProfileMonthlyLimit(
                    profile = p,
                    year = pYear,
                    monthZeroBased = pMonth,
                    monthlyConfigs = monthlyConfigs
                )
            }
        } else {
            BalanceCalculator.resolveMonthlyLimit(
                year = pYear,
                monthZeroBased = pMonth,
                monthlyConfigs = monthlyConfigs,
                defaultMonthlyLimit = settings.defaultMonthlyLimit
            )
        }

        val filteredTx = profileScopedTx.filter { tx ->
            val inRange = tx.timestampMillis in periodStart..periodEnd
            val matchCat = filter.selectedCategoryName == null || tx.categoryName == filter.selectedCategoryName
            val matchWallet = filter.selectedWalletId == null || tx.walletId == filter.selectedWalletId
            val query = filter.searchQuery.trim()
            val matchQuery = query.isEmpty() ||
                tx.note.contains(query, ignoreCase = true) ||
                tx.categoryName.contains(query, ignoreCase = true) ||
                tx.walletName.contains(query, ignoreCase = true)
            inRange && matchCat && matchWallet && matchQuery
        }

        val filteredSummary = buildSummary(
            label = periodLabel,
            txs = filteredTx,
            initialBalance = periodInitial,
            monthlyLimit = periodLimit,
            year = pYear,
            monthZeroBased = pMonth,
            mode = settings.managementMode
        )

        val breakdown = buildCategoryBreakdown(filteredTx, categories)

        MainUiState(
            settings = settings,
            budgetProfiles = profiles,
            activeProfile = activeProfile,
            categories = categories,
            wallets = wallets,
            templates = templates,
            homeTemplates = homeTemplates,
            monthlySchedules = monthlySchedules,
            homeMonthlySchedules = homeSchedules,
            walletSummaries = walletSummaries,
            homeSummary = homeSummary,
            allTransactions = transactions,
            todayTransactions = todayTx,
            todayExpense = todayExpense,
            todayIncome = todayIncome,
            filterState = filter,
            filteredTransactions = filteredTx,
            filteredSummary = filteredSummary,
            categoryBreakdown = breakdown,
            backupPreview = transient.backupPreview,
            latestExport = transient.latestExport,
            pendingCloudAction = transient.pendingCloudAction,
            isBusy = transient.isBusy,
            snackbarMessage = transient.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private fun resolvePeriodBounds(filter: FilterState): Triple<Long, Long, String> {
        return when (filter.periodType) {
            PeriodFilterType.TODAY -> {
                val now = System.currentTimeMillis()
                Triple(
                    Formatters.startOfDayMillis(now),
                    Formatters.endOfDayMillis(now),
                    "Hari Ini (${Formatters.formatDateShort(now)})"
                )
            }
            PeriodFilterType.SPECIFIC_DATE -> {
                Triple(
                    Formatters.startOfDayMillis(filter.specificDateMillis),
                    Formatters.endOfDayMillis(filter.specificDateMillis),
                    Formatters.formatDateShort(filter.specificDateMillis)
                )
            }
            PeriodFilterType.DATE_RANGE -> {
                val start = minOf(filter.rangeStartMillis, filter.rangeEndMillis)
                val end = maxOf(filter.rangeStartMillis, filter.rangeEndMillis)
                Triple(
                    Formatters.startOfDayMillis(start),
                    Formatters.endOfDayMillis(end),
                    "${Formatters.formatDateShort(start)} - ${Formatters.formatDateShort(end)}"
                )
            }
            PeriodFilterType.MONTHLY -> {
                val (s, e) = Formatters.monthRangeMillis(filter.selectedYear, filter.selectedMonthZeroBased)
                Triple(s, e, Formatters.formatMonthYear(filter.selectedYear, filter.selectedMonthZeroBased))
            }
        }
    }

    private fun buildSummary(
        label: String,
        txs: List<TransactionEntity>,
        initialBalance: Long,
        monthlyLimit: Long,
        year: Int,
        monthZeroBased: Int,
        mode: ManagementMode
    ): PeriodSummary {
        val totalIncome = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val remainingBalance = initialBalance + totalIncome - totalExpense
        val remainingBudget = monthlyLimit - totalExpense
        val daysRemaining = Formatters.daysRemainingInMonth(year, monthZeroBased)
        val safeDaily = if (remainingBudget > 0L) remainingBudget / daysRemaining else 0L
        val usageFloat = if (monthlyLimit > 0L) (totalExpense.toFloat() / monthlyLimit.toFloat()) else 0f
        val pctInt = (usageFloat * 100f).toInt()

        val alertActive = mode == ManagementMode.BUDGET_LIMIT || mode == ManagementMode.COMBINED
        val alertState = if (!alertActive || monthlyLimit <= 0L) {
            BudgetAlertState(BudgetAlertLevel.SAFE, pctInt, remainingBudget.coerceAtLeast(0L), 0L)
        } else {
            when {
                totalExpense >= monthlyLimit -> BudgetAlertState(
                    level = BudgetAlertLevel.EXCEEDED_100,
                    percentage = pctInt,
                    remainingQuota = 0L,
                    exceededAmount = (totalExpense - monthlyLimit).coerceAtLeast(0L)
                )
                pctInt >= 80 -> BudgetAlertState(
                    level = BudgetAlertLevel.WARNING_80_99,
                    percentage = pctInt,
                    remainingQuota = (monthlyLimit - totalExpense).coerceAtLeast(0L),
                    exceededAmount = 0L
                )
                else -> BudgetAlertState(
                    level = BudgetAlertLevel.SAFE,
                    percentage = pctInt,
                    remainingQuota = (monthlyLimit - totalExpense).coerceAtLeast(0L),
                    exceededAmount = 0L
                )
            }
        }

        return PeriodSummary(
            periodLabel = label,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            initialBalance = initialBalance,
            monthlyLimit = monthlyLimit,
            remainingBalance = remainingBalance,
            remainingBudget = remainingBudget,
            safeDailyAllowance = safeDaily,
            daysRemaining = daysRemaining,
            usagePercentage = usageFloat.coerceAtLeast(0f),
            alertState = alertState
        )
    }

    private fun buildCategoryBreakdown(
        txs: List<TransactionEntity>,
        categories: List<CategoryEntity>
    ): List<CategoryBreakdown> {
        val expenses = txs.filter { it.type == TransactionType.EXPENSE }
        val total = expenses.sumOf { it.amount }.coerceAtLeast(1L)
        if (expenses.isEmpty()) return emptyList()

        return expenses.groupBy { it.categoryName }
            .map { (catName, items) ->
                val sum = items.sumOf { it.amount }
                val colorHex = categories.firstOrNull { it.name == catName }?.colorHex ?: 0xFF0D9488
                CategoryBreakdown(
                    categoryName = catName,
                    totalAmount = sum,
                    percentage = (sum.toFloat() / total.toFloat()) * 100f,
                    colorHex = colorHex,
                    transactionCount = items.size
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.setDarkMode(!uiState.value.settings.isDarkMode)
        }
    }

    fun completeOnboarding(mode: ManagementMode, initialBalance: Long, monthlyLimit: Long) {
        viewModelScope.launch {
            repository.completeOnboarding(mode, initialBalance, monthlyLimit)
            showMessage("Pengaturan awal disimpan!")
        }
    }

    fun updateManagementMode(mode: ManagementMode) {
        viewModelScope.launch {
            repository.setManagementMode(mode)
            showMessage("Mode diubah ke ${mode.title}")
        }
    }

    fun selectHomeProfile(profileId: Long) {
        viewModelScope.launch {
            repository.setActiveProfileId(profileId)
        }
    }

    fun createBudgetProfile(
        name: String,
        initialBalance: Long,
        monthlyLimit: Long,
        colorHex: Long
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            showMessage("Nama profil wajib diisi.")
            return
        }
        viewModelScope.launch {
            val newId = repository.insertBudgetProfile(
                BudgetProfileEntity(
                    name = trimmed,
                    yearMonth = "",
                    initialBalance = initialBalance.coerceAtLeast(0L),
                    monthlyLimit = monthlyLimit.coerceAtLeast(100_000L),
                    colorHex = colorHex,
                    isDefault = false
                )
            )
            repository.setActiveProfileId(newId)
            showMessage("Profil '$trimmed' dibuat & diaktifkan.")
        }
    }

    fun updateBudgetProfile(profile: BudgetProfileEntity) {
        val trimmed = profile.name.trim()
        if (trimmed.isEmpty()) {
            showMessage("Nama profil wajib diisi.")
            return
        }
        viewModelScope.launch {
            repository.updateBudgetProfile(profile.copy(name = trimmed))
            showMessage("Profil '$trimmed' diperbarui.")
        }
    }

    fun deleteBudgetProfile(profileId: Long) {
        viewModelScope.launch {
            val profiles = uiState.value.budgetProfiles
            val target = profiles.firstOrNull { it.id == profileId } ?: return@launch
            if (target.isDefault || profiles.size <= 1) {
                showMessage("Profil utama tidak dapat dihapus.")
                return@launch
            }
            uiState.value.monthlySchedules
                .filter { it.profileId == profileId }
                .forEach { DailyReminderScheduler.cancelMonthlyBillAlarm(getApplication(), it.id) }
            repository.deleteBudgetProfileAndData(profileId)
            val fallbackId = profiles.firstOrNull { it.isDefault && it.id != profileId }?.id
                ?: profiles.firstOrNull { it.id != profileId }?.id ?: 1L
            repository.setActiveProfileId(fallbackId)
            filterFlow.update { f ->
                if (f.selectedProfileId == profileId) f.copy(selectedProfileId = null) else f
            }
            showMessage("Profil '${target.name}' dihapus.")
        }
    }

    fun saveCurrentMonthTargets(initialBalance: Long, monthlyLimit: Long) {
        viewModelScope.launch {
            val activeId = uiState.value.activeProfile?.id ?: 1L
            repository.saveProfileTargets(activeId, initialBalance, monthlyLimit)
            showMessage("Saldo awal & batas bulanan diperbarui.")
        }
    }

    fun saveTransaction(
        existingId: Long?,
        type: TransactionType,
        amount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        timestampMillis: Long,
        note: String,
        receiptImagePath: String? = null,
        profileId: Long = uiState.value.activeProfile?.id ?: 1L
    ) {
        if (amount <= 0L) {
            showMessage("Nominal harus lebih dari Rp 0")
            return
        }
        viewModelScope.launch {
            val cleanReceiptPath = receiptImagePath?.trim()?.ifEmpty { null }
            val previousReceiptPath = if (existingId != null && existingId > 0L) {
                repository.getTransactionById(existingId)?.receiptImagePath
            } else {
                null
            }
            val entity = TransactionEntity(
                id = existingId ?: 0L,
                type = type,
                amount = amount,
                categoryId = category.id,
                categoryName = category.name,
                walletId = wallet.id,
                walletName = wallet.name,
                timestampMillis = timestampMillis,
                note = note.trim(),
                receiptImagePath = cleanReceiptPath,
                profileId = profileId
            )
            if (existingId != null && existingId > 0L) {
                repository.updateTransaction(entity)
                if (previousReceiptPath != null && previousReceiptPath != cleanReceiptPath) {
                    withContext(Dispatchers.IO) {
                        ReceiptImageStorage.deleteFile(previousReceiptPath)
                    }
                }
                showMessage("Transaksi diperbarui.")
                scheduleAutoCloudBackup()
            } else {
                repository.addTransaction(entity)
                val label = if (type == TransactionType.EXPENSE) "Pengeluaran" else "Pemasukan"
                showMessage("$label ${Formatters.formatRupiah(amount)} dicatat.")
                scheduleAutoCloudBackup()
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            val existing = repository.getTransactionById(id)
            repository.deleteTransaction(id)
            if (existing?.receiptImagePath != null) {
                withContext(Dispatchers.IO) {
                    ReceiptImageStorage.deleteFile(existing.receiptImagePath)
                }
            }
            showMessage("Transaksi dihapus.")
            scheduleAutoCloudBackup()
        }
    }

    fun addCustomCategory(name: String, type: TransactionType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val palette = listOf(0xFF0D9488, 0xFF0284C7, 0xFFF59E0B, 0xFF8B5CF6, 0xFFE11D48, 0xFF10B981)
            val color = palette[(trimmed.hashCode().let { kotlin.math.abs(it) }) % palette.size]
            repository.addCategory(trimmed, type, "category", color)
            showMessage("Kategori '$trimmed' ditambahkan.")
        }
    }

    fun logTemplateOneTap(template: RecurringTemplateEntity) {
        viewModelScope.launch {
            val tx = TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = template.amount,
                categoryId = template.categoryId,
                categoryName = template.categoryName,
                walletId = template.walletId,
                walletName = template.walletName,
                timestampMillis = System.currentTimeMillis(),
                note = template.note.ifBlank { template.title },
                profileId = template.profileId
            )
            repository.addTransaction(tx)
            showMessage("Tagihan '${template.title}' (${Formatters.formatRupiah(template.amount)}) dicatat.")
            scheduleAutoCloudBackup()
        }
    }

    fun addRecurringTemplate(
        title: String,
        amount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        note: String
    ) {
        if (title.isBlank() || amount <= 0L) return
        val activeProfileId = uiState.value.activeProfile?.id ?: 1L
        viewModelScope.launch {
            repository.addRecurringTemplate(
                RecurringTemplateEntity(
                    title = title.trim(),
                    amount = amount,
                    categoryId = category.id,
                    categoryName = category.name,
                    walletId = wallet.id,
                    walletName = wallet.name,
                    note = note.trim().ifBlank { title.trim() },
                    profileId = activeProfileId
                )
            )
            showMessage("Template '$title' ditambahkan.")
        }
    }

    fun deleteRecurringTemplate(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringTemplate(id)
            showMessage("Template tagihan dihapus.")
        }
    }

    // Monthly Payment Schedules (Jadwal Bayar Bulanan)
    fun saveMonthlySchedule(
        existingId: Long?,
        title: String,
        dueDayOfMonth: Int,
        estimatedAmount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        note: String,
        isActive: Boolean = true,
        lastPaidYearMonth: String? = null
    ) {
        if (title.isBlank()) {
            showMessage("Nama tagihan wajib diisi.")
            return
        }
        val cleanEstimatedAmount = estimatedAmount.coerceAtLeast(0L)
        val existingProfileId = existingId?.let { id ->
            uiState.value.monthlySchedules.firstOrNull { it.id == id }?.profileId
        }
        val targetProfileId = existingProfileId ?: (uiState.value.activeProfile?.id ?: 1L)
        viewModelScope.launch {
            val entity = MonthlyScheduleEntity(
                id = existingId ?: 0L,
                title = title.trim(),
                dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                estimatedAmount = cleanEstimatedAmount,
                categoryId = category.id,
                categoryName = category.name,
                walletId = wallet.id,
                walletName = wallet.name,
                note = note.trim().ifBlank { "Jadwal bayar ${title.trim()}" },
                isActive = isActive,
                lastPaidYearMonth = lastPaidYearMonth,
                profileId = targetProfileId
            )
            val savedId = repository.upsertMonthlySchedule(entity)
            val finalEntity = entity.copy(id = if (entity.id > 0L) entity.id else savedId)
            DailyReminderScheduler.scheduleMonthlyBillAlarm(getApplication(), finalEntity)
            showMessage("Jadwal '${entity.title}' (tgl ${entity.dueDayOfMonth}) disimpan • Alarm 07:00 & 20:00 aktif.")
        }
    }

    fun toggleMonthlyScheduleActive(schedule: MonthlyScheduleEntity, active: Boolean) {
        viewModelScope.launch {
            val updated = schedule.copy(isActive = active)
            repository.updateMonthlySchedule(updated)
            DailyReminderScheduler.scheduleMonthlyBillAlarm(getApplication(), updated)
            showMessage(
                if (active) "Alarm jadwal '${schedule.title}' diaktifkan."
                else "Alarm jadwal '${schedule.title}' dinonaktifkan."
            )
        }
    }

    fun markSchedulePaid(
        schedule: MonthlyScheduleEntity,
        alsoRecordExpense: Boolean,
        overrideAmount: Long? = null
    ) {
        viewModelScope.launch {
            val currentYm = Formatters.currentYearMonthKey()
            val updated = schedule.copy(lastPaidYearMonth = currentYm)
            repository.updateMonthlySchedule(updated)
            val amountToRecord = (overrideAmount ?: schedule.estimatedAmount).coerceAtLeast(0L)
            if (alsoRecordExpense && amountToRecord > 0L) {
                repository.addTransaction(
                    TransactionEntity(
                        type = TransactionType.EXPENSE,
                        amount = amountToRecord,
                        categoryId = schedule.categoryId,
                        categoryName = schedule.categoryName,
                        walletId = schedule.walletId,
                        walletName = schedule.walletName,
                        timestampMillis = System.currentTimeMillis(),
                        note = schedule.note.ifBlank { "Bayar ${schedule.title}" },
                        profileId = schedule.profileId
                    )
                )
                showMessage("'${schedule.title}' lunas & dicatat (${Formatters.formatRupiah(amountToRecord)}).")
            } else {
                showMessage("'${schedule.title}' ditandai sudah dibayar bulan ini.")
            }
            scheduleAutoCloudBackup()
        }
    }

    fun unmarkSchedulePaid(schedule: MonthlyScheduleEntity) {
        viewModelScope.launch {
            repository.updateMonthlySchedule(schedule.copy(lastPaidYearMonth = null))
            showMessage("Status lunas '${schedule.title}' dibatalkan.")
        }
    }

    fun deleteMonthlySchedule(id: Long) {
        viewModelScope.launch {
            DailyReminderScheduler.cancelMonthlyBillAlarm(getApplication(), id)
            repository.deleteMonthlySchedule(id)
            showMessage("Jadwal pembayaran dihapus.")
        }
    }

    fun updateFilter(transform: (FilterState) -> FilterState) {
        filterFlow.update(transform)
    }

    fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.setReminder(enabled, hour, minute)
            val ctx = getApplication<Application>()
            if (enabled) {
                NotificationSoundHelper.ensureHighPriorityChannel(ctx, uiState.value.settings)
                DailyReminderScheduler.scheduleDaily(ctx, hour, minute)
                showMessage(
                    String.format("Pengingat harian aktif setiap pukul %02d:%02d.", hour, minute)
                )
            } else {
                DailyReminderScheduler.cancel(ctx)
                showMessage("Pengingat harian dinonaktifkan.")
            }
        }
    }

    fun selectAppSound(sound: AppNotificationSound) {
        viewModelScope.launch {
            repository.setAppSound(sound.key)
            val ctx = getApplication<Application>()
            val updated = uiState.value.settings.copy(
                soundSource = com.example.domain.SoundSource.APP_PRESET,
                appSoundKey = sound.key
            )
            NotificationSoundHelper.ensureHighPriorityChannel(ctx, updated)
            NotificationSoundHelper.playPreview(ctx, NotificationSoundHelper.presetUri(ctx, sound.key))
            showMessage("Nada dipilih: ${sound.label}")
        }
    }

    fun previewAppSound(sound: AppNotificationSound) {
        val ctx = getApplication<Application>()
        NotificationSoundHelper.playPreview(ctx, NotificationSoundHelper.presetUri(ctx, sound.key))
    }

    fun selectSystemSound(uri: String, title: String) {
        viewModelScope.launch {
            repository.setSystemSound(uri, title)
            val ctx = getApplication<Application>()
            val updated = uiState.value.settings.copy(
                soundSource = com.example.domain.SoundSource.SYSTEM_RINGTONE,
                systemSoundUri = uri,
                systemSoundTitle = title
            )
            NotificationSoundHelper.ensureHighPriorityChannel(ctx, updated)
            NotificationSoundHelper.playPreview(ctx, android.net.Uri.parse(uri))
            showMessage("Nada HP dipilih: $title")
        }
    }

    fun testAlarmSoundNow() {
        val ctx = getApplication<Application>()
        DailyReminderReceiver.showTestNotification(ctx, uiState.value.settings)
        showMessage("Tes bunyi & notifikasi alarm dikirim!")
    }

    fun generateExport(kind: ExportKind) {
        viewModelScope.launch {
            transientFlow.update { it.copy(isBusy = true) }
            val state = uiState.value
            val stamp = Formatters.currentYearMonthKey()
            val profileLabel = state.budgetProfiles
                .firstOrNull { it.id == state.filterState.selectedProfileId }
                ?.name
                ?: "Semua Profil"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        ExportKind.EXCEL -> {
                            val name = "Laporan_DompetBulanan_$stamp.xlsx"
                            val file = XlsxExporter.exportToCache(
                                getApplication(),
                                state.filteredSummary,
                                state.settings.managementMode,
                                state.filteredTransactions,
                                name,
                                profileLabel
                            )
                            ExportOutput(
                                file = file,
                                kind = ExportKind.EXCEL,
                                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                displayName = name
                            )
                        }
                        ExportKind.PDF -> {
                            val name = "Laporan_DompetBulanan_$stamp.pdf"
                            val file = PdfExporter.exportToCache(
                                getApplication(),
                                state.filteredSummary,
                                state.settings.managementMode,
                                state.filteredTransactions,
                                name,
                                profileLabel
                            )
                            ExportOutput(
                                file = file,
                                kind = ExportKind.PDF,
                                mimeType = "application/pdf",
                                displayName = name
                            )
                        }
                    }
                }
            }
            result.onSuccess { output ->
                transientFlow.update {
                    it.copy(
                        isBusy = false,
                        latestExport = output,
                        snackbarMessage = "${output.displayName} siap dibagikan atau disimpan!"
                    )
                }
            }.onFailure { err ->
                transientFlow.update {
                    it.copy(isBusy = false, snackbarMessage = "Gagal ekspor: ${err.localizedMessage}")
                }
            }
        }
    }

    suspend fun buildBackupJson(): String {
        val snapshot = repository.exportSnapshotData()
        return withContext(Dispatchers.IO) {
            BackupSerializer.toJson(
                snapshot = snapshot,
                imageBase64Provider = { path -> ReceiptImageStorage.encodeToBase64(path) }
            )
        }
    }

    fun previewLocalBackupJson(rawJson: String) {
        BackupSerializer.parsePreview(rawJson, "File Lokal (.json)")
            .onSuccess { preview ->
                transientFlow.update { it.copy(backupPreview = preview) }
            }
            .onFailure { err ->
                showMessage("File cadangan tidak valid: ${err.localizedMessage}")
            }
    }

    fun confirmRestoreBackup() {
        val preview = transientFlow.value.backupPreview ?: return
        viewModelScope.launch {
            transientFlow.update { it.copy(isBusy = true) }
            val appCtx = getApplication<Application>()
            val parsed = withContext(Dispatchers.IO) {
                BackupSerializer.parseBackupData(
                    rawJson = preview.rawJson,
                    imageRestorer = { _, base64 -> ReceiptImageStorage.restoreFromBase64(appCtx, base64) },
                    existingPathValidator = { path -> ReceiptImageStorage.fileExists(path) }
                )
            }
            parsed.onSuccess { data ->
                repository.restoreFromBackup(data)
                withContext(Dispatchers.IO) {
                    val activePaths = data.transactions.mapNotNull { it.receiptImagePath }.toSet()
                    ReceiptImageStorage.cleanupOrphanedFiles(appCtx, activePaths)
                }
                data.monthlySchedules.filter { it.isActive }.forEach { schedule ->
                    DailyReminderScheduler.scheduleMonthlyBillAlarm(appCtx, schedule)
                }
                transientFlow.update {
                    it.copy(
                        isBusy = false,
                        backupPreview = null,
                        snackbarMessage = "Data berhasil dipulihkan (${preview.transactionCount} transaksi)!"
                    )
                }
            }.onFailure { err ->
                transientFlow.update {
                    it.copy(
                        isBusy = false,
                        backupPreview = null,
                        snackbarMessage = "Gagal memulihkan data: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun dismissBackupPreview() {
        transientFlow.update { it.copy(backupPreview = null) }
    }

    fun signInWithGoogle(
        context: Context,
        switchAccount: Boolean = false,
        onLaunchLegacyIntent: (Intent) -> Unit
    ) {
        viewModelScope.launch {
            transientFlow.update { it.copy(isBusy = true) }
            if (switchAccount) {
                cloudBackup.signOut(context)
                repository.setGoogleAccount(null, null)
            }
            when (val attempt = cloudBackup.signInInteractive(context)) {
                is CloudSignInAttempt.Success -> {
                    repository.setGoogleAccount(attempt.account.email, attempt.account.displayName)
                    val pending = transientFlow.value.pendingCloudAction
                    if (pending != null) {
                        when (pending) {
                            PendingCloudAction.BACKUP -> executeCloudBackup()
                            PendingCloudAction.RESTORE -> executeCloudRestore()
                        }
                    } else {
                        transientFlow.update {
                            it.copy(
                                isBusy = false,
                                snackbarMessage = "Akun Google terhubung: ${attempt.account.email}"
                            )
                        }
                    }
                }
                CloudSignInAttempt.Cancelled -> {
                    transientFlow.update {
                        it.copy(
                            isBusy = false,
                            pendingCloudAction = null,
                            snackbarMessage = "Login Google dibatalkan."
                        )
                    }
                }
                CloudSignInAttempt.FallbackToLegacyIntent -> {
                    val intent = cloudBackup.buildFreshLegacySignInIntent(context)
                    transientFlow.update { it.copy(isBusy = false) }
                    onLaunchLegacyIntent(intent)
                }
                is CloudSignInAttempt.Error -> {
                    transientFlow.update {
                        it.copy(
                            isBusy = false,
                            pendingCloudAction = null,
                            snackbarMessage = "Login Google gagal: ${attempt.message}"
                        )
                    }
                }
            }
        }
    }

    fun handleGoogleSignInResult(data: Intent?) {
        viewModelScope.launch {
            transientFlow.update { it.copy(isBusy = true) }
            cloudBackup.handleLegacySignInIntentResult(data)
                .onSuccess { info ->
                    repository.setGoogleAccount(info.email, info.displayName)
                    val pending = transientFlow.value.pendingCloudAction
                    if (pending != null) {
                        when (pending) {
                            PendingCloudAction.BACKUP -> executeCloudBackup()
                            PendingCloudAction.RESTORE -> executeCloudRestore()
                        }
                    } else {
                        transientFlow.update {
                            it.copy(
                                isBusy = false,
                                snackbarMessage = "Akun Google terhubung: ${info.email}"
                            )
                        }
                    }
                }
                .onFailure { err ->
                    transientFlow.update {
                        it.copy(
                            isBusy = false,
                            pendingCloudAction = null,
                            snackbarMessage = "Login Google dibatalkan/gagal: ${err.localizedMessage}"
                        )
                    }
                }
        }
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            autoBackupJob?.cancel()
            repository.setPendingAutoCloudBackup(false)
            cloudBackup.signOut(getApplication())
            repository.setGoogleAccount(null, null)
            transientFlow.update { it.copy(pendingCloudAction = null) }
            showMessage("Akun Google telah logout. Anda dapat memilih akun lain.")
        }
    }

    fun startCloudBackup(context: Context, onLaunchLegacyIntent: (Intent) -> Unit) {
        viewModelScope.launch {
            val currentUser = cloudBackup.currentAccountInfo()
            if (currentUser == null) {
                transientFlow.update { it.copy(pendingCloudAction = PendingCloudAction.BACKUP) }
                signInWithGoogle(context, switchAccount = false, onLaunchLegacyIntent = onLaunchLegacyIntent)
            } else {
                executeCloudBackup()
            }
        }
    }

    fun startCloudRestore(context: Context, onLaunchLegacyIntent: (Intent) -> Unit) {
        viewModelScope.launch {
            val currentUser = cloudBackup.currentAccountInfo()
            if (currentUser == null) {
                transientFlow.update { it.copy(pendingCloudAction = PendingCloudAction.RESTORE) }
                signInWithGoogle(context, switchAccount = false, onLaunchLegacyIntent = onLaunchLegacyIntent)
            } else {
                executeCloudRestore()
            }
        }
    }

    fun toggleAutoCloudBackup(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCloudBackupEnabled(enabled)
            if (enabled) {
                val account = cloudBackup.currentAccountInfo()
                if (account != null) {
                    showMessage("Backup otomatis ke Cloud aktif. Setiap transaksi baru akan langsung dicadangkan.")
                } else {
                    showMessage("Backup otomatis aktif. Login Akun Google untuk mulai sinkronisasi otomatis.")
                }
            } else {
                autoBackupJob?.cancel()
                repository.setPendingAutoCloudBackup(false)
                showMessage("Backup otomatis ke Cloud dinonaktifkan.")
            }
        }
    }

    private fun scheduleAutoCloudBackup() {
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            delay(750L)
            runAutoCloudBackupSilently()
        }
    }

    private suspend fun runAutoCloudBackupSilently() {
        val currentSettings = repository.getSettingsSnapshot()
        if (!currentSettings.autoCloudBackupEnabled) return
        if (cloudBackup.currentAccountInfo() == null) return

        repository.setPendingAutoCloudBackup(true)
        autoBackupMutex.withLock {
            withContext(Dispatchers.IO) {
                val snapshot = repository.exportSnapshotData()
                cloudBackup.uploadBackup(snapshot)
                    .onSuccess { backupMillis ->
                        repository.setLastDriveBackupMillis(backupMillis)
                        repository.setPendingAutoCloudBackup(false)
                    }
                    .onFailure { err ->
                        Log.w("MainViewModel", "Auto cloud backup ditunda (offline/jaringan): ${err.message}")
                    }
            }
        }
    }

    private suspend fun executeCloudBackup() {
        transientFlow.update { it.copy(isBusy = true) }
        autoBackupMutex.withLock {
            val snapshot = repository.exportSnapshotData()
            cloudBackup.uploadBackup(snapshot)
                .onSuccess { backupMillis ->
                    repository.setLastDriveBackupMillis(backupMillis)
                    repository.setPendingAutoCloudBackup(false)
                    transientFlow.update {
                        it.copy(
                            isBusy = false,
                            pendingCloudAction = null,
                            snackbarMessage = "Cadangan berhasil disimpan ke Cloud!"
                        )
                    }
                }
                .onFailure { err ->
                    transientFlow.update {
                        it.copy(
                            isBusy = false,
                            pendingCloudAction = null,
                            snackbarMessage = "Backup Cloud gagal: ${err.localizedMessage}"
                        )
                    }
                }
        }
    }

    private suspend fun executeCloudRestore() {
        transientFlow.update { it.copy(isBusy = true) }
        cloudBackup.downloadBackupPreview()
            .onSuccess { preview ->
                transientFlow.update {
                    it.copy(
                        isBusy = false,
                        pendingCloudAction = null,
                        backupPreview = preview
                    )
                }
            }
            .onFailure { err ->
                transientFlow.update {
                    it.copy(
                        isBusy = false,
                        pendingCloudAction = null,
                        snackbarMessage = err.localizedMessage ?: "Gagal memulihkan dari Cloud."
                    )
                }
            }
    }

    fun showMessage(message: String) {
        transientFlow.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        transientFlow.update { it.copy(snackbarMessage = null) }
    }
}
