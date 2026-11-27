package com.mahghuuuls.onlysomanypotions.mixin.client;

import com.mahghuuuls.onlysomanypotions.client.ItemCooldownOverlayRenderer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only mixin rendering per-ItemStack potion and mana cooldown sweeps in GUI slots.
 */
@SideOnly(Side.CLIENT)
@Mixin(RenderItem.class)
public abstract class RenderItemMixin {
    @Inject(
            method = "renderItemOverlayIntoGUI(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V",
            at = @At("TAIL")
    )
    private void osmp$renderPotionCooldownOverlay(
            FontRenderer fr,
            ItemStack stack,
            int xPosition,
            int yPosition,
            @Nullable String text,
            CallbackInfo ci) {
        ItemCooldownOverlayRenderer.renderOverlay(stack, xPosition, yPosition);
    }
}
