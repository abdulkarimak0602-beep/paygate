package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BangladeshPaymentCatalog
import com.example.model.GatewayCurrency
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
import com.example.ui.theme.HeroAccentEmerald
import com.example.ui.theme.HeroCardEnd
import com.example.ui.theme.HeroCardStart
import com.example.ui.theme.MonoAmountStyle
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectScreen(
    profile: GatewayProfile,
    paymentLinks: List<PaymentLink>,
    isMutating: Boolean,
    initialTab: Int,
    lastCreatedTransaction: GatewayTransaction?,
    onDismissReceipt: () -> Unit,
    onProcessCharge: (Long, String, String, String, PaymentMethod, String?, TransactionStatus) -> Unit,
    onCreateLink: (String, String, Long, Boolean, List<PaymentMethod>) -> Unit,
    onToggleLinkStatus: (PaymentLink) -> Unit,
    onDeleteLink: (String) -> Unit,
    onRecordLinkCheckout: (PaymentLink, String, String, PaymentMethod, String?) -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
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
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                icon = {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("collect_tab_terminal")
            ) {
                Text("Terminal", maxLines = 1)
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                icon = {
                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("collect_tab_banglaqr")
            ) {
                Text("BanglaQR", maxLines = 1)
            }
            SegmentedButton(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                icon = {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("collect_tab_links")
            ) {
                Text("Pay Links", maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> VirtualTerminalContent(
                profile = profile,
                isMutating = isMutating,
                onProcessCharge = onProcessCharge
            )
            1 -> BanglaQrStandeeContent(
                profile = profile,
                isMutating = isMutating,
                onRecordBanglaQrPayment = { cents, payerName, payerPhone, provider ->
                    onProcessCharge(
                        cents,
                        payerName,
                        payerPhone,
                        "BanglaQR Merchant Payment",
                        PaymentMethod.BD_BANGLA_QR,
                        provider,
                        TransactionStatus.SETTLED
                    )
                },
                onCopyMessage = onCopyMessage
            )
            else -> PaymentLinksContent(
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
            onCreate = { title, desc, cents, reusable, channels ->
                onCreateLink(title, desc, cents, reusable, channels)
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
            onConfirm = { name, email, method, provider ->
                onRecordLinkCheckout(link, name, email, method, provider)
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
    onProcessCharge: (Long, String, String, String, PaymentMethod, String?, TransactionStatus) -> Unit
) {
    var centsDigits by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.BD_MFS) }
    var selectedProvider by remember {
        mutableStateOf(BangladeshPaymentCatalog.providersForMethod(PaymentMethod.BD_MFS).first())
    }
    var showProviderPicker by remember { mutableStateOf(false) }
    var selectedOutcome by remember { mutableStateOf(TransactionStatus.SETTLED) }

    val amountCents = centsDigits.toLongOrNull() ?: 0L
    val estimatedFee = remember(amountCents, profile.feeBasisPoints, profile.fixedFeeCents, selectedOutcome) {
        if (selectedOutcome == TransactionStatus.DECLINED) 0L
        else calculateFeeCents(amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
    }
    val providerList = remember(selectedMethod) {
        BangladeshPaymentCatalog.providersForMethod(selectedMethod)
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
                        text = "${profile.currency} • ${profile.environmentEnum.label}",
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

                val presets = if (profile.currencyEnum == GatewayCurrency.BDT) {
                    listOf(50000L to "৳500", 100000L to "৳1K", 250000L to "৳2.5K", 500000L to "৳5K")
                } else {
                    listOf(1500L to "$15", 5000L to "$50", 12000L to "$120", 25000L to "$250")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (presetCents, label) ->
                        FilterChip(
                            selected = amountCents == presetCents,
                            onClick = { centsDigits = presetCents.toString() },
                            label = { Text(label, maxLines = 1) },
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
                                .height(48.dp)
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

        // Customer Payment Category (Bangladesh Payment Systems)
        Text(
            text = "Customer Payment System (Bangladesh)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethod.bangladeshCustomerOptions.forEach { method ->
                FilterChip(
                    selected = selectedMethod == method,
                    onClick = {
                        selectedMethod = method
                        selectedProvider = BangladeshPaymentCatalog.providersForMethod(method).first()
                    },
                    label = { Text(method.displayName) },
                    modifier = Modifier.testTag("terminal_method_${method.name.lowercase()}")
                )
            }
        }

        // Quick Provider Chips + Full Searchable Picker
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Selected ${selectedMethod.displayName}: $selectedProvider",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = { showProviderPicker = true },
                        modifier = Modifier.testTag("terminal_browse_all_providers")
                    ) {
                        Text("All (${providerList.size})")
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providerList.take(6).forEach { provider ->
                        FilterChip(
                            selected = selectedProvider == provider,
                            onClick = { selectedProvider = provider },
                            label = { Text(provider) }
                        )
                    }
                }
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
            label = { Text("Customer Mobile / Email (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 140) description = it },
            label = { Text("Payment Memo / Invoice Ref") },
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
                    selectedProvider,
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
                text = if (amountCents > 0L) "Process ${formatCents(amountCents, profile.currencyEnum)} via $selectedProvider" else "Enter Amount to Charge",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showProviderPicker) {
        ProviderSearchDialog(
            title = "Select ${selectedMethod.displayName} Provider",
            providers = providerList,
            selected = selectedProvider,
            onSelect = {
                selectedProvider = it
                showProviderPicker = false
            },
            onDismiss = { showProviderPicker = false }
        )
    }
}

@Composable
private fun BanglaQrStandeeContent(
    profile: GatewayProfile,
    isMutating: Boolean,
    onRecordBanglaQrPayment: (Long, String, String, String) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf("") }
    var showPayDialog by remember { mutableStateOf(false) }

    val amountCents = remember(amountText) {
        val d = amountText.toDoubleOrNull() ?: 0.0
        round(d * 100.0).toLong()
    }

    val banglaQrPayload = remember(profile.merchantName, profile.userId, amountCents, profile.currency) {
        BangladeshPaymentCatalog.buildBanglaQrPayload(
            merchantName = profile.merchantName,
            merchantId = profile.userId.take(16),
            amountCents = if (amountCents > 0L) amountCents else null,
            currencyCode = profile.currency
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(HeroCardStart, HeroCardEnd)))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = HeroAccentEmerald.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "BANGLA QR • UNIVERSAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroAccentEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Text(
                            text = if (amountCents > 0L) "DYNAMIC QR" else "STATIC QR",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    Text(
                        text = profile.merchantName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Settles to: ${profile.payoutAccountLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )

                    DeterministicQrCode(
                        payload = banglaQrPayload,
                        modifier = Modifier
                            .size(216.dp)
                            .testTag("bangla_qr_matrix")
                    )

                    if (amountCents > 0L) {
                        Text(
                            text = formatCents(amountCents, profile.currencyEnum),
                            style = MonoAmountStyle.copy(fontSize = 26.sp),
                            color = HeroAccentEmerald
                        )
                    } else {
                        Text(
                            text = "Open Amount (Customer enters amount)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }

                    Text(
                        text = "Scan with bKash • Nagad • Rocket • Upay • NexusPay • Citytouch • Astha • CellFin • Visa • Mastercard",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { input ->
                if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amountText = input
            },
            label = { Text("Optional Fixed BanglaQR Amount (${profile.currency})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("banglaqr_amount_input"),
            shape = RoundedCornerShape(14.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("BanglaQR EMV Payload", banglaQrPayload))
                    onCopyMessage("BanglaQR payload copied")
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("copy_banglaqr_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy QR Data")
            }

            Button(
                onClick = { showPayDialog = true },
                enabled = !isMutating,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("record_banglaqr_payment_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record Scan Pay")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPayDialog) {
        RecordBanglaQrPaymentDialog(
            currency = profile.currencyEnum,
            initialAmountText = amountText,
            isMutating = isMutating,
            onDismiss = { showPayDialog = false },
            onConfirm = { cents, payerName, payerPhone, provider ->
                onRecordBanglaQrPayment(cents, payerName, payerPhone, provider)
                showPayDialog = false
            }
        )
    }
}

@Composable
private fun RecordBanglaQrPaymentDialog(
    currency: GatewayCurrency,
    initialAmountText: String,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String, String) -> Unit
) {
    var amtText by remember { mutableStateOf(initialAmountText.ifBlank { "500" }) }
    var payerName by remember { mutableStateOf("") }
    var payerPhone by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf(BangladeshPaymentCatalog.banglaQrProviders.first()) }

    val parsedCents = remember(amtText) {
        val d = amtText.toDoubleOrNull() ?: 0.0
        round(d * 100.0).toLong()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record BanglaQR Scan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amtText,
                    onValueChange = { input ->
                        if (input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amtText = input
                    },
                    label = { Text("Paid Amount (${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payerName,
                    onValueChange = { if (it.length <= 80) payerName = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payerPhone,
                    onValueChange = { if (it.length <= 120) payerPhone = it },
                    label = { Text("Customer Mobile / Ref (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Scanned Using App", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BangladeshPaymentCatalog.banglaQrProviders.forEach { p ->
                        FilterChip(
                            selected = selectedProvider == p,
                            onClick = { selectedProvider = p },
                            label = { Text(p) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedCents, payerName, payerPhone, selectedProvider) },
                enabled = parsedCents > 0L && !isMutating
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
private fun PaymentLinksContent(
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
                        text = "Accept MFS, Bank Wallets, Bangladeshi Bank Transfers, BanglaQR, and Cards on a single checkout link.",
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
                    val channelsLabel = link.resolvedChannels().joinToString(" • ") { it.displayName }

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

                            Text(
                                text = "Accepts: $channelsLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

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
    onCreate: (String, String, Long, Boolean, List<PaymentMethod>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var reusable by remember { mutableStateOf(true) }
    var selectedChannels by remember { mutableStateOf(PaymentMethod.bangladeshCustomerOptions) }

    val parsedCents = remember(amountText) {
        val dbl = amountText.toDoubleOrNull() ?: 0.0
        round(dbl * 100.0).toLong()
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "New Payment Link",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Link Title (e.g. Invoice #104)") },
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

            Text("Customer Payment Options", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.bangladeshCustomerOptions.forEach { method ->
                    val checked = method in selectedChannels
                    FilterChip(
                        selected = checked,
                        onClick = {
                            selectedChannels = if (checked && selectedChannels.size > 1) {
                                selectedChannels - method
                            } else if (!checked) {
                                selectedChannels + method
                            } else {
                                selectedChannels
                            }
                        },
                        label = { Text(method.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                onClick = { onCreate(title, description, parsedCents, reusable, selectedChannels) },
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
    val banglaQrStr = remember(profile.merchantName, link.id, link.amountCents, link.currency) {
        BangladeshPaymentCatalog.buildBanglaQrPayload(
            merchantName = profile.merchantName,
            merchantId = link.slug,
            amountCents = link.amountCents,
            currencyCode = link.currency
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(link.title, style = MaterialTheme.typography.titleLarge)
                Text("${profile.merchantName} • BanglaQR & Checkout", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DeterministicQrCode(
                    payload = banglaQrStr,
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
    onConfirm: (String, String, PaymentMethod, String?) -> Unit
) {
    val allowedMethods = remember(link) { link.resolvedChannels() }
    var selectedMethod by remember(link) { mutableStateOf(allowedMethods.first()) }
    val providers = remember(selectedMethod) { BangladeshPaymentCatalog.providersForMethod(selectedMethod) }
    var selectedProvider by remember(selectedMethod) { mutableStateOf(providers.first()) }
    var payerName by remember { mutableStateOf("") }
    var payerEmail by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer Checkout") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pay ${formatCents(link.amountCents, link.currencyEnum)} for '${link.title}'.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("Customer Payment Category", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedMethods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = {
                                selectedMethod = method
                                selectedProvider = BangladeshPaymentCatalog.providersForMethod(method).first()
                            },
                            label = { Text(method.displayName) }
                        )
                    }
                }
                Text("Select ${selectedMethod.displayName} Option", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    providers.forEach { provider ->
                        FilterChip(
                            selected = selectedProvider == provider,
                            onClick = { selectedProvider = provider },
                            label = { Text(provider) }
                        )
                    }
                }
                OutlinedTextField(
                    value = payerName,
                    onValueChange = { if (it.length <= 80) payerName = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payerEmail,
                    onValueChange = { if (it.length <= 120) payerEmail = it },
                    label = { Text("Customer Mobile / Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(payerName, payerEmail, selectedMethod, selectedProvider) },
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
private fun ProviderSearchDialog(
    title: String,
    providers: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, providers) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) providers else providers.filter { it.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search provider or bank...") },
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
                    filtered.forEach { item ->
                        val isChosen = item == selected
                        Surface(
                            color = if (isChosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(item) }
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isChosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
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
                val rail = listOfNotNull(tx.methodEnum.displayName, tx.paymentProvider).joinToString(" • ")
                Text(
                    text = "${tx.referenceCode} • $rail",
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
