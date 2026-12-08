
const express = require("express");
const cors = require("cors");
const Razorpay = require("razorpay");
const crypto = require("crypto");
const admin = require("firebase-admin");
require("dotenv").config();

const app = express();

app.use(cors());
app.use(express.json());

const PORT = process.env.PORT || 10000;

// ALL VIDEO MASTER AI PLANS
const plans = {
  credits_5: {
    amount: 2000,
    credits: 5,
    type: "credits"
  },
  credits_15: {
    amount: 5000,
    credits: 15,
    type: "credits"
  },
  credits_30: {
    amount: 10000,
    credits: 30,
    type: "credits"
  },
  credits_60: {
    amount: 15000,
    credits: 60,
    type: "credits"
  },
  monthly_unlimited: {
    amount: 20000,
    credits: 0,
    type: "monthly",
    durationDays: 30
  },
  yearly_unlimited: {
    amount: 99900,
    credits: 0,
    type: "yearly",
    durationDays: 365
  }
};

// CHECK REQUIRED ENVIRONMENT VARIABLES
if (
  !process.env.RAZORPAY_KEY_ID ||
  !process.env.RAZORPAY_KEY_SECRET ||
  !process.env.FIREBASE_SERVICE_ACCOUNT_JSON
) {
  throw new Error("Required environment variables are missing");
}

// FIREBASE ADMIN
const serviceAccount = JSON.parse(
  process.env.FIREBASE_SERVICE_ACCOUNT_JSON
);

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount)
});

const db = admin.firestore();

// RAZORPAY
const razorpay = new Razorpay({
  key_id: process.env.RAZORPAY_KEY_ID,
  key_secret: process.env.RAZORPAY_KEY_SECRET
});

// FIREBASE AUTHENTICATION
async function authenticate(req, res, next) {
  try {
    const authHeader = req.headers.authorization || "";

    if (!authHeader.startsWith("Bearer ")) {
      return res.status(401).json({
        error: "Login required"
      });
    }

    const token = authHeader.substring(7);

    req.user = await admin.auth().verifyIdToken(token);

    next();
  } catch (error) {
    return res.status(401).json({
      error: "Invalid Firebase login"
    });
  }
}

// HEALTH CHECK
app.get("/", (req, res) => {
  res.send("Video Master AI Payment Backend Running");
});

// GET AVAILABLE PLANS
app.get("/plans", (req, res) => {
  const result = {};

  for (const [id, plan] of Object.entries(plans)) {
    result[id] = {
      amount: plan.amount,
      credits: plan.credits,
      type: plan.type,
      durationDays: plan.durationDays || null,
      currency: "INR"
    };
  }

  res.json(result);
});

// CREATE RAZORPAY ORDER
app.post("/create-order", authenticate, async (req, res) => {
  try {
    const planId = req.body.plan;
    const plan = plans[planId];

    if (!plan) {
      return res.status(400).json({
        error: "Invalid plan"
      });
    }

    const order = await razorpay.orders.create({
      amount: plan.amount,
      currency: "INR",
      receipt: "vma_" + Date.now(),
      notes: {
        uid: req.user.uid,
        plan: planId
      }
    });

    res.json({
      order_id: order.id,
      amount: order.amount,
      currency: order.currency,
      key_id: process.env.RAZORPAY_KEY_ID,
      plan: planId
    });

  } catch (error) {
    console.error("Order error:", error.message);

    res.status(500).json({
      error: "Order creation failed"
    });
  }
});

// VERIFY PAYMENT AND ACTIVATE PLAN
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
      return res.status(400).json({
        verified: false,
        error: "Payment details missing"
      });
    }

    // VERIFY RAZORPAY SIGNATURE
    const expectedSignature = crypto
      .createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
      .update(
        razorpay_order_id + "|" + razorpay_payment_id
      )
      .digest("hex");

    const expected = Buffer.from(expectedSignature, "hex");
    const received = Buffer.from(razorpay_signature, "hex");

    if (
      expected.length !== received.length ||
      !crypto.timingSafeEqual(expected, received)
    ) {
      return res.status(400).json({
        verified: false,
        error: "Invalid payment signature"
      });
    }

    // FETCH ORDER AND PAYMENT FROM RAZORPAY
    const order = await razorpay.orders.fetch(
      razorpay_order_id
    );

    const payment = await razorpay.payments.fetch(
      razorpay_payment_id
    );

    const uid = req.user.uid;
    const planId = order.notes && order.notes.plan;
    const plan = plans[planId];

    // CHECK ORDER, USER, AMOUNT AND PAYMENT STATUS
    if (
      !plan ||
      !order.notes ||
      order.notes.uid !== uid ||
      order.amount !== plan.amount ||
      order.currency !== "INR" ||
      payment.order_id !== order.id ||
      payment.amount !== plan.amount ||
      payment.currency !== "INR" ||
      payment.status !== "captured"
    ) {
      return res.status(400).json({
        verified: false,
        error: "Payment details do not match"
      });
    }

    const userRef = db.collection("users").doc(uid);

    const paymentRef = db
      .collection("payments")
      .doc(razorpay_payment_id);

    // FIRESTORE TRANSACTION: CREDIT ONLY ONCE
    const result = await db.runTransaction(async (transaction) => {
      const paymentDoc = await transaction.get(paymentRef);

      if (paymentDoc.exists) {
        return {
          alreadyCredited: true,
          plan: planId
        };
      }

      const userDoc = await transaction.get(userRef);

      if (!userDoc.exists) {
        throw new Error("Firebase user profile not found");
      }

      const userData = userDoc.data();
      const updates = {
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      };

      if (plan.type === "credits") {
        updates.credits =
          admin.firestore.FieldValue.increment(plan.credits);
      } else {
        // SUBSCRIPTION EXPIRY
        const now = Date.now();

        const oldExpiry = userData.subscriptionExpiresAt
          ? userData.subscriptionExpiresAt.toMillis()
          : 0;

        const startFrom = Math.max(now, oldExpiry);

        const expiry = new Date(
          startFrom + plan.durationDays * 24 * 60 * 60 * 1000
        );

        updates.subscriptionPlan = plan.type;
        updates.subscriptionExpiresAt =
          admin.firestore.Timestamp.fromDate(expiry);
        updates.isUnlimited = true;
      }

      transaction.update(userRef, updates);

      transaction.set(paymentRef, {
        uid: uid,
        orderId: order.id,
        paymentId: payment.id,
        plan: planId,
        type: plan.type,
        credits: plan.credits,
        amount: plan.amount,
        currency: "INR",
        status: "credited",
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });

      return {
        alreadyCredited: false,
        plan: planId
      };
    });

    return res.json({
      verified: true,
      alreadyCredited: result.alreadyCredited,
      creditsAdded: result.alreadyCredited ? 0 : plan.credits,
      plan: planId,
      message: result.alreadyCredited
        ? "Payment already processed"
        : "Payment successful"
    });

  } catch (error) {
    console.error("Payment verification error:", error.message);

    res.status(500).json({
      verified: false,
      error: "Payment verification failed"
    });
  }
});

// START SERVER
app.listen(PORT, "0.0.0.0", () => {
  console.log(
    "Video Master AI backend started on port " + PORT
  );
});
