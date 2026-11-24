package com.mahghuuuls.onlysomanypotions.state;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/**
 * Versioned NBT serializer for per-player potion contributions and wall-clock cooldowns.
 */
public final class RestrictionNbtCodec {
    public static final String ROOT_TAG = "onlysomanypotions";
    public static final int SCHEMA_VERSION = 1;

    private static final String KEY_SCHEMA = "schemaVersion";
    private static final String KEY_COOLDOWNS = "cooldowns";
    private static final String KEY_EXPIRES_AT = "expiresAtEpochMs";
    private static final String KEY_ORIGINAL_DURATION = "originalDurationMs";
    private static final String KEY_CONTRIBUTIONS = "contributions";
    private static final String KEY_EFFECT_ID = "effectId";
    private static final String KEY_REMAINING_TICKS = "remainingTicks";
    private static final String KEY_AMPLIFIER = "amplifier";

    private RestrictionNbtCodec() {
    }

    public static NBTTagCompound write(PlayerRestrictionState state, long nowEpochMs) {
        NBTTagCompound root = new NBTTagCompound();
        root.setInteger(KEY_SCHEMA, SCHEMA_VERSION);

        NBTTagCompound cooldownsTag = new NBTTagCompound();
        for (CooldownType type : CooldownType.values()) {
            CooldownEntry entry = state.getCooldownState().getEntry(type);
            if (entry != null && entry.isActive(nowEpochMs)) {
                long remaining = entry.getRemainingMs(nowEpochMs);
                NBTTagCompound entryTag = new NBTTagCompound();
                entryTag.setLong(KEY_EXPIRES_AT, nowEpochMs + remaining);
                entryTag.setLong(KEY_ORIGINAL_DURATION, entry.getOriginalDurationMs());
                cooldownsTag.setTag(type.getKey(), entryTag);
            }
        }
        root.setTag(KEY_COOLDOWNS, cooldownsTag);

        NBTTagList contribList = new NBTTagList();
        for (PotionContribution contribution : state.getAllowanceState().getContributionsList()) {
            if (contribution.getRemainingTicks() > 0) {
                NBTTagCompound item = new NBTTagCompound();
                item.setString(KEY_EFFECT_ID, contribution.getEffectId());
                item.setInteger(KEY_REMAINING_TICKS, contribution.getRemainingTicks());
                item.setInteger(KEY_AMPLIFIER, contribution.getAmplifier());
                contribList.appendTag(item);
            }
        }
        root.setTag(KEY_CONTRIBUTIONS, contribList);
        return root;
    }

    public static PlayerRestrictionState read(NBTTagCompound root, long nowEpochMs) {
        return read(root, nowEpochMs, null);
    }

    public static PlayerRestrictionState read(
            NBTTagCompound root,
            long nowEpochMs,
            @Nullable List<String> anomalies) {
        PlayerRestrictionState state = new PlayerRestrictionState();
        if (root == null) {
            return state;
        }
        if (!root.isEmpty()) {
            if (!root.hasKey(KEY_SCHEMA, Constants.NBT.TAG_ANY_NUMERIC)) {
                recordAnomaly(anomalies, "missing schemaVersion");
            } else {
                int schema = root.getInteger(KEY_SCHEMA);
                if (schema != SCHEMA_VERSION) {
                    recordAnomaly(anomalies, "unexpected schemaVersion=" + schema);
                }
            }
        }
        if (root.hasKey(KEY_COOLDOWNS, Constants.NBT.TAG_COMPOUND)) {
            NBTTagCompound cooldownsTag = root.getCompoundTag(KEY_COOLDOWNS);
            for (String key : cooldownsTag.getKeySet()) {
                CooldownType type = CooldownType.fromKey(key);
                if (type == null) {
                    recordAnomaly(anomalies, "discarded unknown cooldown key '" + key + "'");
                    continue;
                }
                if (!cooldownsTag.hasKey(key, Constants.NBT.TAG_COMPOUND)) {
                    recordAnomaly(anomalies, "discarded non-compound cooldown '" + key + "'");
                    continue;
                }
                NBTTagCompound entryTag = cooldownsTag.getCompoundTag(key);
                long expiresAt = entryTag.getLong(KEY_EXPIRES_AT);
                long originalDuration = entryTag.getLong(KEY_ORIGINAL_DURATION);
                if (originalDuration <= 0L) {
                    recordAnomaly(anomalies, "discarded cooldown '" + key + "' with non-positive originalDurationMs=" + originalDuration);
                    continue;
                }
                long clampedDuration = CooldownEntry.clampDuration(originalDuration);
                if (originalDuration > CooldownEntry.MAX_COOLDOWN_MS) {
                    recordAnomaly(anomalies, "clamped cooldown '" + key + "' originalDurationMs from " + originalDuration + " to " + clampedDuration);
                }
                CooldownEntry entry = new CooldownEntry(expiresAt, clampedDuration);
                if (expiresAt > nowEpochMs) {
                    long rawDelta = expiresAt - nowEpochMs;
                    if (rawDelta < 0L || rawDelta > clampedDuration) {
                        recordAnomaly(anomalies, "clamped cooldown '" + key + "' expiration to originalDurationMs=" + clampedDuration);
                    }
                }
                state.getCooldownState().setEntry(type, entry, nowEpochMs);
            }
        }
        if (root.hasKey(KEY_CONTRIBUTIONS, Constants.NBT.TAG_LIST)) {
            NBTTagList contribList = root.getTagList(KEY_CONTRIBUTIONS, Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < contribList.tagCount(); i++) {
                NBTTagCompound item = contribList.getCompoundTagAt(i);
                String effectId = item.getString(KEY_EFFECT_ID);
                int remainingTicks = item.getInteger(KEY_REMAINING_TICKS);
                int amplifier = item.getInteger(KEY_AMPLIFIER);
                if (effectId == null || effectId.isEmpty() || remainingTicks <= 0) {
                    recordAnomaly(anomalies, "discarded malformed contribution index=" + i + " effectId='" + effectId + "' remainingTicks=" + remainingTicks);
                    continue;
                }
                int clampedAmp = Math.max(0, amplifier);
                if (amplifier < 0) {
                    recordAnomaly(anomalies, "clamped negative amplifier for '" + effectId + "' from " + amplifier + " to 0");
                }
                state.getAllowanceState().putRestoredContribution(
                        new PotionContribution(effectId, remainingTicks, clampedAmp)
                );
            }
        }
        return state;
    }

    private static void recordAnomaly(@Nullable List<String> anomalies, String message) {
        if (anomalies != null) {
            anomalies.add(message);
        }
    }
}
