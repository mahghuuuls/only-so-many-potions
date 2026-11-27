package com.mahghuuuls.onlysomanypotions.config;

import com.mahghuuuls.onlysomanypotions.policy.EffectClassificationPolicy;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * Immutable validated snapshot of authoritative server gameplay settings.
 */
public final class GameplaySettings {
    public static final int DEFAULT_MAX_COUNTED_EFFECTS = 2;
    public static final int MIN_COUNTED_EFFECTS = 1;
    public static final int MAX_COUNTED_EFFECTS = 64;
    public static final int DEFAULT_DRINKING_COOLDOWN_SECONDS = 0;
    public static final int DEFAULT_COOLDOWN_SECONDS = 30;
    public static final int MAX_COOLDOWN_SECONDS = 3600;
    public static final String[] DEFAULT_MANA_CONSUMABLES = new String[] {
            "ebwizardry:small_mana_flask",
            "ebwizardry:medium_mana_flask",
            "ebwizardry:large_mana_flask"
    };

    public static boolean isDefaultManaConsumable(@Nullable String itemId) {
        if (itemId == null) {
            return false;
        }
        String normalized = itemId.toLowerCase(Locale.ROOT);
        for (String def : DEFAULT_MANA_CONSUMABLES) {
            if (def.equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private final boolean effectCapEnabled;
    private final int maxCountedEffects;
    private final int drinkingCooldownSeconds;
    private final int healingCooldownSeconds;
    private final int manaCooldownSeconds;
    private final Set<String> rawIncludedEffects;
    private final Set<String> rawExcludedEffects;
    private final EffectClassificationPolicy classificationPolicy;
    private final boolean wizardryManaIntegration;
    private final Set<String> supportedManaConsumables;
    private final boolean diagnosticMode;

    public GameplaySettings(
            boolean effectCapEnabled,
            int maxCountedEffects,
            int drinkingCooldownSeconds,
            int healingCooldownSeconds,
            int manaCooldownSeconds,
            Set<String> includedEffects,
            Set<String> excludedEffects,
            boolean wizardryManaIntegration,
            Set<String> supportedManaConsumables,
            boolean diagnosticMode) {
        this.effectCapEnabled = effectCapEnabled;
        this.maxCountedEffects = clamp(maxCountedEffects, MIN_COUNTED_EFFECTS, MAX_COUNTED_EFFECTS);
        this.drinkingCooldownSeconds = clamp(drinkingCooldownSeconds, 0, MAX_COOLDOWN_SECONDS);
        this.healingCooldownSeconds = clamp(healingCooldownSeconds, 0, MAX_COOLDOWN_SECONDS);
        this.manaCooldownSeconds = clamp(manaCooldownSeconds, 0, MAX_COOLDOWN_SECONDS);
        this.rawIncludedEffects = Collections.unmodifiableSet(new LinkedHashSet<>(includedEffects));
        this.rawExcludedEffects = Collections.unmodifiableSet(new LinkedHashSet<>(excludedEffects));
        this.classificationPolicy = new EffectClassificationPolicy(this.rawIncludedEffects, this.rawExcludedEffects);
        this.wizardryManaIntegration = wizardryManaIntegration;
        this.supportedManaConsumables = Collections.unmodifiableSet(new LinkedHashSet<>(supportedManaConsumables));
        this.diagnosticMode = diagnosticMode;
    }

    public static GameplaySettings defaults() {
        return new GameplaySettings(
                true,
                DEFAULT_MAX_COUNTED_EFFECTS,
                DEFAULT_DRINKING_COOLDOWN_SECONDS,
                DEFAULT_COOLDOWN_SECONDS,
                DEFAULT_COOLDOWN_SECONDS,
                Collections.<String>emptySet(),
                Collections.<String>emptySet(),
                true,
                new LinkedHashSet<>(Arrays.asList(DEFAULT_MANA_CONSUMABLES)),
                false
        );
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public boolean isEffectCapEnabled() {
        return effectCapEnabled;
    }

    public int getMaxCountedEffects() {
        return maxCountedEffects;
    }

    public int getDrinkingCooldownSeconds() {
        return drinkingCooldownSeconds;
    }

    public int getHealingCooldownSeconds() {
        return healingCooldownSeconds;
    }

    public int getManaCooldownSeconds() {
        return manaCooldownSeconds;
    }

    public Set<String> getRawIncludedEffects() {
        return rawIncludedEffects;
    }

    public Set<String> getRawExcludedEffects() {
        return rawExcludedEffects;
    }

    public EffectClassificationPolicy getClassificationPolicy() {
        return classificationPolicy;
    }

    public boolean isWizardryManaIntegration() {
        return wizardryManaIntegration;
    }

    public Set<String> getSupportedManaConsumables() {
        return supportedManaConsumables;
    }

    public boolean isDiagnosticMode() {
        return diagnosticMode;
    }
}
