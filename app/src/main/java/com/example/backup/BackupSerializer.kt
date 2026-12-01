package com.example.backup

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
import org.json.JSONArray
import org.json.JSONObject

object BackupSerializer {

    fun toJson(
        snapshot: BackupSnapshotData,
        imageBase64Provider: ((String) -> String?)? = null
    ): String {
        val now = System.currentTimeMillis()
        val root = JSONObject().apply {
            put("app", "Dompet Bulanan")
            put("schemaVersion", 4)
            put("backupTimestampMillis", now)

            put("settings", JSONObject().apply {
                put("isDarkMode", snapshot.settings.isDarkMode)
                put("managementMode", snapshot.settings.managementMode.name)
                put("defaultInitialBalance", snapshot.settings.defaultInitialBalance)
                put("defaultMonthlyLimit", snapshot.settings.defaultMonthlyLimit)
            })

            put("budgetProfiles", JSONArray().apply {
                snapshot.budgetProfiles.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("yearMonth", p.yearMonth)
                        put("initialBalance", p.initialBalance)
                        put("monthlyLimit", p.monthlyLimit)
                        put("colorHex", p.colorHex)
                        put("isDefault", p.isDefault)
                    })
                }
            })

            put("categories", JSONArray().apply {
                snapshot.categories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("type", cat.type.name)
                        put("iconKey", cat.iconKey)
                        put("colorHex", cat.colorHex)
                        put("isDefault", cat.isDefault)
                    })
                }
            })

            put("wallets", JSONArray().apply {
                snapshot.wallets.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("iconKey", w.iconKey)
                        put("initialBalance", w.initialBalance)
                        put("isDefault", w.isDefault)
                    })
                }
            })

            put("templates", JSONArray().apply {
                snapshot.templates.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("amount", t.amount)
                        put("categoryId", t.categoryId)
                        put("categoryName", t.categoryName)
                        put("walletId", t.walletId)
                        put("walletName", t.walletName)
                        put("note", t.note)
                        put("dayOfMonth", t.dayOfMonth)
                        put("profileId", t.profileId)
                    })
                }
            })

            put("monthlyConfigs", JSONArray().apply {
                snapshot.monthlyConfigs.forEach { mc ->
                    put(JSONObject().apply {
                        put("yearMonth", mc.yearMonth)
                        put("initialBalance", mc.initialBalance)
                        put("monthlyLimit", mc.monthlyLimit)
                    })
                }
            })

            put("monthlySchedules", JSONArray().apply {
                snapshot.monthlySchedules.forEach { ms ->
                    put(JSONObject().apply {
                        put("id", ms.id)
                        put("title", ms.title)
                        put("dueDayOfMonth", ms.dueDayOfMonth)
                        put("estimatedAmount", ms.estimatedAmount)
                        put("categoryId", ms.categoryId)
                        put("categoryName", ms.categoryName)
                        put("walletId", ms.walletId)
                        put("walletName", ms.walletName)
                        put("note", ms.note)
                        put("isActive", ms.isActive)
                        put("lastPaidYearMonth", ms.lastPaidYearMonth ?: "")
                        put("profileId", ms.profileId)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                snapshot.transactions.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id)
                        put("type", tx.type.name)
                        put("amount", tx.amount)
                        put("categoryId", tx.categoryId)
                        put("categoryName", tx.categoryName)
                        put("walletId", tx.walletId)
                        put("walletName", tx.walletName)
                        put("timestampMillis", tx.timestampMillis)
                        put("note", tx.note)
                        put("receiptImagePath", tx.receiptImagePath ?: "")
                        put("profileId", tx.profileId)
                        if (!tx.receiptImagePath.isNullOrBlank() && imageBase64Provider != null) {
                            imageBase64Provider(tx.receiptImagePath)?.let { base64 ->
                                put("receiptImageBase64", base64)
                            }
                        }
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parsePreview(rawJson: String, sourceLabel: String): Result<BackupPreview> {
        return runCatching {
            val cleaned = rawJson.trim().removePrefix("\uFEFF")
            val root = JSONObject(cleaned)
            require(
                root.has("transactions") || root.has("settings") || root.has("categories") || root.has("wallets") || root.has("monthlySchedules") || root.has("budgetProfiles")
            ) {
                "Format file cadangan tidak dikenali sebagai cadangan Dompet Bulanan."
            }

            val parsed = parseBackupDataInternal(root)
            val timestamp = root.optLong("backupTimestampMillis", System.currentTimeMillis())
                .takeIf { it > 0L } ?: System.currentTimeMillis()

            val nowCal = java.util.Calendar.getInstance()
            val curYear = nowCal.get(java.util.Calendar.YEAR)
            val curMonth = nowCal.get(java.util.Calendar.MONTH)
            val curOpening = BalanceCalculator.computeAllProfilesMonthOpeningBalance(
                profiles = parsed.budgetProfiles,
                year = curYear,
                monthZeroBased = curMonth,
                allTransactions = parsed.transactions,
                monthlyConfigs = parsed.monthlyConfigs,
                fallbackDefaultBalance = parsed.settings.defaultInitialBalance
            )
            val (curStart, curEnd) = Formatters.monthRangeMillis(curYear, curMonth)
            val curTx = parsed.transactions.filter { it.timestampMillis in curStart..curEnd }
            val curIncome = curTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val curExpense = curTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val totalBalance = curOpening + curIncome - curExpense

            BackupPreview(
                backupTimestampMillis = timestamp,
                formattedDate = Formatters.formatDateTime(timestamp),
                transactionCount = parsed.transactions.size,
                categoryCount = parsed.categories.size,
                walletCount = parsed.wallets.size,
                templateCount = parsed.templates.size,
                scheduleCount = parsed.monthlySchedules.size,
                profileCount = parsed.budgetProfiles.size.coerceAtLeast(1),
                totalNetBalance = totalBalance,
                sourceLabel = sourceLabel,
                rawJson = cleaned
            )
        }
    }

    fun parseBackupData(
        rawJson: String,
        imageRestorer: ((existingPath: String?, base64: String) -> String?)? = null,
        existingPathValidator: ((String) -> Boolean)? = null
    ): Result<BackupSnapshotData> {
        return runCatching {
            val cleaned = rawJson.trim().removePrefix("\uFEFF")
            parseBackupDataInternal(
                root = JSONObject(cleaned),
                imageRestorer = imageRestorer,
                existingPathValidator = existingPathValidator
            )
        }
    }

    private fun parseBackupDataInternal(
        root: JSONObject,
        imageRestorer: ((existingPath: String?, base64: String) -> String?)? = null,
        existingPathValidator: ((String) -> Boolean)? = null
    ): BackupSnapshotData {
        val settingsObj = root.optJSONObject("settings")
        val mode = settingsObj?.optString("managementMode", ManagementMode.COMBINED.name)
            ?.let { runCatching { ManagementMode.valueOf(it) }.getOrNull() }
            ?: ManagementMode.COMBINED

        val settings = UserSettings(
            isDarkMode = settingsObj?.optBoolean("isDarkMode", false) ?: false,
            managementMode = mode,
            hasCompletedOnboarding = true,
            defaultInitialBalance = settingsObj?.optLong("defaultInitialBalance", 0L) ?: 0L,
            defaultMonthlyLimit = settingsObj?.optLong("defaultMonthlyLimit", 3_000_000L) ?: 3_000_000L
        )

        val budgetProfiles = buildList {
            val arr = root.optJSONArray("budgetProfiles")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    add(
                        BudgetProfileEntity(
                            id = obj.optLong("id", 0L),
                            name = name,
                            yearMonth = obj.optString("yearMonth", ""),
                            initialBalance = obj.optLong("initialBalance", 0L),
                            monthlyLimit = obj.optLong("monthlyLimit", 3_000_000L).coerceAtLeast(0L),
                            colorHex = obj.optLong("colorHex", 0xFF0D9488),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }
        }

        val categories = buildList {
            val arr = root.optJSONArray("categories")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val type = obj.optString("type", "EXPENSE")
                        .let { runCatching { TransactionType.valueOf(it) }.getOrDefault(TransactionType.EXPENSE) }
                    add(
                        CategoryEntity(
                            id = obj.optLong("id", 0L),
                            name = name,
                            type = type,
                            iconKey = obj.optString("iconKey", "category"),
                            colorHex = obj.optLong("colorHex", 0xFF0D9488),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }
        }

        val wallets = buildList {
            val arr = root.optJSONArray("wallets")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    add(
                        WalletEntity(
                            id = obj.optLong("id", 0L),
                            name = name,
                            iconKey = obj.optString("iconKey", "wallet"),
                            initialBalance = obj.optLong("initialBalance", 0L),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }
        }

        val templates = buildList {
            val arr = root.optJSONArray("templates")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    add(
                        RecurringTemplateEntity(
                            id = obj.optLong("id", 0L),
                            title = title,
                            amount = obj.optLong("amount", 0L).coerceAtLeast(0L),
                            categoryId = obj.optLong("categoryId", 1L),
                            categoryName = obj.optString("categoryName", "Tagihan & Listrik"),
                            walletId = obj.optLong("walletId", 1L),
                            walletName = obj.optString("walletName", "Dompet Tunai"),
                            note = obj.optString("note", ""),
                            dayOfMonth = obj.optInt("dayOfMonth", 1).coerceIn(1, 28),
                            profileId = obj.optLong("profileId", 1L).coerceAtLeast(1L)
                        )
                    )
                }
            }
        }

        val monthlyConfigs = buildList {
            val arr = root.optJSONArray("monthlyConfigs")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ym = obj.optString("yearMonth", "").trim()
                    if (ym.isEmpty()) continue
                    add(
                        MonthlyConfigEntity(
                            yearMonth = ym,
                            initialBalance = obj.optLong("initialBalance", 0L),
                            monthlyLimit = obj.optLong("monthlyLimit", 3_000_000L)
                        )
                    )
                }
            }
        }

        val monthlySchedules = buildList {
            val arr = root.optJSONArray("monthlySchedules")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    val lastPaid = obj.optString("lastPaidYearMonth", "").trim().ifEmpty { null }
                    add(
                        MonthlyScheduleEntity(
                            id = obj.optLong("id", 0L),
                            title = title,
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 1).coerceIn(1, 31),
                            estimatedAmount = obj.optLong("estimatedAmount", 0L).coerceAtLeast(0L),
                            categoryId = obj.optLong("categoryId", 1L),
                            categoryName = obj.optString("categoryName", "Tagihan & Listrik"),
                            walletId = obj.optLong("walletId", 1L),
                            walletName = obj.optString("walletName", "Dompet Tunai"),
                            note = obj.optString("note", ""),
                            isActive = obj.optBoolean("isActive", true),
                            lastPaidYearMonth = lastPaid,
                            profileId = obj.optLong("profileId", 1L).coerceAtLeast(1L)
                        )
                    )
                }
            }
        }

        val transactions = buildList {
            val arr = root.optJSONArray("transactions")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val amount = obj.optLong("amount", 0L)
                    if (amount <= 0L) continue
                    val type = obj.optString("type", "EXPENSE")
                        .let { runCatching { TransactionType.valueOf(it) }.getOrDefault(TransactionType.EXPENSE) }
                    val rawReceiptPath = obj.optString("receiptImagePath", "").trim().ifEmpty { null }
                    val rawBase64 = obj.optString("receiptImageBase64", "").trim().ifEmpty { null }
                    val resolvedReceiptPath = when {
                        rawReceiptPath != null && (existingPathValidator?.invoke(rawReceiptPath) ?: true) -> {
                            rawReceiptPath
                        }
                        rawBase64 != null && imageRestorer != null -> {
                            imageRestorer(rawReceiptPath, rawBase64)
                        }
                        else -> null
                    }
                    add(
                        TransactionEntity(
                            id = obj.optLong("id", 0L),
                            type = type,
                            amount = amount,
                            categoryId = obj.optLong("categoryId", 1L),
                            categoryName = obj.optString("categoryName", "Lainnya"),
                            walletId = obj.optLong("walletId", 1L),
                            walletName = obj.optString("walletName", "Dompet Tunai"),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                            note = obj.optString("note", ""),
                            receiptImagePath = resolvedReceiptPath,
                            profileId = obj.optLong("profileId", 1L).coerceAtLeast(1L)
                        )
                    )
                }
            }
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
}
