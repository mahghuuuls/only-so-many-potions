package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.policy.EffectClassificationPolicy;
import com.mahghuuuls.onlysomanypotions.policy.UseBlockEvaluator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side mirror of the player's last server restriction sync.
 * Tracks unpaused client ticks for potion contributions, wall-clock nanos for cooldowns,
 * item-slot cooldown fractions, and local right-click block prediction via UseBlockEvaluator.
 */
@SideOnly(Side.CLIENT)
public final class ClientRestrictionState {
    private static final ClientRestrictionState INSTANCE = new ClientRestrictionState();

    private SyncSnapshot latestSnapshot;
    private EffectClassificationPolicy classificationPolicy;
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
        this.classificationPolicy = snapshot != null
                ? new EffectClassificationPolicy(snapshot.getIncludedEffects(), snapshot.getExcludedEffects())
                : null;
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
        this.classificationPolicy = null;
        this.syncedAtNanos = 0L;
        this.elapsedClientTicks = 0;
    }

    public synchronized boolean isSynced() {
        return latestSnapshot != null;
    }

    public synchronized long getRemainingCooldownMs(HudRenderData.CooldownKind kind, long nowNanos) {
        if (latestSnapshot == null || kind == null) {
            return 0L;
        }
        long elapsedMs = Math.max(0L, (nowNanos - syncedAtNanos) / 1_000_000L);
        long baseRemaining;
        switch (kind) {
            case DRINKING:
                baseRemaining = latestSnapshot.getDrinkingRemainingMs();
                break;
            case HEALING:
                baseRemaining = latestSnapshot.getHealingRemainingMs();
                break;
            case MANA:
                baseRemaining = latestSnapshot.getManaRemainingMs();
                break;
            default:
                baseRemaining = 0L;
                break;
        }
        return Math.max(0L, baseRemaining - elapsedMs);
    }

    public synchronized float getCooldownFraction(HudRenderData.CooldownKind kind, long nowNanos) {
        if (latestSnapshot == null || kind == null) {
            return 0.0F;
        }
        long remainingMs = getRemainingCooldownMs(kind, nowNanos);
        if (remainingMs <= 0L) {
            return 0.0F;
        }
        long originalDurationMs;
        switch (kind) {
            case DRINKING:
                originalDurationMs = latestSnapshot.getDrinkingDurationMs();
                break;
            case HEALING:
                originalDurationMs = latestSnapshot.getHealingDurationMs();
                break;
            case MANA:
                originalDurationMs = latestSnapshot.getManaDurationMs();
                break;
            default:
                originalDurationMs = 0L;
                break;
        }
        long denom = Math.max(remainingMs, originalDurationMs);
        if (denom <= 0L) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, (float) remainingMs / (float) denom));
    }

    public synchronized boolean isConfiguredManaItem(String itemId) {
        if (latestSnapshot == null || itemId == null || itemId.isEmpty()) {
            return false;
        }
        return latestSnapshot.getActiveManaConsumables().contains(itemId.toLowerCase(Locale.ROOT));
    }

    /**
     * Delegates to UseBlockEvaluator using synced server state so blocked right-clicks fail cleanly
     * on the client without hand-raise or re-equip twitch while the server enforces authoritatively.
     */
    public synchronized UseBlockEvaluator.Decision predictRightClickBlock(
            String itemId,
            boolean isSupportedDrinkablePotion,
            List<EffectCandidate> candidates,
            boolean recipientUndead,
            Map<String, ActiveEffectSnapshot> activeSnapshots,
            long nowNanos) {
        if (latestSnapshot == null) {
            return UseBlockEvaluator.Decision.allowed(null);
        }
        boolean configuredMana = isConfiguredManaItem(itemId);
        long manaRem = getRemainingCooldownMs(HudRenderData.CooldownKind.MANA, nowNanos);
        if (!isSupportedDrinkablePotion) {
            return UseBlockEvaluator.evaluateManaOnly(configuredMana, manaRem);
        }
        return UseBlockEvaluator.evaluateDrink(
                candidates,
                recipientUndead,
                getRemainingCooldownMs(HudRenderData.CooldownKind.DRINKING, nowNanos),
                getRemainingCooldownMs(HudRenderData.CooldownKind.HEALING, nowNanos),
                manaRem,
                configuredMana,
                collectCurrentOccupiedIds(),
                activeSnapshots,
                classificationPolicy,
                latestSnapshot.isCapEnabled(),
                latestSnapshot.getMaxCountedEffects()
        );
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

    private Set<String> collectCurrentOccupiedIds() {
        Set<String> occupied = new LinkedHashSet<>();
        for (SyncSnapshot.ContributionView view : latestSnapshot.getContributions()) {
            if (view.getRemainingTicks() - elapsedClientTicks > 0) {
                occupied.add(view.getEffectId());
            }
        }
        return occupied;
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
