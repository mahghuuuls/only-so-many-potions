package com.mahghuuuls.onlysomanypotions.mixin;

import com.mahghuuuls.onlysomanypotions.server.ManaConsumableService;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.util.CooldownTrackerServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Observes server item cooldown notifications to detect successful mana-consumable restorations
 * across both survival and creative modes without compile-time mod dependencies.
 */
@Mixin(CooldownTrackerServer.class)
public abstract class CooldownTrackerServerMixin {
    @Shadow
    @Final
    private EntityPlayerMP player;

    @Inject(method = "notifyOnSet", at = @At("TAIL"))
    private void osmp$onNotifyOnSet(Item itemIn, int ticksIn, CallbackInfo ci) {
        ManaConsumableService.onCooldownTrackerSet(this.player, itemIn, ticksIn);
    }
}
