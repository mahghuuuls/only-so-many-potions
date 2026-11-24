package com.mahghuuuls.onlysomanypotions.server;

import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.diagnostic.DiagnosticLogger;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * Authoritative server coordinator for dependency-free mana-consumable cooldown enforcement.
 * Matches configured item registry IDs (defaulting to Electroblob's Wizardry mana flasks),
 * blocks right-click usage while Mana Cooldown is active, and starts the shared cooldown on
 * verified restoration via CooldownTrackerServer notifications or LivingEntityUseItemEvent.Finish.
 */
public final class ManaConsumableService {
    private static final Map<UUID, Long> LAST_RECORDED_WORLD_TICK = new HashMap<>();

    private ManaConsumableService() {
    }

    public static void clearPlayerState(UUID playerId) {
        LAST_RECORDED_WORLD_TICK.remove(playerId);
    }

    public static void clearAllState() {
        LAST_RECORDED_WORLD_TICK.clear();
    }

    public static boolean isConfiguredManaItem(@Nullable String itemId, GameplaySettings settings) {
        if (itemId == null || itemId.isEmpty() || settings == null || !settings.isWizardryManaIntegration()) {
            return false;
        }
        return settings.getSupportedManaConsumables().contains(itemId.toLowerCase(Locale.ROOT));
    }

    public static boolean shouldBlockManaUse(
            boolean configuredManaItem,
            int manaCooldownSeconds,
            boolean manaCooldownActive) {
        return configuredManaItem && manaCooldownSeconds > 0 && manaCooldownActive;
    }

    public static boolean shouldTriggerManaCooldown(
            boolean configuredManaItem,
            int manaCooldownSeconds,
            @Nullable Long lastRecordedTick,
            long currentWorldTick) {
        if (!configuredManaItem || manaCooldownSeconds <= 0) {
            return false;
        }
        return lastRecordedTick == null || lastRecordedTick.longValue() != currentWorldTick;
    }

    /**
     * Supported drinkable potions are owned exclusively by PotionInterceptionService.handleDrinkFinish
     * (preventing creative-mode blocked drinks from triggering mana cooldown on Finish).
     * Default Wizardry mana flasks authoritatively report successful restoration via CooldownTracker
     * in both survival and creative modes (preventing false starts on full-mana no-ops).
     */
    public static boolean shouldHandleFinishFallback(
            @Nullable String itemId,
            boolean isSupportedDrinkablePotion,
            boolean itemWasConsumed,
            boolean creativeMode) {
        if (itemId == null || isSupportedDrinkablePotion || GameplaySettings.isDefaultManaConsumable(itemId)) {
            return false;
        }
        return itemWasConsumed || creativeMode;
    }

    @Nullable
    public static String getItemId(@Nullable Item item) {
        if (item == null) {
            return null;
        }
        ResourceLocation registryName = item.getRegistryName();
        return registryName != null ? registryName.toString().toLowerCase(Locale.ROOT) : null;
    }

    public static long getBlockingManaRemainingMs(
            @Nullable String itemId,
            PlayerRestrictionState state,
            GameplaySettings settings,
            long now) {
        boolean configured = isConfiguredManaItem(itemId, settings);
        long remaining = state.getCooldownState().getRemainingMs(CooldownType.MANA, now);
        if (shouldBlockManaUse(configured, settings.getManaCooldownSeconds(), remaining > 0L)) {
            return remaining;
        }
        return 0L;
    }

    /**
     * Stateful pure decision helper for starting Mana Cooldown with per-player/worldTick deduplication
     * and non-extension of an already-active Mana Cooldown.
     */
    public static boolean tryRecordManaCooldown(
            UUID playerId,
            @Nullable String itemId,
            PlayerRestrictionState state,
            GameplaySettings settings,
            long worldTick,
            long now) {
        if (playerId == null || state == null || settings == null) {
            return false;
        }
        boolean configured = isConfiguredManaItem(itemId, settings);
        Long lastTick = LAST_RECORDED_WORLD_TICK.get(playerId);
        if (!shouldTriggerManaCooldown(configured, settings.getManaCooldownSeconds(), lastTick, worldTick)) {
            return false;
        }
        if (state.getCooldownState().isActive(CooldownType.MANA, now)) {
            return false;
        }
        boolean started = state.getCooldownState().startCooldown(
                CooldownType.MANA,
                settings.getManaCooldownSeconds(),
                now
        );
        if (started) {
            LAST_RECORDED_WORLD_TICK.put(playerId, Long.valueOf(worldTick));
        }
        return started;
    }

    /**
     * Checks whether right-clicking a non-potion configured mana consumable must be blocked.
     * Supported drinkable potions are evaluated by PotionInterceptionService.shouldBlockDrinkStart.
     */
    public static boolean shouldBlockManaStart(EntityPlayerMP player, ItemStack stack) {
        if (!PlayerPotionStateManager.isManagedPlayer(player) || stack == null || stack.isEmpty()) {
            return false;
        }
        GameplaySettings settings = GameplayConfig.get();
        String itemId = getItemId(stack.getItem());
        if (!isConfiguredManaItem(itemId, settings)) {
            return false;
        }
        long now = PlayerPotionStateManager.nowEpochMs();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(player);
        long remainingMs = getBlockingManaRemainingMs(itemId, state, settings, now);
        if (remainingMs > 0L) {
            PlayerPotionStateManager.sendActionBar(
                    player,
                    "osmp.actionbar.blocked.mana",
                    Long.valueOf(PlayerPotionStateManager.formatRemainingSecondsCeil(remainingMs))
            );
            player.resetActiveHand();
            player.sendContainerToPlayer(player.inventoryContainer);
            PlayerPotionStateManager.syncToClient(player, state, now, true);
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "MANA_USE_BLOCKED",
                    "item=" + itemId + " remainingMs=" + remainingMs
            );
            return true;
        }
        return false;
    }

    /**
     * Invoked from CooldownTrackerServerMixin when a server item cooldown is applied.
     */
    public static void onCooldownTrackerSet(EntityPlayerMP player, Item item, int ticksIn) {
        if (ticksIn <= 0 || !PlayerPotionStateManager.isManagedPlayer(player) || item == null) {
            return;
        }
        GameplaySettings settings = GameplayConfig.get();
        String itemId = getItemId(item);
        if (!isConfiguredManaItem(itemId, settings)) {
            return;
        }
        recordManaUse(player, itemId, settings, "COOLDOWN_TRACKER");
    }

    /**
     * Fallback hook for configured custom non-potion mana items that finish use without setting a vanilla item cooldown.
     */
    public static void onItemUseFinish(
            EntityPlayerMP player,
            ItemStack beforeStack,
            ItemStack resultStack,
            boolean isSupportedDrinkablePotion) {
        if (!PlayerPotionStateManager.isManagedPlayer(player) || beforeStack == null || beforeStack.isEmpty()) {
            return;
        }
        GameplaySettings settings = GameplayConfig.get();
        String itemId = getItemId(beforeStack.getItem());
        if (!isConfiguredManaItem(itemId, settings)) {
            return;
        }
        boolean consumed = resultStack == null
                || resultStack.isEmpty()
                || resultStack.getItem() != beforeStack.getItem()
                || resultStack.getCount() < beforeStack.getCount();
        if (!shouldHandleFinishFallback(itemId, isSupportedDrinkablePotion, consumed, player.capabilities.isCreativeMode)) {
            return;
        }
        recordManaUse(player, itemId, settings, "USE_FINISH_FALLBACK");
    }

    /**
     * Starts Mana Cooldown concurrently when a drinkable potion is also configured in supportedManaConsumables.
     * Caller owns persistAndSync for the combined drink + mana transition.
     */
    public static boolean recordDualPotionManaUse(
            EntityPlayerMP player,
            Item item,
            PlayerRestrictionState state,
            GameplaySettings settings,
            long now) {
        if (item == null) {
            return false;
        }
        String itemId = getItemId(item);
        boolean started = tryRecordManaCooldown(
                player.getUniqueID(),
                itemId,
                state,
                settings,
                player.world.getTotalWorldTime(),
                now
        );
        if (started) {
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "MANA_COOLDOWN_STARTED",
                    "item=" + itemId + " source=DUAL_POTION durationSeconds=" + settings.getManaCooldownSeconds()
            );
        }
        return started;
    }

    private static void recordManaUse(
            EntityPlayerMP player,
            String itemId,
            GameplaySettings settings,
            String source) {
        long now = PlayerPotionStateManager.nowEpochMs();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(player);
        boolean started = tryRecordManaCooldown(
                player.getUniqueID(),
                itemId,
                state,
                settings,
                player.world.getTotalWorldTime(),
                now
        );
        if (started) {
            PlayerPotionStateManager.persistAndSync(player, state, now);
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "MANA_COOLDOWN_STARTED",
                    "item=" + itemId + " source=" + source + " durationSeconds=" + settings.getManaCooldownSeconds()
            );
        }
    }
}
