package com.mahghuuuls.onlysomanypotions.network;

import com.mahghuuuls.onlysomanypotions.Tags;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public final class NetworkHandler {
    private static SimpleNetworkWrapper channel;

    private NetworkHandler() {
    }

    public static void init() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(Tags.MOD_ID);
        channel.registerMessage(SPacketRestrictionSync.Handler.class, SPacketRestrictionSync.class, 0, Side.CLIENT);
    }

    public static void sendSync(EntityPlayerMP player, SyncSnapshot snapshot) {
        sendSync(player, snapshot, false);
    }

    public static void sendSync(EntityPlayerMP player, SyncSnapshot snapshot, boolean resetActiveHand) {
        if (channel == null || player == null || player instanceof FakePlayer || player.connection == null) {
            return;
        }
        channel.sendTo(new SPacketRestrictionSync(snapshot, resetActiveHand), player);
    }
}
