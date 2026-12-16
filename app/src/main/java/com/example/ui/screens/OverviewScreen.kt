package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentLink
import com.example.model.PaymentLinkStatus
import com.example.model.TransactionStatus
import com.example.model.formatCents
import com.example.ui.components.GatewayHeroCard
import com.example.ui.components.TransactionDetailSheet
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.VolumePulseChart
import com.example.ui.theme.MonoAmountStyle
import java.util.Calendar

@Composable
fun OverviewScreen(
    profile: GatewayProfile,
    transactions: List<GatewayTransaction>,
    paymentLinks: List<PaymentLink>,
    isMutating: Boolean,
    onToggleMode: () -> Unit,
    onNavigateToTerminal: () -> Unit,
    onNavigateToLinks: () -> Unit,
    onNavigateToPayouts: () -> Unit,
    onNavigateToLedger: () -> Unit,
    onTransitionTransaction: (GatewayTransaction, TransactionStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTx by remember { mutableStateOf<GatewayTransaction?>(null) }

    val todayVolumeCents = remember(transactions) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDayMs = cal.timeInMillis
        transactions
            .filter { tx ->
                val t = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                t >= startOfDayMs && (tx.statusEnum == TransactionStatus.SETTLED || tx.statusEnum == TransactionStatus.AUTHORIZED)
            }
            .sumOf { it.amountCents }
    }

    val settledOrAuth = remember(transactions) {
        transactions.filter { it.statusEnum == TransactionStatus.SETTLED || it.statusEnum == TransactionStatus.AUTHORIZED }
    }
    val approvalRate = remember(transactions) {
        if (transactions.isEmpty()) "100%"
        else {
            val pct = (settledOrAuth.size * 100) / transactions.size
            "$pct%"
        }
    }
    val avgTicketCents = remember(settledOrAuth) {
        if (settledOrAuth.isEmpty()) 0L
        else settledOrAuth.sumOf { it.amountCents } / settledOrAuth.size
    }
    val activeLinksCount = remember(paymentLinks) {
        paymentLinks.count { it.statusEnum == PaymentLinkStatus.ACTIVE }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            GatewayHeroCard(
                profile = profile,
                todayVolumeCents = todayVolumeCents,
                onToggleMode = onToggleMode,
                onChargeClick = onNavigateToTerminal,
                onNewLinkClick = onNavigateToLinks,
                onPayoutClick = onNavigateToPayouts,
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMiniCard(
                    title = "Approval Rate",
                    value = approvalRate,
                    icon = Icons.Default.TrendingUp,
                    modifier = Modifier.weight(1f)
                )
                KpiMiniCard(
                    title = "Avg Ticket",
                    value = formatCents(avgTicketCents, profile.currencyEnum),
                    icon = Icons.Default.Bolt,
                    mono = true,
                    modifier = Modifier.weight(1f)
                )
                KpiMiniCard(
                    title = "Active Links",
                    value = activeLinksCount.toString(),
                    icon = Icons.Default.Link,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            VolumePulseChart(
                transactions = transactions,
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (transactions.isNotEmpty()) {
                    TextButton(
                        onClick = onNavigateToLedger,
                        modifier = Modifier.testTag("overview_see_all_ledger")
                    ) {
                        Text("View Ledger")
                    }
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No transactions recorded yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap Charge above to run your first Virtual Terminal payment or create a shareable Payment Link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(transactions.take(6), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    onClick = { selectedTx = tx },
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    selectedTx?.let { tx ->
        val freshTx = transactions.firstOrNull { it.id == tx.id } ?: tx
        TransactionDetailSheet(
            tx = freshTx,
            isMutating = isMutating,
            onDismiss = { selectedTx = null },
            onCapture = {
                onTransitionTransaction(freshTx, TransactionStatus.SETTLED)
                selectedTx = null
            },
            onVoid = {
                onTransitionTransaction(freshTx, TransactionStatus.VOIDED)
                selectedTx = null
            },
            onRefund = {
                onTransitionTransaction(freshTx, TransactionStatus.REFUNDED)
                selectedTx = null
            }
        )
    }
}

@Composable
private fun KpiMiniCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    mono: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = if (mono) MonoAmountStyle.copy(fontSize = 15.sp) else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
