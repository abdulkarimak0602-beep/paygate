package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GatewayEnvironment
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentLink
import com.example.model.PaymentLinkStatus
import com.example.model.PaymentMethod
import com.example.model.TransactionStatus
import com.example.model.calculateFeeCents
import com.example.model.formatCents
import com.example.ui.components.DeterministicQrCode
import com.example.ui.theme.MonoAmountStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectScreen(
    profile: GatewayProfile,
    paymentLinks: List<PaymentLink>,
    isMutating: Boolean,
    initialTab: Int,
    lastCreatedTransaction: GatewayTransaction?,
    onDismissReceipt: () -> Unit,
    onProcessCharge: (Long, String, String, String, PaymentMethod, TransactionStatus) -> Unit,
    onCreateLink: (String, String, Long, Boolean) -> Unit,
    onToggleLinkStatus: (PaymentLink) -> Unit,
    onDeleteLink: (String) -> Unit,
    onRecordLinkCheckout: (PaymentLink, String, String) -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showCreateLinkSheet by remember { mutableStateOf(false) }
    var qrPreviewLink by remember { mutableStateOf<PaymentLink?>(null) }
    var checkoutLinkTarget by remember { mutableStateOf<PaymentLink?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("collect_tab_terminal")
            ) {
                Text("Virtual Terminal")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("collect_tab_links")
            ) {
                Text("Payment Links")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            VirtualTerminalContent(
                profile = profile,
                isMutating = isMutating,
                onProcessCharge = onProcessCharge
            )
        } else {
            PaymentLinksContent(
                profile = profile,
                paymentLinks = paymentLinks,
                isMutating = isMutating,
                onOpenCreateLink = { showCreateLinkSheet = true },
                onShowQr = { qrPreviewLink = it },
                onToggleStatus = onToggleLinkStatus,
                onDelete = onDeleteLink,
                onRecordCheckout = { checkoutLinkTarget = it },
                onCopyMessage = onCopyMessage
            )
        }
    }

    if (showCreateLinkSheet) {
        CreatePaymentLinkSheet(
            profile = profile,
            isMutating = isMutating,
            onDismiss = { showCreateLinkSheet = false },
            onCreate = { title, desc, cents, reusable ->
                onCreateLink(title, desc, cents, reusable)
                showCreateLinkSheet = false
            }
        )
    }

    qrPreviewLink?.let { link ->
        QrPreviewDialog(
            profile = profile,
            link = link,
            onDismiss = { qrPreviewLink = null },
            onCopyMessage = onCopyMessage,
            onSimulatePay = {
                qrPreviewLink = null
                checkoutLinkTarget = link
            }
        )
    }

    checkoutLinkTarget?.let { link ->
        RecordLinkCheckoutDialog(
            link = link,
            isMutating = isMutating,
            onDismiss = { checkoutLinkTarget = null },
            onConfirm = { name, email ->
                onRecordLinkCheckout(link, name, email)
                checkoutLinkTarget = null
            }
        )
    }

    lastCreatedTransaction?.let { tx ->
        InstantReceiptDialog(
            tx = tx,
            onDismiss = onDismissReceipt
        )
    }
}

@Composable
private fun VirtualTerminalContent(
    profile: GatewayProfile,
    isMutating: Boolean,
    onProcessCharge: (Long, String, String, String, PaymentMethod, TransactionStatus) -> Unit
) {
    var centsDigits by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.CARD) }
    var selectedOutcome by remember { mutableStateOf(TransactionStatus.SETTLED) }

    val amountCents = centsDigits.toLongOrNull() ?: 0L
    val estimatedFee = remember(amountCents, profile.feeBasisPoints, profile.fixedFeeCents, selectedOutcome) {
        if (selectedOutcome == TransactionStatus.DECLINED) 0L
        else calculateFeeCents(amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Charge Amount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = profile.environmentEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = formatCents(amountCents, profile.currencyEnum),
                    style = MonoAmountStyle.copy(fontSize = 38.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (amountCents > 0L) {
                    Text(
                        text = "Est. Fee: ${formatCents(estimatedFee, profile.currencyEnum)} • Net: ${formatCents((amountCents - estimatedFee).coerceAtLeast(0L), profile.currencyEnum)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1500L to "$15", 5000L to "$50", 12000L to "$120", 25000L to "$250").forEach { (presetCents, label) ->
                        FilterChip(
                            selected = amountCents == presetCents,
                            onClick = { centsDigits = presetCents.toString() },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Tactile Numeric Keypad
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("00", "0", "DEL")
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { key ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 1.dp,
                            onClick = {
                                when (key) {
                                    "DEL" -> if (centsDigits.isNotEmpty()) centsDigits = centsDigits.dropLast(1)
                                    "00" -> if (centsDigits.isNotEmpty() && centsDigits.length <= 7) centsDigits += "00"
                                    else -> {
                                        if (centsDigits.length < 9 && !(centsDigits.isEmpty() && key == "0")) {
                                            centsDigits += key
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("keypad_$key")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "DEL") {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Text(
                                        text = key,
                                        style = MonoAmountStyle.copy(fontSize = 20.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Payment Method Chips
        Text(
            text = "Payment Method",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethod.entries.forEach { method ->
                FilterChip(
                    selected = selectedMethod == method,
                    onClick = { selectedMethod = method },
                    label = {
                        Text(
                            text = method.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Settlement / Sandbox Outcome Mode
        Text(
            text = if (profile.environmentEnum == GatewayEnvironment.SANDBOX) "Settlement / Sandbox Outcome" else "Capture Mode",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val outcomes = if (profile.environmentEnum == GatewayEnvironment.SANDBOX) {
                listOf(TransactionStatus.SETTLED, TransactionStatus.AUTHORIZED, TransactionStatus.DECLINED)
            } else {
                listOf(TransactionStatus.SETTLED, TransactionStatus.AUTHORIZED)
            }
            outcomes.forEach { outcome ->
                FilterChip(
                    selected = selectedOutcome == outcome,
                    onClick = { selectedOutcome = outcome },
                    label = { Text(outcome.displayName) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedTextField(
            value = customerName,
            onValueChange = { if (it.length <= 80) customerName = it },
            label = { Text("Customer Name (optional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("terminal_customer_name"),
            shape = RoundedCornerShape(14.dp)
        )

        OutlinedTextField(
            value = customerEmail,
            onValueChange = { if (it.length <= 120) customerEmail = it },
            label = { Text("Receipt Email (optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 140) description = it },
            label = { Text("Payment Memo / Description") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("terminal_description"),
            shape = RoundedCornerShape(14.dp)
        )

        Button(
            onClick = {
                onProcessCharge(
                    amountCents,
                    customerName,
                    customerEmail,
                    description,
                    selectedMethod,
                    selectedOutcome
                )
                centsDigits = ""
                customerName = ""
                customerEmail = ""
                description = ""
            },
            enabled = amountCents > 0L && !isMutating,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("process_charge_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = if (amountCents > 0L) "Process ${formatCents(amountCents, profile.currencyEnum)}" else "Enter Amount to Charge",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PaymentLinksContent(
    profile: GatewayProfile,
    paymentLinks: List<PaymentLink>,
    isMutating: Boolean,
    onOpenCreateLink: () -> Unit,
    onShowQr: (PaymentLink) -> Unit,
    onToggleStatus: (PaymentLink) -> Unit,
    onDelete: (String) -> Unit,
    onRecordCheckout: (PaymentLink) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
    ) {
        Button(
            onClick = onOpenCreateLink,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("create_payment_link_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Create Payment Link", style = MaterialTheme.typography.titleSmall)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (paymentLinks.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No payment links yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Generate shareable checkout URLs and QR codes for invoices, retainers, or instant payments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(paymentLinks, key = { it.id }) { link ->
                    val checkoutUri = "https://paygate.app/c/${link.slug}"
                    val isActive = link.statusEnum == PaymentLinkStatus.ACTIVE
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = link.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = checkoutUri,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatCents(link.amountCents, link.currencyEnum),
                                    style = MonoAmountStyle.copy(fontSize = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (link.description.isNotBlank()) {
                                Text(
                                    text = link.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${link.statusEnum.displayName} • ${link.paidCount} paid (${formatCents(link.totalCollectedCents, link.currencyEnum)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (link.reusable) "Reusable" else "One-time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("PayGate Link", checkoutUri))
                                        onCopyMessage("Checkout URL copied")
                                    },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy link", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }

                                OutlinedButton(
                                    onClick = { onShowQr(link) },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Show QR", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("QR")
                                }

                                if (isActive) {
                                    Button(
                                        onClick = { onRecordCheckout(link) },
                                        enabled = !isMutating,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pay_link_checkout_${link.id}"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Record Pay", maxLines = 1)
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }

                                if (link.statusEnum != PaymentLinkStatus.COMPLETED) {
                                    IconButton(
                                        onClick = { onToggleStatus(link) },
                                        enabled = !isMutating,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isActive) "Pause link" else "Resume link"
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onDelete(link.id) },
                                    enabled = !isMutating,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete link",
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePaymentLinkSheet(
    profile: GatewayProfile,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, Long, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var reusable by remember { mutableStateOf(true) }

    val parsedCents = remember(amountText) {
        val dbl = amountText.toDoubleOrNull() ?: 0.0
        kotlin.math.round(dbl * 100.0).toLong()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "New Payment Link",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Link Title (e.g. Design Retainer)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_title_input"),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
                },
                label = { Text("Amount (${profile.currency})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_amount_input"),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 200) description = it },
                label = { Text("Instructions / Memo (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Reusable Link", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (reusable) "Accepts multiple customer payments" else "Closes automatically after 1 payment",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = reusable, onCheckedChange = { reusable = it })
            }
            Button(
                onClick = { onCreate(title, description, parsedCents, reusable) },
                enabled = title.trim().isNotEmpty() && parsedCents > 0L && !isMutating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_payment_link_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Create Checkout Link")
            }
        }
    }
}

@Composable
private fun QrPreviewDialog(
    profile: GatewayProfile,
    link: PaymentLink,
    onDismiss: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onSimulatePay: () -> Unit
) {
    val context = LocalContext.current
    val uri = "https://paygate.app/c/${link.slug}"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(link.title, style = MaterialTheme.typography.titleLarge)
                Text(profile.merchantName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeterministicQrCode(
                    payload = "$uri|${link.amountCents}|${link.currency}",
                    modifier = Modifier.size(210.dp)
                )
                Text(
                    text = formatCents(link.amountCents, link.currencyEnum),
                    style = MonoAmountStyle.copy(fontSize = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = uri,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            if (link.statusEnum == PaymentLinkStatus.ACTIVE) {
                Button(onClick = onSimulatePay) {
                    Text("Record Payment")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("PayGate Link", uri))
                onCopyMessage("Checkout URL copied")
                onDismiss()
            }) {
                Text("Copy URL")
            }
        }
    )
}

@Composable
private fun RecordLinkCheckoutDialog(
    link: PaymentLink,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var payerName by remember { mutableStateOf("") }
    var payerEmail by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Link Checkout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Collect ${formatCents(link.amountCents, link.currencyEnum)} for '${link.title}'.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = payerName,
                    onValueChange = { if (it.length <= 80) payerName = it },
                    label = { Text("Payer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payerEmail,
                    onValueChange = { if (it.length <= 120) payerEmail = it },
                    label = { Text("Payer Email (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(payerName, payerEmail) },
                enabled = !isMutating
            ) {
                Text("Confirm & Settle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun InstantReceiptDialog(
    tx: GatewayTransaction,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Gateway ${tx.statusEnum.displayName}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = formatCents(tx.amountCents, tx.currencyEnum),
                    style = MonoAmountStyle.copy(fontSize = 28.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${tx.referenceCode} • ${tx.customerName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DeterministicQrCode(
                    payload = "${tx.referenceCode}|${tx.amountCents}|${tx.status}",
                    modifier = Modifier.size(140.dp)
                )
                Text(
                    text = "Net proceeds: ${formatCents(tx.netCents, tx.currencyEnum)} (Fee ${formatCents(tx.feeCents, tx.currencyEnum)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
