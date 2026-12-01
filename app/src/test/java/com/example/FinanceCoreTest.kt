package com.example

import androidx.compose.ui.text.AnnotatedString
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.TransactionEntity
import com.example.domain.BalanceCalculator
import com.example.domain.BudgetAlertLevel
import com.example.domain.BudgetAlertState
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.PeriodSummary
import com.example.domain.TransactionType
import com.example.export.PdfExporter
import com.example.export.XlsxExporter
import com.example.notification.DailyReminderScheduler
import com.example.ui.components.RupiahVisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.Calendar
import java.util.zip.ZipFile

class FinanceCoreTest {

    @Test
    fun offlineXlsxExporterGeneratesValidWorkbook() {
        val summary = PeriodSummary(
            periodLabel = "November 2026",
            totalIncome = 1_000_000L,
            totalExpense = 250_000L,
            initialBalance = 4_000_000L,
            monthlyLimit = 3_000_000L,
            remainingBalance = 4_750_000L,
            remainingBudget = 2_750_000L,
            safeDailyAllowance = 150_000L,
            daysRemaining = 10,
            usagePercentage = 0.083f,
            alertState = BudgetAlertState(BudgetAlertLevel.SAFE, 8, 2_750_000L, 0L)
        )
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                amount = 250_000L,
                categoryId = 4L,
                categoryName = "Tagihan & Listrik",
                walletId = 2L,
                walletName = "Rekening Bank",
                timestampMillis = System.currentTimeMillis(),
                note = "Listrik PLN & Air"
            )
        )

        val tempDir = Files.createTempDirectory("xlsx_test").toFile()
        val xlsxFile = tempDir.resolve("test_report.xlsx")
        XlsxExporter.writeXlsx(xlsxFile, summary, ManagementMode.COMBINED, txs)
        assertTrue(xlsxFile.exists() && xlsxFile.length() > 500L)
        ZipFile(xlsxFile).use { zip ->
            assertTrue(zip.getEntry("[Content_Types].xml") != null)
            assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null)
            val sheetContent = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                .bufferedReader().readText()
            assertTrue(sheetContent.contains("Listrik PLN &amp; Air"))
            assertTrue(sheetContent.contains("TOTAL PERIODE"))
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun formattersFormatRupiahProperly() {
        assertEquals("Rp 50.000", Formatters.formatRupiah(50_000L))
        assertEquals("50.000", Formatters.formatThousandDigits("50000"))
        assertEquals(1_250_000L, Formatters.parseRupiahInput("Rp 1.250.000"))
    }

    @Test
    fun rupiahVisualTransformationFormatsAndMapsOffsetsExactly() {
        val vt = RupiahVisualTransformation()
        val transformed = vt.filter(AnnotatedString("176500"))
        assertEquals("176.500", transformed.text.text)

        val mapping = transformed.offsetMapping
        for (origOffset in 0..6) {
            val transOffset = mapping.originalToTransformed(origOffset)
            assertEquals(origOffset, mapping.transformedToOriginal(transOffset))
        }
        assertEquals(7, mapping.originalToTransformed(6))
        assertEquals(6, mapping.transformedToOriginal(7))

        val million = vt.filter(AnnotatedString("1250000"))
        assertEquals("1.250.000", million.text.text)
        assertEquals(9, million.offsetMapping.originalToTransformed(7))
        assertEquals(7, million.offsetMapping.transformedToOriginal(9))
    }

    @Test
    fun nextMonthlyTriggerMillisSchedulesInFutureAndClampsDay() {
        val now = System.currentTimeMillis()
        val morningTrigger = DailyReminderScheduler.nextMonthlyTriggerMillis(
            dueDayOfMonth = 31,
            hour = DailyReminderScheduler.MORNING_HOUR,
            minute = 0,
            nowMillis = now
        )
        assertTrue(morningTrigger > now)
        val morningCal = Calendar.getInstance().apply { timeInMillis = morningTrigger }
        assertEquals(morningCal.getActualMaximum(Calendar.DAY_OF_MONTH), morningCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, morningCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, morningCal.get(Calendar.MINUTE))

        val eveningTrigger = DailyReminderScheduler.nextMonthlyTriggerMillis(
            dueDayOfMonth = 31,
            hour = DailyReminderScheduler.EVENING_HOUR,
            minute = 0,
            nowMillis = now
        )
        assertTrue(eveningTrigger > now)
        val eveningCal = Calendar.getInstance().apply { timeInMillis = eveningTrigger }
        assertEquals(eveningCal.getActualMaximum(Calendar.DAY_OF_MONTH), eveningCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, eveningCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, eveningCal.get(Calendar.MINUTE))
    }

    @Test
    fun crossMonthBalanceRolloverCarriesForwardAcrossMonths() {
        fun millis(year: Int, monthZero: Int, day: Int): Long =
            Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZero)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        val novConfig = MonthlyConfigEntity(
            yearMonth = "2026-11",
            initialBalance = 2_000_000L,
            monthlyLimit = 1_500_000L
        )
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                amount = 176_500L,
                categoryId = 4L,
                categoryName = "Tagihan & Listrik",
                walletId = 1L,
                walletName = "Dompet Tunai",
                timestampMillis = millis(2026, Calendar.NOVEMBER, 29),
                note = "Token"
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.INCOME,
                amount = 500_000L,
                categoryId = 8L,
                categoryName = "Bonus",
                walletId = 2L,
                walletName = "Rekening Bank",
                timestampMillis = millis(2026, Calendar.DECEMBER, 5),
                note = "Freelance"
            ),
            TransactionEntity(
                id = 3L,
                type = TransactionType.EXPENSE,
                amount = 123_500L,
                categoryId = 1L,
                categoryName = "Makan",
                walletId = 1L,
                walletName = "Dompet Tunai",
                timestampMillis = millis(2026, Calendar.DECEMBER, 10),
                note = "Makan siang"
            )
        )

        // Dec 2026 opening balance = 2_000_000 - 176_500 = 1_823_500
        val decOpening = BalanceCalculator.computeMonthOpeningBalance(
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            transactions = txs,
            monthlyConfigs = listOf(novConfig),
            defaultInitialBalance = 0L
        )
        assertEquals(1_823_500L, decOpening)

        // Jan 2027 opening balance = 1_823_500 + 500_000 - 123_500 = 2_200_000
        val janOpening = BalanceCalculator.computeMonthOpeningBalance(
            year = 2027,
            monthZeroBased = Calendar.JANUARY,
            transactions = txs,
            monthlyConfigs = listOf(novConfig),
            defaultInitialBalance = 0L
        )
        assertEquals(2_200_000L, janOpening)

        // Explicit target month config overrides rollover if user manually sets initial balance
        val decExplicitConfig = MonthlyConfigEntity(
            yearMonth = "2026-12",
            initialBalance = 3_000_000L,
            monthlyLimit = 2_000_000L
        )
        val decExplicitOpening = BalanceCalculator.computeMonthOpeningBalance(
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            transactions = txs,
            monthlyConfigs = listOf(novConfig, decExplicitConfig),
            defaultInitialBalance = 0L
        )
        assertEquals(3_000_000L, decExplicitOpening)

        // Resolve monthly limit falls back to prior month config when not set for Jan 2027
        val janLimit = BalanceCalculator.resolveMonthlyLimit(
            year = 2027,
            monthZeroBased = Calendar.JANUARY,
            monthlyConfigs = listOf(novConfig),
            defaultMonthlyLimit = 1_000_000L
        )
        assertEquals(1_500_000L, janLimit)
    }

    @Test
    fun transactionEntitySupportsOptionalReceiptImagePath() {
        val withReceipt = TransactionEntity(
            id = 10L,
            type = TransactionType.EXPENSE,
            amount = 75_000L,
            categoryId = 1L,
            categoryName = "Makan & Minum",
            walletId = 1L,
            walletName = "Dompet Tunai",
            timestampMillis = 1_700_000_000_000L,
            note = "Struk warung",
            receiptImagePath = "/data/user/0/com.example/files/receipt_images/r1.jpg"
        )
        val withoutReceipt = TransactionEntity(
            id = 11L,
            type = TransactionType.INCOME,
            amount = 500_000L,
            categoryId = 8L,
            categoryName = "Bonus",
            walletId = 2L,
            walletName = "Rekening Bank",
            timestampMillis = 1_700_000_100_000L,
            note = "Tanpa foto"
        )
        assertEquals("/data/user/0/com.example/files/receipt_images/r1.jpg", withReceipt.receiptImagePath)
        assertNull(withoutReceipt.receiptImagePath)
    }

    @Test
    fun pdfExporterAppendsReceiptBadgeToNote() {
        val withPhotoAndNote = TransactionEntity(
            id = 1L,
            type = TransactionType.EXPENSE,
            amount = 50_000L,
            categoryId = 1L,
            categoryName = "Makan & Minum",
            walletId = 1L,
            walletName = "Dompet Tunai",
            timestampMillis = 1_700_000_000_000L,
            note = "Makan siang",
            receiptImagePath = "/files/receipt_1.jpg"
        )
        val withPhotoNoNote = withPhotoAndNote.copy(note = "")
        val withoutPhoto = withPhotoAndNote.copy(receiptImagePath = null)

        assertEquals("Makan siang (Ada Bukti Foto)", PdfExporter.formatNoteForPdf(withPhotoAndNote))
        assertEquals("(Ada Bukti Foto)", PdfExporter.formatNoteForPdf(withPhotoNoNote))
        assertEquals("Makan siang", PdfExporter.formatNoteForPdf(withoutPhoto))
    }

    @Test
    fun multiProfileBalancesRemainStrictlyIsolatedAndSumInAllProfiles() {
        fun millis(year: Int, monthZero: Int, day: Int): Long =
            Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZero)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        val profileA = BudgetProfileEntity(
            id = 1L,
            name = "Keuangan Bulanan A",
            initialBalance = 4_000_000L,
            monthlyLimit = 3_000_000L,
            colorHex = 0xFF0D9488,
            isDefault = true
        )
        val profileB = BudgetProfileEntity(
            id = 2L,
            name = "Keuangan Bulanan B",
            initialBalance = 2_500_000L,
            monthlyLimit = 1_500_000L,
            colorHex = 0xFF0284C7,
            isDefault = false
        )
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                amount = 400_000L,
                categoryId = 1L,
                categoryName = "Makan & Minum",
                walletId = 1L,
                walletName = "Dompet Tunai",
                timestampMillis = millis(2026, Calendar.NOVEMBER, 10),
                note = "Belanja A",
                profileId = 1L
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.EXPENSE,
                amount = 150_000L,
                categoryId = 2L,
                categoryName = "Transportasi",
                walletId = 1L,
                walletName = "Dompet Tunai",
                timestampMillis = millis(2026, Calendar.NOVEMBER, 12),
                note = "Bensin B",
                profileId = 2L
            )
        )

        val openingADec = BalanceCalculator.computeProfileMonthOpeningBalance(
            profile = profileA,
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            allTransactions = txs,
            monthlyConfigs = emptyList()
        )
        val openingBDec = BalanceCalculator.computeProfileMonthOpeningBalance(
            profile = profileB,
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            allTransactions = txs,
            monthlyConfigs = emptyList()
        )
        val openingAllDec = BalanceCalculator.computeAllProfilesMonthOpeningBalance(
            profiles = listOf(profileA, profileB),
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            allTransactions = txs,
            monthlyConfigs = emptyList(),
            fallbackDefaultBalance = 0L
        )

        assertEquals(3_600_000L, openingADec)
        assertEquals(2_350_000L, openingBDec)
        assertEquals(5_950_000L, openingAllDec)
    }

    @Test
    fun profileMonthlyLimitAndDefaultProfileIdWorkProperly() {
        val profileA = BudgetProfileEntity(
            id = 1L,
            name = "Keuangan Bulanan A",
            initialBalance = 3_000_000L,
            monthlyLimit = 2_000_000L,
            colorHex = 0xFF0D9488,
            isDefault = true
        )
        val profileB = BudgetProfileEntity(
            id = 2L,
            name = "Keuangan Bulanan B",
            initialBalance = 1_500_000L,
            monthlyLimit = 1_200_000L,
            colorHex = 0xFF0284C7,
            isDefault = false
        )
        val customConfig = MonthlyConfigEntity(
            yearMonth = "2026-12",
            initialBalance = 4_500_000L,
            monthlyLimit = 2_800_000L
        )

        val limitA = BalanceCalculator.resolveProfileMonthlyLimit(
            profile = profileA,
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            monthlyConfigs = listOf(customConfig)
        )
        val limitB = BalanceCalculator.resolveProfileMonthlyLimit(
            profile = profileB,
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            monthlyConfigs = listOf(customConfig)
        )

        assertEquals(2_800_000L, limitA)
        assertEquals(1_200_000L, limitB)

        val txDefault = TransactionEntity(
            id = 5L,
            type = TransactionType.EXPENSE,
            amount = 50_000L,
            categoryId = 1L,
            categoryName = "Makan & Minum",
            walletId = 1L,
            walletName = "Dompet Tunai",
            timestampMillis = 1_700_000_000_000L,
            note = "Makan"
        )
        assertEquals(1L, txDefault.profileId)
    }
}
