package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GatewayEnvironment
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentMethod
import com.example.model.TransactionStatus
import com.example.model.formatCents
import com.example.model.formatTimestamp
import com.example.ui.theme.HeroAccentCyan
import com.example.ui.theme.HeroAccentEmerald
import com.example.ui.theme.HeroCardEnd
import com.example.ui.theme.HeroCardStart
import com.example.ui.theme.MonoAmountStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun GatewayHeroCard(
    profile: GatewayProfile,
    todayVolumeCents: Long,
    onToggleMode: () -> Unit,
    onChargeClick: () -> Unit,
    onNewLinkClick: () -> Unit,
    onPayoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = profile.currencyEnum
    val isLive = profile.environmentEnum == GatewayEnvironment.LIVE

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroCardStart, HeroCardEnd)
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.merchantName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Settlement: ${profile.payoutAccountLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        color = if (isLive) HeroAccentEmerald.copy(alpha = 0.2f) else Color(0xFFF59E0B).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleMode)
                            .testTag("environment_toggle_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isLive) HeroAccentEmerald else Color(0xFFFBBF24))
                            )
                            Text(
                                text = profile.environmentEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLive) HeroAccentEmerald else Color(0xFFFDE68A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = formatCents(profile.settledBalanceCents, currency),
                    style = MonoAmountStyle.copy(fontSize = 34.sp, lineHeight = 40.sp),
                    color = Color.White
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroSubMetric(
                        label = "Pending / Auth",
                        value = formatCents(profile.pendingBalanceCents, currency),
                        accent = Color(0xFFFBBF24),
                        modifier = Modifier.weight(1f)
                    )
                    HeroSubMetric(
                        label = "Today's Volume",
                        value = formatCents(todayVolumeCents, currency),
                        accent = HeroAccentCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroActionPill(
                        icon = Icons.Default.Bolt,
                        label = stringResource(R.string.action_charge),
                        highlighted = true,
                        onClick = onChargeClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_charge_button")
                    )
                    HeroActionPill(
                        icon = Icons.Default.AddLink,
                        label = stringResource(R.string.action_new_link),
                        highlighted = false,
                        onClick = onNewLinkClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_new_link_button")
                    )
                    HeroActionPill(
                        icon = Icons.AutoMirrored.Filled.CallMade,
                        label = stringResource(R.string.action_payout),
                        highlighted = false,
                        onClick = onPayoutClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_payout_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSubMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoAmountStyle.copy(fontSize = 15.sp),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (highlighted) HeroAccentEmerald else Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) Color(0xFF022C22) else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) Color(0xFF022C22) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VolumePulseChart(
    transactions: List<GatewayTransaction>,
    modifier: Modifier = Modifier
) {
    val dayBuckets = remember(transactions) {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val days = (6 downTo 0).map { offset ->
            val c = Calendar.getInstance().apply {
                time = cal.time
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            keyFmt.format(c.time) to fmt.format(c.time)
        }
        val totalsByKey = mutableMapOf<String, Long>()
        transactions
            .filter { it.statusEnum == TransactionStatus.SETTLED || it.statusEnum == TransactionStatus.AUTHORIZED }
            .forEach { tx ->
                val date = tx.createdAt?.toDate() ?: Date()
                val k = keyFmt.format(date)
                totalsByKey[k] = (totalsByKey[k] ?: 0L) + tx.amountCents
            }
        days.map { (k, label) -> label to (totalsByKey[k] ?: 0L) }
    }

    val maxCents = remember(dayBuckets) {
        (dayBuckets.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(100L)
    }
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "7-Day Gateway Volume",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "GROSS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val count = dayBuckets.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
                val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                dayBuckets.forEachIndexed { idx, (_, value) ->
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius
                    )
                    val ratio = (value.toFloat() / maxCents.toFloat()).coerceIn(0f, 1f)
                    val barHeight = if (value > 0) (size.height * ratio).coerceAtLeast(8.dp.toPx()) else 4.dp.toPx()
                    drawRoundRect(
                        color = if (value > 0) barColor else barColor.copy(alpha = 0.25f),
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = radius
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayBuckets.forEach { (label, _) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: GatewayTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val methodIcon = when (tx.methodEnum) {
        PaymentMethod.BD_MFS -> Icons.Default.PhoneAndroid
        PaymentMethod.BD_BANK_WALLET -> Icons.Default.AccountBalanceWallet
        PaymentMethod.BD_BANK_ACCOUNT, PaymentMethod.BANK_ACH -> Icons.Default.AccountBalance
        PaymentMethod.BD_BANGLA_QR, PaymentMethod.QR_LINK -> Icons.Default.QrCode2
        PaymentMethod.BD_PAYMENT_SYSTEM -> Icons.Default.Payments
        PaymentMethod.CARD -> Icons.Default.CreditCard
        PaymentMethod.TERMINAL -> Icons.Default.PointOfSale
    }
    val status = tx.statusEnum
    val amountColor = when (status) {
        TransactionStatus.SETTLED -> MaterialTheme.colorScheme.primary
        TransactionStatus.REFUNDED, TransactionStatus.DECLINED, TransactionStatus.VOIDED -> MaterialTheme.colorScheme.error
        TransactionStatus.AUTHORIZED, TransactionStatus.PENDING -> MaterialTheme.colorScheme.tertiary
    }
    val railLabel = listOfNotNull(
        tx.methodEnum.displayName,
        tx.paymentProvider?.takeIf { it.isNotBlank() }
    ).joinToString(" • ")

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = methodIcon,
                    contentDescription = railLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = tx.customerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$railLabel • ${formatTimestamp(tx.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatCents(tx.amountCents, tx.currencyEnum),
                    style = MonoAmountStyle.copy(fontSize = 15.sp),
                    color = amountColor
                )
                StatusPill(status = status)
            }
        }
    }
}

@Composable
fun StatusPill(status: TransactionStatus) {
    val (bg, fg) = when (status) {
        TransactionStatus.SETTLED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TransactionStatus.AUTHORIZED, TransactionStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TransactionStatus.REFUNDED, TransactionStatus.DECLINED, TransactionStatus.VOIDED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.displayName.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun DeterministicQrCode(
    payload: String,
    modifier: Modifier = Modifier
) {
    val matrix = remember(payload) {
        val size = 21
        val grid = Array(size) { BooleanArray(size) }

        fun drawFinder(startR: Int, startC: Int) {
            for (r in 0 until 7) {
                for (c in 0 until 7) {
                    val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                    val isCenter = r in 2..4 && c in 2..4
                    grid[startR + r][startC + c] = isBorder || isCenter
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        var seed = payload.hashCode().toLong() and 0xFFFFFFFFL
        if (seed == 0L) seed = 0x5A17C9E3L

        for (r in 0 until size) {
            for (c in 0 until size) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= size - 8
                val inBottomLeft = r >= size - 8 && c < 8
                if (!inTopLeft && !inTopRight && !inBottomLeft) {
                    seed = (seed * 6364136223846793005L + 1442695040888963407L)
                    grid[r][c] = ((seed ushr 33) and 1L) == 1L
                }
            }
        }
        grid
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val gridSize = matrix.size
            val cell = size.minDimension / gridSize
            val offsetX = (size.width - cell * gridSize) / 2f
            val offsetY = (size.height - cell * gridSize) / 2f
            val dark = Color(0xFF0B1220)

            for (r in 0 until gridSize) {
                for (c in 0 until gridSize) {
                    if (matrix[r][c]) {
                        drawRoundRect(
                            color = dark,
                            topLeft = Offset(offsetX + c * cell, offsetY + r * cell),
                            size = Size(cell * 0.9f, cell * 0.9f),
                            cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    tx: GatewayTransaction,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onCapture: () -> Unit,
    onVoid: () -> Unit,
    onRefund: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = tx.currencyEnum

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tx.referenceCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(status = tx.statusEnum)
            }

            Text(
                text = formatCents(tx.amountCents, currency),
                style = MonoAmountStyle.copy(fontSize = 32.sp),
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReceiptLine("Customer", tx.customerName)
                    if (tx.customerEmail.isNotBlank()) {
                        ReceiptLine("Receipt Email / Phone", tx.customerEmail)
                    }
                    ReceiptLine("Description", tx.description)
                    ReceiptLine("Payment Channel", tx.methodEnum.displayName)
                    if (!tx.paymentProvider.isNullOrBlank()) {
                        ReceiptLine("Provider / Bank", tx.paymentProvider)
                    }
                    ReceiptLine("Environment", tx.environmentEnum.label)
                    ReceiptLine("Timestamp", formatTimestamp(tx.createdAt))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReceiptLine("Gross Amount", formatCents(tx.amountCents, currency), mono = true)
                    ReceiptLine("Gateway Fee", "-${formatCents(tx.feeCents, currency)}", mono = true)
                    ReceiptLine("Net Proceeds", formatCents(tx.netCents, currency), mono = true, bold = true)
                }
            }

            when (tx.statusEnum) {
                TransactionStatus.AUTHORIZED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onVoid,
                            enabled = !isMutating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tx_void_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Void Auth")
                        }
                        Button(
                            onClick = onCapture,
                            enabled = !isMutating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tx_capture_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Capture")
                        }
                    }
                }
                TransactionStatus.PENDING -> {
                    Button(
                        onClick = onCapture,
                        enabled = !isMutating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tx_settle_pending_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Confirm & Settle")
                    }
                }
                TransactionStatus.SETTLED -> {
                    OutlinedButton(
                        onClick = onRefund,
                        enabled = !isMutating,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tx_refund_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Issue Full Refund")
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ReceiptLine(
    label: String,
    value: String,
    mono: Boolean = false,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = if (mono) {
                MonoAmountStyle.copy(
                    fontSize = 14.sp,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
                )
            } else {
                MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
