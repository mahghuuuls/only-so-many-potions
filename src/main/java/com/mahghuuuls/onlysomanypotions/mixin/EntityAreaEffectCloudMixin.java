package com.mahghuuuls.onlysomanypotions.mixin;

import com.mahghuuuls.onlysomanypotions.server.PlayerPotionStateManager;
import com.mahghuuuls.onlysomanypotions.server.PotionInterceptionService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Intercepts lingering area-effect cloud pulses for managed players, avoiding cloud shrinkage
 * when all effects in a pulse are rejected while preserving vanilla mob behavior and reapplication delay.
 */
@Mixin(EntityAreaEffectCloud.class)
public abstract class EntityAreaEffectCloudMixin {
    @Shadow
    private PotionType potion;

    @Shadow
    @Final
    private List<PotionEffect> effects;

    @Shadow
    @Final
    private Map<Entity, Integer> reapplicationDelayMap;

    @Shadow
    private int duration;

    @Shadow
    private int reapplicationDelay;

    @Shadow
    private int durationOnUse;

    @Shadow
    private float radiusOnUse;

    @Shadow
    @Nullable
    public abstract EntityLivingBase getOwner();

    /**
     * Orders non-player entities before managed players so vanilla local radius tracking
     * finishes all mob applications before managed players update the cloud radius directly.
     */
    @Redirect(
            method = "onUpdate",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"
            )
    )
    private <T extends Entity> List<T> osmp$orderNonPlayersBeforeManagedPlayers(
            World world,
            Class<? extends T> clazz,
            AxisAlignedBB aabb) {
        List<T> raw = world.getEntitiesWithinAABB(clazz, aabb);
        if (raw.size() <= 1) {
            return raw;
        }
        List<T> nonPlayers = new ArrayList<>(raw.size());
        List<T> managedPlayers = new ArrayList<>();
        for (T entity : raw) {
            if (entity instanceof EntityPlayerMP && PlayerPotionStateManager.isManagedPlayer((EntityPlayerMP) entity)) {
                managedPlayers.add(entity);
            } else {
                nonPlayers.add(entity);
            }
        }
        if (managedPlayers.isEmpty()) {
            return raw;
        }
        nonPlayers.addAll(managedPlayers);
        return nonPlayers;
    }

    @Redirect(
            method = "onUpdate",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/EntityLivingBase;canBeHitWithPotion()Z"
            )
    )
    private boolean osmp$interceptManagedPlayerLingering(EntityLivingBase target) {
        EntityAreaEffectCloud self = (EntityAreaEffectCloud) (Object) this;
        if (self.isDead || !target.canBeHitWithPotion()) {
            return false;
        }
        if (self.world.isRemote || !(target instanceof EntityPlayerMP) || !PlayerPotionStateManager.isManagedPlayer((EntityPlayerMP) target)) {
            return true;
        }
        float radius = self.getRadius();
        double dx = target.posX - self.posX;
        double dz = target.posZ - self.posZ;
        if (dx * dx + dz * dz <= (double) (radius * radius)) {
            this.reapplicationDelayMap.put(target, Integer.valueOf(self.ticksExisted + this.reapplicationDelay));
            List<PotionEffect> cloudEffects = osmp$collectCloudEffects();
            boolean anyApplied = PotionInterceptionService.handleLingeringApply(
                    self,
                    this.getOwner(),
                    (EntityPlayerMP) target,
                    cloudEffects
            );
            if (anyApplied) {
                if (this.radiusOnUse != 0.0F) {
                    float nextRadius = self.getRadius() + this.radiusOnUse;
                    if (nextRadius < 0.5F) {
                        self.setDead();
                    } else {
                        self.setRadius(nextRadius);
                    }
                }
                if (!self.isDead && this.durationOnUse != 0) {
                    this.duration += this.durationOnUse;
                    if (this.duration <= 0) {
                        self.setDead();
                    }
                }
            }
        }
        return false;
    }

    @Unique
    private List<PotionEffect> osmp$collectCloudEffects() {
        List<PotionEffect> list = new ArrayList<>();
        for (PotionEffect baseEffect : this.potion.getEffects()) {
            list.add(new PotionEffect(
                    baseEffect.getPotion(),
                    baseEffect.getDuration() / 4,
                    baseEffect.getAmplifier(),
                    baseEffect.getIsAmbient(),
                    baseEffect.doesShowParticles()
            ));
        }
        list.addAll(this.effects);
        return list;
    }
}
