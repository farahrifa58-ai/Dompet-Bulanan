package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.domain.BudgetAlertLevel
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.TransactionType
import com.example.domain.WalletSummary
import com.example.ui.components.AppTopHeader
import com.example.ui.components.BudgetProfileEditorSheet
import com.example.ui.components.BudgetWarningBanner
import com.example.ui.components.MarkSchedulePaidDialog
import com.example.ui.components.MonthlyScheduleEditorSheet
import com.example.ui.components.MonthlyScheduleRowCard
import com.example.ui.components.MonthlySchedulesModalSheet
import com.example.ui.components.ProfileSwitcherBar
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.RupiahAmountField
import com.example.ui.components.SoftCard
import com.example.ui.components.TransactionDetailSheet
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.walletIcon
import com.example.ui.theme.DangerBrightRed
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.IncomeMint
import com.example.ui.theme.LightShadowDark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.WarningOrange
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar

private enum class HomeSegment(val label: String) {
    TRANSACTIONS("Transaksi"),
    SCHEDULES("Jadwal & Tagihan"),
    WALLETS("Dompet")
}

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onToggleTheme: () -> Unit,
    onSelectHomeProfile: (Long) -> Unit,
    onCreateBudgetProfile: (name: String, initialBalance: Long, monthlyLimit: Long, colorHex: Long) -> Unit,
    onUpdateBudgetProfile: (BudgetProfileEntity) -> Unit,
    onDeleteBudgetProfile: (Long) -> Unit,
    onOpenAddTransaction: (TransactionType) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onUseTemplate: (RecurringTemplateEntity) -> Unit,
    onSaveMonthTargets: (initialBalance: Long, monthlyLimit: Long) -> Unit,
    onSaveSchedule: (
        existingId: Long?,
        title: String,
        dueDayOfMonth: Int,
        estimatedAmount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        note: String,
        isActive: Boolean,
        lastPaidYearMonth: String?
    ) -> Unit,
    onToggleScheduleActive: (MonthlyScheduleEntity, Boolean) -> Unit,
    onMarkSchedulePaid: (MonthlyScheduleEntity, Boolean, Long?) -> Unit,
    onUnmarkSchedulePaid: (MonthlyScheduleEntity) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onOpenWalletInHistory: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val summary = uiState.homeSummary
    val mode = uiState.settings.managementMode
    val activeProfile = uiState.activeProfile
    val activeProfileId = activeProfile?.id ?: 1L
    val profileAccent = Color(activeProfile?.colorHex ?: 0xFF0D9488)

    var selectedSegment by rememberSaveable { mutableStateOf(HomeSegment.TRANSACTIONS) }
    var showEditTargetsDialog by remember { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<BudgetProfileEntity?>(null) }

    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showSchedulesSheet by remember { mutableStateOf(false) }
    var showScheduleEditor by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<MonthlyScheduleEntity?>(null) }
    var markPaidSchedule by remember { mutableStateOf<MonthlyScheduleEntity?>(null) }
    var selectedWalletIdForSheet by remember { mutableStateOf<Long?>(null) }
    var previewingReceiptTx by remember { mutableStateOf<TransactionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTopHeader(
            title = stringResource(R.string.app_name),
            subtitle = "${summary.periodLabel} • ${activeProfile?.name ?: "Keuangan Bulanan A"}",
            isDark = isDark,
            onToggleTheme = onToggleTheme
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Horizontal Finance Profile Switcher
            item {
                ProfileSwitcherBar(
                    profiles = uiState.budgetProfiles,
                    selectedProfileId = activeProfile?.id,
                    includeAllOption = false,
                    onSelectProfile = { id ->
                        if (id != null) onSelectHomeProfile(id)
                    },
                    onCreateProfile = {
                        editingProfile = null
                        showProfileEditor = true
                    },
                    onEditActiveProfile = { profile ->
                        editingProfile = profile
                        showProfileEditor = true
                    }
                )
            }

            // 2. Top-of-screen Bright Warning Banner (80-99% Yellow/Orange, >=100% Red)
            if (summary.alertState.level != BudgetAlertLevel.SAFE) {
                item {
                    BudgetWarningBanner(alertState = summary.alertState)
                }
            }

            // 3. Compact Unified Hero Card for Active Profile
            item {
                val animatedProgress by animateFloatAsState(
                    targetValue = summary.usagePercentage.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 600),
                    label = "heroBudgetProgress"
                )
                val barColor = when (summary.alertState.level) {
                    BudgetAlertLevel.EXCEEDED_100 -> DangerBrightRed
                    BudgetAlertLevel.WARNING_80_99 -> WarningOrange
                    BudgetAlertLevel.SAFE -> MaterialTheme.colorScheme.primary
                }
                val isLimitOnly = mode == ManagementMode.BUDGET_LIMIT
                val heroLabel = if (isLimitOnly) "Sisa Kuota Bulan Ini" else "Sisa Saldo Saat Ini"
                val heroAmount = if (isLimitOnly) summary.remainingBudget else summary.remainingBalance
                val heroColor = when {
                    heroAmount >= 0L -> MaterialTheme.colorScheme.primary
                    isDark -> ExpenseCoralDark
                    else -> ExpenseCoral
                }

                SoftCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = profileAccent.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(profileAccent)
                                    )
                                    Text(
                                        text = activeProfile?.name ?: "Keuangan Bulanan A",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp
                                        ),
                                        color = profileAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = mode.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showEditTargetsDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("edit_targets_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Atur saldo awal dan batas",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = heroLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatRupiah(heroAmount),
                        style = MoneyTextStyle.copy(fontSize = 27.sp),
                        color = heroColor,
                        modifier = Modifier.testTag("home_remaining_balance")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniMetricBox(
                            label = if (isLimitOnly) "Batas Bulan" else "Saldo Awal",
                            value = Formatters.formatRupiah(
                                if (isLimitOnly) summary.monthlyLimit else summary.initialBalance
                            ),
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricBox(
                            label = "Pemasukan",
                            value = Formatters.formatRupiah(summary.totalIncome),
                            valueColor = if (isDark) IncomeMint else IncomeEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricBox(
                            label = "Pengeluaran",
                            value = Formatters.formatRupiah(summary.totalExpense),
                            valueColor = if (isDark) ExpenseCoralDark else ExpenseCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (mode == ManagementMode.BUDGET_LIMIT || mode == ManagementMode.COMBINED) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Batas Bulanan: ${Formatters.formatRupiah(summary.totalExpense)} / ${Formatters.formatRupiah(summary.monthlyLimit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${summary.alertState.percentage}%",
                                style = MoneyTextStyle.copy(fontSize = 12.sp),
                                color = barColor
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (summary.remainingBudget >= 0) {
                                    "Sisa kuota: ${Formatters.formatRupiah(summary.remainingBudget)}"
                                } else {
                                    "Melebihi batas: ${Formatters.formatRupiah(kotlin.math.abs(summary.remainingBudget))}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.remainingBudget >= 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    ExpenseCoral
                                }
                            )
                            Text(
                                text = "Aman: ${Formatters.formatRupiah(summary.safeDailyAllowance)}/hr (${summary.daysRemaining} hr)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Primary Action Buttons: + Catat Pengeluaran & + Tambah Pemasukan
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenAddTransaction(TransactionType.EXPENSE) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) ExpenseCoralDark else ExpenseCoral,
                            contentColor = if (isDark) Color(0xFF1F060B) else Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_add_expense_button")
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_add_expense),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = { onOpenAddTransaction(TransactionType.INCOME) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_add_income_button")
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_add_income),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 5. Segmented Switcher (Transaksi | Jadwal & Tagihan | Dompet)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HomeSegment.entries.forEach { segment ->
                            val selected = selectedSegment == segment
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    Color.Transparent
                                },
                                shadowElevation = if (selected && !isDark) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedSegment = segment }
                                    .testTag("home_segment_${segment.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = segment.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Active Tab Content
            when (selectedSegment) {
                HomeSegment.TRANSACTIONS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Transaksi Hari Ini (${uiState.todayTransactions.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Keluar: ${Formatters.formatRupiah(uiState.todayExpense)}",
                                style = MoneyTextStyle.copy(fontSize = 12.sp),
                                color = if (isDark) ExpenseCoralDark else ExpenseCoral
                            )
                        }
                    }

                    if (uiState.todayTransactions.isEmpty()) {
                        item {
                            SoftCard(
                                cornerRadius = 20.dp,
                                contentPadding = 16.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Belum ada transaksi hari ini di ${activeProfile?.name ?: "profil ini"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Gunakan tombol + Catat Pengeluaran atau buka tab Jadwal & Tagihan untuk mencatat tagihan rutin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(uiState.todayTransactions, key = { it.id }) { tx ->
                            TransactionItemRow(
                                transaction = tx,
                                onClick = { detailTx = tx },
                                onEdit = { onEditTransaction(tx) },
                                onDelete = { deletingTx = tx },
                                onPreviewReceipt = { previewingReceiptTx = tx }
                            )
                        }
                    }
                }

                HomeSegment.SCHEDULES -> {
                    item {
                        val activeSchedules = uiState.homeMonthlySchedules.filter { it.isActive }
                        if (activeSchedules.isNotEmpty()) {
                            val currentYm = Formatters.currentYearMonthKey()
                            val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                            val unpaid = activeSchedules.filter { it.lastPaidYearMonth != currentYm }
                            val candidatePool = unpaid.ifEmpty { activeSchedules }
                            val nearest = candidatePool.minByOrNull { sched ->
                                if (sched.dueDayOfMonth >= todayDay) {
                                    sched.dueDayOfMonth - todayDay
                                } else {
                                    (31 - todayDay) + sched.dueDayOfMonth
                                }
                            } ?: activeSchedules.first()

                            val orangeIconColor = Color(0xFFF97316)
                            val orangeTitleColor = if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
                            val orangeBgColor = if (isDark) Color(0xFF24160D) else Color(0xFFFFF7ED)
                            val orangeBorderColor = if (isDark) Color(0xFF9A3412) else Color(0xFFFDBA74)
                            val cardShape = RoundedCornerShape(18.dp)
                            val shadowModifier = if (!isDark) {
                                Modifier.shadow(
                                    elevation = 5.dp,
                                    shape = cardShape,
                                    ambientColor = LightShadowDark,
                                    spotColor = LightShadowDark
                                )
                            } else {
                                Modifier
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(shadowModifier)
                                    .clip(cardShape)
                                    .clickable { showSchedulesSheet = true }
                                    .testTag("home_compact_schedule_card"),
                                shape = cardShape,
                                color = orangeBgColor,
                                border = BorderStroke(1.dp, orangeBorderColor)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(orangeIconColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = "Jadwal Bayar Bulanan",
                                            tint = orangeIconColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Jadwal Bayar (${activeSchedules.size} Aktif)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = orangeTitleColor
                                        )
                                        Text(
                                            text = "Terdekat: ${nearest.title} (Tgl ${nearest.dueDayOfMonth}) • Alarm 07:00 & 20:00",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = orangeTitleColor.copy(alpha = 0.9f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Buka semua jadwal",
                                        tint = orangeTitleColor
                                    )
                                }
                            }
                        } else {
                            SoftCard(
                                cornerRadius = 18.dp,
                                contentPadding = 14.dp,
                                onClick = {
                                    editingSchedule = null
                                    showScheduleEditor = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_compact_schedule_empty_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = "Tambah jadwal bayar bulanan",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Jadwal Bayar Bulanan",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Belum ada jadwal untuk profil ini • Ketuk untuk tambah",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Tambah jadwal",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daftar Jadwal (${uiState.homeMonthlySchedules.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(
                                onClick = {
                                    editingSchedule = null
                                    showScheduleEditor = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Tambah Jadwal", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    items(uiState.homeMonthlySchedules, key = { "home_sched_${it.id}" }) { sched ->
                        MonthlyScheduleRowCard(
                            schedule = sched,
                            onToggleActive = { active -> onToggleScheduleActive(sched, active) },
                            onClickMarkPaid = { markPaidSchedule = sched },
                            onClickUnmarkPaid = { onUnmarkSchedulePaid(sched) },
                            onEdit = {
                                editingSchedule = sched
                                showScheduleEditor = true
                            },
                            onDelete = { onDeleteSchedule(sched.id) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Template Tagihan (1-Klik)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(
                                onClick = onOpenSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Kelola di Pengaturan", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (uiState.homeTemplates.isEmpty()) {
                        item {
                            SoftCard(
                                cornerRadius = 16.dp,
                                contentPadding = 14.dp,
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Belum ada template 1-klik untuk profil ini. Tambahkan dari Pengaturan → Template Tagihan Rutin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.homeTemplates, key = { "tpl_${it.id}" }) { template ->
                                    SoftCard(
                                        cornerRadius = 16.dp,
                                        contentPadding = 12.dp,
                                        onClick = { onUseTemplate(template) },
                                        modifier = Modifier
                                            .width(156.dp)
                                            .testTag("template_card_${template.id}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ReceiptLong,
                                                contentDescription = template.title,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = template.title,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = Formatters.formatRupiah(template.amount),
                                            style = MoneyTextStyle.copy(fontSize = 14.sp),
                                            color = if (isDark) ExpenseCoralDark else ExpenseCoral
                                        )
                                        Text(
                                            text = "Ketuk catat • ${template.walletName}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HomeSegment.WALLETS -> {
                    item {
                        Text(
                            text = "Sumber Dana • ${activeProfile?.name ?: "Profil Aktif"}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    items(uiState.walletSummaries, key = { "home_wallet_${it.walletId}" }) { wallet ->
                        val netFlow = wallet.currentBalance
                        SoftCard(
                            cornerRadius = 18.dp,
                            contentPadding = 14.dp,
                            onClick = { selectedWalletIdForSheet = wallet.walletId },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_wallet_card_${wallet.walletId}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = walletIcon(wallet.iconKey, wallet.walletName),
                                        contentDescription = wallet.walletName,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = wallet.walletName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Masuk ${Formatters.formatRupiah(wallet.totalIncome)} • Keluar ${Formatters.formatRupiah(wallet.totalExpense)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatRupiah(netFlow, showSign = false),
                                        style = MoneyTextStyle.copy(fontSize = 14.sp),
                                        color = if (netFlow >= 0) MaterialTheme.colorScheme.onSurface else ExpenseCoral
                                    )
                                    Text(
                                        text = "Lihat rincian",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showEditTargetsDialog) {
        EditMonthlyTargetsDialog(
            profileName = activeProfile?.name ?: "Profil Ini",
            currentBalance = summary.initialBalance,
            currentLimit = summary.monthlyLimit,
            onDismiss = { showEditTargetsDialog = false },
            onSave = { bal, lim ->
                onSaveMonthTargets(bal, lim)
                showEditTargetsDialog = false
            }
        )
    }

    if (showProfileEditor) {
        val currentEdit = editingProfile
        BudgetProfileEditorSheet(
            editingProfile = currentEdit,
            canDelete = currentEdit != null && !currentEdit.isDefault && uiState.budgetProfiles.size > 1,
            onDismiss = {
                showProfileEditor = false
                editingProfile = null
            },
            onSave = { name, bal, lim, colorHex ->
                if (currentEdit == null) {
                    onCreateBudgetProfile(name, bal, lim, colorHex)
                } else {
                    onUpdateBudgetProfile(
                        currentEdit.copy(
                            name = name,
                            initialBalance = bal,
                            monthlyLimit = lim,
                            colorHex = colorHex
                        )
                    )
                }
            },
            onDelete = onDeleteBudgetProfile
        )
    }

    if (showSchedulesSheet) {
        MonthlySchedulesModalSheet(
            schedules = uiState.homeMonthlySchedules,
            onDismiss = { showSchedulesSheet = false },
            onAddSchedule = {
                editingSchedule = null
                showScheduleEditor = true
            },
            onEditSchedule = { sched ->
                editingSchedule = sched
                showScheduleEditor = true
            },
            onDeleteSchedule = onDeleteSchedule,
            onToggleActive = onToggleScheduleActive,
            onClickMarkPaid = { sched -> markPaidSchedule = sched },
            onClickUnmarkPaid = onUnmarkSchedulePaid
        )
    }

    if (showScheduleEditor) {
        MonthlyScheduleEditorSheet(
            editingSchedule = editingSchedule,
            expenseCategories = uiState.categories.filter { it.type == TransactionType.EXPENSE },
            wallets = uiState.wallets,
            onDismiss = {
                showScheduleEditor = false
                editingSchedule = null
            },
            onSave = onSaveSchedule
        )
    }

    markPaidSchedule?.let { sched ->
        MarkSchedulePaidDialog(
            schedule = sched,
            onDismiss = { markPaidSchedule = null },
            onConfirm = { alsoRecord, overrideAmt ->
                onMarkSchedulePaid(sched, alsoRecord, overrideAmt)
                markPaidSchedule = null
            }
        )
    }

    selectedWalletIdForSheet?.let { walletId ->
        val walletSummary = uiState.walletSummaries.firstOrNull { it.walletId == walletId }
        if (walletSummary != null) {
            val walletTxs = remember(uiState.allTransactions, walletId, activeProfileId) {
                uiState.allTransactions
                    .filter { it.walletId == walletId && it.profileId == activeProfileId }
                    .sortedByDescending { it.timestampMillis }
            }
            WalletTransactionsBottomSheet(
                wallet = walletSummary,
                transactions = walletTxs,
                onDismiss = { selectedWalletIdForSheet = null },
                onClickTransaction = { tx ->
                    selectedWalletIdForSheet = null
                    detailTx = tx
                },
                onEditTransaction = { tx ->
                    selectedWalletIdForSheet = null
                    onEditTransaction(tx)
                },
                onDeleteTransaction = { tx -> deletingTx = tx },
                onPreviewReceipt = { tx -> previewingReceiptTx = tx },
                onOpenInHistory = {
                    selectedWalletIdForSheet = null
                    onOpenWalletInHistory(walletId)
                }
            )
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
                Text(
                    "Hapus ${tx.categoryName} (${Formatters.formatRupiah(tx.amount)})? Saldo dan laporan akan otomatis disesuaikan."
                )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletTransactionsBottomSheet(
    wallet: WalletSummary,
    transactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onClickTransaction: (TransactionEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onPreviewReceipt: (TransactionEntity) -> Unit,
    onOpenInHistory: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = walletIcon(wallet.iconKey, wallet.walletName),
                            contentDescription = wallet.walletName,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = wallet.walletName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${transactions.size} transaksi tercatat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onOpenInHistory,
                    modifier = Modifier.testTag("wallet_sheet_open_history")
                ) {
                    Text("Filter di Riwayat")
                }
            }

            SoftCard(
                cornerRadius = 14.dp,
                contentPadding = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniMetricBox(
                        label = "Pemasukan",
                        value = Formatters.formatRupiah(wallet.totalIncome),
                        valueColor = if (isDark) IncomeMint else IncomeEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = "Pengeluaran",
                        value = Formatters.formatRupiah(wallet.totalExpense),
                        valueColor = if (isDark) ExpenseCoralDark else ExpenseCoral,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricBox(
                        label = "Arus Bersih",
                        value = Formatters.formatRupiah(wallet.currentBalance, showSign = true),
                        valueColor = if (wallet.currentBalance >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            if (isDark) ExpenseCoralDark else ExpenseCoral
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (transactions.isEmpty()) {
                SoftCard(
                    cornerRadius = 14.dp,
                    contentPadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada transaksi pemasukan atau pengeluaran untuk ${wallet.walletName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { "wallet_tx_${it.id}" }) { tx ->
                        TransactionItemRow(
                            transaction = tx,
                            onClick = { onClickTransaction(tx) },
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) },
                            onPreviewReceipt = { onPreviewReceipt(tx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MoneyTextStyle.copy(fontSize = 12.sp),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EditMonthlyTargetsDialog(
    profileName: String = "Bulan Ini",
    currentBalance: Long,
    currentLimit: Long,
    onDismiss: () -> Unit,
    onSave: (initialBalance: Long, monthlyLimit: Long) -> Unit
) {
    var balDigits by remember { mutableStateOf(currentBalance.toString()) }
    var limDigits by remember { mutableStateOf(currentLimit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Target • $profileName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RupiahAmountField(
                    rawDigits = balDigits,
                    onDigitsChange = { balDigits = it },
                    label = "Saldo Awal",
                    showQuickChips = false,
                    testTag = "dialog_initial_balance_input"
                )
                RupiahAmountField(
                    rawDigits = limDigits,
                    onDigitsChange = { limDigits = it },
                    label = "Target Batas Pengeluaran Bulanan",
                    showQuickChips = false,
                    testTag = "dialog_monthly_limit_input"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        balDigits.toLongOrNull() ?: 0L,
                        (limDigits.toLongOrNull() ?: 3_000_000L).coerceAtLeast(100_000L)
                    )
                },
                modifier = Modifier.testTag("save_targets_dialog_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
