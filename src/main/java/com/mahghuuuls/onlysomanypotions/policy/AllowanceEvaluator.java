package com.mahghuuuls.onlysomanypotions.policy;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative evaluator for potion slot allowance across drinkable, splash, and lingering applications.
 */
public final class AllowanceEvaluator {
    private AllowanceEvaluator() {
    }

    /**
     * Evaluates a group of potion effects for one player.
     * For drinkable potions, {@link AllowanceEvaluation#isBlockedByCap()} blocks the entire drink.
     * For splash/lingering applications, new counted effects are admitted or rejected as a group
     * while existing occupied slots may refresh and uncounted effects still apply.
     */
    public static AllowanceEvaluation evaluate(
            List<EffectCandidate> candidates,
            Set<String> occupiedPotionSlots,
            Map<String, ActiveEffectSnapshot> activeEffects,
            EffectClassificationPolicy classificationPolicy,
            boolean capEnabled,
            int maxCountedEffects) {
        Set<String> newCounted = new LinkedHashSet<>();
        Set<String> refreshed = new LinkedHashSet<>();
        Set<String> ineffective = new LinkedHashSet<>();
        Set<String> uncounted = new LinkedHashSet<>();

        for (EffectCandidate candidate : candidates) {
            String id = candidate.getEffectId();
            if (!classificationPolicy.isCounted(candidate)) {
                uncounted.add(id);
                continue;
            }
            if (occupiedPotionSlots.contains(id)) {
                refreshed.add(id);
                continue;
            }
            ActiveEffectSnapshot existing = activeEffects.get(id);
            if (existing != null && existing.dominates(candidate.getAmplifier(), candidate.getDurationTicks())) {
                if (!newCounted.contains(id)) {
                    ineffective.add(id);
                }
                continue;
            }
            ineffective.remove(id);
            newCounted.add(id);
        }

        int occupiedBefore = occupiedPotionSlots.size();
        int availableSlots = Math.max(0, maxCountedEffects - occupiedBefore);
        boolean admitted = !capEnabled || newCounted.size() <= availableSlots;

        return new AllowanceEvaluation(
                admitted,
                newCounted,
                refreshed,
                ineffective,
                uncounted,
                occupiedBefore,
                maxCountedEffects
        );
    }
}
