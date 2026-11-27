package com.mahghuuuls.onlysomanypotions.client.layout;

/**
 * Pure-Java policy computing the per-ItemStack cooldown sweep overlay fraction in [0.0, 1.0].
 * Distinguishes effect-bearing drinkable potions, effectless water/base bottles,
 * splash/lingering healing potions, and configured mana consumables.
 */
public final class ItemCooldownOverlayPolicy {
    private ItemCooldownOverlayPolicy() {
    }

    public static float computeOverlayFraction(
            boolean overlayEnabled,
            boolean isSupportedDrinkablePotion,
            boolean isSplashOrLingeringPotion,
            boolean hasInstantHealth,
            boolean isConfiguredManaItem,
            float drinkingFraction,
            float healingFraction,
            float manaFraction) {
        if (!overlayEnabled) {
            return 0.0F;
        }
        float drink = clampFraction(drinkingFraction);
        float heal = clampFraction(healingFraction);
        float mana = clampFraction(manaFraction);

        float result = 0.0F;
        if (isSupportedDrinkablePotion) {
            result = Math.max(result, drink);
            if (hasInstantHealth) {
                result = Math.max(result, heal);
            }
            if (isConfiguredManaItem) {
                result = Math.max(result, mana);
            }
        } else if (isSplashOrLingeringPotion) {
            if (hasInstantHealth) {
                result = Math.max(result, heal);
            }
            if (isConfiguredManaItem) {
                result = Math.max(result, mana);
            }
        } else if (isConfiguredManaItem) {
            result = Math.max(result, mana);
        }
        return result;
    }

    private static float clampFraction(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value <= 0.0F) {
            return 0.0F;
        }
        return Math.min(1.0F, value);
    }
}
