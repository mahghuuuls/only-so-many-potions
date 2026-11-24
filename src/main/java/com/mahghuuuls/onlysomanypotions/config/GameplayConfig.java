package com.mahghuuuls.onlysomanypotions.config;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import java.io.File;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Loads and validates authoritative server gameplay configuration from config/onlysomanypotions/gameplay.cfg.
 */
public final class GameplayConfig {
    private static final String CAT_CAP = "effect_cap";
    private static final String CAT_COOLDOWNS = "cooldowns";
    private static final String CAT_INTEGRATIONS = "integrations";
    private static final String CAT_DIAGNOSTICS = "diagnostics";

    private static Configuration configuration;
    private static GameplaySettings current = GameplaySettings.defaults();

    private GameplayConfig() {
    }

    public static void init(File configDir) {
        File modDir = new File(configDir, "onlysomanypotions");
        if (!modDir.exists()) {
            modDir.mkdirs();
        }
        File configFile = new File(modDir, "gameplay.cfg");
        configuration = new Configuration(configFile);
        reload();
    }

    public static void reload() {
        if (configuration == null) {
            return;
        }
        configuration.load();
        configuration.setCategoryComment(CAT_CAP, "Source-specific potion slot cap settings. Changes take effect after restart.");
        configuration.setCategoryComment(CAT_COOLDOWNS, "Independent wall-clock cooldown durations. Changes take effect after restart.");
        configuration.setCategoryComment(CAT_INTEGRATIONS, "Optional mod integration settings. Changes take effect after restart.");
        configuration.setCategoryComment(CAT_DIAGNOSTICS, "Structured server diagnostic logging settings. Changes take effect after restart.");

        boolean effectCapEnabled = configuration.getBoolean(
                "effectCapEnabled",
                CAT_CAP,
                true,
                "Enable the source-specific cap on counted potion buffs. Does not affect non-potion sources."
        );
        int maxCountedEffects = readClampedInt(
                CAT_CAP,
                "maxCountedEffects",
                GameplaySettings.DEFAULT_MAX_COUNTED_EFFECTS,
                GameplaySettings.MIN_COUNTED_EFFECTS,
                GameplaySettings.MAX_COUNTED_EFFECTS,
                "Maximum simultaneous distinct counted potion effects per player (range 1-64)."
        );
        String[] includedRaw = configuration.getStringList(
                "includedEffects",
                CAT_CAP,
                new String[0],
                "Lasting effect registry IDs (e.g. minecraft:slowness) forced to count when supplied by potions."
        );
        String[] excludedRaw = configuration.getStringList(
                "excludedEffects",
                CAT_CAP,
                new String[0],
                "Lasting effect registry IDs (e.g. minecraft:night_vision) exempt from potion slot counting."
        );

        int drinkingCooldownSeconds = readClampedInt(
                CAT_COOLDOWNS,
                "drinkingCooldownSeconds",
                GameplaySettings.DEFAULT_COOLDOWN_SECONDS,
                0,
                GameplaySettings.MAX_COOLDOWN_SECONDS,
                "Cooldown in seconds after drinking a supported potion (0 disables, max 3600)."
        );
        int healingCooldownSeconds = readClampedInt(
                CAT_COOLDOWNS,
                "healingCooldownSeconds",
                GameplaySettings.DEFAULT_COOLDOWN_SECONDS,
                0,
                GameplaySettings.MAX_COOLDOWN_SECONDS,
                "Recipient cooldown in seconds after receiving potion-sourced Instant Health (0 disables, max 3600)."
        );
        int manaCooldownSeconds = readClampedInt(
                CAT_COOLDOWNS,
                "manaCooldownSeconds",
                GameplaySettings.DEFAULT_COOLDOWN_SECONDS,
                0,
                GameplaySettings.MAX_COOLDOWN_SECONDS,
                "Cooldown in seconds after using a supported mana consumable (0 disables, max 3600)."
        );

        boolean wizardryManaIntegration = configuration.getBoolean(
                "wizardryManaIntegration",
                CAT_INTEGRATIONS,
                true,
                "Apply the mana cooldown to configured mana consumables (Electroblob's Wizardry and JAWMS) when present."
        );
        String[] manaItemsRaw = configuration.getStringList(
                "supportedManaConsumables",
                CAT_INTEGRATIONS,
                GameplaySettings.DEFAULT_MANA_CONSUMABLES,
                "Item registry IDs governed by the shared mana cooldown (e.g. ebwizardry:small_mana_flask)."
        );

        boolean diagnosticMode = configuration.getBoolean(
                "diagnosticMode",
                CAT_DIAGNOSTICS,
                false,
                "Log structured server decision lines on potion/cooldown state transitions. Disabled by default."
        );

        Set<String> included = parseIdSet(includedRaw, "includedEffects");
        Set<String> excluded = parseIdSet(excludedRaw, "excludedEffects");
        Set<String> manaItems = parseIdSet(manaItemsRaw, "supportedManaConsumables");

        current = new GameplaySettings(
                effectCapEnabled,
                maxCountedEffects,
                drinkingCooldownSeconds,
                healingCooldownSeconds,
                manaCooldownSeconds,
                included,
                excluded,
                wizardryManaIntegration,
                manaItems,
                diagnosticMode
        );

        for (String conflict : current.getClassificationPolicy().getConflictingEffects()) {
            OnlySoManyPotionsMod.LOGGER.warn(
                    "Gameplay config conflict: '{}' appears in both includedEffects and excludedEffects; falling back to default classification.",
                    conflict
            );
        }

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    /**
     * Validates configured potion and item IDs once Forge registries are populated.
     */
    public static void validateRegistries() {
        GameplaySettings settings = current;
        validatePotionIds("includedEffects", settings.getRawIncludedEffects(), true);
        validatePotionIds("excludedEffects", settings.getRawExcludedEffects(), false);

        if (settings.isWizardryManaIntegration()) {
            for (String itemId : settings.getSupportedManaConsumables()) {
                ResourceLocation rl = new ResourceLocation(itemId);
                Item item = ForgeRegistries.ITEMS.getValue(rl);
                if (item == null && !isDefaultWizardryFlask(itemId)) {
                    OnlySoManyPotionsMod.LOGGER.warn(
                            "Gameplay config supportedManaConsumables references unknown item ID '{}' (mod absent or typo).",
                            itemId
                    );
                }
            }
        }
    }

    private static boolean isDefaultWizardryFlask(String itemId) {
        for (String def : GameplaySettings.DEFAULT_MANA_CONSUMABLES) {
            if (def.equals(itemId)) {
                return true;
            }
        }
        return false;
    }

    private static void validatePotionIds(String keyName, Set<String> ids, boolean warnInstant) {
        for (String id : ids) {
            ResourceLocation rl = new ResourceLocation(id);
            Potion potion = ForgeRegistries.POTIONS.getValue(rl);
            if (potion == null) {
                OnlySoManyPotionsMod.LOGGER.warn("Gameplay config {} references unknown potion effect ID '{}'.", keyName, id);
            } else if (warnInstant && potion.isInstant()) {
                OnlySoManyPotionsMod.LOGGER.warn(
                        "Gameplay config {} includes instant effect '{}'; instant effects cannot occupy potion slots.",
                        keyName,
                        id
                );
            }
        }
    }

    private static int readClampedInt(String category, String key, int defaultValue, int min, int max, String comment) {
        Property prop = configuration.get(category, key, defaultValue, comment);
        if (!prop.isIntValue()) {
            OnlySoManyPotionsMod.LOGGER.warn(
                    "Gameplay config {}.{} value '{}' is not a valid integer; falling back to default {}.",
                    category,
                    key,
                    prop.getString(),
                    defaultValue
            );
            prop.set(defaultValue);
            return defaultValue;
        }
        int raw = prop.getInt(defaultValue);
        if (raw < min || raw > max) {
            int clamped = Math.max(min, Math.min(max, raw));
            OnlySoManyPotionsMod.LOGGER.warn(
                    "Gameplay config {}.{} value {} is outside [{}, {}]; clamping to {}.",
                    category,
                    key,
                    raw,
                    min,
                    max,
                    clamped
            );
            prop.set(clamped);
            return clamped;
        }
        return raw;
    }

    static Set<String> parseIdSet(String[] rawEntries, String keyName) {
        Set<String> result = new LinkedHashSet<>();
        if (rawEntries == null) {
            return result;
        }
        for (String raw : rawEntries) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim().toLowerCase(Locale.ROOT);
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!isValidResourceLocationSyntax(trimmed)) {
                OnlySoManyPotionsMod.LOGGER.warn(
                        "Gameplay config {} contains malformed registry ID '{}'; ignoring entry.",
                        keyName,
                        raw
                );
                continue;
            }
            result.add(trimmed);
        }
        return result;
    }

    public static boolean isValidResourceLocationSyntax(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        int colon = value.indexOf(':');
        if (colon <= 0 || colon != value.lastIndexOf(':') || colon == value.length() - 1) {
            return false;
        }
        String domain = value.substring(0, colon);
        String path = value.substring(colon + 1);
        for (int i = 0; i < domain.length(); i++) {
            char c = domain.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.')) {
                return false;
            }
        }
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    public static GameplaySettings get() {
        return current;
    }
}
