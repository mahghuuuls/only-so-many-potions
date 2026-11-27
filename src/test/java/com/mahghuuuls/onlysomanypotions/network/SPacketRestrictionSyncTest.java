package com.mahghuuuls.onlysomanypotions.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.server.PlayerPotionStateManager;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SPacketRestrictionSyncTest {
    @Test
    void roundTripsAllSnapshotFieldsAndResetActiveHandOverByteBuf() {
        Set<String> included = new LinkedHashSet<>(Arrays.asList("minecraft:slowness", "minecraft:glowing"));
        Set<String> excluded = new LinkedHashSet<>(Collections.singletonList("minecraft:night_vision"));
        Set<String> manaItems = new LinkedHashSet<>(Arrays.asList(
                "ebwizardry:small_mana_flask",
                "ebwizardry:medium_mana_flask",
                "ebwizardry:large_mana_flask"
        ));
        SyncSnapshot original = new SyncSnapshot(
                true,
                4,
                Arrays.asList(
                        new SyncSnapshot.ContributionView("minecraft:speed", 3400),
                        new SyncSnapshot.ContributionView("minecraft:strength", 1200)
                ),
                12_500L,
                21_000L,
                9_000L,
                30_000L,
                45_000L,
                60_000L,
                included,
                excluded,
                manaItems
        );

        SPacketRestrictionSync outgoing = new SPacketRestrictionSync(original, true);
        ByteBuf buf = Unpooled.buffer();
        try {
            outgoing.toBytes(buf);
            SPacketRestrictionSync incoming = new SPacketRestrictionSync();
            incoming.fromBytes(buf);

            assertTrue(incoming.shouldResetActiveHand());
            SyncSnapshot decoded = incoming.toSnapshot();
            assertTrue(decoded.isCapEnabled());
            assertEquals(4, decoded.getMaxCountedEffects());
            assertEquals(2, decoded.getContributions().size());
            assertEquals("minecraft:speed", decoded.getContributions().get(0).getEffectId());
            assertEquals(3400, decoded.getContributions().get(0).getRemainingTicks());
            assertEquals("minecraft:strength", decoded.getContributions().get(1).getEffectId());
            assertEquals(1200, decoded.getContributions().get(1).getRemainingTicks());
            assertEquals(12_500L, decoded.getDrinkingRemainingMs());
            assertEquals(21_000L, decoded.getHealingRemainingMs());
            assertEquals(9_000L, decoded.getManaRemainingMs());
            assertEquals(30_000L, decoded.getDrinkingDurationMs());
            assertEquals(45_000L, decoded.getHealingDurationMs());
            assertEquals(60_000L, decoded.getManaDurationMs());
            assertEquals(included, decoded.getIncludedEffects());
            assertEquals(excluded, decoded.getExcludedEffects());
            assertEquals(manaItems, decoded.getActiveManaConsumables());
            assertEquals(0, buf.readableBytes(), "Wire decoder must consume exact serialized payload");
        } finally {
            buf.release();
        }
    }

    @Test
    void capsOversizedRuleSetsAtMaxSyncListEntries() {
        Set<String> oversized = new LinkedHashSet<>();
        for (int i = 0; i < SPacketRestrictionSync.MAX_SYNC_LIST_ENTRIES + 40; i++) {
            oversized.add("testmod:effect_" + i);
        }
        SyncSnapshot snapshot = new SyncSnapshot(
                false,
                2,
                Collections.<SyncSnapshot.ContributionView>emptyList(),
                0L, 0L, 0L,
                0L, 0L, 0L,
                oversized,
                Collections.<String>emptySet(),
                Collections.<String>emptySet()
        );
        SPacketRestrictionSync outgoing = new SPacketRestrictionSync(snapshot, false);
        ByteBuf buf = Unpooled.buffer();
        try {
            outgoing.toBytes(buf);
            SPacketRestrictionSync incoming = new SPacketRestrictionSync();
            incoming.fromBytes(buf);

            assertFalse(incoming.shouldResetActiveHand());
            assertEquals(SPacketRestrictionSync.MAX_SYNC_LIST_ENTRIES, incoming.toSnapshot().getIncludedEffects().size());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    void serverSyncSnapshotZeroesDisabledCooldownsAndManaConsumables() {
        long now = 1_700_000_000_000L;
        PlayerRestrictionState state = new PlayerRestrictionState();
        state.getCooldownState().startCooldown(CooldownType.DRINKING, 30, now);
        state.getCooldownState().startCooldown(CooldownType.HEALING, 45, now);
        state.getCooldownState().startCooldown(CooldownType.MANA, 60, now);

        // Disable drinking & mana cooldowns (0s), keep healing cooldown enabled.
        GameplaySettings disabledDrinkAndMana = new GameplaySettings(
                true,
                2,
                0,
                45,
                0,
                Collections.<String>emptySet(),
                Collections.<String>emptySet(),
                true,
                new LinkedHashSet<>(Arrays.asList(GameplaySettings.DEFAULT_MANA_CONSUMABLES)),
                false
        );

        SyncSnapshot snapshot = PlayerPotionStateManager.buildSyncSnapshot(state, disabledDrinkAndMana, now + 5_000L);
        assertEquals(0L, snapshot.getDrinkingRemainingMs());
        assertEquals(0L, snapshot.getDrinkingDurationMs());
        assertEquals(40_000L, snapshot.getHealingRemainingMs());
        assertEquals(45_000L, snapshot.getHealingDurationMs());
        assertEquals(0L, snapshot.getManaRemainingMs());
        assertEquals(0L, snapshot.getManaDurationMs());
        assertTrue(snapshot.getActiveManaConsumables().isEmpty(), "Mana consumables must not be active when manaCooldownSeconds == 0");
    }
}
