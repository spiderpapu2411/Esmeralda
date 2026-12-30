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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function sampleProject(uid = ALICE_UID, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    title: "Región Esmeralda",
    description: "Mi primera aventura pixel art",
    startMapId: "map_town",
    startX: 5,
    startY: 5,
    schemaVersion: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleMap(uid = ALICE_UID, projectId = "proj_1", ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    projectId,
    name: "Villa Brotal",
    width: 16,
    height: 12,
    theme: "emerald",
    tilesCsv: "0,0,1,2,0,0,3,4",
    portals: [{ fromX: 4, fromY: 1, targetMapId: "map_route", targetX: 4, targetY: 10 }],
    encounters: [{ creatureId: "cr_1", minLevel: 2, maxLevel: 5, weight: 60 }],
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleCreature(uid = ALICE_UID, projectId = "proj_1", ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    projectId,
    name: "Brotasaurio",
    elementType: "grass",
    hp: 45,
    attack: 49,
    defense: 49,
    speed: 45,
    moves: [
      { name: "Hoja Rápida", elementType: "grass", power: 40, accuracy: 95, pp: 15 },
      { name: "Placaje", elementType: "normal", power: 35, accuracy: 100, pp: 25 },
    ],
    silhouetteId: 0,
    accentColorHex: "#10B981",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleTrainer(uid = ALICE_UID, projectId = "proj_1", ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    projectId,
    name: "Rival Leo",
    role: "trainer",
    mapId: "map_route",
    posX: 8,
    posY: 6,
    facing: "down",
    spriteStyle: 1,
    dialogIntro: "¡A luchar!",
    dialogAfter: "¡Bien jugado!",
    party: [{ creatureId: "cr_2", level: 4 }],
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleSave(uid = ALICE_UID, projectId = "proj_1", ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    projectId,
    slotName: "Partida 1",
    currentMapId: "map_town",
    playerX: 5,
    playerY: 5,
    facing: "down",
    party: [
      {
        creatureId: "cr_1",
        nickname: "Brotasaurio",
        level: 5,
        xp: 12,
        currentHp: 22,
        maxHp: 22,
      },
    ],
    defeatedTrainerIds: [],
    potions: 5,
    spheres: 10,
    badges: 0,
    playSeconds: 120,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleAsset(uid = ALICE_UID, projectId = "proj_1", ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    projectId,
    category: "tile",
    label: "Árbol",
    spriteBase64: "iVBORw0KGgo=",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write projects", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/projects/proj_1`).set(sampleProject())
  );
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/projects/proj_1`).set(sampleProject(BOB_UID));
    await db.doc(`users/${BOB_UID}/projects/proj_1/maps/map_1`).set(sampleMap(BOB_UID));
    await db.doc(`users/${BOB_UID}/projects/proj_1/creatures/cr_1`).set(sampleCreature(BOB_UID));
    await db.doc(`users/${BOB_UID}/projects/proj_1/trainers/tr_1`).set(sampleTrainer(BOB_UID));
    await db.doc(`users/${BOB_UID}/projects/proj_1/saves/save_1`).set(sampleSave(BOB_UID));
    await db.doc(`users/${BOB_UID}/projects/proj_1/assets/tile_4`).set(sampleAsset(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1/maps/map_1`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1/creatures/cr_1`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1/trainers/tr_1`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1/saves/save_1`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1/assets/tile_4`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/projects/proj_1`).delete());
});

test("Owner can list empty subcollections, create, update, and delete all entities", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = `users/${ALICE_UID}/projects/proj_1`;

  // Empty list queries succeed
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/projects`).get());
  await assertSucceeds(alice.collection(`${base}/maps`).get());
  await assertSucceeds(alice.collection(`${base}/creatures`).get());
  await assertSucceeds(alice.collection(`${base}/trainers`).get());
  await assertSucceeds(alice.collection(`${base}/saves`).get());
  await assertSucceeds(alice.collection(`${base}/assets`).get());

  // Create & partial update project
  await assertSucceeds(alice.doc(base).set(sampleProject()));
  await assertSucceeds(
    alice.doc(base).update({ title: "Región Esmeralda v2", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertSucceeds(
    alice.doc(base).update({
      playerName: "Valeria",
      playerStyleId: 2,
      playerSpriteDownBase64: "iVBORw0KGgo=",
      playerSpriteUpBase64: null,
      playerSpriteSideBase64: null,
      transitionStyle: "sunflash",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    alice.doc(base).update({
      transitionStyle: "invalid_fx",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    alice.doc(base).update({
      playerStyleId: 9,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Reject ghost field / @DocumentId field / immutable createdAt mutation / future timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}/projects/proj_bad`).set({ ...sampleProject(), id: "proj_bad" })
  );
  await assertFails(
    alice.doc(base).update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/projects/proj_future`).set(
      sampleProject(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
  await assertFails(
    alice.doc(base).update({ isAdmin: true, updatedAt: new Date(Date.now() - 500) })
  );

  // Create & update map including custom biome and 64x48 size
  await assertSucceeds(alice.doc(`${base}/maps/map_town`).set(sampleMap()));
  await assertSucceeds(
    alice.doc(`${base}/maps/map_town`).update({ tilesCsv: "1,1,1,1", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertSucceeds(
    alice.doc(`${base}/maps/map_custom`).set({
      ...sampleMap(),
      width: 64,
      height: 48,
      theme: "custom",
      customThemeName: "Reino Cristal",
      customGroundHex: "#6D28D9",
    })
  );
  await assertFails(
    alice.doc(`${base}/maps/map_bad`).set({ ...sampleMap(), theme: "invalid_biome" })
  );

  // Create & update creature with optional Base64 sprites and new elemental types
  await assertSucceeds(alice.doc(`${base}/creatures/cr_1`).set(sampleCreature()));
  await assertSucceeds(
    alice.doc(`${base}/creatures/cr_ice`).set({ ...sampleCreature(), name: "Glacio", elementType: "ice" })
  );
  await assertSucceeds(
    alice.doc(`${base}/creatures/cr_fairy`).set({ ...sampleCreature(), name: "HadaLuz", elementType: "fairy" })
  );
  await assertSucceeds(
    alice.doc(`${base}/creatures/cr_1`).update({
      frontSpriteBase64: "iVBORw0KGgo=",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.doc(`${base}/creatures/cr_1`).update({
      hp: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create & update trainer
  await assertSucceeds(alice.doc(`${base}/trainers/tr_1`).set(sampleTrainer()));
  await assertSucceeds(
    alice.doc(`${base}/trainers/tr_1`).update({
      dialogIntro: "¡Prepárate!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create & update save slot
  await assertSucceeds(alice.doc(`${base}/saves/save_1`).set(sampleSave()));
  await assertSucceeds(
    alice.doc(`${base}/saves/save_1`).update({
      playerX: 6,
      playerY: 7,
      defeatedTrainerIds: ["tr_1"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create, update, reject invalid, and delete editable sprite asset
  await assertSucceeds(alice.doc(`${base}/assets/tile_4`).set(sampleAsset()));
  await assertSucceeds(
    alice.doc(`${base}/assets/custom_tile_0`).set({
      ...sampleAsset(),
      category: "custom_tile",
      label: "Estatua",
      walkable: false,
    })
  );
  await assertSucceeds(
    alice.doc(`${base}/assets/player_throw_1`).set({
      ...sampleAsset(),
      category: "anim",
      label: "Lanzar 1",
    })
  );
  await assertSucceeds(
    alice.doc(`${base}/creatures/cr_1`).update({
      followSpriteBase64: "iVBORw0KGgo=",
      followWalkSpriteBase64: "iVBORw0KGgo=",
      updatedAt: new Date(Date.now() - 950),
    })
  );
  await assertSucceeds(
    alice.doc(`${base}/assets/tile_4`).update({
      spriteBase64: "iVBORw0KGgoAAAANSUhEUg==",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    alice.doc(`${base}/assets/bad_cat`).set({ ...sampleAsset(), category: "sound" })
  );
  await assertSucceeds(alice.doc(`${base}/assets/tile_4`).delete());
});
