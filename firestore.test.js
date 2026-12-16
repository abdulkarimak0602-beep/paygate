const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_123";
const BOB_UID = "bob_merchant_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    merchantName: "Alice Studio Pay",
    currency: "USD",
    environment: "SANDBOX",
    feeBasisPoints: 290,
    fixedFeeCents: 30,
    settledBalanceCents: 0,
    pendingBalanceCents: 0,
    payoutAccountLabel: "Checking •••• 4821",
    webhookUrl: "https://example.com/webhooks/paygate",
    publishableKey: "pk_test_paygate_12345678",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTransactionPayload(uid, ts, status = "SETTLED") {
  return {
    userId: uid,
    referenceCode: "TXN-90421A",
    customerName: "Acme Design Co",
    customerEmail: "billing@acmedesign.co",
    description: "UI Architecture Retainer",
    amountCents: 25000,
    feeCents: 755,
    netCents: 24245,
    currency: "USD",
    method: "CARD",
    status,
    environment: "SANDBOX",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLinkPayload(uid, ts) {
  return {
    userId: uid,
    title: "Consultation Deposit",
    description: "60-minute technical architecture session",
    amountCents: 15000,
    currency: "USD",
    slug: "consult-deposit-60m",
    status: "ACTIVE",
    reusable: true,
    paidCount: 0,
    totalCollectedCents: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPayoutPayload(uid, ts) {
  return {
    userId: uid,
    amountCents: 12000,
    currency: "USD",
    destinationLabel: "Checking •••• 4821",
    referenceCode: "PO-77120B",
    status: "PROCESSING",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated requests are denied across all PayGate collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/profile`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/paymentLinks`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/payouts`).get());

  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/profile/gateway`).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set(validTransactionPayload(ALICE_UID, ts))
  );
});

test("Cross-user access is strictly isolated", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.doc(`users/${BOB_UID}/profile/gateway`).set(validProfilePayload(BOB_UID, ts));
    await adminDb.doc(`users/${BOB_UID}/transactions/tx_bob`).set(validTransactionPayload(BOB_UID, ts));
    await adminDb.doc(`users/${BOB_UID}/paymentLinks/link_bob`).set(validLinkPayload(BOB_UID, ts));
    await adminDb.doc(`users/${BOB_UID}/payouts/po_bob`).set(validPayoutPayload(BOB_UID, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/profile/gateway`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/transactions`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/paymentLinks/link_bob`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/payouts/po_bob`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/transactions/tx_bob`).update({ status: "REFUNDED", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("GatewayProfile create, update, ghost field rejection, and doc ID enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Reject wrong profile document ID
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/other`).set(validProfilePayload(ALICE_UID, created))
  );

  // Reject ghost field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/gateway`).set({
      ...validProfilePayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/gateway`).set(
      validProfilePayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Valid create
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/gateway`).set(validProfilePayload(ALICE_UID, created))
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/gateway`).update({
      environment: "LIVE",
      settledBalanceCents: 24245,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/gateway`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("GatewayTransaction lifecycle, terminal state locking, @DocumentId guard, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject @DocumentId 'id' inside write payload
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_bad_id`).set({
      id: "tx_bad_id",
      ...validTransactionPayload(ALICE_UID, created),
    })
  );

  // Create AUTHORIZED transaction
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).set(
      validTransactionPayload(ALICE_UID, created, "AUTHORIZED")
    )
  );

  // Reject editing amountCents on update
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).update({
      amountCents: 999999,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Capture AUTHORIZED -> SETTLED succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).update({
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Refund SETTLED -> REFUNDED succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).update({
      status: "REFUNDED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state REFUNDED cannot transition back to SETTLED
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).update({
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete is forbidden on immutable financial ledger
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_auth_1`).delete()
  );

  // Querying subcollection succeeds for owner
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/transactions`).orderBy("createdAt", "desc").get()
  );
});

test("PaymentLink create, checkout recording, toggle pause, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject non-zero paidCount on creation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_bad`).set({
      ...validLinkPayload(ALICE_UID, created),
      paidCount: 5,
    })
  );

  // Valid link creation
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_1`).set(validLinkPayload(ALICE_UID, created))
  );

  // Record checkout increment
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_1`).update({
      paidCount: 1,
      totalCollectedCents: 15000,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Toggle paused
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_1`).update({
      status: "PAUSED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can delete payment link
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_1`).delete());
});

test("PayoutRecord creation, completion transition, and delete prohibition", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/payouts/po_1`).set(validPayoutPayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/payouts/po_1`).update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal COMPLETED cannot revert to PROCESSING
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/payouts/po_1`).update({
      status: "PROCESSING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(aliceDb.doc(`users/${ALICE_UID}/payouts/po_1`).delete());
});

test("Bangladeshi BankAccount CRUD, 9-digit routing validation, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject invalid routing number (not 9 digits)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/bankAccounts/ba_bad`).set({
      userId: ALICE_UID,
      bankName: "Dutch-Bangla Bank (DBBL)",
      branchName: "Gulshan Branch, Dhaka",
      routingNumber: "12345",
      accountHolderName: "Abdul Karim",
      accountNumber: "1151010048219",
      accountType: "SAVINGS",
      primaryAccount: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Bangladeshi bank account create
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bankAccounts/ba_dbbl`).set({
      userId: ALICE_UID,
      bankName: "Dutch-Bangla Bank (DBBL)",
      branchName: "Gulshan Branch, Dhaka",
      routingNumber: "090261725",
      accountHolderName: "Abdul Karim",
      accountNumber: "1151010048219",
      accountType: "SAVINGS",
      primaryAccount: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.doc(`users/${ALICE_UID}/bankAccounts/ba_dbbl`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/bankAccounts`).get());

  // Update primaryAccount flag
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bankAccounts/ba_dbbl`).update({
      primaryAccount: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid BDT MFS transaction & PaymentLink with acceptedChannels
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_mfs_1`).set({
      ...validTransactionPayload(ALICE_UID, created),
      currency: "BDT",
      method: "BD_MFS",
      paymentProvider: "bKash",
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_banglaqr_1`).set({
      ...validTransactionPayload(ALICE_UID, created),
      currency: "BDT",
      method: "BD_BANGLA_QR",
      paymentProvider: "BanglaQR Universal",
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/paymentLinks/link_bd_1`).set({
      ...validLinkPayload(ALICE_UID, created),
      currency: "BDT",
      acceptedChannels: ["BD_MFS", "BD_BANK_WALLET", "BD_BANK_ACCOUNT", "BD_BANGLA_QR", "BD_PAYMENT_SYSTEM"],
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/bankAccounts/ba_dbbl`).delete());
});

