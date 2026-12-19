const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validScan(createdAt = new Date(Date.now() - 5000)) {
  return {
    gadgetName: "iPhone 14 Pro 256GB",
    brand: "Apple",
    model: "iPhone 14 Pro",
    category: "Phone",
    estimatedSpecs: "256GB Storage, 6GB RAM, A16 Bionic",
    confidenceScore: 92,
    ukUsedMin: 780000,
    ukUsedMax: 890000,
    fairlyUsedMin: 640000,
    fairlyUsedMax: 740000,
    marketTrend: "stable",
    conditionFactors: ["Battery health", "Original screen"],
    commonIssues: ["Green screen tint on poor replacements"],
    resaleAdvice: "Sell with original box and battery above 85%.",
    similarAlternatives: ["iPhone 13 Pro", "Samsung Galaxy S23 Ultra"],
    localMarketAnalysis: "High demand in Lagos and Abuja.",
    screenVerificationTips: "Verify TrueTone and FaceID.",
    batteryInspectionTips: "Check Battery Health percentage.",
    lockVerificationTips: "Confirm iCloud is signed out.",
    standardRepairsWarning: "Check FaceID after screen repairs.",
    physicalCondition: "UK Used (Good)",
    adjustedMin: 780000,
    adjustedMax: 890000,
    createdAt,
    updatedAt: createdAt,
  };
}

function validShop(ownerUid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    ownerUid,
    shopName: "Apex Tech Plaza",
    ownerName: "Adebayo Musa",
    phone: "+2348031234567",
    whatsapp: "+2348031234567",
    state: "Niger",
    city: "Minna",
    address: "14 Bosso Road, Minna",
    categories: ["Phones", "Laptops", "UK Used"],
    description: "Verified buyer and seller hub.",
    hasVerificationDoc: true,
    status: "pending",
    verified: false,
    rating: 4.5,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("shops").where("status", "==", "approved").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(db.collection("shops").doc("shop_1").set(validShop(ALICE_UID)));
});

test("User profile and scan history are strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject cross-user profile read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    displayName: "Alice",
    email: "alice@example.com",
    role: "admin",
    createdAt: now,
    updatedAt: now,
  }));

  // Valid scan create, list, partial update, delete
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").set(validScan(now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").update({
      physicalCondition: "Fairly Used",
      adjustedMin: 640000,
      adjustedMax: 740000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_future").set(
      validScan(new Date(Date.now() + 60000))
    )
  );

  // Cross-user scan access rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").delete());

  // @DocumentId `id` key rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_bad").set({
      ...validScan(now),
      id: "scan_bad",
    })
  );
});

test("Saved comparisons enforce mode enum and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("comparisons").doc("cmp_1").set({
      gadgetAName: "iPhone 13 Pro",
      gadgetBName: "Samsung Galaxy S23",
      mode: "price_usage",
      gadgetAUkMin: 480000,
      gadgetAUkMax: 550000,
      gadgetAFairlyMin: 390000,
      gadgetAFairlyMax: 450000,
      gadgetBUkMin: 520000,
      gadgetBUkMax: 600000,
      gadgetBFairlyMin: 420000,
      gadgetBFairlyMax: 490000,
      summary: "Both are strong flagship choices.",
      verdict: "Galaxy S23 offers newer chipset value.",
      detailRows: ["Best value choice||iPhone 13 Pro||Samsung Galaxy S23"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("comparisons").doc("cmp_bad").set({
      gadgetAName: "A",
      gadgetBName: "B",
      mode: "invalid_mode",
      gadgetAUkMin: 100000,
      gadgetAUkMax: 120000,
      gadgetAFairlyMin: 80000,
      gadgetAFairlyMax: 90000,
      gadgetBUkMin: 100000,
      gadgetBUkMax: 120000,
      gadgetBFairlyMin: 80000,
      gadgetBFairlyMax: 90000,
      summary: "S",
      verdict: "V",
      detailRows: [],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Shops enforce pending submission, state filtering, private verification doc, and verified admin moderation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: true,
  }).firestore();

  // Seller cannot self-approve or self-verify
  await assertFails(
    aliceDb.collection("shops").doc("shop_self_approve").set(
      validShop(ALICE_UID, { status: "approved", verified: true })
    )
  );

  // Shadow update / extra field rejected
  await assertFails(
    aliceDb.collection("shops").doc("shop_shadow").set(
      validShop(ALICE_UID, { ghostAdminFlag: true })
    )
  );

  // Seller submits valid pending shop + private verification doc
  await assertSucceeds(aliceDb.collection("shops").doc("shop_niger").set(validShop(ALICE_UID)));
  const now = new Date(Date.now() - 4000);
  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_niger").collection("private").doc("verification").set({
      ownerUid: ALICE_UID,
      email: "owner@apextech.ng",
      verificationDocName: "cac_cert.pdf",
      verificationDocBase64: "ZHVtbXk=",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other user cannot read pending shop, private doc, or unfiltered shops
  await assertFails(bobDb.collection("shops").doc("shop_niger").get());
  await assertFails(bobDb.collection("shops").get());
  await assertFails(bobDb.collection("shops").doc("shop_niger").collection("private").doc("verification").get());

  // Unverified email spoof CANNOT act as admin
  await assertFails(spoofedAdminDb.collection("shops").get());
  await assertFails(
    spoofedAdminDb.collection("shops").doc("shop_niger").update({
      status: "approved",
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Another verified email CANNOT act as admin even if a doc exists in /admins
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(BOB_UID).set({ enabled: true });
  });
  const otherVerifiedDb = testEnv.authenticatedContext(BOB_UID, {
    email: "otheruser@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(otherVerifiedDb.collection("shops").get());
  await assertFails(otherVerifiedDb.collection("admins").doc(BOB_UID).get());
  await assertFails(
    otherVerifiedDb.collection("shops").doc("shop_niger").update({
      status: "approved",
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin can list all, read private doc, approve, and edit state
  await assertSucceeds(realAdminDb.collection("shops").get());
  await assertSucceeds(realAdminDb.collection("shops").doc("shop_niger").collection("private").doc("verification").get());
  await assertSucceeds(
    realAdminDb.collection("shops").doc("shop_niger").update({
      status: "approved",
      verified: true,
      state: "FCT (Abuja)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now any signed-in user can query approved shops filtered by state
  await assertSucceeds(
    bobDb.collection("shops").where("status", "==", "approved").where("state", "==", "FCT (Abuja)").get()
  );

  // Owner can still query their own shops
  await assertSucceeds(
    aliceDb.collection("shops").where("ownerUid", "==", ALICE_UID).get()
  );

  // Owner cannot edit approved shop directly
  await assertFails(
    aliceDb.collection("shops").doc("shop_niger").update({
      shopName: "Tampered Name",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can suspend shop
  await assertSucceeds(
    realAdminDb.collection("shops").doc("shop_niger").update({
      status: "suspended",
      verified: false,
      adminNote: "Pending CAC re-verification",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Watchlist and notifications enforce strict owner isolation and admin-only notification creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 3000);

  // Watchlist CRUD for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("watch_1").set({
      gadgetName: "Samsung Galaxy S24",
      brand: "Samsung",
      category: "Phone",
      latestUkMin: 650000,
      latestUkMax: 740000,
      latestFairlyMin: 540000,
      latestFairlyMax: 620000,
      marketTrend: "stable",
      pricePoints: ["1730000000000|695000|580000"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").get());

  // Notifications: non-admin cannot create, admin can create, owner can mark read
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      title: "Fake alert",
      message: "Spoofed",
      category: "info",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      title: "Shop Approved",
      message: "Apex Tech Plaza is now live.",
      category: "shop_status",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({ read: true }));
});

test("Audit logs are admin-only and strictly immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 3000);

  await assertFails(
    aliceDb.collection("auditLogs").doc("log_1").set({
      adminEmail: "alice@example.com",
      action: "Approved Shop",
      targetType: "shop",
      targetId: "s1",
      targetName: "Fake",
      createdAt: now,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("auditLogs").doc("log_1").set({
      adminEmail: "Kheenganaz@gmail.com",
      action: "Approved Shop",
      targetType: "shop",
      targetId: "s1",
      targetName: "Apex Tech Plaza",
      note: "Verified documents",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("auditLogs").get());
  await assertSucceeds(realAdminDb.collection("auditLogs").get());
  await assertFails(realAdminDb.collection("auditLogs").doc("log_1").update({ action: "Tampered" }));
  await assertFails(realAdminDb.collection("auditLogs").doc("log_1").delete());
});

test("Shop reports, reviews, featured listings, and edit requests enforce strict rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 3000);

  // Seed an approved shop owned by Alice
  await assertSucceeds(aliceDb.collection("shops").doc("shop_live").set(validShop(ALICE_UID)));
  await assertSucceeds(
    realAdminDb.collection("shops").doc("shop_live").update({
      status: "approved",
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reports: Bob can submit as open, cannot read others' reports; Admin reads & resolves
  await assertFails(
    bobDb.collection("shopReports").doc("rep_bad").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      reporterUid: BOB_UID,
      reporterEmail: "bob@example.com",
      reason: "Suspected scam",
      status: "resolved",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("shopReports").doc("rep_1").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      reporterUid: BOB_UID,
      reporterEmail: "bob@example.com",
      reason: "Wrong location / closed",
      details: "Shop moved plaza.",
      status: "open",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("shopReports").get());
  await assertSucceeds(realAdminDb.collection("shopReports").get());
  await assertSucceeds(
    realAdminDb.collection("shopReports").doc("rep_1").update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reviews: Bob can create review under his own UID only, cannot spoof Alice
  await assertFails(
    bobDb.collection("shops").doc("shop_live").collection("reviews").doc(ALICE_UID).set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 1,
      comment: "Spoofed ID",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("shops").doc("shop_live").collection("reviews").doc(BOB_UID).set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 5,
      comment: "Clean devices and fair pricing.",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("shops").doc("shop_live").collection("reviews").get());
  await assertSucceeds(realAdminDb.collection("shops").doc("shop_live").collection("reviews").doc(BOB_UID).delete());

  // Featured Listings: owner submits pending, Bob cannot submit, admin approves via collectionGroup
  await assertFails(
    bobDb.collection("shops").doc("shop_live").collection("listings").doc("l1").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      ownerUid: BOB_UID,
      title: "Fake stock",
      condition: "UK Used",
      priceNgn: 150000,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_live").collection("listings").doc("l1").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      ownerUid: ALICE_UID,
      title: "HP EliteBook 840 G8 16GB/512GB",
      condition: "UK Used",
      priceNgn: 480000,
      notes: "Clean grade A",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collectionGroup("listings").get());
  await assertSucceeds(realAdminDb.collectionGroup("listings").get());
  await assertSucceeds(
    realAdminDb.collection("shops").doc("shop_live").collection("listings").doc("l1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("shops").doc("shop_live").collection("listings").where("status", "==", "approved").get()
  );

  // Edit Requests: owner submits pending, admin approves via collectionGroup
  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_live").collection("editRequests").doc("e1").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      ownerUid: ALICE_UID,
      phone: "+2348099998888",
      whatsapp: "+2348099998888",
      city: "Minna",
      address: "22 Paiko Road, Minna",
      categories: ["Phones", "Laptops"],
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collectionGroup("editRequests").get());
  await assertSucceeds(realAdminDb.collectionGroup("editRequests").get());
  await assertSucceeds(
    realAdminDb.collection("shops").doc("shop_live").collection("editRequests").doc("e1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Second admin account kheenganaz05@gmail.com is authorized when verified, denied when unverified", async () => {
  const unverifiedSecondDb = testEnv.authenticatedContext("admin2_unv", {
    email: "kheenganaz05@gmail.com",
    email_verified: false,
  }).firestore();
  const verifiedSecondDb = testEnv.authenticatedContext("admin2_ver", {
    email: "kheenganaz05@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_a2").set(validShop(ALICE_UID, { deliveryAvailable: true, openingHours: "9am - 6pm" }))
  );

  await assertFails(unverifiedSecondDb.collection("shops").get());
  await assertFails(
    unverifiedSecondDb.collection("shops").doc("shop_a2").update({ status: "approved", verified: true, updatedAt: new Date(Date.now() - 1000) })
  );

  await assertSucceeds(verifiedSecondDb.collection("shops").get());
  await assertSucceeds(
    verifiedSecondDb.collection("shops").doc("shop_a2").update({ status: "approved", verified: true, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertSucceeds(
    verifiedSecondDb.collection("auditLogs").doc("log_a2").set({
      adminEmail: "kheenganaz05@gmail.com",
      action: "Approved & Verified",
      targetType: "shop",
      targetId: "shop_a2",
      targetName: "Apex Tech Plaza",
      createdAt: now,
    })
  );
});

test("Favorites, watchlist targetPriceNgn, seller mark-sold, and collectionGroup reads work securely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "Kheenganaz@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 3000);

  // Favorite shops & deals: strict owner isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoriteShops").doc("shop_live").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      state: "Lagos",
      city: "Ikeja",
      savedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favoriteShops").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoriteShops").doc("shop_live").update({ city: "Abuja" })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoriteDeals").doc("l1").set({
      listingId: "l1",
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      title: "iPhone 14 Pro 256GB",
      condition: "UK Used",
      priceNgn: 780000,
      savedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favoriteDeals").doc("l1").get());

  // Watchlist targetPriceNgn create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("w_target").set({
      gadgetName: "iPhone 14",
      brand: "Apple",
      category: "Phone",
      latestUkMin: 550000,
      latestUkMax: 620000,
      latestFairlyMin: 460000,
      latestFairlyMax: 520000,
      marketTrend: "falling",
      pricePoints: ["1730000000000|585000|490000"],
      targetPriceNgn: 560000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("w_target").update({
      targetPriceNgn: 540000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Seller mark-sold rule + approved collectionGroup("listings") + collectionGroup("reviews")
  await assertSucceeds(aliceDb.collection("shops").doc("shop_live").set(validShop(ALICE_UID, { deliveryAvailable: true })));
  await assertSucceeds(
    adminDb.collection("shops").doc("shop_live").update({ status: "approved", verified: true, updatedAt: new Date(Date.now() - 2000) })
  );
  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_live").collection("listings").doc("l_stock").set({
      shopId: "shop_live",
      shopName: "Apex Tech Plaza",
      ownerUid: ALICE_UID,
      title: "MacBook Pro M1",
      condition: "UK Used",
      priceNgn: 920000,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Owner CANNOT self-approve pending listing
  await assertFails(
    aliceDb.collection("shops").doc("shop_live").collection("listings").doc("l_stock").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Admin approves listing
  await assertSucceeds(
    adminDb.collection("shops").doc("shop_live").collection("listings").doc("l_stock").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Signed-in users can query approved deals via collectionGroup("listings")
  await assertSucceeds(
    bobDb.collectionGroup("listings").where("status", "==", "approved").get()
  );
  // Bob CANNOT mark Alice's listing sold
  await assertFails(
    bobDb.collection("shops").doc("shop_live").collection("listings").doc("l_stock").update({
      status: "sold",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Owner CAN mark own approved listing sold
  await assertSucceeds(
    aliceDb.collection("shops").doc("shop_live").collection("listings").doc("l_stock").update({
      status: "sold",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // collectionGroup("reviews") read allowed for signed-in users
  await assertSucceeds(
    bobDb.collection("shops").doc("shop_live").collection("reviews").doc(BOB_UID).set({
      authorUid: BOB_UID,
      authorName: "Bob",
      rating: 5,
      comment: "Great shop!",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collectionGroup("reviews").get());
});
