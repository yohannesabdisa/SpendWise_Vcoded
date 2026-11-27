const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_01";
const BOB_UID = "bob_student_02";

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

test("Unauthenticated users cannot read or write any user profile, transaction, budget, or schedule", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Hacker",
      email: "hacker@example.com",
      currency: "ETB",
      timezone: "Africa/Addis_Ababa",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("schedules").get()
  );
});

test("User profile: owner create, partial update, immutable guards, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create matching Kotlin UserProfileRepository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Abebe Kebede",
      email: "abebe@aau.edu.et",
      university: "Addis Ababa University",
      department: "Software Engineering",
      currency: "ETB",
      timezone: "Africa/Addis_Ababa",
      darkModeEnabled: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner read succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Abebe K.",
      darkModeEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
});

test("Transactions: create, update, list, delete, validation bounds, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const txCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");

  // Valid income create (NO @DocumentId `id` key)
  await assertSucceeds(
    txCol.doc("tx_income_1").set({
      userId: ALICE_UID,
      title: "Monthly Allowance",
      amount: 3500,
      type: "INCOME",
      category: "Monthly allowance",
      date: "2026-11-01",
      description: "From parents",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid expense create without optional description
  await assertSucceeds(
    txCol.doc("tx_expense_1").set({
      userId: ALICE_UID,
      title: "Campus Lunch",
      amount: 180.5,
      type: "EXPENSE",
      category: "Food",
      date: "2026-11-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra `id` field
  await assertFails(
    txCol.doc("tx_bad_id").set({
      id: "tx_bad_id",
      userId: ALICE_UID,
      title: "Bad ID",
      amount: 100,
      type: "INCOME",
      category: "Scholarship",
      date: "2026-11-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero or negative amount
  await assertFails(
    txCol.doc("tx_zero").set({
      userId: ALICE_UID,
      title: "Zero",
      amount: 0,
      type: "EXPENSE",
      category: "Food",
      date: "2026-11-25",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    txCol.doc("tx_neg").set({
      userId: ALICE_UID,
      title: "Negative",
      amount: -50,
      type: "EXPENSE",
      category: "Food",
      date: "2026-11-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    txCol.doc("tx_future").set({
      userId: ALICE_UID,
      title: "Future",
      amount: 100,
      type: "INCOME",
      category: "Scholarship",
      date: "2026-11-25",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Owner list & partial update succeed
  await assertSucceeds(txCol.get());
  await assertSucceeds(
    txCol.doc("tx_expense_1").update({
      title: "Campus Lunch & Coffee",
      amount: 220,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user list, get, update, delete fail
  const bobViewOfAliceTx = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");
  await assertFails(bobViewOfAliceTx.get());
  await assertFails(bobViewOfAliceTx.doc("tx_income_1").get());
  await assertFails(
    bobViewOfAliceTx.doc("tx_income_1").update({
      amount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobViewOfAliceTx.doc("tx_income_1").delete());

  // Owner delete succeeds
  await assertSucceeds(txCol.doc("tx_expense_1").delete());
});

test("Budgets: create, update, date range validation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const budgetCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("budgets");

  await assertSucceeds(
    budgetCol.doc("budget_food").set({
      userId: ALICE_UID,
      name: "November Food Budget",
      category: "Food",
      amount: 2500,
      startDate: "2026-11-01",
      endDate: "2026-11-30",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject endDate < startDate
  await assertFails(
    budgetCol.doc("budget_bad_dates").set({
      userId: ALICE_UID,
      name: "Invalid Range",
      category: "Food",
      amount: 1000,
      startDate: "2026-11-30",
      endDate: "2026-11-01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(budgetCol.get());
  await assertSucceeds(
    budgetCol.doc("budget_food").update({
      amount: 3000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
});

test("Schedules: create, completion toggle, time validation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const schedCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("schedules");

  await assertSucceeds(
    schedCol.doc("sched_1").set({
      userId: ALICE_UID,
      title: "Algorithms Lecture",
      category: "Class",
      date: "2026-11-25",
      startMinutes: 540,
      endMinutes: 660,
      priority: "HIGH",
      description: "Room 304",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject endMinutes <= startMinutes
  await assertFails(
    schedCol.doc("sched_invalid_time").set({
      userId: ALICE_UID,
      title: "Invalid Time",
      category: "Class",
      date: "2026-11-25",
      startMinutes: 660,
      endMinutes: 540,
      priority: "MEDIUM",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial toggle completion succeeds
  await assertSucceeds(
    schedCol.doc("sched_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(schedCol.get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("schedules").get()
  );
});
