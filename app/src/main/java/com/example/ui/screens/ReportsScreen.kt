package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.local.TransactionEntity
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.TransactionType
import com.example.ui.components.AppTopHeader
import com.example.ui.components.ProfileSwitcherBar
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.SoftCard
import com.example.ui.components.TransactionDetailSheet
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.IncomeMint
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.viewmodel.ExportKind
import com.example.ui.viewmodel.FilterState
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    uiState: MainUiState,
    onToggleTheme: () -> Unit,
    onUpdateFilter: ((FilterState) -> FilterState) -> Unit,
    onGenerateExport: (ExportKind) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToHome() }

    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val filter = uiState.filterState
    val summary = uiState.filteredSummary
    val mode = uiState.settings.managementMode
    val selectedProfileName = remember(uiState.budgetProfiles, filter.selectedProfileId) {
        uiState.budgetProfiles.firstOrNull { it.id == filter.selectedProfileId }?.name ?: "Semua Profil"
    }
    val sortedTx = remember(uiState.filteredTransactions) {
        uiState.filteredTransactions.sortedBy { it.timestampMillis }
    }

    var showSpecificDatePicker by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var previewingReceiptTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val export = uiState.latestExport
        if (uri != null && export != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    export.file.inputStream().use { it.copyTo(os) }
                }
            }.onSuccess {
                onShowMessage("File ${export.displayName} berhasil disimpan ke HP!")
            }.onFailure { err ->
                onShowMessage("Gagal menyimpan file: ${err.localizedMessage}")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTopHeader(
            title = "Laporan & Ekspor Offline",
            subtitle = "${mode.title} • Dompet Bulanan • ${summary.periodLabel}",
            isDark = isDark,
            onToggleTheme = onToggleTheme
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Finance Profile Switcher (including "Semua Profil")
            item {
                ProfileSwitcherBar(
                    profiles = uiState.budgetProfiles,
                    selectedProfileId = filter.selectedProfileId,
                    includeAllOption = true,
                    onSelectProfile = { id ->
                        onUpdateFilter { it.copy(selectedProfileId = id) }
                    }
                )
            }

            // Period selector
            item {
                PeriodSelectorCard(
                    filter = filter,
                    onUpdateFilter = onUpdateFilter,
                    onOpenSpecificDate = { showSpecificDatePicker = true },
                    onOpenDateRange = { showDateRangePicker = true }
                )
            }

            // Export Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onGenerateExport(ExportKind.EXCEL) },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("export_excel_button")
                    ) {
                        Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Ekspor Excel (.xlsx)",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { onGenerateExport(ExportKind.PDF) },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Ekspor PDF (A4)",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (uiState.isBusy) {
                item {
                    SoftCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Menyiapkan dokumen laporan offline...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Latest Export Ready Card
            uiState.latestExport?.let { export ->
                item {
                    SoftCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Dokumen Siap: ${export.displayName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Anda dapat langsung mengirimkannya ke WhatsApp atau menyimpannya ke folder HP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        export.file
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = export.mimeType
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, export.displayName)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Bagikan Laporan via")
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("share_export_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan")
                            }

                            OutlinedButton(
                                onClick = { saveDocumentLauncher.launch(export.displayName) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("save_export_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan ke HP")
                            }
                        }
                    }
                }
            }

            // Report Preview Header & Summary
            item {
                SoftCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Pratinjau Laporan • Dompet Bulanan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Profil: $selectedProfileName • Periode: ${summary.periodLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val baseLabel = if (mode == ManagementMode.BUDGET_LIMIT) "Batas Bulanan" else "Saldo Awal"
                    val baseVal = if (mode == ManagementMode.BUDGET_LIMIT) summary.monthlyLimit else summary.initialBalance
                    val endLabel = if (mode == ManagementMode.BUDGET_LIMIT) "Sisa Kuota" else "Sisa Akhir"
                    val endVal = if (mode == ManagementMode.BUDGET_LIMIT) summary.remainingBudget else summary.remainingBalance

                    ReportSummaryLine(baseLabel, Formatters.formatRupiah(baseVal))
                    ReportSummaryLine("Total Pemasukan", Formatters.formatRupiah(summary.totalIncome))
                    ReportSummaryLine("Total Pengeluaran", Formatters.formatRupiah(summary.totalExpense))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ReportSummaryLine(endLabel, Formatters.formatRupiah(endVal), bold = true)
                }
            }

            // Table Header
            item {
                SoftCard(cornerRadius = 14.dp, contentPadding = 10.dp) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("No", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(26.dp))
                        Text("Tanggal & Kategori", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(
                            "Nominal",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(105.dp)
                        )
                    }
                }
            }

            if (sortedTx.isEmpty()) {
                item {
                    SoftCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Belum ada transaksi untuk periode laporan ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(sortedTx, key = { _, tx -> tx.id }) { idx, tx ->
                    val isExpense = tx.type == TransactionType.EXPENSE
                    val amtColor = when {
                        isExpense && isDark -> ExpenseCoralDark
                        isExpense -> ExpenseCoral
                        isDark -> IncomeMint
                        else -> IncomeEmerald
                    }
                    SoftCard(
                        cornerRadius = 14.dp,
                        contentPadding = 10.dp,
                        onClick = { detailTx = tx },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_tx_row_${tx.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MoneyTextStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${tx.categoryName} • ${tx.walletName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!tx.receiptImagePath.isNullOrBlank()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Receipt,
                                            contentDescription = "Memiliki bukti foto",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${Formatters.formatDateTime(tx.timestampMillis)}${if (tx.note.isNotBlank()) " • ${tx.note}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (isExpense) "-${Formatters.formatRupiah(tx.amount)}" else "+${Formatters.formatRupiah(tx.amount)}",
                                style = MoneyTextStyle.copy(fontSize = 12.sp),
                                color = amtColor,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(96.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Lihat detail transaksi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Bottom TOTAL row
            item {
                SoftCard(cornerRadius = 16.dp, contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL (${sortedTx.size} Transaksi)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = Formatters.formatRupiah(summary.totalIncome - summary.totalExpense, showSign = true),
                            style = MoneyTextStyle.copy(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showSpecificDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = filter.specificDateMillis)
        DatePickerDialog(
            onDismissRequest = { showSpecificDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        onUpdateFilter { it.copy(specificDateMillis = picked) }
                    }
                    showSpecificDatePicker = false
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { showSpecificDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filter.rangeStartMillis,
            initialSelectedEndDateMillis = filter.rangeEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = rangeState.selectedStartDateMillis
                    val e = rangeState.selectedEndDateMillis ?: s
                    if (s != null && e != null) {
                        onUpdateFilter { it.copy(rangeStartMillis = s, rangeEndMillis = e) }
                    }
                    showDateRangePicker = false
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Batal") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }

    detailTx?.let { tx ->
        val profile = uiState.budgetProfiles.firstOrNull { it.id == tx.profileId }
        TransactionDetailSheet(
            transaction = tx,
            profileName = profile?.name,
            profileColorHex = profile?.colorHex,
            onDismiss = { detailTx = null },
            onEdit = {
                detailTx = null
                onEditTransaction(tx)
            },
            onDelete = {
                detailTx = null
                deletingTx = tx
            },
            onPreviewReceipt = {
                previewingReceiptTx = tx
            }
        )
    }

    previewingReceiptTx?.let { tx ->
        ReceiptPreviewDialog(
            transaction = tx,
            onDismiss = { previewingReceiptTx = null }
        )
    }

    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            title = { Text("Hapus Transaksi?") },
            text = {
                Text("Hapus ${tx.categoryName} sebesar ${Formatters.formatRupiah(tx.amount)}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        deletingTx = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseCoral)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingTx = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ReportSummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MoneyTextStyle.copy(
                fontSize = if (bold) 15.sp else 13.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
