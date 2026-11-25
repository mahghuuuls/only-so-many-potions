package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side mirror of the player's last server restriction sync.
 * Tracks unpaused client ticks for potion contributions and wall-clock nanos for cooldowns.
 */
@SideOnly(Side.CLIENT)
public final class ClientRestrictionState {
    private static final ClientRestrictionState INSTANCE = new ClientRestrictionState();

    private SyncSnapshot latestSnapshot;
    private long syncedAtNanos;
    private int elapsedClientTicks;

    public ClientRestrictionState() {
    }

    public static ClientRestrictionState getInstance() {
        return INSTANCE;
    }

    public synchronized void applySync(SyncSnapshot snapshot) {
        applySync(snapshot, System.nanoTime());
    }

    public synchronized void applySync(SyncSnapshot snapshot, long nowNanos) {
        this.latestSnapshot = snapshot;
        this.syncedAtNanos = nowNanos;
        this.elapsedClientTicks = 0;
    }

    /**
     * Advances local tick-based potion contribution countdowns on unpaused client ticks.
     */
    public synchronized void onClientTick() {
        if (latestSnapshot != null && elapsedClientTicks < Integer.MAX_VALUE) {
            elapsedClientTicks++;
        }
    }

    public synchronized void clear() {
        this.latestSnapshot = null;
        this.syncedAtNanos = 0L;
        this.elapsedClientTicks = 0;
    }

    public synchronized boolean isSynced() {
        return latestSnapshot != null;
    }

    public synchronized HudRenderData toRenderData() {
        return toRenderData(System.nanoTime());
    }

    public synchronized HudRenderData toRenderData(long nowNanos) {
        if (latestSnapshot == null) {
            return HudRenderData.emptyUnsynced();
        }
        long elapsedMs = Math.max(0L, (nowNanos - syncedAtNanos) / 1_000_000L);

        List<HudRenderData.EffectEntry> activeEffects = new ArrayList<>();
        for (SyncSnapshot.ContributionView view : latestSnapshot.getContributions()) {
            int remainingTicks = view.getRemainingTicks() - elapsedClientTicks;
            if (remainingTicks > 0) {
                activeEffects.add(new HudRenderData.EffectEntry(view.getEffectId(), remainingTicks));
            }
        }

        List<HudRenderData.CooldownEntry> activeCooldowns = new ArrayList<>(3);
        addIfActive(activeCooldowns, HudRenderData.CooldownKind.DRINKING, latestSnapshot.getDrinkingRemainingMs() - elapsedMs);
        addIfActive(activeCooldowns, HudRenderData.CooldownKind.HEALING, latestSnapshot.getHealingRemainingMs() - elapsedMs);
        addIfActive(activeCooldowns, HudRenderData.CooldownKind.MANA, latestSnapshot.getManaRemainingMs() - elapsedMs);

        return new HudRenderData(
                true,
                false,
                latestSnapshot.isCapEnabled(),
                latestSnapshot.getMaxCountedEffects(),
                activeEffects,
                activeCooldowns
        );
    }

    private static void addIfActive(
            List<HudRenderData.CooldownEntry> target,
            HudRenderData.CooldownKind kind,
            long remainingMs) {
        if (remainingMs > 0L) {
            target.add(new HudRenderData.CooldownEntry(kind, remainingMs));
        }
    }
}
