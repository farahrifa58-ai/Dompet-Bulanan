package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ReceiptImageStorage
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.domain.Formatters
import com.example.domain.TransactionType
import com.example.ui.theme.ExpenseCoral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionSheet(
    initialType: TransactionType,
    editingTransaction: TransactionEntity?,
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    budgetProfiles: List<BudgetProfileEntity> = emptyList(),
    initialProfileId: Long = 1L,
    onDismiss: () -> Unit,
    onAddCategory: (name: String, type: TransactionType) -> Unit,
    onSave: (
        existingId: Long?,
        type: TransactionType,
        amount: Long,
        category: CategoryEntity,
        wallet: WalletEntity,
        timestampMillis: Long,
        note: String,
        receiptImagePath: String?,
        profileId: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var txType by remember(editingTransaction, initialType) {
        mutableStateOf(editingTransaction?.type ?: initialType)
    }
    var rawDigits by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.amount?.toString() ?: "")
    }
    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType }
    }
    var selectedCategoryId by remember(editingTransaction, txType, filteredCategories) {
        val initialId = editingTransaction?.categoryId
            ?.takeIf { id -> filteredCategories.any { it.id == id } }
            ?: filteredCategories.firstOrNull()?.id ?: 0L
        mutableLongStateOf(initialId)
    }
    var selectedWalletId by remember(editingTransaction, wallets) {
        val initialWallet = editingTransaction?.walletId
            ?.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.firstOrNull()?.id ?: 0L
        mutableLongStateOf(initialWallet)
    }
    var selectedProfileId by remember(editingTransaction, budgetProfiles, initialProfileId) {
        val defId = editingTransaction?.profileId
            ?.takeIf { id -> budgetProfiles.isEmpty() || budgetProfiles.any { it.id == id } }
            ?: budgetProfiles.firstOrNull { it.id == initialProfileId }?.id
            ?: budgetProfiles.firstOrNull()?.id
            ?: initialProfileId
        mutableLongStateOf(defId)
    }
    var timestampMillis by remember(editingTransaction) {
        mutableLongStateOf(editingTransaction?.timestampMillis ?: System.currentTimeMillis())
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var receiptImagePath by remember(editingTransaction) {
        mutableStateOf(
            editingTransaction?.receiptImagePath?.takeIf { ReceiptImageStorage.fileExists(it) }
        )
    }
    val newlyCreatedPaths = remember(editingTransaction) { mutableStateListOf<String>() }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }
    var imageErrorMessage by remember { mutableStateOf<String?>(null) }
    var showReplaceButtons by remember(editingTransaction) { mutableStateOf(false) }
    var showInlinePreview by remember { mutableStateOf(false) }

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    fun importAndCompressUri(sourceUri: Uri, tempFileToDelete: File? = null) {
        scope.launch {
            isProcessingImage = true
            imageErrorMessage = null
            val savedPath = withContext(Dispatchers.IO) {
                val path = ReceiptImageStorage.compressAndSaveFromUri(context, sourceUri)
                ReceiptImageStorage.deleteTempFile(tempFileToDelete)
                path
            }
            isProcessingImage = false
            if (savedPath != null) {
                // Clean up any previously captured unsaved photo in this session
                val prevTemp = receiptImagePath
                if (prevTemp != null && prevTemp in newlyCreatedPaths && prevTemp != savedPath) {
                    newlyCreatedPaths.remove(prevTemp)
                    withContext(Dispatchers.IO) { ReceiptImageStorage.deleteFile(prevTemp) }
                }
                newlyCreatedPaths.add(savedPath)
                receiptImagePath = savedPath
                showReplaceButtons = false
            } else {
                imageErrorMessage = "Gagal memproses gambar. Coba pilih foto lain."
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val tempFile = pendingCameraFile
        pendingCameraFile = null
        if (success && tempFile != null && tempFile.exists()) {
            importAndCompressUri(Uri.fromFile(tempFile), tempFileToDelete = tempFile)
        } else {
            ReceiptImageStorage.deleteTempFile(tempFile)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                val (tempFile, tempUri) = ReceiptImageStorage.createTempCameraCapture(context)
                pendingCameraFile = tempFile
                takePictureLauncher.launch(tempUri)
            }.onFailure {
                imageErrorMessage = "Kamera tidak tersedia pada perangkat ini."
            }
        } else {
            imageErrorMessage = "Izin kamera ditolak. Gunakan Pilih dari Galeri atau aktifkan izin kamera."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            importAndCompressUri(uri)
        }
    }

    fun launchCameraFlow() {
        imageErrorMessage = null
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                val (tempFile, tempUri) = ReceiptImageStorage.createTempCameraCapture(context)
                pendingCameraFile = tempFile
                takePictureLauncher.launch(tempUri)
            }.onFailure {
                imageErrorMessage = "Kamera tidak tersedia pada perangkat ini."
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun dismissAndCleanupUnsaved() {
        val toDelete = newlyCreatedPaths.toList()
        val tempCam = pendingCameraFile
        pendingCameraFile = null
        newlyCreatedPaths.clear()
        scope.launch(Dispatchers.IO) {
            toDelete.forEach { ReceiptImageStorage.deleteFile(it) }
            ReceiptImageStorage.deleteTempFile(tempCam)
        }
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = { dismissAndCleanupUnsaved() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = when {
                    editingTransaction != null -> "Edit Transaksi"
                    txType == TransactionType.EXPENSE -> "Catat Pengeluaran"
                    else -> "Tambah Pemasukan"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Type Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    TransactionType.EXPENSE to "Pengeluaran",
                    TransactionType.INCOME to "Pemasukan"
                ).forEach { (type, label) ->
                    val selected = txType == type
                    val activeColor = if (type == TransactionType.EXPENSE) ExpenseCoral else MaterialTheme.colorScheme.primary
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { txType = type }
                            .testTag("tx_type_${type.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(1.5.dp, activeColor) else null
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            textAlign = TextAlign.Center,
                            color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }

            RupiahAmountField(
                rawDigits = rawDigits,
                onDigitsChange = { rawDigits = it },
                label = "Nominal (Rp)",
                testTag = "tx_amount_input"
            )

            if (budgetProfiles.size > 1) {
                Text(
                    text = "Profil Keuangan",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    budgetProfiles.forEach { prof ->
                        val selected = selectedProfileId == prof.id
                        val accent = Color(prof.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, accent) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedProfileId = prof.id }
                                .testTag("tx_profile_chip_${prof.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = prof.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Category Selection with FlowRow + Add New
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kategori",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = { showAddCategoryDialog = true },
                    modifier = Modifier.testTag("add_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah kategori", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kategori Baru")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredCategories.forEach { cat ->
                    val selected = selectedCategoryId == cat.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedCategoryId = cat.id }
                            .testTag("category_chip_${cat.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(cat.iconKey, cat.name),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color(cat.colorHex),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Wallet / Sumber Dana with FlowRow
            Text(
                text = "Sumber Dana",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { w ->
                    val selected = selectedWalletId == w.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedWalletId = w.id }
                            .testTag("wallet_chip_${w.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = walletIcon(w.iconKey, w.name),
                                contentDescription = null,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = w.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Date & Time
            Text(
                text = "Tanggal & Jam",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f).testTag("pick_tx_date"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = "Pilih tanggal", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Formatters.formatDateShort(timestampMillis))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(0.75f).testTag("pick_tx_time"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = "Pilih jam", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Formatters.formatTimeOnly(timestampMillis))
                }
            }

            // Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan Singkat (Opsional)") },
                placeholder = { Text("Contoh: Makan siang nasi padang") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input")
            )

            // Receipt / Proof Photo (Optional)
            Text(
                text = "Foto Bukti / Struk (Opsional)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            val thumbBitmap = rememberReceiptImageBitmap(receiptImagePath, fullSize = false)
            if (receiptImagePath != null && thumbBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                bitmap = thumbBitmap,
                                contentDescription = "Preview foto bukti transaksi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showInlinePreview = true }
                                    .testTag("tx_receipt_thumbnail_preview")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Foto bukti terlampir",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ketuk thumbnail untuk perbesar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { showReplaceButtons = !showReplaceButtons },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("btn_replace_receipt_photo")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Ganti foto bukti",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ganti", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val currentPath = receiptImagePath
                                            if (currentPath != null && currentPath in newlyCreatedPaths) {
                                                newlyCreatedPaths.remove(currentPath)
                                                scope.launch(Dispatchers.IO) {
                                                    ReceiptImageStorage.deleteFile(currentPath)
                                                }
                                            }
                                            receiptImagePath = null
                                            showReplaceButtons = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        border = BorderStroke(1.dp, ExpenseCoral.copy(alpha = 0.6f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseCoral),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("btn_remove_receipt_photo")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Hapus foto bukti",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus Foto", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (showReplaceButtons) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { launchCameraFlow() },
                                    enabled = !isProcessingImage,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_take_receipt_photo")
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ambil Foto", fontSize = 12.5.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        imageErrorMessage = null
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isProcessingImage,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_pick_receipt_gallery")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pilih dari Galeri", fontSize = 12.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { launchCameraFlow() },
                        enabled = !isProcessingImage,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_take_receipt_photo")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Ambil foto struk", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ambil Foto", fontSize = 12.5.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            imageErrorMessage = null
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingImage,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_pick_receipt_gallery")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pilih foto dari galeri", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih dari Galeri", fontSize = 12.5.sp, maxLines = 1)
                    }
                }
            }

            if (isProcessingImage) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (!imageErrorMessage.isNullOrBlank()) {
                Text(
                    text = imageErrorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseCoral
                )
            }

            val selectedCategory = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                ?: filteredCategories.firstOrNull()
            val selectedWallet = wallets.firstOrNull { it.id == selectedWalletId }
                ?: wallets.firstOrNull()
            val parsedAmount = rawDigits.toLongOrNull() ?: 0L

            Button(
                onClick = {
                    if (selectedCategory != null && selectedWallet != null && parsedAmount > 0L) {
                        val finalPath = receiptImagePath
                        val obsoleteTempPaths = newlyCreatedPaths.filter { it != finalPath }
                        newlyCreatedPaths.clear()
                        if (obsoleteTempPaths.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                obsoleteTempPaths.forEach { ReceiptImageStorage.deleteFile(it) }
                            }
                        }
                        onSave(
                            editingTransaction?.id,
                            txType,
                            parsedAmount,
                            selectedCategory,
                            selectedWallet,
                            timestampMillis,
                            note,
                            finalPath,
                            selectedProfileId
                        )
                        onDismiss()
                    }
                },
                enabled = !isProcessingImage && parsedAmount > 0L && selectedCategory != null && selectedWallet != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (txType == TransactionType.EXPENSE) ExpenseCoral else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button")
            ) {
                Text(
                    text = if (editingTransaction != null) "Simpan Perubahan" else "Simpan Transaksi",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }

    if (showInlinePreview && receiptImagePath != null) {
        val selectedCatName = filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Bukti Transaksi"
        val selectedWalName = wallets.firstOrNull { it.id == selectedWalletId }?.name ?: ""
        val parsedAmt = rawDigits.toLongOrNull() ?: 0L
        ReceiptPreviewDialog(
            imagePath = receiptImagePath,
            title = selectedCatName,
            subtitle = if (selectedWalName.isNotBlank()) "$selectedWalName • ${Formatters.formatDateTime(timestampMillis)}" else Formatters.formatDateTime(timestampMillis),
            amountText = if (parsedAmt > 0L) Formatters.formatRupiah(parsedAmt) else null,
            amountColor = if (txType == TransactionType.EXPENSE) ExpenseCoral else MaterialTheme.colorScheme.primary,
            note = note.takeIf { it.isNotBlank() },
            onDismiss = { showInlinePreview = false }
        )
    }

    if (showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Tambah Kategori Baru") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = { Text("Nama Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_category_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newCategoryName.isNotBlank()) {
                            onAddCategory(newCategoryName, txType)
                            newCategoryName = ""
                            showAddCategoryDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_add_category")
                ) {
                    Text("Tambah")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        val oldCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
                        val newCal = Calendar.getInstance().apply {
                            timeInMillis = picked
                            set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                        }
                        timestampMillis = newCal.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Jam Transaksi") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = timestampMillis
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                    }
                    timestampMillis = updated.timeInMillis
                    showTimePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }
}
