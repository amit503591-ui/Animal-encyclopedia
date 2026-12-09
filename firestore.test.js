const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_researcher";
const BOB_UID = "bob_ornithologist";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validExpeditionPayload(uid, ts) {
  return {
    userId: uid,
    speciesName: "Snow Leopard",
    scientificName: "Panthera uncia",
    category: "Mammal",
    conservationStatus: "VU",
    notes: "Spotted along rocky alpine ridge at dawn.",
    latitude: 34.1526,
    longitude: 77.5771,
    locationName: "Hemis National Park, Ladakh",
    hasPhoto: true,
    hasVoiceMemo: true,
    voiceDurationSec: 42,
    localPhotoPath: "/data/user/0/app/files/expedition_media/photo_1.jpg",
    localAudioPath: "/data/user/0/app/files/expedition_media/memo_1.m4a",
    capturedAtMillis: Date.now() - 5000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSightingPayload(uid, ts, visibility = "public") {
  return {
    authorId: uid,
    authorName: "Dr. Alice",
    speciesName: "Resplendent Quetzal",
    scientificName: "Pharomachrus mocinno",
    region: "Monteverde Cloud Forest",
    category: "Bird",
    conservationStatus: "NT",
    rareAlert: true,
    description: "Male with long tail coverts feeding on wild avocado.",
    expertTip: "Listen for the soft two-note whistle near aguacatillo trees.",
    visibility,
    verificationsCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expedition_logs").get()
  );
  await assertFails(
    unauthDb.collection("community_sightings").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("community_sightings").doc("post_1").set(validSightingPayload(ALICE_UID, ts))
  );
});

test("User expedition logs: owner create/update/list succeed; cross-user & shadow keys fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  // Create valid log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_1")
      .set(validExpeditionPayload(ALICE_UID, ts))
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").get()
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_1")
      .update({
        notes: "Updated sighting notes with elevation 4200m.",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Shadow key / @DocumentId 'id' injection fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_2")
      .set({ ...validExpeditionPayload(ALICE_UID, ts), id: "log_2" })
  );

  // Tampered future timestamp fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_future")
      .set(validExpeditionPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_1")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user read/list/write/delete fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expedition_logs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expedition_logs").doc("log_1").delete()
  );
});

test("Community sightings: filtered public query succeeds; unfiltered query & spoofing fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  // Alice creates a public sighting
  await assertSucceeds(
    aliceDb.collection("community_sightings").doc("post_pub").set(validSightingPayload(ALICE_UID, ts, "public"))
  );

  // Alice creates a private draft sighting
  await assertSucceeds(
    aliceDb.collection("community_sightings").doc("post_priv").set(validSightingPayload(ALICE_UID, ts, "private"))
  );

  // Bob can query public sightings (matches Kotlin repository query)
  await assertSucceeds(
    bobDb.collection("community_sightings").where("visibility", "==", "public").get()
  );

  // Unfiltered query on community_sightings fails
  await assertFails(bobDb.collection("community_sightings").get());

  // Bob cannot read Alice's private post
  await assertFails(bobDb.collection("community_sightings").doc("post_priv").get());

  // Bob can verify Alice's public post (+1 only)
  await assertSucceeds(
    bobDb.collection("community_sightings").doc("post_pub").update({
      verificationsCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot jump verificationsCount by +5 or edit description
  await assertFails(
    bobDb.collection("community_sightings").doc("post_pub").update({
      verificationsCount: 6,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("community_sightings").doc("post_pub").update({
      description: "Hijacked post",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can post an expert tip on Alice's public sighting
  await assertSucceeds(
    bobDb.collection("community_sightings").doc("post_pub").collection("tips").doc("tip_1").set({
      postId: "post_pub",
      authorId: BOB_UID,
      authorName: "Bob",
      tipText: "Look for the white undertail coverts to confirm breeding male.",
      visibility: "public",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Querying public tips succeeds
  await assertSucceeds(
    aliceDb.collection("community_sightings").doc("post_pub").collection("tips")
      .where("visibility", "==", "public").get()
  );

  // Bob cannot post a tip on a non-existent or private sighting
  await assertFails(
    bobDb.collection("community_sightings").doc("post_priv").collection("tips").doc("tip_bad").set({
      postId: "post_priv",
      authorId: BOB_UID,
      authorName: "Bob",
      tipText: "Sneaky comment",
      visibility: "public",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});
