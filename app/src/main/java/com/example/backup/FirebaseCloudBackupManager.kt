package com.example.backup

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.local.BudgetProfileEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.MonthlyConfigEntity
import com.example.data.local.MonthlyScheduleEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettings
import com.example.data.local.WalletEntity
import com.example.data.repository.BackupSnapshotData
import com.example.domain.BackupPreview
import com.example.domain.BalanceCalculator
import com.example.domain.Formatters
import com.example.domain.ManagementMode
import com.example.domain.TransactionType
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.coroutines.resume

data class CloudAccountInfo(
    val uid: String,
    val email: String,
    val displayName: String?
)

sealed interface CloudSignInAttempt {
    data class Success(val account: CloudAccountInfo) : CloudSignInAttempt
    data object Cancelled : CloudSignInAttempt
    data object FallbackToLegacyIntent : CloudSignInAttempt
    data class Error(val message: String) : CloudSignInAttempt
}

class FirebaseCloudBackupManager(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        private const val TAG = "FirebaseCloudBackup"
        private const val BACKUP_COLLECTION_USERS = "users"
        private const val BACKUP_COLLECTION_SUB = "backup"
        private const val BACKUP_DOC_ID = "dompet_bulanan"
        private const val SCHEMA_VERSION = 3L
    }

    fun currentAccountInfo(): CloudAccountInfo? {
        val user = auth.currentUser ?: return null
        val email = user.email ?: return null
        return CloudAccountInfo(
            uid = user.uid,
            email = email,
            displayName = user.displayName
        )
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Silakan login dengan Akun Google terlebih dahulu.")
        }
        return uid
    }

    @Suppress("DEPRECATION")
    private fun legacySignInClient(context: Context): GoogleSignInClient {
        val clientId = context.getString(R.string.default_web_client_id)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    @Suppress("DEPRECATION")
    suspend fun buildFreshLegacySignInIntent(context: Context): Intent {
        runCatching {
            suspendCancellableCoroutine<Unit> { cont ->
                legacySignInClient(context).signOut().addOnCompleteListener {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        return legacySignInClient(context).signInIntent
    }

    suspend fun signInInteractive(context: Context): CloudSignInAttempt {
        val activity = context.findActivity()
            ?: return CloudSignInAttempt.FallbackToLegacyIntent

        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "default_web_client_id missing", e)
            return CloudSignInAttempt.Error("Konfigurasi login Cloud tidak ditemukan.")
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = authResult.user
                    ?: return CloudSignInAttempt.Error("Akun Google tidak ditemukan setelah login.")
                CloudSignInAttempt.Success(
                    CloudAccountInfo(
                        uid = user.uid,
                        email = user.email.orEmpty(),
                        displayName = user.displayName
                    )
                )
            } else {
                CloudSignInAttempt.FallbackToLegacyIntent
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            CloudSignInAttempt.Cancelled
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No CredentialManager credentials, falling back to GoogleSignInClient: ${e.message}", e)
            CloudSignInAttempt.FallbackToLegacyIntent
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w("Auth", "Credential provider unavailable, falling back to GoogleSignInClient: ${e.message}", e)
            CloudSignInAttempt.FallbackToLegacyIntent
        } catch (e: GetCredentialUnsupportedException) {
            Log.w("Auth", "CredentialManager unsupported, falling back to GoogleSignInClient: ${e.message}", e)
            CloudSignInAttempt.FallbackToLegacyIntent
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            CloudSignInAttempt.Error(e.localizedMessage ?: "Login Google gagal.")
        }
    }

    @Suppress("DEPRECATION")
    suspend fun handleLegacySignInIntentResult(data: Intent?): Result<CloudAccountInfo> {
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken.isNullOrBlank()) {
                return Result.failure(
                    IllegalStateException("ID Token Google tidak diterima. Pastikan konfigurasi aplikasi valid.")
                )
            }
            val authResult = auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Akun Google tidak ditemukan."))
            val email = user.email ?: account.email
                ?: return Result.failure(IllegalStateException("Email akun Google tidak ditemukan."))
            Result.success(
                CloudAccountInfo(
                    uid = user.uid,
                    email = email,
                    displayName = user.displayName ?: account.displayName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            val readable = when (e.statusCode) {
                12501 -> "Pemilihan akun Google dibatalkan."
                10 -> "Error 10 (OAuth): Pastikan Package Name & SHA-1 keystore terdaftar di konsol Cloud."
                7 -> "Tidak ada koneksi internet untuk login Google."
                else -> "Kode ${e.statusCode}: ${e.localizedMessage ?: "Login Google gagal."}"
            }
            Result.failure(IllegalStateException(readable, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun signOut(context: Context) {
        withContext<Unit>(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            }
            try {
                suspendCancellableCoroutine<Unit> { cont ->
                    legacySignInClient(context).signOut().addOnCompleteListener {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            } catch (e: Exception) {
                Log.w("Auth", "Legacy GoogleSignIn signOut skipped: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun uploadBackup(snapshot: BackupSnapshotData): Result<Long> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$BACKUP_COLLECTION_SUB/$BACKUP_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection(BACKUP_COLLECTION_USERS)
                .document(uid)
                .collection(BACKUP_COLLECTION_SUB)
                .document(BACKUP_DOC_ID)
            docPath = docRef.path

            val backupMillis = System.currentTimeMillis()
            val mutablePayload = buildMutableBackupMap(snapshot, backupMillis)

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createPayload = LinkedHashMap<String, Any>(mutablePayload).apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = LinkedHashMap<String, Any>(mutablePayload).apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
            Result.success(backupMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun downloadBackupPreview(): Result<BackupPreview> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$BACKUP_COLLECTION_SUB/$BACKUP_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection(BACKUP_COLLECTION_USERS)
                .document(uid)
                .collection(BACKUP_COLLECTION_SUB)
                .document(BACKUP_DOC_ID)
            docPath = docRef.path

            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(
                    IllegalStateException("Belum ada cadangan di Cloud untuk akun ini.")
                )
            }

            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Dokumen cadangan Cloud kosong."))

            val timestampMillis = (data["backupTimestampMillis"] as? Number)?.toLong()
                ?.takeIf { it > 0L }
                ?: snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time
                ?: System.currentTimeMillis()

            val restoredSnapshot = parseFirestoreMapToSnapshot(data)
            val json = BackupSerializer.toJson(restoredSnapshot)
            val preview = BackupSerializer.parsePreview(
                rawJson = json,
                sourceLabel = "Cloud Akun Google (Dompet Bulanan)"
            ).getOrThrow().copy(
                backupTimestampMillis = timestampMillis,
                formattedDate = Formatters.formatDateTime(timestampMillis)
            )
            Result.success(preview)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private fun buildMutableBackupMap(snapshot: BackupSnapshotData, backupMillis: Long): Map<String, Any> {
        val nowCal = Calendar.getInstance()
        val curY = nowCal.get(Calendar.YEAR)
        val curM = nowCal.get(Calendar.MONTH)
        val curOpening = BalanceCalculator.computeAllProfilesMonthOpeningBalance(
            profiles = snapshot.budgetProfiles,
            year = curY,
            monthZeroBased = curM,
            allTransactions = snapshot.transactions,
            monthlyConfigs = snapshot.monthlyConfigs,
            fallbackDefaultBalance = snapshot.settings.defaultInitialBalance
        )
        val (curStart, curEnd) = Formatters.monthRangeMillis(curY, curM)
        val curTx = snapshot.transactions.filter { it.timestampMillis in curStart..curEnd }
        val curIncome = curTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val curExpense = curTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val totalNetBalance = curOpening + curIncome - curExpense

        val settingsMap = mapOf(
            "isDarkMode" to snapshot.settings.isDarkMode,
            "managementMode" to snapshot.settings.managementMode.name,
            "defaultInitialBalance" to snapshot.settings.defaultInitialBalance,
            "defaultMonthlyLimit" to snapshot.settings.defaultMonthlyLimit
        )

        val profilesList = snapshot.budgetProfiles.map { p ->
            mapOf(
                "id" to p.id,
                "name" to p.name,
                "yearMonth" to p.yearMonth,
                "initialBalance" to p.initialBalance,
                "monthlyLimit" to p.monthlyLimit,
                "colorHex" to p.colorHex,
                "isDefault" to p.isDefault
            )
        }

        val categoriesList = snapshot.categories.map { c ->
            mapOf(
                "id" to c.id,
                "name" to c.name,
                "type" to c.type.name,
                "iconKey" to c.iconKey,
                "colorHex" to c.colorHex,
                "isDefault" to c.isDefault
            )
        }

        val walletsList = snapshot.wallets.map { w ->
            mapOf(
                "id" to w.id,
                "name" to w.name,
                "iconKey" to w.iconKey,
                "initialBalance" to w.initialBalance,
                "isDefault" to w.isDefault
            )
        }

        val templatesList = snapshot.templates.map { t ->
            mapOf(
                "id" to t.id,
                "title" to t.title,
                "amount" to t.amount,
                "categoryId" to t.categoryId,
                "categoryName" to t.categoryName,
                "walletId" to t.walletId,
                "walletName" to t.walletName,
                "note" to t.note,
                "dayOfMonth" to t.dayOfMonth,
                "profileId" to t.profileId
            )
        }

        val monthlyConfigsList = snapshot.monthlyConfigs.map { mc ->
            mapOf(
                "yearMonth" to mc.yearMonth,
                "initialBalance" to mc.initialBalance,
                "monthlyLimit" to mc.monthlyLimit
            )
        }

        val monthlySchedulesList = snapshot.monthlySchedules.map { ms ->
            mapOf(
                "id" to ms.id,
                "title" to ms.title,
                "dueDayOfMonth" to ms.dueDayOfMonth,
                "estimatedAmount" to ms.estimatedAmount,
                "categoryId" to ms.categoryId,
                "categoryName" to ms.categoryName,
                "walletId" to ms.walletId,
                "walletName" to ms.walletName,
                "note" to ms.note,
                "isActive" to ms.isActive,
                "lastPaidYearMonth" to (ms.lastPaidYearMonth ?: ""),
                "profileId" to ms.profileId
            )
        }

        val transactionsList = snapshot.transactions.map { tx ->
            mapOf(
                "id" to tx.id,
                "type" to tx.type.name,
                "amount" to tx.amount,
                "categoryId" to tx.categoryId,
                "categoryName" to tx.categoryName,
                "walletId" to tx.walletId,
                "walletName" to tx.walletName,
                "timestampMillis" to tx.timestampMillis,
                "note" to tx.note,
                "receiptImagePath" to (tx.receiptImagePath ?: ""),
                "profileId" to tx.profileId
            )
        }

        val summaryMap = mapOf(
            "transactionCount" to snapshot.transactions.size.toLong(),
            "categoryCount" to snapshot.categories.size.toLong(),
            "walletCount" to snapshot.wallets.size.toLong(),
            "scheduleCount" to snapshot.monthlySchedules.size.toLong(),
            "totalNetBalance" to totalNetBalance
        )

        return mapOf(
            "appName" to "Dompet Bulanan",
            "schemaVersion" to SCHEMA_VERSION,
            "backupTimestampMillis" to backupMillis,
            "settings" to settingsMap,
            "budgetProfiles" to profilesList,
            "categories" to categoriesList,
            "wallets" to walletsList,
            "templates" to templatesList,
            "monthlyConfigs" to monthlyConfigsList,
            "monthlySchedules" to monthlySchedulesList,
            "transactions" to transactionsList,
            "summary" to summaryMap
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseFirestoreMapToSnapshot(data: Map<String, Any>): BackupSnapshotData {
        val settingsMap = data["settings"] as? Map<String, Any?> ?: emptyMap()
        val modeName = settingsMap["managementMode"] as? String ?: ManagementMode.COMBINED.name
        val mode = ManagementMode.entries.firstOrNull { it.name == modeName } ?: ManagementMode.COMBINED

        val settings = UserSettings(
            isDarkMode = (settingsMap["isDarkMode"] as? Boolean) ?: false,
            managementMode = mode,
            hasCompletedOnboarding = true,
            defaultInitialBalance = (settingsMap["defaultInitialBalance"] as? Number)?.toLong() ?: 0L,
            defaultMonthlyLimit = (settingsMap["defaultMonthlyLimit"] as? Number)?.toLong() ?: 3_000_000L
        )

        val profilesRaw = data["budgetProfiles"] as? List<Map<String, Any?>> ?: emptyList()
        val budgetProfiles = profilesRaw.mapNotNull { m ->
            val name = (m["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            BudgetProfileEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                name = name,
                yearMonth = (m["yearMonth"] as? String) ?: "",
                initialBalance = (m["initialBalance"] as? Number)?.toLong() ?: 0L,
                monthlyLimit = ((m["monthlyLimit"] as? Number)?.toLong() ?: 3_000_000L).coerceAtLeast(0L),
                colorHex = (m["colorHex"] as? Number)?.toLong() ?: 0xFF0D9488,
                isDefault = (m["isDefault"] as? Boolean) ?: false
            )
        }

        val categoriesRaw = data["categories"] as? List<Map<String, Any?>> ?: emptyList()
        val categories = categoriesRaw.mapNotNull { m ->
            val name = (m["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            val typeName = m["type"] as? String ?: TransactionType.EXPENSE.name
            val type = TransactionType.entries.firstOrNull { it.name == typeName } ?: TransactionType.EXPENSE
            CategoryEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                name = name,
                type = type,
                iconKey = (m["iconKey"] as? String) ?: "category",
                colorHex = (m["colorHex"] as? Number)?.toLong() ?: 0xFF0D9488,
                isDefault = (m["isDefault"] as? Boolean) ?: false
            )
        }

        val walletsRaw = data["wallets"] as? List<Map<String, Any?>> ?: emptyList()
        val wallets = walletsRaw.mapNotNull { m ->
            val name = (m["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            WalletEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                name = name,
                iconKey = (m["iconKey"] as? String) ?: "wallet",
                initialBalance = (m["initialBalance"] as? Number)?.toLong() ?: 0L,
                isDefault = (m["isDefault"] as? Boolean) ?: false
            )
        }

        val templatesRaw = data["templates"] as? List<Map<String, Any?>> ?: emptyList()
        val templates = templatesRaw.mapNotNull { m ->
            val title = (m["title"] as? String)?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            RecurringTemplateEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                title = title,
                amount = ((m["amount"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                categoryId = (m["categoryId"] as? Number)?.toLong() ?: 1L,
                categoryName = (m["categoryName"] as? String) ?: "Tagihan & Listrik",
                walletId = (m["walletId"] as? Number)?.toLong() ?: 1L,
                walletName = (m["walletName"] as? String) ?: "Dompet Tunai",
                note = (m["note"] as? String) ?: "",
                dayOfMonth = ((m["dayOfMonth"] as? Number)?.toInt() ?: 1).coerceIn(1, 28),
                profileId = ((m["profileId"] as? Number)?.toLong() ?: 1L).coerceAtLeast(1L)
            )
        }

        val configsRaw = data["monthlyConfigs"] as? List<Map<String, Any?>> ?: emptyList()
        val monthlyConfigs = configsRaw.mapNotNull { m ->
            val ym = (m["yearMonth"] as? String)?.trim().orEmpty()
            if (ym.isEmpty()) return@mapNotNull null
            MonthlyConfigEntity(
                yearMonth = ym,
                initialBalance = (m["initialBalance"] as? Number)?.toLong() ?: 0L,
                monthlyLimit = (m["monthlyLimit"] as? Number)?.toLong() ?: 3_000_000L
            )
        }

        val schedulesRaw = data["monthlySchedules"] as? List<Map<String, Any?>> ?: emptyList()
        val monthlySchedules = schedulesRaw.mapNotNull { m ->
            val title = (m["title"] as? String)?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val lastPaid = (m["lastPaidYearMonth"] as? String)?.trim()?.ifEmpty { null }
            MonthlyScheduleEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                title = title,
                dueDayOfMonth = ((m["dueDayOfMonth"] as? Number)?.toInt() ?: 1).coerceIn(1, 31),
                estimatedAmount = ((m["estimatedAmount"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                categoryId = (m["categoryId"] as? Number)?.toLong() ?: 1L,
                categoryName = (m["categoryName"] as? String) ?: "Tagihan & Listrik",
                walletId = (m["walletId"] as? Number)?.toLong() ?: 1L,
                walletName = (m["walletName"] as? String) ?: "Dompet Tunai",
                note = (m["note"] as? String) ?: "",
                isActive = (m["isActive"] as? Boolean) ?: true,
                lastPaidYearMonth = lastPaid,
                profileId = ((m["profileId"] as? Number)?.toLong() ?: 1L).coerceAtLeast(1L)
            )
        }

        val txRaw = data["transactions"] as? List<Map<String, Any?>> ?: emptyList()
        val transactions = txRaw.mapNotNull { m ->
            val amount = (m["amount"] as? Number)?.toLong() ?: 0L
            if (amount <= 0L) return@mapNotNull null
            val typeName = m["type"] as? String ?: TransactionType.EXPENSE.name
            val type = TransactionType.entries.firstOrNull { it.name == typeName } ?: TransactionType.EXPENSE
            TransactionEntity(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                type = type,
                amount = amount,
                categoryId = (m["categoryId"] as? Number)?.toLong() ?: 1L,
                categoryName = (m["categoryName"] as? String) ?: "Lainnya",
                walletId = (m["walletId"] as? Number)?.toLong() ?: 1L,
                walletName = (m["walletName"] as? String) ?: "Dompet Tunai",
                timestampMillis = (m["timestampMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                note = (m["note"] as? String) ?: "",
                receiptImagePath = (m["receiptImagePath"] as? String)?.trim()?.ifEmpty { null },
                profileId = ((m["profileId"] as? Number)?.toLong() ?: 1L).coerceAtLeast(1L)
            )
        }

        return BackupSnapshotData(
            settings = settings,
            transactions = transactions,
            categories = categories,
            wallets = wallets,
            templates = templates,
            monthlyConfigs = monthlyConfigs,
            monthlySchedules = monthlySchedules,
            budgetProfiles = budgetProfiles
        )
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
