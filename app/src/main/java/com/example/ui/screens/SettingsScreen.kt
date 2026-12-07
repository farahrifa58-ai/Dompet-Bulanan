package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.WalletEntity
import com.example.domain.AppNotificationSound
import com.example.domain.BackupPreview
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.SoundSource
import com.example.domain.TransactionType
import com.example.notification.DailyReminderScheduler
import com.example.notification.NotificationSoundHelper
import com.example.ui.components.AppTopHeader
import com.example.ui.components.MarkSchedulePaidDialog
import com.example.ui.components.MonthlyScheduleEditorSheet
import com.example.ui.components.MonthlyScheduleRowCard
import com.example.ui.components.RupiahAmountField
import com.example.ui.components.SoftCard
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch

private enum class SettingsSection {
    MANAGEMENT_MODE,
    SCHEDULES,
    TEMPLATES,
    REMINDER,
    BACKUP
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onToggleTheme: () -> Unit,
    onUpdateMode: (ManagementMode) -> Unit,
    onSaveMonthTargets: (Long, Long) -> Unit,
    onAddTemplate: (String, Long, CategoryEntity, WalletEntity, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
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
    onUpdateReminder: (Boolean, Int, Int) -> Unit,
    onSelectAppSound: (AppNotificationSound) -> Unit,
    onPreviewAppSound: (AppNotificationSound) -> Unit,
    onSelectSystemSound: (String, String) -> Unit,
    onTestAlarmSound: () -> Unit,
    onStartGoogleSignIn: (switchAccount: Boolean, onLegacyIntent: (Intent) -> Unit) -> Unit,
    onHandleGoogleSignInResult: (Intent?) -> Unit,
    onSignOutGoogle: () -> Unit,
    onBackupToCloud: (onLegacyIntent: (Intent) -> Unit) -> Unit,
    onRestoreFromCloud: (onLegacyIntent: (Intent) -> Unit) -> Unit,
    onToggleAutoCloudBackup: (Boolean) -> Unit,
    onBuildLocalBackupJson: suspend () -> String,
    onPreviewLocalBackupJson: (String) -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onDismissBackupPreview: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToHome() }

    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    // All 5 settings accordion sections start collapsed so everything fits in 1 screen cleanly
    var expandedSections by remember { mutableStateOf(emptySet<SettingsSection>()) }
    fun toggleSection(section: SettingsSection) {
        expandedSections = if (section in expandedSections) {
            expandedSections - section
        } else {
            expandedSections + section
        }
    }

    var showTargetsDialog by remember { mutableStateOf(false) }
    var showAddTemplateDialog by remember { mutableStateOf(false) }
    var showScheduleEditor by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<MonthlyScheduleEntity?>(null) }
    var markPaidSchedule by remember { mutableStateOf<MonthlyScheduleEntity?>(null) }
    var showReminderTimePicker by remember { mutableStateOf(false) }

    // Google Sign-In fallback launcher (GoogleSignInOptions -> Cloud Auth)
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onHandleGoogleSignInResult(result.data)
    }

    // System Ringtone / Notification Picker Launcher
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                val ringtoneTitle = runCatching {
                    RingtoneManager.getRingtone(context, uri)?.getTitle(context)
                }.getOrNull() ?: "Nada Dering HP"
                onSelectSystemSound(uri.toString(), ringtoneTitle)
            }
        }
    }

    // Notification permission launcher (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateReminder(true, settings.reminderHour, settings.reminderMinute)
        } else {
            onShowMessage("Izin notifikasi diperlukan agar alarm pengingat dapat tampil.")
        }
    }

    // Local JSON Backup Save & Load (Zero-permission SAF)
    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onBuildLocalBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    onShowMessage("Backup lokal DompetBulanan_Backup.json berhasil disimpan!")
                }.onFailure { err ->
                    onShowMessage("Gagal menyimpan backup lokal: ${err.localizedMessage}")
                }
            }
        }
    }

    val loadJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("File tidak dapat dibaca.")
                }.onSuccess { rawJson ->
                    onPreviewLocalBackupJson(rawJson)
                }.onFailure { err ->
                    onShowMessage("Gagal membaca file: ${err.localizedMessage}")
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AppTopHeader(
            title = "Pengaturan",
            subtitle = "${settings.managementMode.title} • Dompet Bulanan",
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
            // 1. Mode Pengelolaan Keuangan
            item {
                ExpandableSettingsCard(
                    title = "Mode Pengelolaan Keuangan",
                    summary = "${settings.managementMode.title} • Saldo ${Formatters.formatRupiah(uiState.homeSummary.initialBalance)}",
                    icon = Icons.Rounded.Tune,
                    expanded = SettingsSection.MANAGEMENT_MODE in expandedSections,
                    onToggle = { toggleSection(SettingsSection.MANAGEMENT_MODE) },
                    testTag = "settings_section_management_mode"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pilih mode perhitungan utama",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { showTargetsDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("settings_edit_targets_button")
                        ) {
                            Text("Atur Nominal", fontSize = 13.sp)
                        }
                    }

                    ManagementMode.entries.forEach { mode ->
                        val selected = settings.managementMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdateMode(mode) }
                                .testTag("settings_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(selected = selected, onClick = { onUpdateMode(mode) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Jadwal Bayar Bulanan (Per Tanggal Spesifik)
            item {
                val activeCount = uiState.monthlySchedules.count { it.isActive }
                val scheduleSummary = if (uiState.monthlySchedules.isEmpty()) {
                    "Belum ada jadwal jatuh tempo (tgl 1–31)"
                } else {
                    "$activeCount aktif dari ${uiState.monthlySchedules.size} jadwal tagihan"
                }
                ExpandableSettingsCard(
                    title = "Jadwal Bayar Bulanan",
                    summary = scheduleSummary,
                    icon = Icons.Rounded.EventRepeat,
                    expanded = SettingsSection.SCHEDULES in expandedSections,
                    onToggle = { toggleSection(SettingsSection.SCHEDULES) },
                    testTag = "settings_section_schedules"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pengingat jatuh tempo tanggal 1–31 tiap bulan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                editingSchedule = null
                                showScheduleEditor = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("settings_add_schedule_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah", fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (uiState.monthlySchedules.isEmpty()) {
                        Text(
                            text = "Belum ada jadwal pembayaran bulanan. Tekan + Tambah untuk membuat pengingat jatuh tempo tagihan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.monthlySchedules.forEach { sched ->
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
                        }
                    }
                }
            }

            // 3. Template Tagihan Rutin (1-Klik)
            item {
                val templateSummary = if (uiState.templates.isEmpty()) {
                    "Belum ada template pengeluaran cepat"
                } else {
                    "${uiState.templates.size} template tagihan 1-klik tersimpan"
                }
                ExpandableSettingsCard(
                    title = "Template Tagihan Rutin (1-Klik)",
                    summary = templateSummary,
                    icon = Icons.Rounded.ReceiptLong,
                    expanded = SettingsSection.TEMPLATES in expandedSections,
                    onToggle = { toggleSection(SettingsSection.TEMPLATES) },
                    testTag = "settings_section_templates"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Catat pengeluaran rutin langsung dari Beranda",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showAddTemplateDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("add_template_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah", fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))

                    if (uiState.templates.isEmpty()) {
                        Text(
                            text = "Belum ada template tagihan rutin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.templates.forEach { tpl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${Formatters.formatRupiah(tpl.amount)} • ${tpl.categoryName} • ${tpl.walletName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteTemplate(tpl.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Hapus template",
                                        tint = ExpenseCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }

            // 4. Alarm & Pengingat Bersuara
            item {
                val reminderStatus = if (settings.reminderEnabled) "Aktif" else "Nonaktif"
                val reminderSummary = String.format(
                    "%s • %02d:%02d • %s",
                    reminderStatus,
                    settings.reminderHour,
                    settings.reminderMinute,
                    NotificationSoundHelper.currentSoundDisplayName(settings)
                )
                ExpandableSettingsCard(
                    title = "Alarm & Pengingat Bersuara",
                    summary = reminderSummary,
                    icon = Icons.Rounded.NotificationsActive,
                    expanded = SettingsSection.REMINDER in expandedSections,
                    onToggle = { toggleSection(SettingsSection.REMINDER) },
                    testTag = "settings_section_reminder"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aktifkan Pengingat Harian", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Notifikasi prioritas tinggi bersuara meski aplikasi ditutup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.reminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onUpdateReminder(true, settings.reminderHour, settings.reminderMinute)
                                    }
                                } else {
                                    onUpdateReminder(false, settings.reminderHour, settings.reminderMinute)
                                }
                            },
                            modifier = Modifier.testTag("reminder_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showReminderTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("reminder_time_button")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            String.format(
                                "Jam Pengingat Harian: %02d:%02d",
                                settings.reminderHour,
                                settings.reminderMinute
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val isExactAllowed = DailyReminderScheduler.canScheduleExact(context)
                    val powerManager = remember(context) {
                        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    }
                    val isIgnoringBatteryOpt = remember(powerManager, context.packageName) {
                        powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alarm_reliability_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Status Alarm & Latar Belakang",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Menggunakan jadwal Alarm Jam Sistem (setAlarmClock), Foreground Service, WakeLock, dan tombol \"Matikan Suara\" agar alarm tetap berbunyi saat layar mati atau aplikasi ditutup—seperti aplikasi Jam HP tanpa harus menonaktifkan pengoptimalan baterai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExactAllowed) Icons.Rounded.CheckCircle else Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = if (isExactAllowed) MaterialTheme.colorScheme.primary else ExpenseCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isExactAllowed) {
                                        "Alarm Tepat Waktu: Aktif & Siap"
                                    } else {
                                        "Alarm Tepat Waktu: Perlu Izin Sistem"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isExactAllowed) MaterialTheme.colorScheme.primary else ExpenseCoral,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (!isExactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("request_exact_alarm_button")
                                ) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Izinkan Alarm Tepat Waktu")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isIgnoringBatteryOpt) Icons.Rounded.CheckCircle else Icons.Rounded.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (isIgnoringBatteryOpt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isIgnoringBatteryOpt) {
                                        "Pengoptimalan Baterai: Bebas Pembatasan"
                                    } else {
                                        "Pengoptimalan Baterai: Standar Sistem (Opsional diubah jika diblokir merek HP)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    val opened = runCatching { context.startActivity(batteryIntent) }.isSuccess
                                    if (!opened) {
                                        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(appDetails) }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("battery_optimization_settings_button")
                            ) {
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Buka Pengaturan Baterai (Opsional)")
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                val notifManager = remember(context) {
                                    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                                }
                                val canFullScreen = notifManager?.canUseFullScreenIntent() == true
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (canFullScreen) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (canFullScreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (canFullScreen) {
                                            "Tampilan Layar Terkunci Alarm: Aktif"
                                        } else {
                                            "Tampilan Layar Terkunci Alarm: Perlu Izin (Opsional)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (!canFullScreen) {
                                    OutlinedButton(
                                        onClick = {
                                            val fsiIntent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            runCatching { context.startActivity(fsiIntent) }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("full_screen_intent_settings_button")
                                    ) {
                                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Izinkan Alarm Layar Penuh")
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "Pilih Nada Notifikasi / Alarm",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Nada aktif saat ini: ${NotificationSoundHelper.currentSoundDisplayName(settings)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. Nada Bawaan Aplikasi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    AppNotificationSound.entries.forEach { preset ->
                        val isSelected = settings.soundSource == SoundSource.APP_PRESET && settings.appSoundKey == preset.key
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAppSound(preset) }
                                .testTag("sound_preset_${preset.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectAppSound(preset) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        preset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onPreviewAppSound(preset) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("preview_sound_${preset.key}")
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = "Putar pratinjau ${preset.label}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "2. Nada Bawaan HP (System Picker)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = {
                            val existingUri = settings.systemSoundUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Pilih Nada Notifikasi / Alarm HP")
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                if (existingUri != null) {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                                }
                            }
                            ringtonePickerLauncher.launch(pickerIntent)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_system_ringtone_button")
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (settings.soundSource == SoundSource.SYSTEM_RINGTONE && settings.systemSoundTitle != null) {
                                "Nada HP: ${settings.systemSoundTitle}"
                            } else {
                                "Pilih dari Nada Dering / Notifikasi HP"
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTestAlarmSound()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("test_alarm_sound_button")
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tes Bunyi Alarm Sekarang")
                    }
                }
            }

            // 5. Cadangkan & Pulihkan Data (Cloud Akun Google + Local JSON)
            item {
                val backupSummary = settings.googleEmail?.let { email ->
                    if (settings.autoCloudBackupEnabled) "Cloud Auto: $email" else "Cloud Aktif: $email"
                } ?: "Cloud Akun Google (Belum login) • Cadangan lokal .json"
                ExpandableSettingsCard(
                    title = "Cadangkan & Pulihkan Data",
                    summary = backupSummary,
                    icon = Icons.Rounded.Backup,
                    expanded = SettingsSection.BACKUP in expandedSections,
                    onToggle = { toggleSection(SettingsSection.BACKUP) },
                    testTag = "settings_section_backup"
                ) {
                    Text(
                        text = "Simpan cadangan data secara aman ke Cloud Akun Google Anda atau ke file lokal .json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Rounded.AccountCircle,
                                    contentDescription = "Akun Google",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = settings.googleDisplayName ?: settings.googleEmail ?: "Belum menautkan Akun Google",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = settings.googleEmail ?: "Login dengan Akun Google untuk backup ke Cloud",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = settings.lastDriveBackupMillis?.let {
                                            "Backup Cloud terakhir: ${Formatters.formatDateTime(it)}"
                                        } ?: "Backup Cloud terakhir: Belum pernah",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (settings.googleEmail == null) {
                                    Button(
                                        onClick = {
                                            onStartGoogleSignIn(false) { intent ->
                                                googleSignInLauncher.launch(intent)
                                            }
                                        },
                                        enabled = !uiState.isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("google_signin_button")
                                    ) {
                                        Text("Login Akun Google")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            onStartGoogleSignIn(true) { intent ->
                                                googleSignInLauncher.launch(intent)
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).testTag("google_switch_account_button")
                                    ) {
                                        Text("Ganti Akun")
                                    }
                                    OutlinedButton(
                                        onClick = onSignOutGoogle,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(0.8f).testTag("google_logout_button")
                                    ) {
                                        Text("Logout", color = ExpenseCoral)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Backup Otomatis Setiap Transaksi",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = when {
                                        settings.autoCloudBackupEnabled && settings.googleEmail != null ->
                                            "Aktif • Setiap input pemasukan/pengeluaran langsung dicadangkan ke Cloud"
                                        settings.autoCloudBackupEnabled ->
                                            "Siap aktif • Login Akun Google agar transaksi otomatis dicadangkan"
                                        else ->
                                            "Nonaktif • Gunakan tombol Backup ke Cloud Sekarang secara manual"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoCloudBackupEnabled,
                                onCheckedChange = onToggleAutoCloudBackup,
                                modifier = Modifier.testTag("auto_cloud_backup_switch")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            onBackupToCloud { intent ->
                                googleSignInLauncher.launch(intent)
                            }
                        },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("backup_google_drive_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Backup ke Cloud Sekarang")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            onRestoreFromCloud { intent ->
                                googleSignInLauncher.launch(intent)
                            }
                        },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("restore_google_drive_button")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pulihkan dari Cloud")
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "Cadangan Lokal Offline (.json)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveJsonLauncher.launch("DompetBulanan_Backup.json") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("save_local_json_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan .json")
                        }
                        OutlinedButton(
                            onClick = { loadJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("load_local_json_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Muat .json")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    if (showTargetsDialog) {
        EditMonthlyTargetsDialog(
            currentBalance = uiState.homeSummary.initialBalance,
            currentLimit = uiState.homeSummary.monthlyLimit,
            onDismiss = { showTargetsDialog = false },
            onSave = { bal, lim ->
                onSaveMonthTargets(bal, lim)
                showTargetsDialog = false
            }
        )
    }

    if (showAddTemplateDialog) {
        AddTemplateDialog(
            categories = uiState.categories.filter { it.type == TransactionType.EXPENSE },
            wallets = uiState.wallets,
            onDismiss = { showAddTemplateDialog = false },
            onAdd = { title, amt, cat, wal, note ->
                onAddTemplate(title, amt, cat, wal, note)
                showAddTemplateDialog = false
            }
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

    if (showReminderTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Atur Jam Pengingat Malam") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateReminder(settings.reminderEnabled, timeState.hour, timeState.minute)
                    showReminderTimePicker = false
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) { Text("Batal") }
            }
        )
    }

    uiState.backupPreview?.let { preview ->
        BackupPreviewDialog(
            preview = preview,
            onConfirm = onConfirmRestoreBackup,
            onDismiss = onDismissBackupPreview
        )
    }
}

@Composable
private fun ExpandableSettingsCard(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevronRotation"
    )
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggle() }
                .padding(vertical = 4.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup $title" else "Buka $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
                content()
            }
        }
    }
}

@Composable
private fun BackupPreviewDialog(
    preview: BackupPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pratinjau Data Cadangan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sumber: ${preview.sourceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PreviewRow("Tanggal Backup", preview.formattedDate)
                PreviewRow("Profil Keuangan", "${preview.profileCount} profil")
                PreviewRow("Jumlah Transaksi", "${preview.transactionCount} transaksi")
                PreviewRow("Total Saldo", Formatters.formatRupiah(preview.totalNetBalance))
                PreviewRow("Kategori & Dompet", "${preview.categoryCount} kategori • ${preview.walletCount} dompet")
                if (preview.scheduleCount > 0) {
                    PreviewRow("Jadwal Bulanan", "${preview.scheduleCount} jadwal")
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Memulihkan data akan mengganti data transaksi saat ini di perangkat dengan isi cadangan di atas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseCoral
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_restore_backup_button")
            ) {
                Text("Pulihkan Data Sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MoneyTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTemplateDialog(
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onAdd: (title: String, amount: Long, category: CategoryEntity, wallet: WalletEntity, note: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    var selectedCat by remember(categories) { mutableStateOf(categories.firstOrNull()) }
    var selectedWallet by remember(wallets) { mutableStateOf(wallets.firstOrNull()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Template Tagihan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Tagihan (mis. Kontrakan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                RupiahAmountField(
                    rawDigits = digits,
                    onDigitsChange = { digits = it },
                    label = "Nominal Rutin",
                    showQuickChips = false
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(
                            selected = selectedCat?.id == c.id,
                            onClick = { selectedCat = c },
                            label = { Text(c.name) }
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    wallets.forEach { w ->
                        FilterChip(
                            selected = selectedWallet?.id == w.id,
                            onClick = { selectedWallet = w },
                            label = { Text(w.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val c = selectedCat
                    val w = selectedWallet
                    val amt = digits.toLongOrNull() ?: 0L
                    if (title.isNotBlank() && amt > 0L && c != null && w != null) {
                        onAdd(title, amt, c, w, note)
                    }
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
