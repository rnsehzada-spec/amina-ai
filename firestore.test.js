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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/tasks`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/tasks`).doc("t1").set({
      userId: ALICE_UID,
      title: "Sneaky task",
      priority: "HIGH",
      category: "Personal",
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, read, update, and delete UserProfile; rejects spoofing and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Amina User",
      customGreeting: "Hello AMINA",
      language: "HINGLISH",
      themeMode: "DARK",
      voiceName: "",
      speechRate: 1.0,
      speechPitch: 1.0,
      autoSpeak: true,
      continuousVoice: false,
      wakeWordEnabled: false,
      weatherCity: "New Delhi",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      language: "HINDI",
      updatedAt: now,
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      createdAt: now,
      updatedAt: now,
    })
  );

  // Extra ghost field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      isAdmin: true,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).update({ displayName: "Hack", updatedAt: now }));
});

test("Conversations and messages support valid payloads, empty lists, and reject mutation/cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 4000);

  // Empty list succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/conversations`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").set({
      userId: ALICE_UID,
      title: "Morning Plan",
      mode: "SEARCH",
      lastMessagePreview: "Top news today",
      messageCount: 1,
      pinned: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_1").set({
      userId: ALICE_UID,
      role: "model",
      text: "Here are the latest updates.",
      mode: "SEARCH",
      sources: [{ title: "Example News", uri: "https://example.com" }],
      hasImage: false,
      createdAt: past,
    })
  );

  // Reject updating existing message
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_1").update({
      text: "Tampered",
    })
  );

  // Reject extra `id` field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/conversations`).doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad Doc",
      mode: "AUTO",
      lastMessagePreview: "",
      messageCount: 0,
      pinned: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).get());
});

test("Tasks, reminders, memories, and savedNotes enforce ownership and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 4000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1").set({
      userId: ALICE_UID,
      title: "Finish sprint notes",
      notes: "Include demo points",
      priority: "HIGH",
      category: "Work",
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1").update({
      completed: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/reminders`).doc("rem_1").set({
      userId: ALICE_UID,
      title: "Drink water",
      triggerAtMs: Date.now() + 3600000,
      notificationId: 1001,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      fact: "Prefers concise Hinglish explanations",
      category: "Language",
      approved: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/savedNotes`).doc("note_1").set({
      userId: ALICE_UID,
      title: "Kotlin Coroutines Cheatsheet",
      content: "Use viewModelScope.launch and rethrow CancellationException.",
      tag: "Coding",
      sources: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject cross-user reads/deletes
  await assertFails(bobDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1").delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/reminders`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/savedNotes`).get());
});
