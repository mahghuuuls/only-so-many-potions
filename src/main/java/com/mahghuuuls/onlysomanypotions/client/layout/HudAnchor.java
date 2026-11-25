package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Nine screen-space anchor points for positioning independent HUD panels.
 */
public enum HudAnchor {
    TOP_LEFT(0.0D, 0.0D),
    TOP_CENTER(0.5D, 0.0D),
    TOP_RIGHT(1.0D, 0.0D),
    MIDDLE_LEFT(0.0D, 0.5D),
    CENTER(0.5D, 0.5D),
    MIDDLE_RIGHT(1.0D, 0.5D),
    BOTTOM_LEFT(0.0D, 1.0D),
    BOTTOM_CENTER(0.5D, 1.0D),
    BOTTOM_RIGHT(1.0D, 1.0D);

    private final double horizontalFactor;
    private final double verticalFactor;

    HudAnchor(double horizontalFactor, double verticalFactor) {
        this.horizontalFactor = horizontalFactor;
        this.verticalFactor = verticalFactor;
    }

    public double getHorizontalFactor() {
        return horizontalFactor;
    }

    public double getVerticalFactor() {
        return verticalFactor;
    }

    public HudAnchor next() {
        HudAnchor[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static HudAnchor parseOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (HudAnchor anchor : values()) {
            if (anchor.name().equals(normalized)) {
                return anchor;
            }
        }
        return null;
    }
}
