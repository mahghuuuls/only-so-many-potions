package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Primary axis along which entries are laid out inside a HUD panel.
 */
public enum HudLayoutOrientation {
    HORIZONTAL,
    VERTICAL;

    public HudLayoutOrientation next() {
        return this == HORIZONTAL ? VERTICAL : HORIZONTAL;
    }

    public static HudLayoutOrientation parseOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (HudLayoutOrientation orientation : values()) {
            if (orientation.name().equals(normalized)) {
                return orientation;
            }
        }
        return null;
    }
}
