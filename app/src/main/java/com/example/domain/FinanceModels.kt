package com.example.domain

enum class TransactionType {
    EXPENSE,
    INCOME
}

enum class ManagementMode(val title: String, val subtitle: String) {
    INITIAL_BALANCE(
        title = "Mode 1: Saldo Awal",
        subtitle = "Saldo awal + pemasukan, otomatis terpotong setiap mencatat pengeluaran."
    ),
    BUDGET_LIMIT(
        title = "Mode 2: Batas Pengeluaran",
        subtitle = "Pantau target batas bulanan, jatah aman harian, dan peringatan 80% & 100%."
    ),
    COMBINED(
        title = "Mode Gabungan",
        subtitle = "Pantau sisa saldo dompet sekaligus menjaga batas pengeluaran bulanan."
    )
}

enum class PeriodFilterType(val label: String) {
    TODAY("Hari Ini"),
    SPECIFIC_DATE("Tanggal Spesifik"),
    DATE_RANGE("Rentang Tanggal"),
    MONTHLY("Bulanan")
}

enum class BudgetAlertLevel {
    SAFE,
    WARNING_80_99,
    EXCEEDED_100
}

data class BudgetAlertState(
    val level: BudgetAlertLevel,
    val percentage: Int,
    val remainingQuota: Long,
    val exceededAmount: Long
)

data class CategoryBreakdown(
    val categoryName: String,
    val totalAmount: Long,
    val percentage: Float,
    val colorHex: Long,
    val transactionCount: Int
)

data class WalletSummary(
    val walletId: Long,
    val walletName: String,
    val iconKey: String,
    val initialBalance: Long,
    val totalIncome: Long,
    val totalExpense: Long
) {
    val currentBalance: Long get() = initialBalance + totalIncome - totalExpense
}

data class PeriodSummary(
    val periodLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val initialBalance: Long,
    val monthlyLimit: Long,
    val remainingBalance: Long,
    val remainingBudget: Long,
    val safeDailyAllowance: Long,
    val daysRemaining: Int,
    val usagePercentage: Float,
    val alertState: BudgetAlertState
)

data class BackupPreview(
    val backupTimestampMillis: Long,
    val formattedDate: String,
    val transactionCount: Int,
    val categoryCount: Int,
    val walletCount: Int,
    val templateCount: Int,
    val scheduleCount: Int,
    val profileCount: Int = 1,
    val totalNetBalance: Long,
    val sourceLabel: String,
    val rawJson: String
)

enum class AppTab(val label: String) {
    HOME("Beranda"),
    HISTORY("Riwayat"),
    REPORTS("Laporan"),
    SETTINGS("Pengaturan")
}

enum class SoundSource {
    APP_PRESET,
    SYSTEM_RINGTONE
}

enum class AppNotificationSound(val key: String, val label: String, val description: String) {
    CHIME_KEUANGAN("chime_keuangan", "Chime Keuangan", "Nada harmonis cerah khas pencatatan rapi"),
    BELL_PENGINGAT("bell_pengingat", "Bell Pengingat", "Lonceng jernih dua ketukan yang mudah didengar"),
    TONE_LEMBUT("tone_lembut", "Tone Lembut", "Akord hangat lembut dan nyaman di malam hari"),
    ALARM_TEGAS("alarm_tegas", "Alarm Tegas", "Nada pengingat tegas untuk tagihan jatuh tempo")
}
