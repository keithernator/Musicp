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

function validConfigPayload(uid, created, updated) {
  return {
    userId: uid,
    motionMode: "KINETIC_BOUNCE",
    textEffectMode: "NEON_GLOW",
    visualizerStyle: "AURORA_RINGS",
    beatBand: "BASS",
    fontChoice: "SPACE_GROTESK",
    palette: "PURE_WHITE",
    fontSizeSp: 28.0,
    beatSensitivity: 1.15,
    motionIntensity: 1.15,
    whiteGlowIntensity: 1.25,
    lyricOffsetMs: 0,
    manualBpmOverride: 0,
    scatterAcrossScreen: true,
    showVisualizer: true,
    stageFocusMode: false,
    loopTrack: true,
    overlayEnabled: false,
    overlayTopOffsetDp: 28.0,
    overlayFontSizeSp: 19.0,
    createdAt: created,
    updatedAt: updated,
  };
}

function validTrackPayload(uid, created, updated) {
  return {
    userId: uid,
    title: "Midnight Signal",
    artist: "LyriPulse",
    album: "Stream Source",
    uriString: "https://example.com/audio/midnight.mp3",
    durationMs: 185000,
    bpm: 124,
    rawLyricsText: "[00:01.00] White glow pulses in the night",
    sourceLabel: "Stream URL",
    builtInOverride: false,
    createdAt: created,
    updatedAt: updated,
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

test("Unauthenticated user: cannot read or write configs or tracks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("configs").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("configs")
      .doc("player_config")
      .set(validConfigPayload(ALICE_UID, ts, ts))
  );

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tracks")
      .doc("stream_1")
      .set(validTrackPayload(ALICE_UID, ts, ts))
  );
});

test("Authenticated owner: valid config create, partial update, and list succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const configRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("configs")
    .doc("player_config");

  await assertSucceeds(configRef.set(validConfigPayload(ALICE_UID, created, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("configs").get());

  await assertSucceeds(
    configRef.update({
      motionMode: "ORBITAL_DRIFT",
      whiteGlowIntensity: 1.75,
      overlayEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    configRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("configs")
      .doc("shadow_config")
      .set({
        ...validConfigPayload(ALICE_UID, created, created),
        isAdmin: true,
      })
  );

  // Reject invalid enum or out-of-range numeric bounds
  await assertFails(
    configRef.update({
      motionMode: "INVALID_MODE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    configRef.update({
      fontSizeSp: 99.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid track create, partial lyrics update, list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const tracksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tracks");

  // Empty collection list must succeed
  await assertSucceeds(tracksCol.get());

  // Create without @DocumentId `id` field
  const trackRef = tracksCol.doc("stream_abc-123");
  await assertSucceeds(trackRef.set(validTrackPayload(ALICE_UID, created, created)));
  await assertSucceeds(tracksCol.get());

  // Partial lyrics & tempo update
  await assertSucceeds(
    trackRef.update({
      bpm: 132,
      rawLyricsText: "[00:01.50] Updated beat-synced lyric line",
      durationMs: 190000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject `@DocumentId` `id` field inside document body
  await assertFails(
    tracksCol.doc("track_with_id").set({
      id: "track_with_id",
      ...validTrackPayload(ALICE_UID, created, created),
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    trackRef.update({
      bpm: 128,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject out-of-range BPM
  await assertFails(
    trackRef.update({
      bpm: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can delete custom track
  await assertSucceeds(trackRef.delete());
});

test("Cross-user isolation: Alice cannot read, list, update, or delete Bob's configs or tracks", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("configs")
      .doc("player_config")
      .set(validConfigPayload(BOB_UID, ts, ts));
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("tracks")
      .doc("bob_track_1")
      .set(validTrackPayload(BOB_UID, ts, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("configs").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("configs").doc("player_config").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("configs")
      .doc("player_config")
      .update({ loopTrack: false, updatedAt: new Date(Date.now() - 1000) })
  );

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tracks").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tracks").doc("bob_track_1").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("tracks")
      .doc("bob_track_1")
      .update({ bpm: 90, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tracks").doc("bob_track_1").delete()
  );

  // Also reject spoofing Bob's userId inside Alice's own subcollection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tracks")
      .doc("spoof_track")
      .set(validTrackPayload(BOB_UID, ts, ts))
  );
});
