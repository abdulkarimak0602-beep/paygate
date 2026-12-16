package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

enum class GatewayCurrency(val code: String, val symbol: String) {
    USD("USD", "$"),
    EUR("EUR", "€"),
    GBP("GBP", "£"),
    AED("AED", "AED ");

    companion object {
        fun fromRaw(raw: String?): GatewayCurrency =
            entries.firstOrNull { it.name == raw } ?: USD
    }
}

enum class GatewayEnvironment(val label: String) {
    SANDBOX("SANDBOX"),
    LIVE("LIVE");

    companion object {
        fun fromRaw(raw: String?): GatewayEnvironment =
            entries.firstOrNull { it.name == raw } ?: SANDBOX
    }
}

enum class PaymentMethod(val displayName: String) {
    CARD("Card"),
    QR_LINK("QR / Link"),
    BANK_ACH("Bank ACH"),
    TERMINAL("Terminal");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CARD
    }
}

enum class TransactionStatus(val displayName: String) {
    SETTLED("Settled"),
    AUTHORIZED("Authorized"),
    PENDING("Pending"),
    REFUNDED("Refunded"),
    DECLINED("Declined"),
    VOIDED("Voided");

    val isTerminal: Boolean
        get() = this == REFUNDED || this == DECLINED || this == VOIDED

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentLinkStatus(val displayName: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): PaymentLinkStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class PayoutStatus(val displayName: String) {
    PROCESSING("Processing"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): PayoutStatus =
            entries.firstOrNull { it.name == raw } ?: PROCESSING
    }
}

@Keep
@IgnoreExtraProperties
data class GatewayProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val merchantName: String = "Personal Gateway",
    val currency: String = GatewayCurrency.USD.name,
    val environment: String = GatewayEnvironment.SANDBOX.name,
    val feeBasisPoints: Long = 290L,
    val fixedFeeCents: Long = 30L,
    val settledBalanceCents: Long = 0L,
    val pendingBalanceCents: Long = 0L,
    val payoutAccountLabel: String = "Checking •••• 4821",
    val webhookUrl: String = "",
    val publishableKey: String = "pk_test_paygate_000000",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyEnum: GatewayCurrency get() = GatewayCurrency.fromRaw(currency)
    val environmentEnum: GatewayEnvironment get() = GatewayEnvironment.fromRaw(environment)
}

@Keep
@IgnoreExtraProperties
data class GatewayTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referenceCode: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val description: String = "",
    val amountCents: Long = 0L,
    val feeCents: Long = 0L,
    val netCents: Long = 0L,
    val currency: String = GatewayCurrency.USD.name,
    val method: String = PaymentMethod.CARD.name,
    val status: String = TransactionStatus.SETTLED.name,
    val environment: String = GatewayEnvironment.SANDBOX.name,
    val paymentLinkId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyEnum: GatewayCurrency get() = GatewayCurrency.fromRaw(currency)
    val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(method)
    val statusEnum: TransactionStatus get() = TransactionStatus.fromRaw(status)
    val environmentEnum: GatewayEnvironment get() = GatewayEnvironment.fromRaw(environment)
}

@Keep
@IgnoreExtraProperties
data class PaymentLink(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val amountCents: Long = 0L,
    val currency: String = GatewayCurrency.USD.name,
    val slug: String = "",
    val status: String = PaymentLinkStatus.ACTIVE.name,
    val reusable: Boolean = true,
    val paidCount: Long = 0L,
    val totalCollectedCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyEnum: GatewayCurrency get() = GatewayCurrency.fromRaw(currency)
    val statusEnum: PaymentLinkStatus get() = PaymentLinkStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PayoutRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountCents: Long = 0L,
    val currency: String = GatewayCurrency.USD.name,
    val destinationLabel: String = "",
    val referenceCode: String = "",
    val status: String = PayoutStatus.PROCESSING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyEnum: GatewayCurrency get() = GatewayCurrency.fromRaw(currency)
    val statusEnum: PayoutStatus get() = PayoutStatus.fromRaw(status)
}

fun formatCents(cents: Long, currency: GatewayCurrency): String {
    val major = cents / 100.0
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val sign = if (cents < 0) "-" else ""
    val absFormatted = formatter.format(kotlin.math.abs(major))
    return "$sign${currency.symbol}$absFormatted"
}

fun calculateFeeCents(amountCents: Long, basisPoints: Long, fixedFeeCents: Long): Long {
    if (amountCents <= 0L) return 0L
    if (basisPoints == 0L && fixedFeeCents == 0L) return 0L
    val percentageFee = ((amountCents * basisPoints) / 10000.0).roundToLong()
    return (percentageFee + fixedFeeCents).coerceAtMost(amountCents)
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: Date()
    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return sdf.format(date)
}
