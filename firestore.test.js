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

function basePerson(uid) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Asha Rao",
    birthdayMonth: 5,
    birthdayDay: 14,
    birthYear: 1993,
    phoneNumber: "+1 555 010 2233",
    relationship: "friend",
    relationshipCloseness: "close",
    preferredLanguage: "en",
    preferredTone: "warm",
    importantFacts: ["Loves pottery", "Lives in Seattle"],
    notes: "Met in college",
    preferredDeliveryChannel: "whatsapp",
    autoPrepare: false,
    autoSendPolicy: "manualOnly",
    version: 1,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("people").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_1")
      .set(basePerson(ALICE_UID))
  );
});

test("Owner can create, list, update, soft-delete, and delete a person", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("people")
    .doc("person_1");

  await assertSucceeds(ref.set(basePerson(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("people").get()
  );
  await assertSucceeds(
    ref.update({
      name: "Asha R.",
      version: 2,
      deletedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Rejects @DocumentId id field, future timestamp, oversized name, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_bad_id")
      .set({ ...basePerson(ALICE_UID), id: "person_bad_id" })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_future")
      .set({
        ...basePerson(ALICE_UID),
        createdAt: new Date(Date.now() + 60000),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_long")
      .set({ ...basePerson(ALICE_UID), name: "A".repeat(121) })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_ok")
      .set(basePerson(ALICE_UID))
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_ok")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_ok")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can manage birthday, draft, and confirmed delivery handoff (terminal lock)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const hash = "a".repeat(64);

  const bdayRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("birthdays")
    .doc("person_1_2027");
  await assertSucceeds(
    bdayRef.set({
      userId: ALICE_UID,
      personId: "person_1",
      cycleYear: 2027,
      date: "2027-05-14",
      status: "upcoming",
      createdAt: now,
      updatedAt: now,
    })
  );

  const draftRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("drafts")
    .doc("person_1_2027");
  await assertSucceeds(
    draftRef.set({
      userId: ALICE_UID,
      birthdayId: "person_1_2027",
      personId: "person_1",
      body: "Happy birthday Asha!",
      tone: "warm",
      length: "standard",
      status: "draft",
      providerType: "firebase_ai_logic",
      variationIndex: 0,
      revision: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  const handoffRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("delivery_handoffs")
    .doc("handoff_1");
  await assertSucceeds(
    handoffRef.set({
      userId: ALICE_UID,
      birthdayId: "person_1_2027",
      draftId: "person_1_2027",
      draftRevision: 1,
      bodyHash: hash,
      channel: "whatsapp",
      outcome: "launched",
      atMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    handoffRef.update({
      outcome: "confirmed",
      atMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal lock: cannot alter a confirmed handoff
  await assertFails(
    handoffRef.update({
      outcome: "notSent",
      atMillis: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("User profile settings create and update enforce owner and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      remindersEnabled: true,
      approachingEnabled: true,
      prepareEnabled: true,
      readyEnabled: true,
      birthdayEnabled: true,
      reminderHour: 9,
      reminderMinute: 0,
      quietHoursEnabled: true,
      quietStartMinutes: 22 * 60,
      quietEndMinutes: 8 * 60,
      deferToQuietEnd: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    profileRef.update({
      reminderHour: 10,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    profileRef.update({
      reminderHour: 24,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Rejects non-hex bodyHash, spoofed userId, immutable personId/createdAt, and cross-user deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Non-hex 64-char bodyHash rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("delivery_handoffs")
      .doc("handoff_bad_hash")
      .set({
        userId: ALICE_UID,
        birthdayId: "person_1_2027",
        draftId: "person_1_2027",
        draftRevision: 1,
        bodyHash: "z".repeat(64),
        channel: "whatsapp",
        outcome: "launched",
        atMillis: Date.now(),
        createdAt: now,
        updatedAt: now,
      })
  );

  // Spoofed userId inside owner's collection rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("people")
      .doc("person_spoof")
      .set(basePerson(BOB_UID))
  );

  // Invalid providerType rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("drafts")
      .doc("draft_bad_provider")
      .set({
        userId: ALICE_UID,
        birthdayId: "person_1_2027",
        personId: "person_1",
        body: "Happy birthday!",
        tone: "warm",
        length: "standard",
        status: "draft",
        providerType: "unknown_llm",
        variationIndex: 0,
        revision: 1,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Immutable personId and createdAt on birthday update
  const bdayRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("birthdays")
    .doc("bday_immutable");
  await assertSucceeds(
    bdayRef.set({
      userId: ALICE_UID,
      personId: "person_1",
      cycleYear: 2027,
      date: "2027-05-14",
      status: "upcoming",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bdayRef.update({
      personId: "person_2",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bdayRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user delete denied, owner delete allowed (account deletion support)
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("birthdays")
      .doc("bday_immutable")
      .delete()
  );
  await assertSucceeds(bdayRef.delete());
});

test("Rejects root listing of users collection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
});

