const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const ADMIN_UID = "admin_mustafa";
const ADMIN_EMAIL = "mustafazaid8936@gmail.com";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function validUserProfile(uid) {
  const now = pastDate(5000);
  return {
    userId: uid,
    fullName: "Aarav Sharma",
    phoneNumber: "9876543210",
    phoneVerified: true,
    email: "aarav@example.com",
    defaultAddress: "Flat 302, Brigade Courtyard, Yeshwanthpur, Bangalore",
    serviceArea: "Yeshwanthpur, Bangalore, India",
    role: "customer",
    createdAt: now,
    updatedAt: now,
  };
}

function validBooking(customerId) {
  const now = pastDate(5000);
  return {
    bookingCode: "GL-4821",
    customerId,
    customerName: "Aarav Sharma",
    customerPhone: "9876543210",
    serviceId: "home_cleaning",
    serviceName: "Home Cleaning",
    priceInr: 1499,
    scheduledDate: "15 Dec 2026",
    scheduledTime: "10:00 AM - 12:00 PM",
    address: "Flat 302, Brigade Courtyard, Yeshwanthpur",
    serviceArea: "Yeshwanthpur, Bangalore, India",
    notes: "Please bring eco-friendly disinfectant",
    status: "pending",
    paymentStatus: "unpaid",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(
    unauthDb.collection("bookings").doc("b1").set(validBooking(ALICE_UID))
  );
});

test("User profile: owner create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "partner",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read or modify Alice's PII profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Filtered query by userId succeeds; unfiltered fails for non-admin
  await assertSucceeds(
    aliceDb.collection("users").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("users").get());
});

test("Booking lifecycle: create -> accept -> start -> complete -> pay after completion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create valid booking
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_101").set(validBooking(ALICE_UID))
  );

  // Reject payment before completion
  await assertFails(
    aliceDb.collection("bookings").doc("b_101").update({
      paymentStatus: "paid",
      paymentMethod: "upi",
      updatedAt: pastDate(1000),
    })
  );

  // Reject skipping straight to completed from pending
  await assertFails(
    aliceDb.collection("bookings").doc("b_101").update({
      status: "completed",
      updatedAt: pastDate(1000),
    })
  );

  // Partner accepts pending booking
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_101").update({
      status: "accepted",
      partnerId: ALICE_UID,
      partnerName: "Galilo Pro Partner",
      updatedAt: pastDate(1000),
    })
  );

  // Partner starts & completes booking
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_101").update({
      status: "in_progress",
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_101").update({
      status: "completed",
      updatedAt: pastDate(800),
    })
  );

  // Customer pays AFTER completion
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_101").update({
      paymentStatus: "paid",
      paymentMethod: "upi",
      updatedAt: pastDate(700),
    })
  );

  // Terminal state lock: cannot modify paid+completed booking as customer
  await assertFails(
    aliceDb.collection("bookings").doc("b_101").update({
      status: "cancelled",
      updatedAt: pastDate(600),
    })
  );

  // Bob cannot read Alice's booking or run unfiltered list query
  await assertFails(bobDb.collection("bookings").doc("b_101").get());
  await assertFails(bobDb.collection("bookings").get());
  await assertSucceeds(
    aliceDb.collection("bookings").where("customerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("bookings").where("partnerId", "==", ALICE_UID).get()
  );
});

test("Admin email spoofing blocked; verified admin can list all bookings & users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("bookings").doc("b_201").set(validBooking(ALICE_UID))
  );

  // Unverified admin email spoof MUST fail
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofDb.collection("bookings").get());
  await assertFails(spoofDb.collection("users").get());

  // Verified admin succeeds
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(adminDb.collection("bookings").get());
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("bookings").doc("b_201").update({
      partnerId: "partner_yeshwanthpur_1",
      partnerName: "Ramesh K.",
      status: "accepted",
      updatedAt: pastDate(500),
    })
  );
});
