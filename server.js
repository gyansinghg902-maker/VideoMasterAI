
const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");
const Razorpay = require("razorpay");
const crypto = require("crypto");

const app = express();
app.use(cors());
app.use(express.json({ limit: "15mb" }));

// ===============================
// FIREBASE ADMIN
// ===============================

if (!admin.apps.length) {
    const serviceAccount = JSON.parse(
        process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "{}"
    );

    if (!serviceAccount.project_id) {
        throw new Error("Firebase Service Account missing");
    }

    admin.initializeApp({
        credential: admin.credential.cert(serviceAccount)
    });
}

const db = admin.firestore();

// ===============================
// RAZORPAY
// ===============================

const razorpay = new Razorpay({
    key_id: process.env.RAZORPAY_KEY_ID,
    key_secret: process.env.RAZORPAY_KEY_SECRET
});

// ===============================
// CREDIT PLANS
// ===============================

const PLANS = {
    p_20: { price: 2000, credits: 5 },
    p_50: { price: 5000, credits: 15 },
    p_100: { price: 10000, credits: 30 },
    p_150: { price: 15000, credits: 60 },
    p_200: { price: 20000, days: 30 },
    p_999: { price: 99900, days: 365 }
};

// ===============================
// AUTHENTICATION
// ===============================

async function authenticate(req, res, next) {
    try {
        const header = req.headers.authorization || "";
        const token = header.startsWith("Bearer ")
            ? header.substring(7)
            : "";

        if (!token) {
            return res.status(401).json({
                error: "Login required"
            });
        }

        const decoded = await admin.auth().verifyIdToken(token);
        req.uid = decoded.uid;
        next();

    } catch (error) {
        return res.status(401).json({
            error: "Invalid login token"
        });
    }
}

// ===============================
// HEALTH CHECK
// ===============================

app.get("/", (req, res) => {
    res.json({
        status: "running",
        app: "Video Master AI",
        developer: "DJ Gyan Singh"
    });
});

// ===============================
// USER WALLET
// ===============================

app.get("/api/credits", authenticate, async (req, res) => {
    try {
        const ref = db.collection("users").doc(req.uid);

        const result = await db.runTransaction(async (tx) => {
            const snap = await tx.get(ref);

            if (!snap.exists) {
                const data = {
                    credits: 5,
                    activePlan: "free",
                    welcomeBonusClaimed: true,
                    createdAt: admin.firestore.FieldValue.serverTimestamp()
                };

                tx.set(ref, data);
                return data;
            }

            return snap.data();
        });

        res.json(result);

    } catch (error) {
        res.status(500).json({ error: "Wallet unavailable" });
    }
});

// ===============================
// CREATE RAZORPAY ORDER
// ===============================

app.post("/api/payment/create-order", authenticate, async (req, res) => {
    try {
        const { planId } = req.body;
        const plan = PLANS[planId];

        if (!plan) {
            return res.status(400).json({
                error: "Invalid plan"
            });
        }

        const order = await razorpay.orders.create({
            amount: plan.price,
            currency: "INR",
            receipt: crypto.randomUUID(),
            notes: {
                uid: req.uid,
                planId: planId
            }
        });

        res.json({
            orderId: order.id,
            amount: order.amount,
            currency: order.currency,
            keyId: process.env.RAZORPAY_KEY_ID
        });

    } catch (error) {
        res.status(500).json({
            error: "Order creation failed"
        });
    }
});

// ===============================
// VERIFY PAYMENT AND ADD CREDITS
// ===============================

app.post("/api/payment/verify", authenticate, async (req, res) => {
    try {
        const {
            razorpay_order_id,
            razorpay_payment_id,
            razorpay_signature,
            planId
        } = req.body;

        const plan = PLANS[planId];

        if (!plan || !razorpay_order_id ||
            !razorpay_payment_id || !razorpay_signature) {
            return res.status(400).json({
                error: "Invalid payment details"
            });
        }

        const expectedSignature = crypto
            .createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
            .update(razorpay_order_id + "|" + razorpay_payment_id)
            .digest("hex");

        const signatureBuffer = Buffer.from(expectedSignature);
        const suppliedBuffer = Buffer.from(razorpay_signature);

        if (
            signatureBuffer.length !== suppliedBuffer.length ||
            !crypto.timingSafeEqual(signatureBuffer, suppliedBuffer)
        ) {
            return res.status(400).json({
                error: "Payment verification failed"
            });
        }

        const payment = await razorpay.payments.fetch(
            razorpay_payment_id
        );

        if (
            payment.status !== "captured" ||
            payment.order_id !== razorpay_order_id ||
            payment.amount !== plan.price ||
            payment.currency !== "INR"
        ) {
            return res.status(400).json({
                error: "Payment not captured or amount mismatch"
            });
        }

        const order = await razorpay.orders.fetch(razorpay_order_id);

        if (
            order.status !== "paid" ||
            order.notes?.uid !== req.uid ||
            order.notes?.planId !== planId
        ) {
            return res.status(400).json({
                error: "Order ownership or status invalid"
            });
        }

        const paymentRef = db.collection("payments")
            .doc(razorpay_payment_id);

        const userRef = db.collection("users").doc(req.uid);

        const wallet = await db.runTransaction(async (tx) => {
            const oldPayment = await tx.get(paymentRef);

            if (oldPayment.exists) {
                throw new Error("PAYMENT_ALREADY_USED");
            }

            const userSnap = await tx.get(userRef);
            const current = userSnap.exists ? userSnap.data() : {};

            const update = {
                credits: (current.credits || 0) + (plan.credits || 0),
                activePlan: plan.days ? planId : "credits"
            };

            if (plan.days) {
                const now = Date.now();
                const oldExpiry = current.unlimitedUntilEpochMs || 0;

                update.unlimitedUntilEpochMs =
                    Math.max(now, oldExpiry) +
                    plan.days * 24 * 60 * 60 * 1000;
            }

            tx.set(userRef, update, { merge: true });

            tx.create(paymentRef, {
                uid: req.uid,
                planId,
                amount: plan.price,
                paymentId: razorpay_payment_id,
                orderId: razorpay_order_id,
                createdAt: admin.firestore.FieldValue.serverTimestamp()
            });

            return update;
        });

        res.json({
            success: true,
            wallet
        });

    } catch (error) {
        res.status(400).json({
            error: error.message === "PAYMENT_ALREADY_USED"
                ? "Payment already processed"
                : "Payment verification failed"
        });
    }
});

// ===============================
// AI VIDEO GENERATION STATUS
// ===============================

app.get("/api/ai/status", (req, res) => {
    res.json({
        available: false,
        message: "AI Provider API configuration required"
    });
});

// ===============================
// START SERVER
// ===============================

const PORT = process.env.PORT || 3000;

app.listen(PORT, "0.0.0.0", () => {
    console.log("Video Master AI backend started");
});
