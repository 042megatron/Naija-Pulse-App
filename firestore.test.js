const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validArticlePayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "CBN Holds Interest Rate Steady Amid Cooling Inflation",
    summary: "Nigeria's central bank maintained its benchmark monetary policy rate at its latest meeting in Abuja.",
    url: "https://www.channelstv.com/example-story",
    sourceId: "channels_tv",
    sourceName: "Channels TV",
    region: "NIGERIA",
    category: "ECONOMY",
    publishedAtMs: Date.now() - 60000,
    readingMinutes: 3,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Ada Obi",
    email: "ada@example.com",
    watchKeywords: ["CBN", "Naira", "Lagos"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write profiles or savedArticles", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("savedArticles").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("savedArticles").doc("art_1").set(validArticlePayload(ALICE_UID))
  );
});

test("User profile: owner create, partial update, immutable guards, shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Cannot list all users
  await assertFails(aliceDb.collection("users").get());

  // Partial keyword update succeeds
  await assertSucceeds(
    profileRef.update({
      watchKeywords: ["CBN", "Dangote", "AI"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow/unexpected field fails
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { isAdmin: true }))
  );

  // Future timestamp fails
  await assertFails(
    profileRef.update({
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Saved articles: owner CRUD, list query, cross-user denial, validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const artRef = aliceDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("a1b2c3d4");

  // Create valid article (no @DocumentId `id` inside map)
  await assertSucceeds(artRef.set(validArticlePayload(ALICE_UID)));

  // List own savedArticles subcollection succeeds (empty or populated)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("savedArticles").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("savedArticles").get());

  // Partial update of AI summary succeeds
  await assertSucceeds(
    artRef.update({
      aiSummary: "• CBN held rates steady.\n• Inflation showed signs of moderating.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("a1b2c3d4").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedArticles").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("a1b2c3d4").delete()
  );

  // Reject `@DocumentId` field `id` in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("art_with_id").set(
      validArticlePayload(ALICE_UID, { id: "art_with_id" })
    )
  );

  // Reject invalid URL scheme
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("bad_url").set(
      validArticlePayload(ALICE_UID, { url: "javascript:alert(1)" })
    )
  );

  // Reject invalid region enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedArticles").doc("bad_region").set(
      validArticlePayload(ALICE_UID, { region: "MARS" })
    )
  );

  // Owner delete succeeds
  await assertSucceeds(artRef.delete());
});
