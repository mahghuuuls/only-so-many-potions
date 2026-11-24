package com.mahghuuuls.onlysomanypotions.state;

/**
 * Immutable wall-clock cooldown entry with bounded clock-jump clamping.
 */
public final class CooldownEntry {
    public static final long MAX_COOLDOWN_MS = 3600L * 1000L;

    private final long expiresAtEpochMs;
    private final long originalDurationMs;

    public CooldownEntry(long expiresAtEpochMs, long originalDurationMs) {
        this.expiresAtEpochMs = expiresAtEpochMs;
        this.originalDurationMs = clampDuration(originalDurationMs);
    }

    public static long clampDuration(long durationMs) {
        if (durationMs <= 0L) {
            return 0L;
        }
        return Math.min(durationMs, MAX_COOLDOWN_MS);
    }

    public long getExpiresAtEpochMs() {
        return expiresAtEpochMs;
    }

    public long getOriginalDurationMs() {
        return originalDurationMs;
    }

    /**
     * Computes remaining milliseconds clamped to [0, min(originalDurationMs, MAX_COOLDOWN_MS)]
     * so backward system-clock jumps never create extended lockouts.
     */
    public long getRemainingMs(long nowEpochMs) {
        if (originalDurationMs <= 0L || expiresAtEpochMs <= nowEpochMs) {
            return 0L;
        }
        long rawRemaining = expiresAtEpochMs - nowEpochMs;
        if (rawRemaining < 0L) {
            return originalDurationMs;
        }
        return Math.min(rawRemaining, originalDurationMs);
    }

    public boolean isActive(long nowEpochMs) {
        return getRemainingMs(nowEpochMs) > 0L;
    }
}
