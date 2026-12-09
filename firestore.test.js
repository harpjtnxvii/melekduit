const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const TREASURER_UID = "treasurer_002";
const SUPERVISOR_UID = "supervisor_003";
const OUTSIDER_UID = "outsider_999";
const COOP_ID = "coop_maju_01";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = () => new Date(Date.now() - 5000);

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

async function seedCooperativeAndRoles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const staffUids = [ADMIN_UID, TREASURER_UID, SUPERVISOR_UID];
    await db.collection("cooperatives").doc(COOP_ID).set({
      ownerUid: ADMIN_UID,
      staffUids,
      name: "Koperasi Sejahtera Bersama",
      legalNo: "AHU-00123/2026",
      address: "Jl. Merdeka No. 10, Bandung",
      phone: "022-5551234",
      email: "admin@sejahtera.coop",
      chairmanName: "Budi Santoso",
      treasurerName: "Siti Aminah",
      secretaryName: "Dewi Lestari",
      supervisorName: "Hendra Wijaya",
      logoUri: "",
      startDate: "2026-01-01",
      defaultPrincipalSavings: 100000,
      defaultMandatorySavings: 50000,
      monthlyDueDay: 10,
      minLiquidityPct: 150,
      minRoaPct: 5,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("cooperatives").doc(COOP_ID).collection("memberships").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      coopId: COOP_ID,
      staffUids,
      email: "admin@example.com",
      displayName: "Admin",
      role: "SUPER_ADMIN",
      assignedUnitIds: [],
      status: "ACTIVE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("cooperatives").doc(COOP_ID).collection("memberships").doc(TREASURER_UID).set({
      uid: TREASURER_UID,
      coopId: COOP_ID,
      staffUids,
      email: "treasurer@example.com",
      displayName: "Treasurer",
      role: "TREASURER",
      assignedUnitIds: [],
      status: "ACTIVE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
    await db.collection("cooperatives").doc(COOP_ID).collection("memberships").doc(SUPERVISOR_UID).set({
      uid: SUPERVISOR_UID,
      coopId: COOP_ID,
      staffUids,
      email: "supervisor@example.com",
      displayName: "Supervisor",
      role: "SUPERVISOR",
      assignedUnitIds: [],
      status: "ACTIVE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });
}

test("Unauthenticated users cannot read or write cooperatives or user profiles", async () => {
  await seedCooperativeAndRoles();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("cooperatives").doc(COOP_ID).get());
  await assertFails(unauthDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(
    unauthDb.collection("cooperatives").doc(COOP_ID).collection("members").doc("m1").set({
      coopId: COOP_ID,
    })
  );
});

test("User profile isolation and shadow field rejection", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "admin@example.com",
      displayName: "Admin Coop",
      activeCoopId: COOP_ID,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Cross-user read denied
  await assertFails(outsiderDb.collection("users").doc(ADMIN_UID).get());

  // Shadow field rejected
  await assertFails(
    outsiderDb.collection("users").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      email: "out@example.com",
      displayName: "Outsider",
      isVerified: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Bootstrap cooperative and SUPER_ADMIN membership atomically via batch", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const batch = adminDb.batch();
  const coopRef = adminDb.collection("cooperatives").doc("coop_new");
  const memRef = coopRef.collection("memberships").doc(ADMIN_UID);

  batch.set(coopRef, {
    ownerUid: ADMIN_UID,
    staffUids: [ADMIN_UID],
    name: "Koperasi Baru",
    startDate: "2026-01-01",
    defaultPrincipalSavings: 100000,
    defaultMandatorySavings: 25000,
    monthlyDueDay: 10,
    createdAt: pastDate(),
    updatedAt: pastDate(),
  });
  batch.set(memRef, {
    uid: ADMIN_UID,
    coopId: "coop_new",
    staffUids: [ADMIN_UID],
    email: "admin@example.com",
    displayName: "Founder",
    role: "SUPER_ADMIN",
    assignedUnitIds: [],
    status: "ACTIVE",
    createdAt: pastDate(),
    updatedAt: pastDate(),
  });
  await assertSucceeds(batch.commit());
});

test("RBAC enforcement: Treasurer can post balanced journal; Supervisor cannot write; Unbalanced journal rejected", async () => {
  await seedCooperativeAndRoles();
  const staffUids = [ADMIN_UID, TREASURER_UID, SUPERVISOR_UID];
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const validJournal = {
    coopId: COOP_ID,
    staffUids,
    journalNo: "JU-2026-0001",
    journalType: "JU",
    entryDate: "2026-11-30",
    periodId: "fy_2026",
    unitId: "bu_02",
    referenceNo: "REF-001",
    description: "Setoran Simpanan Wajib",
    totalDebit: 50000,
    totalCredit: 50000,
    status: "POSTED",
    lines: [
      { accountId: "acc_cash", accountCode: "1101", accountName: "Kas", unitId: "bu_02", debit: 50000, credit: 0, memo: "Kas masuk" },
      { accountId: "acc_wajib", accountCode: "3102", accountName: "Simpanan Wajib", unitId: "bu_02", debit: 0, credit: 50000, memo: "Simpanan wajib" },
    ],
    createdByUid: TREASURER_UID,
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };

  await assertSucceeds(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("journals").doc("j_001").set(validJournal)
  );

  // Supervisor is read-only for journals
  await assertFails(
    supervisorDb.collection("cooperatives").doc(COOP_ID).collection("journals").doc("j_002").set({
      ...validJournal,
      journalNo: "JU-2026-0002",
      createdByUid: SUPERVISOR_UID,
    })
  );

  // Unbalanced journal must fail
  await assertFails(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("journals").doc("j_bad").set({
      ...validJournal,
      totalDebit: 50000,
      totalCredit: 40000,
    })
  );

  // Outsider querying cooperative's journals or unfiltered list fails; staff filtered list succeeds
  await assertFails(
    outsiderDb.collection("cooperatives").doc(COOP_ID).collection("journals").where("staffUids", "array-contains", ADMIN_UID).get()
  );
  await assertSucceeds(
    supervisorDb.collection("cooperatives").doc(COOP_ID).collection("journals").where("staffUids", "array-contains", SUPERVISOR_UID).get()
  );
  await assertFails(
    supervisorDb.collection("cooperatives").doc(COOP_ID).collection("journals").get()
  );

  // Posted journal cannot be deleted
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertFails(
    adminDb.collection("cooperatives").doc(COOP_ID).collection("journals").doc("j_001").delete()
  );
});

test("COA accounts used in journals cannot be deleted; unused accounts can be deleted by Treasurer", async () => {
  await seedCooperativeAndRoles();
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const staffUids = [ADMIN_UID, TREASURER_UID, SUPERVISOR_UID];

  const baseAcc = {
    coopId: COOP_ID,
    staffUids,
    category: "ASSET",
    subcategory: "Current Asset",
    unitId: "",
    role: "CASH",
    normalBalance: "DEBIT",
    contraAccount: false,
    status: "ACTIVE",
    description: "Test account",
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };

  await assertSucceeds(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("accounts").doc("acc_used").set({
      ...baseAcc,
      code: "1101",
      name: "Kas",
      usedInJournal: true,
    })
  );
  await assertSucceeds(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("accounts").doc("acc_unused").set({
      ...baseAcc,
      code: "1199",
      name: "Kas Sementara",
      usedInJournal: false,
    })
  );

  await assertFails(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("accounts").doc("acc_used").delete()
  );
  await assertSucceeds(
    treasurerDb.collection("cooperatives").doc(COOP_ID).collection("accounts").doc("acc_unused").delete()
  );
});

test("Audit logs are append-only and immutable", async () => {
  await seedCooperativeAndRoles();
  const treasurerDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const auditRef = treasurerDb.collection("cooperatives").doc(COOP_ID).collection("audit_logs").doc("aud_1");

  await assertSucceeds(
    auditRef.set({
      coopId: COOP_ID,
      staffUids: [ADMIN_UID, TREASURER_UID, SUPERVISOR_UID],
      actorUid: TREASURER_UID,
      actorEmail: "treasurer@example.com",
      actorRole: "TREASURER",
      module: "TRANSACTIONS",
      action: "CREATE_JOURNAL",
      targetType: "JournalEntry",
      targetId: "j_001",
      summary: "Posted JU-2026-0001",
      createdAt: pastDate(),
    })
  );

  await assertFails(auditRef.update({ summary: "Tampered" }));
  await assertFails(auditRef.delete());
});
