const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_ALICE = "alice_uid_123";
const STUDENT_BOB = "bob_uid_456";
const TEACHER_UID = "teacher_uid_789";
const TEACHER_EMAIL = "aminoreus90@gmail.com";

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

function validStudentPayload(uid, firstName = "أحمد", lastName = "بن علي", className = "3A") {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    firstName,
    lastName,
    className,
    accessCode: "AHM4821AL",
    createdAt: past,
    updatedAt: past,
  };
}

function validDrawingPayload(uid, studentName = "أحمد بن علي", className = "3A") {
  const past = new Date(Date.now() - 1000);
  return {
    userId: uid,
    studentName,
    className,
    title: "منظر طبيعي",
    imageBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk",
    status: "pending",
    createdAt: past,
    updatedAt: past,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("students").doc(STUDENT_ALICE).get());
  await assertFails(unauthDb.collection("students").get());
  await assertFails(unauthDb.collection("drawings").get());
  await assertFails(
    unauthDb.collection("students").doc(STUDENT_ALICE).set(validStudentPayload(STUDENT_ALICE))
  );
});

test("Student registration & profile isolation: owner succeeds, cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_BOB).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("students").doc(STUDENT_ALICE).set(validStudentPayload(STUDENT_ALICE))
  );

  // Cannot create profile under another UID
  await assertFails(
    bobDb.collection("students").doc(STUDENT_ALICE).set(validStudentPayload(STUDENT_ALICE))
  );

  // Ghost field rejected (Shadow Update / Create Test)
  await assertFails(
    bobDb.collection("students").doc(STUDENT_BOB).set({
      ...validStudentPayload(STUDENT_BOB),
      isAdmin: true,
    })
  );

  // @DocumentId 'id' field rejected
  await assertFails(
    bobDb.collection("students").doc(STUDENT_BOB).set({
      id: STUDENT_BOB,
      ...validStudentPayload(STUDENT_BOB),
    })
  );

  // Owner can update allowed profile fields
  await assertSucceeds(
    aliceDb.collection("students").doc(STUDENT_ALICE).update({
      className: "4B",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot mutate immutable createdAt or accessCode
  await assertFails(
    aliceDb.collection("students").doc(STUDENT_ALICE).update({
      accessCode: "HACKED99",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read Alice's student profile
  await assertFails(bobDb.collection("students").doc(STUDENT_ALICE).get());
});

test("Drawing creation requires existing student profile and rejects pre-graded submissions", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_ALICE).firestore();

  // Fails before student profile exists
  await assertFails(
    aliceDb.collection("drawings").doc("draw_1").set(validDrawingPayload(STUDENT_ALICE))
  );

  // Register student profile first
  await assertSucceeds(
    aliceDb.collection("students").doc(STUDENT_ALICE).set(validStudentPayload(STUDENT_ALICE))
  );

  // Fails if student tries to submit already-graded drawing
  await assertFails(
    aliceDb.collection("drawings").doc("draw_cheating").set({
      ...validDrawingPayload(STUDENT_ALICE),
      status: "graded",
      grade: 20,
    })
  );

  // Fails with future timestamp
  await assertFails(
    aliceDb.collection("drawings").doc("draw_future").set({
      ...validDrawingPayload(STUDENT_ALICE),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Valid pending drawing succeeds
  await assertSucceeds(
    aliceDb.collection("drawings").doc("draw_1").set(validDrawingPayload(STUDENT_ALICE))
  );

  // Filtered query matching Kotlin StudentRepository succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("drawings").where("userId", "==", STUDENT_ALICE).get()
  );
  await assertFails(aliceDb.collection("drawings").get());
});

test("Teacher grading & terminal state locking: teacher grades, student cannot self-grade or alter graded drawing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("students").doc(STUDENT_ALICE).set(validStudentPayload(STUDENT_ALICE));
    await db.collection("drawings").doc("draw_1").set(validDrawingPayload(STUDENT_ALICE));
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_ALICE).firestore();
  const spoofedTeacherDb = testEnv
    .authenticatedContext(TEACHER_UID, { email: TEACHER_EMAIL, email_verified: false })
    .firestore();
  const teacherDb = testEnv
    .authenticatedContext(TEACHER_UID, { email: TEACHER_EMAIL, email_verified: true })
    .firestore();

  // Student cannot self-grade
  await assertFails(
    aliceDb.collection("drawings").doc("draw_1").update({
      status: "graded",
      grade: 20,
      gradedBy: STUDENT_ALICE,
      gradedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed unverified email cannot read all drawings or grade
  await assertFails(spoofedTeacherDb.collection("drawings").get());
  await assertFails(
    spoofedTeacherDb.collection("drawings").doc("draw_1").update({
      status: "graded",
      grade: 18,
      gradedBy: TEACHER_EMAIL,
      gradedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified teacher can list all students and drawings
  await assertSucceeds(teacherDb.collection("students").get());
  await assertSucceeds(teacherDb.collection("drawings").get());

  // Invalid grade (> 20) fails
  await assertFails(
    teacherDb.collection("drawings").doc("draw_1").update({
      status: "graded",
      grade: 25,
      gradedBy: TEACHER_EMAIL,
      gradedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid teacher grade succeeds
  await assertSucceeds(
    teacherDb.collection("drawings").doc("draw_1").update({
      status: "graded",
      grade: 18,
      teacherComment: "رسم رائع وتنسيق جميل للألوان!",
      gradedBy: TEACHER_EMAIL,
      gradedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: once graded, student cannot edit title or delete drawing
  await assertFails(
    aliceDb.collection("drawings").doc("draw_1").update({
      title: "تعديل بعد التصحيح",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(aliceDb.collection("drawings").doc("draw_1").delete());
});

test("Admins collection cannot be modified by clients", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_ALICE).firestore();
  await assertFails(
    aliceDb.collection("admins").doc(STUDENT_ALICE).set({ email: "alice@example.com" })
  );
  await assertFails(aliceDb.collection("admins").get());
});
