package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import com.mahghuuuls.onlysomanypotions.client.layout.ClientHudConfigCodec;
import com.mahghuuuls.onlysomanypotions.client.layout.ClientHudSettings;
import java.io.File;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-only configuration manager for config/onlysomanypotions/client-hud.cfg.
 */
@SideOnly(Side.CLIENT)
public final class ClientHudConfig {
    private static Configuration configuration;
    private static ClientHudSettings current = ClientHudSettings.defaults();

    private ClientHudConfig() {
    }

    public static void init(File configDir) {
        File modDir = new File(configDir, "onlysomanypotions");
        if (!modDir.exists()) {
            modDir.mkdirs();
        }
        File configFile = new File(modDir, "client-hud.cfg");
        configuration = new Configuration(configFile);
        reload();
    }

    public static void reload() {
        if (configuration == null) {
            return;
        }
        configuration.load();
        current = ClientHudConfigCodec.read(
                new ForgeConfigStore(configuration),
                new ClientHudConfigCodec.WarningSink() {
                    @Override
                    public void warn(String message) {
                        OnlySoManyPotionsMod.LOGGER.warn(message);
                    }
                }
        );
    }

    public static ClientHudSettings get() {
        return current;
    }

    /**
     * Persists updated client HUD settings to client-hud.cfg only and refreshes the cached snapshot.
     */
    public static void save(ClientHudSettings updated) {
        ClientHudSettings safe = updated != null ? updated : ClientHudSettings.defaults();
        current = safe;
        if (configuration != null) {
            ClientHudConfigCodec.write(new ForgeConfigStore(configuration), safe);
        }
    }

    /**
     * Restores all client HUD settings to shipped defaults without touching gameplay.cfg.
     */
    public static ClientHudSettings resetToDefaults() {
        ClientHudSettings defaults = ClientHudSettings.defaults();
        current = defaults;
        if (configuration != null) {
            ClientHudConfigCodec.resetToDefaults(new ForgeConfigStore(configuration));
        }
        return defaults;
    }

    private static final class ForgeConfigStore implements ClientHudConfigCodec.ConfigStore {
        private final Configuration cfg;

        private ForgeConfigStore(Configuration cfg) {
            this.cfg = cfg;
        }

        @Override
        public void setCategoryComment(String category, String comment) {
            cfg.setCategoryComment(category, comment);
        }

        @Override
        public String getRawBoolean(String category, String key, boolean defaultValue, String comment) {
            Property prop = cfg.get(category, key, Boolean.toString(defaultValue), comment, Property.Type.BOOLEAN);
            return prop.getString();
        }

        @Override
        public String getRawInt(String category, String key, int defaultValue, String comment) {
            // Preserve raw string via Property.Type overload so invalid numeric entries trigger explicit warnings.
            Property prop = cfg.get(category, key, Integer.toString(defaultValue), comment, Property.Type.INTEGER);
            return prop.getString();
        }

        @Override
        public String getRawDouble(String category, String key, double defaultValue, String comment) {
            Property prop = cfg.get(category, key, Double.toString(defaultValue), comment, Property.Type.DOUBLE);
            return prop.getString();
        }

        @Override
        public String getRawString(String category, String key, String defaultValue, String comment) {
            Property prop = cfg.get(category, key, defaultValue, comment, Property.Type.STRING);
            return prop.getString();
        }

        @Override
        public void setBoolean(String category, String key, boolean value, String comment) {
            Property prop = cfg.get(category, key, Boolean.toString(value), comment, Property.Type.BOOLEAN);
            prop.set(value);
        }

        @Override
        public void setInt(String category, String key, int value, String comment) {
            Property prop = cfg.get(category, key, Integer.toString(value), comment, Property.Type.INTEGER);
            prop.set(value);
        }

        @Override
        public void setDouble(String category, String key, double value, String comment) {
            Property prop = cfg.get(category, key, Double.toString(value), comment, Property.Type.DOUBLE);
            prop.set(value);
        }

        @Override
        public void setString(String category, String key, String value, String comment) {
            Property prop = cfg.get(category, key, value, comment, Property.Type.STRING);
            prop.set(value);
        }

        @Override
        public void saveIfChanged() {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }

        @Override
        public void saveAlways() {
            cfg.save();
        }
    }
}
