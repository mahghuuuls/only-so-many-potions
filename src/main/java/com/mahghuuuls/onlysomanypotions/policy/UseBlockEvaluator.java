package com.mahghuuuls.onlysomanypotions.policy;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java authoritative evaluator for drinkable potion and configured mana-item start blocks.
 * Shared by server enforcement (PotionInterceptionService) and client right-click prediction
 * (ClientRestrictionState) so block precedence, keys, and countdown formatting cannot drift.
 */
public final class UseBlockEvaluator {
    public static final String INSTANT_HEALTH_ID = "minecraft:instant_health";
    public static final String KEY_BLOCKED_DRINKING = "osmp.actionbar.blocked.drinking";
    public static final String KEY_BLOCKED_HEALING = "osmp.actionbar.blocked.healing";
    public static final String KEY_BLOCKED_MANA = "osmp.actionbar.blocked.mana";
    public static final String KEY_BLOCKED_CAP = "osmp.actionbar.blocked.cap";

    public static final class Decision {
        private final boolean blocked;
        private final String reasonCode;
        private final String messageKey;
        private final Object[] messageArgs;
        private final AllowanceEvaluation evaluation;

        private Decision(
                boolean blocked,
                String reasonCode,
                String messageKey,
                Object[] messageArgs,
                AllowanceEvaluation evaluation) {
            this.blocked = blocked;
            this.reasonCode = reasonCode;
            this.messageKey = messageKey;
            this.messageArgs = messageArgs != null ? messageArgs : new Object[0];
            this.evaluation = evaluation;
        }

        public static Decision blocked(String reasonCode, String messageKey, Object... args) {
            return new Decision(true, reasonCode, messageKey, args, null);
        }

        public static Decision allowed(AllowanceEvaluation evaluation) {
            return new Decision(false, null, null, null, evaluation);
        }

        public boolean isBlocked() {
            return blocked;
        }

        public String getReasonCode() {
            return reasonCode;
        }

        public String getMessageKey() {
            return messageKey;
        }

        public Object[] getMessageArgs() {
            return messageArgs.clone();
        }

        public AllowanceEvaluation getEvaluation() {
            return evaluation;
        }
    }

    private UseBlockEvaluator() {
    }

    public static long formatRemainingSecondsCeil(long remainingMs) {
        return Math.max(1L, (remainingMs + 999L) / 1000L);
    }

    public static boolean containsInstantHealthCandidate(List<EffectCandidate> candidates, boolean recipientUndead) {
        if (recipientUndead || candidates == null) {
            return false;
        }
        for (EffectCandidate candidate : candidates) {
            if (candidate != null && candidate.isInstant() && INSTANT_HEALTH_ID.equals(candidate.getEffectId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Evaluates drinkable potion eligibility using exact precedence:
     * Drinking Cooldown -> Healing Cooldown -> Mana Cooldown (when dual-configured) -> Potion Slot Cap.
     */
    public static Decision evaluateDrink(
            List<EffectCandidate> candidates,
            boolean recipientUndead,
            long activeDrinkingRemainingMs,
            long activeHealingRemainingMs,
            long activeManaRemainingMs,
            boolean isConfiguredManaItem,
            Set<String> occupiedPotionSlots,
            Map<String, ActiveEffectSnapshot> activeSnapshots,
            EffectClassificationPolicy classificationPolicy,
            boolean capEnabled,
            int maxCountedEffects) {
        if (activeDrinkingRemainingMs > 0L) {
            return Decision.blocked(
                    "DRINKING_COOLDOWN",
                    KEY_BLOCKED_DRINKING,
                    Long.valueOf(formatRemainingSecondsCeil(activeDrinkingRemainingMs))
            );
        }

        if (activeHealingRemainingMs > 0L && containsInstantHealthCandidate(candidates, recipientUndead)) {
            return Decision.blocked(
                    "HEALING_COOLDOWN",
                    KEY_BLOCKED_HEALING,
                    Long.valueOf(formatRemainingSecondsCeil(activeHealingRemainingMs))
            );
        }

        if (isConfiguredManaItem && activeManaRemainingMs > 0L) {
            return Decision.blocked(
                    "MANA_COOLDOWN",
                    KEY_BLOCKED_MANA,
                    Long.valueOf(formatRemainingSecondsCeil(activeManaRemainingMs))
            );
        }

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                candidates,
                occupiedPotionSlots,
                activeSnapshots,
                classificationPolicy != null ? classificationPolicy : EffectClassificationPolicy.defaults(),
                capEnabled,
                maxCountedEffects
        );
        if (eval.isBlockedByCap()) {
            return Decision.blocked(
                    "POTION_CAP",
                    KEY_BLOCKED_CAP,
                    Integer.valueOf(eval.getOccupiedBefore()),
                    Integer.valueOf(eval.getMaxSlots())
            );
        }
        return Decision.allowed(eval);
    }

    /**
     * Evaluates non-potion configured mana consumable start-block eligibility.
     */
    public static Decision evaluateManaOnly(boolean isConfiguredManaItem, long activeManaRemainingMs) {
        if (isConfiguredManaItem && activeManaRemainingMs > 0L) {
            return Decision.blocked(
                    "MANA_COOLDOWN",
                    KEY_BLOCKED_MANA,
                    Long.valueOf(formatRemainingSecondsCeil(activeManaRemainingMs))
            );
        }
        return Decision.allowed(null);
    }
}
