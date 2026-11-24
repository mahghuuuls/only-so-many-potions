package com.mahghuuuls.onlysomanypotions.server;

import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.diagnostic.DiagnosticLogger;
import com.mahghuuuls.onlysomanypotions.policy.ActiveEffectSnapshot;
import com.mahghuuuls.onlysomanypotions.policy.AllowanceEvaluation;
import com.mahghuuuls.onlysomanypotions.policy.AllowanceEvaluator;
import com.mahghuuuls.onlysomanypotions.policy.EffectCandidate;
import com.mahghuuuls.onlysomanypotions.policy.EffectClassificationPolicy;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import com.mahghuuuls.onlysomanypotions.state.PotionContribution;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import net.minecraft.world.World;

/**
 * Authoritative server coordinator for drinkable, splash, and lingering potion interception.
 */
public final class PotionInterceptionService {
    public static final long PASSIVE_FEEDBACK_COOLDOWN_MS = 2000L;
    private static final Map<UUID, Long> LAST_PASSIVE_FEEDBACK_MS = new HashMap<>();

    private PotionInterceptionService() {
    }

    public static void clearPlayerFeedbackState(UUID playerId) {
        LAST_PASSIVE_FEEDBACK_MS.remove(playerId);
    }

    public static void clearAllFeedbackState() {
        LAST_PASSIVE_FEEDBACK_MS.clear();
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
        DrinkCheckResult check = checkDrinkEligibility(player, stack, effects, state, settings, now);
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

        DrinkCheckResult check = checkDrinkEligibility(player, stack, effects, state, settings, now);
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
                    if (recordTrackedContribution(player, state, potion, id, effect.getDuration(), effect.getAmplifier())) {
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
        boolean manaStarted = ManaConsumableService.recordDualPotionManaUse(player, item, state, settings, now);

        player.addStat(StatList.getObjectUseStats(item));
        PlayerPotionStateManager.persistAndSync(player, state, now);

        DiagnosticLogger.logTransition(
                player.getName(),
                "DRINK_ALLOWED",
                "tracked=" + trackedNow + " occupied=" + state.getAllowanceState().getOccupiedCount()
                        + "/" + settings.getMaxCountedEffects()
                        + " drinkingStarted=" + drinkingStarted
                        + " healingStarted=" + healingStarted
                        + " manaStarted=" + manaStarted
        );

        if (!player.capabilities.isCreativeMode) {
            if (stack.isEmpty()) {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            player.inventory.addItemStackToInventory(new ItemStack(Items.GLASS_BOTTLE));
        }
        return stack;
    }

    /**
     * Evaluates and applies a splash potion's effects to one managed player as a group.
     * Drinking cooldown is never checked or started on splash receipt.
     */
    public static void handleSplashApply(
            Entity source,
            @Nullable Entity indirectSource,
            EntityPlayerMP player,
            List<PotionEffect> effects,
            double scaleFactor) {
        applyGroupEffects("SPLASH_APPLY", source, indirectSource, player, effects, scaleFactor, true);
    }

    /**
     * Evaluates and applies a lingering cloud pulse's effects to one managed player as a group.
     * Returns true when at least one effect applied (allowing cloud shrinkage), or false when all
     * effects in this pulse were rejected (skipping cloud radius/duration shrinkage).
     */
    public static boolean handleLingeringApply(
            Entity source,
            @Nullable Entity indirectSource,
            EntityPlayerMP player,
            List<PotionEffect> effects) {
        return applyGroupEffects("LINGERING_APPLY", source, indirectSource, player, effects, 0.5D, false);
    }

    public static int computeSplashDuration(int baseDuration, double scaleFactor) {
        return (int) (scaleFactor * (double) baseDuration + 0.5D);
    }

    public static boolean shouldEmitPassiveFeedback(long lastSentMs, long nowMs) {
        return lastSentMs < 0L || nowMs < lastSentMs || (nowMs - lastSentMs) >= PASSIVE_FEEDBACK_COOLDOWN_MS;
    }

    public static boolean shouldSuppressInstantHealing(
            boolean recipientUndead,
            int healingCooldownSeconds,
            boolean healingCooldownActive) {
        return !recipientUndead && healingCooldownSeconds > 0 && healingCooldownActive;
    }

    /**
     * Pure decision boundary for a splash or lingering effect group on one recipient.
     * Computes group slot admission, healing suppression, diagnostic breakdowns, and whether
     * at least one effect in the pulse applies (which governs lingering cloud shrinkage).
     */
    public static GroupPulsePlan planGroupPulse(
            List<EffectCandidate> candidates,
            Set<String> occupiedPotionSlots,
            Map<String, ActiveEffectSnapshot> activeSnapshots,
            EffectClassificationPolicy classificationPolicy,
            boolean capEnabled,
            int maxCountedEffects,
            boolean recipientUndead,
            int healingCooldownSeconds,
            boolean healingCooldownActive) {
        List<EffectCandidate> lastingCandidates = new ArrayList<>();
        for (EffectCandidate candidate : candidates) {
            if (!candidate.isInstant()) {
                lastingCandidates.add(candidate);
            }
        }
        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                lastingCandidates,
                occupiedPotionSlots,
                activeSnapshots,
                classificationPolicy,
                capEnabled,
                maxCountedEffects
        );
        boolean suppressHealing = shouldSuppressInstantHealing(
                recipientUndead,
                healingCooldownSeconds,
                healingCooldownActive
        );
        boolean anyApplicable = false;
        boolean healingBlocked = false;
        for (EffectCandidate candidate : candidates) {
            if (candidate.isInstant()) {
                if ("minecraft:instant_health".equals(candidate.getEffectId()) && !recipientUndead) {
                    if (suppressHealing) {
                        healingBlocked = true;
                    } else {
                        anyApplicable = true;
                    }
                } else {
                    anyApplicable = true;
                }
            } else if (eval.shouldApplyEffect(candidate)) {
                anyApplicable = true;
            }
        }
        List<String> admittedCounted = eval.areNewCountedEffectsAdmitted()
                ? new ArrayList<>(eval.getNewCountedEffectIds())
                : Collections.<String>emptyList();
        List<String> rejectedCounted = eval.areNewCountedEffectsAdmitted()
                ? Collections.<String>emptyList()
                : new ArrayList<>(eval.getNewCountedEffectIds());
        List<String> refreshedCounted = new ArrayList<>(eval.getRefreshedCountedEffectIds());
        return new GroupPulsePlan(
                eval,
                anyApplicable,
                healingBlocked,
                admittedCounted,
                rejectedCounted,
                refreshedCounted
        );
    }

    private static boolean applyGroupEffects(
            String eventType,
            Entity source,
            @Nullable Entity indirectSource,
            EntityPlayerMP player,
            List<PotionEffect> rawEffects,
            double instantScale,
            boolean applySplashScaling) {
        if (!PlayerPotionStateManager.isManagedPlayer(player) || rawEffects == null || rawEffects.isEmpty()) {
            return false;
        }
        long now = PlayerPotionStateManager.nowEpochMs();
        GameplaySettings settings = GameplayConfig.get();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(player);

        List<ScaledEffect> activeBatch = new ArrayList<>(rawEffects.size());
        List<EffectCandidate> allCandidates = new ArrayList<>(rawEffects.size());
        for (PotionEffect effect : rawEffects) {
            if (effect == null || effect.getPotion() == null) {
                continue;
            }
            Potion potion = effect.getPotion();
            String id = PlayerPotionStateManager.getPotionId(potion);
            if (potion.isInstant()) {
                EffectCandidate candidate = id != null
                        ? new EffectCandidate(id, 0, effect.getAmplifier(), potion.isBadEffect(), true)
                        : null;
                if (candidate != null) {
                    allCandidates.add(candidate);
                }
                activeBatch.add(new ScaledEffect(effect, potion, id, 0, candidate));
            } else {
                int duration = applySplashScaling
                        ? computeSplashDuration(effect.getDuration(), instantScale)
                        : effect.getDuration();
                if (applySplashScaling && duration <= 20) {
                    continue;
                }
                EffectCandidate candidate = id != null
                        ? new EffectCandidate(id, duration, effect.getAmplifier(), potion.isBadEffect(), false)
                        : null;
                if (candidate != null) {
                    allCandidates.add(candidate);
                }
                activeBatch.add(new ScaledEffect(effect, potion, id, duration, candidate));
            }
        }

        if (activeBatch.isEmpty()) {
            return false;
        }

        Map<String, ActiveEffectSnapshot> activeSnapshots = PlayerPotionStateManager.collectActiveEffectSnapshots(player);
        boolean healingCooldownActive = state.getCooldownState().isActive(CooldownType.HEALING, now);
        GroupPulsePlan plan = planGroupPulse(
                allCandidates,
                state.getAllowanceState().getOccupiedEffectIds(),
                activeSnapshots,
                settings.getClassificationPolicy(),
                settings.isEffectCapEnabled(),
                settings.getMaxCountedEffects(),
                player.isEntityUndead(),
                settings.getHealingCooldownSeconds(),
                healingCooldownActive
        );
        AllowanceEvaluation eval = plan.getEvaluation();

        boolean anyApplied = false;
        boolean healed = false;
        boolean healingBlocked = plan.isHealingBlocked();
        long healingRemainingMs = healingBlocked
                ? state.getCooldownState().getRemainingMs(CooldownType.HEALING, now)
                : 0L;
        boolean stateChanged = false;

        for (ScaledEffect entry : activeBatch) {
            if (entry.potion.isInstant()) {
                if (isPotionInstantHealing(entry.potion, player)) {
                    if (healingBlocked) {
                        continue;
                    }
                    anyApplied = true;
                    if (applyInstantHealingAndDetectRestore(
                            entry.potion,
                            source,
                            indirectSource,
                            player,
                            entry.original.getAmplifier(),
                            instantScale)) {
                        healed = true;
                    }
                } else {
                    entry.potion.affectEntity(source, indirectSource, player, entry.original.getAmplifier(), instantScale);
                    anyApplied = true;
                }
            } else {
                if (entry.candidate != null && !eval.shouldApplyEffect(entry.candidate)) {
                    continue;
                }
                PotionEffect appliedEffect = applySplashScaling
                        ? new PotionEffect(
                                entry.potion,
                                entry.duration,
                                entry.original.getAmplifier(),
                                entry.original.getIsAmbient(),
                                entry.original.doesShowParticles())
                        : new PotionEffect(entry.original);
                player.addPotionEffect(appliedEffect);
                anyApplied = true;
                if (entry.candidate != null && eval.shouldTrackContribution(entry.candidate)) {
                    if (recordTrackedContribution(player, state, entry.potion, entry.id, entry.duration, entry.original.getAmplifier())) {
                        stateChanged = true;
                    }
                }
            }
        }

        boolean healingStarted = false;
        if (healed) {
            healingStarted = state.getCooldownState().startCooldown(
                    CooldownType.HEALING,
                    settings.getHealingCooldownSeconds(),
                    now
            );
            if (healingStarted) {
                stateChanged = true;
            }
        }

        if (stateChanged) {
            PlayerPotionStateManager.persistAndSync(player, state, now);
        }

        if (eval.isBlockedByCap()) {
            sendThrottledPassiveActionBar(
                    player,
                    now,
                    "osmp.actionbar.blocked.cap",
                    Integer.valueOf(eval.getOccupiedBefore()),
                    Integer.valueOf(eval.getMaxSlots())
            );
        } else if (healingBlocked) {
            sendThrottledPassiveActionBar(
                    player,
                    now,
                    "osmp.actionbar.blocked.healing",
                    Long.valueOf(formatRemainingSecondsCeil(healingRemainingMs))
            );
        }

        DiagnosticLogger.logTransition(
                player.getName(),
                eventType,
                "anyApplied=" + anyApplied
                        + " admitted=" + plan.getAdmittedCountedIds()
                        + " rejected=" + plan.getRejectedCountedIds()
                        + " refreshed=" + plan.getRefreshedCountedIds()
                        + " healingBlocked=" + healingBlocked
                        + " healingStarted=" + healingStarted
                        + " occupied=" + state.getAllowanceState().getOccupiedCount()
                        + "/" + settings.getMaxCountedEffects()
        );
        return anyApplied;
    }

    private static boolean recordTrackedContribution(
            EntityPlayerMP player,
            PlayerRestrictionState state,
            Potion potion,
            String id,
            int duration,
            int amplifier) {
        PotionEffect active = player.getActivePotionEffect(potion);
        if (active == null || active.getDuration() <= 0) {
            return false;
        }
        PotionContribution before = state.getAllowanceState().getContribution(id);
        int prevTicks = before != null ? before.getRemainingTicks() : -1;
        int prevAmp = before != null ? before.getAmplifier() : -1;
        state.getAllowanceState().recordContribution(id, duration, amplifier);
        PotionContribution after = state.getAllowanceState().getContribution(id);
        if (after == null) {
            return false;
        }
        after.clampToActiveDuration(active.getDuration());
        return before == null || after.getRemainingTicks() != prevTicks || after.getAmplifier() != prevAmp;
    }

    private static void sendThrottledPassiveActionBar(
            EntityPlayerMP player,
            long now,
            String translationKey,
            Object... args) {
        UUID uuid = player.getUniqueID();
        Long last = LAST_PASSIVE_FEEDBACK_MS.get(uuid);
        long lastMs = last != null ? last.longValue() : -1L;
        if (!shouldEmitPassiveFeedback(lastMs, now)) {
            return;
        }
        LAST_PASSIVE_FEEDBACK_MS.put(uuid, Long.valueOf(now));
        sendActionBar(player, translationKey, args);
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
        PlayerPotionStateManager.sendActionBar(player, translationKey, args);
    }

    public static long formatRemainingSecondsCeil(long remainingMs) {
        return PlayerPotionStateManager.formatRemainingSecondsCeil(remainingMs);
    }

    /**
     * Pure decision boundary for drinkable potion eligibility, including concurrent dual potion+mana checks.
     */
    public static DrinkCheckResult planDrinkEligibility(
            @Nullable String itemId,
            List<EffectCandidate> candidates,
            boolean recipientUndead,
            PlayerRestrictionState state,
            Map<String, ActiveEffectSnapshot> activeSnapshots,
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

        if (settings.getHealingCooldownSeconds() > 0 && containsInstantHealthCandidate(candidates, recipientUndead)) {
            long healRem = state.getCooldownState().getRemainingMs(CooldownType.HEALING, now);
            if (healRem > 0L) {
                return DrinkCheckResult.blocked(
                        "HEALING_COOLDOWN",
                        "osmp.actionbar.blocked.healing",
                        Long.valueOf(formatRemainingSecondsCeil(healRem))
                );
            }
        }

        long manaRem = ManaConsumableService.getBlockingManaRemainingMs(itemId, state, settings, now);
        if (manaRem > 0L) {
            return DrinkCheckResult.blocked(
                    "MANA_COOLDOWN",
                    "osmp.actionbar.blocked.mana",
                    Long.valueOf(formatRemainingSecondsCeil(manaRem))
            );
        }

        AllowanceEvaluation eval = AllowanceEvaluator.evaluate(
                candidates,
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

    private static DrinkCheckResult checkDrinkEligibility(
            EntityPlayerMP player,
            ItemStack stack,
            List<PotionEffect> effects,
            PlayerRestrictionState state,
            GameplaySettings settings,
            long now) {
        return planDrinkEligibility(
                ManaConsumableService.getItemId(stack.getItem()),
                toCandidates(effects),
                player.isEntityUndead(),
                state,
                PlayerPotionStateManager.collectActiveEffectSnapshots(player),
                settings,
                now
        );
    }

    private static boolean containsInstantHealthCandidate(List<EffectCandidate> candidates, boolean recipientUndead) {
        if (recipientUndead) {
            return false;
        }
        for (EffectCandidate candidate : candidates) {
            if (candidate.isInstant() && "minecraft:instant_health".equals(candidate.getEffectId())) {
                return true;
            }
        }
        return false;
    }

    public static final class DrinkCheckResult {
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

    private static final class ScaledEffect {
        final PotionEffect original;
        final Potion potion;
        final String id;
        final int duration;
        final EffectCandidate candidate;

        private ScaledEffect(PotionEffect original, Potion potion, String id, int duration, EffectCandidate candidate) {
            this.original = original;
            this.potion = potion;
            this.id = id;
            this.duration = duration;
            this.candidate = candidate;
        }
    }

    public static final class GroupPulsePlan {
        private final AllowanceEvaluation evaluation;
        private final boolean anyEffectApplicable;
        private final boolean healingBlocked;
        private final List<String> admittedCountedIds;
        private final List<String> rejectedCountedIds;
        private final List<String> refreshedCountedIds;

        private GroupPulsePlan(
                AllowanceEvaluation evaluation,
                boolean anyEffectApplicable,
                boolean healingBlocked,
                List<String> admittedCountedIds,
                List<String> rejectedCountedIds,
                List<String> refreshedCountedIds) {
            this.evaluation = evaluation;
            this.anyEffectApplicable = anyEffectApplicable;
            this.healingBlocked = healingBlocked;
            this.admittedCountedIds = Collections.unmodifiableList(admittedCountedIds);
            this.rejectedCountedIds = Collections.unmodifiableList(rejectedCountedIds);
            this.refreshedCountedIds = Collections.unmodifiableList(refreshedCountedIds);
        }

        public AllowanceEvaluation getEvaluation() {
            return evaluation;
        }

        public boolean isAnyEffectApplicable() {
            return anyEffectApplicable;
        }

        public boolean isHealingBlocked() {
            return healingBlocked;
        }

        public List<String> getAdmittedCountedIds() {
            return admittedCountedIds;
        }

        public List<String> getRejectedCountedIds() {
            return rejectedCountedIds;
        }

        public List<String> getRefreshedCountedIds() {
            return refreshedCountedIds;
        }
    }
}
