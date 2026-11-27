package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Objects;

/**
 * Immutable snapshot of all client-local HUD and item cooldown overlay settings.
 */
public final class ClientHudSettings {
    private final boolean hudEnabled;
    private final boolean keepPanelsOnScreen;
    private final boolean itemCooldownOverlayEnabled;
    private final EffectDisplayMode effectDisplayMode;
    private final PanelStyle effectPanel;
    private final PanelStyle cooldownPanel;

    public ClientHudSettings(
            boolean hudEnabled,
            boolean keepPanelsOnScreen,
            PanelStyle effectPanel,
            PanelStyle cooldownPanel) {
        this(hudEnabled, keepPanelsOnScreen, true, EffectDisplayMode.AUTO, effectPanel, cooldownPanel);
    }

    public ClientHudSettings(
            boolean hudEnabled,
            boolean keepPanelsOnScreen,
            boolean itemCooldownOverlayEnabled,
            EffectDisplayMode effectDisplayMode,
            PanelStyle effectPanel,
            PanelStyle cooldownPanel) {
        this.hudEnabled = hudEnabled;
        this.keepPanelsOnScreen = keepPanelsOnScreen;
        this.itemCooldownOverlayEnabled = itemCooldownOverlayEnabled;
        this.effectDisplayMode = effectDisplayMode != null ? effectDisplayMode : EffectDisplayMode.AUTO;
        this.effectPanel = effectPanel != null ? effectPanel : PanelStyle.defaultEffectPanel();
        this.cooldownPanel = cooldownPanel != null ? cooldownPanel : PanelStyle.defaultCooldownPanel();
    }

    public static ClientHudSettings defaults() {
        return new ClientHudSettings(
                true,
                true,
                true,
                EffectDisplayMode.AUTO,
                PanelStyle.defaultEffectPanel(),
                PanelStyle.defaultCooldownPanel()
        );
    }

    public boolean isHudEnabled() {
        return hudEnabled;
    }

    public boolean isKeepPanelsOnScreen() {
        return keepPanelsOnScreen;
    }

    public boolean isItemCooldownOverlayEnabled() {
        return itemCooldownOverlayEnabled;
    }

    public EffectDisplayMode getEffectDisplayMode() {
        return effectDisplayMode;
    }

    public PanelStyle getEffectPanel() {
        return effectPanel;
    }

    public PanelStyle getCooldownPanel() {
        return cooldownPanel;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ClientHudSettings)) {
            return false;
        }
        ClientHudSettings that = (ClientHudSettings) o;
        return hudEnabled == that.hudEnabled
                && keepPanelsOnScreen == that.keepPanelsOnScreen
                && itemCooldownOverlayEnabled == that.itemCooldownOverlayEnabled
                && effectDisplayMode == that.effectDisplayMode
                && Objects.equals(effectPanel, that.effectPanel)
                && Objects.equals(cooldownPanel, that.cooldownPanel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                hudEnabled,
                keepPanelsOnScreen,
                itemCooldownOverlayEnabled,
                effectDisplayMode,
                effectPanel,
                cooldownPanel
        );
    }
}
