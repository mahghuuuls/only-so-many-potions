package com.mahghuuuls.onlysomanypotions.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManaConsumablePolicyTest {
    @Test
    void matchesConfiguredManaItemsAndRespectsIntegrationToggle() {
        GameplaySettings defaults = GameplaySettings.defaults();
        assertTrue(ManaConsumableService.isConfiguredManaItem("ebwizardry:small_mana_flask", defaults));
        assertTrue(ManaConsumableService.isConfiguredManaItem("ebwizardry:medium_mana_flask", defaults));
        assertTrue(ManaConsumableService.isConfiguredManaItem("ebwizardry:large_mana_flask", defaults));
        assertTrue(ManaConsumableService.isConfiguredManaItem("EBWIZARDRY:LARGE_MANA_FLASK", defaults));
        assertFalse(ManaConsumableService.isConfiguredManaItem("minecraft:potion", defaults));
        assertFalse(ManaConsumableService.isConfiguredManaItem(null, defaults));

        GameplaySettings disabled = new GameplaySettings(
                true, 2, 30, 30, 30,
                Collections.<String>emptySet(), Collections.<String>emptySet(),
                false, defaults.getSupportedManaConsumables(), false
        );
        assertFalse(ManaConsumableService.isConfiguredManaItem("ebwizardry:small_mana_flask", disabled));
    }

    @Test
    void finishFallbackSkipsSupportedDrinkablePotionsAndDefaultWizardryFlasks() {
        // Supported drinkable potions are owned exclusively by PotionInterceptionService.handleDrinkFinish
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("minecraft:potion", true, false, true));
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("minecraft:potion", true, true, false));

        // Default Wizardry flasks use CooldownTracker authoritatively
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("ebwizardry:small_mana_flask", false, true, false));
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("ebwizardry:medium_mana_flask", false, true, true));
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("ebwizardry:large_mana_flask", false, false, false));

        // Custom non-potion mana items trigger on consumption or creative finish
        assertTrue(ManaConsumableService.shouldHandleFinishFallback("custommod:mana_elixir", false, true, false));
        assertFalse(ManaConsumableService.shouldHandleFinishFallback("custommod:mana_elixir", false, false, false));
        assertTrue(ManaConsumableService.shouldHandleFinishFallback("custommod:mana_elixir", false, false, true));
    }

    @Test
    void tryRecordManaCooldownDeduplicatesWithinSameTickAndNeverExtendsActiveCooldown() {
        UUID playerId = UUID.randomUUID();
        long t0 = 1_700_000_000_000L;
        GameplaySettings defaults = GameplaySettings.defaults();
        PlayerRestrictionState state = new PlayerRestrictionState();

        try {
            assertTrue(ManaConsumableService.tryRecordManaCooldown(playerId, "ebwizardry:small_mana_flask", state, defaults, 500L, t0));
            assertEquals(30_000L, state.getCooldownState().getRemainingMs(CooldownType.MANA, t0));

            // Same tick second hook must be deduplicated
            assertFalse(ManaConsumableService.tryRecordManaCooldown(playerId, "ebwizardry:small_mana_flask", state, defaults, 500L, t0));

            // Later tick while cooldown is still active must not extend expiration
            assertFalse(ManaConsumableService.tryRecordManaCooldown(playerId, "ebwizardry:large_mana_flask", state, defaults, 520L, t0 + 5_000L));
            assertEquals(25_000L, state.getCooldownState().getRemainingMs(CooldownType.MANA, t0 + 5_000L));

            // After expiration on a new tick, starts fresh
            assertTrue(ManaConsumableService.tryRecordManaCooldown(playerId, "ebwizardry:large_mana_flask", state, defaults, 1200L, t0 + 35_000L));
            assertEquals(30_000L, state.getCooldownState().getRemainingMs(CooldownType.MANA, t0 + 35_000L));
        } finally {
            ManaConsumableService.clearPlayerState(playerId);
        }
    }

    @Test
    void dualPotionConfiguredAsManaItemEnforcesBothRulesAndStartsCooldownsConcurrently() {
        UUID playerId = UUID.randomUUID();
        long t0 = 1_700_000_000_000L;
        Set<String> manaItems = new HashSet<>(Arrays.asList("ebwizardry:small_mana_flask", "minecraft:potion"));
        GameplaySettings dualSettings = new GameplaySettings(
                true, 2, 30, 30, 45,
                Collections.<String>emptySet(), Collections.<String>emptySet(),
                true, manaItems, false
        );
        EffectCandidate speed = new EffectCandidate("minecraft:speed", 3600, 0, false, false);

        try {
            // Active Mana Cooldown blocks drinking dual potion even when Drinking Cooldown and slots are free
            PlayerRestrictionState state = new PlayerRestrictionState();
            state.getCooldownState().startCooldown(CooldownType.MANA, 45, t0);
            PotionInterceptionService.DrinkCheckResult manaBlocked = PotionInterceptionService.planDrinkEligibility(
                    "minecraft:potion",
                    Collections.singletonList(speed),
                    false,
                    state,
                    Collections.<String, ActiveEffectSnapshot>emptyMap(),
                    dualSettings,
                    t0
            );
            assertTrue(manaBlocked.blocked);
            assertEquals("MANA_COOLDOWN", manaBlocked.reasonCode);

            // Clearing Mana Cooldown allows the dual drink; both Drinking and Mana cooldowns can run concurrently
            state.getCooldownState().clear(CooldownType.MANA);
            PotionInterceptionService.DrinkCheckResult allowed = PotionInterceptionService.planDrinkEligibility(
                    "minecraft:potion",
                    Collections.singletonList(speed),
                    false,
                    state,
                    Collections.<String, ActiveEffectSnapshot>emptyMap(),
                    dualSettings,
                    t0
            );
            assertFalse(allowed.blocked);

            assertTrue(state.getCooldownState().startCooldown(CooldownType.DRINKING, dualSettings.getDrinkingCooldownSeconds(), t0));
            assertTrue(ManaConsumableService.tryRecordManaCooldown(playerId, "minecraft:potion", state, dualSettings, 600L, t0));
            assertEquals(30_000L, state.getCooldownState().getRemainingMs(CooldownType.DRINKING, t0));
            assertEquals(45_000L, state.getCooldownState().getRemainingMs(CooldownType.MANA, t0));
        } finally {
            ManaConsumableService.clearPlayerState(playerId);
        }
    }
}
