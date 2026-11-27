package com.mahghuuuls.onlysomanypotions.server;

import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.diagnostic.DiagnosticLogger;
import com.mahghuuuls.onlysomanypotions.network.NetworkHandler;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import com.mahghuuuls.onlysomanypotions.state.PotionContribution;
import com.mahghuuuls.onlysomanypotions.state.RestrictionNbtCodec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Authoritative server-side owner of per-player potion contributions, cooldown persistence,
 * active-effect reconciliation, and client HUD synchronization.
 */
public final class PlayerPotionStateManager {
    private static final Map<UUID, PlayerRestrictionState> CACHE = new HashMap<>();

    private PlayerPotionStateManager() {
    }

    public static boolean isManagedPlayer(EntityPlayer player) {
        return player instanceof EntityPlayerMP && !(player instanceof FakePlayer);
    }

    public static long nowEpochMs() {
        return System.currentTimeMillis();
    }

    public static PlayerRestrictionState getOrLoad(EntityPlayerMP player) {
        UUID uuid = player.getUniqueID();
        PlayerRestrictionState state = CACHE.get(uuid);
        if (state == null) {
            state = loadFromNbt(player, nowEpochMs());
            CACHE.put(uuid, state);
        }
        return state;
    }

    public static void onPlayerLogin(EntityPlayerMP player) {
        long now = nowEpochMs();
        PlayerRestrictionState state = loadFromNbt(player, now);
        List<String> freed = state.getAllowanceState().reconcileWithoutTick(collectActiveEffectDurations(player));
        if (!freed.isEmpty()) {
            DiagnosticLogger.logTransition(player.getName(), "LOGIN_RECONCILE_FREED", "effects=" + freed);
        }
        CACHE.put(player.getUniqueID(), state);
        persistToNbt(player, state, now);
        syncToClient(player, state, now);
    }

    public static void onPlayerLogout(EntityPlayerMP player) {
        long now = nowEpochMs();
        PotionInterceptionService.clearPlayerFeedbackState(player.getUniqueID());
        ManaConsumableService.clearPlayerState(player.getUniqueID());
        PlayerRestrictionState state = CACHE.remove(player.getUniqueID());
        if (state != null) {
            persistToNbt(player, state, now);
        }
    }

    public static void onPlayerClone(EntityPlayer original, EntityPlayer cloned, boolean wasDeath) {
        if (!(cloned instanceof EntityPlayerMP) || cloned instanceof FakePlayer) {
            return;
        }
        long now = nowEpochMs();
        PlayerRestrictionState existing = CACHE.get(original.getUniqueID());
        if (existing != null) {
            persistToNbt(original, existing, now);
            persistToNbt(cloned, existing, now);
            CACHE.put(cloned.getUniqueID(), existing);
        } else {
            PlayerRestrictionState loaded = loadFromNbt(cloned, now);
            CACHE.put(cloned.getUniqueID(), loaded);
        }
        if (wasDeath) {
            DiagnosticLogger.logTransition(cloned.getName(), "PLAYER_CLONE_DEATH", "persisted_cooldowns_kept=true");
        }
    }

    public static void onPlayerRespawn(EntityPlayerMP player) {
        long now = nowEpochMs();
        PlayerRestrictionState state = getOrLoad(player);
        List<String> freed = state.getAllowanceState().reconcileWithoutTick(collectActiveEffectDurations(player));
        if (!freed.isEmpty()) {
            DiagnosticLogger.logTransition(player.getName(), "RESPAWN_RECONCILE_FREED", "effects=" + freed);
        }
        persistToNbt(player, state, now);
        syncToClient(player, state, now);
    }

    public static void onDimensionChange(EntityPlayerMP player) {
        long now = nowEpochMs();
        PlayerRestrictionState state = getOrLoad(player);
        persistToNbt(player, state, now);
        syncToClient(player, state, now);
    }

    public static void onServerTick(EntityPlayerMP player) {
        PlayerRestrictionState state = CACHE.get(player.getUniqueID());
        if (state == null) {
            return;
        }
        if (state.getAllowanceState().getOccupiedCount() == 0) {
            return;
        }
        List<String> freed = state.getAllowanceState().tickAndReconcile(collectActiveEffectDurations(player));
        if (!freed.isEmpty()) {
            long now = nowEpochMs();
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "SLOT_FREED",
                    "effects=" + freed + " occupied=" + state.getAllowanceState().getOccupiedCount()
            );
            persistToNbt(player, state, now);
            syncToClient(player, state, now);
        } else if (player.ticksExisted % 20 == 0) {
            persistToNbt(player, state, nowEpochMs());
        }
    }

    public static void flushAllOnline(@Nullable MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        long now = nowEpochMs();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (!isManagedPlayer(player)) {
                continue;
            }
            PlayerRestrictionState state = CACHE.get(player.getUniqueID());
            if (state != null) {
                persistToNbt(player, state, now);
            }
        }
    }

    public static void persistAndSync(EntityPlayerMP player, PlayerRestrictionState state, long nowEpochMs) {
        persistToNbt(player, state, nowEpochMs);
        syncToClient(player, state, nowEpochMs, false);
    }

    public static void syncToClient(EntityPlayerMP player, PlayerRestrictionState state, long nowEpochMs) {
        syncToClient(player, state, nowEpochMs, false);
    }

    public static SyncSnapshot buildSyncSnapshot(
            PlayerRestrictionState state,
            GameplaySettings settings,
            long nowEpochMs) {
        List<SyncSnapshot.ContributionView> views = new ArrayList<>();
        for (PotionContribution contribution : state.getAllowanceState().getContributionsList()) {
            views.add(new SyncSnapshot.ContributionView(contribution.getEffectId(), contribution.getRemainingTicks()));
        }
        boolean drinkEnabled = settings.getDrinkingCooldownSeconds() > 0;
        boolean healEnabled = settings.getHealingCooldownSeconds() > 0;
        boolean manaEnabled = settings.isWizardryManaIntegration() && settings.getManaCooldownSeconds() > 0;

        long drinkRem = drinkEnabled ? state.getCooldownState().getRemainingMs(CooldownType.DRINKING, nowEpochMs) : 0L;
        long healRem = healEnabled ? state.getCooldownState().getRemainingMs(CooldownType.HEALING, nowEpochMs) : 0L;
        long manaRem = manaEnabled ? state.getCooldownState().getRemainingMs(CooldownType.MANA, nowEpochMs) : 0L;
        long drinkDur = drinkRem > 0L ? state.getCooldownState().getOriginalDurationMs(CooldownType.DRINKING, nowEpochMs) : 0L;
        long healDur = healRem > 0L ? state.getCooldownState().getOriginalDurationMs(CooldownType.HEALING, nowEpochMs) : 0L;
        long manaDur = manaRem > 0L ? state.getCooldownState().getOriginalDurationMs(CooldownType.MANA, nowEpochMs) : 0L;

        return new SyncSnapshot(
                settings.isEffectCapEnabled(),
                settings.getMaxCountedEffects(),
                views,
                drinkRem,
                healRem,
                manaRem,
                drinkDur,
                healDur,
                manaDur,
                settings.getRawIncludedEffects(),
                settings.getRawExcludedEffects(),
                manaEnabled
                        ? settings.getSupportedManaConsumables()
                        : java.util.Collections.<String>emptySet()
        );
    }

    public static void syncToClient(EntityPlayerMP player, PlayerRestrictionState state, long nowEpochMs, boolean resetActiveHand) {
        SyncSnapshot snapshot = buildSyncSnapshot(state, GameplayConfig.get(), nowEpochMs);
        NetworkHandler.sendSync(player, snapshot, resetActiveHand);
    }

    public static void sendActionBar(EntityPlayerMP player, String translationKey, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(translationKey, args), true);
    }

    public static long formatRemainingSecondsCeil(long remainingMs) {
        return Math.max(1L, (remainingMs + 999L) / 1000L);
    }

    public static void clearCache() {
        CACHE.clear();
        PotionInterceptionService.clearAllFeedbackState();
        ManaConsumableService.clearAllState();
    }

    public static Map<String, Integer> collectActiveEffectDurations(EntityPlayer player) {
        Map<String, Integer> map = new HashMap<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            String id = getPotionId(effect.getPotion());
            if (id != null) {
                map.put(id, Integer.valueOf(effect.getDuration()));
            }
        }
        return map;
    }

    public static Map<String, ActiveEffectSnapshot> collectActiveEffectSnapshots(EntityPlayer player) {
        Map<String, ActiveEffectSnapshot> map = new HashMap<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            String id = getPotionId(effect.getPotion());
            if (id != null) {
                map.put(id, new ActiveEffectSnapshot(effect.getDuration(), effect.getAmplifier()));
            }
        }
        return map;
    }

    public static String getPotionId(Potion potion) {
        if (potion == null) {
            return null;
        }
        ResourceLocation registryName = potion.getRegistryName();
        return registryName != null ? registryName.toString() : null;
    }

    private static PlayerRestrictionState loadFromNbt(EntityPlayer player, long nowEpochMs) {
        NBTTagCompound entityData = player.getEntityData();
        if (!entityData.hasKey(EntityPlayer.PERSISTED_NBT_TAG, Constants.NBT.TAG_COMPOUND)) {
            return new PlayerRestrictionState();
        }
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!persisted.hasKey(RestrictionNbtCodec.ROOT_TAG, Constants.NBT.TAG_COMPOUND)) {
            return new PlayerRestrictionState();
        }
        List<String> anomalies = new ArrayList<>();
        PlayerRestrictionState state = RestrictionNbtCodec.read(
                persisted.getCompoundTag(RestrictionNbtCodec.ROOT_TAG),
                nowEpochMs,
                anomalies
        );
        for (String anomaly : anomalies) {
            DiagnosticLogger.logWarning(player.getName(), "NBT_LOAD_ANOMALY", anomaly);
        }
        return state;
    }

    private static void persistToNbt(EntityPlayer player, PlayerRestrictionState state, long nowEpochMs) {
        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setTag(RestrictionNbtCodec.ROOT_TAG, RestrictionNbtCodec.write(state, nowEpochMs));
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }
}
