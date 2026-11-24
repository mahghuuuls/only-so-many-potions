package com.mahghuuuls.onlysomanypotions.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable server-to-client snapshot of a player's active potion contributions and cooldowns.
 */
public final class SyncSnapshot {
    public static final class ContributionView {
        private final String effectId;
        private final int remainingTicks;

        public ContributionView(String effectId, int remainingTicks) {
            this.effectId = effectId;
            this.remainingTicks = Math.max(0, remainingTicks);
        }

        public String getEffectId() {
            return effectId;
        }

        public int getRemainingTicks() {
            return remainingTicks;
        }
    }

    private final boolean capEnabled;
    private final int maxCountedEffects;
    private final List<ContributionView> contributions;
    private final long drinkingRemainingMs;
    private final long healingRemainingMs;
    private final long manaRemainingMs;

    public SyncSnapshot(
            boolean capEnabled,
            int maxCountedEffects,
            List<ContributionView> contributions,
            long drinkingRemainingMs,
            long healingRemainingMs,
            long manaRemainingMs) {
        this.capEnabled = capEnabled;
        this.maxCountedEffects = maxCountedEffects;
        this.contributions = Collections.unmodifiableList(new ArrayList<>(contributions));
        this.drinkingRemainingMs = Math.max(0L, drinkingRemainingMs);
        this.healingRemainingMs = Math.max(0L, healingRemainingMs);
        this.manaRemainingMs = Math.max(0L, manaRemainingMs);
    }

    public boolean isCapEnabled() {
        return capEnabled;
    }

    public int getMaxCountedEffects() {
        return maxCountedEffects;
    }

    public List<ContributionView> getContributions() {
        return contributions;
    }

    public long getDrinkingRemainingMs() {
        return drinkingRemainingMs;
    }

    public long getHealingRemainingMs() {
        return healingRemainingMs;
    }

    public long getManaRemainingMs() {
        return manaRemainingMs;
    }
}
