package com.mahghuuuls.onlysomanypotions.state;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Owns a player's three independent wall-clock cooldowns (drinking, healing, mana).
 */
public final class CooldownState {
    private final EnumMap<CooldownType, CooldownEntry> entries = new EnumMap<>(CooldownType.class);

    public boolean isActive(CooldownType type, long nowEpochMs) {
        return getRemainingMs(type, nowEpochMs) > 0L;
    }

    public long getRemainingMs(CooldownType type, long nowEpochMs) {
        CooldownEntry entry = entries.get(type);
        if (entry == null) {
            return 0L;
        }
        long remaining = entry.getRemainingMs(nowEpochMs);
        if (remaining <= 0L) {
            entries.remove(type);
            return 0L;
        }
        return remaining;
    }

    public long getOriginalDurationMs(CooldownType type, long nowEpochMs) {
        if (getRemainingMs(type, nowEpochMs) <= 0L) {
            return 0L;
        }
        CooldownEntry entry = entries.get(type);
        return entry != null ? entry.getOriginalDurationMs() : 0L;
    }

    /**
     * Starts a cooldown when durationSeconds > 0. Returns true if state changed.
     */
    public boolean startCooldown(CooldownType type, int durationSeconds, long nowEpochMs) {
        if (type == null || durationSeconds <= 0) {
            return false;
        }
        long durationMs = CooldownEntry.clampDuration(durationSeconds * 1000L);
        entries.put(type, new CooldownEntry(nowEpochMs + durationMs, durationMs));
        return true;
    }

    public void setEntry(CooldownType type, CooldownEntry entry, long nowEpochMs) {
        if (type == null) {
            return;
        }
        if (entry == null || !entry.isActive(nowEpochMs)) {
            entries.remove(type);
            return;
        }
        long clampedRemaining = entry.getRemainingMs(nowEpochMs);
        long clampedDuration = entry.getOriginalDurationMs();
        entries.put(type, new CooldownEntry(nowEpochMs + clampedRemaining, clampedDuration));
    }

    public CooldownEntry getEntry(CooldownType type) {
        return entries.get(type);
    }

    public Map<CooldownType, CooldownEntry> getEntriesView() {
        return Collections.unmodifiableMap(entries);
    }

    public boolean clear(CooldownType type) {
        return entries.remove(type) != null;
    }

    public boolean clearAll() {
        if (entries.isEmpty()) {
            return false;
        }
        entries.clear();
        return true;
    }

    public boolean pruneExpired(long nowEpochMs) {
        boolean removed = false;
        for (CooldownType type : CooldownType.values()) {
            CooldownEntry entry = entries.get(type);
            if (entry != null && !entry.isActive(nowEpochMs)) {
                entries.remove(type);
                removed = true;
            }
        }
        return removed;
    }
}
