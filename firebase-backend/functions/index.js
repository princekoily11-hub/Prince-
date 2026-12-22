const functions = require("firebase-functions");
const admin = require("firebase-admin");
const crypto = require("crypto");

admin.initializeApp();
const db = admin.firestore();

// NOTE: Set the exact named Firestore database ID if using Enterprise/named DB:
// const db = admin.firestore("ai-studio-android-mintuai-ae092e3b-e1f4-451b-ac22-666a930d23b3");

/**
 * 1. Secure private customer portal endpoint.
 * Validates expiring access token server-side and returns ONLY that single customer's data.
 */
exports.getCustomerPortal = functions.https.onRequest(async (req, res) => {
  res.set("Access-Control-Allow-Origin", "*");
  if (req.method === "OPTIONS") return res.status(204).send("");

  const token = String(req.query.token || "").trim();
  if (!token || token.length < 16) {
    return res.status(400).json({ error: "अमान्य निजी लिंक।" });
  }

  const custSnap = await db.collectionGroup("customers")
    .where("portalToken", "==", token)
    .limit(1)
    .get();

  if (custSnap.empty) {
    return res.status(404).json({ error: "लिंक नहीं मिला या बदल दिया गया है।" });
  }

  const doc = custSnap.docs[0];
  const customer = doc.data();
  if (customer.portalTokenExpiresAt && new Date(customer.portalTokenExpiresAt) < new Date()) {
    return res.status(403).json({ error: "इस लिंक की अवधि समाप्त हो गई है।" });
  }

  const userRef = doc.ref.parent.parent;
  const [settingsSnap, billsSnap, txSnap] = await Promise.all([
    userRef.collection("profile").doc("shop").get(),
    userRef.collection("bills").where("customerId", "==", doc.id).get(),
    userRef.collection("transactions").where("customerId", "==", doc.id).get(),
  ]);

  const settings = settingsSnap.exists ? settingsSnap.data() : {};
  return res.json({
    shopName: settings.shopName || "मिंटू पाठक जनरल शॉप",
    upiId: settings.upiId || "",
    customer: {
      name: customer.name,
      totalUdhari: customer.totalUdhari || 0,
      totalPaid: customer.totalPaid || 0,
      balance: customer.balance || 0,
      nextDueDate: customer.nextDueDate || "",
    },
    bills: billsSnap.docs.map((d) => ({
      billNumber: d.data().billNumber,
      billDate: d.data().billDate,
      itemsSummary: d.data().itemsSummary,
      grandTotal: d.data().grandTotal,
      paidAmount: d.data().paidAmount,
      remainingAmount: d.data().remainingAmount,
      paymentStatus: d.data().paymentStatus,
    })),
    transactions: txSnap.docs.map((d) => ({
      type: d.data().type,
      itemName: d.data().itemName,
      totalAmount: d.data().totalAmount,
      paymentStatus: d.data().paymentStatus,
      paymentRef: d.data().paymentRef || "",
      txDate: d.data().txDate,
    })),
  });
});

/**
 * 2. Customer submits a UPI UTR / payment reference.
 * IMPORTANT: Never marks payment successful automatically! Status = PENDING_VERIFICATION.
 */
exports.submitPaymentReference = functions.https.onRequest(async (req, res) => {
  res.set("Access-Control-Allow-Origin", "*");
  res.set("Access-Control-Allow-Headers", "Content-Type");
  if (req.method === "OPTIONS") return res.status(204).send("");
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });

  const { token, paymentRef, amount } = req.body || {};
  const cleanRef = String(paymentRef || "").trim().slice(0, 100);
  const amt = Number(amount || 0);
  if (!token || !cleanRef || !(amt > 0)) {
    return res.status(400).json({ error: "कृपया सही लिंक, UTR नंबर और रकम भेजें।" });
  }

  const custSnap = await db.collectionGroup("customers")
    .where("portalToken", "==", String(token))
    .limit(1)
    .get();
  if (custSnap.empty) return res.status(404).json({ error: "अमान्य ग्राहक लिंक।" });

  const custDoc = custSnap.docs[0];
  const cust = custDoc.data();
  const userRef = custDoc.ref.parent.parent;

  // Duplicate reference protection
  const dup = await userRef.collection("transactions")
    .where("paymentRef", "==", cleanRef)
    .limit(1)
    .get();
  if (!dup.empty) {
    return res.status(409).json({ error: "यह रेफरेंस नंबर पहले से दर्ज है।" });
  }

  const now = admin.firestore.FieldValue.serverTimestamp();
  await userRef.collection("transactions").add({
    userId: cust.userId,
    customerId: custDoc.id,
    customerName: cust.name,
    type: "PAYMENT",
    itemName: "UPI भुगतान रेफरेंस (मालिक जांच बाकी)",
    quantity: 1,
    unitPrice: amt,
    totalAmount: amt,
    paidAmount: amt,
    balanceImpact: 0,
    dueDate: "",
    promiseNote: "",
    paymentRef: cleanRef,
    paymentStatus: "PENDING_VERIFICATION",
    txDate: new Date().toISOString().slice(0, 10),
    billId: "",
    createdAt: now,
    updatedAt: now,
  });

  return res.json({ ok: true, status: "PENDING_VERIFICATION" });
});

/**
 * 3. Authorized Payment Provider Webhook (e.g., Razorpay / Cashfree / PhonePe).
 * Requires PAYMENT_WEBHOOK_SECRET environment variable — never uses hardcoded secrets!
 */
exports.paymentProviderWebhook = functions.https.onRequest(async (req, res) => {
  const secret = process.env.PAYMENT_WEBHOOK_SECRET;
  if (!secret) {
    return res.status(503).json({ error: "PAYMENT_WEBHOOK_SECRET is not configured." });
  }
  const signature = req.get("x-razorpay-signature") || "";
  const expected = crypto.createHmac("sha256", secret).update(req.rawBody || "").digest("hex");
  if (!crypto.timingSafeEqual(Buffer.from(signature), Buffer.from(expected))) {
    return res.status(401).json({ error: "Invalid webhook signature" });
  }
  // Verify event payload, match unique order/payment ID, mark CONFIRMED transactionally.
  return res.json({ received: true });
});

/**
 * 4. Scheduled daily due-date reminder check (respects opt-in and follow-up limits).
 * External SMS/Voice provider credentials (if enabled) must be read from process.env.
 */
exports.scheduledDueReminders = functions.pubsub
  .schedule("every day 09:00")
  .timeZone("Asia/Kolkata")
  .onRun(async () => {
    const today = new Date().toISOString().slice(0, 10);
    const dueSnap = await db.collectionGroup("customers")
      .where("nextDueDate", "==", today)
      .where("reminderOptIn", "==", true)
      .where("remindersStopped", "==", false)
      .get();

    const batch = db.batch();
    for (const doc of dueSnap.docs) {
      const cust = doc.data();
      if ((cust.balance || 0) <= 0) continue;
      const userRef = doc.ref.parent.parent;
      const remRef = userRef.collection("reminders").doc();
      batch.set(remRef, {
        userId: cust.userId,
        customerId: doc.id,
        customerName: cust.name,
        customerPhone: cust.phone || "",
        channel: "OWNER_ALERT",
        status: "SCHEDULED",
        dueDate: today,
        promiseNote: cust.lastPromise || "",
        followUpCount: 1,
        messagePreview: `${cust.name} का आज ${cust.balance} रुपये का भुगतान देय है।`,
        portalLink: "",
        amountDue: cust.balance,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
    await batch.commit();
  });
