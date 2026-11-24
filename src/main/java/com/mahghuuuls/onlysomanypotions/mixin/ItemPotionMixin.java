package com.mahghuuuls.onlysomanypotions.mixin;

import com.mahghuuuls.onlysomanypotions.server.PotionInterceptionService;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemPotion.class)
public abstract class ItemPotionMixin {
    @Inject(method = "onItemUseFinish", at = @At("HEAD"), cancellable = true)
    private void osmp$onPotionDrinkFinish(
            ItemStack stack,
            World worldIn,
            EntityLivingBase entityLiving,
            CallbackInfoReturnable<ItemStack> cir) {
        if (!worldIn.isRemote && entityLiving instanceof EntityPlayerMP) {
            ItemStack handled = PotionInterceptionService.handleDrinkFinish(
                    (ItemPotion) (Object) this,
                    stack,
                    worldIn,
                    (EntityPlayerMP) entityLiving
            );
            if (handled != null) {
                cir.setReturnValue(handled);
            }
        }
    }
}
