package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.PeriodFilterType
import com.example.ui.components.AppTopHeader
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ProfileSwitcherBar
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.SoftCard
import com.example.ui.components.TransactionDetailSheet
import com.example.ui.components.TransactionItemRow
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.IncomeMint
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.viewmodel.FilterState
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onToggleTheme: () -> Unit,
    onUpdateFilter: ((FilterState) -> FilterState) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToHome() }

    val isDark = LocalIsDarkTheme.current
    val filter = uiState.filterState
    val summary = uiState.filteredSummary
    var showSpecificDatePicker by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var previewingReceiptTx by remember { mutableStateOf<TransactionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTopHeader(
            title = "Riwayat & Analisis",
            subtitle = "${uiState.settings.managementMode.title} • Dompet Bulanan • ${summary.periodLabel}",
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

            // Period Filter Type 2x2 Grid
            item {
                PeriodSelectorCard(
                    filter = filter,
                    onUpdateFilter = onUpdateFilter,
                    onOpenSpecificDate = { showSpecificDatePicker = true },
                    onOpenDateRange = { showDateRangePicker = true }
                )
            }

            // Compact Search Bar (44.dp) & Side-by-side Category / Wallet Dropdowns
            item {
                var catExpanded by remember { mutableStateOf(false) }
                var walletExpanded by remember { mutableStateOf(false) }
                val distinctCategories = remember(uiState.categories) {
                    uiState.categories.distinctBy { it.name }
                }
                val selectedWalletName = remember(uiState.wallets, filter.selectedWalletId) {
                    uiState.wallets.firstOrNull { it.id == filter.selectedWalletId }?.name
                }

                SoftCard(cornerRadius = 14.dp, contentPadding = 10.dp) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = "Cari",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (filter.searchQuery.isEmpty()) {
                                    Text(
                                        text = "Cari catatan, kategori, atau dompet...",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = filter.searchQuery,
                                    onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("history_search_input")
                                )
                            }
                            if (filter.searchQuery.isNotEmpty()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onUpdateFilter { it.copy(searchQuery = "") } }
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Hapus pencarian",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Category Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            CompactDropdownTrigger(
                                label = filter.selectedCategoryName ?: "Semua Kategori",
                                isActive = filter.selectedCategoryName != null,
                                onClick = { catExpanded = true },
                                modifier = Modifier.testTag("history_category_dropdown")
                            )
                            DropdownMenu(
                                expanded = catExpanded,
                                onDismissRequest = { catExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Semua Kategori") },
                                    trailingIcon = {
                                        if (filter.selectedCategoryName == null) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        onUpdateFilter { it.copy(selectedCategoryName = null) }
                                        catExpanded = false
                                    }
                                )
                                distinctCategories.forEach { cat ->
                                    val selected = filter.selectedCategoryName == cat.name
                                    DropdownMenuItem(
                                        text = { Text(cat.name) },
                                        trailingIcon = {
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        onClick = {
                                            onUpdateFilter { it.copy(selectedCategoryName = cat.name) }
                                            catExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Wallet Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            CompactDropdownTrigger(
                                label = selectedWalletName ?: "Semua Dompet",
                                isActive = filter.selectedWalletId != null,
                                onClick = { walletExpanded = true },
                                modifier = Modifier.testTag("history_wallet_dropdown")
                            )
                            DropdownMenu(
                                expanded = walletExpanded,
                                onDismissRequest = { walletExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Semua Dompet") },
                                    trailingIcon = {
                                        if (filter.selectedWalletId == null) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        onUpdateFilter { it.copy(selectedWalletId = null) }
                                        walletExpanded = false
                                    }
                                )
                                uiState.wallets.forEach { wallet ->
                                    val selected = filter.selectedWalletId == wallet.id
                                    DropdownMenuItem(
                                        text = { Text(wallet.name) },
                                        trailingIcon = {
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        onClick = {
                                            onUpdateFilter { it.copy(selectedWalletId = wallet.id) }
                                            walletExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Period Summary Card
            item {
                SoftCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Ringkasan • ${summary.periodLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pemasukan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(summary.totalIncome),
                                style = MoneyTextStyle.copy(fontSize = 14.sp),
                                color = if (isDark) IncomeMint else IncomeEmerald
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pengeluaran",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(summary.totalExpense),
                                style = MoneyTextStyle.copy(fontSize = 14.sp),
                                color = if (isDark) ExpenseCoralDark else ExpenseCoral
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val endLabel = if (uiState.settings.managementMode == ManagementMode.BUDGET_LIMIT) {
                                "Sisa Batas"
                            } else {
                                "Selisih/Sisa"
                            }
                            val endValue = if (uiState.settings.managementMode == ManagementMode.BUDGET_LIMIT) {
                                summary.remainingBudget
                            } else {
                                summary.totalIncome - summary.totalExpense
                            }
                            Text(
                                text = endLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(endValue, showSign = endLabel != "Sisa Batas"),
                                style = MoneyTextStyle.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Donut & Category Breakdown Chart
            item {
                CategoryDonutChart(
                    breakdown = uiState.categoryBreakdown,
                    totalExpense = summary.totalExpense
                )
            }

            // Filtered Transactions List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Transaksi (${uiState.filteredTransactions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (uiState.filteredTransactions.isEmpty()) {
                item {
                    SoftCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Tidak ada transaksi yang cocok dengan filter periode ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            } else {
                val showProfileBadges = filter.selectedProfileId == null && uiState.budgetProfiles.size > 1
                items(uiState.filteredTransactions, key = { it.id }) { tx ->
                    val txProfile = if (showProfileBadges) {
                        uiState.budgetProfiles.firstOrNull { it.id == tx.profileId }
                    } else {
                        null
                    }
                    TransactionItemRow(
                        transaction = tx,
                        onClick = { detailTx = tx },
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { deletingTx = tx },
                        onPreviewReceipt = { previewingReceiptTx = tx },
                        profileBadgeName = txProfile?.name,
                        profileBadgeColorHex = txProfile?.colorHex
                    )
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
private fun CompactDropdownTrigger(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun PeriodSelectorCard(
    filter: FilterState,
    onUpdateFilter: ((FilterState) -> FilterState) -> Unit,
    onOpenSpecificDate: () -> Unit,
    onOpenDateRange: () -> Unit
) {
    SoftCard(cornerRadius = 14.dp, contentPadding = 10.dp) {
        val rows = listOf(
            listOf(PeriodFilterType.TODAY, PeriodFilterType.SPECIFIC_DATE),
            listOf(PeriodFilterType.DATE_RANGE, PeriodFilterType.MONTHLY)
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { type ->
                        val selected = filter.periodType == type
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdateFilter { it.copy(periodType = type) } }
                                .testTag("period_tab_${type.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (filter.periodType) {
            PeriodFilterType.TODAY -> {
                Text(
                    text = "Menampilkan transaksi untuk hari ini: ${Formatters.formatDayHeader(System.currentTimeMillis())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PeriodFilterType.SPECIFIC_DATE -> {
                OutlinedButton(
                    onClick = onOpenSpecificDate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pick_specific_date_button")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tanggal Dipilih: ${Formatters.formatDateShort(filter.specificDateMillis)}")
                }
            }
            PeriodFilterType.DATE_RANGE -> {
                OutlinedButton(
                    onClick = onOpenDateRange,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pick_date_range_button")
                ) {
                    Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${Formatters.formatDateShort(minOf(filter.rangeStartMillis, filter.rangeEndMillis))} s/d ${Formatters.formatDateShort(maxOf(filter.rangeStartMillis, filter.rangeEndMillis))}"
                    )
                }
            }
            PeriodFilterType.MONTHLY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, filter.selectedYear)
                                set(Calendar.MONTH, filter.selectedMonthZeroBased)
                                add(Calendar.MONTH, -1)
                            }
                            onUpdateFilter {
                                it.copy(
                                    selectedYear = cal.get(Calendar.YEAR),
                                    selectedMonthZeroBased = cal.get(Calendar.MONTH)
                                )
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_month_button")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Bulan sebelumnya")
                    }
                    Text(
                        text = Formatters.formatMonthYear(filter.selectedYear, filter.selectedMonthZeroBased),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, filter.selectedYear)
                                set(Calendar.MONTH, filter.selectedMonthZeroBased)
                                add(Calendar.MONTH, 1)
                            }
                            onUpdateFilter {
                                it.copy(
                                    selectedYear = cal.get(Calendar.YEAR),
                                    selectedMonthZeroBased = cal.get(Calendar.MONTH)
                                )
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("next_month_button")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Bulan berikutnya")
                    }
                }
            }
        }
    }
}
