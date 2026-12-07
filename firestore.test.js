const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "teacher_alice_01";
const BOB_UID = "teacher_bob_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated user cannot read or write any Portal Sekolah collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("students").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("students").doc("s1").set({
      userId: ALICE_UID,
      name: "Budi Santoso",
      nis: "2026001",
      className: "Kelas 5A",
      parentName: "Ibu Sari",
      attendanceToday: "HADIR",
      savingsBalance: 50000,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and partially update TeacherProfile while rejecting shadow/immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ibu Ratna Wijaya",
      schoolName: "SDN Nusantara 01",
      className: "Kelas 5A",
      email: "ratna@sekolah.id",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      className: "Kelas 5B",
      updatedAt: pastTime(1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Reject listing root /users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's students, grades, and chat", async () => {
  const now = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("students").doc("st_1").set({
      userId: ALICE_UID,
      name: "Alya Putri",
      nis: "2026001",
      className: "Kelas 5A",
      parentName: "Bapak Hendra",
      attendanceToday: "HADIR",
      savingsBalance: 150000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).collection("chatThreads").doc("th_1").set({
      userId: ALICE_UID,
      studentId: "st_1",
      studentName: "Alya Putri",
      parentName: "Bapak Hendra",
      lastMessage: "Halo Bu Guru",
      unreadCount: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("students").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("students").doc("st_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("students").doc("st_1").update({
      attendanceToday: "ALPHA",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chatThreads").doc("th_1").collection("messages").get()
  );
});

test("Owner can manage students, grades, attendance, savings, liaisonNotes, and chat messages with strict schema checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(20000);

  // 1. Student create & query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("st_budi").set({
      userId: ALICE_UID,
      name: "Budi Santoso",
      nis: "2026002",
      className: "Kelas 5A",
      parentName: "Ibu Sari",
      attendanceToday: "BELUM",
      savingsBalance: 100000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").get()
  );

  // Reject @DocumentId `id` injection in body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("st_bad").set({
      id: "st_bad",
      userId: ALICE_UID,
      name: "Invalid",
      nis: "999",
      className: "Kelas 5A",
      parentName: "Wali",
      attendanceToday: "BELUM",
      savingsBalance: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 2. Grade record (parent student exists)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("grades").doc("gr_1").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      subject: "Matematika",
      assessmentTitle: "UH 1 Pecahan",
      score: 92,
      maxScore: 100,
      notes: "Sangat teliti dalam pengerjaan soal cerita.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject score > 100
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grades").doc("gr_bad").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      subject: "Matematika",
      assessmentTitle: "UH 1",
      score: 150,
      maxScore: 100,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject orphan grade referencing missing student
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("grades").doc("gr_orphan").set({
      userId: ALICE_UID,
      studentId: "nonexistent_student",
      studentName: "Ghost",
      subject: "IPA",
      assessmentTitle: "UH 1",
      score: 80,
      maxScore: 100,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Attendance create & partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-12-06_st_budi").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      dateKey: "2026-12-06",
      status: "HADIR",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-12-06_st_budi").update({
      status: "IZIN",
      note: "Izin acara keluarga",
      updatedAt: pastTime(1000),
    })
  );

  // 4. Savings transaction & student balance update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings").doc("tx_1").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      txType: "DEPOSIT",
      amount: 25000,
      note: "Tabungan mingguan",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("st_budi").update({
      savingsBalance: 125000,
      updatedAt: pastTime(1000),
    })
  );

  // Reject negative savings balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("st_budi").update({
      savingsBalance: -5000,
      updatedAt: pastTime(1000),
    })
  );

  // 5. Liaison Note create & parentAck update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liaisonNotes").doc("ln_1").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      category: "TUGAS",
      title: "PR Matematika Halaman 42",
      content: "Mohon pendampingan orang tua untuk mengerjakan latihan nomor 1-5.",
      parentAck: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liaisonNotes").doc("ln_1").update({
      parentAck: true,
      updatedAt: pastTime(1000),
    })
  );

  // 6. Chat Thread & real-time messages
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatThreads").doc("thread_st_budi").set({
      userId: ALICE_UID,
      studentId: "st_budi",
      studentName: "Budi Santoso",
      parentName: "Ibu Sari",
      lastMessage: "Selamat pagi Ibu Sari",
      unreadCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatThreads").doc("thread_st_budi").collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      threadId: "thread_st_budi",
      senderRole: "TEACHER",
      senderName: "Ibu Ratna Wijaya",
      text: "Selamat pagi Ibu Sari, perkembangan Budi di kelas sangat baik minggu ini.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatThreads").doc("thread_st_budi").collection("messages").doc("msg_future").set({
      userId: ALICE_UID,
      threadId: "thread_st_budi",
      senderRole: "TEACHER",
      senderName: "Ibu Ratna Wijaya",
      text: "Future message",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // 7. Calendar Notes create, toggle done, and cross-user isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendarNotes").doc("cal_1").set({
      userId: ALICE_UID,
      dateKey: "2026-12-07",
      category: "AGENDA",
      title: "Rapat Persiapan Rapor",
      description: "Koordinasi guru kelas 5 di ruang guru pukul 13.00.",
      done: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendarNotes").doc("cal_1").update({
      done: true,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendarNotes").doc("cal_bad").set({
      userId: ALICE_UID,
      dateKey: "07-12-2026",
      category: "AGENDA",
      title: "Tanggal salah",
      done: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("calendarNotes").get()
  );
});
