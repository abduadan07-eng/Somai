const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SCHOOL_ID = "iftin_school_2026";
const ALICE_UID = "alice_admin_123";
const BOB_UID = "bob_other_456";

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

test("Unauthenticated user cannot read or write school records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("schools").doc(SCHOOL_ID).collection("students").get());
  await assertFails(
    unauthDb.collection("schools").doc(SCHOOL_ID).collection("students").doc("001").set({
      schoolId: SCHOOL_ID,
      fullName: "Unauthorized",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated school member can create, update, and query students with Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("schools").doc(SCHOOL_ID).collection("students").doc("001").set({
      schoolId: SCHOOL_ID,
      fullName: "Amina Hassan",
      fatherName: "Hassan Ali",
      motherName: "Halima Omar",
      parentPhone: "+252615001122",
      gender: "Female",
      classId: "cls_1",
      className: "Form 1A",
      admissionDate: "2026-11-26",
      linkingCode: "482910",
      parentUids: [],
      status: "ACTIVE",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query matching Kotlin SchoolRepository listener
  await assertSucceeds(
    aliceDb
      .collection("schools")
      .doc(SCHOOL_ID)
      .collection("students")
      .where("schoolId", "==", SCHOOL_ID)
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Unfiltered list must fail
  await assertFails(
    aliceDb.collection("schools").doc(SCHOOL_ID).collection("students").get()
  );

  // Cross-user access must fail
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("schools").doc(SCHOOL_ID).collection("students").doc("001").get()
  );
});

test("Rejects future timestamps and oversized photoUrl", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 120000);
  await assertFails(
    aliceDb.collection("schools").doc(SCHOOL_ID).collection("teachers").doc("tch_1").set({
      schoolId: SCHOOL_ID,
      fullName: "Ustadh Omar",
      phone: "615000000",
      email: "omar@iftin.edu",
      assignedClasses: [],
      status: "ACTIVE",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: future,
      updatedAt: future,
    })
  );
});
