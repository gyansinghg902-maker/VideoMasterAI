
const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");

const app = express();

app.use(cors());
app.use(express.json({ limit: "2mb" }));

const PORT = process.env.PORT || 3000;
const OWNER_EMAIL = "gyansinghg902@gmail.com";
const DEFAULT_CREDITS = 5;

// Firebase Admin initialization
if (!admin.apps.length) {
    const serviceAccountJson = process.env.FIREBASE_SERVICE_ACCOUNT;

    if (!serviceAccountJson) {
        throw new Error(
            "FIREBASE_SERVICE_ACCOUNT environment variable missing."
        );
    }

    const serviceAccount = JSON.parse(serviceAccountJson);

    admin.initializeApp({
        credential: admin.credential.cert(serviceAccount)
    });
}

const db = admin.firestore();
const auth = admin.auth();

// Health check
app.get("/", (req, res) => {
    res.json({
        success: true,
        app: "Video Master AI",
        developer: "DJ Gyan Singh",
        status: "Online"
    });
});

// Firebase authentication
async function authenticate(req, res, next) {
    try {
        const header = req.headers.authorization || "";

        if (!header.startsWith("Bearer ")) {
            return res.status(401).json({
                success: false,
                message: "Firebase ID token required."
            });
        }

        const token = header.substring(7);
        const decoded = await auth.verifyIdToken(token, true);

        if (!decoded.uid || !decoded.email) {
            return res.status(401).json({
                success: false,
                message: "Invalid user token."
            });
        }

        req.user = decoded;

        req.isOwner =
            decoded.email_verified === true &&
            decoded.email.toLowerCase() === OWNER_EMAIL;

        next();

    } catch (error) {
        return res.status(401).json({
            success: false,
            message: "Authentication failed."
        });
    }
}

// Get or create profile
async function getOrCreateProfile(user) {
    const ref = db.collection("users").doc(user.uid);

    return db.runTransaction(async (transaction) => {
        const snapshot = await transaction.get(ref);

        if (snapshot.exists) {
            return snapshot.data();
        }

        const profile = {
            uid: user.uid,
            name: user.name || "",
            email: user.email,
            credits: DEFAULT_CREDITS,
            activePlan: "free",
            createdAt: admin.firestore.FieldValue.serverTimestamp()
        };

        transaction.set(ref, profile);

        return {
            ...profile,
            createdAt: null
        };
    });
}

// GET credits
app.get("/api/credits", authenticate, async (req, res) => {
    try {
        if (req.isOwner) {
            return res.json({
                success: true,
                owner: true,
                unlimited: true,
                credits: -1,
                activePlan: "owner"
            });
        }

        const profile = await getOrCreateProfile(req.user);

        return res.json({
            success: true,
            owner: false,
            unlimited: false,
            credits: Number(profile.credits || 0),
            activePlan: profile.activePlan || "free"
        });

    } catch (error) {
        return res.status(500).json({
            success: false,
            message: "Credits load failed."
        });
    }
});

// Deduct credits
// Call only after successful AI generation.
async function deductCredits(req, res) {
    try {
        const amount = Number(req.body.amount);

        if (
            !Number.isSafeInteger(amount) ||
            amount < 1 ||
            amount > 10000
        ) {
            return res.status(400).json({
                success: false,
                message: "Invalid credit amount."
            });
        }

        if (req.isOwner) {
            return res.json({
                success: true,
                owner: true,
                unlimited: true,
                credits: -1,
                deducted: 0,
                message: "Owner usage is free."
            });
        }

        const ref = db.collection("users").doc(req.user.uid);

        const remaining = await db.runTransaction(async (transaction) => {
            const snapshot = await transaction.get(ref);

            if (!snapshot.exists) {
                throw new Error("USER_PROFILE_NOT_FOUND");
            }

            const credits = Number(snapshot.data().credits || 0);

            if (!Number.isSafeInteger(credits) || credits < amount) {
                throw new Error("INSUFFICIENT_CREDITS");
            }

            const updatedCredits = credits - amount;

            transaction.update(ref, {
                credits: updatedCredits
            });

            return updatedCredits;
        });

        return res.json({
            success: true,
            owner: false,
            unlimited: false,
            deducted: amount,
            credits: remaining,
            message: "Credits deducted successfully."
        });

    } catch (error) {
        if (error.message === "INSUFFICIENT_CREDITS") {
            return res.status(402).json({
                success: false,
                message: "Insufficient credits."
            });
        }

        if (error.message === "USER_PROFILE_NOT_FOUND") {
            return res.status(404).json({
                success: false,
                message: "User profile not found."
            });
        }

        return res.status(500).json({
            success: false,
            message: "Credit deduction failed."
        });
    }
}

// Both endpoint names supported
app.post(
    ["/api/credits/deduct", "/api/credits/consume"],
    authenticate,
    deductCredits
);

// Start server
app.listen(PORT, "0.0.0.0", () => {
    console.log(
        `Video Master AI running on port ${PORT}`
    );
});
