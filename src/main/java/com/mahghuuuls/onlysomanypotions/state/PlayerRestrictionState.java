package com.mahghuuuls.onlysomanypotions.state;

/**
 * Combined server-authoritative restriction state for one player.
 */
public final class PlayerRestrictionState {
    private final PotionAllowanceState allowanceState = new PotionAllowanceState();
    private final CooldownState cooldownState = new CooldownState();

    public PotionAllowanceState getAllowanceState() {
        return allowanceState;
    }

    public CooldownState getCooldownState() {
        return cooldownState;
    }
}
