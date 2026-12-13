const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_camp_123";
const BOB_UID = "bob_camp_456";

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

test("Unauthenticated users: denied on all Camp Cleaner collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/stock_movements`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/settings/store`).get());
});

test("Cross-user isolation: Alice cannot read or write Bob's store, products, or transactions", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/settings/store`).set({
      userId: BOB_UID,
      storeName: "Bob Cleaner",
      phone: "0812000000",
      addressText: "Jl. Bob No. 1",
      receiptFooter: "Terima kasih",
      printerName: "",
      printerAddress: "",
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/products/prod_bob`).set({
      userId: BOB_UID,
      name: "Sabun Sepatu",
      sku: "CC-01",
      category: "Cairan",
      unit: "botol",
      costPrice: 20000,
      sellingPrice: 35000,
      stockQty: 15,
      minStockAlert: 5,
      createdAt: past,
      updatedAt: past,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.doc(`users/${BOB_UID}/settings/store`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/products`).get());
  await assertFails(
    alice.doc(`users/${BOB_UID}/products/prod_bob`).update({
      sellingPrice: 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(alice.doc(`users/${BOB_UID}/products/prod_bob`).delete());
});

test("StoreProfile: create, update with Maps coordinates, and reject invalid fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const storeRef = alice.doc(`users/${ALICE_UID}/settings/store`);

  await assertSucceeds(
    storeRef.set({
      userId: ALICE_UID,
      storeName: "Camp Cleaner Pusat",
      phone: "08123456789",
      addressText: "Jl. Merdeka No. 10, Bandung",
      receiptFooter: "Terima kasih telah berbelanja di Camp Cleaner!",
      printerName: "",
      printerAddress: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update adding storeLat & storeLng
  await assertSucceeds(
    storeRef.update({
      storeLat: -6.9175,
      storeLng: 107.6191,
      printerName: "RPP02N",
      printerAddress: "00:11:22:33:44:55",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong settingId
  await assertFails(
    alice.doc(`users/${ALICE_UID}/settings/other`).set({
      userId: ALICE_UID,
      storeName: "Invalid",
      phone: "",
      addressText: "",
      receiptFooter: "",
      printerName: "",
      printerAddress: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range latitude
  await assertFails(
    storeRef.update({
      storeLat: 120.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Product: create, price setting, stock decrement, photo update, and security bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const prodRef = alice.doc(`users/${ALICE_UID}/products/prod_1`);

  await assertSucceeds(
    prodRef.set({
      userId: ALICE_UID,
      name: "Camp Cleaner Foam 250ml",
      sku: "CC-FOAM-250",
      category: "Pembersih",
      unit: "botol",
      costPrice: 25000,
      sellingPrice: 45000,
      stockQty: 20,
      minStockAlert: 5,
      photoBase64: "data:image/jpeg;base64,/9j/4AAQ",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Quick price setting update
  await assertSucceeds(
    prodRef.update({
      costPrice: 26000,
      sellingPrice: 48000,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Stock update (simulating FieldValue.increment(-3) resolved to 17)
  await assertSucceeds(
    prodRef.update({
      stockQty: 17,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative stock
  await assertFails(
    prodRef.update({
      stockQty: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    alice.doc(`users/${ALICE_UID}/products/prod_2`).set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Sikat Premium",
      sku: "CC-BRUSH",
      category: "Alat",
      unit: "pcs",
      costPrice: 10000,
      sellingPrice: 20000,
      stockQty: 10,
      minStockAlert: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    prodRef.update({
      stockQty: 16,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // List query succeeds for owner
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/products`).get());
});

test("StockMovement: create succeeds, update fails (immutable log)", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const movRef = alice.doc(`users/${ALICE_UID}/stock_movements/mov_1`);

  await assertSucceeds(
    movRef.set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Camp Cleaner Foam 250ml",
      movementType: "IN",
      quantityDelta: 10,
      stockBefore: 10,
      stockAfter: 20,
      note: "Restok supplier",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  await assertFails(movRef.update({ note: "Tampered" }));
});

test("SaleTransaction: create with delivery Maps pin, void terminal lock, and delete denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const txRef = alice.doc(`users/${ALICE_UID}/transactions/tx_1`);

  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      receiptNumber: "CC-20261213-001",
      items: [
        {
          productId: "prod_1",
          productName: "Camp Cleaner Foam 250ml",
          unit: "botol",
          unitPrice: 48000,
          qty: 2,
          lineTotal: 96000,
        },
      ],
      subtotal: 96000,
      discount: 0,
      totalAmount: 96000,
      paidAmount: 100000,
      changeAmount: 4000,
      paymentMethod: "TUNAI",
      customerName: "Budi Santoso",
      customerPhone: "081299988877",
      deliveryAddress: "Jl. Asia Afrika No. 8",
      deliveryLat: -6.9211,
      deliveryLng: 107.6075,
      status: "COMPLETED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Voiding COMPLETED -> VOID succeeds
  await assertSucceeds(
    txRef.update({
      status: "VOID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: VOID -> COMPLETED rejected
  await assertFails(
    txRef.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete denied
  await assertFails(txRef.delete());
});
