const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_coordinator_1";
const BOB_UID = "bob_coordinator_2";
const ADMIN_UID = "admin_abhimanyu";
const ADMIN_EMAIL = "imabhimanyupatel@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDonorPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    fullName: "Maya Lin",
    bloodGroup: "O-",
    phone: "+1 555 234 5678",
    city: "Seattle",
    age: 29,
    gender: "Female",
    available: true,
    donationCount: 4,
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated user: cannot read, list, create, or delete donors", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("donors").get()
  );
  await assertFails(unauthDb.collectionGroup("donors").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("donors")
      .doc("donor_1")
      .set(validDonorPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid minimal & full donor create, list, update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceDonors = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("donors");

  await assertSucceeds(aliceDonors.get());

  await assertSucceeds(
    aliceDonors.doc("donor_1").set(validDonorPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDonors.doc("donor_2").set(
      validDonorPayload(ALICE_UID, {
        fullName: "Carlos Mendez",
        bloodGroup: "AB+",
        phone: "+1 555 987 6543",
        alternatePhone: "+1 555 111 2222",
        email: "carlos@example.org",
        city: "Portland",
        address: "742 Evergreen Terrace",
        age: 35,
        gender: "Male",
        available: false,
        lastDonationDate: "2026-10-15",
        donationCount: 12,
        notes: "Prefers evening calls",
      })
    )
  );

  await assertSucceeds(aliceDonors.get());

  await assertSucceeds(
    aliceDonors.doc("donor_1").update({
      available: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDonors.doc("donor_1").update({
      donationCount: 5,
      lastDonationDate: "2026-12-02",
      available: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDonors.doc("donor_1").update({
      phone: "+1 555 234 9999",
      city: "Bellevue",
      notes: "Available weekends",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(aliceDonors.doc("donor_2").delete());
});

test("Cross-user isolation: non-admin Bob cannot read, list, collectionGroup-query, update, or delete Alice's donors", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("donors")
      .doc("alice_donor")
      .set(validDonorPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const aliceDonorsAsBob = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("donors");

  await assertFails(bobDb.collectionGroup("donors").get());
  await assertFails(aliceDonorsAsBob.get());
  await assertFails(aliceDonorsAsBob.doc("alice_donor").get());
  await assertFails(
    aliceDonorsAsBob
      .doc("bob_inject")
      .set(validDonorPayload(BOB_UID))
  );
  await assertFails(
    aliceDonorsAsBob.doc("alice_donor").update({
      phone: "+1 555 000 0000",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDonorsAsBob.doc("alice_donor").delete());
});

test("Verified admin (imabhimanyupatel@gmail.com): has collectionGroup & cross-user management authority; unverified spoof fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("donors")
      .doc("bob_donor")
      .set(validDonorPayload(BOB_UID));
  });

  // Email spoofing test: matching email with email_verified: false MUST fail
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdminDb.collectionGroup("donors").get());
  await assertFails(
    spoofedAdminDb.collection("users").doc(BOB_UID).collection("donors").doc("bob_donor").get()
  );

  // Verified admin succeeds across collectionGroup and cross-user operations
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDonorsAsAdmin = adminDb
    .collection("users")
    .doc(BOB_UID)
    .collection("donors");

  await assertSucceeds(adminDb.collectionGroup("donors").get());
  await assertSucceeds(bobDonorsAsAdmin.doc("bob_donor").get());
  await assertSucceeds(
    bobDonorsAsAdmin.doc("bob_donor").update({
      available: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(bobDonorsAsAdmin.doc("bob_donor").delete());
});

test("Schema & integrity enforcement: rejects ghost fields, invalid blood group/age, immutable mutations, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceDonors = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("donors");

  await assertSucceeds(
    aliceDonors.doc("donor_valid").set(validDonorPayload(ALICE_UID))
  );

  await assertFails(
    aliceDonors.doc("donor_bad_id").set(
      validDonorPayload(ALICE_UID, { id: "donor_bad_id" })
    )
  );
  await assertFails(
    aliceDonors.doc("donor_ghost").set(
      validDonorPayload(ALICE_UID, { isAdmin: true })
    )
  );
  await assertFails(
    aliceDonors.doc("donor_bad_bg").set(
      validDonorPayload(ALICE_UID, { bloodGroup: "X+" })
    )
  );
  await assertFails(
    aliceDonors.doc("donor_young").set(
      validDonorPayload(ALICE_UID, { age: 16 })
    )
  );
  await assertFails(
    aliceDonors.doc("donor_future").set(
      validDonorPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );
  await assertFails(
    aliceDonors.doc("donor_valid").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDonors.doc("donor_valid").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDonors.doc("bad id!").set(validDonorPayload(ALICE_UID))
  );
});
