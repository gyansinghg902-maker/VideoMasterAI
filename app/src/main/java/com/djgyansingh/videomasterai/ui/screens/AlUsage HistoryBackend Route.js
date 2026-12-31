/**
 * AI Usage History API
 * Firebase authenticated user only.
 */

app.get("/api/ai/usage-history", async (req, res) => {
    try {
        const authHeader = req.headers.authorization || "";
        const match = authHeader.match(/^Bearer\s+(.+)$/i);

        if (!match) {
            return res.status(401).json({
                error: "Missing Firebase ID token."
            });
        }

        let decoded;

        try {
            decoded = await admin.auth().verifyIdToken(match[1]);
        } catch (error) {
            return res.status(401).json({
                error: "Invalid or expired Firebase token."
            });
        }

        const uid = decoded.uid;

        const snapshot = await db
            .collection("aiSongJobs")
            .where("uid", "==", uid)
            .limit(100)
            .get();

        function toIso(value) {
            if (!value) return "";

            if (typeof value.toDate === "function") {
                return value.toDate().toISOString();
            }

            if (value instanceof Date) {
                return value.toISOString();
            }

            if (typeof value === "number") {
                return new Date(value).toISOString();
            }

            if (typeof value === "string") {
                return value;
            }

            return "";
        }

        const items = snapshot.docs.map(doc => {
            const job = doc.data() || {};

            const rawStatus = String(
                job.status || job.state || "processing"
            ).toLowerCase();

            let status = "processing";

            if ([
                "success",
                "succeeded",
                "completed",
                "complete"
            ].includes(rawStatus)) {
                status = "completed";
            } else if ([
                "failed",
                "error",
                "cancelled",
                "canceled"
            ].includes(rawStatus)) {
                status = "failed";
            } else if (rawStatus === "refunded") {
                status = "refunded";
            }

            return {
                id: doc.id,

                featureName: String(
                    job.featureName ||
                    job.type ||
                    "AI Song Generation"
                ),

                description: String(
                    job.errorMessage ||
                    job.error ||
                    job.prompt ||
                    ""
                ),

                creditsUsed: Math.max(
                    0,
                    Number(
                        job.creditsCharged ??
                        job.creditCost ??
                        job.creditsUsed ??
                        0
                    ) || 0
                ),

                createdAt: toIso(
                    job.createdAt ||
                    job.created_at ||
                    job.timestamp
                ),

                status: status
            };
        });

        items.sort((a, b) =>
            b.createdAt.localeCompare(a.createdAt)
        );

        return res.json({
            success: true,
            items: items
        });

    } catch (error) {
        console.error(
            "[AI_USAGE_HISTORY_ERROR]",
            error
        );

        return res.status(500).json({
            error: "Unable to load AI usage history."
        });
    }
});
