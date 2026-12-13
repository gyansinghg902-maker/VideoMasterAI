// Video Master AI by DJ Gyan Singh
// Firebase + Razorpay + Replicate + Jamendo
// Node.js 18+

const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");
const Razorpay = require("razorpay");
const crypto = require("crypto");
const multer = require("multer");

const app = express();

app.use(cors());
app.use(express.json({ limit: "2mb" }));

const PORT = Number(process.env.PORT || 10000);
const MODEL = "bytedance/seedance-1-pro";

const OWNER_UID =
  process.env.OWNER_UID || "1EJ2bv2NlShQFagvjwqKQvKLLKp1";

const AI_CREDIT_COST = Math.max(
  1,
  Number(process.env.AI_VIDEO_CREDIT_COST || 1)
);

const PLANS = {
  p_20: { price: 2000, credits: 5 },
  p_50: { price: 5000, credits: 15 },
  p_100: { price: 10000, credits: 30 },
  p_150: { price: 15000, credits: 60 },
  p_200: { price: 20000, days: 30 },
  p_999: { price: 99900, days: 365 }
};

// Environment variables
function requireEnv(name) {
  if (!process.env[name]) {
    throw new Error("Missing environment variable: " + name);
  }
}

// Owner check
function isOwner(uid) {
  return uid === OWNER_UID;
}

// Firebase Admin
requireEnv("FIREBASE_SERVICE_ACCOUNT_JSON");

if (!admin.apps.length) {
  const serviceAccount = JSON.parse(
    process.env.FIREBASE_SERVICE_ACCOUNT_JSON
  );

  admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
  });
}

const db = admin.firestore();

// Razorpay - initialize when needed
let razorpayInstance = null;

function getRazorpay() {
  requireEnv("RAZORPAY_KEY_ID");
  requireEnv("RAZORPAY_KEY_SECRET");

  if (!razorpayInstance) {
    razorpayInstance = new Razorpay({
      key_id: process.env.RAZORPAY_KEY_ID,
      key_secret: process.env.RAZORPAY_KEY_SECRET
    });
  }

  return razorpayInstance;
}

// Image upload
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 2 * 1024 * 1024 },
  fileFilter: (_req, file, cb) => {
    if (!["image/jpeg", "image/png", "image/webp"].includes(file.mimetype)) {
      return cb(new Error("Only JPG, PNG and WEBP images allowed."));
    }
    cb(null, true);
  }
});

// Subscription unlimited check
function hasUnlimited(user) {
  return Number(user.unlimitedUntilEpochMs || 0) > Date.now();
}

// Output URL
function getOutputUrl(output) {
  if (typeof output === "string") return output;

  if (Array.isArray(output)) {
    return output.find(x => typeof x === "string") || null;
  }

  if (output && typeof output.url === "string") {
    return output.url;
  }

  return null;
}

// Firebase authentication
async function auth(req, res, next) {
  try {
    const header = req.headers.authorization || "";

    const token = header.startsWith("Bearer ")
      ? header.slice(7)
      : "";

    if (!token) {
      return res.status(401).json({
        error: "Login required."
      });
    }

    req.user = await admin.auth().verifyIdToken(token);

    req.isOwner = isOwner(req.user.uid);

    next();
  } catch (_error) {
    return res.status(401).json({
      error: "Invalid Firebase token."
    });
  }
}

// Create or update user
async function ensureUser(uid) {
  const ref = db.collection("users").doc(uid);

  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);

    if (!snap.exists) {
      tx.set(ref, {
        credits: 5,
        pendingAi: 0,
        activePlan: uid === OWNER_UID ? "owner" : "free",
        welcomeBonusClaimed: true,
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });
    } else {
      const user = snap.data() || {};
      const patch = {};

      if (typeof user.credits !== "number") {
        patch.credits = 0;
      }

      if (typeof user.pendingAi !== "number") {
        patch.pendingAi = 0;
      }

      if (uid === OWNER_UID && user.activePlan !== "owner") {
        patch.activePlan = "owner";
      }

      if (Object.keys(patch).length) {
        tx.update(ref, patch);
      }
    }
  });

  return ref;
}

// Health
app.get("/", (_req, res) => {
  res.json({
    ok: true,
    service: "Video Master AI by DJ Gyan Singh",
    version: "4.0",
    ownerUnlimited: true
  });
});

app.get("/health", (_req, res) => {
  res.json({ ok: true });
});

// Plans
app.get("/api/plans", (_req, res) => {
  const result = {};

  for (const [id, plan] of Object.entries(PLANS)) {
    result[id] = {
      amount: plan.price,
      credits: plan.credits || 0,
      days: plan.days || null,
      currency: "INR"
    };
  }

  res.json(result);
});

// Credits
app.get("/api/credits", auth, async (req, res) => {
  try {
    const ref = await ensureUser(req.user.uid);
    const snap = await ref.get();
    const user = snap.data() || {};

    const owner = req.isOwner;
    const subscriptionUnlimited = hasUnlimited(user);

    res.json({
      credits: Number(user.credits || 0),
      pendingAi: Number(user.pendingAi || 0),
      activePlan: owner ? "owner" : (user.activePlan || "free"),
      isOwner: owner,
      unlimited: owner || subscriptionUnlimited,
      unlimitedUntilEpochMs: owner
        ? null
        : (user.unlimitedUntilEpochMs || null),
      aiCreditCost: owner ? 0 : AI_CREDIT_COST
    });
  } catch (_error) {
    res.status(500).json({
      error: "Could not load credits."
    });
  }
});

// Create Razorpay order
app.post("/api/payment/create-order", auth, async (req, res) => {
  try {
    const { planId } = req.body || {};
    const plan = PLANS[planId];

    if (!plan) {
      return res.status(400).json({
        error: "Invalid plan."
      });
    }

    await ensureUser(req.user.uid);

    const razorpay = getRazorpay();

    const order = await razorpay.orders.create({
      amount: plan.price,
      currency: "INR",
      receipt: "vma_" + crypto.randomUUID().slice(0, 20),
      notes: {
        uid: req.user.uid,
        planId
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
      error: error.message
    });
  }
});

// Verify Razorpay payment
app.post("/api/payment/verify", auth, async (req, res) => {
  try {
    requireEnv("RAZORPAY_KEY_SECRET");

    const {
      razorpay_order_id,
      razorpay_payment_id,
      razorpay_signature,
      planId
    } = req.body || {};

    const plan = PLANS[planId];

    if (
      !plan ||
      !razorpay_order_id ||
      !razorpay_payment_id ||
      !razorpay_signature
    ) {
      return res.status(400).json({
        error: "Payment details missing."
      });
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
      return res.status(400).json({
        error: "Invalid signature."
      });
    }

    const razorpay = getRazorpay();

    const [order, payment] = await Promise.all([
      razorpay.orders.fetch(razorpay_order_id),
      razorpay.payments.fetch(razorpay_payment_id)
    ]);

    if (
      payment.status !== "captured" ||
      payment.order_id !== razorpay_order_id ||
      payment.amount !== plan.price ||
      payment.currency !== "INR" ||
      order.status !== "paid" ||
      order.notes?.uid !== req.user.uid ||
      order.notes?.planId !== planId
    ) {
      return res.status(400).json({
        error: "Payment mismatch."
      });
    }

    const userRef = await ensureUser(req.user.uid);

    const paymentRef = db
      .collection("payments")
      .doc(razorpay_payment_id);

    const result = await db.runTransaction(async tx => {
      const [pSnap, uSnap] = await Promise.all([
        tx.get(paymentRef),
        tx.get(userRef)
      ]);

      if (pSnap.exists) {
        return { alreadyProcessed: true };
      }

      const user = uSnap.data() || {};

      const update = {
        lastPaymentId: razorpay_payment_id,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      };

      if (plan.credits) {
        update.credits =
          Number(user.credits || 0) + plan.credits;

        update.activePlan = planId;
      } else {
        update.unlimitedUntilEpochMs =
          Math.max(
            Date.now(),
            Number(user.unlimitedUntilEpochMs || 0)
          ) + plan.days * 86400000;

        update.activePlan = planId;
      }

      tx.update(userRef, update);

      tx.create(paymentRef, {
        uid: req.user.uid,
        planId,
        amount: plan.price,
        orderId: razorpay_order_id,
        paymentId: razorpay_payment_id,
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });

      return { alreadyProcessed: false };
    });

    res.json({
      success: true,
      alreadyProcessed: result.alreadyProcessed,
      creditsAdded: result.alreadyProcessed
        ? 0
        : (plan.credits || 0)
    });
  } catch (error) {
    res.status(500).json({
      error: error.message
    });
  }
});

// Jamendo music
app.get("/api/music/tracks", auth, async (req, res) => {
  try {
    requireEnv("JAMENDO_CLIENT_ID");

    const url = new URL(
      "https://api.jamendo.com/v3.0/tracks/"
    );

    const limit = Math.min(
      50,
      Math.max(1, Number(req.query.limit || 20))
    );

    url.search = new URLSearchParams({
      client_id: process.env.JAMENDO_CLIENT_ID,
      format: "json",
      limit: String(limit),
      audioformat: "mp32",
      imagesize: "300",
      order: "popularity_total"
    }).toString();

    const q = String(req.query.q || "")
      .trim()
      .slice(0, 100);

    if (q) {
      url.searchParams.set("namesearch", q);
    }

    const response = await fetch(url);
    const data = await response.json();

    if (
      !response.ok ||
      data.headers?.status === "failed"
    ) {
      return res.status(502).json({
        error: "Jamendo request failed."
      });
    }

    res.json({
      tracks: (data.results || []).map(t => ({
        id: t.id,
        name: t.name,
        artist: t.artist_name,
        image: t.album_image || t.image,
        audio: t.audio,
        duration: t.duration,
        license: t.license_ccurl
      }))
    });
  } catch (error) {
    res.status(500).json({
      error: error.message
    });
  }
});

// Reserve AI generation
async function reserveCredit(userRef, owner) {
  await db.runTransaction(async tx => {
    const snap = await tx.get(userRef);
    const user = snap.data() || {};

    const unlimited =
      owner || hasUnlimited(user);

    if (
      !unlimited &&
      Number(user.credits || 0) -
      Number(user.pendingAi || 0) < AI_CREDIT_COST
    ) {
      const error = new Error("Not enough credits.");
      error.statusCode = 402;
      throw error;
    }

    tx.update(userRef, {
      pendingAi: Number(user.pendingAi || 0) + 1
    });
  });
}

// Release reserved generation
async function releasePending(userRef) {
  await db.runTransaction(async tx => {
    const snap = await tx.get(userRef);

    if (!snap.exists) return;

    const user = snap.data() || {};

    tx.update(userRef, {
      pendingAi: Math.max(
        0,
        Number(user.pendingAi || 0) - 1
      )
    });
  });
}

// Generate AI video
app.post(
  "/api/ai/generate",
  auth,
  upload.single("image"),
  async (req, res) => {
    let userRef;
    let reserved = false;

    try {
      requireEnv("REPLICATE_API_TOKEN");

      userRef = await ensureUser(req.user.uid);

      const owner = req.isOwner;

      const mode = String(
        req.body.mode || "text"
      ).toLowerCase();

      const prompt = String(
        req.body.prompt || ""
      ).trim().slice(0, 2000);

      const duration = Math.min(
        12,
        Math.max(2, Number(req.body.duration || 5))
      );

      const resolution = [
        "480p",
        "1080p"
      ].includes(req.body.resolution)
        ? req.body.resolution
        : "480p";

      const aspectRatio = [
        "16:9",
        "9:16",
        "1:1",
        "4:5"
      ].includes(req.body.aspect_ratio)
        ? req.body.aspect_ratio
        : "9:16";

      if (!prompt) {
        return res.status(400).json({
          error: "Prompt required."
        });
      }

      if (!["text", "image"].includes(mode)) {
        return res.status(400).json({
          error: "Invalid mode."
        });
      }

      if (mode === "image" && !req.file) {
        return res.status(400).json({
          error: "Image required."
        });
      }

      await reserveCredit(userRef, owner);
      reserved = true;

      const input = {
        prompt,
        duration,
        resolution,
        aspect_ratio: aspectRatio,
        fps: 24,
        camera_fixed: false
      };

      if (mode === "image") {
        input.image =
          "data:" +
          req.file.mimetype +
          ";base64," +
          req.file.buffer.toString("base64");
      }

      const response = await fetch(
        "https://api.replicate.com/v1/models/" +
        MODEL +
        "/predictions",
        {
          method: "POST",
          headers: {
            Authorization:
              "Bearer " + process.env.REPLICATE_API_TOKEN,
            "Content-Type": "application/json",
            Prefer: "wait=1"
          },
          body: JSON.stringify({ input }),
          signal: AbortSignal.timeout(30000)
        }
      );

      const prediction = await response.json();

      if (!response.ok || !prediction.id) {
        throw new Error(
          prediction.detail ||
          prediction.error ||
          "AI generation failed."
        );
      }

      await db.collection("aiJobs")
        .doc(prediction.id)
        .set({
          uid: req.user.uid,
          isOwner: owner,
          status: prediction.status || "starting",
          settled: false,
          creditCost: owner ? 0 : AI_CREDIT_COST,
          createdAt:
            admin.firestore.FieldValue.serverTimestamp()
        });

      reserved = false;

      res.json({
        success: true,
        predictionId: prediction.id,
        status: prediction.status || "starting",
        isOwner: owner,
        creditsCharged: 0,
        message: owner
          ? "Owner unlimited generation enabled."
          : "AI generation started."
      });
    } catch (error) {
      if (reserved && userRef) {
        await releasePending(userRef).catch(() => {});
      }

      res.status(error.statusCode || 500).json({
        error: error.message
      });
    }
  }
);

// AI generation status and credit settlement
app.get(
  "/api/ai/status/:predictionId",
  auth,
  async (req, res) => {
    try {
      requireEnv("REPLICATE_API_TOKEN");

      const predictionId = req.params.predictionId;

      const jobRef = db
        .collection("aiJobs")
        .doc(predictionId);

      const jobSnap = await jobRef.get();

      if (
        !jobSnap.exists ||
        jobSnap.data().uid !== req.user.uid
      ) {
        return res.status(404).json({
          error: "Job not found."
        });
      }

      const response = await fetch(
        "https://api.replicate.com/v1/predictions/" +
        encodeURIComponent(predictionId),
        {
          headers: {
            Authorization:
              "Bearer " + process.env.REPLICATE_API_TOKEN
          },
          signal: AbortSignal.timeout(20000)
        }
      );

      const prediction = await response.json();

      if (!response.ok) {
        return res.status(502).json({
          error: "Status lookup failed."
        });
      }

      const status = prediction.status || "starting";
      const outputUrl = getOutputUrl(prediction.output);

      const userRef = db
        .collection("users")
        .doc(req.user.uid);

      if (
        ["succeeded", "failed", "canceled"].includes(status)
      ) {
        await db.runTransaction(async tx => {
          const [jSnap, uSnap] = await Promise.all([
            tx.get(jobRef),
            tx.get(userRef)
          ]);

          if (!jSnap.exists || jSnap.data().settled) {
            return;
          }

          const job = jSnap.data();
          const user = uSnap.data() || {};

          const owner =
            job.isOwner === true ||
            isOwner(job.uid);

          const unlimited =
            owner || hasUnlimited(user);

          const updateUser = {
            pendingAi: Math.max(
              0,
              Number(user.pendingAi || 0) - 1
            )
          };

          const updateJob = {
            settled: true,
            status,
            completedAt:
              admin.firestore.FieldValue.serverTimestamp()
          };

          if (status === "succeeded") {
            if (!unlimited) {
              updateUser.credits = Math.max(
                0,
                Number(user.credits || 0) -
                Number(job.creditCost || AI_CREDIT_COST)
              );
            }

            updateJob.outputUrl = outputUrl;
            updateJob.charged = !unlimited;
            updateJob.creditCost = unlimited
              ? 0
              : Number(job.creditCost || AI_CREDIT_COST);
          }

          tx.update(userRef, updateUser);
          tx.update(jobRef, updateJob);
        });
      } else {
        await jobRef.update({ status });
      }

      res.json({
        predictionId: prediction.id,
        status,
        videoUrl:
          status === "succeeded" ? outputUrl : null,
        isOwner: req.isOwner,
        creditsCharged: req.isOwner ? 0 : undefined,
        error: prediction.error || null
      });
    } catch (error) {
      res.status(500).json({
        error: error.message
      });
    }
  }
);

// Error handler
app.use((error, _req, res, _next) => {
  res.status(400).json({
    error: error.message || "Request failed."
  });
});

// Start server
app.listen(PORT, "0.0.0.0", () => {
  console.log(
    "Video Master AI by DJ Gyan Singh running on port " + PORT
  );
  console.log("Owner unlimited AI generation enabled.");
});
