package com.mahghuuuls.onlysomanypotions.policy;

import java.util.Objects;

/**
 * Immutable description of a single effect carried by a potion application.
 */
public final class EffectCandidate {
    private final String effectId;
    private final int durationTicks;
    private final int amplifier;
    private final boolean badEffect;
    private final boolean instant;

    public EffectCandidate(String effectId, int durationTicks, int amplifier, boolean badEffect, boolean instant) {
        this.effectId = Objects.requireNonNull(effectId, "effectId");
        this.durationTicks = Math.max(0, durationTicks);
        this.amplifier = Math.max(0, amplifier);
        this.badEffect = badEffect;
        this.instant = instant;
    }

    public String getEffectId() {
        return effectId;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public int getAmplifier() {
        return amplifier;
    }

    public boolean isBadEffect() {
        return badEffect;
    }

    public boolean isInstant() {
        return instant;
    }
}
