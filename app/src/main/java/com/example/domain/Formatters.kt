package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val indonesiaLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun formatRupiah(amount: Long, showSign: Boolean = false): String {
        val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
        val absFormatted = formatter.format(abs(amount))
        return when {
            amount < 0 -> "-Rp $absFormatted"
            showSign && amount > 0 -> "+Rp $absFormatted"
            else -> "Rp $absFormatted"
        }
    }

    fun formatThousandDigits(digitsOnly: String): String {
        val clean = digitsOnly.filter { it.isDigit() }
        if (clean.isEmpty()) return ""
        val value = clean.toLongOrNull() ?: return ""
        val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
        return formatter.format(value)
    }

    fun parseRupiahInput(input: String): Long {
        val digits = input.filter { it.isDigit() }
        return digits.toLongOrNull() ?: 0L
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesiaLocale)
        return sdf.format(Date(millis))
    }

    fun formatDateShort(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
        return sdf.format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", indonesiaLocale)
        return sdf.format(Date(millis))
    }

    fun formatDayHeader(millis: Long): String {
        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy", indonesiaLocale)
        return sdf.format(Date(millis))
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val sdf = SimpleDateFormat("MMMM yyyy", indonesiaLocale)
        return sdf.format(cal.time)
    }

    fun yearMonthKey(year: Int, monthZeroBased: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)
    }

    fun currentYearMonthKey(): String {
        val cal = Calendar.getInstance()
        return yearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun monthRangeMillis(year: Int, monthZeroBased: Int): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, startCal.getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun daysRemainingInMonth(year: Int, monthZeroBased: Int): Int {
        val now = Calendar.getInstance()
        val currentYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH)
        val totalDays = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)

        return when {
            year == currentYear && monthZeroBased == currentMonth -> {
                val today = now.get(Calendar.DAY_OF_MONTH)
                (totalDays - today + 1).coerceAtLeast(1)
            }
            year > currentYear || (year == currentYear && monthZeroBased > currentMonth) -> totalDays
            else -> 1
        }
    }
}
