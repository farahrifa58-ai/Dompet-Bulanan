package com.example.domain

import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.TransactionEntity
import java.util.Calendar

object BalanceCalculator {

    /**
     * Computes the opening balance for a target month (year, monthZeroBased) using cumulative
     * cross-month carry-over (rollover).
     *
     * Rules:
     * - If an explicit MonthlyConfig exists for the target month, its initialBalance is the
     *   authoritative opening balance for that month.
     * - Otherwise, finds the latest MonthlyConfig strictly before targetYm as the anchor,
     *   and adds all INCOME minus all EXPENSE transactions occurring from anchorStart until targetStart.
     * - If no prior MonthlyConfig exists, starts from defaultInitialBalance plus all transactions
     *   strictly before targetStart.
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
