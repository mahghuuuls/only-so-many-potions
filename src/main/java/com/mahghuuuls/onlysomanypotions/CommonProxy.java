package com.mahghuuuls.onlysomanypotions;

import com.mahghuuuls.onlysomanypotions.network.SyncSnapshot;
import java.io.File;

/**
 * Side-safe proxy base used on dedicated servers; client subclass overrides rendering and config hooks.
 */
public class CommonProxy {
    public void preInit(File configDir) {
        // Server has no client HUD configuration or overlay renderer.
    }

    public void scheduleClientSync(SyncSnapshot snapshot, boolean resetActiveHand) {
        // No-op on dedicated server.
    }
}
