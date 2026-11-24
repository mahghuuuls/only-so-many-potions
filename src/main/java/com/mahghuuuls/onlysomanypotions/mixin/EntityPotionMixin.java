package com.mahghuuuls.onlysomanypotions.mixin;

import com.mahghuuuls.onlysomanypotions.server.PlayerPotionStateManager;
import com.mahghuuuls.onlysomanypotions.server.PotionInterceptionService;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts splash potion application per managed player while leaving non-player entities on vanilla logic.
 */
@Mixin(EntityPotion.class)
public abstract class EntityPotionMixin {
    @Unique
    private RayTraceResult osmp$currentImpact;

    @Unique
    private List<PotionEffect> osmp$currentEffects;

    @Inject(method = "applySplash", at = @At("HEAD"))
    private void osmp$captureSplashContext(RayTraceResult impact, List<PotionEffect> effects, CallbackInfo ci) {
        this.osmp$currentImpact = impact;
        this.osmp$currentEffects = effects;
    }

    @Inject(method = "applySplash", at = @At("RETURN"))
    private void osmp$clearSplashContext(RayTraceResult impact, List<PotionEffect> effects, CallbackInfo ci) {
        this.osmp$currentImpact = null;
        this.osmp$currentEffects = null;
    }

    @Redirect(
            method = "applySplash",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/EntityLivingBase;canBeHitWithPotion()Z"
            )
    )
    private boolean osmp$interceptManagedPlayerSplash(EntityLivingBase target) {
        if (!target.canBeHitWithPotion()) {
            return false;
        }
        EntityPotion self = (EntityPotion) (Object) this;
        if (self.world.isRemote || !(target instanceof EntityPlayerMP) || !PlayerPotionStateManager.isManagedPlayer((EntityPlayerMP) target)) {
            return true;
        }
        if (this.osmp$currentEffects == null || this.osmp$currentImpact == null) {
            return true;
        }
        double distSq = self.getDistanceSq(target);
        if (distSq < 16.0D) {
            double scale = 1.0D - Math.sqrt(distSq) / 4.0D;
            if (target == this.osmp$currentImpact.entityHit) {
                scale = 1.0D;
            }
            PotionInterceptionService.handleSplashApply(
                    self,
                    self.getThrower(),
                    (EntityPlayerMP) target,
                    this.osmp$currentEffects,
                    scale
            );
        }
        return false;
    }
}
