package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PayGateRepository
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PayGateViewModel(
    private val repository: PayGateRepository,
    private val currentUserId: String,
    initialMerchantName: String
) : ViewModel() {

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _lastCreatedTransaction = MutableStateFlow<GatewayTransaction?>(null)
    val lastCreatedTransaction: StateFlow<GatewayTransaction?> = _lastCreatedTransaction.asStateFlow()

    val profileState: StateFlow<UiState<GatewayProfile?>> =
        repository.observeGatewayProfile(currentUserId)
            .map<GatewayProfile?, UiState<GatewayProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load gateway profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val bankAccountsState: StateFlow<UiState<List<BankAccount>>> =
        repository.observeBankAccounts(currentUserId)
            .map<List<BankAccount>, UiState<List<BankAccount>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing bank accounts", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load bank accounts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val transactionsState: StateFlow<UiState<List<GatewayTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<GatewayTransaction>, UiState<List<GatewayTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load transactions"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val paymentLinksState: StateFlow<UiState<List<PaymentLink>>> =
        repository.observePaymentLinks(currentUserId)
            .map<List<PaymentLink>, UiState<List<PaymentLink>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing payment links", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load payment links"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val payoutsState: StateFlow<UiState<List<PayoutRecord>>> =
        repository.observePayouts(currentUserId)
            .map<List<PayoutRecord>, UiState<List<PayoutRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing payouts", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load payouts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureGatewayProfile(initialMerchantName)
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to initialize gateway"
                }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearLastCreatedTransaction() {
        _lastCreatedTransaction.value = null
    }

    fun processCharge(
        profile: GatewayProfile,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        description: String,
        method: PaymentMethod,
        paymentProvider: String?,
        targetStatus: TransactionStatus
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.processTerminalCharge(
                profile = profile,
                amountCents = amountCents,
                customerName = customerName,
                customerEmail = customerEmail,
                description = description,
                method = method,
                paymentProvider = paymentProvider,
                targetStatus = targetStatus
            ).onSuccess { tx ->
                _lastCreatedTransaction.value = tx
                _feedbackMessage.value = "Transaction ${tx.referenceCode} (${tx.statusEnum.displayName})"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Charge failed"
            }
            _isMutating.value = false
        }
    }

    fun transitionTransactionStatus(
        profile: GatewayProfile,
        tx: GatewayTransaction,
        newStatus: TransactionStatus
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.transitionTransactionStatus(profile, tx, newStatus)
                .onSuccess {
                    _feedbackMessage.value = "${tx.referenceCode} updated to ${newStatus.displayName}"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Status update failed"
                }
            _isMutating.value = false
        }
    }

    fun createPaymentLink(
        profile: GatewayProfile,
        title: String,
        description: String,
        amountCents: Long,
        reusable: Boolean,
        acceptedChannels: List<PaymentMethod>
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.createPaymentLink(profile, title, description, amountCents, reusable, acceptedChannels)
                .onSuccess { link ->
                    _feedbackMessage.value = "Payment link '${link.title}' created"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not create link"
                }
            _isMutating.value = false
        }
    }

    fun togglePaymentLinkStatus(link: PaymentLink) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.togglePaymentLinkStatus(link)
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not update link"
                }
            _isMutating.value = false
        }
    }

    fun deletePaymentLink(linkId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.deletePaymentLink(linkId)
                .onSuccess { _feedbackMessage.value = "Payment link removed" }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not delete link"
                }
            _isMutating.value = false
        }
    }

    fun recordLinkCheckout(
        profile: GatewayProfile,
        link: PaymentLink,
        payerName: String,
        payerEmail: String,
        method: PaymentMethod,
        paymentProvider: String?
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.recordLinkCheckout(profile, link, payerName, payerEmail, method, paymentProvider)
                .onSuccess { tx ->
                    _lastCreatedTransaction.value = tx
                    _feedbackMessage.value = "Checkout paid (${tx.referenceCode})"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Checkout failed"
                }
            _isMutating.value = false
        }
    }

    fun addBangladeshiBankAccount(
        existingAccounts: List<BankAccount>,
        bankName: String,
        branchName: String,
        routingNumber: String,
        accountHolderName: String,
        accountNumber: String,
        accountType: BankAccountType,
        setAsPrimary: Boolean
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.addBangladeshiBankAccount(
                existingAccounts = existingAccounts,
                bankName = bankName,
                branchName = branchName,
                routingNumber = routingNumber,
                accountHolderName = accountHolderName,
                accountNumber = accountNumber,
                accountType = accountType,
                setAsPrimary = setAsPrimary
            ).onSuccess { acc ->
                _feedbackMessage.value = "Added ${acc.maskedLabel()}"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to add bank account"
            }
            _isMutating.value = false
        }
    }

    fun setPrimaryBankAccount(account: BankAccount, existingAccounts: List<BankAccount>) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.setPrimaryBankAccount(account, existingAccounts)
                .onSuccess {
                    _feedbackMessage.value = "Receiving bank set to ${account.maskedLabel()}"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not update primary account"
                }
            _isMutating.value = false
        }
    }

    fun deleteBankAccount(account: BankAccount, existingAccounts: List<BankAccount>) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteBankAccount(account, existingAccounts)
                .onSuccess { _feedbackMessage.value = "Bank account removed" }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not remove bank account"
                }
            _isMutating.value = false
        }
    }

    fun updateGatewayConfig(
        merchantName: String,
        currency: GatewayCurrency,
        environment: GatewayEnvironment,
        feeBasisPoints: Long,
        fixedFeeCents: Long,
        payoutAccountLabel: String,
        webhookUrl: String
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.updateGatewayConfig(
                merchantName = merchantName,
                currency = currency,
                environment = environment,
                feeBasisPoints = feeBasisPoints,
                fixedFeeCents = fixedFeeCents,
                payoutAccountLabel = payoutAccountLabel,
                webhookUrl = webhookUrl
            ).onSuccess {
                _feedbackMessage.value = "Gateway settings saved"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to save settings"
            }
            _isMutating.value = false
        }
    }

    fun toggleEnvironment(profile: GatewayProfile) {
        val next = if (profile.environmentEnum == GatewayEnvironment.SANDBOX) {
            GatewayEnvironment.LIVE
        } else {
            GatewayEnvironment.SANDBOX
        }
        updateGatewayConfig(
            merchantName = profile.merchantName,
            currency = profile.currencyEnum,
            environment = next,
            feeBasisPoints = profile.feeBasisPoints,
            fixedFeeCents = profile.fixedFeeCents,
            payoutAccountLabel = profile.payoutAccountLabel,
            webhookUrl = profile.webhookUrl
        )
    }

    fun rotatePublishableKey(environment: GatewayEnvironment) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.rotatePublishableKey(environment)
                .onSuccess { _feedbackMessage.value = "Publishable key rotated" }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to rotate key"
                }
            _isMutating.value = false
        }
    }

    fun requestPayout(
        profile: GatewayProfile,
        amountCents: Long,
        destinationLabelOverride: String? = null
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.requestPayout(profile, amountCents, destinationLabelOverride)
                .onSuccess { payout ->
                    _feedbackMessage.value = "Payout ${payout.referenceCode} initiated to ${payout.destinationLabel}"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Payout request failed"
                }
            _isMutating.value = false
        }
    }

    fun markPayoutCompleted(payout: PayoutRecord) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.markPayoutCompleted(payout)
                .onSuccess { _feedbackMessage.value = "${payout.referenceCode} marked completed" }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Failed to update payout"
                }
            _isMutating.value = false
        }
    }

    private companion object {
        const val TAG = "PayGateVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
