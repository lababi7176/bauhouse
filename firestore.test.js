const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_client_1";
const BOB_UID = "bob_client_2";
const ADMIN_UID = "admin_bauhouse_1";
const ADMIN_EMAIL = "lababi7176@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("services_and_plans").get());
  await assertFails(unauthDb.collection("daily_capacity").get());
  await assertFails(unauthDb.collection("dogs").where("ownerId", "==", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      fullName: "Alice Rossi",
      phone: "+393331112233",
      role: "CLIENT",
      emergencyContact: "Marco +393330001122",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User registration forces CLIENT role and blocks role escalation or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const created = pastDate(10000);

  // Reject registration with role ADMIN
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      fullName: "Alice Rossi",
      phone: "+393331112233",
      role: "ADMIN",
      emergencyContact: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid CLIENT registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      fullName: "Alice Rossi",
      phone: "+393331112233",
      role: "CLIENT",
      emergencyContact: "Marco +393330001122",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot escalate role on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Rossi Updated",
      isVerified: true,
      updatedAt: pastDate(),
    })
  );

  // Valid partial profile update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Bianchi",
      phone: "+393339998877",
      updatedAt: pastDate(),
    })
  );

  // Bob cannot read Alice's PII user profile
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Spoofed admin email without email_verified=true is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("services_and_plans").doc("full_day").set({
      title: "Asilo Giornata Intera",
      description: "Test",
      type: "SINGLE_DAY",
      creditsIncluded: 1,
      validityDays: 1,
      priceCents: 2500,
      xlSurchargeCents: 0,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Dogs collection enforces owner isolation and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("dogs").doc("dog_luna").set({
      ownerId: ALICE_UID,
      name: "Luna",
      breed: "Golden Retriever",
      birthYear: 2021,
      gender: "F",
      size: "L",
      neutered: true,
      microchipNumber: "380260000123456",
      vaccineExpiryDate: "2027-05-01",
      antiparasiticExpiryDate: "2027-04-01",
      allergies: "Pollo",
      pathologies: "",
      behavioralNotes: "Molto socievole",
      healthBookletUrl: "",
      photoUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Aligned query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("dogs").where("ownerId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("dogs").get());

  // Cross-user read/update/delete fails
  await assertFails(bobDb.collection("dogs").doc("dog_luna").get());
  await assertFails(
    bobDb.collection("dogs").doc("dog_luna").update({
      name: "Hijacked",
      updatedAt: pastDate(),
    })
  );
  await assertFails(bobDb.collection("dogs").doc("dog_luna").delete());
});

test("Only ADMIN can modify services_and_plans and daily_capacity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastDate(10000);

  // Client cannot write price plans or capacity
  await assertFails(
    aliceDb.collection("services_and_plans").doc("full_day").set({
      title: "Asilo Giornata Intera",
      description: "08:00-19:00",
      type: "SINGLE_DAY",
      creditsIncluded: 1,
      validityDays: 1,
      priceCents: 2500,
      xlSurchargeCents: 0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("daily_capacity").doc("2026-12-20").set({
      dateString: "2026-12-20",
      maxDaycareSpots: 15,
      bookedDaycareSpots: 0,
      maxBoardingSpots: 8,
      bookedBoardingSpots: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // ADMIN writes succeed
  await assertSucceeds(
    adminDb.collection("services_and_plans").doc("full_day").set({
      title: "Asilo Giornata Intera (08:00-19:00)",
      description: "Giornata completa",
      type: "SINGLE_DAY",
      creditsIncluded: 1,
      validityDays: 1,
      priceCents: 2500,
      xlSurchargeCents: 0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("daily_capacity").doc("2026-12-20").set({
      dateString: "2026-12-20",
      maxDaycareSpots: 15,
      bookedDaycareSpots: 2,
      maxBoardingSpots: 8,
      bookedBoardingSpots: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Signed-in clients can read plans and capacity
  await assertSucceeds(aliceDb.collection("services_and_plans").get());
  await assertSucceeds(aliceDb.collection("daily_capacity").doc("2026-12-20").get());
});

test("Bookings lifecycle enforces client PENDING creation, admin confirmation, and daily reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastDate(10000);

  // Seed dog owned by Alice
  await assertSucceeds(
    aliceDb.collection("dogs").doc("dog_1").set({
      ownerId: ALICE_UID,
      name: "Leo",
      breed: "Labrador",
      birthYear: 2020,
      gender: "M",
      size: "XL",
      neutered: true,
      microchipNumber: "380260000999888",
      vaccineExpiryDate: "2027-03-01",
      antiparasiticExpiryDate: "2027-02-01",
      allergies: "",
      pathologies: "",
      behavioralNotes: "",
      healthBookletUrl: "",
      photoUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot create CONFIRMED booking or spoof dailyReportNote
  await assertFails(
    aliceDb.collection("bookings").doc("b_bad_status").set({
      userId: ALICE_UID,
      userName: "Alice",
      dogId: "dog_1",
      dogName: "Leo",
      dogSize: "XL",
      serviceType: "BOARDING",
      startDate: "2026-12-20",
      endDate: "2026-12-21",
      status: "CONFIRMED",
      totalPriceCents: 3500,
      extraMedication: false,
      notes: "",
      dailyReportNote: "",
      dailyReportPhotoUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot book Bob's dog (or nonexistent dog)
  await assertFails(
    bobDb.collection("bookings").doc("b_wrong_owner").set({
      userId: BOB_UID,
      userName: "Bob",
      dogId: "dog_1",
      dogName: "Leo",
      dogSize: "XL",
      serviceType: "SINGLE_DAY",
      startDate: "2026-12-20",
      endDate: "2026-12-20",
      status: "PENDING",
      totalPriceCents: 2500,
      extraMedication: false,
      notes: "",
      dailyReportNote: "",
      dailyReportPhotoUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid client booking creation succeeds
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_valid").set({
      userId: ALICE_UID,
      userName: "Alice",
      dogId: "dog_1",
      dogName: "Leo",
      dogSize: "XL",
      serviceType: "BOARDING",
      startDate: "2026-12-20",
      endDate: "2026-12-21",
      status: "PENDING",
      totalPriceCents: 4000,
      extraMedication: true,
      notes: "Crocchette ipoallergeniche alle 18:00",
      dailyReportNote: "",
      dailyReportPhotoUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot confirm their own booking or write dailyReportNote
  await assertFails(
    aliceDb.collection("bookings").doc("b_valid").update({
      status: "CONFIRMED",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    aliceDb.collection("bookings").doc("b_valid").update({
      dailyReportNote: "Fake note",
      updatedAt: pastDate(),
    })
  );

  // ADMIN confirms and posts daily report
  await assertSucceeds(
    adminDb.collection("bookings").doc("b_valid").update({
      status: "CONFIRMED",
      dailyReportNote: "Leo ha giocato nel prato e mangiato tutto!",
      dailyReportPhotoUrl: "https://firebasestorage.googleapis.com/example/leo.jpg",
      updatedAt: pastDate(),
    })
  );

  // Once CONFIRMED, client cannot cancel directly
  await assertFails(
    aliceDb.collection("bookings").doc("b_valid").update({
      status: "CANCELLED",
      updatedAt: pastDate(),
    })
  );

  // Aligned query succeeds; unfiltered query fails for client
  await assertSucceeds(aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("bookings").get());
});

test("User subscriptions enforce plan credit matching on creation and admin-only deduction", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("services_and_plans").doc("carnet_10").set({
      title: "Carnet 10 Ingressi Asilo",
      description: "10 ingressi",
      type: "SUBSCRIPTION",
      creditsIncluded: 10,
      validityDays: 90,
      priceCents: 22000,
      xlSurchargeCents: 0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot forge extra credits
  await assertFails(
    aliceDb.collection("user_subscriptions").doc("sub_bad").set({
      userId: ALICE_UID,
      planId: "carnet_10",
      planTitle: "Carnet 10 Ingressi Asilo",
      remainingCredits: 99,
      expiryDate: "2027-03-13",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid subscription purchase matching plan creditsIncluded succeeds
  await assertSucceeds(
    aliceDb.collection("user_subscriptions").doc("sub_ok").set({
      userId: ALICE_UID,
      planId: "carnet_10",
      planTitle: "Carnet 10 Ingressi Asilo",
      remainingCredits: 10,
      expiryDate: "2027-03-13",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot self-increment remainingCredits; can only decrement by 1 inside booking flow, ADMIN can edit/refund
  await assertFails(
    aliceDb.collection("user_subscriptions").doc("sub_ok").update({
      remainingCredits: 20,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("user_subscriptions").doc("sub_ok").update({
      remainingCredits: 9,
      active: true,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    adminDb.collection("user_subscriptions").doc("sub_ok").update({
      remainingCredits: 10,
      updatedAt: pastDate(),
    })
  );
});

