package com.example.export

import android.content.Context
import com.example.data.local.TransactionEntity
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.PeriodSummary
import com.example.domain.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxExporter {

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
        writeXlsx(outFile, summary, mode, transactions, profileLabel)
        return outFile
    }

    fun writeXlsx(
        outFile: File,
        summary: PeriodSummary,
        mode: ManagementMode,
        transactions: List<TransactionEntity>,
        profileLabel: String = "Semua Profil"
    ) {
        val sortedTx = transactions.sortedBy { it.timestampMillis }
        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml())
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zip, "xl/styles.xml", stylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", sheetXml(summary, mode, sortedTx, profileLabel))
        }
    }

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Default Extension="xml" ContentType="application/xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
            <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
            <sheets>
                <sheet name="Laporan Keuangan" sheetId="1" r:id="rId1"/>
            </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
            <numFmts count="1">
                <numFmt numFmtId="164" formatCode="&quot;Rp &quot;#,##0"/>
            </numFmts>
            <fonts count="4">
                <font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                <font><b/><sz val="14"/><color rgb="FF0D9488"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
            </fonts>
            <fills count="4">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF0D9488"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFE6FFFA"/></patternFill></fill>
            </fills>
            <borders count="2">
                <border><left/><right/><top/><bottom/><diagonal/></border>
                <border>
                    <left style="thin"><color rgb="FFD5DEE8"/></left>
                    <right style="thin"><color rgb="FFD5DEE8"/></right>
                    <top style="thin"><color rgb="FFD5DEE8"/></top>
                    <bottom style="thin"><color rgb="FFD5DEE8"/></bottom>
                    <diagonal/>
                </border>
            </borders>
            <cellStyleXfs count="1">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
            </cellStyleXfs>
            <cellXfs count="6">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>
                <xf numFmtId="0" fontId="1" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
                <xf numFmtId="0" fontId="2" fillId="0" borderId="0" applyFont="1"/>
                <xf numFmtId="164" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>
                <xf numFmtId="164" fontId="3" fillId="3" borderId="1" applyFont="1" applyFill="1" applyNumberFormat="1" applyBorder="1"/>
                <xf numFmtId="0" fontId="3" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
            </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun sheetXml(
        summary: PeriodSummary,
        mode: ManagementMode,
        transactions: List<TransactionEntity>,
        profileLabel: String
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append(
            """<cols>
                <col min="1" max="1" width="6" customWidth="1"/>
                <col min="2" max="2" width="22" customWidth="1"/>
                <col min="3" max="3" width="14" customWidth="1"/>
                <col min="4" max="4" width="20" customWidth="1"/>
                <col min="5" max="5" width="18" customWidth="1"/>
                <col min="6" max="6" width="32" customWidth="1"/>
                <col min="7" max="7" width="18" customWidth="1"/>
            </cols>"""
        )
        sb.append("<sheetData>")

        var row = 1
        sb.append(textRow(row++, listOf("DOMPET BULANAN - LAPORAN KEUANGAN"), style = 2))
        sb.append(textRow(row++, listOf("Profil Keuangan", profileLabel), style = 5))
        sb.append(textRow(row++, listOf("Periode", summary.periodLabel), style = 5))
        sb.append(textRow(row++, listOf("Mode Kelola", mode.title), style = 0))

        if (mode == ManagementMode.INITIAL_BALANCE || mode == ManagementMode.COMBINED) {
            sb.append(summaryMoneyRow(row++, "Saldo Awal Bulan", summary.initialBalance))
        }
        if (mode == ManagementMode.BUDGET_LIMIT || mode == ManagementMode.COMBINED) {
            sb.append(summaryMoneyRow(row++, "Batas Pengeluaran Bulanan", summary.monthlyLimit))
        }
        sb.append(summaryMoneyRow(row++, "Total Pemasukan", summary.totalIncome))
        sb.append(summaryMoneyRow(row++, "Total Pengeluaran", summary.totalExpense))
        val sisaLabel = if (mode == ManagementMode.BUDGET_LIMIT) "Sisa Kuota Batas" else "Sisa Saldo Akhir"
        val sisaValue = if (mode == ManagementMode.BUDGET_LIMIT) summary.remainingBudget else summary.remainingBalance
        sb.append(summaryMoneyRow(row++, sisaLabel, sisaValue))

        row++ // blank separator row

        // Table Header
        sb.append(
            textRow(
                row++,
                listOf("No", "Tanggal & Jam", "Tipe", "Kategori", "Sumber Dana", "Catatan", "Nominal (Rp)"),
                style = 1
            )
        )

        // Transaction rows
        transactions.forEachIndexed { idx, tx ->
            val signedAmount = if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount
            val typeLabel = if (tx.type == TransactionType.EXPENSE) "Pengeluaran" else "Pemasukan"
            sb.append("<row r=\"$row\">")
            sb.append(numCell(colLetter(1), row, (idx + 1).toLong(), 0))
            sb.append(strCell(colLetter(2), row, Formatters.formatDateTime(tx.timestampMillis), 0))
            sb.append(strCell(colLetter(3), row, typeLabel, 0))
            sb.append(strCell(colLetter(4), row, tx.categoryName, 0))
            sb.append(strCell(colLetter(5), row, tx.walletName, 0))
            sb.append(strCell(colLetter(6), row, tx.note.ifBlank { "-" }, 0))
            sb.append(numCell(colLetter(7), row, signedAmount, 3))
            sb.append("</row>")
            row++
        }

        // Bottom TOTAL row
        val netFlow = summary.totalIncome - summary.totalExpense
        sb.append("<row r=\"$row\">")
        sb.append(strCell(colLetter(1), row, "", 5))
        sb.append(strCell(colLetter(2), row, "TOTAL PERIODE", 5))
        sb.append(strCell(colLetter(3), row, "Masuk: ${Formatters.formatRupiah(summary.totalIncome)}", 5))
        sb.append(strCell(colLetter(4), row, "Keluar: ${Formatters.formatRupiah(summary.totalExpense)}", 5))
        sb.append(strCell(colLetter(5), row, "${transactions.size} Transaksi", 5))
        sb.append(strCell(colLetter(6), row, "Selisih Netto", 5))
        sb.append(numCell(colLetter(7), row, netFlow, 4))
        sb.append("</row>")

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun summaryMoneyRow(row: Int, label: String, amount: Long): String {
        return buildString {
            append("<row r=\"$row\">")
            append(strCell("A", row, label, 5))
            append(numCell("B", row, amount, 4))
            append("</row>")
        }
    }

    private fun textRow(row: Int, values: List<String>, style: Int): String {
        return buildString {
            append("<row r=\"$row\">")
            values.forEachIndexed { index, value ->
                append(strCell(colLetter(index + 1), row, value, style))
            }
            append("</row>")
        }
    }

    private fun strCell(col: String, row: Int, text: String, style: Int): String {
        return "<c r=\"$col$row\" s=\"$style\" t=\"inlineStr\"><is><t>${escapeXml(text)}</t></is></c>"
    }

    private fun numCell(col: String, row: Int, value: Long, style: Int): String {
        return "<c r=\"$col$row\" s=\"$style\" t=\"n\"><v>$value</v></c>"
    }

    private fun colLetter(index1Based: Int): String {
        return ('A'.code + index1Based - 1).toChar().toString()
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
