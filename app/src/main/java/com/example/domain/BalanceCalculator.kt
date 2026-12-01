package com.example.domain

import com.example.data.local.BudgetProfileEntity
import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.TransactionEntity
import java.util.Calendar

object BalanceCalculator {

    /**
     * Computes the opening balance for a target month (year, monthZeroBased) using cumulative
     * cross-month carry-over (rollover).
     */
    fun computeMonthOpeningBalance(
        year: Int,
        monthZeroBased: Int,
        transactions: List<TransactionEntity>,
        monthlyConfigs: List<MonthlyConfigEntity>,
        defaultInitialBalance: Long
    ): Long {
        val targetYm = Formatters.yearMonthKey(year, monthZeroBased)
        val exactConfig = monthlyConfigs.firstOrNull { it.yearMonth == targetYm }
        if (exactConfig != null) {
            return exactConfig.initialBalance
        }

        val (targetStart, _) = Formatters.monthRangeMillis(year, monthZeroBased)
        val priorAnchor = monthlyConfigs
            .filter { it.yearMonth < targetYm }
            .maxByOrNull { it.yearMonth }

        if (priorAnchor != null) {
            val anchorStart = parseYearMonthStartMillis(priorAnchor.yearMonth)
            val priorTx = if (anchorStart != null) {
                transactions.filter { it.timestampMillis >= anchorStart && it.timestampMillis < targetStart }
            } else {
                transactions.filter { it.timestampMillis < targetStart }
            }
            val priorIncome = priorTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val priorExpense = priorTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            return priorAnchor.initialBalance + priorIncome - priorExpense
        }

        val priorTx = transactions.filter { it.timestampMillis < targetStart }
        val priorIncome = priorTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val priorExpense = priorTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        return defaultInitialBalance + priorIncome - priorExpense
    }

    /**
     * Computes the opening balance for a specific BudgetProfileEntity in (year, monthZeroBased).
     * - Default profile (isDefault == true) respects legacy monthlyConfigs if present, falling back to profile.initialBalance.
     * - Secondary profiles start from profile.initialBalance + net prior-month transactions for that profile.
     */
    fun computeProfileMonthOpeningBalance(
        profile: BudgetProfileEntity,
        year: Int,
        monthZeroBased: Int,
        allTransactions: List<TransactionEntity>,
        monthlyConfigs: List<MonthlyConfigEntity>
    ): Long {
        val profileTx = allTransactions.filter { it.profileId == profile.id }
        if (profile.isDefault && monthlyConfigs.isNotEmpty()) {
            return computeMonthOpeningBalance(
                year = year,
                monthZeroBased = monthZeroBased,
                transactions = profileTx,
                monthlyConfigs = monthlyConfigs,
                defaultInitialBalance = profile.initialBalance
            )
        }
        val (targetStart, _) = Formatters.monthRangeMillis(year, monthZeroBased)
        val priorTx = profileTx.filter { it.timestampMillis < targetStart }
        val priorIncome = priorTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val priorExpense = priorTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        return profile.initialBalance + priorIncome - priorExpense
    }

    /**
     * Computes combined opening balance across multiple profiles ("Semua Profil").
     */
    fun computeAllProfilesMonthOpeningBalance(
        profiles: List<BudgetProfileEntity>,
        year: Int,
        monthZeroBased: Int,
        allTransactions: List<TransactionEntity>,
        monthlyConfigs: List<MonthlyConfigEntity>,
        fallbackDefaultBalance: Long
    ): Long {
        if (profiles.isEmpty()) {
            return computeMonthOpeningBalance(
                year = year,
                monthZeroBased = monthZeroBased,
                transactions = allTransactions,
                monthlyConfigs = monthlyConfigs,
                defaultInitialBalance = fallbackDefaultBalance
            )
        }
        return profiles.sumOf { p ->
            computeProfileMonthOpeningBalance(
                profile = p,
                year = year,
                monthZeroBased = monthZeroBased,
                allTransactions = allTransactions,
                monthlyConfigs = monthlyConfigs
            )
        }
    }

    fun resolveProfileMonthlyLimit(
        profile: BudgetProfileEntity,
        year: Int,
        monthZeroBased: Int,
        monthlyConfigs: List<MonthlyConfigEntity>
    ): Long {
        if (profile.isDefault && monthlyConfigs.isNotEmpty()) {
            return resolveMonthlyLimit(
                year = year,
                monthZeroBased = monthZeroBased,
                monthlyConfigs = monthlyConfigs,
                defaultMonthlyLimit = profile.monthlyLimit
            )
        }
        return profile.monthlyLimit
    }

    /**
     * Computes the effective monthly limit for a target month: uses that month's config if present,
     * otherwise falls back to the latest prior config's limit or defaultMonthlyLimit.
     */
    fun resolveMonthlyLimit(
        year: Int,
        monthZeroBased: Int,
        monthlyConfigs: List<MonthlyConfigEntity>,
        defaultMonthlyLimit: Long
    ): Long {
        val targetYm = Formatters.yearMonthKey(year, monthZeroBased)
        val exactConfig = monthlyConfigs.firstOrNull { it.yearMonth == targetYm }
        if (exactConfig != null) return exactConfig.monthlyLimit
        val priorConfig = monthlyConfigs
            .filter { it.yearMonth < targetYm }
            .maxByOrNull { it.yearMonth }
        return priorConfig?.monthlyLimit ?: defaultMonthlyLimit
    }

    private fun parseYearMonthStartMillis(yearMonth: String): Long? {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull()?.minus(1) ?: return null
        if (m !in 0..11) return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
