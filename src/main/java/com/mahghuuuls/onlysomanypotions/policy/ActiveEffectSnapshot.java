package com.mahghuuuls.onlysomanypotions.policy;

/**
 * Snapshot of an active PotionEffect currently present on a player.
 */
public final class ActiveEffectSnapshot {
    private final int durationTicks;
    private final int amplifier;

    public ActiveEffectSnapshot(int durationTicks, int amplifier) {
        this.durationTicks = Math.max(0, durationTicks);
        this.amplifier = Math.max(0, amplifier);
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public int getAmplifier() {
        return amplifier;
    }

    /**
     * Mirrors vanilla PotionEffect.combine dominance: returns true when this existing effect
     * already prevents an incoming effect from changing either amplifier or duration.
     */
    public boolean dominates(int incomingAmplifier, int incomingDurationTicks) {
        if (this.amplifier > incomingAmplifier) {
            return true;
        }
        return this.amplifier == incomingAmplifier && this.durationTicks >= incomingDurationTicks;
    }
}
