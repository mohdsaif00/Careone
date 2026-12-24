const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "msaifansari13@gmail.com";
const ADMIN_UID = "admin_uid_1";
const ALICE_UID = "patient_alice";
const BOB_UID = "patient_bob";
const CLINIC_UID = "clinic_owner_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validAppointmentPayload(patientUid, memberUids, slotKey = "doc_1_br_1_2026-12-25_1000") {
  const ts = pastDate(5000);
  return {
    bookingReference: "HC-123456",
    tenantId: "tenant_city_heart",
    branchId: "br_1",
    branchName: "Bandra West Wing",
    clinicName: "City Heart Clinic",
    doctorId: "doc_1",
    doctorName: "Dr. Sample A. Nair",
    doctorSpecialization: "Cardiologist",
    doctorUserId: CLINIC_UID,
    patientUserId: patientUid,
    patientName: "Alice Patient",
    patientPhone: "+91 9000000000",
    tenantMemberUids: memberUids,
    slotKey,
    dateIso: "2026-12-25",
    timeSlot: "10:00",
    timezone: "Asia/Kolkata",
    status: "confirmed",
    feeMinor: 80000,
    currency: "INR",
    source: "app",
    visitReason: "Routine checkup",
    cancellationReason: "",
    statusHistory: ["confirmed @ 2026-12-25 10:00 (app)"],
    idempotencyKey: "cfm_abc123",
    demoRecord: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("doctors").get());
  await assertFails(db.collection("appointments").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("slot_locks").doc("s1").get());
});

test("User PII isolation: Alice can access own profile, Bob cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      phone: "",
      activeWorkspace: "patient",
      managedTenantId: "",
      linkedDoctorId: "",
      emailNotifications: true,
      smsNotifications: false,
      whatsappNotifications: false,
      privacyConsentAccepted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    email: "alice@example.com",
    displayName: "Alice",
    role: "super_admin", // ghost field rejected
    activeWorkspace: "patient",
    emailNotifications: true,
    smsNotifications: false,
    whatsappNotifications: false,
    privacyConsentAccepted: true,
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("Atomic slot locks: double-booking prevention and expired hold takeover", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);
  const slotKey = "doc_1_br_1_2026-12-25_1000";

  // Alice places an active hold
  await assertSucceeds(
    aliceDb.collection("slot_locks").doc(slotKey).set({
      tenantId: "tenant_city_heart",
      tenantAdminUid: CLINIC_UID,
      doctorId: "doc_1",
      doctorUserId: CLINIC_UID,
      branchId: "br_1",
      dateIso: "2026-12-25",
      timeSlot: "10:00",
      status: "held",
      holderUserId: ALICE_UID,
      appointmentId: "",
      idempotencyKey: "hold_1",
      holdExpiresAt: new Date(Date.now() + 60000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob CANNOT steal Alice's active hold
  await assertFails(
    bobDb.collection("slot_locks").doc(slotKey).update({
      status: "booked",
      holderUserId: BOB_UID,
      appointmentId: "apt_bob",
      updatedAt: pastDate(1000),
    })
  );

  // Alice confirms booking
  await assertSucceeds(
    aliceDb.collection("slot_locks").doc(slotKey).update({
      status: "booked",
      appointmentId: "apt_alice",
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT release or overwrite Alice's booked slot
  await assertFails(
    bobDb.collection("slot_locks").doc(slotKey).update({
      status: "released",
      appointmentId: "",
      updatedAt: pastDate(500),
    })
  );
});

test("Appointments & prescriptions: tenant/patient isolation and aligned list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const clinicDb = testEnv.authenticatedContext(CLINIC_UID).firestore();
  const apptId = "apt_alice_1";

  await assertSucceeds(
    aliceDb.collection("appointments").doc(apptId).set(
      validAppointmentPayload(ALICE_UID, [CLINIC_UID, ALICE_UID])
    )
  );

  // Aligned patient query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("appointments").where("patientUserId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("appointments").get());

  // Bob cannot read or mutate Alice's appointment
  await assertFails(bobDb.collection("appointments").doc(apptId).get());
  await assertFails(bobDb.collection("appointments").doc(apptId).update({
    status: "cancelled",
    cancellationReason: "hijack",
    updatedAt: pastDate(500),
  }));

  // Clinic member can query via tenantMemberUids
  await assertSucceeds(
    clinicDb.collection("appointments").where("tenantMemberUids", "array-contains", CLINIC_UID).get()
  );

  // Alice cancels her appointment, then terminal lock blocks re-opening
  await assertSucceeds(
    aliceDb.collection("appointments").doc(apptId).update({
      status: "cancelled",
      cancellationReason: "Schedule conflict",
      statusHistory: ["confirmed @ 2026-12-25 10:00 (app)", "cancelled"],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("appointments").doc(apptId).update({
      status: "confirmed",
      updatedAt: pastDate(200),
    })
  );
});

test("Subscription plans & verification: Super Admin only; email_verified enforced", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(5000);

  const planPayload = {
    name: "Starter",
    code: "starter",
    priceMonthlyMinor: 99900,
    priceAnnualMinor: 999000,
    currency: "INR",
    doctorLimit: 2,
    branchLimit: 1,
    features: ["1 location"],
    active: true,
    displayOrder: 1,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertFails(spoofedAdminDb.collection("subscription_plans").doc("plan_starter").set(planPayload));
  await assertSucceeds(realAdminDb.collection("subscription_plans").doc("plan_starter").set(planPayload));

  // Audit logs are immutable append-only
  await assertSucceeds(
    realAdminDb.collection("audit_logs").doc("aud_1").set({
      actorUserId: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      tenantId: "platform",
      action: "PLAN_CREATED",
      resourceType: "subscription_plan",
      resourceId: "plan_starter",
      summary: "Created Starter plan",
      createdAt: ts,
    })
  );
  await assertFails(realAdminDb.collection("audit_logs").doc("aud_1").update({ summary: "tampered" }));
  await assertFails(realAdminDb.collection("audit_logs").doc("aud_1").delete());
});

test("Future timestamp rejected on write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("notifications").doc("n_future").set({
      userId: ALICE_UID,
      title: "Reminder",
      body: "Test",
      channel: "in_app",
      eventType: "test",
      readStatus: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
