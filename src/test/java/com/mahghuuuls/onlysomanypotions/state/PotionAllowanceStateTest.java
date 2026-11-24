package com.mahghuuuls.onlysomanypotions.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PotionAllowanceStateTest {
    @Test
    void potionContributionExpiresEvenWhenBeaconKeepsEffectActive() {
        PotionAllowanceState allowance = new PotionAllowanceState();
        allowance.recordContribution("minecraft:speed", 3, 0);

        Map<String, Integer> beaconActive = Collections.singletonMap("minecraft:speed", Integer.valueOf(180));

        assertTrue(allowance.tickAndReconcile(beaconActive).isEmpty());
        assertEquals(2, allowance.getContribution("minecraft:speed").getRemainingTicks());
        assertTrue(allowance.tickAndReconcile(beaconActive).isEmpty());
        assertEquals(1, allowance.getContribution("minecraft:speed").getRemainingTicks());

        List<String> freed = allowance.tickAndReconcile(beaconActive);
        assertEquals(Collections.singletonList("minecraft:speed"), freed);
        assertEquals(0, allowance.getOccupiedCount());
    }

    @Test
    void milkOrEffectRemovalFreesSlotImmediately() {
        PotionAllowanceState allowance = new PotionAllowanceState();
        allowance.recordContribution("minecraft:speed", 3600, 0);
        allowance.recordContribution("minecraft:strength", 3600, 0);

        Map<String, Integer> afterPartialDispel = Collections.singletonMap("minecraft:strength", Integer.valueOf(3599));
        List<String> freed = allowance.tickAndReconcile(afterPartialDispel);

        assertEquals(Collections.singletonList("minecraft:speed"), freed);
        assertFalse(allowance.hasSlot("minecraft:speed"));
        assertTrue(allowance.hasSlot("minecraft:strength"));
        assertEquals(1, allowance.getOccupiedCount());
    }

    @Test
    void respawnReconciliationKeepsPreservedEffectsAndFreesClearedOnes() {
        PotionAllowanceState allowance = new PotionAllowanceState();
        allowance.recordContribution("minecraft:speed", 1000, 0);
        allowance.recordContribution("minecraft:fire_resistance", 2000, 0);

        Map<String, Integer> preserved = new HashMap<>();
        preserved.put("minecraft:speed", Integer.valueOf(600)); // preserved with shorter remaining duration

        List<String> freed = allowance.reconcileWithoutTick(preserved);
        assertEquals(Collections.singletonList("minecraft:fire_resistance"), freed);
        assertEquals(1, allowance.getOccupiedCount());
        assertEquals(600, allowance.getContribution("minecraft:speed").getRemainingTicks());
    }
}
