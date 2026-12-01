package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ReceiptImageStorage
import com.example.data.local.TransactionEntity
import com.example.domain.BudgetAlertLevel
import com.example.domain.BudgetAlertState
import com.example.domain.CategoryBreakdown
import com.example.domain.Formatters
import com.example.domain.TransactionType
import com.example.ui.theme.DangerBrightRed
import com.example.ui.theme.DangerTextDark
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralDark
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.IncomeMint
import com.example.ui.theme.LightShadowDark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningTextDark
import com.example.ui.theme.WarningYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppTopHeader(
    title: String,
    subtitle: String,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0F766E),
            Color(0xFF0D9488)
        )
    )
    val shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = shape, clip = false)
            .clip(shape)
            .background(headerBrush)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp
                    ),
                    color = Color(0xFFCCFBF1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleTheme)
                    .testTag("theme_toggle_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Ganti Tema Terang atau Gelap",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isDark) "Terang" else "Gelap",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    contentPadding: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderStroke = if (isDark) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    } else {
        BorderStroke(0.75.dp, Color.White.copy(alpha = 0.9f))
    }

    val shadowModifier = if (!isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = LightShadowDark,
            spotColor = LightShadowDark
        )
    } else {
        Modifier
    }

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(shadowModifier)
            .then(clickModifier),
        shape = shape,
        color = surfaceColor,
        border = borderStroke,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun BudgetWarningBanner(
    alertState: BudgetAlertState,
    modifier: Modifier = Modifier
) {
    val visible = alertState.level != BudgetAlertLevel.SAFE
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val isExceeded = alertState.level == BudgetAlertLevel.EXCEEDED_100
        val bgBrush = if (isExceeded) {
            Brush.horizontalGradient(listOf(DangerBrightRed, Color(0xFFEF4444)))
        } else {
            Brush.horizontalGradient(listOf(WarningYellow, WarningOrange))
        }
        val textColor = if (isExceeded) DangerTextDark else WarningTextDark
        val icon = if (isExceeded) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber
        val message = if (isExceeded) {
            "Batas Pengeluaran Bulanan Terlampaui sebesar ${Formatters.formatRupiah(alertState.exceededAmount)}!"
        } else {
            "Peringatan: Pengeluaran sudah mencapai ${alertState.percentage}% dari batas bulanan! Sisa kuota ${Formatters.formatRupiah(alertState.remainingQuota)}"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("budget_warning_banner")
                .clip(RoundedCornerShape(16.dp))
                .background(bgBrush)
                .border(1.dp, textColor.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "Peringatan batas pengeluaran",
                        tint = textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = message,
                    color = textColor,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    )
                )
            }
        }
    }
}

fun categoryIcon(iconKey: String, categoryName: String = ""): ImageVector {
    return when {
        iconKey == "restaurant" || categoryName.contains("Makan", ignoreCase = true) -> Icons.Rounded.Restaurant
        iconKey == "directions_car" || categoryName.contains("Transport", ignoreCase = true) -> Icons.Rounded.DirectionsCar
        iconKey == "shopping_bag" || categoryName.contains("Belanja", ignoreCase = true) -> Icons.Rounded.ShoppingBag
        iconKey == "bolt" || categoryName.contains("Tagihan", ignoreCase = true) || categoryName.contains("Listrik", ignoreCase = true) -> Icons.Rounded.Bolt
        iconKey == "medical_services" || categoryName.contains("Kesehatan", ignoreCase = true) -> Icons.Rounded.MedicalServices
        iconKey == "movie" || categoryName.contains("Hiburan", ignoreCase = true) -> Icons.Rounded.Movie
        iconKey == "payments" || categoryName.contains("Gaji", ignoreCase = true) -> Icons.Rounded.Payments
        iconKey == "card_giftcard" || categoryName.contains("Bonus", ignoreCase = true) -> Icons.Rounded.CardGiftcard
        iconKey == "work" || categoryName.contains("Usaha", ignoreCase = true) -> Icons.Rounded.Work
        iconKey == "trending_up" || categoryName.contains("Investasi", ignoreCase = true) -> Icons.Rounded.TrendingUp
        iconKey == "more_horiz" || categoryName.contains("Lainnya", ignoreCase = true) -> Icons.Rounded.MoreHoriz
        else -> Icons.Rounded.Category
    }
}

fun walletIcon(iconKey: String, walletName: String = ""): ImageVector {
    return when {
        iconKey == "account_balance" || walletName.contains("Bank", ignoreCase = true) -> Icons.Rounded.AccountBalance
        iconKey == "qr_code_2" || walletName.contains("Wallet", ignoreCase = true) || walletName.contains("QRIS", ignoreCase = true) -> Icons.Rounded.QrCode2
        else -> Icons.Rounded.AccountBalanceWallet
    }
}

/**
 * Formats pure digit strings (e.g. "176500") visually as "176.500"
 * with exact bidirectional OffsetMapping so the cursor never jumps.
 */
class RupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val len = original.length
        if (len == 0) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }

        val sb = StringBuilder()
        val origToTrans = IntArray(len + 1)
        val transList = mutableListOf<Int>()

        for (i in 0 until len) {
            if (i > 0 && (len - i) % 3 == 0) {
                transList.add(i)
                sb.append('.')
            }
            origToTrans[i] = sb.length
            transList.add(i)
            sb.append(original[i])
        }
        origToTrans[len] = sb.length
        transList.add(len)

        val transToOrig = transList.toIntArray()
        val transformedStr = sb.toString()

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, len)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrig[offset.coerceIn(0, transformedStr.length)]
            }
        }

        return TransformedText(AnnotatedString(transformedStr), offsetMapping)
    }
}

@Composable
fun RupiahAmountField(
    rawDigits: String,
    onDigitsChange: (String) -> Unit,
    label: String = "Nominal (Rp)",
    modifier: Modifier = Modifier,
    showQuickChips: Boolean = true,
    placeholderText: String = "50.000",
    testTag: String = "rupiah_input_field"
) {
    val visualTransformation = remember { RupiahVisualTransformation() }
    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = rawDigits,
                selection = TextRange(rawDigits.length)
            )
        )
    }

    // Sync if caller updates rawDigits externally (e.g., quick chips or edit initialization)
    if (textFieldValue.text != rawDigits) {
        textFieldValue = TextFieldValue(
            text = rawDigits,
            selection = TextRange(rawDigits.length)
        )
    }

    Column(modifier = modifier) {
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { incoming ->
                val cleanDigits = incoming.text.filter { it.isDigit() }.take(13)
                val digitsBeforeCursor = incoming.text
                    .take(incoming.selection.end.coerceIn(0, incoming.text.length))
                    .count { it.isDigit() }
                    .coerceIn(0, cleanDigits.length)

                textFieldValue = TextFieldValue(
                    text = cleanDigits,
                    selection = TextRange(digitsBeforeCursor)
                )
                if (cleanDigits != rawDigits) {
                    onDigitsChange(cleanDigits)
                }
            },
            label = { Text(label) },
            prefix = {
                Text(
                    text = "Rp ",
                    style = MoneyTextStyle.copy(
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
            },
            placeholder = { Text(placeholderText) },
            visualTransformation = visualTransformation,
            textStyle = MoneyTextStyle.copy(
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            ),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )

        if (showQuickChips) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    10_000L to "+10rb",
                    25_000L to "+25rb",
                    50_000L to "+50rb",
                    100_000L to "+100rb",
                    500_000L to "+500rb"
                )
                presets.forEach { (delta, chipLabel) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val current = rawDigits.toLongOrNull() ?: 0L
                                val nextStr = (current + delta).toString()
                                textFieldValue = TextFieldValue(
                                    text = nextStr,
                                    selection = TextRange(nextStr.length)
                                )
                                onDigitsChange(nextStr)
                            }
                    ) {
                        Text(
                            text = chipLabel,
                            style = MoneyTextStyle.copy(
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun rememberReceiptImageBitmap(
    path: String?,
    fullSize: Boolean = false
): ImageBitmap? {
    val bitmapState by produceState<ImageBitmap?>(initialValue = null, key1 = path, key2 = fullSize) {
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val bmp = if (fullSize) {
                    ReceiptImageStorage.decodeFullBitmap(path)
                } else {
                    ReceiptImageStorage.decodeThumbnailBitmap(path)
                }
                bmp?.asImageBitmap()
            }
        }
    }
    return bitmapState
}

@Composable
fun TransactionItemRow(
    transaction: TransactionEntity,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onPreviewReceipt: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    profileBadgeName: String? = null,
    profileBadgeColorHex: Long? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isExpense = transaction.type == TransactionType.EXPENSE
    val amountColor = when {
        isExpense && isDark -> ExpenseCoralDark
        isExpense -> ExpenseCoral
        isDark -> IncomeMint
        else -> IncomeEmerald
    }
    val badgeBg = amountColor.copy(alpha = 0.12f)
    val receiptThumb = rememberReceiptImageBitmap(transaction.receiptImagePath, fullSize = false)

    SoftCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tx_row_${transaction.id}"),
        cornerRadius = 14.dp,
        contentPadding = 10.dp,
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon("", transaction.categoryName),
                    contentDescription = transaction.categoryName,
                    tint = amountColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.categoryName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!profileBadgeName.isNullOrBlank()) {
                        val pColor = Color(profileBadgeColorHex ?: 0xFF0D9488)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = pColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = profileBadgeName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = pColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (transaction.note.isNotBlank()) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${transaction.walletName} • ${Formatters.formatDateTime(transaction.timestampMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (receiptThumb != null && onPreviewReceipt != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onPreviewReceipt)
                            .testTag("receipt_badge_${transaction.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Image(
                                bitmap = receiptThumb,
                                contentDescription = "Thumbnail bukti transaksi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                            Icon(
                                imageVector = Icons.Rounded.Receipt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Lihat Struk",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isExpense) "-${Formatters.formatRupiah(transaction.amount)}" else "+${Formatters.formatRupiah(transaction.amount)}",
                    style = MoneyTextStyle.copy(fontSize = 14.sp),
                    color = amountColor
                )
                if (onEdit != null || onDelete != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .testTag("edit_tx_${transaction.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit transaksi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .testTag("delete_tx_${transaction.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus transaksi",
                                    tint = ExpenseCoral,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptPreviewDialog(
    transaction: TransactionEntity,
    onDismiss: () -> Unit
) {
    val isExpense = transaction.type == TransactionType.EXPENSE
    ReceiptPreviewDialog(
        imagePath = transaction.receiptImagePath,
        title = transaction.categoryName,
        subtitle = "${transaction.walletName} • ${Formatters.formatDateTime(transaction.timestampMillis)}",
        amountText = if (isExpense) "-${Formatters.formatRupiah(transaction.amount)}" else "+${Formatters.formatRupiah(transaction.amount)}",
        amountColor = if (isExpense) ExpenseCoralDark else IncomeMint,
        note = transaction.note.takeIf { it.isNotBlank() },
        onDismiss = onDismiss
    )
}

@Composable
fun ReceiptPreviewDialog(
    imagePath: String?,
    title: String,
    subtitle: String,
    amountText: String?,
    amountColor: Color?,
    note: String?,
    onDismiss: () -> Unit
) {
    val fullBitmap = rememberReceiptImageBitmap(imagePath, fullSize = true)
    var scale by remember(imagePath) { mutableFloatStateOf(1f) }
    var offset by remember(imagePath) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (fullBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(imagePath) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.4f
                                    }
                                }
                            )
                        }
                        .pointerInput(imagePath) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = newScale
                                if (newScale > 1.02f) {
                                    val maxX = size.width * (newScale - 1f) / 2f
                                    val maxY = size.height * (newScale - 1f) / 2f
                                    offset = Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    offset = Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = fullBitmap,
                        contentDescription = "Foto bukti transaksi $title",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = "Foto tidak tersedia",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Foto bukti transaksi tidak ditemukan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (scale > 1.05f) "Zoom ${String.format("%.1fx", scale)} • Ketuk 2x reset" else "Cubit atau ketuk 2x untuk zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (scale > 1.05f) {
                        TextButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        ) {
                            Text("Reset", color = Color.White)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_receipt_preview")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup preview foto",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom Transaction Info Overlay
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(14.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (!amountText.isNullOrBlank()) {
                            Text(
                                text = amountText,
                                style = MoneyTextStyle.copy(fontSize = 15.sp),
                                color = amountColor ?: IncomeMint
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    if (!note.isNullOrBlank()) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    breakdown: List<CategoryBreakdown>,
    totalExpense: Long,
    modifier: Modifier = Modifier
) {
    if (breakdown.isEmpty()) {
        SoftCard(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Category,
                    contentDescription = "Belum ada pengeluaran",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Belum ada data pengeluaran pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650),
        label = "donutSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    SoftCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Distribusi Pengeluaran per Kategori",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(126.dp)) {
                    val strokeWidth = 22.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )

                    var startAngle = -90f
                    breakdown.forEach { item ->
                        val sweep = (item.percentage / 100f) * 360f * sweepProgress
                        if (sweep > 0.5f) {
                            drawArc(
                                color = Color(item.colorHex),
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatRupiah(totalExpense),
                        style = MoneyTextStyle.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                breakdown.take(5).forEach { item ->
                    val color = Color(item.colorHex)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(
                                    text = item.categoryName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = String.format("%.1f%%", item.percentage),
                                style = MoneyTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = color,
                            trackColor = trackColor
                        )
                    }
                }
            }
        }
    }
}
