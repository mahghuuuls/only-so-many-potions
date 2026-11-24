package com.mahghuuuls.onlysomanypotions.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tracks all currently occupied potion slots for one player, independent of non-potion effects.
 */
public final class PotionAllowanceState {
    private final LinkedHashMap<String, PotionContribution> contributions = new LinkedHashMap<>();

    public int getOccupiedCount() {
        return contributions.size();
    }

    public boolean hasSlot(String effectId) {
        return contributions.containsKey(effectId);
    }

    public Set<String> getOccupiedEffectIds() {
        return Collections.unmodifiableSet(contributions.keySet());
    }

    public PotionContribution getContribution(String effectId) {
        return contributions.get(effectId);
    }

    public List<PotionContribution> getContributionsList() {
        return Collections.unmodifiableList(new ArrayList<>(contributions.values()));
    }

    public void recordContribution(String effectId, int durationTicks, int amplifier) {
        if (effectId == null || durationTicks <= 0) {
            return;
        }
        PotionContribution existing = contributions.get(effectId);
        if (existing == null) {
            contributions.put(effectId, new PotionContribution(effectId, durationTicks, amplifier));
        } else {
            existing.combineWithIncoming(durationTicks, amplifier);
        }
    }

    public void putRestoredContribution(PotionContribution contribution) {
        if (contribution == null || contribution.getRemainingTicks() <= 0) {
            return;
        }
        contributions.put(contribution.getEffectId(), contribution);
    }

    /**
     * Advances potion-derived timers by one server tick and frees any slot whose
     * potion duration expired or whose underlying effect is no longer active on the player.
     * Returns the list of effect IDs freed during this tick.
     */
    public List<String> tickAndReconcile(Map<String, Integer> activeEffectDurations) {
        return reconcile(activeEffectDurations, true);
    }

    /**
     * Reconciles persisted contributions on login or respawn without ticking down a frame.
     * Removes effects that are no longer active and clamps surviving ones to active duration.
     */
    public List<String> reconcileWithoutTick(Map<String, Integer> activeEffectDurations) {
        return reconcile(activeEffectDurations, false);
    }

    private List<String> reconcile(Map<String, Integer> activeEffectDurations, boolean decrementTick) {
        if (contributions.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> freed = new ArrayList<>();
        Iterator<Map.Entry<String, PotionContribution>> iterator = contributions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, PotionContribution> entry = iterator.next();
            String id = entry.getKey();
            PotionContribution contribution = entry.getValue();
            Integer activeDuration = activeEffectDurations.get(id);
            if (activeDuration == null || activeDuration.intValue() <= 0) {
                iterator.remove();
                freed.add(id);
                continue;
            }
            if (decrementTick) {
                contribution.decrementTick();
            }
            contribution.clampToActiveDuration(activeDuration.intValue());
            if (contribution.getRemainingTicks() <= 0) {
                iterator.remove();
                freed.add(id);
            }
        }
        return freed;
    }

    public boolean clearAll() {
        if (contributions.isEmpty()) {
            return false;
        }
        contributions.clear();
        return true;
    }
}
