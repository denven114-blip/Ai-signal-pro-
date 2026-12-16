const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_1";
const BOB_UID = "bob_user_2";
const OWNER_UID = "owner_user_0";
const OWNER_EMAIL = "usareelusareel@gmail.com";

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("app_config").doc("global").get());
  await assertFails(unauthDb.collection("announcements").get());
  await assertFails(unauthDb.collection("predictions").where("userId", "==", ALICE_UID).get());
});

test("User profile isolation and privilege-escalation prevention", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid user profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Trader",
      email: "alice@example.com",
      role: "user",
      tier: "FREE",
      blocked: false,
      dailySignalsUsed: 0,
      lastSignalDate: "2026-12-16",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cannot self-promote to owner or PREMIUM or unblock
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "owner",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tier: "PREMIUM",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Spoof",
      email: "spoof@example.com",
      role: "user",
      tier: "FREE",
      blocked: false,
      dailySignalsUsed: 0,
      lastSignalDate: "2026-12-16",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid quota update by owner of profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailySignalsUsed: 1,
      lastSignalDate: "2026-12-16",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular user cannot list all users
  await assertFails(aliceDb.collection("users").get());
});

test("Owner access vs email spoofing test on app_config and users", async () => {
  const spoofedOwnerDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const realOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  const validConfig = {
    appName: "AI Signal Pro",
    tagline: "Neural Market Intelligence",
    logoStyle: "PULSE_CANDLE",
    accentColorHex: "#ED171F",
    compactChartMode: false,
    showRiskBanner: true,
    liveMarketEnabled: true,
    aiPredictionEnabled: true,
    screenAnalyzerEnabled: true,
    screenCaptureEnabled: true,
    accuracyTrackingEnabled: true,
    cryptoProvider: "BINANCE_WITH_KRAKEN_FALLBACK",
    forexProvider: "YAHOO_FINANCE",
    backendProxyUrl: "",
    refreshIntervalSec: 15,
    primaryAiModel: "gemini-4-hydrogen",
    fallbackAiModel: "gemini-3.5-flash-lite",
    thinkingLevel: "LOW",
    minConfidenceThreshold: 55,
    enabledTimeframes: ["1m", "5m", "15m", "1h"],
    freeDailySignalLimit: 15,
    premiumRequiredForVision: false,
    shareUrl: "https://ais-pre-5sjl2a2ihbf56ar2zipxqu-1034516257718.asia-southeast1.run.app",
    updatedAt: past,
  };

  // Unverified email spoof must fail
  await assertFails(spoofedOwnerDb.collection("app_config").doc("global").set(validConfig));

  // Verified owner succeeds
  await assertSucceeds(realOwnerDb.collection("app_config").doc("global").set(validConfig));
  await assertSucceeds(realOwnerDb.collection("users").get());
});

test("Predictions ownership, filtered query, and terminal outcome lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("predictions").doc("pred_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      symbol: "BTC/USDT",
      timeframe: "5m",
      sourceType: "LIVE_MARKET",
      direction: "UP",
      probability: 68,
      confidence: "MEDIUM",
      entryPrice: 96420.5,
      reasons: ["RSI bullish divergence", "EMA 9 > EMA 21"],
      riskWarning: "Probabilistic estimate only. Trading involves capital risk.",
      status: "PENDING",
      actualOutcome: "PENDING",
      actualClosePrice: 0,
      outcomeCorrect: false,
      targetCloseTimeEpochMs: Date.now() + 300000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Scoped query succeeds, unfiltered query fails for regular user
  await assertSucceeds(
    aliceDb.collection("predictions").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("predictions").get());
  await assertFails(bobDb.collection("predictions").doc("pred_1").get());

  // Transition PENDING -> COMPLETED succeeds
  await assertSucceeds(
    aliceDb.collection("predictions").doc("pred_1").update({
      status: "COMPLETED",
      actualOutcome: "UP",
      actualClosePrice: 96510.0,
      outcomeCorrect: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot re-modify COMPLETED prediction as regular user
  await assertFails(
    aliceDb.collection("predictions").doc("pred_1").update({
      status: "COMPLETED",
      actualOutcome: "DOWN",
      actualClosePrice: 96000.0,
      outcomeCorrect: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
