package com.mahghuuuls.onlysomanypotions.network;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class SPacketRestrictionSync implements IMessage {
    public static final int MAX_SYNC_LIST_ENTRIES = 512;

    private boolean capEnabled;
    private int maxCountedEffects;
    private List<SyncSnapshot.ContributionView> contributions = new ArrayList<>();
    private long drinkingRemainingMs;
    private long healingRemainingMs;
    private long manaRemainingMs;
    private long drinkingDurationMs;
    private long healingDurationMs;
    private long manaDurationMs;
    private Set<String> includedEffects = new LinkedHashSet<>();
    private Set<String> excludedEffects = new LinkedHashSet<>();
    private Set<String> activeManaConsumables = new LinkedHashSet<>();
    private boolean resetActiveHand;

    public SPacketRestrictionSync() {
    }

    public SPacketRestrictionSync(SyncSnapshot snapshot) {
        this(snapshot, false);
    }

    public SPacketRestrictionSync(SyncSnapshot snapshot, boolean resetActiveHand) {
        this.capEnabled = snapshot.isCapEnabled();
        this.maxCountedEffects = snapshot.getMaxCountedEffects();
        this.contributions = new ArrayList<>(snapshot.getContributions());
        this.drinkingRemainingMs = snapshot.getDrinkingRemainingMs();
        this.healingRemainingMs = snapshot.getHealingRemainingMs();
        this.manaRemainingMs = snapshot.getManaRemainingMs();
        this.drinkingDurationMs = snapshot.getDrinkingDurationMs();
        this.healingDurationMs = snapshot.getHealingDurationMs();
        this.manaDurationMs = snapshot.getManaDurationMs();
        this.includedEffects = new LinkedHashSet<>(snapshot.getIncludedEffects());
        this.excludedEffects = new LinkedHashSet<>(snapshot.getExcludedEffects());
        this.activeManaConsumables = new LinkedHashSet<>(snapshot.getActiveManaConsumables());
        this.resetActiveHand = resetActiveHand;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.capEnabled = buf.readBoolean();
        this.maxCountedEffects = buf.readInt();
        int count = Math.max(0, Math.min(256, buf.readInt()));
        this.contributions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String effectId = ByteBufUtils.readUTF8String(buf);
            int remainingTicks = buf.readInt();
            this.contributions.add(new SyncSnapshot.ContributionView(effectId, remainingTicks));
        }
        this.drinkingRemainingMs = Math.max(0L, buf.readLong());
        this.healingRemainingMs = Math.max(0L, buf.readLong());
        this.manaRemainingMs = Math.max(0L, buf.readLong());
        this.drinkingDurationMs = Math.max(0L, buf.readLong());
        this.healingDurationMs = Math.max(0L, buf.readLong());
        this.manaDurationMs = Math.max(0L, buf.readLong());
        this.includedEffects = readStringSet(buf);
        this.excludedEffects = readStringSet(buf);
        this.activeManaConsumables = readStringSet(buf);
        this.resetActiveHand = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(this.capEnabled);
        buf.writeInt(this.maxCountedEffects);
        buf.writeInt(this.contributions.size());
        for (SyncSnapshot.ContributionView view : this.contributions) {
            ByteBufUtils.writeUTF8String(buf, view.getEffectId());
            buf.writeInt(view.getRemainingTicks());
        }
        buf.writeLong(this.drinkingRemainingMs);
        buf.writeLong(this.healingRemainingMs);
        buf.writeLong(this.manaRemainingMs);
        buf.writeLong(this.drinkingDurationMs);
        buf.writeLong(this.healingDurationMs);
        buf.writeLong(this.manaDurationMs);
        writeStringSet(buf, this.includedEffects);
        writeStringSet(buf, this.excludedEffects);
        writeStringSet(buf, this.activeManaConsumables);
        buf.writeBoolean(this.resetActiveHand);
    }

    private static Set<String> readStringSet(ByteBuf buf) {
        int count = Math.max(0, Math.min(MAX_SYNC_LIST_ENTRIES, buf.readInt()));
        Set<String> set = new LinkedHashSet<>(count);
        for (int i = 0; i < count; i++) {
            set.add(ByteBufUtils.readUTF8String(buf));
        }
        return set;
    }

    private static void writeStringSet(ByteBuf buf, Set<String> values) {
        int limit = Math.min(MAX_SYNC_LIST_ENTRIES, values.size());
        buf.writeInt(limit);
        int written = 0;
        for (String value : values) {
            if (written >= limit) {
                break;
            }
            ByteBufUtils.writeUTF8String(buf, value != null ? value : "");
            written++;
        }
    }

    public boolean shouldResetActiveHand() {
        return resetActiveHand;
    }

    public SyncSnapshot toSnapshot() {
        return new SyncSnapshot(
                capEnabled,
                maxCountedEffects,
                contributions,
                drinkingRemainingMs,
                healingRemainingMs,
                manaRemainingMs,
                drinkingDurationMs,
                healingDurationMs,
                manaDurationMs,
                includedEffects,
                excludedEffects,
                activeManaConsumables
        );
    }

    public static class Handler implements IMessageHandler<SPacketRestrictionSync, IMessage> {
        @Override
        public IMessage onMessage(SPacketRestrictionSync message, MessageContext ctx) {
            final SyncSnapshot snapshot = message.toSnapshot();
            final boolean resetHand = message.shouldResetActiveHand();
            OnlySoManyPotionsMod.proxy.scheduleClientSync(snapshot, resetHand);
            return null;
        }
    }
}
