package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Direction in which additional entries grow along a panel's primary layout axis.
 */
public enum HudGrowthDirection {
    RIGHT,
    LEFT,
    DOWN,
    UP;

    public boolean isValidFor(HudLayoutOrientation orientation) {
        if (orientation == HudLayoutOrientation.HORIZONTAL) {
            return this == RIGHT || this == LEFT;
        }
        return this == DOWN || this == UP;
    }

    public HudGrowthDirection normalizeFor(HudLayoutOrientation orientation) {
        if (isValidFor(orientation)) {
            return this;
        }
        if (orientation == HudLayoutOrientation.HORIZONTAL) {
            return this == UP ? LEFT : RIGHT;
        }
        return this == LEFT ? UP : DOWN;
    }

    public HudGrowthDirection nextFor(HudLayoutOrientation orientation) {
        HudGrowthDirection normalized = normalizeFor(orientation);
        if (orientation == HudLayoutOrientation.HORIZONTAL) {
            return normalized == RIGHT ? LEFT : RIGHT;
        }
        return normalized == DOWN ? UP : DOWN;
    }

    public static HudGrowthDirection parseOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (HudGrowthDirection direction : values()) {
            if (direction.name().equals(normalized)) {
                return direction;
            }
        }
        return null;
    }
}
