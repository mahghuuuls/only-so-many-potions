package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import java.util.Arrays;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Immutable synthetic HUD sample snapshot completely decoupled from live gameplay restriction state.
 */
@SideOnly(Side.CLIENT)
public final class SamplePreviewState {
    private static final HudRenderData SAMPLE = new HudRenderData(
            true,
            true,
            true,
            3,
            Arrays.asList(
                    new HudRenderData.EffectEntry("minecraft:speed", 2900),
                    new HudRenderData.EffectEntry("minecraft:strength", 1700)
            ),
            Arrays.asList(
                    new HudRenderData.CooldownEntry(HudRenderData.CooldownKind.DRINKING, 18_000L),
                    new HudRenderData.CooldownEntry(HudRenderData.CooldownKind.HEALING, 24_000L),
                    new HudRenderData.CooldownEntry(HudRenderData.CooldownKind.MANA, 12_000L)
            )
    );

    private SamplePreviewState() {
    }

    public static HudRenderData get() {
        return SAMPLE;
    }
}
