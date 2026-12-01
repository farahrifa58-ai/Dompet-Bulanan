package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.TransactionEntity
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.PeriodSummary
import com.example.domain.TransactionType
import java.io.File
import java.io.FileOutputStream

object PdfExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 dpi)
    private const val MARGIN = 32f

    fun exportToCache(
        context: Context,
        summary: PeriodSummary,
        mode: ManagementMode,
        transactions: List<TransactionEntity>,
        fileName: String,
        profileLabel: String = "Semua Profil"
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        writePdf(outFile, summary, mode, transactions, profileLabel)
        return outFile
    }

    fun writePdf(
        outFile: File,
        summary: PeriodSummary,
        mode: ManagementMode,
        transactions: List<TransactionEntity>,
        profileLabel: String = "Semua Profil"
    ) {
        val sortedTx = transactions.sortedBy { it.timestampMillis }
        val doc = PdfDocument()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFBF1")
            textSize = 10.5f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }
        val boldDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9f
        }
        val moneyExpensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E11D48")
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val moneyIncomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D9488")
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val headerBgPaint = Paint().apply { color = Color.parseColor("#0D9488") }
        val summaryBgPaint = Paint().apply { color = Color.parseColor("#F2F5F8") }
        val altRowPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#0F172A") }
        val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Top Emerald Header
        canvas.drawRoundRect(
            RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 64f),
            10f,
            10f,
            headerBgPaint
        )
        canvas.drawText("Dompet Bulanan", MARGIN + 16f, MARGIN + 27f, titlePaint)
        canvas.drawText(
            "Laporan Keuangan • Profil: $profileLabel • ${summary.periodLabel}",
            MARGIN + 16f,
            MARGIN + 47f,
            subtitlePaint
        )

        var y = MARGIN + 80f

        // Summary Box
        canvas.drawRoundRect(
            RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f),
            8f,
            8f,
            summaryBgPaint
        )
        canvas.drawRoundRect(
            RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f),
            8f,
            8f,
            borderPaint
        )

        val colW = (PAGE_WIDTH - 2 * MARGIN) / 4f
        val baseTitle = if (mode == ManagementMode.BUDGET_LIMIT) "Batas Bulanan" else "Saldo Awal"
        val baseValue = if (mode == ManagementMode.BUDGET_LIMIT) summary.monthlyLimit else summary.initialBalance
        val endTitle = if (mode == ManagementMode.BUDGET_LIMIT) "Sisa Kuota" else "Sisa Saldo"
        val endValue = if (mode == ManagementMode.BUDGET_LIMIT) summary.remainingBudget else summary.remainingBalance

        drawKpi(canvas, MARGIN + 10f, y + 22f, baseTitle, Formatters.formatRupiah(baseValue), labelPaint, boldDarkPaint)
        drawKpi(canvas, MARGIN + colW + 10f, y + 22f, "Total Pemasukan", Formatters.formatRupiah(summary.totalIncome), labelPaint, boldDarkPaint)
        drawKpi(canvas, MARGIN + colW * 2 + 10f, y + 22f, "Total Pengeluaran", Formatters.formatRupiah(summary.totalExpense), labelPaint, boldDarkPaint)
        drawKpi(canvas, MARGIN + colW * 3 + 10f, y + 22f, endTitle, Formatters.formatRupiah(endValue), labelPaint, boldDarkPaint)

        y += 82f

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(MARGIN, topY, PAGE_WIDTH - MARGIN, topY + 24f, tableHeaderBgPaint)
            c.drawText("No", MARGIN + 6f, topY + 15f, tableHeaderTextPaint)
            c.drawText("Tanggal & Jam", MARGIN + 30f, topY + 15f, tableHeaderTextPaint)
            c.drawText("Kategori", MARGIN + 132f, topY + 15f, tableHeaderTextPaint)
            c.drawText("Sumber Dana", MARGIN + 228f, topY + 15f, tableHeaderTextPaint)
            c.drawText("Catatan", MARGIN + 318f, topY + 15f, tableHeaderTextPaint)
            val rightAlignedHeader = Paint(tableHeaderTextPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Nominal", PAGE_WIDTH - MARGIN - 8f, topY + 15f, rightAlignedHeader)
            return topY + 24f
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawText(
                "Dompet Bulanan (by Rafline Dev) • Halaman $pNum",
                MARGIN,
                PAGE_HEIGHT - 18f,
                labelPaint
            )
        }

        y = drawTableHeader(canvas, y)

        sortedTx.forEachIndexed { index, tx ->
            if (y > PAGE_HEIGHT - 74f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN
                y = drawTableHeader(canvas, y)
            }

            val rowHeight = 22f
            if (index % 2 == 1) {
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, altRowPaint)
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, borderPaint)

            canvas.drawText("${index + 1}", MARGIN + 6f, y + 14.5f, cellPaint)
            canvas.drawText(
                Formatters.formatDateTime(tx.timestampMillis).take(18),
                MARGIN + 30f,
                y + 14.5f,
                cellPaint
            )
            canvas.drawText(tx.categoryName.take(15), MARGIN + 132f, y + 14.5f, cellPaint)
            canvas.drawText(tx.walletName.take(14), MARGIN + 228f, y + 14.5f, cellPaint)
            canvas.drawText(formatNoteForPdf(tx), MARGIN + 318f, y + 14.5f, cellPaint)

            val isExpense = tx.type == TransactionType.EXPENSE
            val formattedAmt = if (isExpense) {
                "-${Formatters.formatRupiah(tx.amount)}"
            } else {
                "+${Formatters.formatRupiah(tx.amount)}"
            }
            canvas.drawText(
                formattedAmt,
                PAGE_WIDTH - MARGIN - 8f,
                y + 14.5f,
                if (isExpense) moneyExpensePaint else moneyIncomePaint
            )
            y += rowHeight
        }

        // Bottom TOTAL row
        if (y > PAGE_HEIGHT - 60f) {
            drawFooter(canvas, pageNumber)
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
        }
        val totalBg = Paint().apply { color = Color.parseColor("#CCFBF1") }
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 28f, totalBg)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 28f, borderPaint)
        canvas.drawText(
            "TOTAL (${sortedTx.size} Transaksi) • Masuk: ${Formatters.formatRupiah(summary.totalIncome)} | Keluar: ${Formatters.formatRupiah(summary.totalExpense)}",
            MARGIN + 8f,
            y + 17.5f,
            boldDarkPaint
        )
        val totalRightPaint = Paint(boldDarkPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(
            Formatters.formatRupiah(summary.totalIncome - summary.totalExpense, showSign = true),
            PAGE_WIDTH - MARGIN - 8f,
            y + 17.5f,
            totalRightPaint
        )

        drawFooter(canvas, pageNumber)
        doc.finishPage(page)

        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
    }

    internal fun formatNoteForPdf(tx: TransactionEntity): String {
        val baseNote = tx.note.trim()
        return if (!tx.receiptImagePath.isNullOrBlank()) {
            val badge = "(Ada Bukti Foto)"
            if (baseNote.isEmpty()) {
                badge
            } else {
                val maxBase = 13
                val clipped = if (baseNote.length > maxBase) baseNote.take(maxBase - 1) + "…" else baseNote
                "$clipped $badge"
            }
        } else {
            baseNote.ifEmpty { "-" }.take(26)
        }
    }

    private fun drawKpi(
        canvas: Canvas,
        x: Float,
        y: Float,
        title: String,
        value: String,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(title, x, y, labelPaint)
        canvas.drawText(value, x, y + 18f, valuePaint)
    }
}
