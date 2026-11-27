package com.mahghuuuls.onlysomanypotions.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable server-to-client snapshot of a player's active potion contributions,
 * authoritative active cooldown remaining/original durations (already gated to 0 when
 * disabled on the server), and synced classification/mana rule sets.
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
    private final long drinkingDurationMs;
    private final long healingDurationMs;
    private final long manaDurationMs;
    private final Set<String> includedEffects;
    private final Set<String> excludedEffects;
    private final Set<String> activeManaConsumables;

    public SyncSnapshot(
            boolean capEnabled,
            int maxCountedEffects,
            List<ContributionView> contributions,
            long drinkingRemainingMs,
            long healingRemainingMs,
            long manaRemainingMs) {
        this(
                capEnabled,
                maxCountedEffects,
                contributions,
                drinkingRemainingMs,
                healingRemainingMs,
                manaRemainingMs,
                drinkingRemainingMs,
                healingRemainingMs,
                manaRemainingMs,
                Collections.<String>emptySet(),
                Collections.<String>emptySet(),
                Collections.<String>emptySet()
        );
    }

    public SyncSnapshot(
            boolean capEnabled,
            int maxCountedEffects,
            List<ContributionView> contributions,
            long drinkingRemainingMs,
            long healingRemainingMs,
            long manaRemainingMs,
            long drinkingDurationMs,
            long healingDurationMs,
            long manaDurationMs,
            Set<String> includedEffects,
            Set<String> excludedEffects,
            Set<String> activeManaConsumables) {
        this.capEnabled = capEnabled;
        this.maxCountedEffects = maxCountedEffects;
        this.contributions = Collections.unmodifiableList(new ArrayList<>(contributions));
        this.drinkingRemainingMs = Math.max(0L, drinkingRemainingMs);
        this.healingRemainingMs = Math.max(0L, healingRemainingMs);
        this.manaRemainingMs = Math.max(0L, manaRemainingMs);
        this.drinkingDurationMs = this.drinkingRemainingMs > 0L
                ? Math.max(this.drinkingRemainingMs, Math.max(0L, drinkingDurationMs))
                : 0L;
        this.healingDurationMs = this.healingRemainingMs > 0L
                ? Math.max(this.healingRemainingMs, Math.max(0L, healingDurationMs))
                : 0L;
        this.manaDurationMs = this.manaRemainingMs > 0L
                ? Math.max(this.manaRemainingMs, Math.max(0L, manaDurationMs))
                : 0L;
        this.includedEffects = includedEffects == null
                ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(includedEffects));
        this.excludedEffects = excludedEffects == null
                ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(excludedEffects));
        this.activeManaConsumables = activeManaConsumables == null
                ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(activeManaConsumables));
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

    public long getDrinkingDurationMs() {
        return drinkingDurationMs;
    }

    public long getHealingDurationMs() {
        return healingDurationMs;
    }

    public long getManaDurationMs() {
        return manaDurationMs;
    }

    public Set<String> getIncludedEffects() {
        return includedEffects;
    }

    public Set<String> getExcludedEffects() {
        return excludedEffects;
    }

    public Set<String> getActiveManaConsumables() {
        return activeManaConsumables;
    }
}
