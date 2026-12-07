package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.TransactionEntity
import com.example.domain.AppTab
import com.example.domain.TransactionType
import com.example.notification.AlarmPlaybackService
import com.example.notification.NotificationSoundHelper
import com.example.ui.components.OnboardingSetupDialog
import com.example.ui.components.TransactionSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.AturUangTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        stopAlarmIfOpenedFromNotification(intent)
        enableEdgeToEdge()
        setContent {
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            var showSplash by rememberSaveable { mutableStateOf(true) }

            AturUangTheme(darkTheme = uiState.settings.isDarkMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSplash) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        AturUangMainScaffold(viewModel = mainViewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        stopAlarmIfOpenedFromNotification(intent)
    }

    private fun stopAlarmIfOpenedFromNotification(intent: Intent?) {
        if (intent?.getBooleanExtra(AlarmPlaybackService.EXTRA_STOP_ON_OPEN, false) == true) {
            val notifId = intent.getIntExtra(AlarmPlaybackService.EXTRA_NOTIFICATION_ID, -1)
            AlarmPlaybackService.stopAlarm(this, notifId)
            NotificationSoundHelper.stopAlarmSound()
        }
    }
}

@Composable
private fun AturUangMainScaffold(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showTxSheet by remember { mutableStateOf(false) }
    var sheetType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)

                    Crossfade(
                        targetState = activeTab,
                        modifier = contentModifier,
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onToggleTheme = viewModel::toggleTheme,
                                onSelectHomeProfile = viewModel::selectHomeProfile,
                                onCreateBudgetProfile = viewModel::createBudgetProfile,
                                onUpdateBudgetProfile = viewModel::updateBudgetProfile,
                                onDeleteBudgetProfile = viewModel::deleteBudgetProfile,
                                onOpenAddTransaction = { type ->
                                     editingTx = null
                                     sheetType = type
                                     showTxSheet = true
                                 },
                                onEditTransaction = { tx ->
                                     editingTx = tx
                                     sheetType = tx.type
                                     showTxSheet = true
                                 },
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onUseTemplate = viewModel::logTemplateOneTap,
                                onSaveMonthTargets = viewModel::saveCurrentMonthTargets,
                                onSaveSchedule = viewModel::saveMonthlySchedule,
                                onToggleScheduleActive = viewModel::toggleMonthlyScheduleActive,
                                onMarkSchedulePaid = viewModel::markSchedulePaid,
                                onUnmarkSchedulePaid = viewModel::unmarkSchedulePaid,
                                onDeleteSchedule = viewModel::deleteMonthlySchedule,
                                onOpenWalletInHistory = { walletId ->
                                     viewModel.updateFilter { it.copy(selectedWalletId = walletId) }
                                     activeTab = AppTab.HISTORY
                                 },
                                onOpenSettings = { activeTab = AppTab.SETTINGS }
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                uiState = uiState,
                                onToggleTheme = viewModel::toggleTheme,
                                onUpdateFilter = viewModel::updateFilter,
                                onEditTransaction = { tx ->
                                    editingTx = tx
                                    sheetType = tx.type
                                    showTxSheet = true
                                },
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onBackToHome = { activeTab = AppTab.HOME }
                            )
                            AppTab.REPORTS -> ReportsScreen(
                                uiState = uiState,
                                onToggleTheme = viewModel::toggleTheme,
                                onUpdateFilter = viewModel::updateFilter,
                                onGenerateExport = viewModel::generateExport,
                                onEditTransaction = { tx ->
                                    editingTx = tx
                                    sheetType = tx.type
                                    showTxSheet = true
                                },
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onShowMessage = viewModel::showMessage,
                                onBackToHome = { activeTab = AppTab.HOME }
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onToggleTheme = viewModel::toggleTheme,
                                onUpdateMode = viewModel::updateManagementMode,
                                onSaveMonthTargets = viewModel::saveCurrentMonthTargets,
                                onAddTemplate = viewModel::addRecurringTemplate,
                                onDeleteTemplate = viewModel::deleteRecurringTemplate,
                                onSaveSchedule = viewModel::saveMonthlySchedule,
                                onToggleScheduleActive = viewModel::toggleMonthlyScheduleActive,
                                onMarkSchedulePaid = viewModel::markSchedulePaid,
                                onUnmarkSchedulePaid = viewModel::unmarkSchedulePaid,
                                onDeleteSchedule = viewModel::deleteMonthlySchedule,
                                onUpdateReminder = viewModel::updateReminder,
                                onSelectAppSound = viewModel::selectAppSound,
                                onPreviewAppSound = viewModel::previewAppSound,
                                onSelectSystemSound = viewModel::selectSystemSound,
                                onTestAlarmSound = viewModel::testAlarmSoundNow,
                                onStartGoogleSignIn = { switchAccount, onLegacyIntent ->
                                    viewModel.signInWithGoogle(context, switchAccount, onLegacyIntent)
                                },
                                onHandleGoogleSignInResult = viewModel::handleGoogleSignInResult,
                                onSignOutGoogle = viewModel::signOutGoogle,
                                onBackupToCloud = { onLegacyIntent ->
                                    viewModel.startCloudBackup(context, onLegacyIntent)
                                },
                                onRestoreFromCloud = { onLegacyIntent ->
                                    viewModel.startCloudRestore(context, onLegacyIntent)
                                },
                                onToggleAutoCloudBackup = viewModel::toggleAutoCloudBackup,
                                onBuildLocalBackupJson = viewModel::buildBackupJson,
                                onPreviewLocalBackupJson = viewModel::previewLocalBackupJson,
                                onConfirmRestoreBackup = viewModel::confirmRestoreBackup,
                                onDismissBackupPreview = viewModel::dismissBackupPreview,
                                onShowMessage = viewModel::showMessage,
                                onBackToHome = { activeTab = AppTab.HOME }
                            )
                        }
                    }
                }
            }
        }
    }

    if (!uiState.settings.hasCompletedOnboarding) {
        OnboardingSetupDialog(
            initialMode = uiState.settings.managementMode,
            initialBalance = uiState.settings.defaultInitialBalance,
            initialLimit = uiState.settings.defaultMonthlyLimit,
            onComplete = { mode, bal, lim ->
                viewModel.completeOnboarding(mode, bal, lim)
            }
        )
    }

    if (showTxSheet) {
        TransactionSheet(
            initialType = sheetType,
            editingTransaction = editingTx,
            categories = uiState.categories,
            wallets = uiState.wallets,
            budgetProfiles = uiState.budgetProfiles,
            initialProfileId = uiState.activeProfile?.id ?: 1L,
            onDismiss = {
                showTxSheet = false
                editingTx = null
            },
            onAddCategory = viewModel::addCustomCategory,
            onSave = viewModel::saveTransaction
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector {
    return when (tab) {
        AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
        AppTab.HISTORY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
        AppTab.REPORTS -> if (selected) Icons.Rounded.Assessment else Icons.Outlined.Assessment
        AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
}
