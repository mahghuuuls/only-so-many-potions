package com.mahghuuuls.onlysomanypotions.policy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EffectClassificationPolicyTest {
    @Test
    void defaultsCountBeneficialLastingAndIgnoreHarmfulAndInstant() {
        EffectClassificationPolicy policy = EffectClassificationPolicy.defaults();

        assertTrue(policy.isCounted(new EffectCandidate("minecraft:speed", 3600, 0, false, false)));
        assertFalse(policy.isCounted(new EffectCandidate("minecraft:poison", 900, 0, true, false)));
        assertFalse(policy.isCounted(new EffectCandidate("minecraft:instant_health", 1, 0, false, true)));
    }

    @Test
    void includeAndExcludeOverridesApplyToLastingOnly() {
        Set<String> included = new HashSet<>();
        included.add("minecraft:slowness");
        included.add("minecraft:instant_health");
        Set<String> excluded = Collections.singleton("minecraft:night_vision");

        EffectClassificationPolicy policy = new EffectClassificationPolicy(included, excluded);

        assertTrue(policy.isCounted(new EffectCandidate("minecraft:slowness", 1800, 0, true, false)));
        assertFalse(policy.isCounted(new EffectCandidate("minecraft:night_vision", 3600, 0, false, false)));
        assertFalse(policy.isCounted(new EffectCandidate("minecraft:instant_health", 1, 0, false, true)));
    }

    @Test
    void conflictingIncludeAndExcludeFallsBackToDefaultAndRecordsConflict() {
        Set<String> both = Collections.singleton("minecraft:speed");
        Set<String> bothHarmful = Collections.singleton("minecraft:poison");

        EffectClassificationPolicy beneficialConflict = new EffectClassificationPolicy(both, both);
        assertTrue(beneficialConflict.getConflictingEffects().contains("minecraft:speed"));
        assertTrue(beneficialConflict.isCounted(new EffectCandidate("minecraft:speed", 3600, 0, false, false)));

        EffectClassificationPolicy harmfulConflict = new EffectClassificationPolicy(bothHarmful, bothHarmful);
        assertTrue(harmfulConflict.getConflictingEffects().contains("minecraft:poison"));
        assertFalse(harmfulConflict.isCounted(new EffectCandidate("minecraft:poison", 900, 0, true, false)));
    }
}
