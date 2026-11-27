package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Display mode for the Effect Panel.
 * AUTO switches to COMPACT when Statusworks is loaded and FULL otherwise.
 */
public enum EffectDisplayMode {
    AUTO,
    FULL,
    COMPACT;

    public EffectDisplayMode next() {
        EffectDisplayMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public EffectDisplayMode resolve(boolean statusworksLoaded) {
        if (this == AUTO) {
            return statusworksLoaded ? COMPACT : FULL;
        }
        return this;
    }

    public static EffectDisplayMode parseOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (EffectDisplayMode mode : values()) {
            if (mode.name().equals(normalized)) {
                return mode;
            }
        }
        return null;
    }
}
