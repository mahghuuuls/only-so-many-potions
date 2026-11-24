package com.mahghuuuls.onlysomanypotions.server;

import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.diagnostic.DiagnosticLogger;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.AllowanceEvaluation;
import com.mahghuuuls.onlysomanypotions.policy.AllowanceEvaluator;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSplashPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.stats.StatList;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Authoritative server coordinator for drinkable, splash, and lingering potion interception.
 */
public final class PotionInterceptionService {
    private PotionInterceptionService() {
    }

    public static boolean isSupportedDrinkablePotion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (!(stack.getItem() instanceof ItemPotion) || stack.getItem() instanceof ItemSplashPotion) {
            return false;
        }
        return !PotionUtils.getEffectsFromStack(stack).isEmpty();
    }

    /**
     * Pre-check on right-click start so blocked drinks fail fast without starting the 32-tick animation.
     * Returns true when drinking should be blocked.
     */
    public static boolean shouldBlockDrinkStart(EntityPlayerMP player, ItemStack stack) {
        if (!PlayerPotionStateManager.isManagedPlayer(player) || !isSupportedDrinkablePotion(stack)) {
            return false;
        }
        long now = PlayerPotionStateManager.nowEpochMs();
        GameplaySettings settings = GameplayConfig.get();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(player);
        List<PotionEffect> effects = PotionUtils.getEffectsFromStack(stack);
        DrinkCheckResult check = checkDrinkEligibility(player, effects, state, settings, now);
        if (check.blocked) {
            sendActionBar(player, check.messageKey, check.messageArgs);
            player.resetActiveHand();
            player.sendContainerToPlayer(player.inventoryContainer);
            PlayerPotionStateManager.syncToClient(player, state, now, true);
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "DRINK_START_BLOCKED",
                    "reason=" + check.reasonCode + " occupied=" + state.getAllowanceState().getOccupiedCount()
                            + "/" + settings.getMaxCountedEffects()
            );
            return true;
        }
        return false;
    }

    /**
     * Atomic pre-consumption interception invoked at HEAD of ItemPotion.onItemUseFinish on the server.
     * Returns null when the item should fall through to vanilla (e.g., water bottles or FakePlayers);
     * returns the resulting ItemStack when handled by this service.
     */
    @Nullable
    public static ItemStack handleDrinkFinish(ItemPotion item, ItemStack stack, World world, EntityPlayerMP player) {
        if (world.isRemote || !PlayerPotionStateManager.isManagedPlayer(player) || !isSupportedDrinkablePotion(stack)) {
            return null;
        }
        long now = PlayerPotionStateManager.nowEpochMs();
        GameplaySettings settings = GameplayConfig.get();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(player);
        List<PotionEffect> effects = PotionUtils.getEffectsFromStack(stack);

        DrinkCheckResult check = checkDrinkEligibility(player, effects, state, settings, now);
        if (check.blocked) {
            sendActionBar(player, check.messageKey, check.messageArgs);
            player.resetActiveHand();
            player.sendContainerToPlayer(player.inventoryContainer);
            PlayerPotionStateManager.syncToClient(player, state, now, true);
            DiagnosticLogger.logTransition(
                    player.getName(),
                    "DRINK_FINISH_BLOCKED",
                    "reason=" + check.reasonCode + " occupied=" + state.getAllowanceState().getOccupiedCount()
                            + "/" + settings.getMaxCountedEffects()
            );
            return stack;
        }

        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);

        boolean healed = false;
        List<String> trackedNow = new ArrayList<>();
        for (PotionEffect effect : effects) {
            Potion potion = effect.getPotion();
            String id = PlayerPotionStateManager.getPotionId(potion);
            if (potion.isInstant()) {
                if (isPotionInstantHealing(potion, player)) {
                    boolean restored = applyInstantHealingAndDetectRestore(potion, player, player, player, effect.getAmplifier(), 1.0D);
                    if (restored) {
                        healed = true;
                    }
                } else {
                    potion.affectEntity(player, player, player, effect.getAmplifier(), 1.0D);
                }
            } else {
                EffectCandidate candidate = toCandidate(effect, id);
                player.addPotionEffect(new PotionEffect(effect));
                if (candidate != null && check.evaluation.shouldTrackContribution(candidate)) {
                    PotionEffect active = player.getActivePotionEffect(potion);
                    if (active != null && active.getDuration() > 0) {
                        state.getAllowanceState().recordContribution(id, effect.getDuration(), effect.getAmplifier());
                        state.getAllowanceState().getContribution(id).clampToActiveDuration(active.getDuration());
                        trackedNow.add(id);
                    }
                }
            }
        }

        boolean drinkingStarted = state.getCooldownState().startCooldown(
                CooldownType.DRINKING,
                settings.getDrinkingCooldownSeconds(),
                now
        );
        boolean healingStarted = false;
        if (healed) {
            healingStarted = state.getCooldownState().startCooldown(
                    CooldownType.HEALING,
                    settings.getHealingCooldownSeconds(),
                    now
            );
        }

        player.addStat(StatList.getObjectUseStats(item));
        PlayerPotionStateManager.persistAndSync(player, state, now);

        DiagnosticLogger.logTransition(
                player.getName(),
                "DRINK_ALLOWED",
                "tracked=" + trackedNow + " occupied=" + state.getAllowanceState().getOccupiedCount()
                        + "/" + settings.getMaxCountedEffects()
                        + " drinkingStarted=" + drinkingStarted + " healingStarted=" + healingStarted
        );

        if (!player.capabilities.isCreativeMode) {
            if (stack.isEmpty()) {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            player.inventory.addItemStackToInventory(new ItemStack(Items.GLASS_BOTTLE));
        }
        return stack;
    }

    public static boolean isPotionInstantHealing(Potion potion, EntityPlayerMP player) {
        return potion == MobEffects.INSTANT_HEALTH && !player.isEntityUndead();
    }

    /**
     * Runs vanilla Potion.affectEntity synchronously and checks whether player.getHealth() strictly increased.
     */
    public static boolean applyInstantHealingAndDetectRestore(
            Potion potion,
            @Nullable Entity source,
            @Nullable Entity indirectSource,
            EntityPlayerMP recipient,
            int amplifier,
            double healthScale) {
        float beforeHealth = recipient.getHealth();
        potion.affectEntity(source, indirectSource, recipient, amplifier, healthScale);
        float afterHealth = recipient.getHealth();
        boolean restored = afterHealth > beforeHealth;
        DiagnosticLogger.logTransition(
                recipient.getName(),
                "POTION_INSTANT_HEAL",
                "before=" + beforeHealth + " after=" + afterHealth + " restored=" + restored
        );
        return restored;
    }

    public static List<EffectCandidate> toCandidates(List<PotionEffect> effects) {
        List<EffectCandidate> list = new ArrayList<>(effects.size());
        for (PotionEffect effect : effects) {
            String id = PlayerPotionStateManager.getPotionId(effect.getPotion());
            EffectCandidate candidate = toCandidate(effect, id);
            if (candidate != null) {
                list.add(candidate);
            }
        }
        return list;
    }

    @Nullable
    public static EffectCandidate toCandidate(PotionEffect effect, @Nullable String id) {
        if (effect == null || effect.getPotion() == null || id == null) {
            return null;
        }
        Potion potion = effect.getPotion();
        return new EffectCandidate(id, effect.getDuration(), effect.getAmplifier(), potion.isBadEffect(), potion.isInstant());
    }

    public static void sendActionBar(EntityPlayerMP player, String translationKey, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(translationKey, args), true);
    }

    public static long formatRemainingSecondsCeil(long remainingMs) {
        return Math.max(1L, (remainingMs + 999L) / 1000L);
    }

    private static DrinkCheckResult checkDrinkEligibility(
            EntityPlayerMP player,
            List<PotionEffect> effects,
            PlayerRestrictionState state,
            GameplaySettings settings,
            long now) {
        if (settings.getDrinkingCooldownSeconds() > 0) {
            long drinkRem = state.getCooldownState().getRemainingMs(CooldownType.DRINKING, now);
            if (drinkRem > 0L) {
                return DrinkCheckResult.blocked(
                        "DRINKING_COOLDOWN",
                        "osmp.actionbar.blocked.drinking",
                        Long.valueOf(formatRemainingSecondsCeil(drinkRem))
                );
            }
        }

        if (settings.getHealingCooldownSeconds() > 0 && containsInstantHealth(effects, player)) {
            long healRem = state.getCooldownState().getRemainingMs(CooldownType.HEALING, now);
            if (healRem > 0L) {
                return DrinkCheckResult.blocked(
                        "HEALING_COOLDOWN",
                        "osmp.actionbar.blocked.healing",
                        Long.valueOf(formatRemainingSecondsCeil(healRem))
                );
            }
        }

        Map<String, ActiveEffectSnapshot> activeSnapshots = PlayerPotionStateManager.collectActiveEffectSnapshots(player);
        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                toCandidates(effects),
                state.getAllowanceState().getOccupiedEffectIds(),
                activeSnapshots,
                settings.getClassificationPolicy(),
                settings.isEffectCapEnabled(),
                settings.getMaxCountedEffects()
        );
        if (eval.isBlockedByCap()) {
            return DrinkCheckResult.blocked(
                    "POTION_CAP",
                    "osmp.actionbar.blocked.cap",
                    Integer.valueOf(eval.getOccupiedBefore()),
                    Integer.valueOf(eval.getMaxSlots())
            );
        }
        return DrinkCheckResult.allowed(eval);
    }

    private static boolean containsInstantHealth(List<PotionEffect> effects, EntityPlayerMP player) {
        for (PotionEffect effect : effects) {
            if (isPotionInstantHealing(effect.getPotion(), player)) {
                return true;
            }
        }
        return false;
    }

    private static final class DrinkCheckResult {
        final boolean blocked;
        final String reasonCode;
        final String messageKey;
        final Object[] messageArgs;
        final AllowanceEvaluation evaluation;

        private DrinkCheckResult(boolean blocked, String reasonCode, String messageKey, Object[] messageArgs, AllowanceEvaluation evaluation) {
            this.blocked = blocked;
            this.reasonCode = reasonCode;
            this.messageKey = messageKey;
            this.messageArgs = messageArgs;
            this.evaluation = evaluation;
        }

        static DrinkCheckResult blocked(String reasonCode, String messageKey, Object... args) {
            return new DrinkCheckResult(true, reasonCode, messageKey, args, null);
        }

        static DrinkCheckResult allowed(AllowanceEvaluation evaluation) {
            return new DrinkCheckResult(false, null, null, null, evaluation);
        }
    }
}
