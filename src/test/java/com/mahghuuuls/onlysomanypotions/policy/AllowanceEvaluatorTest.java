package com.mahghuuuls.onlysomanypotions.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AllowanceEvaluatorTest {
    @Test
    void blocksThirdDistinctEffectAtDefaultCapOfTwo() {
        Set<String> occupied = new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:strength"));
        EffectCandidate fireRes = new EffectCandidate("minecraft:fire_resistance", 3600, 0, false, false);

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                Collections.singletonList(fireRes),
                occupied,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2
        );

        assertTrue(eval.isBlockedByCap());
        assertFalse(eval.shouldApplyEffect(fireRes));
        assertFalse(eval.shouldTrackContribution(fireRes));
    }

    @Test
    void allowsRefreshingOccupiedSlotEvenWhenCapIsFull() {
        Set<String> occupied = new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:strength"));
        EffectCandidate speedRefresh = new EffectCandidate("minecraft:speed", 3600, 1, false, false);

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                Collections.singletonList(speedRefresh),
                occupied,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2
        );

        assertFalse(eval.isBlockedByCap());
        assertTrue(eval.shouldApplyEffect(speedRefresh));
        assertTrue(eval.shouldTrackContribution(speedRefresh));
        assertTrue(eval.getRefreshedCountedEffectIds().contains("minecraft:speed"));
    }

    @Test
    void weakerPotionOverStrongerNonPotionEffectConsumesNoSlot() {
        Map<String, ActiveEffectSnapshot> active = new HashMap<>();
        active.put("minecraft:strength", new ActiveEffectSnapshot(600, 1)); // Strength II from beacon/spell
        EffectCandidate weakStrength = new EffectCandidate("minecraft:strength", 3600, 0, false, false);

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                Collections.singletonList(weakStrength),
                new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:fire_resistance")),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );

        assertFalse(eval.isBlockedByCap());
        assertTrue(eval.getIneffectiveCountedEffectIds().contains("minecraft:strength"));
        assertFalse(eval.shouldTrackContribution(weakStrength));
    }

    @Test
    void sameAmplifierLongerPotionOverNonPotionRequiresSlot() {
        Map<String, ActiveEffectSnapshot> active = new HashMap<>();
        active.put("minecraft:strength", new ActiveEffectSnapshot(200, 0));
        EffectCandidate longerStrength = new EffectCandidate("minecraft:strength", 3600, 0, false, false);

        AllowanceEvaluation blockedEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(longerStrength),
                new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:fire_resistance")),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );
        assertTrue(blockedEval.isBlockedByCap());

        AllowanceEvaluation allowedEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(longerStrength),
                Collections.singleton("minecraft:speed"),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );
        assertFalse(allowedEval.isBlockedByCap());
        assertTrue(allowedEval.shouldTrackContribution(longerStrength));
    }

    @Test
    void multiEffectBatchRejectsAllNewCountedEffectsAsGroupWhileAllowingRefreshAndHarmful() {
        Set<String> occupied = Collections.singleton("minecraft:speed");
        EffectCandidate speed = new EffectCandidate("minecraft:speed", 3600, 0, false, false);
        EffectCandidate strength = new EffectCandidate("minecraft:strength", 3600, 0, false, false);
        EffectCandidate fireRes = new EffectCandidate("minecraft:fire_resistance", 3600, 0, false, false);
        EffectCandidate poison = new EffectCandidate("minecraft:poison", 400, 0, true, false);

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                Arrays.asList(speed, strength, fireRes, poison),
                occupied,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2
        );

        assertTrue(eval.isBlockedByCap());
        assertEquals(2, eval.getNewCountedEffectIds().size());
        assertFalse(eval.shouldApplyEffect(strength));
        assertFalse(eval.shouldApplyEffect(fireRes));
        assertTrue(eval.shouldApplyEffect(speed));
        assertTrue(eval.shouldTrackContribution(speed));
        assertTrue(eval.shouldApplyEffect(poison));
        assertFalse(eval.shouldTrackContribution(poison));
    }

    @Test
    void capDisabledAdmitsArbitraryNewEffectsAndLoweredCapBlocksUntilFree() {
        EffectCandidate regen = new EffectCandidate("minecraft:regeneration", 900, 0, false, false);
        Set<String> occupiedTwo = new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:strength"));

        AllowanceEvaluation disabledEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(regen),
                occupiedTwo,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                false,
                1
        );
        assertFalse(disabledEval.isBlockedByCap());
        assertTrue(disabledEval.shouldTrackContribution(regen));

        AllowanceEvaluation loweredCapEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(regen),
                occupiedTwo,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                1
        );
        assertTrue(loweredCapEval.isBlockedByCap());
    }

    @Test
    void equalAmplifierEqualOrLongerNonPotionDominatesAndConsumesNoSlot() {
        Map<String, ActiveEffectSnapshot> active = new HashMap<>();
        active.put("minecraft:speed", new ActiveEffectSnapshot(1200, 1));
        EffectCandidate equalDuration = new EffectCandidate("minecraft:speed", 1200, 1, false, false);
        EffectCandidate shorterDuration = new EffectCandidate("minecraft:speed", 600, 1, false, false);

        AllowanceEvaluation equalEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(equalDuration),
                new HashSet<>(Arrays.asList("minecraft:strength", "minecraft:fire_resistance")),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );
        assertFalse(equalEval.isBlockedByCap());
        assertFalse(equalEval.shouldTrackContribution(equalDuration));

        AllowanceEvaluation shorterEval = AllowanceEvaluator.evaluate(
                Collections.singletonList(shorterDuration),
                new HashSet<>(Arrays.asList("minecraft:strength", "minecraft:fire_resistance")),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );
        assertFalse(shorterEval.isBlockedByCap());
        assertFalse(shorterEval.shouldTrackContribution(shorterDuration));
    }

    @Test
    void duplicateEffectIdWithWeakerAndStrongerCandidatesIsNotMarkedIneffective() {
        Map<String, ActiveEffectSnapshot> active = new HashMap<>();
        active.put("minecraft:strength", new ActiveEffectSnapshot(600, 0));
        EffectCandidate weaker = new EffectCandidate("minecraft:strength", 200, 0, false, false);
        EffectCandidate stronger = new EffectCandidate("minecraft:strength", 1200, 1, false, false);

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                Arrays.asList(weaker, stronger),
                new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:fire_resistance")),
                active,
                EffectClassificationPolicy.defaults(),
                true,
                2
        );
        assertTrue(eval.isBlockedByCap());
        assertFalse(eval.shouldApplyEffect(stronger));
        assertFalse(eval.shouldApplyEffect(weaker));
    }
}
