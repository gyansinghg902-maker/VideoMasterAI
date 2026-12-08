
const express = require("express");
const cors = require("cors");
const Razorpay = require("razorpay");
const crypto = require("crypto");
const admin = require("firebase-admin");
require("dotenv").config();

const app = express();
app.use(cors());
app.use(express.json());

const plans = {
  credits_5: { amount: 2000, credits: 5 },
  credits_15: { amount: 5000, credits: 15 },
  credits_30: { amount: 10000, credits: 30 },
  credits_60: { amount: 15000, credits: 60 }
};

if (!process.env.FIREBASE_SERVICE_ACCOUNT_JSON) {
  throw new Error("Firebase service account is missing");
}

const serviceAccount = JSON.parse(
  process.env.FIREBASE_SERVICE_ACCOUNT_JSON
);

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount)
});

const db = admin.firestore();

const razorpay = new Razorpay({
  key_id: process.env.RAZORPAY_KEY_ID,
  key_secret: process.env.RAZORPAY_KEY_SECRET
});

// Verify Firebase login token
async function authenticate(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    const token = header.startsWith("Bearer ")
      ? header.slice(7)
      : null;

    if (!token) {
      return res.status(401).json({ error: "Login required" });
    }

    req.user = await admin.auth().verifyIdToken(token);
    next();
  } catch (error) {
    return res.status(401).json({ error: "Invalid login token" });
  }
}

app.get("/", (req, res) => {
  res.send("Video Master AI Payment Backend Running");
});

// Create order for logged-in user
app.post("/create-order", authenticate, async (req, res) => {
  try {
    const plan = plans[req.body.plan];

    if (!plan) {
      return res.status(400).json({ error: "Invalid plan" });
    }

    const order = await razorpay.orders.create({
      amount: plan.amount,
      currency: "INR",
      receipt: "vma_" + Date.now(),
      notes: {
        uid: req.user.uid,
        plan: req.body.plan
      }
    });

    res.json({
      order_id: order.id,
      amount: order.amount,
      currency: order.currency,
      key_id: process.env.RAZORPAY_KEY_ID
    });
  } catch (error) {
    console.error("Create order error:", error.message);
    res.status(500).json({ error: "Order creation failed" });
  }
});

// Verify payment and add credits once
app.post("/verify-payment", authenticate, async (req, res) => {
  try {
    const {
      razorpay_order_id,
      razorpay_payment_id,
      razorpay_signature
    } = req.body;

    if (
      !razorpay_order_id ||
      !razorpay_payment_id ||
      !razorpay_signature
    ) {
      return res.status(400).json({ verified: false });
    }

    const expected = crypto
      .createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
      .update(razorpay_order_id + "|" + razorpay_payment_id)
      .digest("hex");

    const a = Buffer.from(expected, "hex");
    const b = Buffer.from(razorpay_signature, "hex");

    if (
      a.length !== b.length ||
      !crypto.timingSafeEqual(a, b)
    ) {
      return res.status(400).json({ verified: false });
    }

    const order = await razorpay.orders.fetch(razorpay_order_id);
    const payment = await razorpay.payments.fetch(razorpay_payment_id);

    const uid = req.user.uid;
    const planId = order.notes && order.notes.plan;
    const plan = plans[planId];

    if (
      !plan ||
      order.notes.uid !== uid ||
      order.amount !== plan.amount ||
      order.currency !== "INR" ||
      payment.order_id !== order.id ||
      payment.amount !== plan.amount ||
      payment.currency !== "INR" ||
      payment.status !== "captured"
    ) {
      return res.status(400).json({ verified: false });
    }

    const userRef = db.collection("users").doc(uid);
    const paymentRef = db.collection("payments").doc(razorpay_payment_id);

    const result = await db.runTransaction(async (transaction) => {
      const paymentDoc = await transaction.get(paymentRef);

      if (paymentDoc.exists) {
        return { alreadyCredited: true };
      }

      const userDoc = await transaction.get(userRef);

      if (!userDoc.exists) {
        throw new Error("User profile not found");
      }

      transaction.update(userRef, {
        credits: admin.firestore.FieldValue.increment(plan.credits),
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      transaction.set(paymentRef, {
        uid,
        orderId: order.id,
        paymentId: payment.id,
        plan: planId,
        credits: plan.credits,
        amount: plan.amount,
        status: "credited",
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });

      return { alreadyCredited: false };
    });

    res.json({
      verified: true,
      creditsAdded: result.alreadyCredited ? 0 : plan.credits,
      alreadyCredited: result.alreadyCredited
    });
  } catch (error) {
    console.error("Payment verification error:", error.message);
    res.status(500).json({ verified: false });
  }
});

const PORT = process.env.PORT || 10000;

app.listen(PORT, "0.0.0.0", () => {
  console.log("Video Master AI backend started on port " + PORT);
});
