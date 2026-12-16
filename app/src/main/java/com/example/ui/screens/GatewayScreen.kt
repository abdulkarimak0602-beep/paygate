package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GatewayCurrency
import com.example.model.GatewayEnvironment
import com.example.model.GatewayProfile
import com.example.model.PayoutRecord
import com.example.model.PayoutStatus
import com.example.model.formatCents
import com.example.model.formatTimestamp
import com.example.ui.theme.MonoAmountStyle
import kotlin.math.round

@Composable
fun GatewayScreen(
    profile: GatewayProfile,
    payouts: List<PayoutRecord>,
    userEmail: String?,
    isMutating: Boolean,
    openPayoutDialogInitially: Boolean,
    onConsumeOpenPayout: () -> Unit,
    onRequestPayout: (Long) -> Unit,
    onCompletePayout: (PayoutRecord) -> Unit,
    onSaveConfig: (String, GatewayCurrency, GatewayEnvironment, Long, Long, String, String) -> Unit,
    onRotateKey: (GatewayEnvironment) -> Unit,
    onCopyMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPayoutDialog by remember(openPayoutDialogInitially) {
        mutableStateOf(openPayoutDialogInitially)
    }

    var merchantName by remember(profile.merchantName) { mutableStateOf(profile.merchantName) }
    var selectedCurrency by remember(profile.currency) { mutableStateOf(profile.currencyEnum) }
    var selectedEnv by remember(profile.environment) { mutableStateOf(profile.environmentEnum) }
    var feeBps by remember(profile.feeBasisPoints) { mutableLongStateOf(profile.feeBasisPoints) }
    var fixedCents by remember(profile.fixedFeeCents) { mutableLongStateOf(profile.fixedFeeCents) }
    var payoutLabel by remember(profile.payoutAccountLabel) { mutableStateOf(profile.payoutAccountLabel) }
    var webhookUrl by remember(profile.webhookUrl) { mutableStateOf(profile.webhookUrl) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Payouts & Withdrawals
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
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Payouts & Settlement", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = formatCents(profile.settledBalanceCents, profile.currencyEnum),
                            style = MonoAmountStyle.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Destination: ${profile.payoutAccountLabel.ifBlank { "Checking •••• 4821" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { showPayoutDialog = true },
                        enabled = profile.settledBalanceCents > 0L && !isMutating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_payout_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.CallMade, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Withdraw Settled Funds")
                    }

                    if (payouts.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        payouts.take(5).forEach { po ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${po.referenceCode} • ${po.destinationLabel}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${po.statusEnum.displayName} • ${formatTimestamp(po.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = formatCents(po.amountCents, po.currencyEnum),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (po.statusEnum == PayoutStatus.PROCESSING) {
                                        IconButton(
                                            onClick = { onCompletePayout(po) },
                                            enabled = !isMutating,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = "Mark payout completed",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gateway Configuration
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
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Gateway Configuration", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { if (it.length <= 80) merchantName = it },
                        label = { Text("Merchant Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("config_merchant_name"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Text("Environment", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GatewayEnvironment.entries.forEach { env ->
                            FilterChip(
                                selected = selectedEnv == env,
                                onClick = { selectedEnv = env },
                                label = { Text(env.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Settlement Currency", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GatewayCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = selectedCurrency == cur,
                                onClick = { selectedCurrency = cur },
                                label = { Text(cur.code) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Fee Schedule", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val presets = listOf(
                            Triple(290L, 30L, "2.9% + 30¢"),
                            Triple(150L, 10L, "1.5% + 10¢"),
                            Triple(0L, 0L, "0% Personal")
                        )
                        presets.forEach { (bps, fix, label) ->
                            FilterChip(
                                selected = feeBps == bps && fixedCents == fix,
                                onClick = {
                                    feeBps = bps
                                    fixedCents = fix
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = payoutLabel,
                        onValueChange = { if (it.length <= 80) payoutLabel = it },
                        label = { Text("Payout Destination Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = webhookUrl,
                        onValueChange = { if (it.length <= 300) webhookUrl = it },
                        label = { Text("Webhook Endpoint URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Button(
                        onClick = {
                            onSaveConfig(
                                merchantName,
                                selectedCurrency,
                                selectedEnv,
                                feeBps,
                                fixedCents,
                                payoutLabel,
                                webhookUrl
                            )
                        },
                        enabled = merchantName.trim().isNotEmpty() && !isMutating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_gateway_config_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save Gateway Settings")
                    }
                }
            }
        }

        // Developer API Credentials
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
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("API & Checkout Credentials", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Publishable Key (${profile.environmentEnum.label})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = profile.publishableKey,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("PayGate Key", profile.publishableKey))
                                onCopyMessage("Publishable key copied")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Key")
                        }
                        OutlinedButton(
                            onClick = { onRotateKey(profile.environmentEnum) },
                            enabled = !isMutating,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("rotate_key_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rotate")
                        }
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Google Account", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = userEmail ?: "Signed in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_sign_out))
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showPayoutDialog) {
        PayoutDialog(
            profile = profile,
            isMutating = isMutating,
            onDismiss = {
                showPayoutDialog = false
                onConsumeOpenPayout()
            },
            onConfirm = { cents ->
                onRequestPayout(cents)
                showPayoutDialog = false
                onConsumeOpenPayout()
            }
        )
    }
}

@Composable
private fun PayoutDialog(
    profile: GatewayProfile,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val maxMajor = profile.settledBalanceCents / 100.0
    var amountText by remember {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", maxMajor))
    }
    val parsedCents = remember(amountText) {
        val d = amountText.toDoubleOrNull() ?: 0.0
        round(d * 100.0).toLong()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw Settled Funds") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Available: ${formatCents(profile.settledBalanceCents, profile.currencyEnum)} to ${profile.payoutAccountLabel.ifBlank { "Checking •••• 4821" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
                    },
                    label = { Text("Amount (${profile.currency})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedCents) },
                enabled = parsedCents in 1L..profile.settledBalanceCents && !isMutating
            ) {
                Text("Initiate Payout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
