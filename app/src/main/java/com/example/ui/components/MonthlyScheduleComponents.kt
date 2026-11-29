package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.WalletEntity
import com.example.domain.Formatters
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.IncomeMint
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.WarningOrange
import java.util.Calendar

@Composable
fun MonthlyScheduleRowCard(
    schedule: MonthlyScheduleEntity,
    onToggleActive: (Boolean) -> Unit,
    onClickMarkPaid: () -> Unit,
    onClickUnmarkPaid: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val currentYm = Formatters.currentYearMonthKey()
    val isPaidThisMonth = schedule.lastPaidYearMonth == currentYm
    val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    val isDueOrOverdue = !isPaidThisMonth && schedule.isActive && todayDay >= schedule.dueDayOfMonth

    SoftCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        contentPadding = 12.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = schedule.title,
                        tint = if (isPaidThisMonth) {
                            if (isDark) IncomeMint else IncomeEmerald
                        } else if (isDueOrOverdue) {
                            WarningOrange
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = schedule.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Setiap tgl ${schedule.dueDayOfMonth} • ${schedule.categoryName} • ${schedule.walletName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = schedule.isActive,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.testTag("schedule_active_switch_${schedule.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val amountLabel = if (schedule.estimatedAmount > 0L) {
                        Formatters.formatRupiah(schedule.estimatedAmount)
                    } else {
                        "Nominal fleksibel"
                    }
                    Text(
                        text = amountLabel,
                        style = if (schedule.estimatedAmount > 0L) {
                            MoneyTextStyle.copy(fontSize = 14.sp)
                        } else {
                            MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        color = if (schedule.estimatedAmount > 0L) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusText = when {
                        isPaidThisMonth -> "Sudah Dibayar Bulan Ini"
                        !schedule.isActive -> "Jadwal Nonaktif"
                        isDueOrOverdue -> "Jatuh Tempo (Tgl ${schedule.dueDayOfMonth})"
                        else -> "Tgl ${schedule.dueDayOfMonth} tiap bulan"
                    }
                    val statusColor = when {
                        isPaidThisMonth -> if (isDark) IncomeMint else IncomeEmerald
                        !schedule.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                        isDueOrOverdue -> WarningOrange
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isPaidThisMonth) {
                        OutlinedButton(
                            onClick = onClickUnmarkPaid,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isDark) IncomeMint else IncomeEmerald),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 10.dp,
                                vertical = 0.dp
                            ),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("schedule_paid_badge_${schedule.id}")
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isDark) IncomeMint else IncomeEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Lunas",
                                color = if (isDark) IncomeMint else IncomeEmerald,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Button(
                            onClick = onClickMarkPaid,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 12.dp,
                                vertical = 0.dp
                            ),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("schedule_mark_paid_${schedule.id}")
                        ) {
                            Text(
                                text = "Tandai Lunas",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (onEdit != null) {
                        androidx.compose.foundation.layout.Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onEdit)
                                .testTag("edit_schedule_${schedule.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Edit jadwal",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        androidx.compose.foundation.layout.Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDelete)
                                .testTag("delete_schedule_${schedule.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus jadwal",
                                tint = ExpenseCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MonthlyScheduleEditorSheet(
    editingSchedule: MonthlyScheduleEntity?,
    expenseCategories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        dueDayOfMonth: Int,
        estimatedAmount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        note: String,
        isActive: Boolean,
        lastPaidYearMonth: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingSchedule) { mutableStateOf(editingSchedule?.title ?: "") }
    var dueDay by remember(editingSchedule) { mutableIntStateOf(editingSchedule?.dueDayOfMonth ?: 1) }
    var digits by remember(editingSchedule) {
        mutableStateOf(editingSchedule?.estimatedAmount?.takeIf { it > 0 }?.toString() ?: "")
    }
    var selectedCatId by remember(editingSchedule, expenseCategories) {
        val def = editingSchedule?.categoryId
            ?.takeIf { id -> expenseCategories.any { it.id == id } }
            ?: expenseCategories.firstOrNull { it.name.contains("Tagihan", true) }?.id
            ?: expenseCategories.firstOrNull()?.id ?: 0L
        mutableStateOf(def)
    }
    var selectedWalletId by remember(editingSchedule, wallets) {
        val def = editingSchedule?.walletId
            ?.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.firstOrNull()?.id ?: 0L
        mutableStateOf(def)
    }
    var note by remember(editingSchedule) { mutableStateOf(editingSchedule?.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingSchedule != null) "Edit Jadwal Bayar Bulanan" else "Tambah Jadwal Bayar Bulanan",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nama Tagihan / Pembayaran") },
                placeholder = { Text("Contoh: Listrik PLN, WiFi Rumah, Cicilan Motor") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
            )

            RupiahAmountField(
                rawDigits = digits,
                onDigitsChange = { digits = it },
                label = "Nominal Perkiraan (Opsional - kosongkan jika berubah-ubah)",
                placeholderText = "Kosongkan jika berubah-ubah",
                showQuickChips = true,
                testTag = "schedule_amount_input"
            )

            Text(
                text = "Tanggal Jatuh Tempo Setiap Bulan (Tgl $dueDay)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..31).forEach { day ->
                    val selected = dueDay == day
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(width = 40.dp, height = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { dueDay = day }
                            .testTag("schedule_day_$day")
                    ) {
                        Text(
                            text = day.toString(),
                            style = MoneyTextStyle.copy(fontSize = 13.sp),
                            textAlign = TextAlign.Center,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            Text("Kategori Default", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                expenseCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCatId == cat.id,
                        onClick = { selectedCatId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            Text("Sumber Dana Default", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                wallets.forEach { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text(w.name) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan (Opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val chosenCat = expenseCategories.firstOrNull { it.id == selectedCatId } ?: expenseCategories.firstOrNull()
            val chosenWallet = wallets.firstOrNull { it.id == selectedWalletId } ?: wallets.firstOrNull()
            val parsedAmount = digits.toLongOrNull() ?: 0L

            Button(
                onClick = {
                    if (chosenCat != null && chosenWallet != null && title.isNotBlank()) {
                        onSave(
                            editingSchedule?.id,
                            title,
                            dueDay,
                            parsedAmount.coerceAtLeast(0L),
                            chosenCat,
                            chosenWallet,
                            note,
                            editingSchedule?.isActive ?: true,
                            editingSchedule?.lastPaidYearMonth
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank() && chosenCat != null && chosenWallet != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_schedule_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (editingSchedule != null) "Simpan Jadwal" else "Tambah Jadwal Bulanan")
            }
        }
    }
}

@Composable
fun MarkSchedulePaidDialog(
    schedule: MonthlyScheduleEntity,
    onDismiss: () -> Unit,
    onConfirm: (alsoRecordExpense: Boolean, overrideAmount: Long?) -> Unit
) {
    val isFlexible = schedule.estimatedAmount <= 0L
    var customDigits by remember(schedule.id) { mutableStateOf("") }
    val customAmount = customDigits.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tandai '${schedule.title}' Lunas?") },
        text = {
            if (isFlexible) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Jadwal ini memiliki nominal fleksibel. Masukkan nominal tagihan bulan ini untuk langsung mencatat pengeluaran (${schedule.walletName}), atau pilih Lunas Saja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RupiahAmountField(
                        rawDigits = customDigits,
                        onDigitsChange = { customDigits = it },
                        label = "Nominal Tagihan Bulan Ini (Rp)",
                        showQuickChips = true,
                        testTag = "mark_paid_custom_amount_input"
                    )
                }
            } else {
                Text(
                    "Tandai pembayaran bulan ini lunas dan catat sebagai pengeluaran hari ini sebesar ${Formatters.formatRupiah(schedule.estimatedAmount)} (${schedule.walletName}) agar saldo dan batas bulanan otomatis terpotong?"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountToUse = if (isFlexible) customAmount else schedule.estimatedAmount
                    onConfirm(true, amountToUse)
                },
                enabled = !isFlexible || customAmount > 0L,
                modifier = Modifier.testTag("confirm_paid_and_record")
            ) {
                Text("Lunas & Catat Pengeluaran")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) { Text("Batal") }
                OutlinedButton(
                    onClick = { onConfirm(false, null) },
                    modifier = Modifier.testTag("confirm_paid_only")
                ) {
                    Text("Lunas Saja")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlySchedulesModalSheet(
    schedules: List<MonthlyScheduleEntity>,
    onDismiss: () -> Unit,
    onAddSchedule: () -> Unit,
    onEditSchedule: (MonthlyScheduleEntity) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onToggleActive: (MonthlyScheduleEntity, Boolean) -> Unit,
    onClickMarkPaid: (MonthlyScheduleEntity) -> Unit,
    onClickUnmarkPaid: (MonthlyScheduleEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jadwal Bayar Bulanan",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pengingat otomatis pukul 07:00 & 20:00 pada tanggal jatuh tempo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddSchedule,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("sheet_add_schedule_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah", fontSize = 13.sp)
                }
            }

            if (schedules.isEmpty()) {
                SoftCard(
                    cornerRadius = 14.dp,
                    contentPadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Belum ada jadwal bayar bulanan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tambahkan tagihan bulanan (listrik, air, internet, cicilan) agar diingatkan otomatis tiap bulan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                schedules.forEach { sched ->
                    MonthlyScheduleRowCard(
                        schedule = sched,
                        onToggleActive = { active -> onToggleActive(sched, active) },
                        onClickMarkPaid = { onClickMarkPaid(sched) },
                        onClickUnmarkPaid = { onClickUnmarkPaid(sched) },
                        onEdit = { onEditSchedule(sched) },
                        onDelete = { onDeleteSchedule(sched.id) }
                    )
                }
            }
        }
    }
}
