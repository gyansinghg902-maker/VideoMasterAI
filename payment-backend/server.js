async function reserveCredit(userRef, owner) {
  return db.runTransaction(async tx => {
    const snap = await tx.get(userRef);

    if (!snap.exists) {
      throw getError("User record not found.", 404);
    }

    const user = snap.data() || {};
    const unlimited = Boolean(owner || hasUnlimited(user));

    const credits = Math.max(0, Number(user.credits || 0));
    const pending = Math.max(0, Number(user.pendingAi || 0));
    const pendingSongs = Math.max(
      0,
      Number(user.pendingSongCredits || 0)
    );

    const available =
      credits -
      pending * AI_CREDIT_COST -
      pendingSongs;

    if (!unlimited && available < AI_CREDIT_COST) {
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
