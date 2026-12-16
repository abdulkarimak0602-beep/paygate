package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BangladeshPaymentCatalog
import com.example.model.BankAccount
import com.example.model.BankAccountType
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
    bankAccounts: List<BankAccount>,
    payouts: List<PayoutRecord>,
    userEmail: String?,
    isMutating: Boolean,
    openPayoutDialogInitially: Boolean,
    onConsumeOpenPayout: () -> Unit,
    onAddBankAccount: (String, String, String, String, String, BankAccountType, Boolean) -> Unit,
    onSetPrimaryBankAccount: (BankAccount) -> Unit,
    onDeleteBankAccount: (BankAccount) -> Unit,
    onRequestPayout: (Long, String?) -> Unit,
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
    var showAddBankSheet by remember { mutableStateOf(false) }

    var merchantName by remember(profile.merchantName) { mutableStateOf(profile.merchantName) }
    var selectedCurrency by remember(profile.currency) { mutableStateOf(profile.currencyEnum) }
    var selectedEnv by remember(profile.environment) { mutableStateOf(profile.environmentEnum) }
    var feeBps by remember(profile.feeBasisPoints) { mutableLongStateOf(profile.feeBasisPoints) }
    var fixedCents by remember(profile.fixedFeeCents) { mutableLongStateOf(profile.fixedFeeCents) }
    var payoutLabel by remember(profile.payoutAccountLabel) { mutableStateOf(profile.payoutAccountLabel) }
    var webhookUrl by remember(profile.webhookUrl) { mutableStateOf(profile.webhookUrl) }

    val primaryBank = remember(bankAccounts) {
        bankAccounts.firstOrNull { it.primaryAccount } ?: bankAccounts.firstOrNull()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Bangladeshi Receiving Bank Accounts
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Bangladeshi Receiving Banks", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = { showAddBankSheet = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_bd_bank_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Bank")
                        }
                    }

                    if (bankAccounts.isEmpty()) {
                        Text(
                            text = "Add a Bangladeshi bank account (DBBL, Islami Bank, BRAC, City Bank, EBL, Sonali, etc.) with its 9-digit routing number to receive payouts via BEFTN/NPSB.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bankAccounts.forEach { acc ->
                            Surface(
                                color = if (acc.primaryAccount) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = acc.bankName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (acc.primaryAccount) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "PRIMARY",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${acc.accountHolderName} • ${acc.accountTypeEnum.displayName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "A/C ${acc.accountNumber} • Routing ${acc.routingNumber} • ${acc.branchName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (!acc.primaryAccount) {
                                        TextButton(
                                            onClick = { onSetPrimaryBankAccount(acc) },
                                            enabled = !isMutating
                                        ) {
                                            Text("Use")
                                        }
                                    }

                                    IconButton(
                                        onClick = { onDeleteBankAccount(acc) },
                                        enabled = !isMutating,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete bank account",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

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
                        Text("Payouts & Withdrawals", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = formatCents(profile.settledBalanceCents, profile.currencyEnum),
                            style = MonoAmountStyle.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Active Destination: ${primaryBank?.let { "${it.bankName} (${it.maskedLabel()})" } ?: profile.payoutAccountLabel}",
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
                        Text("Withdraw to Bangladeshi Bank")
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        GatewayCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = selectedCurrency == cur,
                                onClick = { selectedCurrency = cur },
                                label = { Text("${cur.code} (${cur.symbol.trim()})") },
                                modifier = Modifier.testTag("currency_chip_${cur.code.lowercase()}")
                            )
                        }
                    }

                    Text("Fee Schedule", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val presets = listOf(
                            Triple(185L, 0L, "1.85% BD MFS"),
                            Triple(250L, 0L, "2.5% Card"),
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
                        label = { Text("Fallback Payout Label") },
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
                        Text(
                            text = if (userEmail != null) "Google Account" else "Device Storage Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = userEmail ?: "Data saved locally on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (userEmail != null) {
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
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddBankSheet) {
        AddBangladeshiBankSheet(
            isMutating = isMutating,
            onDismiss = { showAddBankSheet = false },
            onSave = { bankName, branch, routing, holder, accNum, accType, isPrimary ->
                onAddBankAccount(bankName, branch, routing, holder, accNum, accType, isPrimary)
                showAddBankSheet = false
            }
        )
    }

    if (showPayoutDialog) {
        PayoutDialog(
            profile = profile,
            bankAccounts = bankAccounts,
            isMutating = isMutating,
            onDismiss = {
                showPayoutDialog = false
                onConsumeOpenPayout()
            },
            onConfirm = { cents, destOverride ->
                onRequestPayout(cents, destOverride)
                showPayoutDialog = false
                onConsumeOpenPayout()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBangladeshiBankSheet(
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, BankAccountType, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedBank by remember { mutableStateOf(BangladeshPaymentCatalog.bangladeshBanks.first()) }
    var showBankPicker by remember { mutableStateOf(false) }
    var branchName by remember { mutableStateOf("") }
    var routingNumber by remember { mutableStateOf("") }
    var holderName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var accountType by remember { mutableStateOf(BankAccountType.SAVINGS) }
    var setAsPrimary by remember { mutableStateOf(true) }

    val routingValid = routingNumber.matches(Regex("^[0-9]{9}$"))
    val accountValid = accountNumber.matches(Regex("^[0-9\\-]{6,24}$"))
    val canSubmit = selectedBank.trim().length >= 2 &&
        branchName.trim().length >= 2 &&
        routingValid &&
        holderName.trim().length >= 2 &&
        accountValid &&
        !isMutating

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Bangladeshi Bank Account",
                style = MaterialTheme.typography.titleLarge
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showBankPicker = true }
                    .testTag("select_bd_bank_field")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bangladeshi Bank",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedBank,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Choose bank")
                }
            }

            OutlinedTextField(
                value = branchName,
                onValueChange = { if (it.length <= 80) branchName = it },
                label = { Text("Branch Name (e.g. Gulshan Branch, Dhaka)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bd_bank_branch_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = routingNumber,
                onValueChange = { input ->
                    val digits = input.filter { it.isDigit() }.take(9)
                    routingNumber = digits
                },
                label = { Text("9-Digit Bangladesh Bank Routing Number") },
                supportingText = {
                    Text(if (routingNumber.isNotEmpty() && !routingValid) "Must be exactly 9 digits" else "Used for BEFTN / NPSB / RTGS transfers")
                },
                isError = routingNumber.isNotEmpty() && !routingValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bd_bank_routing_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = holderName,
                onValueChange = { if (it.length <= 80) holderName = it },
                label = { Text("Account Holder Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bd_bank_holder_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = accountNumber,
                onValueChange = { input ->
                    val cleaned = input.filter { it.isDigit() || it == '-' }.take(24)
                    accountNumber = cleaned
                },
                label = { Text("Bank Account Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bd_bank_account_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Text("Account Type", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BankAccountType.entries.forEach { t ->
                    FilterChip(
                        selected = accountType == t,
                        onClick = { accountType = t },
                        label = { Text(t.displayName) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Primary Receiving Account", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Use as default settlement destination",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = setAsPrimary, onCheckedChange = { setAsPrimary = it })
            }

            Button(
                onClick = {
                    onSave(
                        selectedBank,
                        branchName,
                        routingNumber,
                        holderName,
                        accountNumber,
                        accountType,
                        setAsPrimary
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_bd_bank_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Bangladeshi Bank Account")
            }
        }
    }

    if (showBankPicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) BangladeshPaymentCatalog.bangladeshBanks
            else BangladeshPaymentCatalog.bangladeshBanks.filter { it.lowercase().contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showBankPicker = false },
            title = { Text("Select Bangladeshi Bank") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search DBBL, Islami, BRAC, City...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filtered.forEach { bank ->
                            Surface(
                                color = if (bank == selectedBank) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedBank = bank
                                        showBankPicker = false
                                    }
                            ) {
                                Text(
                                    text = bank,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBankPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PayoutDialog(
    profile: GatewayProfile,
    bankAccounts: List<BankAccount>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String?) -> Unit
) {
    val maxMajor = profile.settledBalanceCents / 100.0
    var amountText by remember {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", maxMajor))
    }
    var selectedAccount by remember(bankAccounts) {
        mutableStateOf(bankAccounts.firstOrNull { it.primaryAccount } ?: bankAccounts.firstOrNull())
    }
    val parsedCents = remember(amountText) {
        val d = amountText.toDoubleOrNull() ?: 0.0
        round(d * 100.0).toLong()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw to Bangladeshi Bank") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Available: ${formatCents(profile.settledBalanceCents, profile.currencyEnum)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (bankAccounts.isNotEmpty()) {
                    Text("Select Receiving Bank", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bankAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccount?.id == acc.id,
                                onClick = { selectedAccount = acc },
                                label = { Text(acc.maskedLabel()) }
                            )
                        }
                    }
                }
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
                onClick = { onConfirm(parsedCents, selectedAccount?.maskedLabel()) },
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
