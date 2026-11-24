package com.mahghuuuls.onlysomanypotions.server;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumActionResult;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Forge event boundary connecting player lifecycle and right-click interactions to server services.
 */
public final class ServerRestrictionEventHandler {
    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getWorld().isRemote || !(event.getEntityPlayer() instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        boolean blocked = PotionInterceptionService.isSupportedDrinkablePotion(event.getItemStack())
                ? PotionInterceptionService.shouldBlockDrinkStart(player, event.getItemStack())
                : ManaConsumableService.shouldBlockManaStart(player, event.getItemStack());
        if (blocked) {
            event.setCancellationResult(EnumActionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntityLiving().world.isRemote || !(event.getEntityLiving() instanceof EntityPlayerMP)) {
            return;
        }
        ManaConsumableService.onItemUseFinish(
                (EntityPlayerMP) event.getEntityLiving(),
                event.getItem(),
                event.getResultStack(),
                PotionInterceptionService.isSupportedDrinkablePotion(event.getItem())
        );
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) {
            return;
        }
        if (PlayerPotionStateManager.isManagedPlayer(event.player)) {
            PlayerPotionStateManager.onServerTick((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerLoggedInEvent event) {
        if (PlayerPotionStateManager.isManagedPlayer(event.player)) {
            PlayerPotionStateManager.onPlayerLogin((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        if (PlayerPotionStateManager.isManagedPlayer(event.player)) {
            PlayerPotionStateManager.onPlayerLogout((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        PlayerPotionStateManager.onPlayerClone(event.getOriginal(), event.getEntityPlayer(), event.isWasDeath());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (PlayerPotionStateManager.isManagedPlayer(event.player)) {
            PlayerPotionStateManager.onPlayerRespawn((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (PlayerPotionStateManager.isManagedPlayer(event.player)) {
            PlayerPotionStateManager.onDimensionChange((EntityPlayerMP) event.player);
        }
    }
}
