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

test("Code Studio apps allow owner CRUD with version history and enforce bounds & isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("code_apps").get()
  );

  // Create Code Studio app (mirrors Kotlin payload without @DocumentId 'id')
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_1").set({
      userId: ALICE_UID,
      title: "Panel Retro",
      description: "Dashboard synthwave",
      htmlCode: "<!DOCTYPE html><html><body><h1>ORBIT</h1></body></html>",
      modelId: "gemini-4-hydrogen",
      modelName: "Gemini 4 Hydrogen",
      aestheticName: "Synthwave",
      versionsJson: "[{\"id\":\"v1\",\"summary\":\"Inicial\"}]",
      createdAtMillis: 1730000000000,
      updatedAtMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_1").update({
      title: "Panel Retro v2",
      htmlCode: "<!DOCTYPE html><html><body><h1>ORBIT v2</h1></body></html>",
      updatedAtMillis: 1730000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_2").set({
      id: "app_2",
      userId: ALICE_UID,
      title: "Bad ID",
      description: "",
      htmlCode: "<html></html>",
      modelId: "gemini-4-hydrogen",
      modelName: "Gemini",
      aestheticName: "",
      versionsJson: "[]",
      createdAtMillis: 1,
      updatedAtMillis: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("code_apps").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("code_apps").doc("app_1").delete()
  );
});

test("Smart memories, global prompt config, customization state & style profiles enforce rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Smart Memory CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("smart_memories").doc("mem_1").set({
      userId: ALICE_UID,
      content: "Prefiere respuestas técnicas directas en Kotlin.",
      category: "PREFERENCE",
      source: "manual",
      importance: 4,
      pinned: true,
      createdAtMillis: 1730000000000,
      updatedAtMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid category fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("smart_memories").doc("mem_bad").set({
      userId: ALICE_UID,
      content: "Invalid category",
      category: "UNKNOWN",
      source: "manual",
      importance: 3,
      pinned: false,
      createdAtMillis: 1,
      updatedAtMillis: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("smart_memories").doc("mem_1").update({
      pinned: false,
      updatedAtMillis: 1730000009000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Smart Memory Config preference
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("smart_memory_config").set({
      userId: ALICE_UID,
      autoMemoryEnabled: true,
      useMemoryInConversations: true,
      globalPromptEnabled: true,
      globalPrompt: "Responde siempre con precisión arquitectónica.",
      applyGlobalPromptToSingulus: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("smart_memory_config").update({
      applyGlobalPromptToSingulus: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unknown preference ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("hacked_pref").set({
      userId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customization State preference
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("customization_state").set({
      userId: ALICE_UID,
      activeProfileId: "preset_4_colours",
      activeProfileJson: "{\"id\":\"preset_4_colours\",\"name\":\"4 Colours\"}",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Custom Style Profile CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("style_profiles").doc("style_1").set({
      userId: ALICE_UID,
      name: "Mi Tema Gel",
      description: "Perfil personalizado",
      profilePayloadJson: "{\"id\":\"style_1\",\"name\":\"Mi Tema Gel\"}",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation on all three
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("smart_memories").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("smart_memory_config").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("style_profiles").get()
  );
});

test("Atelier posters and poster_collections enforce ownership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("poster_collections").doc("col_1").set({
      userId: ALICE_UID,
      name: "Festivales",
      description: "Carteles culturales",
      accentHex: "#FF5500",
      createdAtMillis: 1730000000000,
      updatedAtMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posters").doc("poster_1").set({
      userId: ALICE_UID,
      title: "Noche Synthwave",
      collectionId: "col_1",
      favorite: true,
      activeRevisionId: "rev_1",
      creativeMode: "CULTURAL",
      aestheticSummary: "Vaporwave + Y2K",
      revisionsJson: "[{\"id\":\"rev_1\"}]",
      previewThumbBase64: "",
      createdAtMillis: 1730000000000,
      updatedAtMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posters").doc("poster_1").update({
      favorite: false,
      activeRevisionId: "rev_2",
      updatedAtMillis: 1730000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid creativeMode fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posters").doc("poster_bad").set({
      userId: ALICE_UID,
      title: "Bad Mode",
      collectionId: "",
      favorite: false,
      activeRevisionId: "rev_1",
      creativeMode: "INVALID_MODE",
      aestheticSummary: "Y2K",
      revisionsJson: "[]",
      previewThumbBase64: "",
      createdAtMillis: 1,
      updatedAtMillis: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posters").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("poster_collections").get()
  );
});


test("Code Studio v2 restricts immutable chunks and project heads to the owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const hash = "a".repeat(64);
  const head = alice.collection("users").doc(ALICE_UID).collection("code_apps_v2").doc("app_v2");
  const foreign = bob.collection("users").doc(ALICE_UID).collection("code_apps_v2").doc("app_v2");
  const chunk = head.collection("chunks").doc(hash + "_0");
  await assertSucceeds(chunk.set({ payload: "YWJj" }));
  await assertFails(chunk.set({ payload: "changed" }));
  await assertSucceeds(chunk.set({ payload: "YWJj" }));
  await assertFails(foreign.collection("chunks").doc(hash + "_0").get());
  const data = {
    userId: ALICE_UID, hash, count: 1, deleted: false,
    legacyBase: null, previousToken: null, updatedAt: new Date(Date.now() - 1000),
  };
  await assertSucceeds(head.set(data));
  await assertFails(foreign.get());
  await assertFails(foreign.set(data));
  await assertFails(head.update({ count: 129 }));
  await assertFails(head.delete());
  await assertSucceeds(head.update({
    hash: "", count: 0, deleted: true, previousToken: "v2:" + hash,
  }));
});

test("Atelier gallery requires moderation and isolates ratings", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(alice.collection("atelier_gallery").doc("forged").set({
    owner: ALICE_UID, status: "approved", payload: "{}", createdAt: new Date()
  }));
  await assertFails(unauth.collection("atelier_gallery").where("status", "==", "approved").get());
  await testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().collection("atelier_gallery").doc("approved").set({
      owner: ALICE_UID, status: "approved", payload: "{}"
    });
  });
  await assertSucceeds(bob.collection("atelier_gallery").where("status", "==", "approved").get());
  await assertFails(bob.collection("atelier_gallery").doc("approved").update({ status: "pending" }));
  await assertSucceeds(bob.collection("atelier_gallery").doc("approved").collection("ratings").doc(BOB_UID).set({ stars: 4 }));
  await assertFails(bob.collection("atelier_gallery").doc("approved").collection("ratings").doc(ALICE_UID).set({ stars: 5 }));
  await assertFails(bob.collection("atelier_gallery").doc("approved").collection("ratings").doc(BOB_UID).set({ stars: 6 }));
});
