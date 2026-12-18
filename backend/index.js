
const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");

const app = express();

app.use(cors());
app.use(express.json());

admin.initializeApp({
    credential: admin.credential.applicationDefault()
});

const db = admin.firestore();
const OWNER_EMAIL = "gyansinghg902@gmail.com";

// Firebase authentication middleware
async function verifyUser(req, res, next) {
    try {
        const header = req.headers.authorization || "";

        if (!header.startsWith("Bearer ")) {
            return res.status(401).json({
                success: false,
                message: "Authentication required"
            });
        }

        const token = header.substring(7);

        const decoded = await admin.auth().verifyIdToken(token, true);

        req.user = decoded;
        req.isOwner =
            decoded.email_verified === true &&
            decoded.email?.toLowerCase() === OWNER_EMAIL;

        next();

    } catch (error) {
        return res.status(401).json({
            success: false,
            message: "Invalid Firebase authentication"
        });
    }
}

// Health check
app.get("/", (req, res) => {
    res.json({
        success: true,
        app: "Video Master AI",
        message: "Backend is running"
    });
});

// Get credits
app.get("/api/credits", verifyUser, async (req, res) => {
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

        const ref = db.collection("users").doc(req.user.uid);
        const snapshot = await ref.get();

        if (!snapshot.exists) {
            return res.status(404).json({
                success: false,
                message: "User profile not found"
            });
        }

        const data = snapshot.data();

        return res.json({
            success: true,
            owner: false,
            unlimited: false,
            credits: data.credits || 0,
            activePlan: data.activePlan || "free"
        });

    } catch (error) {
        return res.status(500).json({
            success: false,
            message: error.message
        });
    }
});

// Deduct credits after successful AI generation
app.post("/api/credits/consume", verifyUser, async (req, res) => {
    try {
        if (req.isOwner) {
            return res.json({
                success: true,
                unlimited: true,
                credits: -1,
                message: "Owner usage is free"
            });
        }

        const amount = Number(req.body.amount);

        if (!Number.isInteger(amount) || amount < 1 || amount > 100) {
            return res.status(400).json({
                success: false,
                message: "Invalid credit amount"
            });
        }

        const ref = db.collection("users").doc(req.user.uid);

        const result = await db.runTransaction(async (transaction) => {
            const snapshot = await transaction.get(ref);

            if (!snapshot.exists) {
                throw new Error("USER_NOT_FOUND");
            }

            const credits = snapshot.data().credits;

            if (!Number.isInteger(credits) || credits < amount) {
                throw new Error("INSUFFICIENT_CREDITS");
            }

            const remaining = credits - amount;

            transaction.update(ref, {
                credits: remaining
            });

            return remaining;
        });

        return res.json({
            success: true,
            credits: result
        });

    } catch (error) {
        if (error.message === "INSUFFICIENT_CREDITS") {
            return res.status(402).json({
                success: false,
                message: "Insufficient credits"
            });
        }

        return res.status(500).json({
            success: false,
            message: error.message
        });
    }
});

const PORT = process.env.PORT || 3000;

app.listen(PORT, "0.0.0.0", () => {
    console.log(`Video Master AI running on port ${PORT}`);
});
