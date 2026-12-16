package com.example.data

import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.GatewayCurrency
import com.example.model.GatewayEnvironment
import com.example.model.GatewayProfile
import com.example.model.GatewayTransaction
import com.example.model.PaymentLink
import com.example.model.PaymentMethod
import com.example.model.PayoutRecord
import com.example.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

interface PayGateDataSource {
    fun observeGatewayProfile(userId: String): Flow<GatewayProfile?>
    fun observeBankAccounts(userId: String): Flow<List<BankAccount>>
    fun observeTransactions(userId: String): Flow<List<GatewayTransaction>>
    fun observePaymentLinks(userId: String): Flow<List<PaymentLink>>
    fun observePayouts(userId: String): Flow<List<PayoutRecord>>

    suspend fun ensureGatewayProfile(defaultMerchantName: String): Result<Unit>

    suspend fun addBangladeshiBankAccount(
        existingAccounts: List<BankAccount>,
        bankName: String,
        branchName: String,
        routingNumber: String,
        accountHolderName: String,
        accountNumber: String,
        accountType: BankAccountType,
        setAsPrimary: Boolean
    ): Result<BankAccount>

    suspend fun setPrimaryBankAccount(
        account: BankAccount,
        existingAccounts: List<BankAccount>
    ): Result<Unit>

    suspend fun deleteBankAccount(
        account: BankAccount,
        existingAccounts: List<BankAccount>
    ): Result<Unit>

    suspend fun processTerminalCharge(
        profile: GatewayProfile,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        description: String,
        method: PaymentMethod,
        paymentProvider: String?,
        targetStatus: TransactionStatus
    ): Result<GatewayTransaction>

    suspend fun transitionTransactionStatus(
        profile: GatewayProfile,
        tx: GatewayTransaction,
        newStatus: TransactionStatus
    ): Result<Unit>

    suspend fun createPaymentLink(
        profile: GatewayProfile,
        title: String,
        description: String,
        amountCents: Long,
        reusable: Boolean,
        acceptedChannels: List<PaymentMethod>
    ): Result<PaymentLink>

    suspend fun togglePaymentLinkStatus(link: PaymentLink): Result<Unit>
    suspend fun deletePaymentLink(linkId: String): Result<Unit>

    suspend fun recordLinkCheckout(
        profile: GatewayProfile,
        link: PaymentLink,
        payerName: String,
        payerEmail: String,
        method: PaymentMethod,
        paymentProvider: String?
    ): Result<GatewayTransaction>

    suspend fun updateGatewayConfig(
        merchantName: String,
        currency: GatewayCurrency,
        environment: GatewayEnvironment,
        feeBasisPoints: Long,
        fixedFeeCents: Long,
        payoutAccountLabel: String,
        webhookUrl: String
    ): Result<Unit>

    suspend fun rotatePublishableKey(environment: GatewayEnvironment): Result<String>

    suspend fun requestPayout(
        profile: GatewayProfile,
        amountCents: Long,
        destinationLabelOverride: String? = null
    ): Result<PayoutRecord>

    suspend fun markPayoutCompleted(payout: PayoutRecord): Result<Unit>
}
