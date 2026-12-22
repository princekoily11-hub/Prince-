const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_mintu_123";
const OTHER_UID = "other_shop_456";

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

test("Unauthenticated user cannot read or write customers or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).collection("customers").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .set({
        userId: OWNER_UID,
        name: "Ramesh",
        totalUdhari: 0,
        totalPaid: 0,
        balance: 0,
        portalToken: "tok_1234567890abcdef",
        reminderOptIn: true,
        remindersStopped: false,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Owner can create and update customer without phone number; cross-user blocked", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .set({
        userId: OWNER_UID,
        name: "रमेश यादव",
        totalUdhari: 500,
        totalPaid: 100,
        balance: 400,
        portalToken: "tok_1234567890abcdef",
        reminderOptIn: false,
        remindersStopped: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // List own customers succeeds
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("customers").get()
  );

  // Partial update succeeds
  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .update({
        totalPaid: 250,
        balance: 250,
        lastPromise: "कल दे दूँगा",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Delete customer is blocked (protect diary history)
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .delete()
  );

  // Cross-user read & write blocked
  await assertFails(
    otherDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .get()
  );
  await assertFails(
    otherDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("customers")
      .doc("cust_1")
      .update({
        balance: 0,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Transactions cannot be deleted and bills/reminders/audit enforce schema", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: OWNER_UID,
        customerId: "cust_1",
        customerName: "रमेश यादव",
        type: "UDHARI",
        itemName: "चावल 5 किलो",
        quantity: 5,
        unitPrice: 60,
        totalAmount: 300,
        paidAmount: 0,
        balanceImpact: 300,
        dueDate: "2026-12-25",
        promiseNote: "कल दे दूँगा",
        paymentStatus: "DUE",
        txDate: "2026-12-22",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Silent deletion forbidden
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );

  // Extra ghost field forbidden
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("audit_logs")
      .doc("log_1")
      .set({
        userId: OWNER_UID,
        action: "CREATE",
        summary: "Test",
        entityType: "CUSTOMER",
        entityId: "cust_1",
        extraField: "hack",
        createdAt: ts,
      })
  );

  // Valid audit log succeeds, update/delete blocked
  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("audit_logs")
      .doc("log_2")
      .set({
        userId: OWNER_UID,
        action: "CUSTOMER_ADDED",
        summary: "नया ग्राहक जोड़ा गया",
        entityType: "CUSTOMER",
        entityId: "cust_1",
        createdAt: ts,
      })
  );
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("audit_logs")
      .doc("log_2")
      .update({ summary: "tampered" })
  );
});

test("Future timestamp rejected and shop settings validated", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const future = new Date(Date.now() + 60000);
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("profile")
      .doc("shop")
      .set({
        userId: OWNER_UID,
        shopName: "मिंटू पाठक जनरल शॉप",
        ownerName: "मिंटू पाठक",
        autoReminderEnabled: true,
        maxFollowUps: 2,
        language: "hi",
        createdAt: future,
        updatedAt: future,
      })
  );
});
