package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Objects;

/**
 * Immutable validated layout and appearance configuration for a single HUD panel.
 */
public final class PanelStyle {
    public static final int MIN_OFFSET = -4096;
    public static final int MAX_OFFSET = 4096;
    public static final float MIN_PANEL_SCALE = 0.5F;
    public static final float MAX_PANEL_SCALE = 4.0F;
    public static final int MIN_ICON_SIZE = 8;
    public static final int MAX_ICON_SIZE = 64;
    public static final float MIN_TIMER_TEXT_SCALE = 0.5F;
    public static final float MAX_TIMER_TEXT_SCALE = 4.0F;
    public static final int MIN_ENTRY_SPACING = 0;
    public static final int MAX_ENTRY_SPACING = 32;
    public static final float MIN_BACKGROUND_OPACITY = 0.0F;
    public static final float MAX_BACKGROUND_OPACITY = 1.0F;

    public static final String DEFAULT_EFFECT_TIMER_COLOR = "#FFFFFF";
    public static final String DEFAULT_COOLDOWN_TIMER_COLOR = "#FFD166";

    private final boolean enabled;
    private final boolean showTimers;
    private final boolean showSlotCounter;
    private final HudAnchor anchor;
    private final int offsetX;
    private final int offsetY;
    private final float panelScale;
    private final int iconSize;
    private final float timerTextScale;
    private final int entrySpacing;
    private final HudLayoutOrientation layout;
    private final HudGrowthDirection growthDirection;
    private final float backgroundOpacity;
    private final String timerColorHex;
    private final int timerColorRgb;

    public PanelStyle(
            boolean enabled,
            boolean showTimers,
            boolean showSlotCounter,
            HudAnchor anchor,
            int offsetX,
            int offsetY,
            float panelScale,
            int iconSize,
            float timerTextScale,
            int entrySpacing,
            HudLayoutOrientation layout,
            HudGrowthDirection growthDirection,
            float backgroundOpacity,
            String timerColorHex,
            String fallbackColorHex) {
        this.enabled = enabled;
        this.showTimers = showTimers;
        this.showSlotCounter = showSlotCounter;
        this.anchor = anchor != null ? anchor : HudAnchor.BOTTOM_LEFT;
        this.offsetX = clampInt(offsetX, MIN_OFFSET, MAX_OFFSET);
        this.offsetY = clampInt(offsetY, MIN_OFFSET, MAX_OFFSET);
        this.panelScale = clampFloat(panelScale, MIN_PANEL_SCALE, MAX_PANEL_SCALE, 1.0F);
        this.iconSize = clampInt(iconSize, MIN_ICON_SIZE, MAX_ICON_SIZE);
        this.timerTextScale = clampFloat(timerTextScale, MIN_TIMER_TEXT_SCALE, MAX_TIMER_TEXT_SCALE, 1.0F);
        this.entrySpacing = clampInt(entrySpacing, MIN_ENTRY_SPACING, MAX_ENTRY_SPACING);
        this.layout = layout != null ? layout : HudLayoutOrientation.HORIZONTAL;
        HudGrowthDirection rawDir = growthDirection != null ? growthDirection : HudGrowthDirection.RIGHT;
        this.growthDirection = rawDir.normalizeFor(this.layout);
        this.backgroundOpacity = clampFloat(backgroundOpacity, MIN_BACKGROUND_OPACITY, MAX_BACKGROUND_OPACITY, 0.5F);
        HudColorParser.ParseResult parsedColor = HudColorParser.parseOrFallback(timerColorHex, fallbackColorHex);
        this.timerColorHex = parsedColor.getCanonicalHex();
        this.timerColorRgb = parsedColor.getRgb();
    }

    public static PanelStyle defaultEffectPanel() {
        return new PanelStyle(
                true,
                true,
                true,
                HudAnchor.BOTTOM_LEFT,
                8,
                -48,
                1.0F,
                16,
                1.0F,
                4,
                HudLayoutOrientation.HORIZONTAL,
                HudGrowthDirection.RIGHT,
                0.5F,
                DEFAULT_EFFECT_TIMER_COLOR,
                DEFAULT_EFFECT_TIMER_COLOR
        );
    }

    public static PanelStyle defaultCooldownPanel() {
        return new PanelStyle(
                false,
                true,
                false,
                HudAnchor.BOTTOM_RIGHT,
                -8,
                -48,
                1.0F,
                16,
                1.0F,
                4,
                HudLayoutOrientation.HORIZONTAL,
                HudGrowthDirection.LEFT,
                0.5F,
                DEFAULT_COOLDOWN_TIMER_COLOR,
                DEFAULT_COOLDOWN_TIMER_COLOR
        );
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clampFloat(float value, float min, float max, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isShowTimers() {
        return showTimers;
    }

    public boolean isShowSlotCounter() {
        return showSlotCounter;
    }

    public HudAnchor getAnchor() {
        return anchor;
    }

    public int getOffsetX() {
        return offsetX;
    }

    public int getOffsetY() {
        return offsetY;
    }

    public float getPanelScale() {
        return panelScale;
    }

    public int getIconSize() {
        return iconSize;
    }

    public float getTimerTextScale() {
        return timerTextScale;
    }

    public int getEntrySpacing() {
        return entrySpacing;
    }

    public HudLayoutOrientation getLayout() {
        return layout;
    }

    public HudGrowthDirection getGrowthDirection() {
        return growthDirection;
    }

    public float getBackgroundOpacity() {
        return backgroundOpacity;
    }

    public String getTimerColorHex() {
        return timerColorHex;
    }

    public int getTimerColorRgb() {
        return timerColorRgb;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PanelStyle)) {
            return false;
        }
        PanelStyle that = (PanelStyle) o;
        return enabled == that.enabled
                && showTimers == that.showTimers
                && showSlotCounter == that.showSlotCounter
                && offsetX == that.offsetX
                && offsetY == that.offsetY
                && Float.compare(that.panelScale, panelScale) == 0
                && iconSize == that.iconSize
                && Float.compare(that.timerTextScale, timerTextScale) == 0
                && entrySpacing == that.entrySpacing
                && Float.compare(that.backgroundOpacity, backgroundOpacity) == 0
                && timerColorRgb == that.timerColorRgb
                && anchor == that.anchor
                && layout == that.layout
                && growthDirection == that.growthDirection
                && Objects.equals(timerColorHex, that.timerColorHex);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                enabled,
                showTimers,
                showSlotCounter,
                anchor,
                offsetX,
                offsetY,
                panelScale,
                iconSize,
                timerTextScale,
                entrySpacing,
                layout,
                growthDirection,
                backgroundOpacity,
                timerColorHex,
                timerColorRgb
        );
    }
}
