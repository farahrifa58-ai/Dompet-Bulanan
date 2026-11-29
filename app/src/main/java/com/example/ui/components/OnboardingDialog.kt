package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.ManagementMode

@Composable
fun OnboardingSetupDialog(
    initialMode: ManagementMode,
    initialBalance: Long,
    initialLimit: Long,
    onComplete: (mode: ManagementMode, balance: Long, limit: Long) -> Unit
) {
    var selectedMode by remember { mutableStateOf(initialMode) }
    var balanceDigits by remember {
        mutableStateOf(if (initialBalance > 0L) initialBalance.toString() else "5000000")
    }
    var limitDigits by remember {
        mutableStateOf(if (initialLimit > 0L) initialLimit.toString() else "3000000")
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SoftCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            cornerRadius = 24.dp,
            contentPadding = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pilih Mode Kelola Keuangan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tentukan cara kerja aplikasi untuk bulan ini. Anda selalu bisa mengubahnya kapan saja di menu Pengaturan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ManagementMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        border = if (selected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedMode = mode }
                            .testTag("onboarding_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = selected, onClick = { selectedMode = mode })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (selectedMode == ManagementMode.INITIAL_BALANCE || selectedMode == ManagementMode.COMBINED) {
                    RupiahAmountField(
                        rawDigits = balanceDigits,
                        onDigitsChange = { balanceDigits = it },
                        label = "Saldo Awal Bulan Ini",
                        showQuickChips = false,
                        testTag = "onboarding_balance_input"
                    )
                }

                if (selectedMode == ManagementMode.BUDGET_LIMIT || selectedMode == ManagementMode.COMBINED) {
                    RupiahAmountField(
                        rawDigits = limitDigits,
                        onDigitsChange = { limitDigits = it },
                        label = "Target Batas Pengeluaran Bulanan",
                        showQuickChips = false,
                        testTag = "onboarding_limit_input"
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onComplete(
                            selectedMode,
                            balanceDigits.toLongOrNull() ?: 0L,
                            (limitDigits.toLongOrNull() ?: 3_000_000L).coerceAtLeast(100_000L)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_start_button")
                ) {
                    Text("Mulai Atur Keuangan", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
