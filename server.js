
// Video Master AI by DJ Gyan Singh
// Backend: Firebase + Razorpay + Replicate + Jamendo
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

// ---------- Firebase ----------
const serviceAccountJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;

if (!serviceAccountJson) {
  throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON is missing");
}

if (!admin.apps.length) {
  admin.initializeApp({
    credential: admin.credential.cert(JSON.parse(serviceAccountJson))
  });
}

const db = admin.firestore();

// ---------- Razorpay ----------
const razorpay = new Razorpay({
  key_id: process.env.RAZORPAY_KEY_ID,
  key_secret: process.env.RAZORPAY_KEY_SECRET
});

// ---------- Configuration ----------
const MODEL = "bytedance/seedance-1-pro";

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

// ---------- Image Upload ----------
const upload = multer({
  storage: multer.memoryStorage(),
  limits: {
    fileSize: 2 * 1024 * 1024
  },
  fileFilter: (_req, file, cb) => {
    const allowed = [
      "image/jpeg",
      "image/png",
      "image/webp"
    ];

    if (!allowed.includes(file.mimetype)) {
      return cb(new Error("Only JPG, PNG and WEBP images are allowed."));
    }

    cb(null, true);
  }
});

// ---------- Helpers ----------
function requireEnv(name) {
  if (!process.env[name]) {
    throw new Error("Missing environment variable: " + name);
  }
}

function hasUnlimited(user) {
  return Number(user.unlimitedUntilEpochMs || 0) > Date.now();
}

function getOutputUrl(output) {
  if (typeof output === "string") return output;

  if (Array.isArray(output)) {
    return output.find(item => typeof item === "string") || null;
  }

  return null;
}

// ---------- Firebase Authentication ----------
async function auth(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    const token = header.startsWith("Bearer ")
      ? header.slice(7)
      : "";

    if (!token) {
      return res.status(401).json({
        error: "Firebase login required."
      });
    }

    req.user = await admin.auth().verifyIdToken(token);
    next();

  } catch (_error) {
    return res.status(401).json({
      error: "Invalid or expired Firebase login."
    });
  }
}

// ---------- Create User ----------
async function ensureUser(uid) {
  const ref = db.collection("users").doc(uid);

  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);

    if (!snap.exists) {
      tx.set(ref, {
        credits: 5,
        pendingAi: 0,
        activePlan: "free",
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

      if (Object.keys(patch).length) {
        tx.update(ref, patch);
      }
    }
  });

  return ref;
}

// ---------- Health ----------
app.get("/", (_req, res) => {
  res.json({
    ok: true,
    service: "Video Master AI Backend",
    version: "2.0"
  });
});

app.get("/health", (_req, res) => {
  res.json({ ok: true });
});

// ---------- Credits ----------
app.get("/api/credits", auth, async (req, res) => {
  try {
    const ref = await ensureUser(req.user.uid);
    const snap = await ref.get();
    const user = snap.data() || {};

    res.json({
      credits: Number(user.credits || 0),
      pendingAi: Number(user.pendingAi || 0),
      activePlan: user.activePlan || "free",
      unlimited: hasUnlimited(user),
      unlimitedUntilEpochMs: user.unlimitedUntilEpochMs || null
    });

  } catch (error) {
    res.status(500).json({ error: error.message });
  }
});

// ---------- Create Razorpay Order ----------
app.post("/api/payment/create-order", auth, async (req, res) => {
  try {
    requireEnv("RAZORPAY_KEY_ID");
    requireEnv("RAZORPAY_KEY_SECRET");

    const { planId } = req.body || {};
    const plan = PLANS[planId];

    if (!plan) {
      return res.status(400).json({ error: "Invalid plan." });
    }

    await ensureUser(req.user.uid);

    const order = await razorpay.orders.create({
      amount: plan.price,
      currency: "INR",
      receipt: `vma_${req.user.uid.slice(0, 8)}_${Date.now()}`,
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
    res.status(500).json({ error: error.message });
  }
});

// ---------- Verify Payment ----------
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
      .update(`${razorpay_order_id}|${razorpay_payment_id}`)
      .digest("hex");

    const a = Buffer.from(expected);
    const b = Buffer.from(String(razorpay_signature));

    if (
      a.length !== b.length ||
      !crypto.timingSafeEqual(a, b)
    ) {
      return res.status(400).json({
        error: "Invalid payment signature."
      });
    }

    const [order, payment] = await Promise.all([
      razorpay.orders.fetch(razorpay_order_id),
      razorpay.payments.fetch(razorpay_payment_id)
    ]);

    if (
      payment.status !== "captured" ||
      payment.order_id !== razorpay_order_id ||
      Number(payment.amount) !== plan.price ||
      payment.currency !== "INR" ||
      Number(order.amount) !== plan.price ||
      order.notes?.uid !== req.user.uid ||
      order.notes?.planId !== planId
    ) {
      return res.status(400).json({
        error: "Payment details do not match."
      });
    }

    const userRef = await ensureUser(req.user.uid);
    const paymentRef = db.collection("payments").doc(razorpay_payment_id);

    await db.runTransaction(async tx => {
      const [paymentSnap, userSnap] = await Promise.all([
        tx.get(paymentRef),
        tx.get(userRef)
      ]);

      if (paymentSnap.exists) return;

      const user = userSnap.data() || {};

      const update = {
        activePlan: planId,
        lastPaymentId: razorpay_payment_id,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      };

      if (plan.credits) {
        update.credits =
          Number(user.credits || 0) + plan.credits;
      } else {
        const start = Math.max(
          Date.now(),
          Number(user.unlimitedUntilEpochMs || 0)
        );

        update.unlimitedUntilEpochMs =
          start + plan.days * 24 * 60 * 60 * 1000;
      }

      tx.update(userRef, update);

      tx.create(paymentRef, {
        uid: req.user.uid,
        planId,
        orderId: razorpay_order_id,
        paymentId: razorpay_payment_id,
        amount: plan.price,
        status: "captured",
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });
    });

    res.json({
      success: true,
      message: "Payment verified.",
      planId
    });

  } catch (error) {
    res.status(500).json({ error: error.message });
  }
});

// ---------- Jamendo Music ----------
app.get("/api/music/tracks", auth, async (req, res) => {
  try {
    requireEnv("JAMENDO_CLIENT_ID");

    const q = String(req.query.q || "")
      .trim()
      .slice(0, 100);

    const limit = Math.min(
      50,
      Math.max(1, Number(req.query.limit || 20))
    );

    const url = new URL("https://api.jamendo.com/v3.0/tracks/");

    url.search = new URLSearchParams({
      client_id: process.env.JAMENDO_CLIENT_ID,
      format: "json",
      limit: String(limit),
      audioformat: "mp32",
      imagesize: "300",
      order: "popularity_total"
    }).toString();

    if (q) {
      url.searchParams.set("namesearch", q);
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
      tracks: (data.results || []).map(t => ({
        id: t.id,
        name: t.name,
        artist: t.artist_name,
        album: t.album_name,
        image: t.album_image || t.image,
        audio: t.audio,
        duration: t.duration,
        license: t.license_ccurl
      }))
    });

  } catch (error) {
    res.status(500).json({ error: error.message });
  }
});

// ---------- Reserve AI Credit ----------
async function reserveCredit(uid, userRef) {
  await db.runTransaction(async tx => {
    const snap = await tx.get(userRef);
    const user = snap.data() || {};

    const credits = Number(user.credits || 0);
    const pending = Number(user.pendingAi || 0);

    if (
      !hasUnlimited(user) &&
      credits - pending < AI_CREDIT_COST
    ) {
      const error = new Error("Not enough credits.");
      error.statusCode = 402;
      throw error;
    }

    tx.update(userRef, {
      pendingAi: pending + 1
    });
  });
}

// ---------- Release AI Reservation ----------
async function releaseCredit(uid, jobRef = null) {
  const userRef = db.collection("users").doc(uid);

  await db.runTransaction(async tx => {
    const userSnap = await tx.get(userRef);
    const user = userSnap.data() || {};

    if (jobRef) {
      const jobSnap = await tx.get(jobRef);

      if (!jobSnap.exists || jobSnap.data().settled) {
        return;
      }

      tx.update(jobRef, {
        settled: true,
        status: "failed"
      });
    }

    tx.update(userRef, {
      pendingAi: Math.max(
        0,
        Number(user.pendingAi || 0) - 1
      )
    });
  });
}

// ---------- AI Text-to-Video / Image-to-Video ----------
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

      const mode = String(req.body.mode || "text").toLowerCase();

      const prompt = String(req.body.prompt || "")
        .trim()
        .slice(0, 2000);

      const duration = Math.min(
        12,
        Math.max(2, Number(req.body.duration || 5))
      );

      const resolution = ["480p", "1080p"].includes(
        req.body.resolution
      )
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
          error: "Prompt is required."
        });
      }

      if (!["text", "image"].includes(mode)) {
        return res.status(400).json({
          error: "Mode must be text or image."
        });
      }

      if (mode === "image" && !req.file) {
        return res.status(400).json({
          error: "Image file is required."
        });
      }

      if (mode === "text" && req.file) {
        return res.status(400).json({
          error: "Do not upload an image in Text-to-Video mode."
        });
      }

      await reserveCredit(req.user.uid, userRef);
      reserved = true;

      const input = {
        prompt,
        duration,
        resolution,
        aspect_ratio: aspectRatio,
        fps: 24,
        camera_fixed: false
      };

      // No Firebase Storage required.
      // The image is sent as a data URI to Replicate.
      if (mode === "image") {
        const base64 = req.file.buffer.toString("base64");

        input.image =
          `data:${req.file.mimetype};base64,${base64}`;
      }

      const response = await fetch(
        `https://api.replicate.com/v1/models/${MODEL}/predictions`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${process.env.REPLICATE_API_TOKEN}`,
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
          "Replicate could not start generation."
        );
      }

      await db.collection("aiJobs")
        .doc(prediction.id)
        .set({
          uid: req.user.uid,
          mode,
          prompt,
          status: prediction.status || "starting",
          settled: false,
          charged: false,
          creditCost: AI_CREDIT_COST,
          createdAt: admin.firestore.FieldValue.serverTimestamp()
        });

      reserved = false;

      res.json({
        success: true,
        predictionId: prediction.id,
        status: prediction.status || "starting"
      });

    } catch (error) {
      if (reserved && userRef) {
        try {
          await db.runTransaction(async tx => {
            const snap = await tx.get(userRef);
            const user = snap.data() || {};

            tx.update(userRef, {
              pendingAi: Math.max(
                0,
                Number(user.pendingAi || 0) - 1
              )
            });
          });
        } catch (_) {}
      }

      res.status(error.statusCode || 500).json({
        error: error.message
      });
    }
  }
);

// ---------- AI Job Status ----------
app.get(
  "/api/ai/status/:predictionId",
  auth,
  async (req, res) => {
    try {
      requireEnv("REPLICATE_API_TOKEN");

      const predictionId = req.params.predictionId;

      const jobRef = db.collection("aiJobs").doc(predictionId);
      const jobSnap = await jobRef.get();

      if (
        !jobSnap.exists ||
        jobSnap.data().uid !== req.user.uid
      ) {
        return res.status(404).json({
          error: "AI job not found."
        });
      }

      const response = await fetch(
        `https://api.replicate.com/v1/predictions/${encodeURIComponent(predictionId)}`,
        {
          headers: {
            Authorization: `Bearer ${process.env.REPLICATE_API_TOKEN}`
          },
          signal: AbortSignal.timeout(20000)
        }
      );

      const prediction = await response.json();

      if (!response.ok) {
        return res.status(502).json({
          error: "Could not read AI job status."
        });
      }

      const status = prediction.status || "starting";
      const outputUrl = getOutputUrl(prediction.output);

      const userRef = db.collection("users").doc(req.user.uid);

      if (
        status === "succeeded" ||
        status === "failed" ||
        status === "canceled"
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

          const pendingAi = Math.max(
            0,
            Number(user.pendingAi || 0) - 1
          );

          const updateUser = { pendingAi };
          const updateJob = {
            settled: true,
            status
          };

          if (status === "succeeded") {
            if (!hasUnlimited(user)) {
              updateUser.credits = Math.max(
                0,
                Number(user.credits || 0) -
                  Number(job.creditCost || AI_CREDIT_COST)
              );
            }

            updateJob.charged = !hasUnlimited(user);
            updateJob.outputUrl = outputUrl;
          }

          tx.update(userRef, updateUser);
          tx.update(jobRef, updateJob);
        });

      } else {
        await jobRef.update({ status });
      }

      res.json({
        predictionId,
        status,
        videoUrl: status === "succeeded" ? outputUrl : null,
        error: prediction.error || null
      });

    } catch (error) {
      res.status(500).json({ error: error.message });
    }
  }
);

// ---------- Upload Error Handler ----------
app.use((error, _req, res, _next) => {
  res.status(error.statusCode || 400).json({
    error: error.message || "Request failed."
  });
});

// ---------- Start Server ----------
const port = Number(process.env.PORT || 3000);

app.listen(port, () => {
  console.log(
    `Video Master AI backend running on port ${port}`
  );
});
