package com.mahghuuuls.onlysomanypotions.state;

import java.util.Objects;

/**
 * Tracks the potion-derived remaining duration and amplifier of one occupied potion slot.
 */
public final class PotionContribution {
    private final String effectId;
    private int remainingTicks;
    private int amplifier;

    public PotionContribution(String effectId, int remainingTicks, int amplifier) {
        this.effectId = Objects.requireNonNull(effectId, "effectId");
        this.remainingTicks = Math.max(0, remainingTicks);
        this.amplifier = Math.max(0, amplifier);
    }

    public String getEffectId() {
        return effectId;
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public int getAmplifier() {
        return amplifier;
    }

    public void combineWithIncoming(int incomingTicks, int incomingAmplifier) {
        int safeTicks = Math.max(0, incomingTicks);
        int safeAmp = Math.max(0, incomingAmplifier);
        if (safeAmp > this.amplifier) {
            this.amplifier = safeAmp;
            this.remainingTicks = safeTicks;
        } else if (safeAmp == this.amplifier && safeTicks > this.remainingTicks) {
            this.remainingTicks = safeTicks;
        }
    }

    public void clampToActiveDuration(int activeDurationTicks) {
        int safeActive = Math.max(0, activeDurationTicks);
        if (this.remainingTicks > safeActive) {
            this.remainingTicks = safeActive;
        }
    }

    public void decrementTick() {
        if (this.remainingTicks > 0) {
            this.remainingTicks--;
        }
    }
}
