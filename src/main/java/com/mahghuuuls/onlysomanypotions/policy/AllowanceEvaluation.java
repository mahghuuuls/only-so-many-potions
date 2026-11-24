package com.mahghuuuls.onlysomanypotions.policy;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Immutable outcome of evaluating a drinkable, splash, or lingering potion application
 * against a player's potion slot allowance.
 */
public final class AllowanceEvaluation {
    private final boolean newCountedEffectsAdmitted;
    private final Set<String> newCountedEffectIds;
    private final Set<String> refreshedCountedEffectIds;
    private final Set<String> ineffectiveCountedEffectIds;
    private final Set<String> uncountedEffectIds;
    private final int occupiedBefore;
    private final int maxSlots;

    public AllowanceEvaluation(
            boolean newCountedEffectsAdmitted,
            Set<String> newCountedEffectIds,
            Set<String> refreshedCountedEffectIds,
            Set<String> ineffectiveCountedEffectIds,
            Set<String> uncountedEffectIds,
            int occupiedBefore,
            int maxSlots) {
        this.newCountedEffectsAdmitted = newCountedEffectsAdmitted;
        this.newCountedEffectIds = Collections.unmodifiableSet(new LinkedHashSet<>(newCountedEffectIds));
        this.refreshedCountedEffectIds = Collections.unmodifiableSet(new LinkedHashSet<>(refreshedCountedEffectIds));
        this.ineffectiveCountedEffectIds = Collections.unmodifiableSet(new LinkedHashSet<>(ineffectiveCountedEffectIds));
        this.uncountedEffectIds = Collections.unmodifiableSet(new LinkedHashSet<>(uncountedEffectIds));
        this.occupiedBefore = occupiedBefore;
        this.maxSlots = maxSlots;
    }

    public boolean areNewCountedEffectsAdmitted() {
        return newCountedEffectsAdmitted;
    }

    public boolean isBlockedByCap() {
        return !newCountedEffectsAdmitted && !newCountedEffectIds.isEmpty();
    }

    public Set<String> getNewCountedEffectIds() {
        return newCountedEffectIds;
    }

    public Set<String> getRefreshedCountedEffectIds() {
        return refreshedCountedEffectIds;
    }

    public Set<String> getIneffectiveCountedEffectIds() {
        return ineffectiveCountedEffectIds;
    }

    public Set<String> getUncountedEffectIds() {
        return uncountedEffectIds;
    }

    public int getOccupiedBefore() {
        return occupiedBefore;
    }

    public int getMaxSlots() {
        return maxSlots;
    }

    public boolean shouldApplyEffect(EffectCandidate candidate) {
        String id = candidate.getEffectId();
        if (uncountedEffectIds.contains(id) || refreshedCountedEffectIds.contains(id) || ineffectiveCountedEffectIds.contains(id)) {
            return true;
        }
        return newCountedEffectsAdmitted && newCountedEffectIds.contains(id);
    }

    public boolean shouldTrackContribution(EffectCandidate candidate) {
        String id = candidate.getEffectId();
        if (refreshedCountedEffectIds.contains(id)) {
            return true;
        }
        return newCountedEffectsAdmitted && newCountedEffectIds.contains(id);
    }
}
