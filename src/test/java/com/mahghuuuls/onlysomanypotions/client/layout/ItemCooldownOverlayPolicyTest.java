package com.mahghuuuls.onlysomanypotions.client.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ItemCooldownOverlayPolicyTest {
    @Test
    void drinkablePotionsUseMaxOfApplicableCooldowns() {
        // Regular drinkable Speed potion -> drinking cooldown only
        assertEquals(
                0.75F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, false, false, 0.75F, 0.90F, 0.95F),
                0.0001F
        );

        // Drinkable Instant Health potion -> max(drinking, healing)
        assertEquals(
                0.90F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, true, false, 0.40F, 0.90F, 0.95F),
                0.0001F
        );
        assertEquals(
                0.60F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, true, false, 0.60F, 0.25F, 0.95F),
                0.0001F
        );

        // Dual potion + configured mana item -> max(drinking, healing, mana)
        assertEquals(
                0.85F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, false, true, 0.50F, 0.90F, 0.85F),
                0.0001F
        );
    }

    @Test
    void waterAndEffectlessPotionsNeverDisplaySweep() {
        assertEquals(
                0.0F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, false, false, false, false, 1.0F, 1.0F, 1.0F),
                0.0001F
        );
    }

    @Test
    void splashAndLingeringPotionsDisplayHealingCooldownOnlyWhenInstantHealth() {
        // Splash/Lingering Speed -> unaffected by drinking or healing cooldown
        assertEquals(
                0.0F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, false, true, false, false, 1.0F, 0.80F, 0.90F),
                0.0001F
        );

        // Splash/Lingering Instant Health -> shows healing cooldown only
        assertEquals(
                0.80F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, false, true, true, false, 1.0F, 0.80F, 0.90F),
                0.0001F
        );
    }

    @Test
    void configuredManaFlasksDisplaySharedManaCooldown() {
        assertEquals(
                0.65F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, false, false, false, true, 0.95F, 0.85F, 0.65F),
                0.0001F
        );
    }

    @Test
    void disabledToggleOrOutOfRangeFractionsClampCleanly() {
        assertEquals(
                0.0F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(false, true, false, true, true, 0.8F, 0.8F, 0.8F),
                0.0001F
        );
        assertEquals(
                1.0F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, false, false, 1.5F, 0.0F, 0.0F),
                0.0001F
        );
        assertEquals(
                0.0F,
                ItemCooldownOverlayPolicy.computeOverlayFraction(true, true, false, false, false, Float.NaN, -0.5F, 0.0F),
                0.0001F
        );
    }
}
