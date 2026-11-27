package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.ClientHudSettings;
import com.mahghuuuls.onlysomanypotions.client.layout.EffectDisplayMode;
import com.mahghuuuls.onlysomanypotions.client.layout.HudAnchor;
import com.mahghuuuls.onlysomanypotions.client.layout.HudConfigDraft;
import com.mahghuuuls.onlysomanypotions.client.layout.HudGrowthDirection;
import com.mahghuuuls.onlysomanypotions.client.layout.HudLayoutOrientation;
import com.mahghuuuls.onlysomanypotions.client.layout.PanelStyle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * In-game client-only HUD configuration screen with live sample-entry preview and HUD-only reset.
 */
@SideOnly(Side.CLIENT)
public class HudConfigScreen extends GuiScreen {
    private enum Tab {
        GENERAL,
        EFFECT,
        COOLDOWN
    }

    private static final int PANEL_WIDTH = 296;
    private static final int PANEL_HEIGHT = 152;
    private static final int TAB_BAR_WIDTH = 284;
    private static final int ACTION_BAR_WIDTH = 292;
    private static final int FIELD_LABEL_OFFSET = 64;

    private static final int BTN_TAB_GENERAL = 100;
    private static final int BTN_TAB_EFFECT = 101;
    private static final int BTN_TAB_COOLDOWN = 102;

    private static final int BTN_HUD_ENABLED = 200;
    private static final int BTN_KEEP_ON_SCREEN = 201;
    private static final int BTN_ITEM_COOLDOWN_OVERLAY = 202;

    private static final int BTN_PANEL_ENABLED = 210;
    private static final int BTN_PANEL_TIMERS = 211;
    private static final int BTN_PANEL_SLOT_COUNTER = 212;
    private static final int BTN_PANEL_ANCHOR = 213;
    private static final int BTN_PANEL_LAYOUT = 214;
    private static final int BTN_PANEL_GROWTH = 215;
    private static final int BTN_EFFECT_DISPLAY_MODE = 216;

    private static final int BTN_PREVIEW = 300;
    private static final int BTN_RESET = 301;
    private static final int BTN_SAVE = 302;
    private static final int BTN_CANCEL = 303;

    private static final class LabeledField {
        final String fieldId;
        final String label;
        final List<String> tooltip;
        final int labelX;
        final int labelY;
        final int hoverX;
        final int hoverY;
        final int hoverW;
        final int hoverH;
        final GuiTextField textField;
        final boolean colorField;

        LabeledField(
                String fieldId,
                String label,
                List<String> tooltip,
                int labelX,
                int labelY,
                int hoverX,
                int hoverY,
                int hoverW,
                int hoverH,
                GuiTextField textField,
                boolean colorField) {
            this.fieldId = fieldId;
            this.label = label;
            this.tooltip = tooltip;
            this.labelX = labelX;
            this.labelY = labelY;
            this.hoverX = hoverX;
            this.hoverY = hoverY;
            this.hoverW = hoverW;
            this.hoverH = hoverH;
            this.textField = textField;
            this.colorField = colorField;
        }

        boolean isHovered(int mouseX, int mouseY) {
            return mouseX >= hoverX && mouseX <= hoverX + hoverW && mouseY >= hoverY && mouseY <= hoverY + hoverH;
        }
    }

    private static final int TAB_ACCENT_COLOR = 0xFFFFD166;
    private static final int TAB_ACCENT_TOP = 0xCCFFD166;
    private static final int PREVIEW_ACCENT_COLOR = 0xFF55DDFF;
    private static final int PREVIEW_ACCENT_TOP = 0xCC55DDFF;

    private static final class AccentButton extends GuiButton {
        private boolean accented;
        private int accentBottom = TAB_ACCENT_COLOR;
        private int accentTop = TAB_ACCENT_TOP;

        AccentButton(int buttonId, int x, int y, int widthIn, int heightIn, String buttonText) {
            super(buttonId, x, y, widthIn, heightIn, buttonText);
        }

        void setAccented(boolean accented, int bottomColor, int topColor) {
            this.accented = accented;
            this.accentBottom = bottomColor;
            this.accentTop = topColor;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            super.drawButton(mc, mouseX, mouseY, partialTicks);
            if (this.visible && this.accented) {
                drawRect(this.x + 1, this.y + this.height - 2, this.x + this.width - 1, this.y + this.height, this.accentBottom);
                drawRect(this.x, this.y, this.x + this.width, this.y + 1, this.accentTop);
            }
        }
    }

    private final GuiScreen parentScreen;
    private final HudConfigDraft draft;
    private ClientHudSettings savedBaseline;
    private HudConfigDraft.ValidationResult validation;

    private Tab activeTab = Tab.GENERAL;
    private boolean previewEnabled = false;
    private String confirmationMessage = null;

    private int panelLeft;
    private int panelTop;

    private AccentButton tabGeneralButton;
    private AccentButton tabEffectButton;
    private AccentButton tabCooldownButton;

    private GuiButton hudEnabledButton;
    private GuiButton keepOnScreenButton;
    private GuiButton itemCooldownOverlayButton;

    private GuiButton panelEnabledButton;
    private GuiButton panelTimersButton;
    private GuiButton effectDisplayModeButton;
    private GuiButton panelSlotCounterButton;
    private GuiButton panelAnchorButton;
    private GuiButton panelLayoutButton;
    private GuiButton panelGrowthButton;

    private AccentButton previewButton;
    private GuiButton resetButton;
    private GuiButton saveButton;
    private GuiButton cancelButton;

    private final List<LabeledField> activeFields = new ArrayList<>();

    public HudConfigScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        this.savedBaseline = ClientHudConfig.get();
        this.draft = HudConfigDraft.fromSettings(this.savedBaseline);
        this.validation = this.draft.validate(this.savedBaseline);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        HudOverlayRenderer.getInstance().setLiveHudSuppressed(true);

        this.panelLeft = (this.width - PANEL_WIDTH) / 2;
        this.panelTop = 44;

        rebuildWidgets();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        HudOverlayRenderer.getInstance().setLiveHudSuppressed(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }

    private void rebuildWidgets() {
        this.buttonList.clear();
        this.activeFields.clear();

        int tabStartX = (this.width - TAB_BAR_WIDTH) / 2;
        this.tabGeneralButton = new AccentButton(BTN_TAB_GENERAL, tabStartX, 20, 72, 18, "General");
        this.tabEffectButton = new AccentButton(BTN_TAB_EFFECT, tabStartX + 76, 20, 98, 18, "Effect Panel");
        this.tabCooldownButton = new AccentButton(BTN_TAB_COOLDOWN, tabStartX + 178, 20, 106, 18, "Cooldown Panel");

        this.tabGeneralButton.setAccented(activeTab == Tab.GENERAL, TAB_ACCENT_COLOR, TAB_ACCENT_TOP);
        this.tabEffectButton.setAccented(activeTab == Tab.EFFECT, TAB_ACCENT_COLOR, TAB_ACCENT_TOP);
        this.tabCooldownButton.setAccented(activeTab == Tab.COOLDOWN, TAB_ACCENT_COLOR, TAB_ACCENT_TOP);

        this.buttonList.add(this.tabGeneralButton);
        this.buttonList.add(this.tabEffectButton);
        this.buttonList.add(this.tabCooldownButton);

        this.hudEnabledButton = null;
        this.keepOnScreenButton = null;
        this.itemCooldownOverlayButton = null;
        this.panelEnabledButton = null;
        this.panelTimersButton = null;
        this.effectDisplayModeButton = null;
        this.panelSlotCounterButton = null;
        this.panelAnchorButton = null;
        this.panelLayoutButton = null;
        this.panelGrowthButton = null;

        if (activeTab == Tab.GENERAL) {
            buildGeneralWidgets();
        } else {
            buildPanelWidgets(activeTab == Tab.EFFECT);
        }

        int actionStartX = (this.width - ACTION_BAR_WIDTH) / 2;
        int actionY = this.panelTop + PANEL_HEIGHT + 17;
        this.previewButton = new AccentButton(BTN_PREVIEW, actionStartX, actionY, 82, 20, previewLabel());
        this.previewButton.setAccented(previewEnabled, PREVIEW_ACCENT_COLOR, PREVIEW_ACCENT_TOP);
        this.resetButton = new GuiButton(BTN_RESET, actionStartX + 86, actionY, 70, 20, "Reset HUD");
        this.saveButton = new GuiButton(BTN_SAVE, actionStartX + 160, actionY, 64, 20, "Save");
        this.cancelButton = new GuiButton(BTN_CANCEL, actionStartX + 228, actionY, 64, 20, "Done");

        this.buttonList.add(this.previewButton);
        this.buttonList.add(this.resetButton);
        this.buttonList.add(this.saveButton);
        this.buttonList.add(this.cancelButton);

        revalidate();
    }

    private void buildGeneralWidgets() {
        int btnW = 224;
        int btnX = this.panelLeft + (PANEL_WIDTH - btnW) / 2;
        this.hudEnabledButton = new GuiButton(
                BTN_HUD_ENABLED,
                btnX,
                this.panelTop + 20,
                btnW,
                20,
                "Custom HUD: " + onOff(draft.hudEnabled)
        );
        this.keepOnScreenButton = new GuiButton(
                BTN_KEEP_ON_SCREEN,
                btnX,
                this.panelTop + 48,
                btnW,
                20,
                "Keep Panels On Screen: " + onOff(draft.keepPanelsOnScreen)
        );
        this.itemCooldownOverlayButton = new GuiButton(
                BTN_ITEM_COOLDOWN_OVERLAY,
                btnX,
                this.panelTop + 76,
                btnW,
                20,
                "Item Cooldown Overlay: " + onOff(draft.itemCooldownOverlayEnabled)
        );
        this.buttonList.add(this.hudEnabledButton);
        this.buttonList.add(this.keepOnScreenButton);
        this.buttonList.add(this.itemCooldownOverlayButton);
    }

    private void buildPanelWidgets(boolean isEffectPanel) {
        HudConfigDraft.PanelDraft panel = isEffectPanel ? draft.effect : draft.cooldown;

        int colL = this.panelLeft + 8;
        int colR = this.panelLeft + 152;
        int colW = 136;

        int row0 = this.panelTop + 6;
        int row1 = this.panelTop + 26;
        int row2 = this.panelTop + 46;
        int row3 = this.panelTop + 66;
        int row4 = this.panelTop + 86;
        int row5 = this.panelTop + 106;
        int row6 = this.panelTop + 126;

        if (isEffectPanel) {
            this.panelEnabledButton = new GuiButton(BTN_PANEL_ENABLED, colL, row0, 90, 16, "Panel: " + onOff(panel.enabled));
            this.panelTimersButton = new GuiButton(BTN_PANEL_TIMERS, this.panelLeft + 102, row0, 90, 16, "Timers: " + onOff(panel.showTimers));
            this.effectDisplayModeButton = new GuiButton(
                    BTN_EFFECT_DISPLAY_MODE,
                    this.panelLeft + 196,
                    row0,
                    92,
                    16,
                    "Mode: " + formatDisplayMode(draft.effectDisplayMode)
            );
            this.buttonList.add(this.panelEnabledButton);
            this.buttonList.add(this.panelTimersButton);
            this.buttonList.add(this.effectDisplayModeButton);
        } else {
            this.panelEnabledButton = new GuiButton(BTN_PANEL_ENABLED, colL, row0, colW, 16, "Panel: " + onOff(panel.enabled));
            this.panelTimersButton = new GuiButton(BTN_PANEL_TIMERS, colR, row0, colW, 16, "Timers: " + onOff(panel.showTimers));
            this.buttonList.add(this.panelEnabledButton);
            this.buttonList.add(this.panelTimersButton);
        }

        if (isEffectPanel) {
            this.panelSlotCounterButton = new GuiButton(
                    BTN_PANEL_SLOT_COUNTER, colL, row1, colW, 16, "Potion Slots: " + onOff(panel.showSlotCounter)
            );
            this.buttonList.add(this.panelSlotCounterButton);
        }
        this.panelAnchorButton = new GuiButton(
                BTN_PANEL_ANCHOR, colR, row1, colW, 16, "Anchor: " + formatAnchor(panel.anchor)
        );
        this.buttonList.add(this.panelAnchorButton);

        this.panelLayoutButton = new GuiButton(
                BTN_PANEL_LAYOUT, colL, row2, colW, 16, "Layout: " + formatLayout(panel.layout)
        );
        this.panelGrowthButton = new GuiButton(
                BTN_PANEL_GROWTH, colR, row2, colW, 16, "Expand: " + formatGrowth(panel.growthDirection)
        );
        this.buttonList.add(this.panelLayoutButton);
        this.buttonList.add(this.panelGrowthButton);

        addField(
                400, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_OFFSET_X : HudConfigDraft.FIELD_COOLDOWN_OFFSET_X, "Offset X",
                Arrays.asList("\u00a76Offset X (HUD px)", "\u00a77Horizontal offset from screen anchor.", "\u00a77+ moves right, - moves left (-4096 to 4096)."),
                colL, row3, 72, panel.offsetXText, 8, false
        );
        addField(
                401, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_OFFSET_Y : HudConfigDraft.FIELD_COOLDOWN_OFFSET_Y, "Offset Y",
                Arrays.asList("\u00a76Offset Y (HUD px)", "\u00a77Vertical offset from screen anchor.", "\u00a77+ moves down, - moves up (-4096 to 4096)."),
                colR, row3, 72, panel.offsetYText, 8, false
        );
        addField(
                402, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_PANEL_SCALE : HudConfigDraft.FIELD_COOLDOWN_PANEL_SCALE, "Panel Scale",
                Arrays.asList("\u00a76Panel Scale (0.5 to 4.0)", "\u00a77Overall multiplier for icons, text, and spacing.", "\u00a78Does not scale Offset X/Y."),
                colL, row4, 72, panel.panelScaleText, 8, false
        );
        addField(
                403, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_ICON_SIZE : HudConfigDraft.FIELD_COOLDOWN_ICON_SIZE, "Icon Size",
                Arrays.asList("\u00a76Icon Size (8 to 64 px)", "\u00a77Base icon size before Panel Scale."),
                colR, row4, 72, panel.iconSizeText, 6, false
        );
        addField(
                404, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_TIMER_TEXT_SCALE : HudConfigDraft.FIELD_COOLDOWN_TIMER_TEXT_SCALE, "Text Scale",
                Arrays.asList("\u00a76Text Scale (0.5 to 4.0)", "\u00a77Text multiplier relative to Panel Scale."),
                colL, row5, 72, panel.timerTextScaleText, 8, false
        );
        addField(
                405, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_ENTRY_SPACING : HudConfigDraft.FIELD_COOLDOWN_ENTRY_SPACING, "Spacing",
                Arrays.asList("\u00a76Entry Spacing (0 to 32 px)", "\u00a77Gap between icons before Panel Scale."),
                colR, row5, 72, panel.entrySpacingText, 6, false
        );
        addField(
                406, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_BG_OPACITY : HudConfigDraft.FIELD_COOLDOWN_BG_OPACITY, "Bg Opacity",
                Arrays.asList("\u00a76Background Opacity (0.0 to 1.0)", "\u00a770.0 is clear, 1.0 is solid dark."),
                colL, row6, 72, panel.backgroundOpacityText, 8, false
        );
        addField(
                407, isEffectPanel ? HudConfigDraft.FIELD_EFFECT_TIMER_COLOR : HudConfigDraft.FIELD_COOLDOWN_TIMER_COLOR, "Timer Hex",
                Arrays.asList("\u00a76Timer Color (#RRGGBB)", "\u00a77Fixed hex color for panel text (e.g. #FFFFFF).", "\u00a78Swatch shows live preview (not clickable)."),
                colR, row6, 56, panel.timerColorText, 10, true
        );
    }

    private void addField(
            int widgetId,
            String fieldId,
            String label,
            List<String> tooltip,
            int colX,
            int rowY,
            int fieldWidth,
            String initialValue,
            int maxLen,
            boolean colorField) {
        GuiTextField field = new GuiTextField(widgetId, this.fontRenderer, colX + FIELD_LABEL_OFFSET, rowY, fieldWidth, 16);
        field.setMaxStringLength(maxLen);
        field.setText(initialValue != null ? initialValue : "");
        this.activeFields.add(new LabeledField(
                fieldId,
                label,
                tooltip,
                colX,
                rowY + 4,
                colX,
                rowY,
                136,
                16,
                field,
                colorField
        ));
    }

    private void syncFieldsToDraft() {
        if (activeTab == Tab.GENERAL) {
            return;
        }
        boolean isEffect = activeTab == Tab.EFFECT;
        HudConfigDraft.PanelDraft panel = isEffect ? draft.effect : draft.cooldown;
        for (LabeledField lf : activeFields) {
            String value = lf.textField.getText();
            if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_OFFSET_X : HudConfigDraft.FIELD_COOLDOWN_OFFSET_X)) {
                panel.offsetXText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_OFFSET_Y : HudConfigDraft.FIELD_COOLDOWN_OFFSET_Y)) {
                panel.offsetYText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_PANEL_SCALE : HudConfigDraft.FIELD_COOLDOWN_PANEL_SCALE)) {
                panel.panelScaleText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_ICON_SIZE : HudConfigDraft.FIELD_COOLDOWN_ICON_SIZE)) {
                panel.iconSizeText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_TIMER_TEXT_SCALE : HudConfigDraft.FIELD_COOLDOWN_TIMER_TEXT_SCALE)) {
                panel.timerTextScaleText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_ENTRY_SPACING : HudConfigDraft.FIELD_COOLDOWN_ENTRY_SPACING)) {
                panel.entrySpacingText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_BG_OPACITY : HudConfigDraft.FIELD_COOLDOWN_BG_OPACITY)) {
                panel.backgroundOpacityText = value;
            } else if (lf.fieldId.equals(isEffect ? HudConfigDraft.FIELD_EFFECT_TIMER_COLOR : HudConfigDraft.FIELD_COOLDOWN_TIMER_COLOR)) {
                panel.timerColorText = value;
            }
        }
    }

    private boolean isDirty() {
        return !this.validation.isValid() || !this.validation.toValidatedSettings().equals(this.savedBaseline);
    }

    private boolean isTimerColorActive() {
        if (activeTab == Tab.EFFECT) {
            EffectDisplayMode resolved = draft.effectDisplayMode.resolve(HudOverlayRenderer.getInstance().isStatusworksLoaded());
            if (resolved == EffectDisplayMode.COMPACT) {
                return true;
            }
            return draft.effect.showTimers || draft.effect.showSlotCounter;
        }
        if (activeTab == Tab.COOLDOWN) {
            return draft.cooldown.showTimers;
        }
        return true;
    }

    private void revalidate() {
        this.validation = this.draft.validate(this.savedBaseline);
        boolean dirty = isDirty();
        if (this.saveButton != null) {
            this.saveButton.enabled = this.validation.isValid() && dirty;
        }
        if (this.cancelButton != null) {
            this.cancelButton.displayString = dirty ? "Cancel" : "Done";
        }
        if (activeTab != Tab.GENERAL) {
            boolean colorActive = isTimerColorActive();
            for (LabeledField lf : activeFields) {
                if (lf.colorField) {
                    boolean active = colorActive || this.validation.hasError(lf.fieldId);
                    lf.textField.setEnabled(active);
                    if (!active) {
                        lf.textField.setFocused(false);
                    }
                }
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }
        syncFieldsToDraft();

        switch (button.id) {
            case BTN_TAB_GENERAL:
                if (activeTab != Tab.GENERAL) {
                    activeTab = Tab.GENERAL;
                    confirmationMessage = null;
                    rebuildWidgets();
                }
                break;
            case BTN_TAB_EFFECT:
                if (activeTab != Tab.EFFECT) {
                    activeTab = Tab.EFFECT;
                    confirmationMessage = null;
                    rebuildWidgets();
                }
                break;
            case BTN_TAB_COOLDOWN:
                if (activeTab != Tab.COOLDOWN) {
                    activeTab = Tab.COOLDOWN;
                    confirmationMessage = null;
                    rebuildWidgets();
                }
                break;
            case BTN_HUD_ENABLED:
                draft.hudEnabled = !draft.hudEnabled;
                confirmationMessage = null;
                hudEnabledButton.displayString = "Custom HUD: " + onOff(draft.hudEnabled);
                revalidate();
                break;
            case BTN_KEEP_ON_SCREEN:
                draft.keepPanelsOnScreen = !draft.keepPanelsOnScreen;
                confirmationMessage = null;
                keepOnScreenButton.displayString = "Keep Panels On Screen: " + onOff(draft.keepPanelsOnScreen);
                revalidate();
                break;
            case BTN_ITEM_COOLDOWN_OVERLAY:
                draft.itemCooldownOverlayEnabled = !draft.itemCooldownOverlayEnabled;
                confirmationMessage = null;
                itemCooldownOverlayButton.displayString = "Item Cooldown Overlay: " + onOff(draft.itemCooldownOverlayEnabled);
                revalidate();
                break;
            case BTN_EFFECT_DISPLAY_MODE:
                draft.effectDisplayMode = draft.effectDisplayMode.next();
                confirmationMessage = null;
                effectDisplayModeButton.displayString = "Mode: " + formatDisplayMode(draft.effectDisplayMode);
                revalidate();
                break;
            case BTN_PANEL_ENABLED: {
                HudConfigDraft.PanelDraft p = currentPanelDraft();
                p.enabled = !p.enabled;
                confirmationMessage = null;
                panelEnabledButton.displayString = "Panel: " + onOff(p.enabled);
                revalidate();
                break;
            }
            case BTN_PANEL_TIMERS: {
                HudConfigDraft.PanelDraft p = currentPanelDraft();
                p.showTimers = !p.showTimers;
                confirmationMessage = null;
                panelTimersButton.displayString = "Timers: " + onOff(p.showTimers);
                revalidate();
                break;
            }
            case BTN_PANEL_SLOT_COUNTER: {
                draft.effect.showSlotCounter = !draft.effect.showSlotCounter;
                confirmationMessage = null;
                panelSlotCounterButton.displayString = "Potion Slots: " + onOff(draft.effect.showSlotCounter);
                revalidate();
                break;
            }
            case BTN_PANEL_ANCHOR: {
                HudConfigDraft.PanelDraft p = currentPanelDraft();
                p.anchor = p.anchor.next();
                confirmationMessage = null;
                panelAnchorButton.displayString = "Anchor: " + formatAnchor(p.anchor);
                revalidate();
                break;
            }
            case BTN_PANEL_LAYOUT: {
                HudConfigDraft.PanelDraft p = currentPanelDraft();
                p.layout = p.layout.next();
                p.growthDirection = p.growthDirection.normalizeFor(p.layout);
                confirmationMessage = null;
                panelLayoutButton.displayString = "Layout: " + formatLayout(p.layout);
                panelGrowthButton.displayString = "Expand: " + formatGrowth(p.growthDirection);
                revalidate();
                break;
            }
            case BTN_PANEL_GROWTH: {
                HudConfigDraft.PanelDraft p = currentPanelDraft();
                p.growthDirection = p.growthDirection.nextFor(p.layout);
                confirmationMessage = null;
                panelGrowthButton.displayString = "Expand: " + formatGrowth(p.growthDirection);
                revalidate();
                break;
            }
            case BTN_PREVIEW:
                previewEnabled = !previewEnabled;
                confirmationMessage = null;
                previewButton.displayString = previewLabel();
                previewButton.setAccented(previewEnabled, PREVIEW_ACCENT_COLOR, PREVIEW_ACCENT_TOP);
                break;
            case BTN_RESET: {
                ClientHudSettings defaults = ClientHudConfig.resetToDefaults();
                this.savedBaseline = defaults;
                this.draft.resetFromSettings(defaults);
                this.confirmationMessage = "Reset all HUD tabs to defaults and saved.";
                rebuildWidgets();
                break;
            }
            case BTN_SAVE:
                revalidate();
                if (validation.isValid()) {
                    ClientHudSettings validated = validation.toValidatedSettings();
                    ClientHudConfig.save(validated);
                    this.savedBaseline = validated;
                    this.draft.resetFromSettings(validated);
                    this.confirmationMessage = "Saved client HUD settings.";
                    rebuildWidgets();
                }
                break;
            case BTN_CANCEL:
                this.mc.displayGuiScreen(this.parentScreen);
                break;
            default:
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(this.parentScreen);
            return;
        }
        boolean handled = false;
        for (LabeledField lf : activeFields) {
            if (lf.textField.textboxKeyTyped(typedChar, keyCode)) {
                handled = true;
            }
        }
        if (handled) {
            confirmationMessage = null;
            syncFieldsToDraft();
            revalidate();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        for (LabeledField lf : activeFields) {
            lf.textField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        for (LabeledField lf : activeFields) {
            lf.textField.updateCursorCounter();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();

        // Central framed panel for controls.
        int x1 = this.panelLeft;
        int y1 = this.panelTop;
        int x2 = x1 + PANEL_WIDTH;
        int y2 = y1 + PANEL_HEIGHT;
        drawRect(x1, y1, x2, y2, 0xCC16181D);
        drawRect(x1, y1, x2, y1 + 1, 0xFF5A6070);
        drawRect(x1, y2 - 1, x2, y2, 0xFF5A6070);
        drawRect(x1, y1 + 1, x1 + 1, y2 - 1, 0xFF5A6070);
        drawRect(x2 - 1, y1 + 1, x2, y2 - 1, 0xFF5A6070);

        drawCenteredString(this.fontRenderer, "Only So Many Potions - HUD Config", this.width / 2, 7, 0xFFFFFF);

        if (activeTab == Tab.GENERAL) {
            drawCenteredString(
                    this.fontRenderer,
                    "Client-only display settings (server rules unchanged)",
                    this.width / 2,
                    this.panelTop + 114,
                    0xB8C0CC
            );
        } else if (activeTab == Tab.COOLDOWN) {
            int colL = this.panelLeft + 8;
            int colW = 136;
            int row1 = this.panelTop + 26;
            drawCenteredString(
                    this.fontRenderer,
                    "Drink / Heal / Mana",
                    colL + colW / 2,
                    row1 + 4,
                    0x9AA3B2
            );
        }

        super.drawScreen(mouseX, mouseY, partialTicks);

        for (LabeledField lf : activeFields) {
            boolean hasErr = validation.hasError(lf.fieldId);
            boolean dimmed = lf.colorField && activeTab != Tab.GENERAL && !isTimerColorActive() && !hasErr;
            int labelColor = hasErr ? 0xFF6B6B : (dimmed ? 0x7A8290 : 0xE0E6F0);
            this.fontRenderer.drawStringWithShadow(lf.label, lf.labelX, lf.labelY, labelColor);
            lf.textField.drawTextBox();
            if (hasErr) {
                int fx = lf.textField.x - 1;
                int fy = lf.textField.y - 1;
                int fw = lf.textField.width + 2;
                int fh = lf.textField.height + 2;
                drawRect(fx, fy, fx + fw, fy + 1, 0xFFFF5555);
                drawRect(fx, fy + fh - 1, fx + fw, fy + fh, 0xFFFF5555);
                drawRect(fx, fy, fx + 1, fy + fh, 0xFFFF5555);
                drawRect(fx + fw - 1, fy, fx + fw, fy + fh, 0xFFFF5555);
            }
            if (lf.colorField) {
                PanelStyle previewPanel = activeTab == Tab.COOLDOWN
                        ? validation.toPreviewSettings().getCooldownPanel()
                        : validation.toPreviewSettings().getEffectPanel();
                drawColorSwatch(
                        lf.textField.x + lf.textField.width + 4,
                        lf.textField.y + 2,
                        !hasErr,
                        previewPanel.getTimerColorRgb(),
                        dimmed
                );
            }
        }

        drawStatusLine();

        if (previewEnabled) {
            ScaledResolution resolution = new ScaledResolution(this.mc);
            HudOverlayRenderer.getInstance().renderPreview(this.mc, validation.toPreviewSettings(), resolution);
        }

        drawTooltips(mouseX, mouseY);
    }

    private void drawColorSwatch(int x, int y, boolean valid, int rgb, boolean dimmed) {
        if (valid) {
            drawRect(x - 1, y - 1, x + 13, y + 13, dimmed ? 0xFF555A66 : 0xFF8890A0);
            drawRect(x, y, x + 12, y + 12, 0xFF000000 | rgb);
            if (dimmed) {
                drawRect(x, y, x + 12, y + 12, 0x9916181D);
            }
        } else {
            drawRect(x - 1, y - 1, x + 13, y + 13, 0xFFFF5555);
            drawRect(x, y, x + 12, y + 12, 0xFF2A1414);
            drawCenteredString(this.fontRenderer, "!", x + 6, y + 2, 0xFFFF5555);
        }
    }

    private void drawStatusLine() {
        int statusY = this.panelTop + PANEL_HEIGHT + 4;
        boolean dirty = isDirty();
        if (!validation.isValid()) {
            drawCenteredString(this.fontRenderer, validation.getFirstErrorMessage(), this.width / 2, statusY, 0xFF6B6B);
        } else if (confirmationMessage != null) {
            drawCenteredString(this.fontRenderer, confirmationMessage, this.width / 2, statusY, 0x55FF55);
        } else if (previewEnabled && dirty) {
            drawCenteredString(
                    this.fontRenderer,
                    "\u00a7b" + I18n.format("osmp.hud.preview.banner") + " (sample) \u00a77| \u00a7eUnsaved changes",
                    this.width / 2,
                    statusY,
                    0xFFFFFF
            );
        } else if (previewEnabled) {
            drawCenteredString(
                    this.fontRenderer,
                    I18n.format("osmp.hud.preview.banner") + " (sample data only)",
                    this.width / 2,
                    statusY,
                    0x55DDFF
            );
        } else if (dirty) {
            drawCenteredString(this.fontRenderer, "Unsaved changes", this.width / 2, statusY, 0xFFD166);
        }
    }

    private void drawTooltips(int mouseX, int mouseY) {
        List<String> tip = findTooltip(mouseX, mouseY);
        if (tip != null && !tip.isEmpty()) {
            this.drawHoveringText(tip, mouseX, mouseY);
        }
    }

    private List<String> findTooltip(int mouseX, int mouseY) {
        if (isOver(tabGeneralButton, mouseX, mouseY)) {
            return Arrays.asList("\u00a76General HUD Settings", "\u00a77Master visibility, clamping, and item cooldown overlay.");
        }
        if (isOver(tabEffectButton, mouseX, mouseY)) {
            return Arrays.asList("\u00a76Effect Panel Settings", "\u00a77Position, scale, wrapping, opacity, and timer color.");
        }
        if (isOver(tabCooldownButton, mouseX, mouseY)) {
            return Arrays.asList("\u00a76Cooldown Panel Settings", "\u00a77Tracks Drink, Heal, and Mana cooldown timers.");
        }
        if (isOver(hudEnabledButton, mouseX, mouseY)) {
            return Arrays.asList(
                    "\u00a76Master Custom HUD Toggle",
                    "\u00a77Shows or hides both mod panels locally.",
                    "\u00a78OFF hides mod panels; vanilla HUD and server rules unchanged."
            );
        }
        if (isOver(keepOnScreenButton, mouseX, mouseY)) {
            return Arrays.asList(
                    "\u00a76Keep Panels On Screen",
                    "\u00a77Shifts panels inside the visible viewport",
                    "\u00a77across resolution and GUI-scale changes."
            );
        }
        if (isOver(itemCooldownOverlayButton, mouseX, mouseY)) {
            return Arrays.asList(
                    "\u00a76Item Cooldown Overlay",
                    "\u00a77Draws a vanilla-style cooldown sweep directly",
                    "\u00a77on affected potions and mana items in slots."
            );
        }
        if (isOver(effectDisplayModeButton, mouseX, mouseY)) {
            boolean swLoaded = HudOverlayRenderer.getInstance().isStatusworksLoaded();
            String autoTarget = swLoaded ? "Compact (Statusworks detected)" : "Full (standalone)";
            return Arrays.asList(
                    "\u00a76Effect Display Mode (" + formatDisplayMode(draft.effectDisplayMode) + ")",
                    "\u00a77Auto: " + autoTarget,
                    "\u00a77Full: icons + timers | Compact: count + bottle icon."
            );
        }
        if (isOver(panelEnabledButton, mouseX, mouseY)) {
            return Arrays.asList(
                    "\u00a76Panel Visibility",
                    "\u00a77Shows or hides this panel locally.",
                    "\u00a78Server potion limits and cooldowns still apply."
            );
        }
        if (isOver(panelTimersButton, mouseX, mouseY)) {
            return activeTab == Tab.EFFECT
                    ? Arrays.asList("\u00a76Duration Timers", "\u00a77Shows or hides countdown numbers under icons.", "\u00a78Applies in Full mode (Compact shows count + bottle only).")
                    : Arrays.asList("\u00a76Duration Timers", "\u00a77Shows or hides countdown numbers under icons.");
        }
        if (isOver(panelSlotCounterButton, mouseX, mouseY)) {
            return Arrays.asList("\u00a76Potion Slots Counter", "\u00a77Shows active/max potion slots (e.g. 2/3) in Full mode.", "\u00a78Compact mode always shows the slot counter pill.");
        }
        if (isOver(panelAnchorButton, mouseX, mouseY)) {
            HudConfigDraft.PanelDraft p = currentPanelDraft();
            return Arrays.asList("\u00a76Screen Anchor (" + formatAnchor(p.anchor) + ")", "\u00a77Click to cycle all 9 screen anchor positions.");
        }
        if (isOver(panelLayoutButton, mouseX, mouseY)) {
            HudConfigDraft.PanelDraft p = currentPanelDraft();
            return activeTab == Tab.EFFECT
                    ? Arrays.asList("\u00a76Layout Axis (" + formatLayout(p.layout) + ")", "\u00a77Switches Horizontal vs Vertical icon arrangement.", "\u00a78Applies in Full mode.")
                    : Arrays.asList("\u00a76Layout Axis (" + formatLayout(p.layout) + ")", "\u00a77Switches Horizontal vs Vertical icon arrangement.");
        }
        if (isOver(panelGrowthButton, mouseX, mouseY)) {
            HudConfigDraft.PanelDraft p = currentPanelDraft();
            return activeTab == Tab.EFFECT
                    ? Arrays.asList("\u00a76Expand Direction (" + formatGrowth(p.growthDirection) + ")", "\u00a77Direction new icons are added along the layout axis.", "\u00a78Applies in Full mode.")
                    : Arrays.asList("\u00a76Expand Direction (" + formatGrowth(p.growthDirection) + ")", "\u00a77Direction new icons are added along the layout axis.");
        }
        if (isOver(previewButton, mouseX, mouseY)) {
            return previewEnabled
                    ? Arrays.asList("\u00a7bSample HUD Preview: ON", "\u00a77Showing mock effects and cooldowns using current draft.", "\u00a78Zero real effects or cooldowns are created.")
                    : Arrays.asList("\u00a76Sample HUD Preview: OFF", "\u00a77Preview sample panels using your current draft settings.", "\u00a78Does not affect real gameplay state.");
        }
        if (isOver(resetButton, mouseX, mouseY)) {
            return Arrays.asList(
                    "\u00a76Reset All HUD Tabs",
                    "\u00a77Restores defaults and saves immediately.",
                    "\u00a78Server potion rules are untouched."
            );
        }
        if (isOver(saveButton, mouseX, mouseY)) {
            if (!validation.isValid()) {
                return Arrays.asList(
                        "\u00a7cSave Unavailable",
                        "\u00a77" + validation.getFirstErrorMessage(),
                        "\u00a78Fix invalid highlighted field(s) to enable Save."
                );
            }
            if (!isDirty()) {
                return Arrays.asList("\u00a76Save Client HUD Config", "\u00a77No unsaved changes.");
            }
            return Arrays.asList("\u00a76Save Client HUD Config", "\u00a77Saves your local HUD settings to disk.");
        }
        if (isOver(cancelButton, mouseX, mouseY)) {
            return isDirty()
                    ? Arrays.asList("\u00a76Cancel (Esc)", "\u00a77Closes without saving unsaved changes.")
                    : Arrays.asList("\u00a76Done (Esc)", "\u00a77Closes this screen. All changes are saved.");
        }
        for (LabeledField lf : activeFields) {
            if (lf.isHovered(mouseX, mouseY)) {
                if (validation.hasError(lf.fieldId)) {
                    List<String> lines = new ArrayList<>();
                    lines.add("\u00a7c" + validation.getError(lf.fieldId));
                    lines.addAll(lf.tooltip);
                    return lines;
                }
                if (lf.colorField && activeTab != Tab.GENERAL && !isTimerColorActive()) {
                    List<String> lines = new ArrayList<>();
                    lines.add("\u00a76Timer Color (Inactive)");
                    lines.add(activeTab == Tab.EFFECT
                            ? "\u00a77Enable Timers or Potion Slots to edit text color."
                            : "\u00a77Enable Timers to edit timer text color.");
                    return lines;
                }
                return lf.tooltip;
            }
        }
        return null;
    }

    private static boolean isOver(GuiButton btn, int mouseX, int mouseY) {
        return btn != null
                && btn.visible
                && mouseX >= btn.x
                && mouseX < btn.x + btn.width
                && mouseY >= btn.y
                && mouseY < btn.y + btn.height;
    }

    private HudConfigDraft.PanelDraft currentPanelDraft() {
        return activeTab == Tab.COOLDOWN ? draft.cooldown : draft.effect;
    }

    private String previewLabel() {
        return "Preview: " + onOff(previewEnabled);
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private static String formatAnchor(HudAnchor anchor) {
        switch (anchor) {
            case TOP_LEFT:
                return "Top Left";
            case TOP_CENTER:
                return "Top Center";
            case TOP_RIGHT:
                return "Top Right";
            case MIDDLE_LEFT:
                return "Middle Left";
            case CENTER:
                return "Center";
            case MIDDLE_RIGHT:
                return "Middle Right";
            case BOTTOM_LEFT:
                return "Bottom Left";
            case BOTTOM_CENTER:
                return "Bottom Center";
            case BOTTOM_RIGHT:
                return "Bottom Right";
            default:
                return anchor.name();
        }
    }

    private static String formatLayout(HudLayoutOrientation layout) {
        return layout == HudLayoutOrientation.VERTICAL ? "Vertical" : "Horizontal";
    }

    private static String formatDisplayMode(EffectDisplayMode mode) {
        if (mode == null) {
            return "Auto";
        }
        switch (mode) {
            case FULL:
                return "Full";
            case COMPACT:
                return "Compact";
            case AUTO:
            default:
                return "Auto";
        }
    }

    private static String formatGrowth(HudGrowthDirection direction) {
        switch (direction) {
            case LEFT:
                return "Left";
            case RIGHT:
                return "Right";
            case UP:
                return "Up";
            case DOWN:
                return "Down";
            default:
                return direction.name();
        }
    }
}
