package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.CommonProxy;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side proxy handling client-thread synchronization and active-hand cancellation on blocked use.
 */
@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {
    @Override
    public void scheduleClientSync(final SyncSnapshot snapshot, final boolean resetActiveHand) {
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                Minecraft mc = Minecraft.getMinecraft();
                if (resetActiveHand && mc.player != null) {
                    mc.player.resetActiveHand();
                }
            }
        });
    }
}
