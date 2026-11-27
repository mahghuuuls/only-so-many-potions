package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Pure-Java schema reader, validator, writer, and reset codec for client-hud.cfg.
 */
public final class ClientHudConfigCodec {
    public static final String CAT_GENERAL = "general";
    public static final String CAT_EFFECT = "effect";
    public static final String CAT_COOLDOWN = "cooldown";

    private static final String COMMENT_CAT_GENERAL =
            "Client-only master HUD controls. Manual file edits take effect after restart; in-game HUD config applies immediately.";
    private static final String COMMENT_CAT_EFFECT =
            "Independent layout and appearance settings for the Effect Panel. Manual file edits take effect after restart.";
    private static final String COMMENT_CAT_COOLDOWN =
            "Independent layout and appearance settings for the Cooldown Panel. Manual file edits take effect after restart.";

    private static final String COMMENT_HUD_ENABLED = "Master toggle for Only So Many Potions custom HUD overlays.";
    private static final String COMMENT_KEEP_ON_SCREEN =
            "Clamp HUD panels inside the visible GUI-scaled viewport across resolution and GUI-scale changes.";
    private static final String COMMENT_ITEM_COOLDOWN_OVERLAY =
            "Render a vanilla-style translucent cooldown sweep directly on affected potions and mana consumables in inventory and hotbar slots.";
    private static final String COMMENT_EFFECT_DISPLAY_MODE =
            "Effect Panel mode: AUTO (compact counter pill when Statusworks is loaded, full icons + timers otherwise), FULL, or COMPACT.";
    private static final String COMMENT_ENABLED = "Show or hide this HUD panel.";
    private static final String COMMENT_SHOW_TIMERS = "Show or hide remaining duration timers in this panel.";
    private static final String COMMENT_SHOW_SLOT_COUNTER = "Show or hide the occupied/max potion slot counter.";
    private static final String COMMENT_ANCHOR =
            "Screen anchor: TOP_LEFT, TOP_CENTER, TOP_RIGHT, MIDDLE_LEFT, CENTER, MIDDLE_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT.";
    private static final String COMMENT_OFFSET_X =
            "Horizontal offset in unscaled HUD pixels (-4096 to 4096; positive right, negative left).";
    private static final String COMMENT_OFFSET_Y =
            "Vertical offset in unscaled HUD pixels (-4096 to 4096; positive down, negative up).";
    private static final String COMMENT_PANEL_SCALE =
            "Overall panel scale (0.5 to 4.0; scales icons, text, and spacing without scaling screen-anchor offsets).";
    private static final String COMMENT_ICON_SIZE = "Icon size in HUD pixels before panelScale (8 to 64).";
    private static final String COMMENT_TIMER_TEXT_SCALE = "Timer text scale relative to panelScale (0.5 to 4.0).";
    private static final String COMMENT_ENTRY_SPACING = "Gap between entries in HUD pixels before panelScale (0 to 32).";
    private static final String COMMENT_LAYOUT = "Entry layout axis: HORIZONTAL or VERTICAL.";
    private static final String COMMENT_GROWTH = "Expansion direction: LEFT/RIGHT for HORIZONTAL, UP/DOWN for VERTICAL.";
    private static final String COMMENT_BG_OPACITY = "Panel background alpha opacity (0.0 to 1.0).";
    private static final String COMMENT_TIMER_COLOR = "Fixed timer text color in #RRGGBB hexadecimal RGB format.";

    public interface ConfigStore {
        void setCategoryComment(String category, String comment);

        String getRawBoolean(String category, String key, boolean defaultValue, String comment);

        String getRawInt(String category, String key, int defaultValue, String comment);

        String getRawDouble(String category, String key, double defaultValue, String comment);

        String getRawString(String category, String key, String defaultValue, String comment);

        void setBoolean(String category, String key, boolean value, String comment);

        void setInt(String category, String key, int value, String comment);

        void setDouble(String category, String key, double value, String comment);

        void setString(String category, String key, String value, String comment);

        void saveIfChanged();

        void saveAlways();
    }

    public interface WarningSink {
        void warn(String message);
    }

    private ClientHudConfigCodec() {
    }

    public static ClientHudSettings read(ConfigStore store, WarningSink warnings) {
        store.setCategoryComment(CAT_GENERAL, COMMENT_CAT_GENERAL);
        store.setCategoryComment(CAT_EFFECT, COMMENT_CAT_EFFECT);
        store.setCategoryComment(CAT_COOLDOWN, COMMENT_CAT_COOLDOWN);

        ClientHudSettings defaults = ClientHudSettings.defaults();
        boolean hudEnabled = readBoolean(
                store, CAT_GENERAL, "hudEnabled", defaults.isHudEnabled(), COMMENT_HUD_ENABLED, warnings
        );
        boolean keepPanelsOnScreen = readBoolean(
                store, CAT_GENERAL, "keepPanelsOnScreen", defaults.isKeepPanelsOnScreen(), COMMENT_KEEP_ON_SCREEN, warnings
        );
        boolean itemCooldownOverlayEnabled = readBoolean(
                store, CAT_GENERAL, "itemCooldownOverlayEnabled", defaults.isItemCooldownOverlayEnabled(),
                COMMENT_ITEM_COOLDOWN_OVERLAY, warnings
        );

        String rawDisplayMode = store.getRawString(
                CAT_EFFECT, "displayMode", defaults.getEffectDisplayMode().name(), COMMENT_EFFECT_DISPLAY_MODE
        );
        EffectDisplayMode effectDisplayMode = EffectDisplayMode.parseOrNull(rawDisplayMode);
        if (effectDisplayMode == null) {
            warn(warnings, "Client HUD config " + CAT_EFFECT + ".displayMode value '" + rawDisplayMode
                    + "' is invalid; falling back to " + defaults.getEffectDisplayMode().name() + ".");
            effectDisplayMode = defaults.getEffectDisplayMode();
            store.setString(CAT_EFFECT, "displayMode", effectDisplayMode.name(), COMMENT_EFFECT_DISPLAY_MODE);
        }

        PanelStyle effectPanel = readPanel(store, CAT_EFFECT, defaults.getEffectPanel(), true, warnings);
        PanelStyle cooldownPanel = readPanel(store, CAT_COOLDOWN, defaults.getCooldownPanel(), false, warnings);

        store.saveIfChanged();
        return new ClientHudSettings(
                hudEnabled,
                keepPanelsOnScreen,
                itemCooldownOverlayEnabled,
                effectDisplayMode,
                effectPanel,
                cooldownPanel
        );
    }

    public static void write(ConfigStore store, ClientHudSettings settings) {
        ClientHudSettings safe = settings != null ? settings : ClientHudSettings.defaults();
        store.setCategoryComment(CAT_GENERAL, COMMENT_CAT_GENERAL);
        store.setCategoryComment(CAT_EFFECT, COMMENT_CAT_EFFECT);
        store.setCategoryComment(CAT_COOLDOWN, COMMENT_CAT_COOLDOWN);

        store.setBoolean(CAT_GENERAL, "hudEnabled", safe.isHudEnabled(), COMMENT_HUD_ENABLED);
        store.setBoolean(CAT_GENERAL, "keepPanelsOnScreen", safe.isKeepPanelsOnScreen(), COMMENT_KEEP_ON_SCREEN);
        store.setBoolean(CAT_GENERAL, "itemCooldownOverlayEnabled", safe.isItemCooldownOverlayEnabled(), COMMENT_ITEM_COOLDOWN_OVERLAY);

        store.setString(CAT_EFFECT, "displayMode", safe.getEffectDisplayMode().name(), COMMENT_EFFECT_DISPLAY_MODE);
        writePanel(store, CAT_EFFECT, safe.getEffectPanel(), true);
        writePanel(store, CAT_COOLDOWN, safe.getCooldownPanel(), false);
        store.saveAlways();
    }

    public static ClientHudSettings resetToDefaults(ConfigStore store) {
        ClientHudSettings defaults = ClientHudSettings.defaults();
        write(store, defaults);
        return defaults;
    }

    private static PanelStyle readPanel(
            ConfigStore store,
            String category,
            PanelStyle defaults,
            boolean includeSlotCounter,
            WarningSink warnings) {
        boolean enabled = readBoolean(store, category, "enabled", defaults.isEnabled(), COMMENT_ENABLED, warnings);
        boolean showTimers = readBoolean(store, category, "showTimers", defaults.isShowTimers(), COMMENT_SHOW_TIMERS, warnings);
        boolean showSlotCounter = false;
        if (includeSlotCounter) {
            showSlotCounter = readBoolean(
                    store, category, "showSlotCounter", defaults.isShowSlotCounter(), COMMENT_SHOW_SLOT_COUNTER, warnings
            );
        }

        String rawAnchor = store.getRawString(category, "anchor", defaults.getAnchor().name(), COMMENT_ANCHOR);
        HudAnchor anchor = HudAnchor.parseOrNull(rawAnchor);
        if (anchor == null) {
            warn(warnings, "Client HUD config " + category + ".anchor value '" + rawAnchor + "' is invalid; falling back to " + defaults.getAnchor().name() + ".");
            anchor = defaults.getAnchor();
            store.setString(category, "anchor", anchor.name(), COMMENT_ANCHOR);
        }

        int offsetX = readClampedInt(
                store, category, "offsetX", defaults.getOffsetX(),
                PanelStyle.MIN_OFFSET, PanelStyle.MAX_OFFSET, COMMENT_OFFSET_X, warnings
        );
        int offsetY = readClampedInt(
                store, category, "offsetY", defaults.getOffsetY(),
                PanelStyle.MIN_OFFSET, PanelStyle.MAX_OFFSET, COMMENT_OFFSET_Y, warnings
        );
        float panelScale = readClampedFloat(
                store, category, "panelScale", defaults.getPanelScale(),
                PanelStyle.MIN_PANEL_SCALE, PanelStyle.MAX_PANEL_SCALE, COMMENT_PANEL_SCALE, warnings
        );
        int iconSize = readClampedInt(
                store, category, "iconSize", defaults.getIconSize(),
                PanelStyle.MIN_ICON_SIZE, PanelStyle.MAX_ICON_SIZE, COMMENT_ICON_SIZE, warnings
        );
        float timerTextScale = readClampedFloat(
                store, category, "timerTextScale", defaults.getTimerTextScale(),
                PanelStyle.MIN_TIMER_TEXT_SCALE, PanelStyle.MAX_TIMER_TEXT_SCALE, COMMENT_TIMER_TEXT_SCALE, warnings
        );
        int entrySpacing = readClampedInt(
                store, category, "entrySpacing", defaults.getEntrySpacing(),
                PanelStyle.MIN_ENTRY_SPACING, PanelStyle.MAX_ENTRY_SPACING, COMMENT_ENTRY_SPACING, warnings
        );

        String rawLayout = store.getRawString(category, "layout", defaults.getLayout().name(), COMMENT_LAYOUT);
        HudLayoutOrientation layout = HudLayoutOrientation.parseOrNull(rawLayout);
        if (layout == null) {
            warn(warnings, "Client HUD config " + category + ".layout value '" + rawLayout + "' is invalid; falling back to " + defaults.getLayout().name() + ".");
            layout = defaults.getLayout();
            store.setString(category, "layout", layout.name(), COMMENT_LAYOUT);
        }

        String rawGrowth = store.getRawString(category, "growthDirection", defaults.getGrowthDirection().name(), COMMENT_GROWTH);
        HudGrowthDirection parsedGrowth = HudGrowthDirection.parseOrNull(rawGrowth);
        HudGrowthDirection growth;
        if (parsedGrowth == null) {
            growth = defaults.getGrowthDirection().normalizeFor(layout);
            warn(warnings, "Client HUD config " + category + ".growthDirection value '" + rawGrowth + "' is invalid; falling back to " + growth.name() + ".");
            store.setString(category, "growthDirection", growth.name(), COMMENT_GROWTH);
        } else if (!parsedGrowth.isValidFor(layout)) {
            growth = parsedGrowth.normalizeFor(layout);
            warn(warnings, "Client HUD config " + category + ".growthDirection '" + parsedGrowth.name() + "' does not match layout '" + layout.name() + "'; normalizing to " + growth.name() + ".");
            store.setString(category, "growthDirection", growth.name(), COMMENT_GROWTH);
        } else {
            growth = parsedGrowth;
        }

        float backgroundOpacity = readClampedFloat(
                store, category, "backgroundOpacity", defaults.getBackgroundOpacity(),
                PanelStyle.MIN_BACKGROUND_OPACITY, PanelStyle.MAX_BACKGROUND_OPACITY, COMMENT_BG_OPACITY, warnings
        );

        String rawColor = store.getRawString(category, "timerColor", defaults.getTimerColorHex(), COMMENT_TIMER_COLOR);
        HudColorParser.ParseResult parsedColor = HudColorParser.parseOrFallback(rawColor, defaults.getTimerColorHex());
        if (!parsedColor.isValid()) {
            warn(warnings, "Client HUD config " + category + ".timerColor value '" + rawColor + "' is not valid #RRGGBB hex; falling back to " + parsedColor.getCanonicalHex() + ".");
            store.setString(category, "timerColor", parsedColor.getCanonicalHex(), COMMENT_TIMER_COLOR);
        }

        return new PanelStyle(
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
                growth,
                backgroundOpacity,
                parsedColor.getCanonicalHex(),
                defaults.getTimerColorHex()
        );
    }

    private static void writePanel(ConfigStore store, String category, PanelStyle style, boolean includeSlotCounter) {
        store.setBoolean(category, "enabled", style.isEnabled(), COMMENT_ENABLED);
        store.setBoolean(category, "showTimers", style.isShowTimers(), COMMENT_SHOW_TIMERS);
        if (includeSlotCounter) {
            store.setBoolean(category, "showSlotCounter", style.isShowSlotCounter(), COMMENT_SHOW_SLOT_COUNTER);
        }
        store.setString(category, "anchor", style.getAnchor().name(), COMMENT_ANCHOR);
        store.setInt(category, "offsetX", style.getOffsetX(), COMMENT_OFFSET_X);
        store.setInt(category, "offsetY", style.getOffsetY(), COMMENT_OFFSET_Y);
        store.setDouble(category, "panelScale", roundTo3(style.getPanelScale()), COMMENT_PANEL_SCALE);
        store.setInt(category, "iconSize", style.getIconSize(), COMMENT_ICON_SIZE);
        store.setDouble(category, "timerTextScale", roundTo3(style.getTimerTextScale()), COMMENT_TIMER_TEXT_SCALE);
        store.setInt(category, "entrySpacing", style.getEntrySpacing(), COMMENT_ENTRY_SPACING);
        store.setString(category, "layout", style.getLayout().name(), COMMENT_LAYOUT);
        store.setString(category, "growthDirection", style.getGrowthDirection().name(), COMMENT_GROWTH);
        store.setDouble(category, "backgroundOpacity", roundTo3(style.getBackgroundOpacity()), COMMENT_BG_OPACITY);
        store.setString(category, "timerColor", style.getTimerColorHex(), COMMENT_TIMER_COLOR);
    }

    private static boolean readBoolean(
            ConfigStore store,
            String category,
            String key,
            boolean defaultValue,
            String comment,
            WarningSink warnings) {
        String raw = store.getRawBoolean(category, key, defaultValue, comment);
        if (raw != null) {
            String trimmed = raw.trim().toLowerCase(Locale.ROOT);
            if ("true".equals(trimmed)) {
                return true;
            }
            if ("false".equals(trimmed)) {
                return false;
            }
        }
        warn(warnings, "Client HUD config " + category + "." + key + " value '" + raw + "' is not a valid boolean; falling back to default " + defaultValue + ".");
        store.setBoolean(category, key, defaultValue, comment);
        return defaultValue;
    }

    private static int readClampedInt(
            ConfigStore store,
            String category,
            String key,
            int defaultValue,
            int min,
            int max,
            String comment,
            WarningSink warnings) {
        String raw = store.getRawInt(category, key, defaultValue, comment);
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < min || parsed > max) {
                int clamped = Math.max(min, Math.min(max, parsed));
                warn(warnings, "Client HUD config " + category + "." + key + " value " + parsed + " is outside [" + min + ", " + max + "]; clamping to " + clamped + ".");
                store.setInt(category, key, clamped, comment);
                return clamped;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            warn(warnings, "Client HUD config " + category + "." + key + " value '" + raw + "' is not a valid integer; falling back to default " + defaultValue + ".");
            store.setInt(category, key, defaultValue, comment);
            return defaultValue;
        }
    }

    private static float readClampedFloat(
            ConfigStore store,
            String category,
            String key,
            float defaultValue,
            float min,
            float max,
            String comment,
            WarningSink warnings) {
        String raw = store.getRawDouble(category, key, roundTo3(defaultValue), comment);
        try {
            double parsed = Double.parseDouble(raw.trim());
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                warn(warnings, "Client HUD config " + category + "." + key + " value '" + raw + "' is not finite; falling back to default " + formatDecimal(defaultValue) + ".");
                store.setDouble(category, key, roundTo3(defaultValue), comment);
                return defaultValue;
            }
            if (parsed < min || parsed > max) {
                float clamped = (float) Math.max(min, Math.min(max, parsed));
                warn(warnings, "Client HUD config " + category + "." + key + " value " + raw + " is outside [" + min + ", " + max + "]; clamping to " + formatDecimal(clamped) + ".");
                store.setDouble(category, key, roundTo3(clamped), comment);
                return clamped;
            }
            return (float) parsed;
        } catch (NumberFormatException ex) {
            warn(warnings, "Client HUD config " + category + "." + key + " value '" + raw + "' is not a valid number; falling back to default " + formatDecimal(defaultValue) + ".");
            store.setDouble(category, key, roundTo3(defaultValue), comment);
            return defaultValue;
        }
    }

    private static double roundTo3(float value) {
        return Math.round(value * 1000.0D) / 1000.0D;
    }

    private static String formatDecimal(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void warn(WarningSink sink, String message) {
        if (sink != null) {
            sink.warn(message);
        }
    }
}
