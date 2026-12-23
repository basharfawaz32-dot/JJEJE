const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DB_ID = "ai-studio-android-b62e26fe-5943-4ff3-947f-62c6db224f2a";
const ALICE = "alice_uid_01";
const BOB = "bob_uid_02";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function nowPast() {
  return new Date(Date.now() - 1000);
}

test("public_leaderboard: guest can read, cannot write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const guestDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.doc(`public_leaderboard/${ALICE}`).set({
      userId: ALICE,
      displayName: "بشار",
      level: 5,
      xp: 120,
      wins: 10,
      eliminations: 45,
      tagCardId: "card_broadcast",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );

  await assertSucceeds(guestDb.doc(`public_leaderboard/${ALICE}`).get());
  await assertSucceeds(guestDb.collection("public_leaderboard").limit(50).get());
  await assertFails(guestDb.collection("public_leaderboard").get());

  await assertFails(
    guestDb.doc(`public_leaderboard/guest_fake`).set({
      userId: "guest_fake",
      displayName: "مخترق",
      level: 99,
      xp: 0,
      wins: 999,
      eliminations: 999,
      tagCardId: "card_broadcast",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("public_leaderboard: bob cannot tamper with alice entry or inject ghost field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    aliceDb.doc(`public_leaderboard/${ALICE}`).set({
      userId: ALICE,
      displayName: "بشار",
      level: 5,
      xp: 120,
      wins: 10,
      eliminations: 45,
      tagCardId: "card_broadcast",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );

  await assertFails(
    bobDb.doc(`public_leaderboard/${ALICE}`).update({ wins: 0, updatedAt: nowPast() })
  );

  await assertFails(
    aliceDb.doc(`public_leaderboard/${ALICE}`).update({
      wins: 11,
      isAdmin: true,
      updatedAt: nowPast(),
    })
  );
});

test("users profile and friends: strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}`).set({
      userId: ALICE,
      displayName: "بشار",
      friendCode: "AB12CD",
      level: 5,
      xp: 10,
      wins: 4,
      eliminations: 20,
      unlockedBlastersCount: 5,
      tagCardId: "card_broadcast",
      photoUrl: "https://lh3.googleusercontent.com/a/avatar",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE}`).get());

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/friends/${BOB}`).set({
      friendUid: BOB,
      displayName: "خالد",
      friendCode: "PUBLIC",
      level: 3,
      wins: 2,
      createdAt: nowPast(),
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE}/friends`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE}/friends`).get());
});

test("friend_codes: lookup allowed for signed-in users, list denied, unauth denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const guestDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.doc("friend_codes/AB12CD").set({
      userId: ALICE,
      displayName: "بشار",
      level: 5,
      wins: 10,
      createdAt: nowPast(),
    })
  );

  await assertSucceeds(bobDb.doc("friend_codes/AB12CD").get());
  await assertFails(guestDb.doc("friend_codes/AB12CD").get());
  await assertFails(bobDb.collection("friend_codes").get());
  await assertFails(
    bobDb.doc("friend_codes/AB12CD").update({ wins: 999 })
  );
});

test("input validation: reject HTML/control chars in displayName and non-https photoUrl", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertFails(
    aliceDb.doc(`public_leaderboard/${ALICE}`).set({
      userId: ALICE,
      displayName: "<script>alert(1)</script>",
      level: 1,
      xp: 0,
      wins: 0,
      eliminations: 0,
      tagCardId: "card_broadcast",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE}`).set({
      userId: ALICE,
      displayName: "بشار",
      friendCode: "AB12CD",
      level: 1,
      xp: 0,
      wins: 0,
      eliminations: 0,
      unlockedBlastersCount: 2,
      tagCardId: "card_broadcast",
      photoUrl: "javascript:alert(1)",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("future timestamp rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertFails(
    aliceDb.doc(`public_leaderboard/${ALICE}`).set({
      userId: ALICE,
      displayName: "بشار",
      level: 1,
      xp: 0,
      wins: 0,
      eliminations: 0,
      tagCardId: "card_broadcast",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: nowPast(),
    })
  );
});
