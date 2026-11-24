package com.mahghuuuls.onlysomanypotions.diagnostic;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;

/**
 * Emits structured server transition logs only when diagnosticMode is enabled.
 */
public final class DiagnosticLogger {
    private DiagnosticLogger() {
    }

    public static boolean isEnabled() {
        return GameplayConfig.get().isDiagnosticMode();
    }

    public static void logTransition(String playerName, String eventType, String detail) {
        logTransition(isEnabled(), playerName, eventType, detail);
    }

    public static void logTransition(boolean enabled, String playerName, String eventType, String detail) {
        if (!enabled) {
            return;
        }
        OnlySoManyPotionsMod.LOGGER.info("[DIAG] player={} event={} {}", playerName, eventType, detail);
    }

    public static void logWarning(String playerName, String eventType, String detail) {
        logWarning(isEnabled(), playerName, eventType, detail);
    }

    public static void logWarning(boolean enabled, String playerName, String eventType, String detail) {
        if (!enabled) {
            return;
        }
        OnlySoManyPotionsMod.LOGGER.warn("[DIAG] player={} event={} {}", playerName, eventType, detail);
    }
}
