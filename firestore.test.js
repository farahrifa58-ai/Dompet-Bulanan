const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildBackupPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    appName: "Dompet Bulanan",
    schemaVersion: 2,
    backupTimestampMillis: Date.now() - 1000,
    settings: {
      isDarkMode: false,
      managementMode: "COMBINED",
      defaultInitialBalance: 2000000,
      defaultMonthlyLimit: 1500000,
    },
    categories: [
      {
        id: 1,
        name: "Makan & Minum",
        type: "EXPENSE",
        iconKey: "restaurant",
        colorHex: 4279079048,
        isDefault: true,
      },
    ],
    wallets: [
      {
        id: 1,
        name: "Dompet Tunai",
        iconKey: "wallet",
        initialBalance: 0,
        isDefault: true,
      },
    ],
    templates: [
      {
        id: 1,
        title: "Listrik PLN",
        amount: 250000,
        categoryId: 4,
        categoryName: "Tagihan & Listrik",
        walletId: 2,
        walletName: "Rekening Bank",
        note: "Tagihan listrik bulanan",
        dayOfMonth: 5,
      },
    ],
    monthlyConfigs: [
      {
        yearMonth: "2026-11",
        initialBalance: 2000000,
        monthlyLimit: 1500000,
      },
    ],
    monthlySchedules: [
      {
        id: 1,
        title: "Setoran Bank",
        dueDayOfMonth: 1,
        estimatedAmount: 1200000,
        categoryId: 7,
        categoryName: "Lainnya",
        walletId: 2,
        walletName: "Rekening Bank",
        note: "Cicilan",
        isActive: true,
        lastPaidYearMonth: "",
      },
    ],
    transactions: [
      {
        id: 1,
        type: "EXPENSE",
        amount: 176500,
        categoryId: 4,
        categoryName: "Tagihan & Listrik",
        walletId: 1,
        walletName: "Dompet Tunai",
        timestampMillis: Date.now() - 5000,
        note: "Token PLN",
        profileId: 1,
      },
    ],
    budgetProfiles: [
      {
        id: 1,
        name: "Keuangan Bulanan A",
        yearMonth: "",
        initialBalance: 2000000,
        monthlyLimit: 1500000,
        colorHex: 4279080072,
        isDefault: true,
      },
    ],
    summary: {
      transactionCount: 1,
      categoryCount: 1,
      walletCount: 1,
      scheduleCount: 1,
      totalNetBalance: 1823500,
    },
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated user cannot read or write any backup document", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const docRef = unauthDb.collection("users").doc(ALICE_UID).collection("backup").doc("dompet_bulanan");
  await assertFails(docRef.get());
  await assertFails(docRef.set(buildBackupPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backup").get());
});

test("Authenticated owner can create, update (overwrite), read, and list own dompet_bulanan backup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("backup").doc("dompet_bulanan");

  const payload = buildBackupPayload(ALICE_UID);
  await assertSucceeds(docRef.set(payload));
  await assertSucceeds(docRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backup").get());

  // Subsequent overwrite via partial update preserving createdAt & userId
  await assertSucceeds(
    docRef.update({
      appName: "Dompet Bulanan",
      schemaVersion: 3,
      backupTimestampMillis: Date.now() - 500,
      settings: payload.settings,
      categories: payload.categories,
      wallets: payload.wallets,
      templates: payload.templates,
      monthlyConfigs: payload.monthlyConfigs,
      monthlySchedules: payload.monthlySchedules,
      transactions: payload.transactions,
      budgetProfiles: payload.budgetProfiles,
      summary: {
        transactionCount: 2,
        categoryCount: 1,
        walletCount: 1,
        scheduleCount: 1,
        totalNetBalance: 1700000,
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to another user's backup is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("backup")
      .doc("dompet_bulanan")
      .set(buildBackupPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDoc = aliceDb.collection("users").doc(BOB_UID).collection("backup").doc("dompet_bulanan");
  await assertFails(bobDoc.get());
  await assertFails(bobDoc.set(buildBackupPayload(ALICE_UID)));
  await assertFails(bobDoc.update({ appName: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDoc.delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backup").get());
});

test("Shadow fields, wrong doc ID, spoofed userId, future timestamp, and immutable createdAt mutation are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Wrong document ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup").doc("other_doc").set(buildBackupPayload(ALICE_UID))
  );

  // Spoofed userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup").doc("dompet_bulanan").set(buildBackupPayload(BOB_UID))
  );

  // Shadow extra field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("backup")
      .doc("dompet_bulanan")
      .set(buildBackupPayload(ALICE_UID, { isAdmin: true }))
  );

  // Future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("backup")
      .doc("dompet_bulanan")
      .set(buildBackupPayload(ALICE_UID, { updatedAt: new Date(Date.now() + 120000) }))
  );

  // Create valid doc, then try mutating createdAt or userId
  const validDoc = aliceDb.collection("users").doc(ALICE_UID).collection("backup").doc("dompet_bulanan");
  await assertSucceeds(validDoc.set(buildBackupPayload(ALICE_UID)));
  await assertFails(
    validDoc.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    validDoc.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
