const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_finpulse_123";
const BOB_UID = "bob_finpulse_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

// --- 1. Unauthenticated Denials ---
test("Unauthenticated users cannot read or write any user finance collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("incomes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("categories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("smart_rules").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("savings_entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("investment_entries").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Coffee",
      amountCents: 550,
      categoryId: "cat_food",
      categoryName: "Food & Dining",
      dateEpochMillis: Date.now(),
      autoCategorized: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// --- 2. UserSettings CRUD & Shadow Update Rejection ---
test("Owner can create and partially update UserSettings; ghost fields and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      currencySymbol: "$",
      alertThresholdPercent: 80,
      dailyReportEnabled: true,
      dailyReportHour: 21,
      dailyReportMinute: 0,
      seededDefaults: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of alert threshold, daily report time, and auto-save rule succeeds on legacy doc
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alertThresholdPercent: 85,
      dailyReportHour: 21,
      dailyReportMinute: 30,
      autoSaveEnabled: true,
      autoSavePercent: 10,
      updatedAt: pastDate(1000),
    })
  );

  // Out-of-bounds autoSavePercent (> 50) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoSavePercent: 55,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field shadow update rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alertThresholdPercent: 90,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // List users root collection is always denied
  await assertFails(aliceDb.collection("users").get());
});

// --- 3. Incomes CRUD & Validation ---
test("Owner can create, list, update, and delete manual and recurring incomes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const incomesRef = aliceDb.collection("users").doc(ALICE_UID).collection("incomes");

  await assertSucceeds(
    incomesRef.doc("inc_salary").set({
      userId: ALICE_UID,
      title: "Monthly Salary",
      amountCents: 650000,
      recurring: true,
      frequency: "MONTHLY",
      active: true,
      dateEpochMillis: Date.now(),
      note: "Direct deposit",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(incomesRef.get());

  await assertSucceeds(
    incomesRef.doc("inc_salary").update({
      amountCents: 680000,
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Invalid frequency rejected
  await assertFails(
    incomesRef.doc("inc_bad").set({
      userId: ALICE_UID,
      title: "Bad Income",
      amountCents: 1000,
      recurring: true,
      frequency: "DAILY",
      active: true,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Zero or negative amount rejected
  await assertFails(
    incomesRef.doc("inc_zero").set({
      userId: ALICE_UID,
      title: "Zero",
      amountCents: 0,
      recurring: false,
      frequency: "ONCE",
      active: true,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Extra @DocumentId "id" key rejected
  await assertFails(
    incomesRef.doc("inc_extra_id").set({
      id: "inc_extra_id",
      userId: ALICE_UID,
      title: "Bonus",
      amountCents: 50000,
      recurring: false,
      frequency: "ONCE",
      active: true,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(incomesRef.doc("inc_salary").delete());
});

// --- 4. Budget Categories CRUD & Allocation Bounds ---
test("Owner can manage budget categories with 0-100% allocation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const catsRef = aliceDb.collection("users").doc(ALICE_UID).collection("categories");

  await assertSucceeds(
    catsRef.doc("cat_food").set({
      userId: ALICE_UID,
      name: "Food & Dining",
      iconKey: "restaurant",
      colorHex: 0xfff59e0b,
      allocationPercent: 15,
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(catsRef.get());

  await assertSucceeds(
    catsRef.doc("cat_food").update({
      allocationPercent: 20,
      updatedAt: pastDate(1000),
    })
  );

  // Out-of-bounds allocation > 100 rejected
  await assertFails(
    catsRef.doc("cat_food").update({
      allocationPercent: 105,
      updatedAt: pastDate(500),
    })
  );
});

// --- 5. Expenses & Smart Rules CRUD ---
test("Owner can create/update/list expenses and smart rules matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const expRef = aliceDb.collection("users").doc(ALICE_UID).collection("expenses");
  const rulesRef = aliceDb.collection("users").doc(ALICE_UID).collection("smart_rules");

  // Create expense without optional note key (Kotlin .filterValues { it != null })
  await assertSucceeds(
    expRef.doc("exp_1").set({
      userId: ALICE_UID,
      title: "Starbucks Coffee",
      amountCents: 675,
      categoryId: "cat_food",
      categoryName: "Food & Dining",
      dateEpochMillis: Date.now(),
      autoCategorized: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(expRef.get());

  await assertSucceeds(
    rulesRef.doc("rule_starbucks").set({
      userId: ALICE_UID,
      keyword: "starbucks",
      categoryId: "cat_food",
      categoryName: "Food & Dining",
      autoLearned: true,
      matchCount: 3,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(rulesRef.get());

  await assertSucceeds(
    rulesRef.doc("rule_starbucks").update({
      matchCount: 4,
      enabled: false,
      updatedAt: pastDate(1000),
    })
  );
});

// --- 6. Cross-User Isolation ---
test("Cross-user reads, lists, updates, and deletes are strictly denied across all collections", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const bobRoot = db.collection("users").doc(BOB_UID);
    await bobRoot.set({
      userId: BOB_UID,
      displayName: "Bob",
      currencySymbol: "$",
      alertThresholdPercent: 80,
      dailyReportEnabled: true,
      dailyReportHour: 21,
      dailyReportMinute: 0,
      seededDefaults: true,
      createdAt: created,
      updatedAt: created,
    });
    await bobRoot.collection("incomes").doc("bob_inc").set({
      userId: BOB_UID,
      title: "Bob Salary",
      amountCents: 500000,
      recurring: true,
      frequency: "MONTHLY",
      active: true,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    });
    await bobRoot.collection("categories").doc("bob_cat").set({
      userId: BOB_UID,
      name: "Food",
      iconKey: "restaurant",
      colorHex: 0xfff59e0b,
      allocationPercent: 20,
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    });
    await bobRoot.collection("expenses").doc("bob_exp").set({
      userId: BOB_UID,
      title: "Bob Lunch",
      amountCents: 1800,
      categoryId: "bob_cat",
      categoryName: "Food",
      dateEpochMillis: Date.now(),
      autoCategorized: false,
      createdAt: created,
      updatedAt: created,
    });
    await bobRoot.collection("smart_rules").doc("bob_rule").set({
      userId: BOB_UID,
      keyword: "lunch",
      categoryId: "bob_cat",
      categoryName: "Food",
      autoLearned: true,
      matchCount: 1,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobAsAlice = aliceDb.collection("users").doc(BOB_UID);

  // Cross-user reads and lists denied on every collection
  await assertFails(bobAsAlice.get());
  await assertFails(bobAsAlice.collection("incomes").get());
  await assertFails(bobAsAlice.collection("incomes").doc("bob_inc").get());
  await assertFails(bobAsAlice.collection("categories").get());
  await assertFails(bobAsAlice.collection("categories").doc("bob_cat").get());
  await assertFails(bobAsAlice.collection("expenses").get());
  await assertFails(bobAsAlice.collection("expenses").doc("bob_exp").get());
  await assertFails(bobAsAlice.collection("smart_rules").get());
  await assertFails(bobAsAlice.collection("smart_rules").doc("bob_rule").get());

  // Cross-user updates and deletes denied on every collection
  await assertFails(bobAsAlice.update({ displayName: "Hijacked", updatedAt: pastDate(500) }));
  await assertFails(bobAsAlice.delete());
  await assertFails(bobAsAlice.collection("incomes").doc("bob_inc").delete());
  await assertFails(bobAsAlice.collection("categories").doc("bob_cat").delete());
  await assertFails(
    bobAsAlice.collection("expenses").doc("bob_exp").update({
      title: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobAsAlice.collection("expenses").doc("bob_exp").delete());
  await assertFails(bobAsAlice.collection("smart_rules").doc("bob_rule").delete());

  // Unknown subcollection falls through to default-deny
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("secrets").get());

  // Spoofing userId inside own subcollection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("spoof").set({
      userId: BOB_UID,
      title: "Spoof",
      amountCents: 500,
      categoryId: "cat_food",
      categoryName: "Food & Dining",
      dateEpochMillis: Date.now(),
      autoCategorized: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access to savings_entries denied
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("savings_entries").doc("auto_bob_exp").set({
      userId: BOB_UID,
      title: "Bob Lunch",
      amountCents: 180,
      entryType: "AUTO_EXPENSE",
      percentApplied: 10,
      sourceExpenseId: "bob_exp",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    });
  });

  await assertFails(bobAsAlice.collection("savings_entries").get());
  await assertFails(bobAsAlice.collection("savings_entries").doc("auto_bob_exp").get());
  await assertFails(
    bobAsAlice.collection("savings_entries").doc("auto_bob_exp").update({
      amountCents: 999,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobAsAlice.collection("savings_entries").doc("auto_bob_exp").delete());
});

// --- 7. Savings Account Entries CRUD & Validation ---
test("Owner can create, update, list, and delete savings entries with strict bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const savingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("savings_entries");

  // Auto-save linked to an expense (10% of 100.00 -> 10.00 = 1000 cents)
  await assertSucceeds(
    savingsRef.doc("auto_exp_1").set({
      userId: ALICE_UID,
      title: "Coffee Shop",
      amountCents: 1000,
      entryType: "AUTO_EXPENSE",
      percentApplied: 10,
      sourceExpenseId: "exp_1",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manual deposit without sourceExpenseId
  await assertSucceeds(
    savingsRef.doc("manual_1").set({
      userId: ALICE_UID,
      title: "Emergency Top-up",
      amountCents: 25000,
      entryType: "MANUAL_DEPOSIT",
      percentApplied: 0,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Withdrawal entry
  await assertSucceeds(
    savingsRef.doc("withdraw_1").set({
      userId: ALICE_UID,
      title: "Laptop Repair",
      amountCents: 5000,
      entryType: "WITHDRAWAL",
      percentApplied: 0,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(savingsRef.get());

  // Update auto-save amount when expense is edited
  await assertSucceeds(
    savingsRef.doc("auto_exp_1").update({
      title: "Coffee & Pastry",
      amountCents: 1500,
      percentApplied: 15,
      updatedAt: pastDate(1000),
    })
  );

  // Invalid entryType rejected
  await assertFails(
    savingsRef.doc("bad_type").set({
      userId: ALICE_UID,
      title: "Bad",
      amountCents: 1000,
      entryType: "CRYPTO_SWAP",
      percentApplied: 0,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Out-of-bounds percentApplied > 50 rejected
  await assertFails(
    savingsRef.doc("bad_pct").set({
      userId: ALICE_UID,
      title: "Bad Pct",
      amountCents: 1000,
      entryType: "AUTO_EXPENSE",
      percentApplied: 75,
      sourceExpenseId: "exp_2",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-positive amount rejected
  await assertFails(
    savingsRef.doc("bad_zero").set({
      userId: ALICE_UID,
      title: "Zero",
      amountCents: 0,
      entryType: "MANUAL_DEPOSIT",
      percentApplied: 0,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(savingsRef.doc("auto_exp_1").delete());
  await assertSucceeds(savingsRef.doc("manual_1").delete());
});

// --- 8. Investment Asset Account Entries CRUD, Validation & Cross-User Isolation ---
test("Owner can manage IFRS investment entries while cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const invRef = aliceDb.collection("users").doc(ALICE_UID).collection("investment_entries");

  // Direct Asset Buy (IAS 7 Investing Cash Flow)
  await assertSucceeds(
    invRef.doc("inv_etf_1").set({
      userId: ALICE_UID,
      title: "VOO S&P 500 ETF",
      assetClass: "EQUITIES",
      entryType: "ASSET_BUY",
      amountCents: 50000,
      currentValueCents: 50000,
      note: "Monthly index purchase",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Capitalized Expense-Linked Investment
  await assertSucceeds(
    invRef.doc("inv_exp_42").set({
      userId: ALICE_UID,
      title: "NIBL SIP Mutual Fund",
      assetClass: "MUTUAL_FUNDS",
      entryType: "EXPENSE_LINKED",
      amountCents: 15000,
      currentValueCents: 15000,
      sourceExpenseId: "exp_42",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mark-to-Market Fair Value update (IFRS 9)
  await assertSucceeds(
    invRef.doc("inv_etf_1").update({
      currentValueCents: 56250,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(invRef.get());

  // Cross-user read/write/delete denied
  const aliceInvAsBob = bobDb.collection("users").doc(ALICE_UID).collection("investment_entries");
  await assertFails(aliceInvAsBob.get());
  await assertFails(aliceInvAsBob.doc("inv_etf_1").get());
  await assertFails(
    aliceInvAsBob.doc("inv_etf_1").update({
      currentValueCents: 0,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(aliceInvAsBob.doc("inv_etf_1").delete());

  // Invalid assetClass rejected
  await assertFails(
    invRef.doc("inv_bad_class").set({
      userId: ALICE_UID,
      title: "Unknown",
      assetClass: "MEME_COIN",
      entryType: "ASSET_BUY",
      amountCents: 1000,
      currentValueCents: 1000,
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Negative currentValueCents rejected
  await assertFails(
    invRef.doc("inv_etf_1").update({
      currentValueCents: -100,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(invRef.doc("inv_etf_1").delete());
  await assertSucceeds(invRef.doc("inv_exp_42").delete());
});
