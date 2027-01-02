/**
 * Video Master AI by DJ Gyan Singh
 * Version 5.2
 * Firebase Admin + Razorpay + Replicate Seedance + Jamendo + SparkStation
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
const { Readable } = require("stream");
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
  allowedHeaders: ["Content-Type", "Authorization", "Idempotency-Key"]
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

const OWNER_EMAIL = (
  process.env.OWNER_EMAIL ||
  "gyansinghg902@gmail.com"
).toLowerCase();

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

function isOwner(userOrUid) {
  if (!userOrUid) return false;
  if (typeof userOrUid === "string") {
    return userOrUid === OWNER_UID;
  }
  const uidMatch = userOrUid.uid === OWNER_UID;
  const emailMatch =
    userOrUid.email_verified === true &&
    typeof userOrUid.email === "string" &&
    userOrUid.email.toLowerCase() === OWNER_EMAIL;
  return uidMatch || emailMatch;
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
    req.isOwner = isOwner(req.user);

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

async function ensureUser(userOrUid) {
  const uid = typeof userOrUid === "string" ? userOrUid : userOrUid.uid;
  const email =
    typeof userOrUid === "object" && typeof userOrUid.email === "string"
      ? userOrUid.email
      : null;
  const ownerFlag = isOwner(userOrUid);
  const ref = db.collection("users").doc(uid);

  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);

    if (!snap.exists) {
      tx.set(ref, {
        uid,
        ...(email ? { email } : {}),
        role: ownerFlag ? "owner" : "user",
        credits: 5,
        pendingAi: 0,
        pendingSongCredits: 0,
        activePlan: ownerFlag ? "owner" : "free",
        welcomeBonusClaimed: true,
        createdAt:
          admin.firestore.FieldValue.serverTimestamp()
      });

      return;
    }

    const user = snap.data() || {};
    const patch = {};

    if (!user.uid) {
      patch.uid = uid;
    }

    if (email && !user.email) {
      patch.email = email;
    }

    if (!user.role) {
      patch.role = ownerFlag ? "owner" : "user";
    } else if (ownerFlag && user.role !== "owner") {
      patch.role = "owner";
    }

    if (typeof user.credits !== "number") {
      patch.credits = 0;
    }

    if (typeof user.pendingAi !== "number") {
      patch.pendingAi = 0;
    }

    if (typeof user.pendingSongCredits !== "number") {
      patch.pendingSongCredits = 0;
    }

    if (ownerFlag && user.activePlan !== "owner") {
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
    const ref = await ensureUser(req.user);
    const snap = await ref.get();

    const user = snap.data() || {};
    const unlimited = req.isOwner || hasUnlimited(user);

    res.json({
      credits: Number(user.credits || 0),
      pendingAi: Number(user.pendingAi || 0),
      pendingSongCredits: Number(user.pendingSongCredits || 0),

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

    await ensureUser(req.user);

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

    const userRef = await ensureUser(req.user);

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
    const unlimited = Boolean(owner || hasUnlimited(user));

    const rawCredits = Number(user.credits ?? 0);
    const rawPendingVideo = Number(user.pendingAi ?? 0);
    const rawPendingSongs = Number(user.pendingSongCredits ?? 0);

    const credits = Number.isFinite(rawCredits) ? Math.max(0, rawCredits) : 0;
    const pendingVideo = Number.isFinite(rawPendingVideo)
      ? Math.max(0, rawPendingVideo)
      : 0;
    const pendingSongs = Number.isFinite(rawPendingSongs)
      ? Math.max(0, rawPendingSongs)
      : 0;

    const available =
      credits - pendingVideo * AI_CREDIT_COST - pendingSongs;

    if (!unlimited && available < AI_CREDIT_COST) {
      throw getError("Not enough credits.", 402);
    }

    tx.update(userRef, {
      pendingAi: pendingVideo + 1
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

      userRef = await ensureUser(req.user);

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

      const missingOutputFailure = status === "succeeded" && !outputUrl;
      const settledStatus = missingOutputFailure ? "failed" : status;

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
            isOwner(req.user);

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
            status: settledStatus,

            completedAt:
              admin.firestore.FieldValue.serverTimestamp()
          };

          if (settledStatus === "succeeded") {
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

            updateJob.error = missingOutputFailure
              ? "AI completed but output URL is unavailable."
              : (prediction.error || null);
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
// AI SONG STUDIO ROUTES (SparkStation Official Music Generation API v1)
// Self-contained directly in server.js
// --------------------------------------------------

const SPARKSTATION_DEFAULT_BASE_URL = "https://www.sparkstation.ai/v1";
const SPARKSTATION_DEFAULT_ALLOWED_HOSTS = ["sparkstation.ai", "www.sparkstation.ai"];

const AI_SONG_VALID_MODES = new Set([
  "text_to_song",
  "lyrics_to_song",
  "instrumental",
  "ai_bg_music",
  "custom_music"
]);

const AI_SONG_VALID_FORMATS = new Set(["mp3", "wav"]);

const AI_SONG_LANGUAGE_MAP = {
  hi: { code: "hi", label: "Hindi", scriptHint: "Devanagari Hindi script" },
  en: { code: "en", label: "English", scriptHint: "natural English" },
  pa: { code: "pa", label: "Punjabi", scriptHint: "Punjabi (Gurmukhi or Romanized Punjabi)" },
  haryanvi: { code: "haryanvi", label: "Haryanvi", scriptHint: "Haryanvi in Devanagari script" },
  bn: { code: "bn", label: "Bengali", scriptHint: "Bengali script" },
  mr: { code: "mr", label: "Marathi", scriptHint: "Marathi Devanagari script" },
  ta: { code: "ta", label: "Tamil", scriptHint: "Tamil script" },
  te: { code: "te", label: "Telugu", scriptHint: "Telugu script" },
  gu: { code: "gu", label: "Gujarati", scriptHint: "Gujarati script" },
  es: { code: "es", label: "Spanish", scriptHint: "natural Spanish" },
  fr: { code: "fr", label: "French", scriptHint: "natural French" },
  ar: { code: "ar", label: "Arabic", scriptHint: "natural Arabic" },
  zh: { code: "zh", label: "Chinese", scriptHint: "natural Mandarin Chinese" }
};

const AI_SONG_DUET_DIRECTIONS = {
  alternating_verses: "Alternate verses between Male Vocal ([Verse 1 - Male Vocal]) and Female Vocal ([Verse 2 - Female Vocal]), then combine both voices in [Chorus - Male & Female Duet].",
  call_response: "Use call-and-response phrasing between [Male Vocal] and [Female Vocal], culminating in a unified [Chorus - Male & Female Duet].",
  male_lead_female_chorus: "Feature [Male Vocal] leading the verses with [Female Vocal] answering in the pre-chorus and both singing together in [Chorus - Male & Female Duet].",
  female_lead_male_chorus: "Feature [Female Vocal] leading the verses with [Male Vocal] answering in the pre-chorus and both singing together in [Chorus - Male & Female Duet].",
  combined_duet: "Blend Male and Female voices in harmonized duet sections throughout the song with clear [Male Vocal], [Female Vocal], and [Male & Female Duet] cues."
};

function songSafeId(raw, minLen = 4, maxLen = 160) {
  const s = String(raw || "").trim();
  const re = new RegExp(`^[A-Za-z0-9_-]{${minLen},${maxLen}}$`);
  return re.test(s) ? s : null;
}

function songHashKey(raw) {
  return crypto.createHash("sha256").update(String(raw)).digest("hex").slice(0, 32);
}

function songIsPrivateOrLocalHost(hostname) {
  const h = String(hostname || "").toLowerCase().replace(/^\[|\]$/g, "");
  if (!h) return true;
  if (h === "localhost" || h === "0.0.0.0" || h === "::1" || h.endsWith(".local") || h.endsWith(".internal")) {
    return true;
  }
  if (/^127\./.test(h) || /^10\./.test(h) || /^192\.168\./.test(h) || /^169\.254\./.test(h)) {
    return true;
  }
  if (/^172\.(1[6-9]|2\d|3[01])\./.test(h)) {
    return true;
  }
  if (/^fc|^fd|^fe80:/i.test(h)) {
    return true;
  }
  return false;
}

function getAllowedSparkStationHosts(env = process.env) {
  const extra = String(env.SPARKSTATION_ALLOWED_DOWNLOAD_HOSTS || "")
    .split(",")
    .map(x => x.trim().toLowerCase())
    .filter(x => /^[a-z0-9.-]+$/.test(x) && !songIsPrivateOrLocalHost(x));
  return Array.from(new Set([...SPARKSTATION_DEFAULT_ALLOWED_HOSTS, ...extra]));
}

function isHostInAllowlist(hostname, allowedHosts) {
  const h = String(hostname || "").toLowerCase();
  return allowedHosts.some(allowed => h === allowed || h.endsWith("." + allowed));
}

function isSafeSparkStationUrl(rawUrl, env = process.env) {
  if (typeof rawUrl !== "string" || !rawUrl.trim()) return false;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "https:") return false;
    if (parsed.username || parsed.password) return false;
    if (songIsPrivateOrLocalHost(parsed.hostname)) return false;
    const allowedHosts = getAllowedSparkStationHosts(env);
    return isHostInAllowlist(parsed.hostname, allowedHosts);
  } catch {
    return false;
  }
}

function isPrimarySparkStationHost(rawUrl) {
  try {
    const h = new URL(String(rawUrl || "")).hostname.toLowerCase();
    return h === "sparkstation.ai" || h === "www.sparkstation.ai" || h === "api.sparkstation.ai";
  } catch {
    return false;
  }
}

function getSparkStationBaseUrl(env = process.env) {
  const raw = String(env.SPARKSTATION_BASE_URL || "").trim().replace(/\/+$/, "");
  if (!raw) return SPARKSTATION_DEFAULT_BASE_URL;
  if (isSafeSparkStationUrl(raw, env)) {
    return raw;
  }
  return SPARKSTATION_DEFAULT_BASE_URL;
}

function getSparkStationConfig(env = process.env) {
  const enabledFlag = String(env.AI_SONG_ENABLED || "true").toLowerCase() !== "false";
  const creditCost = Math.max(1, Math.min(50, Math.floor(Number(env.AI_SONG_CREDIT_COST || 2))));
  const maxDurationSec = Math.max(15, Math.min(300, Math.floor(Number(env.AI_SONG_MAX_DURATION_SEC || 180))));
  const apiKey = String(env.SPARKSTATION_API_KEY || "").trim();
  const baseUrl = getSparkStationBaseUrl(env);
  const model = String(env.SPARKSTATION_MUSIC_MODEL || "").trim();

  if (!enabledFlag) {
    return {
      configured: false,
      provider: "disabled",
      providerName: "Disabled",
      baseUrl,
      model,
      creditCost,
      maxDurationSec,
      supportedFormats: ["mp3", "wav"],
      supportedLanguages: Object.keys(AI_SONG_LANGUAGE_MAP),
      supportsCancel: false,
      supportsVocals: false,
      supportsDuet: false,
      supportsLyricsGeneration: false,
      separateStems: false,
      message: "AI Song Studio is disabled by server configuration (AI_SONG_ENABLED=false)."
    };
  }

  return {
    configured: Boolean(apiKey),
    provider: "sparkstation",
    providerName: apiKey ? "SparkStation AI Music" : "SparkStation (API Key Missing)",
    baseUrl,
    model,
    creditCost,
    maxDurationSec,
    supportedFormats: ["mp3", "wav"],
    supportedLanguages: Object.keys(AI_SONG_LANGUAGE_MAP),
    supportsCancel: true,
    supportsVocals: true,
    supportsDuet: true,
    supportsLyricsGeneration: true,
    separateStems: false,
    message: apiKey
      ? "Ready: SparkStation AI Music (Male, Female, Duet vocals & Hindi lyrics supported; single mixed master output)."
      : "Missing server environment variable SPARKSTATION_API_KEY. Set it on the backend to enable real AI song generation. No credits will be charged."
  };
}


function mapSparkStationLanguage(rawCode) {
  const key = String(rawCode || "hi").trim().toLowerCase();

  // Android app Haryanvi code and common aliases
  if (
    key === "bgc" ||
    key === "hr" ||
    key.startsWith("haryanvi")
  ) {
    return AI_SONG_LANGUAGE_MAP.haryanvi;
  }

  if (AI_SONG_LANGUAGE_MAP[key]) return AI_SONG_LANGUAGE_MAP[key];
  if (key.startsWith("hi")) return AI_SONG_LANGUAGE_MAP.hi;
  if (key.startsWith("en")) return AI_SONG_LANGUAGE_MAP.en;
  if (key.startsWith("pa")) return AI_SONG_LANGUAGE_MAP.pa;
  if (key.startsWith("bn")) return AI_SONG_LANGUAGE_MAP.bn;
  if (key.startsWith("mr")) return AI_SONG_LANGUAGE_MAP.mr;
  if (key.startsWith("ta")) return AI_SONG_LANGUAGE_MAP.ta;
  if (key.startsWith("te")) return AI_SONG_LANGUAGE_MAP.te;
  if (key.startsWith("gu")) return AI_SONG_LANGUAGE_MAP.gu;
  if (key.startsWith("es")) return AI_SONG_LANGUAGE_MAP.es;
  if (key.startsWith("fr")) return AI_SONG_LANGUAGE_MAP.fr;
  if (key.startsWith("ar")) return AI_SONG_LANGUAGE_MAP.ar;
  if (key.startsWith("zh")) return AI_SONG_LANGUAGE_MAP.zh;

  return {
    code: "en",
    label: "English",
    scriptHint: "natural English"
  };
}

function mapSparkStationVocals(mode, rawVocalType) {
  const m = String(mode || "").trim().toLowerCase();
  const v = String(rawVocalType || "male").trim().toLowerCase();
  if (m === "instrumental" || m === "ai_bg_music" || v === "none" || v === "instrumental") {
    return {
      isInstrumental: true,
      vocalType: "none",
      vocalist: "",
      vocals: "instrumental"
    };
  }
  if (v === "female") {
    return {
      isInstrumental: false,
      vocalType: "female",
      vocalist: "female",
      vocals: "vocals"
    };
  }
  if (v === "duet" || v === "male_female_duet" || v === "both") {
    return {
      isInstrumental: false,
      vocalType: "duet",
      vocalist: "female and male duet",
      vocals: "vocals"
    };
  }
  return {
    isInstrumental: false,
    vocalType: "male",
    vocalist: "male",
    vocals: "vocals"
  };
}

function buildDuetLyricsPrompt({
  prompt,
  languageInfo,
  genre,
  mood,
  vocalType,
  duetStructure
}) {
  const cleanGenre = String(genre || "pop").replace(/_/g, " ").trim();
  const cleanMood = String(mood || "romantic").replace(/_/g, " ").trim();
  const lines = [
    `Write 100% original song lyrics for a ${cleanMood} ${cleanGenre} song.`,
    `Language requirement: Write naturally in ${languageInfo.label} (${languageInfo.scriptHint}).`
  ];
  if (languageInfo.code === "hi") {
    lines.push(
      "Use clear Hindi Devanagari script (देवनागरी) with natural Hindi pronunciation, singable rhythm, and poetic phrasing."
    );
  }
  else if (languageInfo.code === "haryanvi") {
  lines.push(
    "Write authentic conversational Haryanvi as spoken in Haryana. Use readable Devanagari script, regional vocabulary and natural Haryanvi pronunciation. Do not convert it into standard Hindi. Keep lyrics rhythmic and easy to sing."
  );
  }
  if (vocalType === "duet") {
    const dir = AI_SONG_DUET_DIRECTIONS[duetStructure] || AI_SONG_DUET_DIRECTIONS.alternating_verses;
    lines.push(
      `Duet requirement: ${dir} Label every section clearly with [Verse 1 - Male Vocal], [Verse 2 - Female Vocal], [Chorus - Male & Female Duet], etc. Note: single mixed duet performance (do not imply separate vocal stem files).`
    );
  } else if (vocalType === "female") {
    lines.push("Vocal arrangement: Natural solo female singing voice. Structure with [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro].");
  } else if (vocalType === "male") {
    lines.push("Vocal arrangement: Natural solo male singing voice. Structure with [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro].");
  }
  if (prompt) {
    lines.push(`Theme / story: ${prompt}`);
  }
  lines.push("Do not imitate copyrighted songs or named living artists.");
  return lines.join("\n").slice(0, 2000);
}

function buildSparkStationGeneratePayload({
  title,
  mode,
  prompt,
  lyrics,
  language,
  genre,
  mood,
  arrangement,
  vocalType,
  maleVocalStyle,
  femaleVocalStyle,
  duetStructure,
  vocalDirection,
  bpm,
  durationSec,
  format,
  instruments,
  maxDurationSec,
  model
}) {
  const languageInfo = mapSparkStationLanguage(language);
  const vocalMap = mapSparkStationVocals(mode, vocalType);
  const safeFormat = AI_SONG_VALID_FORMATS.has(format) ? format : "mp3";
  const safeBpm = Math.max(60, Math.min(180, Math.round(Number(bpm || 120))));
  const safeDuration = Math.max(
    15,
    Math.min(maxDurationSec || 180, Math.round(Number(durationSec || 60)))
  );
  const cleanGenre = String(genre || "pop").replace(/_/g, " ").trim().slice(0, 60);
  const cleanMood = String(mood || "energetic").replace(/_/g, " ").trim().slice(0, 60);
  const cleanArrangement = String(arrangement || "full_band").replace(/_/g, " ").trim().slice(0, 80);
  const cleanInstruments = Array.isArray(instruments)
    ? instruments.map(x => String(x).replace(/_/g, " ").trim().slice(0, 32)).filter(Boolean).slice(0, 8)
    : [];

  let finalLyrics = String(lyrics || "").trim().slice(0, 4000);

if (
  !vocalMap.isInstrumental &&
  vocalMap.vocalType === "duet" &&
  finalLyrics
) {
  const hasDuetCue =
    /male|female|duet|पुरुष|महिला/i.test(finalLyrics);

  if (!hasDuetCue) {
    const duetHint =
      AI_SONG_DUET_DIRECTIONS[duetStructure] ||
      AI_SONG_DUET_DIRECTIONS.alternating_verses;

    finalLyrics =
      `[Duet Direction: ${duetHint}]\n${finalLyrics}`.slice(0, 4000);
  }
}

// दोनों instructions केवल एक बार declare होंगे
const safeLyricsSectionInstructions = String(
  lyricsSectionInstructions || ""
).trim().slice(0, 1200);

const safeLanguageInstruction = String(
  languageInstruction || ""
).trim().slice(0, 600);

// Original prompt parts
const promptParts = [
  prompt ? String(prompt).trim() : "",
  title && title !== "Untitled AI Song" ? `Title: ${title}` : "",
  `Genre: ${cleanGenre}`,
  `Mood: ${cleanMood}`,
  `Arrangement: ${cleanArrangement}`,
  `BPM: ${safeBpm}`,
  `Duration: ${safeDuration} seconds`,
  cleanInstruments.length
    ? `Instruments: ${cleanInstruments.join(", ")}`
    : ""
];

// Lyrics section instructions
if (safeLyricsSectionInstructions) {
  promptParts.push(
    `Lyrics section instructions: ${safeLyricsSectionInstructions}`
  );
}

// Language instructions
if (safeLanguageInstruction) {
  promptParts.push(
    `Language and pronunciation instructions: ${safeLanguageInstruction}`
  );
}

// पुराना code यहीं से जारी रहेगा
if (vocalMap.isInstrumental) {
  promptParts.push("Instrumental track only, no vocals.");
} else {
    promptParts.push(`Language: ${languageInfo.label} (${languageInfo.code}).`);
    if (languageInfo.code === "hi") {
      promptParts.push("Natural Hindi singing voice with clear Hindi Devanagari pronunciation.");
    }
    else if (languageInfo.code === "haryanvi") {
  promptParts.push(
    "Authentic Haryanvi singing voice, regional Haryanvi pronunciation and natural Haryana dialect. Sing in Haryanvi, not standard Hindi."
  );
    }
    if (vocalMap.vocalType === "duet") {
      const duetDir = AI_SONG_DUET_DIRECTIONS[duetStructure] || AI_SONG_DUET_DIRECTIONS.alternating_verses;
      promptParts.push(
        `Vocalists: female and male duet singing together in the same mixed track. ${duetDir}`
      );
      if (maleVocalStyle) promptParts.push(`Male vocal style: ${String(maleVocalStyle).replace(/_/g, " ")}.`);
      if (femaleVocalStyle) promptParts.push(`Female vocal style: ${String(femaleVocalStyle).replace(/_/g, " ")}.`);
    } else if (vocalMap.vocalType === "female") {
      promptParts.push(
        `Vocalist: natural female singing voice${femaleVocalStyle ? `, style: ${String(femaleVocalStyle).replace(/_/g, " ")}` : ""}.`
      );
    } else {
      promptParts.push(
        `Vocalist: natural male singing voice${maleVocalStyle ? `, style: ${String(maleVocalStyle).replace(/_/g, " ")}` : ""}.`
      );
    }
    if (vocalDirection) {
      promptParts.push(String(vocalDirection).trim().slice(0, 300));
    }
  }
  promptParts.push("Original studio-quality composition.");

  const payload = {
    prompt: promptParts.filter(Boolean).join(" ").slice(0, 2000),
    language: languageInfo.code,
    genre: cleanGenre,
    mood: cleanMood,
    arrangement: cleanArrangement,
    bpm: safeBpm,
    duration: safeDuration,
    duration_seconds: safeDuration,
    vocals: vocalMap.vocals,
    format: safeFormat
  };

  if (!vocalMap.isInstrumental) {
    payload.vocalist = vocalMap.vocalist;
  }
  if (!vocalMap.isInstrumental && finalLyrics) {
    payload.lyrics = finalLyrics;
  }
  if (cleanInstruments.length) {
    payload.instruments = cleanInstruments;
  }
  if (model) {
    payload.model = model;
  }

  return {
    payload,
    languageInfo,
    vocalMap,
    safeBpm,
    safeDuration,
    safeFormat,
    cleanGenre,
    cleanMood,
    cleanArrangement
  };
}

function mapSparkStationStatus(raw) {
  const s = String(raw || "").trim().toLowerCase();
  if (s === "queued" || s === "starting" || s === "pending") return "queued";
  if (s === "processing" || s === "running" || s === "in_progress" || s === "generating") return "processing";
  if (s === "succeeded" || s === "completed" || s === "complete" || s === "done") return "succeeded";
  if (s === "cancelled" || s === "canceled") return "cancelled";
  if (s === "failed" || s === "error") return "failed";
  return "processing";
}

function extractSparkStationAudio(jobData, env = process.env) {
  let audioFileId = null;
  let rawAudioUrl = null;

  const inspectItem = item => {
    if (!item) return;
    if (typeof item === "string") {
      if (isSafeSparkStationUrl(item, env) && !rawAudioUrl) {
        rawAudioUrl = item.trim();
      }
      return;
    }
    if (typeof item === "object") {
      const candidateFileId = songSafeId(item.file_id || item.fileId || item.id, 3, 160);
      if (candidateFileId && !audioFileId) {
        const mime = String(item.mime_type || item.content_type || item.type || "").toLowerCase();
        if (!mime || mime.includes("audio") || mime.includes("mp3") || mime.includes("wav") || mime.includes("file") || item.file_id || item.fileId) {
          audioFileId = candidateFileId;
        }
      }
      const candidateUrl = item.url || item.audio_url || item.audioUrl || item.download_url;
      if (typeof candidateUrl === "string" && isSafeSparkStationUrl(candidateUrl, env) && !rawAudioUrl) {
        rawAudioUrl = candidateUrl.trim();
      }
      if (!audioFileId && typeof candidateUrl === "string") {
        const m = candidateUrl.match(/\/v1\/files\/([A-Za-z0-9_-]{3,160})\/content/);
        if (m) audioFileId = m[1];
      }
    }
  };

  if (jobData && Array.isArray(jobData.outputs)) {
    for (const out of jobData.outputs) inspectItem(out);
  }
  if (jobData && jobData.result) {
    inspectItem(jobData.result);
    if (jobData.result.audio) inspectItem(jobData.result.audio);
    if (Array.isArray(jobData.result.files)) {
      for (const f of jobData.result.files) inspectItem(f);
    }
  }
  if (jobData) {
    if (jobData.audio_url || jobData.audioUrl || jobData.file_id || jobData.fileId) {
      inspectItem(jobData);
    }
  }

  return { audioFileId, rawAudioUrl };
}

function getSparkStationErrorMessage(data, fallback) {
  if (!data) return fallback;
  if (typeof data.error === "string" && data.error.trim()) return data.error.trim().slice(0, 300);
  if (data.error && typeof data.error.message === "string" && data.error.message.trim()) {
    return data.error.message.trim().slice(0, 300);
  }
  if (typeof data.message === "string" && data.message.trim()) return data.message.trim().slice(0, 300);
  if (typeof data.detail === "string" && data.detail.trim()) return data.detail.trim().slice(0, 300);
  return fallback;
}

function buildAuthenticatedAudioUrl(req, jobId, env = process.env) {
  const configuredOrigin = String(env.PUBLIC_BACKEND_URL || "").trim().replace(/\/+$/, "");
  if (configuredOrigin && /^https:\/\/[a-zA-Z0-9.-]+(:\d{1,5})?$/.test(configuredOrigin)) {
    return `${configuredOrigin}/api/ai/song/audio/${encodeURIComponent(jobId)}`;
  }
  const rawHost = String((req && req.get && req.get("host")) || "").trim();
  const safeHost = /^[a-zA-Z0-9.-]+(:\d{1,5})?$/.test(rawHost) ? rawHost : "";
  const xfProto = String((req && req.headers && req.headers["x-forwarded-proto"]) || "").split(",")[0].trim().toLowerCase();
  const proto = xfProto === "http" || xfProto === "https" ? xfProto : (req && req.protocol === "http" ? "http" : "https");
  if (safeHost) {
    return `${proto}://${safeHost}/api/ai/song/audio/${encodeURIComponent(jobId)}`;
  }
  return `/api/ai/song/audio/${encodeURIComponent(jobId)}`;
}

async function sparkStationReserveCredits({
  dbInstance,
  userRef,
  owner,
  creditCost,
  idempotencyRef,
  uid,
  keyHash,
  serverTimestamp
}) {
  return dbInstance.runTransaction(async tx => {
    const [uSnap, iSnap] = await Promise.all([tx.get(userRef), tx.get(idempotencyRef)]);
    if (!uSnap.exists) {
      throw getError("User record not found.", 404);
    }

    if (iSnap.exists) {
      const existing = iSnap.data() || {};
      if (existing.jobId) {
        return {
          duplicate: true,
          jobId: existing.jobId,
          status: existing.status || "processing",
          providerName: existing.providerName || "SparkStation AI Music"
        };
      }
      if (existing.status === "reserving") {
        throw getError("A song generation with this request key is already being submitted.", 409);
      }
    }

    const user = uSnap.data() || {};
    const unlimited = Boolean(owner || hasUnlimited(user));
    const credits = Number(user.credits || 0);
    const pendingVideoCredits = Number(user.pendingAi || 0) * AI_CREDIT_COST;
    const pendingSongCredits = Number(user.pendingSongCredits || 0);
    const available = credits - pendingVideoCredits - pendingSongCredits;

    if (!unlimited && available < creditCost) {
      throw getError(`Not enough credits. AI song generation requires ${creditCost} credits.`, 402);
    }

    const reservedCredits = unlimited ? 0 : creditCost;
    if (reservedCredits > 0) {
      tx.update(userRef, {
        pendingSongCredits: pendingSongCredits + reservedCredits,
        updatedAt: serverTimestamp()
      });
    }

    tx.set(idempotencyRef, {
      uid,
      keyHash,
      status: "reserving",
      reservedCredits,
      unlimitedAtReservation: unlimited,
      createdAtMs: Date.now()
    });

    return {
      duplicate: false,
      reservedCredits,
      unlimitedAtReservation: unlimited
    };
  });
}

async function sparkStationReleaseReservation({
  dbInstance,
  userRef,
  idempotencyRef,
  reservedCredits,
  reason,
  serverTimestamp
}) {
  await dbInstance.runTransaction(async tx => {
    const [uSnap, iSnap] = await Promise.all([
      tx.get(userRef),
      idempotencyRef ? tx.get(idempotencyRef) : Promise.resolve(null)
    ]);

    if (uSnap.exists && reservedCredits > 0) {
      const user = uSnap.data() || {};
      tx.update(userRef, {
        pendingSongCredits: Math.max(0, Number(user.pendingSongCredits || 0) - reservedCredits),
        updatedAt: serverTimestamp()
      });
    }

    if (idempotencyRef && iSnap && iSnap.exists) {
      tx.update(idempotencyRef, {
        status: "failed_submission",
        error: String(reason || "Submission failed.").slice(0, 240),
        updatedAtMs: Date.now()
      });
    }
  });
}

async function sparkStationSettleJob({
  dbInstance,
  jobRef,
  userRef,
  status,
  audioFileId,
  rawAudioUrl,
  errorMessage,
  serverTimestamp
}) {
  return dbInstance.runTransaction(async tx => {
    const [jSnap, uSnap] = await Promise.all([tx.get(jobRef), tx.get(userRef)]);
    if (!jSnap.exists) return null;

    const job = jSnap.data() || {};
    if (job.settled === true) {
      return {
        alreadySettled: true,
        status: job.status,
        charged: Boolean(job.charged),
        creditsCharged: Number(job.creditsCharged || 0),
        audioFileId: job.audioFileId || null,
        rawAudioUrl: job.rawAudioUrl || null,
        error: job.error || null
      };
    }

    if (!uSnap.exists) {
      throw getError("User record not found during credit settlement.", 404);
    }

    const user = uSnap.data() || {};
    const unlimited = Boolean(
      job.unlimitedAtReservation === true || job.isOwner === true || isOwner(job.uid)
    );
    const reservedCredits = Math.max(0, Number(job.reservedCredits || 0));
    const userUpdate = {
      pendingSongCredits: Math.max(0, Number(user.pendingSongCredits || 0) - reservedCredits),
      updatedAt: serverTimestamp()
    };

    const jobUpdate = {
      settled: true,
      status,
      completedAt: serverTimestamp(),
      completedAtMs: Date.now()
    };

    let charged = false;
    let creditsCharged = 0;

    if (status === "succeeded") {
      if (!unlimited && reservedCredits > 0) {
        userUpdate.credits = Math.max(0, Number(user.credits || 0) - reservedCredits);
        charged = true;
        creditsCharged = reservedCredits;
      }
      if (audioFileId) jobUpdate.audioFileId = audioFileId;
      if (rawAudioUrl) jobUpdate.rawAudioUrl = rawAudioUrl;
      jobUpdate.charged = charged;
      jobUpdate.creditsCharged = creditsCharged;
      jobUpdate.error = null;
    } else {
      jobUpdate.charged = false;
      jobUpdate.creditsCharged = 0;
      jobUpdate.error = String(errorMessage || `Song generation ${status}.`).slice(0, 300);
    }

    tx.update(userRef, userUpdate);
    tx.update(jobRef, jobUpdate);

    return {
      alreadySettled: false,
      status,
      charged,
      creditsCharged,
      audioFileId: audioFileId || job.audioFileId || null,
      rawAudioUrl: rawAudioUrl || job.rawAudioUrl || null,
      error: jobUpdate.error || null
    };
  });
}

function registerSparkStationAiSongRoutes(targetApp, deps = {}) {
  const dbInstance = deps.db || db;
  const authMw = deps.auth || auth;
  const ensureUserFn = deps.ensureUser || ensureUser;
  const env = deps.env || process.env;
  const fetchImpl = deps.fetchImpl || global.fetch;
  const serverTimestamp = deps.serverTimestamp || (() => admin.firestore.FieldValue.serverTimestamp());
  const pollSleepMs = typeof deps.pollSleepMs === "number" ? deps.pollSleepMs : 1200;

  if (typeof fetchImpl !== "function") {
    throw new Error("Node.js 18+ global fetch is required for SparkStation AI Song routes.");
  }

  targetApp.get("/api/ai/song/config", authMw, async (_req, res) => {
    const cfg = getSparkStationConfig(env);
    return res.status(200).json({
      configured: cfg.configured,
      provider: cfg.provider,
      providerName: cfg.providerName,
      creditCost: cfg.creditCost,
      maxDurationSec: cfg.maxDurationSec,
      supportedFormats: cfg.supportedFormats,
      supportedLanguages: cfg.supportedLanguages,
      supportsCancel: cfg.supportsCancel,
      supportsVocals: cfg.supportsVocals,
      supportsDuet: cfg.supportsDuet,
      supportsLyricsGeneration: cfg.supportsLyricsGeneration,
      separateStems: cfg.separateStems,
      message: cfg.message
    });
  });

  targetApp.post("/api/ai/song/lyrics", authMw, async (req, res) => {
    try {
      const cfg = getSparkStationConfig(env);
      if (!cfg.configured) {
        return res.status(503).json({
          error: cfg.message,
          configured: false,
          creditsCharged: 0
        });
      }

      const apiKey = String(env.SPARKSTATION_API_KEY).trim();
      const prompt = String(req.body?.prompt || req.body?.theme || "").trim().slice(0, 1200);
      const existingLyrics = String(req.body?.existingLyrics || "").trim().slice(0, 3000);
      const languageInfo = mapSparkStationLanguage(req.body?.language || "hi");
      const vocalMap = mapSparkStationVocals("lyrics_to_song", req.body?.vocalType || "male");
      const genre = String(req.body?.genre || "bollywood").trim().toLowerCase().slice(0, 40);
      const mood = String(req.body?.mood || "romantic").trim().toLowerCase().slice(0, 40);
      const duetStructure = String(req.body?.duetStructure || "alternating_verses").trim().toLowerCase().slice(0, 40);
      const lengthSeconds = Math.max(15, Math.min(300, Math.round(Number(req.body?.durationSec || req.body?.lengthSeconds || 120))));

      if (!existingLyrics && prompt.length < 4) {
        return res.status(400).json({ error: "Please provide a song theme or prompt (min 4 characters)." });
      }

      const lyricsTheme = buildDuetLyricsPrompt({
        prompt: prompt || "Original heartfelt song",
        languageInfo,
        genre,
        mood,
        vocalType: vocalMap.vocalType,
        duetStructure
      });

      const bodyPayload = {
        mode: existingLyrics ? "polish" : "write",
        theme: prompt || `${mood} ${genre} song in ${languageInfo.label}`,
        music_prompt: lyricsTheme,
        language: languageInfo.label,
        language_code: languageInfo.code,
        length_seconds: lengthSeconds
      };
      if (!vocalMap.isInstrumental) {
        bodyPayload.vocalist = vocalMap.vocalist;
        bodyPayload.vocals = vocalMap.vocals;
      }
      if (vocalMap.vocalType === "duet") {
        bodyPayload.duet_structure = duetStructure;
      }
      if (existingLyrics) {
        bodyPayload.existing_lyrics = existingLyrics;
      }

      const idemKey = String(req.headers["idempotency-key"] || `lyrics-${req.user.uid}-${Date.now()}`).trim().slice(0, 140);
      const upstreamRes = await fetchImpl(`${cfg.baseUrl}/music/lyrics`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${apiKey}`,
          "Content-Type": "application/json",
          "Idempotency-Key": idemKey
        },
        body: JSON.stringify(bodyPayload),
        signal: AbortSignal.timeout(25000)
      });

      let jobData = await upstreamRes.json().catch(() => ({}));
      if (!upstreamRes.ok) {
        return res.status(502).json({
          error: getSparkStationErrorMessage(jobData, `Lyrics provider returned HTTP ${upstreamRes.status}.`),
          creditsCharged: 0
        });
      }

      const jobId = songSafeId(jobData.id || jobData.job_id, 3, 160);
      let status = mapSparkStationStatus(jobData.status || (jobData.result && jobData.result.lyrics ? "succeeded" : "processing"));
      let attempts = 0;

      while (jobId && (status === "queued" || status === "processing") && attempts < 10) {
        if (pollSleepMs > 0) {
          await new Promise(resolve => setTimeout(resolve, pollSleepMs));
        }
        attempts += 1;
        const pollRes = await fetchImpl(`${cfg.baseUrl}/jobs/${encodeURIComponent(jobId)}`, {
          method: "GET",
          headers: { Authorization: `Bearer ${apiKey}` },
          signal: AbortSignal.timeout(15000)
        });
        if (!pollRes.ok) break;
        const polled = await pollRes.json().catch(() => ({}));
        if (polled && typeof polled === "object") {
          jobData = polled;
          status = mapSparkStationStatus(polled.status);
        }
      }

      if (status === "failed" || status === "cancelled") {
        return res.status(502).json({
          error: getSparkStationErrorMessage(jobData, `Lyrics generation ${status}.`),
          jobId: jobId || null,
          status,
          creditsCharged: 0
        });
      }

      if (status !== "succeeded") {
        return res.status(202).json({
          success: true,
          jobId: jobId || null,
          status,
          lyrics: "",
          provider: "sparkstation",
          providerName: "SparkStation AI Lyrics",
          message: "Lyrics generation is still processing. Please retry shortly."
        });
      }

      const lyrics = String(
        (jobData.result && jobData.result.lyrics) || jobData.lyrics || ""
      ).trim();

      if (!lyrics) {
        return res.status(502).json({
          error: "Lyrics provider completed without returning lyrics text.",
          jobId: jobId || null,
          status: "failed",
          creditsCharged: 0
        });
      }

      return res.status(200).json({
        success: true,
        jobId: jobId || `lyrics_${songHashKey(Date.now() + req.user.uid)}`,
        status: "succeeded",
        title: String((jobData.result && jobData.result.title) || "").trim() || null,
        lyrics,
        romanizedLyrics: (jobData.result && jobData.result.roman) || null,
        language: languageInfo.code,
        languageLabel: languageInfo.label,
        vocalType: vocalMap.vocalType,
        vocalist: vocalMap.vocalist || null,
        duetStructure: vocalMap.vocalType === "duet" ? duetStructure : null,
        separateStems: false,
        creditsCharged: 0,
        provider: "sparkstation",
        providerName: "SparkStation AI Lyrics"
      });
    } catch (err) {
      console.error("AI SONG LYRICS ERROR:", err.message);
      return res.status(err.statusCode || 502).json({
        error: err.message || "Could not generate lyrics.",
        creditsCharged: 0
      });
    }
  });

  targetApp.post("/api/ai/song/generate", authMw, async (req, res) => {
    let userRef = null;
    let idempotencyRef = null;
    let reservedCredits = 0;
    let reservationCreated = false;

    try {
      const cfg = getSparkStationConfig(env);
      if (!cfg.configured) {
        return res.status(503).json({
          error: cfg.message,
          configured: false,
          creditsCharged: 0
        });
      }

      const rawIdemKey = String(
        req.headers["idempotency-key"] || req.body?.clientRequestId || ""
      ).trim();
      if (!rawIdemKey || rawIdemKey.length < 4 || rawIdemKey.length > 160) {
        return res.status(400).json({
          error: "Valid Idempotency-Key header or clientRequestId is required."
        });
      }

      const mode = String(req.body?.mode || "text_to_song").trim().toLowerCase();
      if (!AI_SONG_VALID_MODES.has(mode)) {
        return res.status(400).json({ error: "Invalid song generation mode." });
      }

      const prompt = String(req.body?.prompt || "").trim().slice(0, 1200);
      const lyrics = String(req.body?.lyrics || "").trim().slice(0, 4000);
      const title = String(req.body?.title || "Untitled AI Song").trim().slice(0, 80) || "Untitled AI Song";
      const language = String(req.body?.language || "hi").trim().toLowerCase().slice(0, 24);
      const genre = String(req.body?.genre || "pop").trim().toLowerCase().slice(0, 40);
      const mood = String(req.body?.mood || "energetic").trim().toLowerCase().slice(0, 40);
      const arrangement = String(req.body?.arrangement || "full_band").trim().toLowerCase().slice(0, 60);
      const vocalType = String(req.body?.vocalType || "male").trim().toLowerCase().slice(0, 24);
      const maleVocalStyle = String(req.body?.maleVocalStyle || "").trim().slice(0, 60);
      const femaleVocalStyle = String(req.body?.femaleVocalStyle || "").trim().slice(0, 60);
      const duetStructure = String(req.body?.duetStructure || "alternating_verses").trim().toLowerCase().slice(0, 40);
      const vocalDirection = String(req.body?.vocalDirection || "").trim().slice(0, 300);
      const bpm = Number(req.body?.bpm || 120);
      const durationSec = Number(req.body?.durationSec || req.body?.duration || 60);
      const format = String(req.body?.format || "mp3").trim().toLowerCase();
      const instruments = Array.isArray(req.body?.instruments)
        ? req.body.instruments.map(x => String(x).slice(0, 32)).slice(0, 8)
        : [];

      if (!Number.isFinite(bpm) || !Number.isFinite(durationSec)) {
        return res.status(400).json({ error: "Invalid bpm or durationSec." });
      }
      if (!AI_SONG_VALID_FORMATS.has(format)) {
        return res.status(400).json({ error: "Unsupported audio format. Use mp3 or wav." });
      }
      if (mode === "lyrics_to_song" && lyrics.length < 10) {
        return res.status(400).json({ error: "Please provide at least 10 characters of original lyrics." });
      }
      if (mode !== "lyrics_to_song" && prompt.length < 6) {
        return res.status(400).json({ error: "Please provide a descriptive song prompt (min 6 characters)." });
      }

      userRef = await ensureUserFn(req.user);
      const keyHash = songHashKey(rawIdemKey);
      idempotencyRef = dbInstance.collection("aiSongIdempotency").doc(`${req.user.uid}_${keyHash}`);

      const reservation = await sparkStationReserveCredits({
        dbInstance,
        userRef,
        owner: req.isOwner,
        creditCost: cfg.creditCost,
        idempotencyRef,
        uid: req.user.uid,
        keyHash,
        serverTimestamp
      });

      if (reservation.duplicate) {
        return res.status(200).json({
          success: true,
          duplicate: true,
          jobId: reservation.jobId,
          predictionId: reservation.jobId,
          status: reservation.status,
          providerName: reservation.providerName,
          creditsCharged: 0,
          message: "Existing song job returned (idempotent replay)."
        });
      }

      reservedCredits = reservation.reservedCredits;
      reservationCreated = true;

      const built = buildSparkStationGeneratePayload({
        title,
        mode,
        prompt,
        lyrics,
        language,
        genre,
        mood,
        arrangement,
        vocalType,
        maleVocalStyle,
        femaleVocalStyle,
        duetStructure,
        vocalDirection,
        bpm,
        durationSec,
        format,
        instruments,
        maxDurationSec: cfg.maxDurationSec,
        model: cfg.model
      });

      const apiKey = String(env.SPARKSTATION_API_KEY).trim();
      const upstreamRes = await fetchImpl(`${cfg.baseUrl}/music/generate`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${apiKey}`,
          "Content-Type": "application/json",
          "Idempotency-Key": rawIdemKey
        },
        body: JSON.stringify(built.payload),
        signal: AbortSignal.timeout(30000)
      });

      const providerJob = await upstreamRes.json().catch(() => ({}));
      const providerJobId = songSafeId(providerJob.id || providerJob.job_id, 3, 160);
      if (!upstreamRes.ok || !providerJobId) {
        throw getError(
          getSparkStationErrorMessage(providerJob, `SparkStation returned HTTP ${upstreamRes.status}.`),
          502
        );
      }

      const mappedStatus = mapSparkStationStatus(providerJob.status || "queued");
      const jobRef = dbInstance.collection("aiSongJobs").doc(providerJobId);
      const batch = dbInstance.batch();
      batch.set(jobRef, {
        uid: req.user.uid,
        title,
        mode,
        language: built.languageInfo.code,
        languageLabel: built.languageInfo.label,
        genre: built.cleanGenre,
        mood: built.cleanMood,
        arrangement: built.cleanArrangement,
        vocalType: built.vocalMap.vocalType,
        vocalist: built.vocalMap.vocalist || null,
        vocals: built.vocalMap.vocals,
        duetStructure: built.vocalMap.vocalType === "duet" ? duetStructure : null,
        bpm: built.safeBpm,
        durationSec: built.safeDuration,
        format: built.safeFormat,
        separateStems: false,
        provider: "sparkstation",
        providerName: "SparkStation AI Music",
        providerJobId,
        status: mappedStatus,
        isOwner: req.isOwner,
        unlimitedAtReservation: reservation.unlimitedAtReservation,
        reservedCredits,
        creditCost: reservedCredits,
        charged: false,
        creditsCharged: 0,
        settled: false,
        audioFileId: null,
        rawAudioUrl: null,
        error: null,
        createdAtMs: Date.now(),
        createdAt: serverTimestamp()
      });
      batch.update(idempotencyRef, {
        jobId: providerJobId,
        status: mappedStatus,
        providerName: "SparkStation AI Music",
        updatedAtMs: Date.now()
      });
      await batch.commit();

      return res.status(202).json({
        success: true,
        jobId: providerJobId,
        predictionId: providerJobId,
        status: mappedStatus,
        provider: "sparkstation",
        providerName: "SparkStation AI Music",
        vocalType: built.vocalMap.vocalType,
        vocalist: built.vocalMap.vocalist || null,
        vocals: built.vocalMap.vocals,
        language: built.languageInfo.code,
        separateStems: false,
        creditsReserved: reservedCredits,
        creditsCharged: 0,
        message: "Song generation submitted to SparkStation. Credits are charged only after successful completion."
      });
    } catch (err) {
      if (reservationCreated && userRef) {
        await sparkStationReleaseReservation({
          dbInstance,
          userRef,
          idempotencyRef,
          reservedCredits,
          reason: err.message,
          serverTimestamp
        }).catch(relErr => console.error("AI SONG RELEASE ERROR:", relErr.message));
      }
      console.error("AI SONG GENERATE ERROR:", err.message);
      return res.status(err.statusCode || 500).json({
        error: err.message || "Could not start song generation. No credits charged.",
        creditsCharged: 0
      });
    }
  });

  targetApp.get("/api/ai/song/status/:jobId", authMw, async (req, res) => {
    try {
      const jobId = songSafeId(req.params.jobId, 3, 160);
      if (!jobId) {
        return res.status(400).json({ error: "Invalid job ID." });
      }

      const jobRef = dbInstance.collection("aiSongJobs").doc(jobId);
      const jobSnap = await jobRef.get();
      if (!jobSnap.exists) {
        return res.status(404).json({ error: "Song job not found." });
      }

      const job = jobSnap.data() || {};
      if (job.uid !== req.user.uid) {
        return res.status(403).json({ error: "You do not have permission to access this song job." });
      }

      if (job.settled === true) {
        const audioUrl = job.status === "succeeded" ? buildAuthenticatedAudioUrl(req, jobId, env) : null;
        return res.status(200).json({
          success: true,
          jobId,
          status: job.status,
          progressPercent: job.status === "succeeded" ? 100 : 0,
          audioUrl,
          durationMs: Number(job.durationSec || 0) * 1000,
          creditsCharged: Number(job.creditsCharged || 0),
          provider: job.provider || "sparkstation",
          providerName: job.providerName || "SparkStation AI Music",
          vocalType: job.vocalType || "male",
          vocalist: job.vocalist || null,
          language: job.language || "hi",
          separateStems: false,
          error: job.error || null,
          message: job.status === "succeeded"
            ? "Song ready for authenticated download."
            : (job.error || `Song generation ${job.status}.`)
        });
      }

      const cfg = getSparkStationConfig(env);
      if (!cfg.configured) {
        return res.status(503).json({ error: cfg.message });
      }

      const apiKey = String(env.SPARKSTATION_API_KEY).trim();
      const providerJobId = songSafeId(job.providerJobId || jobId, 3, 160);
      const upstreamRes = await fetchImpl(`${cfg.baseUrl}/jobs/${encodeURIComponent(providerJobId)}`, {
        method: "GET",
        headers: { Authorization: `Bearer ${apiKey}` },
        signal: AbortSignal.timeout(20000)
      });

      const upstreamData = await upstreamRes.json().catch(() => ({}));
      if (!upstreamRes.ok) {
        return res.status(502).json({
          error: getSparkStationErrorMessage(upstreamData, `Status lookup failed (HTTP ${upstreamRes.status}).`)
        });
      }

      let status = mapSparkStationStatus(upstreamData.status);
      const { audioFileId, rawAudioUrl } = extractSparkStationAudio(upstreamData, env);
      let errorMsg = status === "failed" || status === "cancelled"
        ? getSparkStationErrorMessage(upstreamData, `Song generation ${status}.`)
        : null;

      if (status === "succeeded" && !audioFileId && !rawAudioUrl) {
        status = "failed";
        errorMsg = "SparkStation completed without returning a playable audio file. Pending credits released.";
      }

      const userRef = dbInstance.collection("users").doc(req.user.uid);
      if (status === "succeeded" || status === "failed" || status === "cancelled") {
        const settled = await sparkStationSettleJob({
          dbInstance,
          jobRef,
          userRef,
          status,
          audioFileId,
          rawAudioUrl,
          errorMessage: errorMsg,
          serverTimestamp
        });
        const finalStatus = settled ? settled.status : status;
        const audioUrl = finalStatus === "succeeded" ? buildAuthenticatedAudioUrl(req, jobId, env) : null;
        return res.status(200).json({
          success: true,
          jobId,
          status: finalStatus,
          progressPercent: finalStatus === "succeeded" ? 100 : 0,
          audioUrl,
          durationMs: Number(job.durationSec || 0) * 1000,
          creditsCharged: settled ? Number(settled.creditsCharged || 0) : 0,
          provider: "sparkstation",
          providerName: "SparkStation AI Music",
          vocalType: job.vocalType || "male",
          vocalist: job.vocalist || null,
          language: job.language || "hi",
          separateStems: false,
          error: settled ? settled.error : errorMsg,
          message: finalStatus === "succeeded"
            ? "Song ready for authenticated download."
            : (settled && settled.error) || `Song generation ${finalStatus}.`
        });
      }

      await jobRef.update({ status, updatedAtMs: Date.now() });
      return res.status(200).json({
        success: true,
        jobId,
        status,
        progressPercent: status === "queued" ? 15 : 55,
        audioUrl: null,
        durationMs: Number(job.durationSec || 0) * 1000,
        creditsCharged: 0,
        provider: "sparkstation",
        providerName: "SparkStation AI Music",
        vocalType: job.vocalType || "male",
        vocalist: job.vocalist || null,
        language: job.language || "hi",
        separateStems: false,
        error: null,
        message: status === "queued" ? "Queued on SparkStation…" : "Generating your song on SparkStation…"
      });
    } catch (err) {
      console.error("AI SONG STATUS ERROR:", err.message);
      return res.status(err.statusCode || 500).json({
        error: err.message || "Could not check song status."
      });
    }
  });

  targetApp.post("/api/ai/song/cancel/:jobId", authMw, async (req, res) => {
    try {
      const jobId = songSafeId(req.params.jobId, 3, 160);
      if (!jobId) {
        return res.status(400).json({ error: "Invalid job ID." });
      }

      const jobRef = dbInstance.collection("aiSongJobs").doc(jobId);
      const jobSnap = await jobRef.get();
      if (!jobSnap.exists) {
        return res.status(404).json({ error: "Song job not found." });
      }

      const job = jobSnap.data() || {};
      if (job.uid !== req.user.uid) {
        return res.status(403).json({ error: "You do not have permission to cancel this song job." });
      }

      if (job.settled === true) {
        return res.status(200).json({
          success: true,
          jobId,
          status: job.status,
          creditsCharged: Number(job.creditsCharged || 0),
          message: `Job already finalized as ${job.status}.`
        });
      }

      const cfg = getSparkStationConfig(env);
      if (cfg.configured) {
        const apiKey = String(env.SPARKSTATION_API_KEY).trim();
        const providerJobId = songSafeId(job.providerJobId || jobId, 3, 160);
        await fetchImpl(`${cfg.baseUrl}/jobs/${encodeURIComponent(providerJobId)}/cancel`, {
          method: "POST",
          headers: { Authorization: `Bearer ${apiKey}` },
          signal: AbortSignal.timeout(10000)
        }).catch(() => null);
      }

      const userRef = dbInstance.collection("users").doc(req.user.uid);
      await sparkStationSettleJob({
        dbInstance,
        jobRef,
        userRef,
        status: "cancelled",
        audioFileId: null,
        rawAudioUrl: null,
        errorMessage: "Cancelled by user.",
        serverTimestamp
      });

      return res.status(200).json({
        success: true,
        jobId,
        status: "cancelled",
        creditsCharged: 0,
        message: "Song job cancelled and pending credits released."
      });
    } catch (err) {
      console.error("AI SONG CANCEL ERROR:", err.message);
      return res.status(err.statusCode || 500).json({
        error: err.message || "Could not cancel song job."
      });
    }
  });

  targetApp.get("/api/ai/song/audio/:jobId", authMw, async (req, res) => {
    try {
      const jobId = songSafeId(req.params.jobId, 3, 160);
      if (!jobId) {
        return res.status(400).json({ error: "Invalid job ID." });
      }

      const jobRef = dbInstance.collection("aiSongJobs").doc(jobId);
      const jobSnap = await jobRef.get();
      if (!jobSnap.exists) {
        return res.status(404).json({ error: "Song job not found." });
      }

      const job = jobSnap.data() || {};
      if (job.uid !== req.user.uid) {
        return res.status(403).json({ error: "You do not have permission to download this audio." });
      }
      if (job.status !== "succeeded") {
        return res.status(409).json({ error: "Song audio is not ready yet." });
      }

      const cfg = getSparkStationConfig(env);
      const apiKey = String(env.SPARKSTATION_API_KEY || "").trim();
      let targetUrl = null;
      let sendApiKey = false;

      if (job.audioFileId && songSafeId(job.audioFileId, 3, 160)) {
        if (!apiKey) {
          return res.status(503).json({ error: "Server audio proxy is missing SPARKSTATION_API_KEY." });
        }
        targetUrl = `${cfg.baseUrl}/files/${encodeURIComponent(job.audioFileId)}/content`;
        sendApiKey = true;
      } else if (job.rawAudioUrl && isSafeSparkStationUrl(job.rawAudioUrl, env)) {
        targetUrl = job.rawAudioUrl;
        sendApiKey = Boolean(apiKey && isPrimarySparkStationHost(targetUrl));
      } else {
        return res.status(404).json({ error: "No valid audio source available for this job." });
      }

      const fetchAudio = async (url, includeKey) => {
        const headers = {};
        if (includeKey && apiKey) {
          headers.Authorization = `Bearer ${apiKey}`;
        }
        return fetchImpl(url, {
          method: "GET",
          headers,
          redirect: "manual",
          signal: AbortSignal.timeout(45000)
        });
      };

      let upstream = await fetchAudio(targetUrl, sendApiKey);
      if (upstream.status >= 300 && upstream.status < 400) {
        const loc = upstream.headers && upstream.headers.get ? upstream.headers.get("location") : "";
        if (!loc || !isSafeSparkStationUrl(loc, env)) {
          return res.status(502).json({ error: "Blocked unsafe upstream audio redirect." });
        }
        upstream = await fetchAudio(loc, isPrimarySparkStationHost(loc));
      }

      if (!upstream.ok) {
        return res.status(502).json({ error: `Failed to stream song audio (HTTP ${upstream.status}).` });
      }

      const ext = AI_SONG_VALID_FORMATS.has(String(job.format || "").toLowerCase())
        ? String(job.format).toLowerCase()
        : "mp3";
      const safeFileTitle = String(job.title || "ai_song")
        .replace(/[^A-Za-z0-9._-]+/g, "_")
        .replace(/^_+|_+$/g, "")
        .slice(0, 60) || "ai_song";
      const upstreamContentType = (upstream.headers && upstream.headers.get && upstream.headers.get("content-type")) || "";
      const contentType = upstreamContentType.toLowerCase().startsWith("audio/")
        ? upstreamContentType
        : (ext === "wav" ? "audio/wav" : "audio/mpeg");

      res.setHeader("Content-Type", contentType);
      res.setHeader("Content-Disposition", `attachment; filename="${safeFileTitle}.${ext}"`);
      res.setHeader("Cache-Control", "private, no-store");
      res.setHeader("X-Content-Type-Options", "nosniff");

      const contentLength = upstream.headers && upstream.headers.get && upstream.headers.get("content-length");
      if (contentLength && /^\d+$/.test(contentLength)) {
        res.setHeader("Content-Length", contentLength);
      }

      if (upstream.body && typeof upstream.body.getReader === "function") {
        Readable.fromWeb(upstream.body).pipe(res);
        return;
      }

      const arrayBuf = await upstream.arrayBuffer();
      return res.status(200).send(Buffer.from(arrayBuf));
    } catch (err) {
      console.error("AI SONG AUDIO PROXY ERROR:", err.message);
      if (res.headersSent) return;
      return res.status(err.statusCode || 502).json({
        error: err.message || "Could not stream generated audio."
      });
    }
  });

  targetApp.get("/api/ai/song/history", authMw, async (req, res) => {
    try {
      const snap = await dbInstance
        .collection("aiSongJobs")
        .where("uid", "==", req.user.uid)
        .limit(50)
        .get();

      const items = [];
      snap.forEach(doc => {
        const d = doc.data() || {};
        items.push({
          jobId: doc.id,
          title: d.title || "Untitled AI Song",
          mode: d.mode || "text_to_song",
          language: d.language || "hi",
          genre: d.genre || "pop",
          mood: d.mood || "energetic",
          arrangement: d.arrangement || "full_band",
          vocalType: d.vocalType || "male",
          vocalist: d.vocalist || null,
          bpm: Number(d.bpm || 120),
          durationSec: Number(d.durationSec || 0),
          format: d.format || "mp3",
          status: d.status || "processing",
          creditsCharged: Number(d.creditsCharged || 0),
          audioUrl: d.status === "succeeded" ? buildAuthenticatedAudioUrl(req, doc.id, env) : null,
          separateStems: false,
          error: d.error || null,
          provider: d.provider || "sparkstation",
          providerName: d.providerName || "SparkStation AI Music",
          createdAtMs: Number(d.createdAtMs || 0)
        });
      });

      items.sort((a, b) => b.createdAtMs - a.createdAtMs);
      return res.status(200).json({ success: true, items });
    } catch (err) {
      console.error("AI SONG HISTORY ERROR:", err.message);
      return res.status(500).json({ error: "Could not load song history." });
    }
  });
}

registerSparkStationAiSongRoutes(app, {
  db,
  auth,
  ensureUser,
  env: process.env,
  fetchImpl: global.fetch
});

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

module.exports = {
  app,
  registerSparkStationAiSongRoutes,
  getSparkStationConfig,
  getSparkStationBaseUrl,
  isSafeSparkStationUrl,
  mapSparkStationVocals,
  mapSparkStationLanguage,
  buildDuetLyricsPrompt,
  buildSparkStationGeneratePayload,
  extractSparkStationAudio
};

if (require.main === module) {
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
}
