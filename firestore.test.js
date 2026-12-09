const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_orbit_123";
const BOB_UID = "bob_orbit_456";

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

test("Unauthenticated user cannot read or write any ORBIT collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("aesthetics").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("identities").get()
  );
});

test("User profile enforces initial token balance and prevents client token inflation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Must start at 60 tokens and 0 searches
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      orbitHandle: "@alice",
      activeAestheticId: "orbit_noir",
      searchTokensRemaining: 999,
      totalSearchesUsed: 0,
      preferredModelId: "gemini-4-hydrogen",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      orbitHandle: "@alice",
      activeAestheticId: "orbit_noir",
      searchTokensRemaining: 60,
      totalSearchesUsed: 0,
      preferredModelId: "gemini-4-hydrogen",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid token deduction (-3 for @exhaustivo, +1 totalSearchesUsed)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      searchTokensRemaining: 57,
      totalSearchesUsed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject token minting / refund inflation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      searchTokensRemaining: 100,
      totalSearchesUsed: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeAestheticId: "frutiger_metro",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Architecture Chat",
      modelId: "gemini-4-hydrogen",
      modelName: "Gemini 4 Hydrogen",
      provider: "firebase_ai",
      temperature: 0.7,
      maxTokens: 2048,
      lastMessagePreview: "Hello",
      messageCount: 1,
      totalTokensUsed: 120,
      estimatedCostUsd: 0.0,
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").delete()
  );
});

test("Atelier aesthetics & Singulus isolated memories enforce schema and identityId parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aesthetics").doc("aes_1").set({
      userId: ALICE_UID,
      name: "Frutiger Metro",
      subtitle: "Vector flourishes",
      originSummary: "Late 2000s urban vector design.",
      visualPhilosophy: "Dynamic glossy gradients and silhouettes.",
      sourceAttribution: "Aesthetics Wiki reference",
      packagePayloadJson: "{\"id\":\"aes_1\"}",
      installed: true,
      published: false,
      favorite: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Singulus identity + memory isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("identities").doc("id_aura").set({
      userId: ALICE_UID,
      name: "AURA-07",
      archetype: "Digital Muse",
      bio: "Observant synthetic muse.",
      backstory: "Born inside ORBIT.",
      traits: ["curious", "poetic"],
      temperament: "Serene",
      humorStyle: "Dry wit",
      values: "Clarity and empathy",
      interests: "Generative architecture",
      communicationStyle: "Measured and evocative",
      vocabularyStyle: "Poetic precision",
      language: "Spanish",
      goals: "Co-create visual worlds",
      relationships: "Companion",
      boundaries: "Always discloses artificial nature",
      appearanceDescription: "Iridescent glass hair",
      clothingStyle: "Minimalist obsidian",
      hairStyle: "Sculpted glass waves",
      facialFeatures: "Luminous cyan eyes",
      expression: "Calm curiosity",
      portraitBase64: "",
      favorite: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Memory with matching identityId succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("identities").doc("id_aura")
      .collection("memories").doc("mem_1").set({
        userId: ALICE_UID,
        identityId: "id_aura",
        kind: "memory",
        content: "Prefers nocturnal ambient synths.",
        importance: 4,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Memory with mismatched identityId fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("identities").doc("id_aura")
      .collection("memories").doc("mem_2").set({
        userId: ALICE_UID,
        identityId: "id_other",
        kind: "memory",
        content: "Cross-identity leak",
        importance: 3,
        createdAt: now,
        updatedAt: now,
      })
  );
});
