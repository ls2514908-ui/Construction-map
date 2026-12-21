const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CLIENT_UID = "client_ana_01";
const PROVIDER_UID = "provider_luis_02";
const OTHER_UID = "stranger_99";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function nowTs() {
  return new Date(Date.now() - 1000);
}

async function seedActiveProfiles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowTs();
    await db.collection("public_profiles").doc(CLIENT_UID).set({
      userId: CLIENT_UID,
      displayName: "Ana López",
      activeRole: "CLIENT",
      accountStatus: "ACTIVE",
      availability: "OFFLINE",
      visibility: "PUBLIC",
      ratingAvg: 0,
      completedReviewsCount: 0,
      pendingClosureCount: 0,
      pendingPaymentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("public_profiles").doc(PROVIDER_UID).set({
      userId: PROVIDER_UID,
      displayName: "Luis García",
      businessName: "Construcciones García",
      activeRole: "PROVIDER",
      accountStatus: "ACTIVE",
      availability: "ONLINE",
      trades: ["Plomería", "Albañilería"],
      visibility: "PUBLIC",
      approxLat: 19.43,
      approxLng: -99.13,
      coverageRadiusKm: 12,
      ratingAvg: 4.8,
      completedReviewsCount: 5,
      pendingClosureCount: 0,
      pendingPaymentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("public_profiles").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("jobs").where("memberUids", "array-contains", CLIENT_UID).get());
  await assertFails(db.collection("users").doc(CLIENT_UID).collection("private").doc("account").get());
});

test("Private PII account is strictly owner-only", async () => {
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowTs();

  await assertSucceeds(
    clientDb.collection("users").doc(CLIENT_UID).collection("private").doc("account").set({
      userId: CLIENT_UID,
      email: "ana@example.com",
      phone: "555-0100",
      exactAddress: "Av. Reforma 123",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(otherDb.collection("users").doc(CLIENT_UID).collection("private").doc("account").get());
});

test("Job creation enforces ACTIVE accounts and FSM transitions block terminal/skip jumps", async () => {
  await seedActiveProfiles();
  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowTs();

  await assertSucceeds(
    clientDb.collection("jobs").doc("job_1").set({
      clientId: CLIENT_UID,
      providerId: PROVIDER_UID,
      clientName: "Ana López",
      providerName: "Luis García",
      memberUids: [CLIENT_UID, PROVIDER_UID],
      trade: "Plomería",
      title: "Reparar fuga en cocina",
      problemDescription: "Goteo constante debajo del fregadero principal.",
      status: "SOLICITUD_CREADA",
      currency: "MXN",
      clientReviewed: false,
      providerReviewed: false,
      clientClosureDone: false,
      providerClosureDone: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read or list
  await assertFails(strangerDb.collection("jobs").doc("job_1").get());
  await assertFails(clientDb.collection("jobs").get()); // Unfiltered query rejected
  await assertSucceeds(clientDb.collection("jobs").where("memberUids", "array-contains", CLIENT_UID).get());

  // Illegal jump SOLICITUD_CREADA -> CERRADO_PAGADO rejected
  await assertFails(
    clientDb.collection("jobs").doc("job_1").update({
      status: "CERRADO_PAGADO",
      updatedAt: nowTs(),
    })
  );

  // Valid step-by-step FSM progression
  await assertSucceeds(clientDb.collection("jobs").doc("job_1").update({ status: "COTIZADO", updatedAt: nowTs() }));
  await assertSucceeds(clientDb.collection("jobs").doc("job_1").update({ status: "EN_PROGRESO", updatedAt: nowTs() }));
  await assertSucceeds(clientDb.collection("jobs").doc("job_1").update({ status: "CONCLUIDO_PENDIENTE_CIERRE", updatedAt: nowTs() }));
  await assertSucceeds(clientDb.collection("jobs").doc("job_1").update({ status: "CERRADO_PAGADO", updatedAt: nowTs() }));

  // Terminal state locked
  await assertFails(clientDb.collection("jobs").doc("job_1").update({ status: "EN_PROGRESO", updatedAt: nowTs() }));
});

test("Blocked provider cannot publish posts or be set ONLINE", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = nowTs();
    await ctx.firestore().collection("public_profiles").doc(PROVIDER_UID).set({
      userId: PROVIDER_UID,
      displayName: "Luis García",
      activeRole: "PROVIDER",
      accountStatus: "BLOCKED_REPUTATION",
      availability: "OFFLINE",
      visibility: "PUBLIC",
      ratingAvg: 2.3,
      completedReviewsCount: 3,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const providerDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  await assertFails(
    providerDb.collection("public_profiles").doc(PROVIDER_UID).update({
      availability: "ONLINE",
      updatedAt: nowTs(),
    })
  );
  await assertFails(
    providerDb.collection("public_profiles").doc(PROVIDER_UID).update({
      accountStatus: "ACTIVE",
      updatedAt: nowTs(),
    })
  );
  await assertFails(
    providerDb.collection("posts").doc("post_blocked").set({
      authorId: PROVIDER_UID,
      authorName: "Luis García",
      postType: "SERVICE_PACKAGE",
      title: "Pintura de sala",
      trade: "Pintura",
      currency: "MXN",
      visibility: "PUBLIC",
      savesCount: 0,
      createdAt: nowTs(),
      updatedAt: nowTs(),
    })
  );
});

test("Verified reviews are immutable and require deterministic ID", async () => {
  await seedActiveProfiles();
  const ts = nowTs();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("jobs").doc("job_r1").set({
      clientId: CLIENT_UID,
      providerId: PROVIDER_UID,
      clientName: "Ana",
      providerName: "Luis",
      memberUids: [CLIENT_UID, PROVIDER_UID],
      trade: "Pintura",
      title: "Pintar recámara",
      problemDescription: "Dos manos de pintura vinílica.",
      status: "CONCLUIDO_PENDIENTE_CIERRE",
      currency: "MXN",
      clientReviewed: false,
      providerReviewed: false,
      clientClosureDone: false,
      providerClosureDone: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const clientDb = testEnv.authenticatedContext(CLIENT_UID).firestore();
  await assertFails(
    clientDb.collection("reviews").doc("arbitrary_id").set({
      jobId: "job_r1",
      reviewerId: CLIENT_UID,
      revieweeId: PROVIDER_UID,
      reviewerName: "Ana",
      reviewerSide: "CLIENT",
      rating: 4,
      visibility: "PUBLIC",
      createdAt: nowTs(),
    })
  );
  await assertSucceeds(
    clientDb.collection("reviews").doc(`job_r1_${CLIENT_UID}`).set({
      jobId: "job_r1",
      reviewerId: CLIENT_UID,
      revieweeId: PROVIDER_UID,
      reviewerName: "Ana",
      reviewerSide: "CLIENT",
      rating: 4,
      comment: "Buen acabado y puntualidad.",
      visibility: "PUBLIC",
      createdAt: nowTs(),
    })
  );
  await assertFails(clientDb.collection("reviews").doc(`job_r1_${CLIENT_UID}`).delete());
});

test("User can initialize and update public_profile and private/account", async () => {
  const uid = "new_google_user_01";
  const db = testEnv.authenticatedContext(uid).firestore();
  const ts = nowTs();

  await assertSucceeds(
    db.collection("public_profiles").doc(uid).set({
      userId: uid,
      displayName: "Usuario ObraLink",
      activeRole: "CLIENT",
      accountStatus: "ACTIVE",
      trades: [],
      availability: "OFFLINE",
      coverageRadiusKm: 12.0,
      approxLat: 19.43,
      approxLng: -99.13,
      ratingAvg: 0.0,
      completedReviewsCount: 0,
      pendingClosureCount: 0,
      pendingPaymentCount: 0,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("public_profiles").doc(uid).update({
      displayName: "Carlos Méndez",
      businessName: "Méndez Remodelaciones",
      activeRole: "PROVIDER",
      trades: ["Plomería", "Electricidad"],
      zoneLabel: "Benito Juárez",
      bio: "Especialista residencial",
      availability: "ONLINE",
      coverageRadiusKm: 20.0,
      updatedAt: nowTs(),
    })
  );

  await assertSucceeds(
    db.collection("users").doc(uid).collection("private").doc("account").set({
      userId: uid,
      email: "carlos@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(uid).collection("private").doc("account").update({
      email: "carlos@example.com",
      birthDate: "15/06/1990",
      phone: "55-1234-5678",
      exactAddress: "Calle Insurgentes 100",
      taxId: "MEMC900101ABC",
      updatedAt: nowTs(),
    })
  );
});

