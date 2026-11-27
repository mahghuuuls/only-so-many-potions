package com.mahghuuuls.onlysomanypotions.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.policy.UseBlockEvaluator;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ClientRestrictionStateTest {
    @Test
    void ticksPotionContributionsOnUnpausedTicksWhileCooldownsUseWallClock() {
        ClientRestrictionState state = new ClientRestrictionState();
        assertFalse(state.isSynced());
        assertFalse(state.toRenderData(1_000_000_000L).isSynced());

        long t0 = 10_000_000_000L;
        SyncSnapshot snapshot = new SyncSnapshot(
                true,
                3,
                Arrays.asList(
                        new SyncSnapshot.ContributionView("minecraft:speed", 200),
                        new SyncSnapshot.ContributionView("minecraft:strength", 100)
                ),
                15_000L,
                5_000L,
                0L,
                30_000L,
                20_000L,
                0L,
                Collections.<String>emptySet(),
                Collections.<String>emptySet(),
                Collections.<String>emptySet()
        );
        state.applySync(snapshot, t0);

        HudRenderData atStart = state.toRenderData(t0);
        assertTrue(atStart.isSynced());
        assertFalse(atStart.isPreview());
        assertEquals(2, atStart.getEffects().size());
        assertEquals("10s", atStart.getEffects().get(0).getFormattedTimer());
        assertEquals(2, atStart.getCooldowns().size());
        assertEquals(HudRenderData.CooldownKind.DRINKING, atStart.getCooldowns().get(0).getKind());
        assertEquals("15s", atStart.getCooldowns().get(0).getFormattedTimer());
        assertEquals(HudRenderData.CooldownKind.HEALING, atStart.getCooldowns().get(1).getKind());
        assertEquals("5s", atStart.getCooldowns().get(1).getFormattedTimer());

        // Cooldown sweep fractions use original duration as denominator.
        assertEquals(0.5F, state.getCooldownFraction(HudRenderData.CooldownKind.DRINKING, t0), 0.0001F);
        assertEquals(0.25F, state.getCooldownFraction(HudRenderData.CooldownKind.HEALING, t0), 0.0001F);
        assertEquals(0.0F, state.getCooldownFraction(HudRenderData.CooldownKind.MANA, t0), 0.0001F);

        // Simulated singleplayer pause: 6 wall-clock seconds pass with 0 client ticks.
        // Cooldowns advance (healing expires, drinking drops to 9s / 30s = 0.30), while potion contribution ticks pause cleanly.
        HudRenderData whilePaused = state.toRenderData(t0 + 6_000_000_000L);
        assertEquals(2, whilePaused.getEffects().size());
        assertEquals(200, whilePaused.getEffects().get(0).getRemainingTicks());
        assertEquals(100, whilePaused.getEffects().get(1).getRemainingTicks());
        assertEquals(1, whilePaused.getCooldowns().size());
        assertEquals(HudRenderData.CooldownKind.DRINKING, whilePaused.getCooldowns().get(0).getKind());
        assertEquals("9s", whilePaused.getCooldowns().get(0).getFormattedTimer());
        assertEquals(0.30F, state.getCooldownFraction(HudRenderData.CooldownKind.DRINKING, t0 + 6_000_000_000L), 0.0001F);
        assertEquals(0.0F, state.getCooldownFraction(HudRenderData.CooldownKind.HEALING, t0 + 6_000_000_000L), 0.0001F);

        // Advance 120 unpaused client ticks (6 game seconds): strength (100t) expires, speed drops to 80t (4s).
        for (int i = 0; i < 120; i++) {
            state.onClientTick();
        }
        HudRenderData after120Ticks = state.toRenderData(t0 + 6_000_000_000L);
        assertEquals(1, after120Ticks.getEffects().size());
        assertEquals("minecraft:speed", after120Ticks.getEffects().get(0).getEffectId());
        assertEquals(80, after120Ticks.getEffects().get(0).getRemainingTicks());
        assertEquals("4s", after120Ticks.getEffects().get(0).getFormattedTimer());

        // Advance another 100 ticks and 14 wall-clock seconds: all entries expire cleanly.
        for (int i = 0; i < 100; i++) {
            state.onClientTick();
        }
        HudRenderData afterAllExpired = state.toRenderData(t0 + 20_000_000_000L);
        assertTrue(afterAllExpired.getEffects().isEmpty());
        assertTrue(afterAllExpired.getCooldowns().isEmpty());

        state.clear();
        assertFalse(state.isSynced());
    }

    @Test
    void predictsBlockedRightClicksForCooldownsAndCapWhileAllowingUnblockedUses() {
        ClientRestrictionState state = new ClientRestrictionState();
        long t0 = 5_000_000_000L;
        Set<String> manaItems = new LinkedHashSet<>(Arrays.asList("ebwizardry:small_mana_flask", "ebwizardry:large_mana_flask"));
        SyncSnapshot snapshot = new SyncSnapshot(
                true,
                2,
                Arrays.asList(
                        new SyncSnapshot.ContributionView("minecraft:speed", 3600),
                        new SyncSnapshot.ContributionView("minecraft:strength", 3600)
                ),
                12_000L,
                20_000L,
                15_000L,
                30_000L,
                30_000L,
                30_000L,
                Collections.<String>emptySet(),
                Collections.<String>emptySet(),
                manaItems
        );
        state.applySync(snapshot, t0);

        EffectCandidate fireRes = new EffectCandidate("minecraft:fire_resistance", 3600, 0, false, false);
        EffectCandidate instantHeal = new EffectCandidate("minecraft:instant_health", 1, 0, false, true);
        Map<String, ActiveEffectSnapshot> noActive = Collections.emptyMap();

        // Active drinking cooldown blocks drinkable potion immediately on client.
        UseBlockEvaluator.Decision drinkBlocked = state.predictRightClickBlock(
                "minecraft:potion", true, Collections.singletonList(fireRes), false, noActive, t0
        );
        assertTrue(drinkBlocked.isBlocked());
        assertEquals("osmp.actionbar.blocked.drinking", drinkBlocked.getMessageKey());
        assertEquals(12L, drinkBlocked.getMessageArgs()[0]);

        // After drinking cooldown expires (13s), healing cooldown still blocks Instant Health drinkable.
        UseBlockEvaluator.Decision healBlocked = state.predictRightClickBlock(
                "minecraft:potion", true, Collections.singletonList(instantHeal), false, noActive, t0 + 13_000_000_000L
        );
        assertTrue(healBlocked.isBlocked());
        assertEquals("osmp.actionbar.blocked.healing", healBlocked.getMessageKey());
        assertEquals(7L, healBlocked.getMessageArgs()[0]);

        // After drinking cooldown expires (13s), Potion Slot Cap (2/2) blocks a 3rd new counted potion.
        UseBlockEvaluator.Decision capBlocked = state.predictRightClickBlock(
                "minecraft:potion", true, Collections.singletonList(fireRes), false, noActive, t0 + 13_000_000_000L
        );
        assertTrue(capBlocked.isBlocked());
        assertEquals("osmp.actionbar.blocked.cap", capBlocked.getMessageKey());
        assertEquals(2, capBlocked.getMessageArgs()[0]);
        assertEquals(2, capBlocked.getMessageArgs()[1]);

        // Active mana cooldown blocks configured Wizardry mana flasks on client.
        UseBlockEvaluator.Decision manaBlocked = state.predictRightClickBlock(
                "ebwizardry:small_mana_flask", false, Collections.<EffectCandidate>emptyList(), false, noActive, t0 + 5_000_000_000L
        );
        assertTrue(manaBlocked.isBlocked());
        assertEquals("osmp.actionbar.blocked.mana", manaBlocked.getMessageKey());
        assertEquals(10L, manaBlocked.getMessageArgs()[0]);

        // After mana cooldown expires (16s), mana flask is allowed.
        UseBlockEvaluator.Decision manaAllowed = state.predictRightClickBlock(
                "ebwizardry:small_mana_flask", false, Collections.<EffectCandidate>emptyList(), false, noActive, t0 + 16_000_000_000L
        );
        assertFalse(manaAllowed.isBlocked());

        // Effectless water bottle (isSupportedDrinkablePotion=false, not mana item) is always allowed.
        UseBlockEvaluator.Decision waterAllowed = state.predictRightClickBlock(
                "minecraft:potion", false, Collections.<EffectCandidate>emptyList(), false, noActive, t0
        );
        assertFalse(waterAllowed.isBlocked());
    }

    @Test
    void samplePreviewStateIsImmutableAndDecoupledFromLiveSingleton() {
        ClientRestrictionState liveSingleton = ClientRestrictionState.getInstance();
        liveSingleton.clear();
        try {
            HudRenderData sample = SamplePreviewState.get();

            assertTrue(sample.isSynced());
            assertTrue(sample.isPreview());
            assertTrue(sample.isCapEnabled());
            assertEquals(3, sample.getMaxCountedEffects());
            assertEquals(2, sample.getEffects().size());
            assertEquals(3, sample.getCooldowns().size());
            assertFalse(liveSingleton.isSynced(), "Reading SamplePreviewState must never mutate ClientRestrictionState.getInstance()");

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> sample.getEffects().add(new HudRenderData.EffectEntry("minecraft:haste", 100)),
                    "Sample effect list must be unmodifiable"
            );
            assertThrows(
                    UnsupportedOperationException.class,
                    () -> sample.getCooldowns().clear(),
                    "Sample cooldown list must be unmodifiable"
            );
        } finally {
            liveSingleton.clear();
        }
    }

    @Test
    void formatsDurationsInStatusworksCompactStyle() {
        assertEquals("0s", HudRenderData.formatTicks(0));
        assertEquals("1s", HudRenderData.formatTicks(1));
        assertEquals("1s", HudRenderData.formatTicks(20));
        assertEquals("59s", HudRenderData.formatTicks(59 * 20));
        assertEquals("1m", HudRenderData.formatTicks(60 * 20));
        assertEquals("2m", HudRenderData.formatTicks(61 * 20));
        assertEquals("3m", HudRenderData.formatTicks(170 * 20));
        assertEquals("8m", HudRenderData.formatTicks(8 * 60 * 20));
        assertEquals("59m", HudRenderData.formatTicks(59 * 60 * 20));
        assertEquals("1h", HudRenderData.formatTicks(60 * 60 * 20));
        assertEquals("2h", HudRenderData.formatTicks(61 * 60 * 20));

        assertEquals("0s", HudRenderData.formatCooldownMs(0L));
        assertEquals("1s", HudRenderData.formatCooldownMs(1L));
        assertEquals("30s", HudRenderData.formatCooldownMs(30_000L));
        assertEquals("59s", HudRenderData.formatCooldownMs(59_000L));
        assertEquals("1m", HudRenderData.formatCooldownMs(60_000L));
        assertEquals("2m", HudRenderData.formatCooldownMs(65_000L));
    }
}
