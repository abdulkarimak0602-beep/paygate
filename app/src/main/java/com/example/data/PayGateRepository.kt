package com.example.data

import android.content.Context
import com.example.R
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class PayGateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing PayGate.")
    }

    private fun profileDocRef(uid: String) =
        db.collection("users").document(uid).collection("profile").document("gateway")

    private fun transactionsCol(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    private fun paymentLinksCol(uid: String) =
        db.collection("users").document(uid).collection("paymentLinks")

    private fun payoutsCol(uid: String) =
        db.collection("users").document(uid).collection("payouts")

    fun observeGatewayProfile(userId: String): Flow<GatewayProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = profileDocRef(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            GatewayProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<GatewayTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GatewayTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePaymentLinks(userId: String): Flow<List<PaymentLink>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/paymentLinks"
        emitAll(
            paymentLinksCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentLink::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePayouts(userId: String): Flow<List<PayoutRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/payouts"
        emitAll(
            payoutsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PayoutRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureGatewayProfile(defaultMerchantName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/profile/gateway"
        return try {
            val activeUid = requireUserId()
            val docRef = profileDocRef(activeUid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultMerchantName.trim().ifBlank { "Personal PayGate" }.take(80)
                val key = generatePublishableKey(GatewayEnvironment.SANDBOX)
                val payload = mapOf(
                    "userId" to activeUid,
                    "merchantName" to safeName,
                    "currency" to GatewayCurrency.USD.name,
                    "environment" to GatewayEnvironment.SANDBOX.name,
                    "feeBasisPoints" to 290L,
                    "fixedFeeCents" to 30L,
                    "settledBalanceCents" to 0L,
                    "pendingBalanceCents" to 0L,
                    "payoutAccountLabel" to "Checking •••• 4821",
                    "webhookUrl" to "",
                    "publishableKey" to key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun processTerminalCharge(
        profile: GatewayProfile,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        description: String,
        method: PaymentMethod,
        targetStatus: TransactionStatus
    ): Result<GatewayTransaction> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/transactions"
        return try {
            val activeUid = requireUserId()
            require(amountCents in 1L..100_000_000L) { "Amount must be between \$0.01 and \$1,000,000.00" }
            val cleanCustomer = customerName.trim().ifBlank { "Walk-in Customer" }.take(80)
            val cleanEmail = customerEmail.trim().take(120)
            val cleanDesc = description.trim().ifBlank { "Terminal Payment" }.take(140)
            require(targetStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.AUTHORIZED, TransactionStatus.PENDING, TransactionStatus.DECLINED)) {
                "Invalid initial charge status"
            }

            val feeCents = if (targetStatus == TransactionStatus.DECLINED) 0L
            else calculateFeeCents(amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
            val netCents = (amountCents - feeCents).coerceAtLeast(0L)
            val refCode = generateRefCode("TXN")

            val txRef = transactionsCol(activeUid).document()
            val profileRef = profileDocRef(activeUid)

            val txPayload = mapOf(
                "userId" to activeUid,
                "referenceCode" to refCode,
                "customerName" to cleanCustomer,
                "customerEmail" to cleanEmail,
                "description" to cleanDesc,
                "amountCents" to amountCents,
                "feeCents" to feeCents,
                "netCents" to netCents,
                "currency" to profile.currency,
                "method" to method.name,
                "status" to targetStatus.name,
                "environment" to profile.environment,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(txRef, txPayload)
                when (targetStatus) {
                    TransactionStatus.SETTLED -> {
                        batch.update(
                            profileRef,
                            mapOf(
                                "settledBalanceCents" to FieldValue.increment(netCents),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    TransactionStatus.AUTHORIZED, TransactionStatus.PENDING -> {
                        batch.update(
                            profileRef,
                            mapOf(
                                "pendingBalanceCents" to FieldValue.increment(netCents),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    else -> Unit
                }
            }.await()

            Result.success(
                GatewayTransaction(
                    id = txRef.id,
                    userId = activeUid,
                    referenceCode = refCode,
                    customerName = cleanCustomer,
                    customerEmail = cleanEmail,
                    description = cleanDesc,
                    amountCents = amountCents,
                    feeCents = feeCents,
                    netCents = netCents,
                    currency = profile.currency,
                    method = method.name,
                    status = targetStatus.name,
                    environment = profile.environment
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun transitionTransactionStatus(
        profile: GatewayProfile,
        tx: GatewayTransaction,
        newStatus: TransactionStatus
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/transactions/${tx.id}"
        return try {
            val activeUid = requireUserId()
            require(tx.id.isNotBlank()) { "Transaction ID required" }
            val current = tx.statusEnum
            val valid = (current == TransactionStatus.AUTHORIZED && newStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.VOIDED)) ||
                (current == TransactionStatus.PENDING && newStatus in listOf(TransactionStatus.SETTLED, TransactionStatus.DECLINED)) ||
                (current == TransactionStatus.SETTLED && newStatus == TransactionStatus.REFUNDED)
            require(valid) { "Transition from ${current.name} to ${newStatus.name} is not permitted" }

            val txRef = transactionsCol(activeUid).document(tx.id)
            val profileRef = profileDocRef(activeUid)

            db.runBatch { batch ->
                batch.update(
                    txRef,
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if ((current == TransactionStatus.AUTHORIZED || current == TransactionStatus.PENDING) && newStatus == TransactionStatus.SETTLED) {
                    val newPending = (profile.pendingBalanceCents - tx.netCents).coerceAtLeast(0L)
                    batch.update(
                        profileRef,
                        mapOf(
                            "pendingBalanceCents" to newPending,
                            "settledBalanceCents" to (profile.settledBalanceCents + tx.netCents),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if ((current == TransactionStatus.AUTHORIZED || current == TransactionStatus.PENDING) &&
                    (newStatus == TransactionStatus.VOIDED || newStatus == TransactionStatus.DECLINED)
                ) {
                    val newPending = (profile.pendingBalanceCents - tx.netCents).coerceAtLeast(0L)
                    batch.update(
                        profileRef,
                        mapOf(
                            "pendingBalanceCents" to newPending,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (current == TransactionStatus.SETTLED && newStatus == TransactionStatus.REFUNDED) {
                    val newSettled = (profile.settledBalanceCents - tx.netCents).coerceAtLeast(0L)
                    batch.update(
                        profileRef,
                        mapOf(
                            "settledBalanceCents" to newSettled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPaymentLink(
        profile: GatewayProfile,
        title: String,
        description: String,
        amountCents: Long,
        reusable: Boolean
    ): Result<PaymentLink> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/paymentLinks"
        return try {
            val activeUid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
            val cleanDesc = description.trim().take(200)
            require(amountCents in 1L..100_000_000L) { "Amount must be positive" }
            val slug = buildSafeSlug(cleanTitle)

            val docRef = paymentLinksCol(activeUid).document()
            val payload = mapOf(
                "userId" to activeUid,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "amountCents" to amountCents,
                "currency" to profile.currency,
                "slug" to slug,
                "status" to PaymentLinkStatus.ACTIVE.name,
                "reusable" to reusable,
                "paidCount" to 0L,
                "totalCollectedCents" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                PaymentLink(
                    id = docRef.id,
                    userId = activeUid,
                    title = cleanTitle,
                    description = cleanDesc,
                    amountCents = amountCents,
                    currency = profile.currency,
                    slug = slug,
                    status = PaymentLinkStatus.ACTIVE.name,
                    reusable = reusable
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePaymentLinkStatus(link: PaymentLink): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/paymentLinks/${link.id}"
        return try {
            val activeUid = requireUserId()
            require(link.id.isNotBlank()) { "Link ID required" }
            val nextStatus = if (link.statusEnum == PaymentLinkStatus.ACTIVE) {
                PaymentLinkStatus.PAUSED.name
            } else {
                PaymentLinkStatus.ACTIVE.name
            }
            paymentLinksCol(activeUid).document(link.id).update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentLink(linkId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/paymentLinks/$linkId"
        return try {
            val activeUid = requireUserId()
            require(linkId.isNotBlank()) { "Link ID required" }
            paymentLinksCol(activeUid).document(linkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLinkCheckout(
        profile: GatewayProfile,
        link: PaymentLink,
        payerName: String,
        payerEmail: String
    ): Result<GatewayTransaction> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/paymentLinks/${link.id}"
        return try {
            val activeUid = requireUserId()
            require(link.id.isNotBlank()) { "Link ID required" }
            require(link.statusEnum == PaymentLinkStatus.ACTIVE) { "Payment link must be active" }

            val cleanPayer = payerName.trim().ifBlank { "Link Checkout Customer" }.take(80)
            val cleanEmail = payerEmail.trim().take(120)
            val feeCents = calculateFeeCents(link.amountCents, profile.feeBasisPoints, profile.fixedFeeCents)
            val netCents = (link.amountCents - feeCents).coerceAtLeast(0L)
            val refCode = generateRefCode("LNK")

            val txRef = transactionsCol(activeUid).document()
            val linkRef = paymentLinksCol(activeUid).document(link.id)
            val profileRef = profileDocRef(activeUid)

            val txPayload = mapOf(
                "userId" to activeUid,
                "referenceCode" to refCode,
                "customerName" to cleanPayer,
                "customerEmail" to cleanEmail,
                "description" to link.title.take(140),
                "amountCents" to link.amountCents,
                "feeCents" to feeCents,
                "netCents" to netCents,
                "currency" to link.currency,
                "method" to PaymentMethod.QR_LINK.name,
                "status" to TransactionStatus.SETTLED.name,
                "environment" to profile.environment,
                "paymentLinkId" to link.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val nextLinkStatus = if (link.reusable) PaymentLinkStatus.ACTIVE.name else PaymentLinkStatus.COMPLETED.name

            db.runBatch { batch ->
                batch.set(txRef, txPayload)
                batch.update(
                    linkRef,
                    mapOf(
                        "paidCount" to (link.paidCount + 1L),
                        "totalCollectedCents" to (link.totalCollectedCents + link.amountCents),
                        "status" to nextLinkStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    profileRef,
                    mapOf(
                        "settledBalanceCents" to FieldValue.increment(netCents),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                GatewayTransaction(
                    id = txRef.id,
                    userId = activeUid,
                    referenceCode = refCode,
                    customerName = cleanPayer,
                    customerEmail = cleanEmail,
                    description = link.title,
                    amountCents = link.amountCents,
                    feeCents = feeCents,
                    netCents = netCents,
                    currency = link.currency,
                    method = PaymentMethod.QR_LINK.name,
                    status = TransactionStatus.SETTLED.name,
                    environment = profile.environment,
                    paymentLinkId = link.id
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGatewayConfig(
        merchantName: String,
        currency: GatewayCurrency,
        environment: GatewayEnvironment,
        feeBasisPoints: Long,
        fixedFeeCents: Long,
        payoutAccountLabel: String,
        webhookUrl: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/profile/gateway"
        return try {
            val activeUid = requireUserId()
            val cleanName = merchantName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Merchant name is required" }
            require(feeBasisPoints in 0L..1000L) { "Fee rate must be between 0% and 10%" }
            require(fixedFeeCents in 0L..500L) { "Fixed fee must be between 0 and 500 cents" }

            profileDocRef(activeUid).update(
                mapOf(
                    "merchantName" to cleanName,
                    "currency" to currency.name,
                    "environment" to environment.name,
                    "feeBasisPoints" to feeBasisPoints,
                    "fixedFeeCents" to fixedFeeCents,
                    "payoutAccountLabel" to payoutAccountLabel.trim().take(80),
                    "webhookUrl" to webhookUrl.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rotatePublishableKey(environment: GatewayEnvironment): Result<String> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/profile/gateway"
        return try {
            val activeUid = requireUserId()
            val nextKey = generatePublishableKey(environment)
            profileDocRef(activeUid).update(
                mapOf(
                    "publishableKey" to nextKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nextKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestPayout(profile: GatewayProfile, amountCents: Long): Result<PayoutRecord> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/payouts"
        return try {
            val activeUid = requireUserId()
            require(amountCents in 1L..profile.settledBalanceCents) {
                "Payout amount exceeds available settled balance"
            }
            val dest = profile.payoutAccountLabel.trim().ifBlank { "Checking •••• 4821" }.take(80)
            val refCode = generateRefCode("PO")
            val payoutRef = payoutsCol(activeUid).document()
            val profileRef = profileDocRef(activeUid)

            val payload = mapOf(
                "userId" to activeUid,
                "amountCents" to amountCents,
                "currency" to profile.currency,
                "destinationLabel" to dest,
                "referenceCode" to refCode,
                "status" to PayoutStatus.PROCESSING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(payoutRef, payload)
                batch.update(
                    profileRef,
                    mapOf(
                        "settledBalanceCents" to (profile.settledBalanceCents - amountCents),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                PayoutRecord(
                    id = payoutRef.id,
                    userId = activeUid,
                    amountCents = amountCents,
                    currency = profile.currency,
                    destinationLabel = dest,
                    referenceCode = refCode,
                    status = PayoutStatus.PROCESSING.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markPayoutCompleted(payout: PayoutRecord): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/payouts/${payout.id}"
        return try {
            val activeUid = requireUserId()
            require(payout.id.isNotBlank()) { "Payout ID required" }
            require(payout.statusEnum == PayoutStatus.PROCESSING) { "Payout already completed" }
            payoutsCol(activeUid).document(payout.id).update(
                mapOf(
                    "status" to PayoutStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateRefCode(prefix: String): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
        return "$prefix-$suffix"
    }

    private fun generatePublishableKey(environment: GatewayEnvironment): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val envTag = if (environment == GatewayEnvironment.LIVE) "live" else "test"
        val suffix = (1..16).map { chars[random.nextInt(chars.length)] }.joinToString("")
        return "pk_${envTag}_pg_$suffix"
    }

    private fun buildSafeSlug(title: String): String {
        val cleaned = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(28)
            .ifBlank { "checkout" }
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val tag = (1..4).map { chars[random.nextInt(chars.length)] }.joinToString("")
        return "$cleaned-$tag"
    }
}
