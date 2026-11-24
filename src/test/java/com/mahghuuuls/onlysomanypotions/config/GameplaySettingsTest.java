package com.mahghuuuls.onlysomanypotions.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import org.junit.jupiter.api.Test;

class GameplaySettingsTest {
    @Test
    void shippedDefaultsMatchApprovedSpecification() {
        GameplaySettings defaults = GameplaySettings.defaults();

        assertTrue(defaults.isEffectCapEnabled());
        assertEquals(2, defaults.getMaxCountedEffects());
        assertEquals(30, defaults.getDrinkingCooldownSeconds());
        assertEquals(30, defaults.getHealingCooldownSeconds());
        assertEquals(30, defaults.getManaCooldownSeconds());
        assertTrue(defaults.getRawIncludedEffects().isEmpty());
        assertTrue(defaults.getRawExcludedEffects().isEmpty());
        assertTrue(defaults.isWizardryManaIntegration());
        assertTrue(defaults.getSupportedManaConsumables().contains("ebwizardry:small_mana_flask"));
        assertTrue(defaults.getSupportedManaConsumables().contains("ebwizardry:medium_mana_flask"));
        assertTrue(defaults.getSupportedManaConsumables().contains("ebwizardry:large_mana_flask"));
        assertEquals(3, defaults.getSupportedManaConsumables().size());
        assertFalse(defaults.isDiagnosticMode());
    }

    @Test
    void clampsOutOfRangeNumericValues() {
        GameplaySettings clampedLow = new GameplaySettings(
                true, 0, -5, -1, -100,
                Collections.<String>emptySet(), Collections.<String>emptySet(),
                true, Collections.<String>emptySet(), false
        );
        assertEquals(1, clampedLow.getMaxCountedEffects());
        assertEquals(0, clampedLow.getDrinkingCooldownSeconds());
        assertEquals(0, clampedLow.getHealingCooldownSeconds());
        assertEquals(0, clampedLow.getManaCooldownSeconds());

        GameplaySettings clampedHigh = new GameplaySettings(
                true, 999, 9999, 5000, 4000,
                Collections.<String>emptySet(), Collections.<String>emptySet(),
                true, Collections.<String>emptySet(), false
        );
        assertEquals(64, clampedHigh.getMaxCountedEffects());
        assertEquals(3600, clampedHigh.getDrinkingCooldownSeconds());
        assertEquals(3600, clampedHigh.getHealingCooldownSeconds());
        assertEquals(3600, clampedHigh.getManaCooldownSeconds());
    }

    @Test
    void validatesResourceLocationSyntax() {
        assertTrue(GameplayConfig.isValidResourceLocationSyntax("minecraft:speed"));
        assertTrue(GameplayConfig.isValidResourceLocationSyntax("ebwizardry:small_mana_flask"));
        assertFalse(GameplayConfig.isValidResourceLocationSyntax("no_namespace"));
        assertFalse(GameplayConfig.isValidResourceLocationSyntax(":missing_domain"));
        assertFalse(GameplayConfig.isValidResourceLocationSyntax("domain:"));
        assertFalse(GameplayConfig.isValidResourceLocationSyntax("bad space:item"));
    }

    @Test
    void parseIdSetNormalizesValidEntriesAndDropsMalformedOnes() {
        java.util.Set<String> parsed = GameplayConfig.parseIdSet(
                new String[]{"  Minecraft:Speed ", "", null, "bad_entry", "ebwizardry:small_mana_flask", "minecraft:speed"},
                "testKey"
        );
        assertEquals(2, parsed.size());
        assertTrue(parsed.contains("minecraft:speed"));
        assertTrue(parsed.contains("ebwizardry:small_mana_flask"));
    }
}
