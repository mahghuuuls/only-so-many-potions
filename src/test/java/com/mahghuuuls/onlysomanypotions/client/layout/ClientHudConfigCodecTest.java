package com.mahghuuuls.onlysomanypotions.client.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Pure-Java unit tests for ClientHudConfigCodec schema defaults, clamping, validation, and comment preservation.
 */
class ClientHudConfigCodecTest {
    private static final class MapConfigStore implements ClientHudConfigCodec.ConfigStore {
        final Map<String, String> values = new LinkedHashMap<>();
        final Map<String, String> comments = new LinkedHashMap<>();
        boolean dirty = false;

        private String k(String cat, String key) {
            return cat + "." + key;
        }

        @Override
        public void setCategoryComment(String category, String comment) {
            comments.put(category, comment);
        }

        @Override
        public String getRawBoolean(String category, String key, boolean defaultValue, String comment) {
            return getRawString(category, key, Boolean.toString(defaultValue), comment);
        }

        @Override
        public String getRawInt(String category, String key, int defaultValue, String comment) {
            return getRawString(category, key, Integer.toString(defaultValue), comment);
        }

        @Override
        public String getRawDouble(String category, String key, double defaultValue, String comment) {
            return getRawString(category, key, Double.toString(defaultValue), comment);
        }

        @Override
        public String getRawString(String category, String key, String defaultValue, String comment) {
            String fullKey = k(category, key);
            comments.put(fullKey, comment);
            if (!values.containsKey(fullKey)) {
                values.put(fullKey, defaultValue);
                dirty = true;
                return defaultValue;
            }
            return values.get(fullKey);
        }

        @Override
        public void setBoolean(String category, String key, boolean value, String comment) {
            setString(category, key, Boolean.toString(value), comment);
        }

        @Override
        public void setInt(String category, String key, int value, String comment) {
            setString(category, key, Integer.toString(value), comment);
        }

        @Override
        public void setDouble(String category, String key, double value, String comment) {
            setString(category, key, Double.toString(value), comment);
        }

        @Override
        public void setString(String category, String key, String value, String comment) {
            values.put(k(category, key), value);
            comments.put(k(category, key), comment);
            dirty = true;
        }

        @Override
        public void saveIfChanged() {
            dirty = false;
        }

        @Override
        public void saveAlways() {
            dirty = false;
        }
    }

    @Test
    void freshStorePopulatesExactDocumentedDefaults() {
        MapConfigStore store = new MapConfigStore();
        List<String> warnings = new ArrayList<>();

        ClientHudSettings settings = ClientHudConfigCodec.read(store, warnings::add);

        assertTrue(warnings.isEmpty(), "Expected no warnings on clean defaults");
        assertEquals(ClientHudSettings.defaults(), settings);
        assertTrue(settings.isHudEnabled());
        assertTrue(settings.isKeepPanelsOnScreen());
        assertTrue(settings.isItemCooldownOverlayEnabled());
        assertEquals(EffectDisplayMode.AUTO, settings.getEffectDisplayMode());

        PanelStyle effect = settings.getEffectPanel();
        assertTrue(effect.isEnabled());
        assertEquals(HudAnchor.BOTTOM_LEFT, effect.getAnchor());
        assertEquals(8, effect.getOffsetX());
        assertEquals(-48, effect.getOffsetY());
        assertEquals(1.0F, effect.getPanelScale());
        assertEquals(16, effect.getIconSize());
        assertEquals(1.0F, effect.getTimerTextScale());
        assertEquals(4, effect.getEntrySpacing());
        assertEquals(HudLayoutOrientation.HORIZONTAL, effect.getLayout());
        assertEquals(HudGrowthDirection.RIGHT, effect.getGrowthDirection());
        assertEquals(0.5F, effect.getBackgroundOpacity());
        assertEquals("#FFFFFF", effect.getTimerColorHex());

        PanelStyle cooldown = settings.getCooldownPanel();
        assertFalse(cooldown.isEnabled(), "Cooldown Panel must default to false now that item-slot sweeps are primary");
        assertEquals(HudAnchor.BOTTOM_RIGHT, cooldown.getAnchor());
        assertEquals(-8, cooldown.getOffsetX());
        assertEquals(-48, cooldown.getOffsetY());
        assertEquals(HudLayoutOrientation.HORIZONTAL, cooldown.getLayout());
        assertEquals(HudGrowthDirection.LEFT, cooldown.getGrowthDirection());
        assertEquals("#FFD166", cooldown.getTimerColorHex());
        assertFalse(cooldown.isShowSlotCounter());
    }

    @Test
    void clampsOutOfRangeValuesWarnsAndPreservesFullCommentsOnRepair() {
        MapConfigStore store = new MapConfigStore();
        store.values.put("general.hudEnabled", "invalid_bool");
        store.values.put("general.itemCooldownOverlayEnabled", "maybe");
        store.values.put("effect.displayMode", "ULTRA_WIDE");
        store.values.put("effect.anchor", "BOGUS_ANCHOR");
        store.values.put("effect.offsetX", "99999");
        store.values.put("effect.offsetY", "-99999");
        store.values.put("effect.panelScale", "9.5");
        store.values.put("effect.iconSize", "2");
        store.values.put("effect.timerTextScale", "notanumber");
        store.values.put("effect.entrySpacing", "99");
        store.values.put("effect.layout", "HORIZONTAL");
        store.values.put("effect.growthDirection", "UP");
        store.values.put("effect.backgroundOpacity", "-0.4");
        store.values.put("effect.timerColor", "not-a-hex");

        store.values.put("cooldown.timerColor", "#123");
        store.values.put("cooldown.layout", "SIDEWAYS");
        store.values.put("cooldown.growthDirection", "DIAGONAL");

        List<String> warnings = new ArrayList<>();
        ClientHudSettings settings = ClientHudConfigCodec.read(store, warnings::add);

        assertEquals(16, warnings.size(), "Expected one warning per malformed/out-of-range key, got: " + warnings);

        PanelStyle effect = settings.getEffectPanel();
        assertTrue(settings.isHudEnabled());
        assertTrue(settings.isItemCooldownOverlayEnabled());
        assertEquals(EffectDisplayMode.AUTO, settings.getEffectDisplayMode());
        assertEquals(HudAnchor.BOTTOM_LEFT, effect.getAnchor());
        assertEquals(PanelStyle.MAX_OFFSET, effect.getOffsetX());
        assertEquals(PanelStyle.MIN_OFFSET, effect.getOffsetY());
        assertEquals(PanelStyle.MAX_PANEL_SCALE, effect.getPanelScale());
        assertEquals(PanelStyle.MIN_ICON_SIZE, effect.getIconSize());
        assertEquals(1.0F, effect.getTimerTextScale());
        assertEquals(PanelStyle.MAX_ENTRY_SPACING, effect.getEntrySpacing());
        assertEquals(HudGrowthDirection.LEFT, effect.getGrowthDirection());
        assertEquals(0.0F, effect.getBackgroundOpacity());
        assertEquals("#FFFFFF", effect.getTimerColorHex());

        PanelStyle cooldown = settings.getCooldownPanel();
        assertEquals("#FFD166", cooldown.getTimerColorHex());
        assertEquals(HudLayoutOrientation.HORIZONTAL, cooldown.getLayout());
        assertEquals(HudGrowthDirection.LEFT, cooldown.getGrowthDirection());

        // Full descriptive comments must remain intact after fallback repair.
        assertTrue(store.comments.get("effect.anchor").contains("BOTTOM_RIGHT"));
        assertTrue(store.comments.get("cooldown.layout").contains("HORIZONTAL or VERTICAL"));
        assertTrue(store.comments.get("effect.growthDirection").contains("LEFT/RIGHT"));
    }

    @Test
    void writeAndResetToDefaultsRoundTripIndependentPanelSettings() {
        MapConfigStore store = new MapConfigStore();
        PanelStyle customEffect = new PanelStyle(
                false, false, false, HudAnchor.TOP_RIGHT, -20, 14,
                2.5F, 32, 1.5F, 10, HudLayoutOrientation.VERTICAL, HudGrowthDirection.DOWN,
                0.8F, "#00FFAA", "#FFFFFF"
        );
        PanelStyle customCooldown = new PanelStyle(
                true, false, false, HudAnchor.TOP_LEFT, 15, 22,
                1.25F, 24, 0.75F, 6, HudLayoutOrientation.VERTICAL, HudGrowthDirection.UP,
                0.2F, "#FF5500", "#FFD166"
        );
        ClientHudSettings custom = new ClientHudSettings(
                false,
                false,
                false,
                EffectDisplayMode.COMPACT,
                customEffect,
                customCooldown
        );

        ClientHudConfigCodec.write(store, custom);
        List<String> readWarnings = new ArrayList<>();
        assertEquals(custom, ClientHudConfigCodec.read(store, readWarnings::add));
        assertTrue(readWarnings.isEmpty());

        ClientHudSettings reset = ClientHudConfigCodec.resetToDefaults(store);
        assertEquals(ClientHudSettings.defaults(), reset);
        assertEquals(ClientHudSettings.defaults(), ClientHudConfigCodec.read(store, readWarnings::add));
    }
}
