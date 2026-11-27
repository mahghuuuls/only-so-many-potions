package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java mutable draft and strict validator for the in-game client HUD configuration screen.
 */
public final class HudConfigDraft {
    public static final String FIELD_EFFECT_OFFSET_X = "effect.offsetX";
    public static final String FIELD_EFFECT_OFFSET_Y = "effect.offsetY";
    public static final String FIELD_EFFECT_PANEL_SCALE = "effect.panelScale";
    public static final String FIELD_EFFECT_ICON_SIZE = "effect.iconSize";
    public static final String FIELD_EFFECT_TIMER_TEXT_SCALE = "effect.timerTextScale";
    public static final String FIELD_EFFECT_ENTRY_SPACING = "effect.entrySpacing";
    public static final String FIELD_EFFECT_BG_OPACITY = "effect.backgroundOpacity";
    public static final String FIELD_EFFECT_TIMER_COLOR = "effect.timerColor";

    public static final String FIELD_COOLDOWN_OFFSET_X = "cooldown.offsetX";
    public static final String FIELD_COOLDOWN_OFFSET_Y = "cooldown.offsetY";
    public static final String FIELD_COOLDOWN_PANEL_SCALE = "cooldown.panelScale";
    public static final String FIELD_COOLDOWN_ICON_SIZE = "cooldown.iconSize";
    public static final String FIELD_COOLDOWN_TIMER_TEXT_SCALE = "cooldown.timerTextScale";
    public static final String FIELD_COOLDOWN_ENTRY_SPACING = "cooldown.entrySpacing";
    public static final String FIELD_COOLDOWN_BG_OPACITY = "cooldown.backgroundOpacity";
    public static final String FIELD_COOLDOWN_TIMER_COLOR = "cooldown.timerColor";

    public static final class PanelDraft {
        public boolean enabled;
        public boolean showTimers;
        public boolean showSlotCounter;
        public HudAnchor anchor;
        public HudLayoutOrientation layout;
        public HudGrowthDirection growthDirection;
        public String offsetXText;
        public String offsetYText;
        public String panelScaleText;
        public String iconSizeText;
        public String timerTextScaleText;
        public String entrySpacingText;
        public String backgroundOpacityText;
        public String timerColorText;

        public static PanelDraft fromStyle(PanelStyle style) {
            PanelDraft draft = new PanelDraft();
            draft.enabled = style.isEnabled();
            draft.showTimers = style.isShowTimers();
            draft.showSlotCounter = style.isShowSlotCounter();
            draft.anchor = style.getAnchor();
            draft.layout = style.getLayout();
            draft.growthDirection = style.getGrowthDirection();
            draft.offsetXText = Integer.toString(style.getOffsetX());
            draft.offsetYText = Integer.toString(style.getOffsetY());
            draft.panelScaleText = formatFloat(style.getPanelScale());
            draft.iconSizeText = Integer.toString(style.getIconSize());
            draft.timerTextScaleText = formatFloat(style.getTimerTextScale());
            draft.entrySpacingText = Integer.toString(style.getEntrySpacing());
            draft.backgroundOpacityText = formatFloat(style.getBackgroundOpacity());
            draft.timerColorText = style.getTimerColorHex();
            return draft;
        }
    }

    public static final class ValidationResult {
        private final Map<String, String> fieldErrors;
        private final ClientHudSettings validatedSettings;
        private final ClientHudSettings previewSettings;

        public ValidationResult(
                Map<String, String> fieldErrors,
                ClientHudSettings validatedSettings,
                ClientHudSettings previewSettings) {
            this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
            this.validatedSettings = validatedSettings;
            this.previewSettings = previewSettings;
        }

        public boolean isValid() {
            return fieldErrors.isEmpty();
        }

        public Map<String, String> getFieldErrors() {
            return fieldErrors;
        }

        public boolean hasError(String fieldId) {
            return fieldErrors.containsKey(fieldId);
        }

        public String getError(String fieldId) {
            return fieldErrors.get(fieldId);
        }

        public String getFirstErrorMessage() {
            if (fieldErrors.isEmpty()) {
                return null;
            }
            return fieldErrors.values().iterator().next();
        }

        public ClientHudSettings toPreviewSettings() {
            return previewSettings;
        }

        public ClientHudSettings toValidatedSettings() {
            if (!isValid() || validatedSettings == null) {
                throw new IllegalStateException("Cannot build validated settings while draft has errors: " + getFirstErrorMessage());
            }
            return validatedSettings;
        }
    }

    public boolean hudEnabled;
    public boolean keepPanelsOnScreen;
    public boolean itemCooldownOverlayEnabled;
    public EffectDisplayMode effectDisplayMode;
    public final PanelDraft effect;
    public final PanelDraft cooldown;

    private HudConfigDraft(
            boolean hudEnabled,
            boolean keepPanelsOnScreen,
            boolean itemCooldownOverlayEnabled,
            EffectDisplayMode effectDisplayMode,
            PanelDraft effect,
            PanelDraft cooldown) {
        this.hudEnabled = hudEnabled;
        this.keepPanelsOnScreen = keepPanelsOnScreen;
        this.itemCooldownOverlayEnabled = itemCooldownOverlayEnabled;
        this.effectDisplayMode = effectDisplayMode != null ? effectDisplayMode : EffectDisplayMode.AUTO;
        this.effect = effect;
        this.cooldown = cooldown;
    }

    public static HudConfigDraft fromSettings(ClientHudSettings settings) {
        ClientHudSettings safe = settings != null ? settings : ClientHudSettings.defaults();
        return new HudConfigDraft(
                safe.isHudEnabled(),
                safe.isKeepPanelsOnScreen(),
                safe.isItemCooldownOverlayEnabled(),
                safe.getEffectDisplayMode(),
                PanelDraft.fromStyle(safe.getEffectPanel()),
                PanelDraft.fromStyle(safe.getCooldownPanel())
        );
    }

    public void resetFromSettings(ClientHudSettings settings) {
        ClientHudSettings safe = settings != null ? settings : ClientHudSettings.defaults();
        this.hudEnabled = safe.isHudEnabled();
        this.keepPanelsOnScreen = safe.isKeepPanelsOnScreen();
        this.itemCooldownOverlayEnabled = safe.isItemCooldownOverlayEnabled();
        this.effectDisplayMode = safe.getEffectDisplayMode();
        copyPanel(PanelDraft.fromStyle(safe.getEffectPanel()), this.effect);
        copyPanel(PanelDraft.fromStyle(safe.getCooldownPanel()), this.cooldown);
    }

    private static void copyPanel(PanelDraft source, PanelDraft target) {
        target.enabled = source.enabled;
        target.showTimers = source.showTimers;
        target.showSlotCounter = source.showSlotCounter;
        target.anchor = source.anchor;
        target.layout = source.layout;
        target.growthDirection = source.growthDirection;
        target.offsetXText = source.offsetXText;
        target.offsetYText = source.offsetYText;
        target.panelScaleText = source.panelScaleText;
        target.iconSizeText = source.iconSizeText;
        target.timerTextScaleText = source.timerTextScaleText;
        target.entrySpacingText = source.entrySpacingText;
        target.backgroundOpacityText = source.backgroundOpacityText;
        target.timerColorText = source.timerColorText;
    }

    public ValidationResult validate(ClientHudSettings fallbackForPreview) {
        ClientHudSettings fallback = fallbackForPreview != null ? fallbackForPreview : ClientHudSettings.defaults();
        Map<String, String> errors = new LinkedHashMap<>();

        PanelStyle effectPreview = validatePanel(
                effect,
                "Effect",
                true,
                fallback.getEffectPanel(),
                PanelStyle.DEFAULT_EFFECT_TIMER_COLOR,
                errors
        );
        PanelStyle cooldownPreview = validatePanel(
                cooldown,
                "Cooldown",
                false,
                fallback.getCooldownPanel(),
                PanelStyle.DEFAULT_COOLDOWN_TIMER_COLOR,
                errors
        );

        EffectDisplayMode safeMode = effectDisplayMode != null ? effectDisplayMode : fallback.getEffectDisplayMode();
        ClientHudSettings preview = new ClientHudSettings(
                hudEnabled,
                keepPanelsOnScreen,
                itemCooldownOverlayEnabled,
                safeMode,
                effectPreview,
                cooldownPreview
        );
        ClientHudSettings validated = errors.isEmpty() ? preview : null;
        return new ValidationResult(errors, validated, preview);
    }

    private static PanelStyle validatePanel(
            PanelDraft draft,
            String panelLabel,
            boolean isEffectPanel,
            PanelStyle fallback,
            String defaultColorHex,
            Map<String, String> errors) {
        int offsetX = parseIntField(
                draft.offsetXText,
                isEffectPanel ? FIELD_EFFECT_OFFSET_X : FIELD_COOLDOWN_OFFSET_X,
                panelLabel + " Offset X",
                PanelStyle.MIN_OFFSET,
                PanelStyle.MAX_OFFSET,
                fallback.getOffsetX(),
                errors
        );
        int offsetY = parseIntField(
                draft.offsetYText,
                isEffectPanel ? FIELD_EFFECT_OFFSET_Y : FIELD_COOLDOWN_OFFSET_Y,
                panelLabel + " Offset Y",
                PanelStyle.MIN_OFFSET,
                PanelStyle.MAX_OFFSET,
                fallback.getOffsetY(),
                errors
        );
        float panelScale = parseFloatField(
                draft.panelScaleText,
                isEffectPanel ? FIELD_EFFECT_PANEL_SCALE : FIELD_COOLDOWN_PANEL_SCALE,
                panelLabel + " Panel Scale",
                PanelStyle.MIN_PANEL_SCALE,
                PanelStyle.MAX_PANEL_SCALE,
                fallback.getPanelScale(),
                errors
        );
        int iconSize = parseIntField(
                draft.iconSizeText,
                isEffectPanel ? FIELD_EFFECT_ICON_SIZE : FIELD_COOLDOWN_ICON_SIZE,
                panelLabel + " Icon Size",
                PanelStyle.MIN_ICON_SIZE,
                PanelStyle.MAX_ICON_SIZE,
                fallback.getIconSize(),
                errors
        );
        float timerTextScale = parseFloatField(
                draft.timerTextScaleText,
                isEffectPanel ? FIELD_EFFECT_TIMER_TEXT_SCALE : FIELD_COOLDOWN_TIMER_TEXT_SCALE,
                panelLabel + " Text Scale",
                PanelStyle.MIN_TIMER_TEXT_SCALE,
                PanelStyle.MAX_TIMER_TEXT_SCALE,
                fallback.getTimerTextScale(),
                errors
        );
        int entrySpacing = parseIntField(
                draft.entrySpacingText,
                isEffectPanel ? FIELD_EFFECT_ENTRY_SPACING : FIELD_COOLDOWN_ENTRY_SPACING,
                panelLabel + " Spacing",
                PanelStyle.MIN_ENTRY_SPACING,
                PanelStyle.MAX_ENTRY_SPACING,
                fallback.getEntrySpacing(),
                errors
        );
        float bgOpacity = parseFloatField(
                draft.backgroundOpacityText,
                isEffectPanel ? FIELD_EFFECT_BG_OPACITY : FIELD_COOLDOWN_BG_OPACITY,
                panelLabel + " Bg Opacity",
                PanelStyle.MIN_BACKGROUND_OPACITY,
                PanelStyle.MAX_BACKGROUND_OPACITY,
                fallback.getBackgroundOpacity(),
                errors
        );

        HudColorParser.ParseResult parsedColor = HudColorParser.parse(draft.timerColorText);
        String colorHex;
        if (!parsedColor.isValid()) {
            errors.put(
                    isEffectPanel ? FIELD_EFFECT_TIMER_COLOR : FIELD_COOLDOWN_TIMER_COLOR,
                    "Invalid " + panelLabel + " Timer Hex: use #RRGGBB"
            );
            colorHex = fallback.getTimerColorHex();
        } else {
            colorHex = parsedColor.getCanonicalHex();
        }

        HudLayoutOrientation layout = draft.layout != null ? draft.layout : fallback.getLayout();
        HudGrowthDirection growth = (draft.growthDirection != null ? draft.growthDirection : fallback.getGrowthDirection())
                .normalizeFor(layout);

        return new PanelStyle(
                draft.enabled,
                draft.showTimers,
                isEffectPanel && draft.showSlotCounter,
                draft.anchor != null ? draft.anchor : fallback.getAnchor(),
                offsetX,
                offsetY,
                panelScale,
                iconSize,
                timerTextScale,
                entrySpacing,
                layout,
                growth,
                bgOpacity,
                colorHex,
                defaultColorHex
        );
    }

    private static int parseIntField(
            String raw,
            String fieldId,
            String label,
            int min,
            int max,
            int fallback,
            Map<String, String> errors) {
        if (raw == null || raw.trim().isEmpty()) {
            errors.put(fieldId, "Invalid " + label + ": enter integer " + min + " to " + max);
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < min || parsed > max) {
                errors.put(fieldId, "Invalid " + label + ": range " + min + " to " + max);
                return fallback;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            errors.put(fieldId, "Invalid " + label + ": enter integer " + min + " to " + max);
            return fallback;
        }
    }

    private static float parseFloatField(
            String raw,
            String fieldId,
            String label,
            float min,
            float max,
            float fallback,
            Map<String, String> errors) {
        if (raw == null || raw.trim().isEmpty()) {
            errors.put(fieldId, "Invalid " + label + ": enter number " + formatFloat(min) + " to " + formatFloat(max));
            return fallback;
        }
        try {
            double parsed = Double.parseDouble(raw.trim());
            if (Double.isNaN(parsed) || Double.isInfinite(parsed) || parsed < min || parsed > max) {
                errors.put(fieldId, "Invalid " + label + ": range " + formatFloat(min) + " to " + formatFloat(max));
                return fallback;
            }
            return (float) (Math.round(parsed * 1000.0D) / 1000.0D);
        } catch (NumberFormatException ex) {
            errors.put(fieldId, "Invalid " + label + ": enter number " + formatFloat(min) + " to " + formatFloat(max));
            return fallback;
        }
    }

    private static String formatFloat(float value) {
        double rounded = Math.round(value * 1000.0D) / 1000.0D;
        String formatted = String.format(Locale.ROOT, "%.3f", rounded);
        int end = formatted.length();
        while (end > 2 && formatted.charAt(end - 1) == '0' && formatted.charAt(end - 2) != '.') {
            end--;
        }
        return formatted.substring(0, end);
    }
}
