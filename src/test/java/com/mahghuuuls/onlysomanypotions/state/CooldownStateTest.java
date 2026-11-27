package com.mahghuuuls.onlysomanypotions.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CooldownStateTest {
    @Test
    void cooldownsRunConcurrentlyAndExpireAcrossOfflineTime() {
        CooldownState state = new CooldownState();
        long t0 = 1_700_000_000_000L;

        assertTrue(state.startCooldown(CooldownType.DRINKING, 30, t0));
        assertTrue(state.startCooldown(CooldownType.HEALING, 30, t0));
        assertFalse(state.isActive(CooldownType.MANA, t0));

        assertEquals(15_000L, state.getRemainingMs(CooldownType.DRINKING, t0 + 15_000L));
        assertEquals(15_000L, state.getRemainingMs(CooldownType.HEALING, t0 + 15_000L));

        assertFalse(state.isActive(CooldownType.DRINKING, t0 + 30_000L));
        assertFalse(state.isActive(CooldownType.HEALING, t0 + 30_000L));
    }

    @Test
    void zeroDurationDisablesCooldown() {
        CooldownState state = new CooldownState();
        long t0 = 1_700_000_000_000L;

        assertFalse(state.startCooldown(CooldownType.DRINKING, 0, t0));
        assertFalse(state.isActive(CooldownType.DRINKING, t0));
    }

    @Test
    void backwardClockJumpClampsToOriginalDuration() {
        long t0 = 1_700_000_000_000L;
        CooldownEntry entry = new CooldownEntry(t0 + 30_000L, 30_000L);

        long tenHoursEarlier = t0 - 36_000_000L;
        assertEquals(30_000L, entry.getRemainingMs(tenHoursEarlier));
    }

    @Test
    void handlesExtremeLongBoundsWithoutOverflowOrUnderflow() {
        long now = 1_700_000_000_000L;
        CooldownEntry corruptedPast = new CooldownEntry(Long.MIN_VALUE, 30_000L);
        assertEquals(0L, corruptedPast.getRemainingMs(now));
        assertFalse(corruptedPast.isActive(now));

        CooldownEntry corruptedFuture = new CooldownEntry(Long.MAX_VALUE, 30_000L);
        assertEquals(30_000L, corruptedFuture.getRemainingMs(now));
        assertEquals(30_000L, corruptedFuture.getRemainingMs(-10_000L));
    }

    @Test
    void clearOnlyAffectsTargetedCooldown() {
        CooldownState state = new CooldownState();
        long t0 = 1_700_000_000_000L;
        state.startCooldown(CooldownType.DRINKING, 30, t0);
        state.startCooldown(CooldownType.HEALING, 30, t0);
        state.startCooldown(CooldownType.MANA, 30, t0);

        assertTrue(state.clear(CooldownType.DRINKING));
        assertFalse(state.isActive(CooldownType.DRINKING, t0));
        assertTrue(state.isActive(CooldownType.HEALING, t0));
        assertTrue(state.isActive(CooldownType.MANA, t0));

        assertTrue(state.clearAll());
        assertFalse(state.isActive(CooldownType.HEALING, t0));
        assertFalse(state.isActive(CooldownType.MANA, t0));
    }

    @Test
    void getOriginalDurationMsReturnsDurationWhileActiveAndZeroWhenMissingOrExpired() {
        CooldownState state = new CooldownState();
        long t0 = 1_700_000_000_000L;

        assertEquals(0L, state.getOriginalDurationMs(CooldownType.DRINKING, t0));

        state.startCooldown(CooldownType.DRINKING, 45, t0);
        assertEquals(45_000L, state.getOriginalDurationMs(CooldownType.DRINKING, t0));
        assertEquals(45_000L, state.getOriginalDurationMs(CooldownType.DRINKING, t0 + 20_000L));
        assertEquals(0L, state.getOriginalDurationMs(CooldownType.DRINKING, t0 + 45_000L));
    }
}
