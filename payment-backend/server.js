
/**
 * Video Master AI by DJ Gyan Singh
 * Version 5.2
 * Firebase Admin + Razorpay + Replicate Seedance + Jamendo
 * Render Compatible Backend
 * Node.js 18+
 */

"use strict";

const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");
const Razorpay = require("razorpay");
const crypto = require("crypto");
const multer = require("multer");
require("dotenv").config();

const app = express();

// --------------------------------------------------
// SERVER CONFIGURATION
// --------------------------------------------------

const PORT = Number(process.env.PORT || 10000);
const HOST = "0.0.0.0";
const MODEL = "bytedance/seedance-1-pro";

app.disable("x-powered-by");

app.use(cors({
  origin: true,
  methods: ["GET", "POST", "OPTIONS"],
  allowedHeaders: ["Content-Type", "Authorization"]
}));

app.use(express.json({ limit: "2mb" }));

app.get("/", (_req, res) => {
  res.status(200).json({
    ok: true,
    service: "Video Master AI by DJ Gyan Singh",
    version: "5.2",
    status: "online",
    storage: "Storage-Free"
  });
});

app.get("/health", (_req, res) => {
  res.status(200).json({
    ok: true,
    status: "healthy",
    service: "Video Master AI",
    timestamp: new Date().toISOString()
  });
});

// --------------------------------------------------
// OWNER AND CREDIT CONFIGURATION
// --------------------------------------------------

const OWNER_UID =
  process.env.OWNER_UID ||
  "1EJ2bv2NlShQFagvjwqKQvKLLKp1";

const AI_CREDIT_COST = Math.max(
  1,
  Math.floor(Number(process.env.AI_VIDEO_CREDIT_COST || 1))
);

const PLANS = {
  p_20: { price: 2000, credits: 5 },
  p_50: { price: 5000, credits: 15 },
  p_100: { price: 10000, credits: 30 },
  p_150: { price: 15000, credits: 60 },
  p_200: { price: 20000, days: 30 },
  p_999: { price: 99900, days: 365 }
};

function requireEnv(name) {
  const value = process.env[name];

  if (!value || !String(value).trim()) {
    throw new Error("Missing environment variable: " + name);
  }

  return String(value).trim();
}

function getError(message, statusCode = 500) {
  const error = new Error(message);
  error.statusCode = statusCode;
  return error;
}

function isOwner(uid) {
  return uid === OWNER_UID;
}

function hasUnlimited(user) {
  return Number(user.unlimitedUntilEpochMs || 0) > Date.now();
}

function getOutputUrl(output) {
  if (typeof output === "string") {
    return output;
  }

  if (Array.isArray(output)) {
    for (const item of output) {
      if (typeof item === "string") return item;

      if (item && typeof item.url === "string") {
        return item.url;
      }
    }
  }

  if (output && typeof output.url === "string") {
    return output.url;
  }

  return null;
}

// --------------------------------------------------
// FIREBASE INITIALIZATION
// --------------------------------------------------

const serviceAccount = JSON.parse(
  requireEnv("FIREBASE_SERVICE_ACCOUNT_JSON")
);

if (!admin.apps.length) {
  admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
  });
}

const db = admin.firestore();

// --------------------------------------------------
// RAZORPAY
// --------------------------------------------------

let razorpayInstance = null;

function getRazorpay() {
  if (!razorpayInstance) {
    razorpayInstance = new Razorpay({
      key_id: requireEnv("RAZORPAY_KEY_ID"),
      key_secret: requireEnv("RAZORPAY_KEY_SECRET")
    });
  }

  return razorpayInstance;
}

// --------------------------------------------------
// IMAGE UPLOAD
// --------------------------------------------------

const upload = multer({
  storage: multer.memoryStorage(),

  limits: {
    fileSize: 10 * 1024 * 1024,
    files: 1
  },

  fileFilter: (_req, file, cb) => {
    const allowed = [
      "image/jpeg",
      "image/png",
      "image/webp"
    ];

    if (!allowed.includes(file.mimetype)) {
      return cb(
        getError("Only JPG, PNG and WEBP images are allowed.", 400)
      );
    }

    cb(null, true);
  }
});

// --------------------------------------------------
// FIREBASE AUTHENTICATION
// --------------------------------------------------

async function auth(req, res, next) {
  try {
    const header = req.headers.authorization || "";

    if (!header.startsWith("Bearer ")) {
      return res.status(401).json({
        error: "Login required."
      });
    }

    const token = header.slice(7).trim();

    if (!token) {
      return res.status(401).json({
        error: "Login required."
      });
    }

    req.user = await admin.auth().verifyIdToken(token);
    req.isOwner = isOwner(req.user.uid);

    next();
  } catch (error) {
    console.error("AUTH ERROR:", error.message);

    return res.status(401).json({
      error: "Invalid Firebase token."
    });
  }
}

// --------------------------------------------------
// USER INITIALIZATION
// --------------------------------------------------

async function ensureUser(uid) {
  const ref = db.collection("users").doc(uid);

  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);

    if (!snap.exists) {
      tx.set(ref, {
        credits: 5,
        pendingAi: 0,
        activePlan: isOwner(uid) ? "owner" : "free",
        welcomeBonusClaimed: true,
        createdAt:
          admin.firestore.FieldValue.serverTimestamp()
      });

      return;
    }

    const user = snap.data() || {};
    const patch = {};

    if (typeof user.credits !== "number") {
      patch.credits = 0;
    }

    if (typeof user.pendingAi !== "number") {
      patch.pendingAi = 0;
    }

    if (isOwner(uid) && user.activePlan !== "owner") {
      patch.activePlan = "owner";
    }

    if (Object.keys(patch).length) {
      tx.update(ref, patch);
    }
  });

  return ref;
}

// --------------------------------------------------
// PLANS API
// --------------------------------------------------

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

// --------------------------------------------------
// CREDITS API
// --------------------------------------------------

app.get("/api/credits", auth, async (req, res) => {
  try {
    const ref = await ensureUser(req.user.uid);
    const snap = await ref.get();

    const user = snap.data() || {};
    const unlimited = req.isOwner || hasUnlimited(user);

    res.json({
      credits: Number(user.credits || 0),
      pendingAi: Number(user.pendingAi || 0),

      activePlan: req.isOwner
        ? "owner"
        : (user.activePlan || "free"),

      isOwner: req.isOwner,
      unlimited,

      unlimitedUntilEpochMs: req.isOwner
        ? null
        : (user.unlimitedUntilEpochMs || null),

      aiCreditCost: unlimited ? 0 : AI_CREDIT_COST
    });
  } catch (error) {
    console.error("CREDITS ERROR:", error);

    res.status(500).json({
      error: "Could not load credits."
    });
  }
});

// --------------------------------------------------
// CREATE RAZORPAY ORDER
// --------------------------------------------------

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

    const order = await getRazorpay().orders.create({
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
      keyId: requireEnv("RAZORPAY_KEY_ID")
    });

  } catch (error) {
    console.error("CREATE ORDER ERROR:", error);

    res.status(error.statusCode || 500).json({
      error: error.message || "Could not create payment order."
    });
  }
});

// --------------------------------------------------
// VERIFY RAZORPAY PAYMENT
// --------------------------------------------------

app.post("/api/payment/verify", auth, async (req, res) => {
  try {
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

    if (!/^[a-f0-9]{64}$/i.test(razorpay_signature)) {
      return res.status(400).json({
        error: "Invalid payment signature."
      });
    }

    const expected = crypto
      .createHmac("sha256", requireEnv("RAZORPAY_KEY_SECRET"))
      .update(razorpay_order_id + "|" + razorpay_payment_id)
      .digest("hex");

    const expectedBuffer = Buffer.from(expected, "hex");
    const receivedBuffer = Buffer.from(razorpay_signature, "hex");

    if (!crypto.timingSafeEqual(expectedBuffer, receivedBuffer)) {
      return res.status(400).json({
        error: "Invalid payment signature."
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
      order.amount !== plan.price ||
      order.currency !== "INR" ||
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
        const old = pSnap.data();

        if (
          old.uid !== req.user.uid ||
          old.orderId !== razorpay_order_id ||
          old.planId !== planId
        ) {
          throw getError("Payment already used.", 409);
        }

        return {
          alreadyProcessed: true
        };
      }

      const user = uSnap.data() || {};

      const update = {
        lastPaymentId: razorpay_payment_id,
        updatedAt:
          admin.firestore.FieldValue.serverTimestamp()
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

        createdAt:
          admin.firestore.FieldValue.serverTimestamp()
      });

      return {
        alreadyProcessed: false
      };
    });

    res.json({
      success: true,
      alreadyProcessed: result.alreadyProcessed,

      creditsAdded: result.alreadyProcessed
        ? 0
        : (plan.credits || 0)
    });

  } catch (error) {
    console.error("PAYMENT VERIFY ERROR:", error);

    res.status(error.statusCode || 500).json({
      error: error.message || "Payment verification failed."
    });
  }
});

// --------------------------------------------------
// JAMENDO MUSIC LIBRARY
// --------------------------------------------------

app.get("/api/music/tracks", auth, async (req, res) => {
  try {
    const url = new URL(
      "https://api.jamendo.com/v3.0/tracks/"
    );

    const limit = Math.min(
      50,
      Math.max(1, Number(req.query.limit || 20))
    );

    url.search = new URLSearchParams({
      client_id: requireEnv("JAMENDO_CLIENT_ID"),
      format: "json",
      limit: String(limit),
      audioformat: "mp32",
      imagesize: "300",
      order: "popularity_total"
    }).toString();

    const query = String(req.query.q || "")
      .trim()
      .slice(0, 100);

    if (query) {
      url.searchParams.set("namesearch", query);
    }

    const response = await fetch(url, {
      signal: AbortSignal.timeout(20000)
    });

    const data = await response.json();

    if (!response.ok || data.headers?.status === "failed") {
      return res.status(502).json({
        error: "Jamendo request failed."
      });
    }

    res.json({
      tracks: (data.results || []).map(track => ({
        id: track.id,
        name: track.name,
        artist: track.artist_name,
        image: track.album_image || track.image,
        audio: track.audio,
        duration: track.duration,
        license: track.license_ccurl
      }))
    });

  } catch (error) {
    console.error("JAMENDO ERROR:", error);

    res.status(500).json({
      error: error.message || "Music request failed."
    });
  }
});

// --------------------------------------------------
// RESERVE AI CREDIT ATOMICALLY
// --------------------------------------------------

async function reserveCredit(userRef, owner) {
  return db.runTransaction(async tx => {
    const snap = await tx.get(userRef);

    if (!snap.exists) {
      throw getError("User record not found.", 404);
    }

    const user = snap.data() || {};

    const unlimited = owner || hasUnlimited(user);
    const credits = Number(user.credits || 0);
    const pending = Number(user.pendingAi || 0);

    if (
      !unlimited &&
      credits - pending * AI_CREDIT_COST < AI_CREDIT_COST
    ) {
      throw getError("Not enough credits.", 402);
    }

    tx.update(userRef, {
      pendingAi: pending + 1
    });

    return {
      unlimitedAtReservation: unlimited,
      creditCost: unlimited ? 0 : AI_CREDIT_COST
    };
  });
}

// --------------------------------------------------
// RELEASE PENDING CREDIT
// --------------------------------------------------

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

// --------------------------------------------------
// AI VIDEO GENERATION
// --------------------------------------------------

app.post(
  "/api/ai/generate",
  auth,
  upload.single("image"),

  async (req, res) => {
    let userRef = null;
    let reserved = false;

    try {
      const token = requireEnv("REPLICATE_API_TOKEN");

      userRef = await ensureUser(req.user.uid);

      const mode = String(req.body.mode || "text").toLowerCase();

      const prompt = String(req.body.prompt || "")
        .trim()
        .slice(0, 2000);

      const durationNumber = Number(req.body.duration || 5);

      if (!Number.isFinite(durationNumber)) {
        return res.status(400).json({
          error: "Invalid duration."
        });
      }

      const duration = Math.min(
        12,
        Math.max(2, Math.floor(durationNumber))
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
          error: "Invalid generation mode."
        });
      }

      if (mode === "image" && !req.file) {
        return res.status(400).json({
          error: "Image required."
        });
      }

      const reservation = await reserveCredit(
        userRef,
        req.isOwner
      );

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
            Authorization: "Bearer " + token,
            "Content-Type": "application/json",
            Prefer: "wait=1"
          },

          body: JSON.stringify({
            input
          }),

          signal: AbortSignal.timeout(30000)
        }
      );

      const prediction = await response.json();

      if (!response.ok || !prediction.id) {
        throw getError(
          prediction.detail ||
          prediction.error ||
          "AI generation failed.",
          502
        );
      }

      await db.collection("aiJobs")
        .doc(prediction.id)
        .create({
          uid: req.user.uid,
          isOwner: req.isOwner,

          unlimitedAtReservation:
            reservation.unlimitedAtReservation,

          creditCost: reservation.creditCost,

          status: prediction.status || "starting",
          settled: false,

          createdAt:
            admin.firestore.FieldValue.serverTimestamp()
        });

      reserved = false;

      res.json({
        success: true,
        predictionId: prediction.id,
        status: prediction.status || "starting",
        isOwner: req.isOwner,
        creditsCharged: 0,
        message: "AI generation started."
      });

    } catch (error) {
      console.error("AI GENERATION ERROR:", error);

      if (reserved && userRef) {
        await releasePending(userRef).catch(err => {
          console.error("RELEASE CREDIT ERROR:", err);
        });
      }

      res.status(error.statusCode || 500).json({
        error: error.message || "AI generation failed."
      });
    }
  }
);

// --------------------------------------------------
// AI STATUS + CREDIT SETTLEMENT
// --------------------------------------------------

app.get(
  "/api/ai/status/:predictionId",
  auth,

  async (req, res) => {
    try {
      const token = requireEnv("REPLICATE_API_TOKEN");

      const predictionId = String(
        req.params.predictionId || ""
      );

      if (!/^[a-zA-Z0-9_-]+$/.test(predictionId)) {
        return res.status(400).json({
          error: "Invalid prediction ID."
        });
      }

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

      const initialJob = jobSnap.data();

      if (initialJob.settled) {
        return res.json({
          predictionId,
          status: initialJob.status,
          videoUrl: initialJob.outputUrl || null,
          isOwner: req.isOwner,

          creditsCharged: initialJob.charged
            ? initialJob.creditCost
            : 0,

          error: initialJob.error || null
        });
      }

      const response = await fetch(
        "https://api.replicate.com/v1/predictions/" +
          encodeURIComponent(predictionId),
        {
          headers: {
            Authorization: "Bearer " + token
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

      const terminal = [
        "succeeded",
        "failed",
        "canceled"
      ].includes(status);

      if (status === "succeeded" && !outputUrl) {
        return res.status(502).json({
          error: "AI completed but output URL is unavailable."
        });
      }

      if (terminal) {
        const userRef = db
          .collection("users")
          .doc(req.user.uid);

        await db.runTransaction(async tx => {
          const [jSnap, uSnap] = await Promise.all([
            tx.get(jobRef),
            tx.get(userRef)
          ]);

          if (!jSnap.exists || jSnap.data().settled) {
            return;
          }

          if (!uSnap.exists) {
            throw new Error("User record not found.");
          }

          const job = jSnap.data();
          const user = uSnap.data() || {};

          const unlimited =
            job.unlimitedAtReservation === true ||
            job.isOwner === true ||
            isOwner(job.uid);

          const updateUser = {
            pendingAi: Math.max(
              0,
              Number(user.pendingAi || 0) - 1
            ),

            updatedAt:
              admin.firestore.FieldValue.serverTimestamp()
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

          } else {
            updateJob.charged = false;
            updateJob.creditCost = 0;

            updateJob.error = prediction.error || null;
          }

          tx.update(userRef, updateUser);
          tx.update(jobRef, updateJob);
        });

      } else {
        await jobRef.update({
          status
        });
      }

      const finalJob = await jobRef.get();
      const finalData = finalJob.data() || {};

      res.json({
        predictionId,

        status: finalData.status || status,

        videoUrl: finalData.outputUrl || null,

        isOwner: req.isOwner,

        creditsCharged: finalData.charged
          ? finalData.creditCost
          : 0,

        error: finalData.error || prediction.error || null
      });

    } catch (error) {
      console.error("AI STATUS ERROR:", error);

      res.status(error.statusCode || 500).json({
        error: error.message || "Status lookup failed."
      });
    }
  }
);

// --------------------------------------------------
// GLOBAL ERROR HANDLER
// --------------------------------------------------

app.use((error, _req, res, _next) => {
  console.error("GLOBAL ERROR:", error);

  if (res.headersSent) {
    return;
  }

  res.status(error.statusCode || 400).json({
    error: error.message || "Request failed."
  });
});

// --------------------------------------------------
// 404 HANDLER
// --------------------------------------------------

app.use((_req, res) => {
  res.status(404).json({
    error: "API endpoint not found."
  });
});

// --------------------------------------------------
// START SERVER - RENDER COMPATIBLE
// --------------------------------------------------

const server = app.listen(PORT, HOST, () => {
  const address = server.address();

  console.log("==========================================");
  console.log("VIDEO MASTER AI BY DJ GYAN SINGH");
  console.log("Backend Version: 5.2");
  console.log("Status: RUNNING");
  console.log("Host: " + HOST);
  console.log("Port: " + PORT);
  console.log("Address: " + JSON.stringify(address));
  console.log("Health: /health");
  console.log("Storage-Free Backend Enabled");
  console.log("==========================================");
});

server.on("error", error => {
  console.error("SERVER LISTEN ERROR:", error);
  process.exit(1);
});

server.on("listening", () => {
  console.log("RENDER PORT LISTENER ACTIVE");
});

process.on("unhandledRejection", error => {
  console.error("UNHANDLED REJECTION:", error);
});

process.on("uncaughtException", error => {
  console.error("UNCAUGHT EXCEPTION:", error);
  process.exit(1);
});
