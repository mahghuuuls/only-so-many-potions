package com.mahghuuuls.onlysomanypotions.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.jupiter.api.Test;

class RestrictionNbtCodecTest {
    @Test
    void roundTripsCooldownsAndContributionsAcrossRestartAndClampsClockJumps() {
        long t0 = 1_700_000_000_000L;
        PlayerRestrictionState original = new PlayerRestrictionState();
        original.getCooldownState().startCooldown(CooldownType.DRINKING, 30, t0);
        original.getCooldownState().startCooldown(CooldownType.MANA, 45, t0);
        original.getAllowanceState().recordContribution("minecraft:speed", 1200, 1);

        NBTTagCompound tag = RestrictionNbtCodec.write(original, t0);

        // Simulate 20 seconds of offline server downtime
        long tAfterDowntime = t0 + 20_000L;
        PlayerRestrictionState restored = RestrictionNbtCodec.read(tag, tAfterDowntime);

        assertEquals(10_000L, restored.getCooldownState().getRemainingMs(CooldownType.DRINKING, tAfterDowntime));
        assertEquals(25_000L, restored.getCooldownState().getRemainingMs(CooldownType.MANA, tAfterDowntime));
        assertFalse(restored.getCooldownState().isActive(CooldownType.HEALING, tAfterDowntime));
        assertEquals(1, restored.getAllowanceState().getOccupiedCount());
        assertEquals(1200, restored.getAllowanceState().getContribution("minecraft:speed").getRemainingTicks());
        assertEquals(1, restored.getAllowanceState().getContribution("minecraft:speed").getAmplifier());

        // Simulate severe backward system clock jump (5 hours earlier)
        long tClockBackward = t0 - 18_000_000L;
        PlayerRestrictionState clamped = RestrictionNbtCodec.read(tag, tClockBackward);
        assertEquals(30_000L, clamped.getCooldownState().getRemainingMs(CooldownType.DRINKING, tClockBackward));
        assertEquals(45_000L, clamped.getCooldownState().getRemainingMs(CooldownType.MANA, tClockBackward));
    }

    @Test
    void handlesNullAndEmptyTagsSafely() {
        long t0 = 1_700_000_000_000L;
        PlayerRestrictionState fromNull = RestrictionNbtCodec.read(null, t0);
        assertEquals(0, fromNull.getAllowanceState().getOccupiedCount());
        assertFalse(fromNull.getCooldownState().isActive(CooldownType.DRINKING, t0));

        PlayerRestrictionState fromEmpty = RestrictionNbtCodec.read(new NBTTagCompound(), t0);
        assertTrue(fromEmpty.getAllowanceState().getContributionsList().isEmpty());
    }

    @Test
    void reportsAnomaliesAndClampsOrDiscardsMalformedNbtRecords() {
        long t0 = 1_700_000_000_000L;
        NBTTagCompound root = new NBTTagCompound();
        root.setInteger("schemaVersion", 99);

        NBTTagCompound cooldowns = new NBTTagCompound();
        NBTTagCompound badKey = new NBTTagCompound();
        badKey.setLong("expiresAtEpochMs", t0 + 5_000L);
        badKey.setLong("originalDurationMs", 5_000L);
        cooldowns.setTag("bogus_cd", badKey);

        NBTTagCompound zeroDur = new NBTTagCompound();
        zeroDur.setLong("expiresAtEpochMs", t0 + 10_000L);
        zeroDur.setLong("originalDurationMs", -5L);
        cooldowns.setTag("healing", zeroDur);

        NBTTagCompound hugeDrink = new NBTTagCompound();
        hugeDrink.setLong("expiresAtEpochMs", t0 + 99_999_999L);
        hugeDrink.setLong("originalDurationMs", 9_999_999L);
        cooldowns.setTag("drinking", hugeDrink);
        root.setTag("cooldowns", cooldowns);

        NBTTagList contributions = new NBTTagList();
        NBTTagCompound badContrib = new NBTTagCompound();
        badContrib.setString("effectId", "");
        badContrib.setInteger("remainingTicks", 0);
        contributions.appendTag(badContrib);

        NBTTagCompound negAmp = new NBTTagCompound();
        negAmp.setString("effectId", "minecraft:speed");
        negAmp.setInteger("remainingTicks", 200);
        negAmp.setInteger("amplifier", -3);
        contributions.appendTag(negAmp);
        root.setTag("contributions", contributions);

        List<String> anomalies = new ArrayList<>();
        PlayerRestrictionState restored = RestrictionNbtCodec.read(root, t0, anomalies);

        assertFalse(restored.getCooldownState().isActive(CooldownType.HEALING, t0));
        assertEquals(CooldownEntry.MAX_COOLDOWN_MS, restored.getCooldownState().getRemainingMs(CooldownType.DRINKING, t0));
        assertEquals(1, restored.getAllowanceState().getOccupiedCount());
        assertEquals(0, restored.getAllowanceState().getContribution("minecraft:speed").getAmplifier());
        assertTrue(anomalies.size() >= 5, "Expected anomaly messages for schema, unknown key, negative duration, clamped cooldown, bad contribution, and negative amplifier; got " + anomalies);
    }
}
