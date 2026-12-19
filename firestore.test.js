const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_studio_1";
const BOB_UID = "bob_studio_2";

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

test("Unauthenticated users cannot read or write studio collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    unauth.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set({
      userId: ALICE_UID,
      title: "Hijack",
      aspectRatio: "16:9",
      resolution: "1080p",
      fps: 24,
      style: "2D Cel",
      language: "English",
      durationSec: 30,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, partially update, and delete StudioProject", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const projectRef = alice.collection(`users/${ALICE_UID}/projects`).doc("proj_1");

  await assertSucceeds(
    projectRef.set({
      userId: ALICE_UID,
      title: "Bonsai Hero Short",
      description: "First animated episode",
      aspectRatio: "16:9",
      resolution: "1080p",
      fps: 24,
      style: "2D Cel",
      language: "Bengali",
      durationSec: 30,
      negativePrompt: "blurry, watermark",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.collection(`users/${ALICE_UID}/projects`).get());

  await assertSucceeds(
    projectRef.update({
      title: "Bonsai Hero Ep 1",
      fps: 30,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    projectRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    alice.collection(`users/${ALICE_UID}/projects`).doc("proj_bad").set({
      id: "proj_bad",
      userId: ALICE_UID,
      title: "Bad Project",
      aspectRatio: "16:9",
      resolution: "1080p",
      fps: 24,
      style: "2D Cel",
      language: "English",
      durationSec: 10,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection(`users/${ALICE_UID}/projects`).doc("proj_future").set({
      userId: ALICE_UID,
      title: "Future",
      aspectRatio: "16:9",
      resolution: "1080p",
      fps: 24,
      style: "2D Cel",
      language: "English",
      durationSec: 10,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(projectRef.delete());
});

test("Cross-user access to projects, characters, scenes, frames, clips, providers is denied", async () => {
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/characters`).doc("char_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      name: "Kiki",
      prompt: "Cute cartoon explorer",
      style: "2D Cel",
      expressions: ["Happy", "Surprised"],
      views: ["Front", "Side", "Back"],
      bodyParts: ["Head", "Torso", "Arms", "Legs"],
      rigBonesJson: "[]",
      colorHex: "#8B5CF6",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bob.collection(`users/${ALICE_UID}/characters`).get());
  await assertFails(bob.collection(`users/${ALICE_UID}/characters`).doc("char_1").get());
  await assertFails(bob.collection(`users/${ALICE_UID}/characters`).doc("char_1").update({ name: "Stolen", updatedAt: now }));
  await assertFails(bob.collection(`users/${ALICE_UID}/frames`).doc("f_1").set({
    userId: BOB_UID,
    projectId: "proj_1",
    frameIndex: 0,
    strokesJson: "[]",
    keyframe: true,
    updatedAt: now,
  }));
});

test("Owner can write scenes, frames, timeline clips, and provider metadata matching Kotlin payloads", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/scenes`).doc("scene_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      orderIndex: 0,
      title: "Opening Sunrise",
      prompt: "Wide animated village sunrise",
      dialogue: "নমস্কার বন্ধুরা!",
      cameraDirection: "Slow pan right",
      characterAction: "Waves at camera",
      actionPreset: "WAVE",
      durationSec: 4.5,
      transition: "Crossfade",
      blendMode: "Normal",
      parallaxDepth: 0.6,
      filterPreset: "None",
      keyframesJson: "[]",
      visemesJson: "[]",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/frames`).doc("frame_0").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      frameIndex: 0,
      strokesJson: "[]",
      layerMetaJson: "[]",
      keyframe: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/clips`).doc("clip_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      trackType: "DIALOGUE",
      label: "Hero Intro Voice",
      startSec: 0,
      durationSec: 3.5,
      locked: false,
      muted: false,
      volume: 1.0,
      colorHex: "#F472B6",
      transcript: "Hello studio",
      voiceLanguage: "English",
      effectPreset: "None",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/providers`).doc("video_runway").set({
      userId: ALICE_UID,
      category: "VIDEO",
      providerName: "Custom Video API",
      endpointUrl: "https://api.example.com/v1/video",
      modelName: "gen-3",
      status: "REQUIRES_KEY",
      lastCheckedNote: "API key not configured",
      updatedAt: now,
    })
  );

  // Reject storing disallowed secret key field in Firestore
  await assertFails(
    alice.collection(`users/${ALICE_UID}/providers`).doc("video_bad").set({
      userId: ALICE_UID,
      category: "VIDEO",
      providerName: "Bad Provider",
      apiKey: "sk-secret",
      status: "CONNECTED",
      updatedAt: now,
    })
  );
});
