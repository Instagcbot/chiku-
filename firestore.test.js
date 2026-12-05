const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_pranav";
const ADMIN_EMAIL = "kumarpranav6212@gmail.com";
const ALICE_UID = "student_alice";
const BOB_UID = "student_bob";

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

function adminCtx() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminCtx() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("tests").where("published", "==", true).get());
  await assertFails(unauth.collection("study_materials").where("published", "==", true).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("doubts").where("userId", "==", ALICE_UID).get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = spoofedAdminCtx().firestore();
  const anilSpoofDb = testEnv.authenticatedContext("spoof_anil", {
    email: "anilmbd010101@gmail.com",
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofDb.collection("tests").doc("test_spoof").set({
      title: "Spoof Test",
      examCategory: "SSC",
      setName: "Set A",
      description: "Fake",
      durationMinutes: 30,
      marksPerQuestion: 2.0,
      negativeMarks: 0.5,
      passPercentage: 40,
      questionCount: 0,
      paidOnly: false,
      published: true,
      createdBy: "spoof_uid",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    anilSpoofDb.collection("tests").doc("test_spoof_anil").set({
      title: "Spoof Anil Test",
      examCategory: "SSC",
      setName: "Set A",
      description: "Fake",
      durationMinutes: 30,
      marksPerQuestion: 2.0,
      negativeMarks: 0.5,
      passPercentage: 40,
      questionCount: 0,
      paidOnly: false,
      published: true,
      createdBy: "spoof_anil",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verified anilmbd010101@gmail.com has full admin control", async () => {
  const anilAdminDb = testEnv.authenticatedContext("admin_anil", {
    email: "anilmbd010101@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    anilAdminDb.collection("tests").doc("test_anil_admin").set({
      title: "Anil Admin Mock Test",
      examCategory: "SSC CGL",
      setName: "Set A",
      description: "Created by Anil Admin",
      durationMinutes: 30,
      marksPerQuestion: 2.0,
      negativeMarks: 0.5,
      passPercentage: 40,
      questionCount: 0,
      paidOnly: false,
      published: true,
      createdBy: "admin_anil",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile isolation, anti-privilege-escalation, and atomic 365-day pass upgrade", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice cannot self-assign ADMIN or ACTIVE_365 on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      targetExam: "SSC CGL",
      role: "ADMIN",
      subscriptionStatus: "FREE",
      subscriptionPlan: "FREE",
      streakDays: 0,
      totalXp: 0,
      testsTaken: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid student registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      targetExam: "SSC CGL",
      role: "STUDENT",
      subscriptionStatus: "FREE",
      subscriptionPlan: "FREE",
      streakDays: 0,
      totalXp: 0,
      testsTaken: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or update Alice's private profile (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: now }));

  // Alice cannot upgrade to ACTIVE_365 without an atomic payment doc
  const futureExpiry = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "ACTIVE_365",
      subscriptionPlan: "PASS_365",
      lastPaymentId: "non_existent_pay",
      subscriptionExpiresAt: futureExpiry,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Atomic batch creating payment + activating 365-day pass succeeds
  const batch = aliceDb.batch();
  const payRef = aliceDb.collection("payments").doc("pay_365_alice");
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const payTime = new Date(Date.now() - 500);
  batch.set(payRef, {
    userId: ALICE_UID,
    userName: "Alice",
    mobileNumber: "9876543210",
    utrNumber: "412345678901",
    planId: "PASS_365",
    planTitle: "365 Days All-India Test Series",
    amountInr: 499,
    durationDays: 365,
    paymentMethod: "UPI",
    transactionRef: "412345678901",
    status: "PAID",
    createdAt: payTime,
    updatedAt: payTime,
  });
  batch.update(userRef, {
    subscriptionStatus: "ACTIVE_365",
    subscriptionPlan: "PASS_365",
    lastPaymentId: "pay_365_alice",
    subscriptionExpiresAt: futureExpiry,
    updatedAt: payTime,
  });
  await assertSucceeds(batch.commit());
});

test("Admin can create test + questions in batch; student can read published tests and submit attempt + rank", async () => {
  const adminDb = adminCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const batch = adminDb.batch();
  const testRef = adminDb.collection("tests").doc("test_ssc_1");
  batch.set(testRef, {
    title: "SSC CGL Tier 1 Mock",
    examCategory: "SSC CGL",
    setName: "Set A",
    description: "Full mock test",
    durationMinutes: 60,
    marksPerQuestion: 2.0,
    negativeMarks: 0.5,
    passPercentage: 40,
    questionCount: 1,
    paidOnly: false,
    published: true,
    createdBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(testRef.collection("questions").doc("q_1"), {
    testId: "test_ssc_1",
    orderIndex: 0,
    questionText: "What is 2 + 2?",
    optionA: "3",
    optionB: "4",
    optionC: "5",
    optionD: "6",
    correctIndex: 1,
    explanation: "2 + 2 = 4",
    subjectTag: "Maths",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Unfiltered list on tests fails for student, filtered published == true succeeds
  await assertFails(aliceDb.collection("tests").get());
  await assertSucceeds(aliceDb.collection("tests").where("published", "==", true).get());
  await assertSucceeds(aliceDb.collection("tests").doc("test_ssc_1").collection("questions").where("testId", "==", "test_ssc_1").get());

  // Student submits attempt and ranking
  await assertSucceeds(
    aliceDb.collection("test_attempts").doc("att_1").set({
      userId: ALICE_UID,
      userDisplayName: "Alice",
      testId: "test_ssc_1",
      testTitle: "SSC CGL Tier 1 Mock",
      score: 2.0,
      maxScore: 2.0,
      percentage: 100.0,
      correctCount: 1,
      wrongCount: 0,
      unattemptedCount: 0,
      timeSpentSeconds: 45,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("tests").doc("test_ssc_1").collection("rankings").doc(ALICE_UID).set({
      testId: "test_ssc_1",
      userId: ALICE_UID,
      displayName: "Alice",
      score: 2.0,
      maxScore: 2.0,
      percentage: 100.0,
      timeSpentSeconds: 45,
      updatedAt: now,
    })
  );
});

test("Admin can upload PYQ/Notes PDF chunks; student can query published materials and chunks", async () => {
  const adminDb = adminCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const batch = adminDb.batch();
  const matRef = adminDb.collection("study_materials").doc("pyq_2024_ssc");
  batch.set(matRef, {
    title: "SSC CGL 2024 Tier-1 Paper",
    category: "PYQ",
    subject: "General Awareness",
    examName: "SSC CGL",
    year: 2024,
    description: "Official PYQ PDF",
    paidOnly: false,
    published: true,
    pageCount: 2,
    fileSizeBytes: 1200,
    chunkCount: 1,
    createdBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(matRef.collection("chunks").doc("chunk_0"), {
    materialId: "pyq_2024_ssc",
    chunkIndex: 0,
    dataBase64: "JVBERi0xLjQK",
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(aliceDb.collection("study_materials").where("published", "==", true).get());
  await assertSucceeds(matRef.collection("chunks").where("materialId", "==", "pyq_2024_ssc").get());
  await assertFails(aliceDb.collection("study_materials").get());
});

test("Student uploads doubt picture; only admin can mark SOLVED with solution picture", async () => {
  const adminDb = adminCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Student creates OPEN doubt (without solution fields)
  await assertSucceeds(
    aliceDb.collection("doubts").doc("doubt_1").set({
      userId: ALICE_UID,
      studentName: "Alice",
      subject: "Physics",
      questionText: "How to solve this kinematics problem?",
      questionImageBase64: "/9j/4AAQSkZJRg==",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot self-solve doubt or inject ghost fields
  await assertFails(
    aliceDb.collection("doubts").doc("doubt_1").update({
      status: "SOLVED",
      solutionText: "Self solved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot view Alice's doubt
  await assertFails(bobDb.collection("doubts").doc("doubt_1").get());

  // Admin solves doubt with solution text + solution picture
  await assertSucceeds(
    adminDb.collection("doubts").doc("doubt_1").update({
      status: "SOLVED",
      solutionText: "Apply v = u + at",
      solutionImageBase64: "/9j/4AAQSkZJRg==",
      solvedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin manages course pricing & QR scanner; student submits UTR + mobile payment for admin verification", async () => {
  const adminDb = adminCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Student cannot edit pricing/QR settings
  await assertFails(
    aliceDb.collection("app_config").doc("payment_settings").set({
      proPassTitle: "Hacked Pass",
      proPassPriceInr: 1,
      proPassOriginalPriceInr: 999,
      mentorPassTitle: "Mentor Pass",
      mentorPassPriceInr: 2,
      mentorPassOriginalPriceInr: 1999,
      durationDays: 365,
      upiId: "hack@upi",
      merchantName: "Hack",
      paymentInstructions: "Pay me",
      active: true,
      updatedBy: ALICE_UID,
      updatedAt: now,
    })
  );

  // Admin saves custom course prices and QR scanner Base64 image
  await assertSucceeds(
    adminDb.collection("app_config").doc("payment_settings").set({
      proPassTitle: "365-Day SSC Batch",
      proPassPriceInr: 599,
      proPassOriginalPriceInr: 1999,
      mentorPassTitle: "365-Day Mentor Batch",
      mentorPassPriceInr: 999,
      mentorPassOriginalPriceInr: 2999,
      durationDays: 365,
      upiId: "anilacademy@okicici",
      merchantName: "RankPulse Academy",
      supportMobile: "9876543210",
      paymentInstructions: "Scan QR and enter 12-digit UTR number.",
      scannerImageBase64: "/9j/4AAQSkZJRg==",
      active: true,
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Student can read payment settings
  await assertSucceeds(aliceDb.collection("app_config").doc("payment_settings").get());

  // Register Alice first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      targetExam: "SSC CGL",
      role: "STUDENT",
      subscriptionStatus: "FREE",
      subscriptionPlan: "FREE",
      streakDays: 0,
      totalXp: 0,
      testsTaken: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student submits PENDING UTR payment with mobile number
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_utr_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      mobileNumber: "9123456789",
      utrNumber: "429911223344",
      planId: "PASS_365_PRO",
      planTitle: "365-Day SSC Batch",
      amountInr: 599,
      durationDays: 365,
      paymentMethod: "UPI QR Scanner",
      transactionRef: "429911223344",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot self-approve a PENDING payment
  await assertFails(
    aliceDb.collection("payments").doc("pay_utr_1").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin verifies UTR and unlocks 365-day pass in an atomic batch
  const futureExpiry = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000);
  const approveBatch = adminDb.batch();
  approveBatch.update(adminDb.collection("payments").doc("pay_utr_1"), {
    status: "PAID",
    updatedAt: new Date(Date.now() - 500),
  });
  approveBatch.update(adminDb.collection("users").doc(ALICE_UID), {
    subscriptionStatus: "ACTIVE_365",
    subscriptionPlan: "PASS_365_PRO",
    lastPaymentId: "pay_utr_1",
    subscriptionExpiresAt: futureExpiry,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(approveBatch.commit());
});

test("Admin can upload 10th paid batch test & material and unlock 10th batch for student", async () => {
  const adminDb = adminCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    adminDb.collection("tests").doc("test_10th_paid").set({
      title: "Class 10th Science Paid Mock",
      examCategory: "Class 10th",
      batchClass: "10th",
      setName: "Batch 10th",
      description: "Board exam mock",
      durationMinutes: 45,
      marksPerQuestion: 1.0,
      negativeMarks: 0.0,
      passPercentage: 33,
      questionCount: 0,
      paidOnly: true,
      published: true,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("study_materials").doc("mat_10th_paid").set({
      title: "Class 10th Maths Notes",
      category: "NOTES",
      subject: "Mathematics",
      examName: "Class 10th Board",
      batchClass: "10th",
      year: 2025,
      description: "Paid 10th batch notes",
      paidOnly: true,
      published: true,
      pageCount: 1,
      fileSizeBytes: 512,
      chunkCount: 1,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice 10th",
      email: "alice@example.com",
      targetExam: "Class 10th",
      batchClass: "10th",
      purchasedBatches: [],
      role: "STUDENT",
      subscriptionStatus: "FREE",
      subscriptionPlan: "FREE",
      streakDays: 0,
      totalXp: 0,
      testsTaken: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot self-assign purchasedBatches without payment
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      purchasedBatches: ["10th"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Student submits payment for Class 10th batch
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_10th").set({
      userId: ALICE_UID,
      userName: "Alice 10th",
      mobileNumber: "9876543210",
      utrNumber: "411223344556",
      planId: "BATCH_10",
      planTitle: "Class 10th Paid Batch",
      batchClass: "10th",
      amountInr: 499,
      durationDays: 365,
      paymentMethod: "UPI QR Scanner",
      transactionRef: "411223344556",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin verifies payment and grants 10th batch
  const approveBatch = adminDb.batch();
  approveBatch.update(adminDb.collection("payments").doc("pay_10th"), {
    status: "PAID",
    updatedAt: new Date(Date.now() - 400),
  });
  approveBatch.update(adminDb.collection("users").doc(ALICE_UID), {
    subscriptionStatus: "ACTIVE_365",
    subscriptionPlan: "BATCH_10",
    batchClass: "10th",
    purchasedBatches: ["10th"],
    lastPaymentId: "pay_10th",
    subscriptionExpiresAt: new Date(Date.now() + 365 * 24 * 60 * 60 * 1000),
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(approveBatch.commit());
});

