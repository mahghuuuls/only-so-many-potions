package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.CommonProxy;
import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side proxy registering client HUD config, HUD overlay renderer, disconnect cleanup, and sync handling.
 */
@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {
    @Override
    public void preInit(File configDir) {
        ClientHudConfig.init(configDir);
        MinecraftForge.EVENT_BUS.register(HudOverlayRenderer.getInstance());
        MinecraftForge.EVENT_BUS.register(new ClientEventHandler());
    }

    @Override
    public void scheduleClientSync(final SyncSnapshot snapshot, final boolean resetActiveHand) {
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                ClientRestrictionState.getInstance().applySync(snapshot);
                Minecraft mc = Minecraft.getMinecraft();
                if (resetActiveHand && mc.player != null) {
                    mc.player.resetActiveHand();
                }
            }
        });
    }
}
