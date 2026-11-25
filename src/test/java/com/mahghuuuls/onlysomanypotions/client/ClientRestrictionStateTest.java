package com.mahghuuuls.onlysomanypotions.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import java.util.Arrays;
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
                0L
        );
        state.applySync(snapshot, t0);

        HudRenderData atStart = state.toRenderData(t0);
        assertTrue(atStart.isSynced());
        assertFalse(atStart.isPreview());
        assertEquals(2, atStart.getEffects().size());
        assertEquals("0:10", atStart.getEffects().get(0).getFormattedTimer());
        assertEquals(2, atStart.getCooldowns().size());
        assertEquals(HudRenderData.CooldownKind.DRINKING, atStart.getCooldowns().get(0).getKind());
        assertEquals("15s", atStart.getCooldowns().get(0).getFormattedTimer());
        assertEquals(HudRenderData.CooldownKind.HEALING, atStart.getCooldowns().get(1).getKind());
        assertEquals("5s", atStart.getCooldowns().get(1).getFormattedTimer());

        // Simulated singleplayer pause: 6 wall-clock seconds pass with 0 client ticks.
        // Cooldowns advance (healing expires, drinking drops to 9s), while potion contribution ticks pause cleanly.
        HudRenderData whilePaused = state.toRenderData(t0 + 6_000_000_000L);
        assertEquals(2, whilePaused.getEffects().size());
        assertEquals(200, whilePaused.getEffects().get(0).getRemainingTicks());
        assertEquals(100, whilePaused.getEffects().get(1).getRemainingTicks());
        assertEquals(1, whilePaused.getCooldowns().size());
        assertEquals(HudRenderData.CooldownKind.DRINKING, whilePaused.getCooldowns().get(0).getKind());
        assertEquals("9s", whilePaused.getCooldowns().get(0).getFormattedTimer());

        // Advance 120 unpaused client ticks (6 game seconds): strength (100t) expires, speed drops to 80t (0:04).
        for (int i = 0; i < 120; i++) {
            state.onClientTick();
        }
        HudRenderData after120Ticks = state.toRenderData(t0 + 6_000_000_000L);
        assertEquals(1, after120Ticks.getEffects().size());
        assertEquals("minecraft:speed", after120Ticks.getEffects().get(0).getEffectId());
        assertEquals(80, after120Ticks.getEffects().get(0).getRemainingTicks());
        assertEquals("0:04", after120Ticks.getEffects().get(0).getFormattedTimer());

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
    void formatsDurationsCleanly() {
        assertEquals("0:00", HudRenderData.formatTicks(0));
        assertEquals("0:01", HudRenderData.formatTicks(1));
        assertEquals("0:01", HudRenderData.formatTicks(20));
        assertEquals("1:05", HudRenderData.formatTicks(1300));
        assertEquals("0s", HudRenderData.formatCooldownMs(0L));
        assertEquals("1s", HudRenderData.formatCooldownMs(1L));
        assertEquals("30s", HudRenderData.formatCooldownMs(30_000L));
        assertEquals("1:05", HudRenderData.formatCooldownMs(65_000L));
    }
}
