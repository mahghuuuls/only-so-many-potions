package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.client.layout.ItemCooldownOverlayPolicy;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemLingeringPotion;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSplashPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Renders a vanilla-style translucent white cooldown sweep directly over affected potions
 * and configured mana consumables in hotbar and inventory slots.
 */
@SideOnly(Side.CLIENT)
public final class ItemCooldownOverlayRenderer {
    private ItemCooldownOverlayRenderer() {
    }

    public static void renderOverlay(ItemStack stack, int xPosition, int yPosition) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (!ClientHudConfig.get().isItemCooldownOverlayEnabled()) {
            return;
        }
        ClientRestrictionState state = ClientRestrictionState.getInstance();
        if (!state.isSynced()) {
            return;
        }
        long nowNanos = System.nanoTime();
        float drinkFrac = state.getCooldownFraction(HudRenderData.CooldownKind.DRINKING, nowNanos);
        float healFrac = state.getCooldownFraction(HudRenderData.CooldownKind.HEALING, nowNanos);
        float manaFrac = state.getCooldownFraction(HudRenderData.CooldownKind.MANA, nowNanos);
        if (drinkFrac <= 0.0F && healFrac <= 0.0F && manaFrac <= 0.0F) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        boolean playerUndead = player != null && player.isEntityUndead();

        Item item = stack.getItem();
        boolean isPotionItem = item instanceof ItemPotion;
        boolean isSplashOrLingering = item instanceof ItemSplashPotion || item instanceof ItemLingeringPotion;
        boolean isSupportedDrinkable = false;
        boolean hasInstantHealth = false;
        if (isPotionItem) {
            List<PotionEffect> effects = PotionUtils.getEffectsFromStack(stack);
            isSupportedDrinkable = !isSplashOrLingering && !effects.isEmpty();
            if (!playerUndead && !effects.isEmpty()) {
                for (PotionEffect effect : effects) {
                    if (effect != null && effect.getPotion() == MobEffects.INSTANT_HEALTH) {
                        hasInstantHealth = true;
                        break;
                    }
                }
            }
        }

        boolean isConfiguredMana = false;
        if (manaFrac > 0.0F) {
            ResourceLocation reg = item.getRegistryName();
            String itemId = reg != null ? reg.toString().toLowerCase(Locale.ROOT) : null;
            isConfiguredMana = state.isConfiguredManaItem(itemId);
        }

        float osmpFrac = ItemCooldownOverlayPolicy.computeOverlayFraction(
                true,
                isSupportedDrinkable,
                isSplashOrLingering,
                hasInstantHealth,
                isConfiguredMana,
                drinkFrac,
                healFrac,
                manaFrac
        );
        if (osmpFrac <= 0.0F) {
            return;
        }

        float vanillaFrac = player == null
                ? 0.0F
                : player.getCooldownTracker().getCooldown(item, mc.getRenderPartialTicks());
        if (osmpFrac <= vanillaFrac) {
            return;
        }

        int osmpTopOffset = MathHelper.floor(16.0F * (1.0F - osmpFrac));
        int drawHeight;
        if (vanillaFrac > 0.0F) {
            int vanillaTopOffset = MathHelper.floor(16.0F * (1.0F - vanillaFrac));
            drawHeight = vanillaTopOffset - osmpTopOffset;
            if (drawHeight <= 0) {
                return;
            }
        } else {
            drawHeight = MathHelper.ceil(16.0F * osmpFrac);
        }

        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
        );
        drawQuad(xPosition, yPosition + osmpTopOffset, 16, drawHeight, 255, 255, 255, 127);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.enableDepth();
    }

    private static void drawQuad(int x, int y, int width, int height, int r, int g, int b, int a) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(x, y, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x, y + height, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x + width, y + height, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x + width, y, 0.0D).color(r, g, b, a).endVertex();
        tessellator.draw();
    }
}
