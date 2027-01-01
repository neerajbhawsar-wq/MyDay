const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTaskPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    title: "Deep Work Sprint",
    description: "Quarterly roadmap architecture",
    dateKey: "2026-12-26",
    plannedStartMin: 540,
    plannedEndMin: 630,
    actualStartEpochMs: 0,
    actualEndEpochMs: 0,
    estimatedMinutes: 90,
    actualMinutes: 0,
    elapsedSeconds: 0,
    timerRunningSinceMs: 0,
    category: "OFFICE",
    priority: "HIGH",
    status: "PENDING",
    recurrence: "NONE",
    reminderMinutesBefore: 10,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validHabitPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    title: "Morning Hydration & Mobility",
    category: "HEALTH",
    targetDaysPerWeek: 6,
    targetMinutesPerDay: 20,
    currentStreak: 4,
    bestStreak: 12,
    completedDateKeys: ["2026-12-25", "2026-12-26"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPrefsPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Alex Rivera",
    dailyGoalMinutes: 360,
    workDayStartMin: 420,
    workDayEndMin: 1260,
    remindersEnabled: true,
    themeMode: "SYSTEM",
    sampleSeeded: true,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any MyDay collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set(validTaskPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").set(validPrefsPayload(ALICE_UID)));
});

test("Owner can create, list, partially update, and delete tasks matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  await assertSucceeds(tasksRef.get());
  await assertSucceeds(tasksRef.doc("task_001").set(validTaskPayload(ALICE_UID)));

  // Partial timer & status update
  await assertSucceeds(
    tasksRef.doc("task_001").update({
      status: "COMPLETED",
      actualMinutes: 85,
      elapsedSeconds: 5100,
      actualEndEpochMs: Date.now(),
      timerRunningSinceMs: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on update
  await assertFails(
    tasksRef.doc("task_001").update({
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    tasksRef.doc("task_001").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` field in body on create
  await assertFails(
    tasksRef.doc("task_002").set(validTaskPayload(ALICE_UID, { id: "task_002" }))
  );

  // Reject future timestamp
  await assertFails(
    tasksRef.doc("task_003").set(validTaskPayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid end <= start time
  await assertFails(
    tasksRef.doc("task_004").set(validTaskPayload(ALICE_UID, { plannedStartMin: 600, plannedEndMin: 540 }))
  );

  await assertSucceeds(tasksRef.doc("task_001").delete());
});

test("Cross-user isolation blocks reading or mutating another user's tasks, habits, or settings", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobDb = ctx.firestore();
    await bobDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_t1").set(validTaskPayload(BOB_UID));
    await bobDb.collection("users").doc(BOB_UID).collection("habits").doc("bob_h1").set(validHabitPayload(BOB_UID));
    await bobDb.collection("users").doc(BOB_UID).collection("profile").doc("settings").set(validPrefsPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_t1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_t1").update({ title: "Hijack", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("habits").doc("bob_h1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profile").doc("settings").get());
});

test("Owner can manage habits and settings with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const habitsRef = aliceDb.collection("users").doc(ALICE_UID).collection("habits");
  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings");

  await assertSucceeds(habitsRef.doc("habit_001").set(validHabitPayload(ALICE_UID)));
  await assertSucceeds(
    habitsRef.doc("habit_001").update({
      completedDateKeys: ["2026-12-24", "2026-12-25", "2026-12-26"],
      currentStreak: 5,
      bestStreak: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(habitsRef.doc("habit_bad").set(validHabitPayload(ALICE_UID, { targetDaysPerWeek: 9 })));

  await assertSucceeds(prefsRef.set(validPrefsPayload(ALICE_UID)));
  await assertSucceeds(
    prefsRef.update({
      themeMode: "DARK",
      remindersEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Only docId == 'settings' allowed
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("other").set(validPrefsPayload(ALICE_UID))
  );
});
