package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.policy.UseBlockEvaluator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemLingeringPotion;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSplashPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Handles client disconnect cleanup, unpaused tick advancement for local HUD timers,
 * and client-side prediction of blocked right-clicks so the player's hand does not twitch.
 */
@SideOnly(Side.CLIENT)
public class ClientEventHandler {
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != null && !mc.isGamePaused()) {
            ClientRestrictionState.getInstance().onClientTick();
        }
    }

    @SubscribeEvent
    public void onClientDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        ClientRestrictionState.getInstance().clear();
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getWorld().isRemote) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = event.getEntityPlayer();
        if (mc.player == null || player != mc.player) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ClientRestrictionState state = ClientRestrictionState.getInstance();
        if (!state.isSynced()) {
            return;
        }

        Item item = stack.getItem();
        ResourceLocation itemReg = item.getRegistryName();
        String itemId = itemReg != null ? itemReg.toString().toLowerCase(Locale.ROOT) : null;

        boolean isPotion = item instanceof ItemPotion
                && !(item instanceof ItemSplashPotion)
                && !(item instanceof ItemLingeringPotion);
        List<PotionEffect> rawEffects = isPotion ? PotionUtils.getEffectsFromStack(stack) : Collections.<PotionEffect>emptyList();
        boolean isSupportedDrinkable = isPotion && !rawEffects.isEmpty();

        if (!isSupportedDrinkable && !state.isConfiguredManaItem(itemId)) {
            return;
        }

        List<EffectCandidate> candidates = toCandidates(rawEffects);
        Map<String, ActiveEffectSnapshot> activeSnapshots = collectActiveSnapshots(player);
        UseBlockEvaluator.Decision prediction = state.predictRightClickBlock(
                itemId,
                isSupportedDrinkable,
                candidates,
                player.isEntityUndead(),
                activeSnapshots,
                System.nanoTime()
        );
        if (prediction.isBlocked()) {
            event.setCancellationResult(EnumActionResult.FAIL);
            event.setCanceled(true);
            if (mc.ingameGUI != null && prediction.getMessageKey() != null) {
                mc.ingameGUI.setOverlayMessage(
                        I18n.format(prediction.getMessageKey(), prediction.getMessageArgs()),
                        false
                );
            }
        }
    }

    private static List<EffectCandidate> toCandidates(List<PotionEffect> effects) {
        if (effects.isEmpty()) {
            return Collections.emptyList();
        }
        List<EffectCandidate> candidates = new ArrayList<>(effects.size());
        for (PotionEffect effect : effects) {
            if (effect == null || effect.getPotion() == null) {
                continue;
            }
            Potion potion = effect.getPotion();
            ResourceLocation reg = potion.getRegistryName();
            if (reg != null) {
                candidates.add(new EffectCandidate(
                        reg.toString(),
                        effect.getDuration(),
                        effect.getAmplifier(),
                        potion.isBadEffect(),
                        potion.isInstant()
                ));
            }
        }
        return candidates;
    }

    private static Map<String, ActiveEffectSnapshot> collectActiveSnapshots(EntityPlayer player) {
        Map<String, ActiveEffectSnapshot> map = new HashMap<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect == null || effect.getPotion() == null) {
                continue;
            }
            ResourceLocation reg = effect.getPotion().getRegistryName();
            if (reg != null) {
                map.put(reg.toString(), new ActiveEffectSnapshot(effect.getDuration(), effect.getAmplifier()));
            }
        }
        return map;
    }
}
