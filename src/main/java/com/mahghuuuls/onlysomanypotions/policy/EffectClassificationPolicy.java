package com.mahghuuuls.onlysomanypotions.policy;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Authoritative rule deciding whether a potion-sourced effect is a counted effect.
 */
public final class EffectClassificationPolicy {
    private final Set<String> includedEffects;
    private final Set<String> excludedEffects;
    private final Set<String> conflictingEffects;

    public EffectClassificationPolicy(Set<String> includedEffects, Set<String> excludedEffects) {
        Set<String> inc = new HashSet<>();
        if (includedEffects != null) {
            inc.addAll(includedEffects);
        }
        Set<String> exc = new HashSet<>();
        if (excludedEffects != null) {
            exc.addAll(excludedEffects);
        }
        Set<String> conflicts = new HashSet<>(inc);
        conflicts.retainAll(exc);

        inc.removeAll(conflicts);
        exc.removeAll(conflicts);

        this.includedEffects = Collections.unmodifiableSet(inc);
        this.excludedEffects = Collections.unmodifiableSet(exc);
        this.conflictingEffects = Collections.unmodifiableSet(conflicts);
    }

    public static EffectClassificationPolicy defaults() {
        return new EffectClassificationPolicy(Collections.<String>emptySet(), Collections.<String>emptySet());
    }

    public boolean isCounted(EffectCandidate candidate) {
        if (candidate == null || candidate.isInstant()) {
            return false;
        }
        String id = candidate.getEffectId();
        if (includedEffects.contains(id)) {
            return true;
        }
        if (excludedEffects.contains(id)) {
            return false;
        }
        return !candidate.isBadEffect();
    }

    public Set<String> getIncludedEffects() {
        return includedEffects;
    }

    public Set<String> getExcludedEffects() {
        return excludedEffects;
    }

    public Set<String> getConflictingEffects() {
        return conflictingEffects;
    }
}
