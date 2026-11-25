package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Immutable data snapshot consumed by the HUD renderer for either live state or sample preview.
 */
public final class HudRenderData {
    public enum CooldownKind {
        DRINKING,
        HEALING,
        MANA
    }

    public static final class EffectEntry {
        private final String effectId;
        private final int remainingTicks;
        private final String formattedTimer;

        public EffectEntry(String effectId, int remainingTicks) {
            this.effectId = effectId;
            this.remainingTicks = Math.max(0, remainingTicks);
            this.formattedTimer = formatTicks(this.remainingTicks);
        }

        public String getEffectId() {
            return effectId;
        }

        public int getRemainingTicks() {
            return remainingTicks;
        }

        public String getFormattedTimer() {
            return formattedTimer;
        }
    }

    public static final class CooldownEntry {
        private final CooldownKind kind;
        private final long remainingMs;
        private final String formattedTimer;

        public CooldownEntry(CooldownKind kind, long remainingMs) {
            this.kind = kind;
            this.remainingMs = Math.max(0L, remainingMs);
            this.formattedTimer = formatCooldownMs(this.remainingMs);
        }

        public CooldownKind getKind() {
            return kind;
        }

        public long getRemainingMs() {
            return remainingMs;
        }

        public String getFormattedTimer() {
            return formattedTimer;
        }
    }

    private final boolean synced;
    private final boolean preview;
    private final boolean capEnabled;
    private final int maxCountedEffects;
    private final List<EffectEntry> effects;
    private final List<CooldownEntry> cooldowns;

    public HudRenderData(
            boolean synced,
            boolean preview,
            boolean capEnabled,
            int maxCountedEffects,
            List<EffectEntry> effects,
            List<CooldownEntry> cooldowns) {
        this.synced = synced;
        this.preview = preview;
        this.capEnabled = capEnabled;
        this.maxCountedEffects = Math.max(0, maxCountedEffects);
        this.effects = Collections.unmodifiableList(new ArrayList<>(effects));
        this.cooldowns = Collections.unmodifiableList(new ArrayList<>(cooldowns));
    }

    public static HudRenderData emptyUnsynced() {
        return new HudRenderData(
                false,
                false,
                false,
                0,
                Collections.<EffectEntry>emptyList(),
                Collections.<CooldownEntry>emptyList()
        );
    }

    public boolean isSynced() {
        return synced;
    }

    public boolean isPreview() {
        return preview;
    }

    public boolean isCapEnabled() {
        return capEnabled;
    }

    public int getMaxCountedEffects() {
        return maxCountedEffects;
    }

    public List<EffectEntry> getEffects() {
        return effects;
    }

    public List<CooldownEntry> getCooldowns() {
        return cooldowns;
    }

    public static String formatTicks(int ticks) {
        if (ticks <= 0) {
            return "0:00";
        }
        int totalSeconds = (ticks + 19) / 20;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    public static String formatCooldownMs(long ms) {
        if (ms <= 0L) {
            return "0s";
        }
        long totalSeconds = (ms + 999L) / 1000L;
        if (totalSeconds < 60L) {
            return totalSeconds + "s";
        }
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }
}
