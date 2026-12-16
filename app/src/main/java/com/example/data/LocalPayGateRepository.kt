package com.example.data

import android.content.Context
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.GatewayCurrency
import com.example.model.GatewayEnvironment
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentLink
import com.example.model.PaymentLinkStatus
import com.example.model.PaymentMethod
import com.example.model.PayoutRecord
import com.example.model.PayoutStatus
import com.example.model.TransactionStatus
import com.example.model.calculateFeeCents
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.Date
import java.util.Locale
import java.util.UUID

class LocalPayGateRepository(
    context: Context,
    private val localUserId: String = "local_device_merchant"
) : PayGateDataSource {

    private val storageFile = File(context.applicationContext.filesDir, "paygate_local_store.json")
    private val lock = Any()
    private val random = SecureRandom()

    private val profileFlow = MutableStateFlow<GatewayProfile?>(null)
    private val bankAccountsFlow = MutableStateFlow<List<BankAccount>>(emptyList())
    private val transactionsFlow = MutableStateFlow<List<GatewayTransaction>>(emptyList())
    private val paymentLinksFlow = MutableStateFlow<List<PaymentLink>>(emptyList())
    private val payoutsFlow = MutableStateFlow<List<PayoutRecord>>(emptyList())

    init {
        loadFromDisk()
    }

    override fun observeGatewayProfile(userId: String): Flow<GatewayProfile?> = profileFlow.asStateFlow()
    override fun observeBankAccounts(userId: String): Flow<List<BankAccount>> = bankAccountsFlow.asStateFlow()
    override fun observeTransactions(userId: String): Flow<List<GatewayTransaction>> = transactionsFlow.asStateFlow()
    override fun observePaymentLinks(userId: String): Flow<List<PaymentLink>> = paymentLinksFlow.asStateFlow()
    override fun observePayouts(userId: String): Flow<List<PayoutRecord>> = payoutsFlow.asStateFlow()

    override suspend fun ensureGatewayProfile(defaultMerchantName: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (profileFlow.value == null) {
                    val now = Timestamp(Date())
                    profileFlow.value = GatewayProfile(
                        id = "gateway",
                        userId = localUserId,
                        merchantName = defaultMerchantName.trim().ifBlank { "Personal PayGate" }.take(80),
                        currency = GatewayCurrency.BDT.name,
                        environment = GatewayEnvironment.SANDBOX.name,
                        feeBasisPoints = 185L,
                        fixedFeeCents = 0L,
                        settledBalanceCents = 0L,
                        pendingBalanceCents = 0L,
                        payoutAccountLabel = "No Bangladeshi bank linked",
                        webhookUrl = "",
                        publishableKey = generatePublishableKey(GatewayEnvironment.SANDBOX),
                        createdAt = now,
                        updatedAt = now
                    )
                    saveToDiskLocked()
                }
            }
        }
    }

    override suspend fun addBangladeshiBankAccount(
        existingAccounts: List<BankAccount>,
        bankName: String,
        branchName: String,
        routingNumber: String,
        accountHolderName: String,
        accountNumber: String,
        accountType: BankAccountType,
        setAsPrimary: Boolean
    ): Result<BankAccount> = runCatching {
        val cleanBank = bankName.trim().take(80)
        val cleanBranch = branchName.trim().take(80)
        val cleanRouting = routingNumber.trim()
        val cleanHolder = accountHolderName.trim().take(80)
        val cleanAccNum = accountNumber.trim()

        require(cleanBank.length >= 2) { "Bank name is required" }
        require(cleanBranch.length >= 2) { "Branch name is required" }
        require(cleanRouting.matches(Regex("^[0-9]{9}$"))) { "Bangladesh Bank routing number must be 9 digits" }
        require(cleanHolder.length >= 2) { "Account holder name is required" }
        require(cleanAccNum.matches(Regex("^[0-9\\-]{6,24}$"))) { "Account number must be 6-24 digits" }

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val makePrimary = setAsPrimary || bankAccountsFlow.value.isEmpty()
                val newAccount = BankAccount(
                    id = UUID.randomUUID().toString(),
                    userId = localUserId,
                    bankName = cleanBank,
                    branchName = cleanBranch,
                    routingNumber = cleanRouting,
                    accountHolderName = cleanHolder,
                    accountNumber = cleanAccNum,
                    accountType = accountType.name,
                    primaryAccount = makePrimary,
                    createdAt = now,
                    updatedAt = now
                )
                bankAccountsFlow.value = if (makePrimary) {
                    listOf(newAccount) + bankAccountsFlow.value.map { it.copy(primaryAccount = false, updatedAt = now) }
                } else {
                    listOf(newAccount) + bankAccountsFlow.value
                }
                if (makePrimary) {
                    profileFlow.value = profileFlow.value?.copy(
                        payoutAccountLabel = newAccount.maskedLabel().take(80),
                        updatedAt = now
                    )
                }
                saveToDiskLocked()
                newAccount
            }
        }
    }

    override suspend fun setPrimaryBankAccount(
        account: BankAccount,
        existingAccounts: List<BankAccount>
    ): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                bankAccountsFlow.value = bankAccountsFlow.value.map {
                    it.copy(primaryAccount = it.id == account.id, updatedAt = now)
                }
                profileFlow.value = profileFlow.value?.copy(
                    payoutAccountLabel = account.maskedLabel().take(80),
                    updatedAt = now
                )
                saveToDiskLocked()
            }
        }
    }

    override suspend fun deleteBankAccount(
        account: BankAccount,
        existingAccounts: List<BankAccount>
    ): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val remaining = bankAccountsFlow.value.filterNot { it.id == account.id }
                val nextPrimary = if (account.primaryAccount) remaining.firstOrNull() else null
                bankAccountsFlow.value = if (nextPrimary != null) {
                    remaining.map { it.copy(primaryAccount = it.id == nextPrimary.id, updatedAt = now) }
                } else {
                    remaining
                }
                if (account.primaryAccount) {
                    profileFlow.value = profileFlow.value?.copy(
                        payoutAccountLabel = nextPrimary?.maskedLabel()?.take(80) ?: "No Bangladeshi bank linked",
                        updatedAt = now
                    )
                }
                saveToDiskLocked()
            }
        }
    }

    override suspend fun processTerminalCharge(
        profile: GatewayProfile,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        description: String,
        method: PaymentMethod,
        paymentProvider: String?,
        targetStatus: TransactionStatus
    ): Result<GatewayTransaction> = runCatching {
        require(amountCents in 1L..100_000_000L) { "Amount must be between 0.01 and 1,000,000.00" }
        val cleanCustomer = customerName.trim().ifBlank { "Walk-in Customer" }.take(80)
        val cleanEmail = customerEmail.trim().take(120)
        val cleanDesc = description.trim().ifBlank { "Gateway Payment" }.take(140)
        val cleanProvider = paymentProvider?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
        require(targetStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.AUTHORIZED, TransactionStatus.PENDING, TransactionStatus.DECLINED)) {
            "Invalid initial charge status"
        }

        val feeCents = if (targetStatus == TransactionStatus.DECLINED) 0L
        else calculateFeeCents(amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
        val netCents = (amountCents - feeCents).coerceAtLeast(0L)

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val tx = GatewayTransaction(
                    id = UUID.randomUUID().toString(),
                    userId = localUserId,
                    referenceCode = generateRefCode("TXN"),
                    customerName = cleanCustomer,
                    customerEmail = cleanEmail,
                    description = cleanDesc,
                    amountCents = amountCents,
                    feeCents = feeCents,
                    netCents = netCents,
                    currency = profile.currency,
                    method = method.name,
                    paymentProvider = cleanProvider,
                    status = targetStatus.name,
                    environment = profile.environment,
                    paymentLinkId = null,
                    createdAt = now,
                    updatedAt = now
                )
                transactionsFlow.value = listOf(tx) + transactionsFlow.value
                val current = profileFlow.value ?: profile
                profileFlow.value = when (targetStatus) {
                    TransactionStatus.SETTLED -> current.copy(
                        settledBalanceCents = current.settledBalanceCents + netCents,
                        updatedAt = now
                    )
                    TransactionStatus.AUTHORIZED, TransactionStatus.PENDING -> current.copy(
                        pendingBalanceCents = current.pendingBalanceCents + netCents,
                        updatedAt = now
                    )
                    else -> current.copy(updatedAt = now)
                }
                saveToDiskLocked()
                tx
            }
        }
    }

    override suspend fun transitionTransactionStatus(
        profile: GatewayProfile,
        tx: GatewayTransaction,
        newStatus: TransactionStatus
    ): Result<Unit> = runCatching {
        val current = tx.statusEnum
        val valid = (current == TransactionStatus.AUTHORIZED && newStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.VOIDED)) ||
            (current == TransactionStatus.PENDING && newStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.DECLINED)) ||
            (current == TransactionStatus.SETTLED && newStatus == TransactionStatus.REFUNDED)
        require(valid) { "Transition from ${current.name} to ${newStatus.name} is not permitted" }

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                transactionsFlow.value = transactionsFlow.value.map {
                    if (it.id == tx.id) it.copy(status = newStatus.name, updatedAt = now) else it
                }
                val activeProfile = profileFlow.value ?: profile
                profileFlow.value = when {
                    (current == TransactionStatus.AUTHORIZED || current == TransactionStatus.PENDING) && newStatus == TransactionStatus.SETTLED -> {
                        activeProfile.copy(
                            pendingBalanceCents = (activeProfile.pendingBalanceCents - tx.netCents).coerceAtLeast(0L),
                            settledBalanceCents = activeProfile.settledBalanceCents + tx.netCents,
                            updatedAt = now
                        )
                    }
                    (current == TransactionStatus.AUTHORIZED || current == TransactionStatus.PENDING) &&
                        (newStatus == TransactionStatus.VOIDED || newStatus == TransactionStatus.DECLINED) -> {
                        activeProfile.copy(
                            pendingBalanceCents = (activeProfile.pendingBalanceCents - tx.netCents).coerceAtLeast(0L),
                            updatedAt = now
                        )
                    }
                    current == TransactionStatus.SETTLED && newStatus == TransactionStatus.REFUNDED -> {
                        activeProfile.copy(
                            settledBalanceCents = (activeProfile.settledBalanceCents - tx.netCents).coerceAtLeast(0L),
                            updatedAt = now
                        )
                    }
                    else -> activeProfile
                }
                saveToDiskLocked()
            }
        }
    }

    override suspend fun createPaymentLink(
        profile: GatewayProfile,
        title: String,
        description: String,
        amountCents: Long,
        reusable: Boolean,
        acceptedChannels: List<PaymentMethod>
    ): Result<PaymentLink> = runCatching {
        val cleanTitle = title.trim().take(80)
        require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
        val cleanDesc = description.trim().take(200)
        require(amountCents in 1L..100_000_000L) { "Amount must be positive" }
        val channelNames = acceptedChannels
            .ifEmpty { PaymentMethod.bangladeshCustomerOptions }
            .take(8)
            .map { it.name }

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val link = PaymentLink(
                    id = UUID.randomUUID().toString(),
                    userId = localUserId,
                    title = cleanTitle,
                    description = cleanDesc,
                    amountCents = amountCents,
                    currency = profile.currency,
                    slug = buildSafeSlug(cleanTitle),
                    status = PaymentLinkStatus.ACTIVE.name,
                    reusable = reusable,
                    acceptedChannels = channelNames,
                    paidCount = 0L,
                    totalCollectedCents = 0L,
                    createdAt = now,
                    updatedAt = now
                )
                paymentLinksFlow.value = listOf(link) + paymentLinksFlow.value
                saveToDiskLocked()
                link
            }
        }
    }

    override suspend fun togglePaymentLinkStatus(link: PaymentLink): Result<Unit> = runCatching {
        val nextStatus = if (link.statusEnum == PaymentLinkStatus.ACTIVE) {
            PaymentLinkStatus.PAUSED.name
        } else {
            PaymentLinkStatus.ACTIVE.name
        }
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                paymentLinksFlow.value = paymentLinksFlow.value.map {
                    if (it.id == link.id) it.copy(status = nextStatus, updatedAt = now) else it
                }
                saveToDiskLocked()
            }
        }
    }

    override suspend fun deletePaymentLink(linkId: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                paymentLinksFlow.value = paymentLinksFlow.value.filterNot { it.id == linkId }
                saveToDiskLocked()
            }
        }
    }

    override suspend fun recordLinkCheckout(
        profile: GatewayProfile,
        link: PaymentLink,
        payerName: String,
        payerEmail: String,
        method: PaymentMethod,
        paymentProvider: String?
    ): Result<GatewayTransaction> = runCatching {
        require(link.statusEnum == PaymentLinkStatus.ACTIVE) { "Payment link must be active" }
        val cleanPayer = payerName.trim().ifBlank { "Link Checkout Customer" }.take(80)
        val cleanEmail = payerEmail.trim().take(120)
        val cleanProvider = paymentProvider?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
        val feeCents = calculateFeeCents(link.amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
        val netCents = (link.amountCents - feeCents).coerceAtLeast(0L)

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val tx = GatewayTransaction(
                    id = UUID.randomUUID().toString(),
                    userId = localUserId,
                    referenceCode = generateRefCode("LNK"),
                    customerName = cleanPayer,
                    customerEmail = cleanEmail,
                    description = link.title.take(140),
                    amountCents = link.amountCents,
                    feeCents = feeCents,
                    netCents = netCents,
                    currency = link.currency,
                    method = method.name,
                    paymentProvider = cleanProvider,
                    status = TransactionStatus.SETTLED.name,
                    environment = profile.environment,
                    paymentLinkId = link.id,
                    createdAt = now,
                    updatedAt = now
                )
                transactionsFlow.value = listOf(tx) + transactionsFlow.value
                val nextLinkStatus = if (link.reusable) PaymentLinkStatus.ACTIVE.name else PaymentLinkStatus.COMPLETED.name
                paymentLinksFlow.value = paymentLinksFlow.value.map {
                    if (it.id == link.id) {
                        it.copy(
                            paidCount = it.paidCount + 1L,
                            totalCollectedCents = it.totalCollectedCents + link.amountCents,
                            status = nextLinkStatus,
                            updatedAt = now
                        )
                    } else it
                }
                val current = profileFlow.value ?: profile
                profileFlow.value = current.copy(
                    settledBalanceCents = current.settledBalanceCents + netCents,
                    updatedAt = now
                )
                saveToDiskLocked()
                tx
            }
        }
    }

    override suspend fun updateGatewayConfig(
        merchantName: String,
        currency: GatewayCurrency,
        environment: GatewayEnvironment,
        feeBasisPoints: Long,
        fixedFeeCents: Long,
        payoutAccountLabel: String,
        webhookUrl: String
    ): Result<Unit> = runCatching {
        val cleanName = merchantName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Merchant name is required" }
        require(feeBasisPoints in 0L..1000L) { "Fee rate must be between 0% and 10%" }
        require(fixedFeeCents in 0L..500L) { "Fixed fee must be between 0 and 500 minor units" }

        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                val current = profileFlow.value ?: return@synchronized
                profileFlow.value = current.copy(
                    merchantName = cleanName,
                    currency = currency.name,
                    environment = environment.name,
                    feeBasisPoints = feeBasisPoints,
                    fixedFeeCents = fixedFeeCents,
                    payoutAccountLabel = payoutAccountLabel.trim().take(80),
                    webhookUrl = webhookUrl.trim().take(300),
                    updatedAt = now
                )
                saveToDiskLocked()
            }
        }
    }

    override suspend fun rotatePublishableKey(environment: GatewayEnvironment): Result<String> = runCatching {
        val nextKey = generatePublishableKey(environment)
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                profileFlow.value = profileFlow.value?.copy(
                    publishableKey = nextKey,
                    updatedAt = now
                )
                saveToDiskLocked()
            }
        }
        nextKey
    }

    override suspend fun requestPayout(
        profile: GatewayProfile,
        amountCents: Long,
        destinationLabelOverride: String?
    ): Result<PayoutRecord> = runCatching {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val current = profileFlow.value ?: profile
                require(amountCents in 1L..current.settledBalanceCents) {
                    "Payout amount exceeds available settled balance"
                }
                val dest = (destinationLabelOverride ?: current.payoutAccountLabel)
                    .trim()
                    .ifBlank { "Bangladeshi Bank Account" }
                    .take(80)
                val now = Timestamp(Date())
                val payout = PayoutRecord(
                    id = UUID.randomUUID().toString(),
                    userId = localUserId,
                    amountCents = amountCents,
                    currency = current.currency,
                    destinationLabel = dest,
                    referenceCode = generateRefCode("PO"),
                    status = PayoutStatus.PROCESSING.name,
                    createdAt = now,
                    updatedAt = now
                )
                payoutsFlow.value = listOf(payout) + payoutsFlow.value
                profileFlow.value = current.copy(
                    settledBalanceCents = current.settledBalanceCents - amountCents,
                    updatedAt = now
                )
                saveToDiskLocked()
                payout
            }
        }
    }

    override suspend fun markPayoutCompleted(payout: PayoutRecord): Result<Unit> = runCatching {
        require(payout.statusEnum == PayoutStatus.PROCESSING) { "Payout already completed" }
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val now = Timestamp(Date())
                payoutsFlow.value = payoutsFlow.value.map {
                    if (it.id == payout.id) it.copy(status = PayoutStatus.COMPLETED.name, updatedAt = now) else it
                }
                saveToDiskLocked()
            }
        }
    }

    private fun generateRefCode(prefix: String): String {
        val num = 100000 + random.nextInt(900000)
        return "$prefix-$num"
    }

    private fun buildSafeSlug(title: String): String {
        val cleaned = title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(24)
            .ifBlank { "pay" }
        val suffix = (1000 + random.nextInt(9000)).toString()
        return "$cleaned-$suffix"
    }

    private fun generatePublishableKey(env: GatewayEnvironment): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val prefix = if (env == GatewayEnvironment.LIVE) "pk_live_" else "pk_test_"
        return buildString {
            append(prefix)
            repeat(24) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            if (!storageFile.exists()) return
            try {
                val root = JSONObject(storageFile.readText())
                root.optJSONObject("profile")?.let { p ->
                    profileFlow.value = GatewayProfile(
                        id = "gateway",
                        userId = p.optString("userId", localUserId),
                        merchantName = p.optString("merchantName", "Personal PayGate"),
                        currency = p.optString("currency", GatewayCurrency.BDT.name),
                        environment = p.optString("environment", GatewayEnvironment.SANDBOX.name),
                        feeBasisPoints = p.optLong("feeBasisPoints", 185L),
                        fixedFeeCents = p.optLong("fixedFeeCents", 0L),
                        settledBalanceCents = p.optLong("settledBalanceCents", 0L),
                        pendingBalanceCents = p.optLong("pendingBalanceCents", 0L),
                        payoutAccountLabel = p.optString("payoutAccountLabel", "No Bangladeshi bank linked"),
                        webhookUrl = p.optString("webhookUrl", ""),
                        publishableKey = p.optString("publishableKey", ""),
                        createdAt = Timestamp(Date(p.optLong("createdAtMs", System.currentTimeMillis()))),
                        updatedAt = Timestamp(Date(p.optLong("updatedAtMs", System.currentTimeMillis())))
                    )
                }
                root.optJSONArray("bankAccounts")?.let { arr ->
                    bankAccountsFlow.value = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        BankAccount(
                            id = o.optString("id"),
                            userId = o.optString("userId", localUserId),
                            bankName = o.optString("bankName"),
                            branchName = o.optString("branchName"),
                            routingNumber = o.optString("routingNumber"),
                            accountHolderName = o.optString("accountHolderName"),
                            accountNumber = o.optString("accountNumber"),
                            accountType = o.optString("accountType", BankAccountType.SAVINGS.name),
                            primaryAccount = o.optBoolean("primaryAccount", false),
                            createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    }
                }
                root.optJSONArray("transactions")?.let { arr ->
                    transactionsFlow.value = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        GatewayTransaction(
                            id = o.optString("id"),
                            userId = o.optString("userId", localUserId),
                            referenceCode = o.optString("referenceCode"),
                            customerName = o.optString("customerName"),
                            customerEmail = o.optString("customerEmail"),
                            description = o.optString("description"),
                            amountCents = o.optLong("amountCents"),
                            feeCents = o.optLong("feeCents"),
                            netCents = o.optLong("netCents"),
                            currency = o.optString("currency", GatewayCurrency.BDT.name),
                            method = o.optString("method", PaymentMethod.BD_MFS.name),
                            paymentProvider = o.optString("paymentProvider").takeIf { it.isNotEmpty() },
                            status = o.optString("status", TransactionStatus.SETTLED.name),
                            environment = o.optString("environment", GatewayEnvironment.SANDBOX.name),
                            paymentLinkId = o.optString("paymentLinkId").takeIf { it.isNotEmpty() },
                            createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    }
                }
                root.optJSONArray("paymentLinks")?.let { arr ->
                    paymentLinksFlow.value = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val channelsArr = o.optJSONArray("acceptedChannels")
                        val channels = if (channelsArr != null) {
                            (0 until channelsArr.length()).map { idx -> channelsArr.getString(idx) }
                        } else emptyList()
                        PaymentLink(
                            id = o.optString("id"),
                            userId = o.optString("userId", localUserId),
                            title = o.optString("title"),
                            description = o.optString("description"),
                            amountCents = o.optLong("amountCents"),
                            currency = o.optString("currency", GatewayCurrency.BDT.name),
                            slug = o.optString("slug"),
                            status = o.optString("status", PaymentLinkStatus.ACTIVE.name),
                            reusable = o.optBoolean("reusable", true),
                            acceptedChannels = channels,
                            paidCount = o.optLong("paidCount"),
                            totalCollectedCents = o.optLong("totalCollectedCents"),
                            createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    }
                }
                root.optJSONArray("payouts")?.let { arr ->
                    payoutsFlow.value = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        PayoutRecord(
                            id = o.optString("id"),
                            userId = o.optString("userId", localUserId),
                            amountCents = o.optLong("amountCents"),
                            currency = o.optString("currency", GatewayCurrency.BDT.name),
                            destinationLabel = o.optString("destinationLabel"),
                            referenceCode = o.optString("referenceCode"),
                            status = o.optString("status", PayoutStatus.PROCESSING.name),
                            createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    }
                }
            } catch (_: Exception) {
                // Ignore unreadable local store
            }
        }
    }

    private fun saveToDiskLocked() {
        val root = JSONObject()
        profileFlow.value?.let { p ->
            root.put(
                "profile",
                JSONObject().apply {
                    put("userId", p.userId)
                    put("merchantName", p.merchantName)
                    put("currency", p.currency)
                    put("environment", p.environment)
                    put("feeBasisPoints", p.feeBasisPoints)
                    put("fixedFeeCents", p.fixedFeeCents)
                    put("settledBalanceCents", p.settledBalanceCents)
                    put("pendingBalanceCents", p.pendingBalanceCents)
                    put("payoutAccountLabel", p.payoutAccountLabel)
                    put("webhookUrl", p.webhookUrl)
                    put("publishableKey", p.publishableKey)
                    put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        root.put(
            "bankAccounts",
            JSONArray().apply {
                bankAccountsFlow.value.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("userId", b.userId)
                            put("bankName", b.bankName)
                            put("branchName", b.branchName)
                            put("routingNumber", b.routingNumber)
                            put("accountHolderName", b.accountHolderName)
                            put("accountNumber", b.accountNumber)
                            put("accountType", b.accountType)
                            put("primaryAccount", b.primaryAccount)
                            put("createdAtMs", b.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            put("updatedAtMs", b.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                        }
                    )
                }
            }
        )
        root.put(
            "transactions",
            JSONArray().apply {
                transactionsFlow.value.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("userId", t.userId)
                            put("referenceCode", t.referenceCode)
                            put("customerName", t.customerName)
                            put("customerEmail", t.customerEmail)
                            put("description", t.description)
                            put("amountCents", t.amountCents)
                            put("feeCents", t.feeCents)
                            put("netCents", t.netCents)
                            put("currency", t.currency)
                            put("method", t.method)
                            put("paymentProvider", t.paymentProvider ?: "")
                            put("status", t.status)
                            put("environment", t.environment)
                            put("paymentLinkId", t.paymentLinkId ?: "")
                            put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            put("updatedAtMs", t.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                        }
                    )
                }
            }
        )
        root.put(
            "paymentLinks",
            JSONArray().apply {
                paymentLinksFlow.value.forEach { l ->
                    put(
                        JSONObject().apply {
                            put("id", l.id)
                            put("userId", l.userId)
                            put("title", l.title)
                            put("description", l.description)
                            put("amountCents", l.amountCents)
                            put("currency", l.currency)
                            put("slug", l.slug)
                            put("status", l.status)
                            put("reusable", l.reusable)
                            put("acceptedChannels", JSONArray(l.acceptedChannels))
                            put("paidCount", l.paidCount)
                            put("totalCollectedCents", l.totalCollectedCents)
                            put("createdAtMs", l.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            put("updatedAtMs", l.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                        }
                    )
                }
            }
        )
        root.put(
            "payouts",
            JSONArray().apply {
                payoutsFlow.value.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("userId", p.userId)
                            put("amountCents", p.amountCents)
                            put("currency", p.currency)
                            put("destinationLabel", p.destinationLabel)
                            put("referenceCode", p.referenceCode)
                            put("status", p.status)
                            put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                        }
                    )
                }
            }
        )
        storageFile.writeText(root.toString())
    }
}
