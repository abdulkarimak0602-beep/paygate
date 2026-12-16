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
    BDT("BDT", "৳"),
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
    BD_MFS("MFS"),
    BD_BANK_WALLET("Bank Wallet"),
    BD_BANK_ACCOUNT("Bank Account"),
    BD_BANGLA_QR("BanglaQR"),
    BD_PAYMENT_SYSTEM("All BD Pay"),
    CARD("Card"),
    QR_LINK("QR / Link"),
    BANK_ACH("Bank ACH"),
    TERMINAL("Terminal");

    companion object {
        val bangladeshCustomerOptions: List<PaymentMethod> = listOf(
            BD_MFS,
            BD_BANK_WALLET,
            BD_BANK_ACCOUNT,
            BD_BANGLA_QR,
            BD_PAYMENT_SYSTEM
        )

        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: BD_MFS
    }
}

enum class BankAccountType(val displayName: String) {
    SAVINGS("Savings"),
    CURRENT("Current"),
    MERCHANT("Merchant");

    companion object {
        fun fromRaw(raw: String?): BankAccountType =
            entries.firstOrNull { it.name == raw } ?: SAVINGS
    }
}

object BangladeshPaymentCatalog {
    val mfsProviders = listOf(
        "bKash",
        "Nagad",
        "Rocket (DBBL)",
        "Upay",
        "Tap (Trust Axiata)",
        "OK Wallet",
        "MCash (IBBL)",
        "MyCash (Mercantile)",
        "SureCash",
        "Islamic Wallet (Al-Arafah)",
        "CellFin MFS"
    )

    val bankWallets = listOf(
        "NexusPay (DBBL)",
        "Citytouch (City Bank)",
        "Astha (BRAC Bank)",
        "Skybanking (EBL)",
        "CellFin (Islami Bank)",
        "MTB Neo",
        "PrimeNow (Prime Bank)",
        "Smart App (Bank Asia)",
        "AB Direct",
        "Sonali eSheba",
        "Pubali PI",
        "UCB Unet",
        "Trust Money"
    )

    val bangladeshBanks = listOf(
        "Dutch-Bangla Bank (DBBL)",
        "Islami Bank Bangladesh (IBBL)",
        "BRAC Bank PLC",
        "The City Bank PLC",
        "Eastern Bank PLC (EBL)",
        "Sonali Bank PLC",
        "Janata Bank PLC",
        "Agrani Bank PLC",
        "Rupali Bank PLC",
        "Pubali Bank PLC",
        "Prime Bank PLC",
        "Bank Asia PLC",
        "Mutual Trust Bank (MTB)",
        "Trust Bank PLC",
        "Standard Chartered Bangladesh",
        "HSBC Bangladesh",
        "United Commercial Bank (UCB)",
        "Jamuna Bank PLC",
        "Mercantile Bank PLC",
        "NCC Bank PLC",
        "ONE Bank PLC",
        "Southeast Bank PLC",
        "IFIC Bank PLC",
        "Dhaka Bank PLC",
        "Al-Arafah Islami Bank",
        "EXIM Bank Bangladesh",
        "Shahjalal Islami Bank",
        "Social Islami Bank (SIBL)",
        "First Security Islami Bank",
        "Standard Bank PLC",
        "Uttara Bank PLC",
        "NRB Bank PLC",
        "Midland Bank PLC",
        "Modhumoti Bank PLC",
        "Meghna Bank PLC",
        "SBAC Bank PLC",
        "BASIC Bank Limited",
        "Bangladesh Commerce Bank"
    )

    val banglaQrProviders = listOf(
        "BanglaQR Universal",
        "bKash BanglaQR",
        "Nagad BanglaQR",
        "Rocket BanglaQR",
        "NexusPay BanglaQR",
        "Citytouch BanglaQR",
        "Astha BanglaQR",
        "Skybanking BanglaQR",
        "CellFin BanglaQR",
        "Visa / Mastercard BanglaQR"
    )

    val allPaymentSystems = listOf(
        "BanglaQR (Universal QR)",
        "Visa (BD Domestic/Intl)",
        "Mastercard (BD)",
        "American Express (City Bank)",
        "UnionPay International",
        "Nexus Debit (DBBL)",
        "Q-Cash Network",
        "NPSB Instant Transfer",
        "BEFTN Bank Clearing",
        "RTGS High-Value Settlement",
        "bKash Merchant QR",
        "Nagad Merchant QR",
        "SSLCommerz / Online Gateway"
    )

    fun providersForMethod(method: PaymentMethod): List<String> = when (method) {
        PaymentMethod.BD_MFS -> mfsProviders
        PaymentMethod.BD_BANK_WALLET -> bankWallets
        PaymentMethod.BD_BANK_ACCOUNT -> bangladeshBanks
        PaymentMethod.BD_BANGLA_QR -> banglaQrProviders
        PaymentMethod.BD_PAYMENT_SYSTEM -> allPaymentSystems
        else -> allPaymentSystems
    }

    fun buildBanglaQrPayload(
        merchantName: String,
        merchantId: String,
        amountCents: Long?,
        currencyCode: String
    ): String {
        fun tlv(tag: String, value: String): String {
            val len = value.length.coerceAtMost(99).toString().padStart(2, '0')
            return "$tag$len$value"
        }
        val cleanName = merchantName.trim().ifBlank { "PAYGATE BD" }.take(25)
        val cleanId = merchantId.take(20).ifBlank { "PG-BD-001" }
        val currNum = if (currencyCode == "BDT") "050" else "840"
        val merchantAccountInfo = tlv("00", "bd.banglaqr.paygate") + tlv("01", cleanId)
        val base = buildString {
            append(tlv("00", "01")) // Payload Format Indicator
            append(tlv("01", if (amountCents != null && amountCents > 0L) "12" else "11")) // Dynamic vs Static QR
            append(tlv("26", merchantAccountInfo)) // BanglaQR Merchant Account
            append(tlv("52", "5999")) // MCC
            append(tlv("53", currNum)) // Currency ISO 4217 (050 = BDT)
            if (amountCents != null && amountCents > 0L) {
                val amtStr = String.format(Locale.US, "%.2f", amountCents / 100.0)
                append(tlv("54", amtStr))
            }
            append(tlv("58", "BD")) // Country Code: Bangladesh
            append(tlv("59", cleanName))
            append(tlv("60", "Dhaka"))
            append("6304")
        }
        val crc = (base.hashCode() and 0xFFFF).toString(16).uppercase(Locale.US).padStart(4, '0')
        return "$base$crc"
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
    val currency: String = GatewayCurrency.BDT.name,
    val environment: String = GatewayEnvironment.SANDBOX.name,
    val feeBasisPoints: Long = 185L,
    val fixedFeeCents: Long = 0L,
    val settledBalanceCents: Long = 0L,
    val pendingBalanceCents: Long = 0L,
    val payoutAccountLabel: String = "No Bangladeshi bank linked",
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
data class BankAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bankName: String = "",
    val branchName: String = "",
    val routingNumber: String = "",
    val accountHolderName: String = "",
    val accountNumber: String = "",
    val accountType: String = BankAccountType.SAVINGS.name,
    val primaryAccount: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accountTypeEnum: BankAccountType get() = BankAccountType.fromRaw(accountType)

    fun maskedLabel(): String {
        val tail = if (accountNumber.length >= 4) accountNumber.takeLast(4) else accountNumber
        val shortBank = bankName.substringBefore(" (").take(24)
        return "$shortBank •••• $tail"
    }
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
    val currency: String = GatewayCurrency.BDT.name,
    val method: String = PaymentMethod.BD_MFS.name,
    val paymentProvider: String? = null,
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
    val currency: String = GatewayCurrency.BDT.name,
    val slug: String = "",
    val status: String = PaymentLinkStatus.ACTIVE.name,
    val reusable: Boolean = true,
    val acceptedChannels: List<String> = emptyList(),
    val paidCount: Long = 0L,
    val totalCollectedCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyEnum: GatewayCurrency get() = GatewayCurrency.fromRaw(currency)
    val statusEnum: PaymentLinkStatus get() = PaymentLinkStatus.fromRaw(status)

    fun resolvedChannels(): List<PaymentMethod> {
        if (acceptedChannels.isEmpty()) return PaymentMethod.bangladeshCustomerOptions
        return acceptedChannels.map { PaymentMethod.fromRaw(it) }.distinct()
    }
}

@Keep
@IgnoreExtraProperties
data class PayoutRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountCents: Long = 0L,
    val currency: String = GatewayCurrency.BDT.name,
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
