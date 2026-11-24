package com.mahghuuuls.onlysomanypotions.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.policy.EffectClassificationPolicy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SplashLingeringPolicyTest {
    @Test
    void computesVanillaSplashScaledDurationWithRounding() {
        assertEquals(3600, PotionInterceptionService.computeSplashDuration(3600, 1.0D));
        assertEquals(1800, PotionInterceptionService.computeSplashDuration(3600, 0.5D));
        assertEquals(18, PotionInterceptionService.computeSplashDuration(360, 0.05D));
        assertEquals(21, PotionInterceptionService.computeSplashDuration(41, 0.5D));
    }

    @Test
    void throttlesPassiveActionBarFeedbackWithinTwoSecondWindow() {
        long t0 = 1_700_000_000_000L;
        assertTrue(PotionInterceptionService.shouldEmitPassiveFeedback(-1L, t0));
        assertFalse(PotionInterceptionService.shouldEmitPassiveFeedback(t0, t0 + 500L));
        assertFalse(PotionInterceptionService.shouldEmitPassiveFeedback(t0, t0 + 1999L));
        assertTrue(PotionInterceptionService.shouldEmitPassiveFeedback(t0, t0 + 2000L));
        assertTrue(PotionInterceptionService.shouldEmitPassiveFeedback(t0, t0 - 100L));
    }

    @Test
    void suppressesInstantHealingOnlyForLivingRecipientsWhenCooldownEnabledAndActive() {
        assertTrue(PotionInterceptionService.shouldSuppressInstantHealing(false, 30, true));
        assertFalse(PotionInterceptionService.shouldSuppressInstantHealing(false, 30, false));
        assertFalse(PotionInterceptionService.shouldSuppressInstantHealing(false, 0, true));
        assertFalse(PotionInterceptionService.shouldSuppressInstantHealing(true, 30, true));
    }

    @Test
    void planGroupPulseReportsZeroApplicableEffectsForRejectAllCapAndBlockedHealingClouds() {
        Set<String> occupied = new HashSet<>(Arrays.asList("minecraft:speed", "minecraft:strength"));
        EffectCandidate fireRes = new EffectCandidate("minecraft:fire_resistance", 900, 0, false, false);
        EffectCandidate regen = new EffectCandidate("minecraft:regeneration", 225, 0, false, false);

        PotionInterceptionService.GroupPulsePlan capRejectedPlan = PotionInterceptionService.planGroupPulse(
                Arrays.asList(fireRes, regen),
                occupied,
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2,
                false,
                30,
                false
        );

        assertFalse(capRejectedPlan.isAnyEffectApplicable());
        assertFalse(capRejectedPlan.isHealingBlocked());
        assertTrue(capRejectedPlan.getAdmittedCountedIds().isEmpty());
        assertEquals(Arrays.asList("minecraft:fire_resistance", "minecraft:regeneration"), capRejectedPlan.getRejectedCountedIds());
        assertTrue(capRejectedPlan.getRefreshedCountedIds().isEmpty());

        EffectCandidate instantHealth = new EffectCandidate("minecraft:instant_health", 0, 0, false, true);
        PotionInterceptionService.GroupPulsePlan healBlockedPlan = PotionInterceptionService.planGroupPulse(
                Collections.singletonList(instantHealth),
                Collections.<String>emptySet(),
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2,
                false,
                30,
                true
        );

        assertFalse(healBlockedPlan.isAnyEffectApplicable());
        assertTrue(healBlockedPlan.isHealingBlocked());
    }

    @Test
    void planGroupPulseSplitsRejectedNewFromRefreshedHarmfulAndUnblockedHealing() {
        EffectCandidate speed = new EffectCandidate("minecraft:speed", 1800, 0, false, false);
        EffectCandidate strength = new EffectCandidate("minecraft:strength", 1800, 0, false, false);
        EffectCandidate fireRes = new EffectCandidate("minecraft:fire_resistance", 1800, 0, false, false);
        EffectCandidate slowness = new EffectCandidate("minecraft:slowness", 900, 0, true, false);
        EffectCandidate instantHealth = new EffectCandidate("minecraft:instant_health", 0, 0, false, true);

        PotionInterceptionService.GroupPulsePlan plan = PotionInterceptionService.planGroupPulse(
                Arrays.asList(speed, strength, fireRes, slowness, instantHealth),
                Collections.singleton("minecraft:speed"),
                Collections.<String, ActiveEffectSnapshot>emptyMap(),
                EffectClassificationPolicy.defaults(),
                true,
                2,
                false,
                30,
                false
        );

        assertTrue(plan.isAnyEffectApplicable());
        assertFalse(plan.isHealingBlocked());
        assertTrue(plan.getAdmittedCountedIds().isEmpty());
        assertEquals(Arrays.asList("minecraft:strength", "minecraft:fire_resistance"), plan.getRejectedCountedIds());
        assertEquals(Collections.singletonList("minecraft:speed"), plan.getRefreshedCountedIds());
        assertTrue(plan.getEvaluation().shouldApplyEffect(speed));
        assertTrue(plan.getEvaluation().shouldApplyEffect(slowness));
        assertFalse(plan.getEvaluation().shouldApplyEffect(strength));
        assertFalse(plan.getEvaluation().shouldApplyEffect(fireRes));
    }
}
