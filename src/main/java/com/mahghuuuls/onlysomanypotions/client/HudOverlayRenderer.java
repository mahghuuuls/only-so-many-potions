package com.mahghuuuls.onlysomanypotions.client;

import com.mahghuuuls.onlysomanypotions.client.layout.ClientHudSettings;
import com.mahghuuuls.onlysomanypotions.client.layout.EffectDisplayMode;
import com.mahghuuuls.onlysomanypotions.client.layout.HudColorParser;
import com.mahghuuuls.onlysomanypotions.client.layout.HudLayoutEngine;
import com.mahghuuuls.onlysomanypotions.client.layout.HudRenderData;
import com.mahghuuuls.onlysomanypotions.client.layout.PanelStyle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Renders the standalone Effect Panel and Cooldown Panel HUD using HudLayoutEngine geometry.
 */
@SideOnly(Side.CLIENT)
public class HudOverlayRenderer extends Gui {
    private static final HudOverlayRenderer INSTANCE = new HudOverlayRenderer();

    private ItemStack drinkingIconStack;
    private ItemStack manaIconStack;
    private boolean liveHudSuppressed;
    private Boolean statusworksLoaded;

    public HudOverlayRenderer() {
    }

    public boolean isStatusworksLoaded() {
        if (statusworksLoaded == null) {
            statusworksLoaded = Boolean.valueOf(Loader.isModLoaded("statusworks"));
        }
        return statusworksLoaded.booleanValue();
    }

    private ItemStack getDrinkingIconStack() {
        if (drinkingIconStack == null) {
            drinkingIconStack = PotionUtils.addPotionToItemStack(
                    new ItemStack(Items.POTIONITEM),
                    PotionTypes.SWIFTNESS
            );
        }
        return drinkingIconStack;
    }

    private ItemStack getManaIconStack() {
        if (manaIconStack == null) {
            manaIconStack = new ItemStack(Items.DYE, 1, 4);
        }
        return manaIconStack;
    }

    public static HudOverlayRenderer getInstance() {
        return INSTANCE;
    }

    public void setLiveHudSuppressed(boolean suppressed) {
        this.liveHudSuppressed = suppressed;
    }

    @SubscribeEvent
    public void onRenderGameOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (liveHudSuppressed) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.gameSettings.hideGUI) {
            return;
        }
        ClientHudSettings settings = ClientHudConfig.get();
        if (!settings.isHudEnabled()) {
            return;
        }
        HudRenderData data = ClientRestrictionState.getInstance().toRenderData();
        if (!data.isSynced()) {
            return;
        }
        ScaledResolution resolution = event.getResolution();
        renderPanels(mc, settings, data, resolution.getScaledWidth(), resolution.getScaledHeight());
    }

    /**
     * Renders both panels using synthetic sample entries without reading or mutating live restriction state.
     */
    public void renderPreview(Minecraft mc, ClientHudSettings draftSettings, ScaledResolution resolution) {
        if (resolution == null) {
            return;
        }
        renderPanels(mc, draftSettings, SamplePreviewState.get(), resolution.getScaledWidth(), resolution.getScaledHeight());
    }

    /**
     * Renders both panels for any immutable HudRenderData snapshot (live or sample preview).
     */
    public void renderPanels(
            Minecraft mc,
            ClientHudSettings settings,
            HudRenderData data,
            int viewportWidth,
            int viewportHeight) {
        if (mc == null || settings == null || data == null || !settings.isHudEnabled()) {
            return;
        }
        FontRenderer font = mc.fontRenderer;
        if (font == null) {
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
        );
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        try {
            renderEffectPanel(
                    mc,
                    font,
                    settings.getEffectPanel(),
                    settings.getEffectDisplayMode(),
                    settings.isKeepPanelsOnScreen(),
                    data,
                    viewportWidth,
                    viewportHeight
            );
            renderCooldownPanel(mc, font, settings.getCooldownPanel(), settings.isKeepPanelsOnScreen(), data, viewportWidth, viewportHeight);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableLighting();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }
    }

    private void renderEffectPanel(
            Minecraft mc,
            FontRenderer font,
            PanelStyle style,
            EffectDisplayMode displayMode,
            boolean keepOnScreen,
            HudRenderData data,
            int viewportWidth,
            int viewportHeight) {
        if (!style.isEnabled()) {
            return;
        }
        List<HudRenderData.EffectEntry> effects = data.getEffects();
        if (!data.isPreview() && effects.isEmpty()) {
            return;
        }

        EffectDisplayMode effectiveMode = (displayMode != null ? displayMode : EffectDisplayMode.AUTO)
                .resolve(isStatusworksLoaded());
        if (effectiveMode == EffectDisplayMode.COMPACT) {
            String counterText = data.isCapEnabled()
                    ? I18n.format("osmp.hud.slots", effects.size(), data.getMaxCountedEffects())
                    : Integer.toString(effects.size());
            HudLayoutEngine.CompactPanelLayout compact = HudLayoutEngine.computeCompactCounter(
                    style,
                    keepOnScreen,
                    font.getStringWidth(counterText),
                    viewportWidth,
                    viewportHeight
            );
            if (!compact.isVisible()) {
                return;
            }
            drawPanelBackground(compact.getPanelBounds(), style.getBackgroundOpacity());
            drawScaledString(
                    font,
                    counterText,
                    compact.getTextBounds().getX(),
                    compact.getTextBounds().getY(),
                    compact.getTextScale(),
                    style.getTimerColorRgb()
            );
            drawItemStackIcon(mc, getDrinkingIconStack(), compact.getIconBounds());
            return;
        }

        boolean showHeader = style.isShowSlotCounter() && data.isCapEnabled();
        String headerText = showHeader
                ? I18n.format("osmp.hud.slots", effects.size(), data.getMaxCountedEffects())
                : "";
        int headerWidth = showHeader ? font.getStringWidth(headerText) : 0;

        int maxTimerWidth = 0;
        if (style.isShowTimers()) {
            for (HudRenderData.EffectEntry entry : effects) {
                maxTimerWidth = Math.max(maxTimerWidth, font.getStringWidth(entry.getFormattedTimer()));
            }
        }

        HudLayoutEngine.PanelLayout layout = HudLayoutEngine.compute(
                style,
                keepOnScreen,
                showHeader,
                headerWidth,
                effects.size(),
                maxTimerWidth,
                viewportWidth,
                viewportHeight
        );
        if (!layout.isVisible()) {
            return;
        }

        drawPanelBackground(layout.getPanelBounds(), style.getBackgroundOpacity());

        if (showHeader && layout.getHeaderBounds() != null) {
            drawScaledString(
                    font,
                    headerText,
                    layout.getHeaderBounds().getX(),
                    layout.getHeaderBounds().getY(),
                    layout.getHeaderTextScale(),
                    style.getTimerColorRgb()
            );
        }

        List<HudLayoutEngine.EntryLayout> entryLayouts = layout.getEntries();
        for (int i = 0; i < entryLayouts.size() && i < effects.size(); i++) {
            HudLayoutEngine.EntryLayout cell = entryLayouts.get(i);
            HudRenderData.EffectEntry entry = effects.get(i);
            drawEffectIcon(mc, entry, cell.getIconBounds());
            if (style.isShowTimers()) {
                drawCenteredScaledString(
                        font,
                        entry.getFormattedTimer(),
                        cell.getTextBounds(),
                        cell.getEffectiveTextScale(),
                        style.getTimerColorRgb()
                );
            }
        }
    }

    private void renderCooldownPanel(
            Minecraft mc,
            FontRenderer font,
            PanelStyle style,
            boolean keepOnScreen,
            HudRenderData data,
            int viewportWidth,
            int viewportHeight) {
        if (!style.isEnabled()) {
            return;
        }
        List<HudRenderData.CooldownEntry> cooldowns = data.getCooldowns();
        if (cooldowns.isEmpty()) {
            return;
        }

        int maxTimerWidth = 0;
        if (style.isShowTimers()) {
            for (HudRenderData.CooldownEntry entry : cooldowns) {
                maxTimerWidth = Math.max(maxTimerWidth, font.getStringWidth(entry.getFormattedTimer()));
            }
        }

        HudLayoutEngine.PanelLayout layout = HudLayoutEngine.compute(
                style,
                keepOnScreen,
                false,
                0,
                cooldowns.size(),
                maxTimerWidth,
                viewportWidth,
                viewportHeight
        );
        if (!layout.isVisible()) {
            return;
        }

        drawPanelBackground(layout.getPanelBounds(), style.getBackgroundOpacity());

        List<HudLayoutEngine.EntryLayout> entryLayouts = layout.getEntries();
        for (int i = 0; i < entryLayouts.size() && i < cooldowns.size(); i++) {
            HudLayoutEngine.EntryLayout cell = entryLayouts.get(i);
            HudRenderData.CooldownEntry entry = cooldowns.get(i);
            drawCooldownIcon(mc, entry.getKind(), cell.getIconBounds());
            if (style.isShowTimers()) {
                drawCenteredScaledString(
                        font,
                        entry.getFormattedTimer(),
                        cell.getTextBounds(),
                        cell.getEffectiveTextScale(),
                        style.getTimerColorRgb()
                );
            }
        }
    }

    private void drawPanelBackground(HudLayoutEngine.HudRect bounds, float opacity) {
        if (opacity <= 0.0F || bounds.getWidth() <= 0 || bounds.getHeight() <= 0) {
            return;
        }
        int bgColor = HudColorParser.withAlpha(0x101318, opacity);
        int borderColor = HudColorParser.withAlpha(0xFFFFFF, opacity * 0.25F);
        int x1 = bounds.getX();
        int y1 = bounds.getY();
        int x2 = bounds.getRight();
        int y2 = bounds.getBottom();

        drawRect(x1, y1, x2, y2, bgColor);
        drawRect(x1, y1, x2, y1 + 1, borderColor);
        drawRect(x1, y2 - 1, x2, y2, borderColor);
        drawRect(x1, y1 + 1, x1 + 1, y2 - 1, borderColor);
        drawRect(x2 - 1, y1 + 1, x2, y2 - 1, borderColor);
    }

    private void drawEffectIcon(Minecraft mc, HudRenderData.EffectEntry entry, HudLayoutEngine.HudRect bounds) {
        String effectId = entry.getEffectId();
        Potion potion = (effectId == null || effectId.isEmpty())
                ? null
                : ForgeRegistries.POTIONS.getValue(new ResourceLocation(effectId));
        if (potion == null) {
            drawRect(bounds.getX(), bounds.getY(), bounds.getRight(), bounds.getBottom(), 0xCC6666AA);
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.translate(bounds.getX(), bounds.getY(), 0.0F);
        GlStateManager.scale(bounds.getWidth() / 18.0F, bounds.getHeight() / 18.0F, 1.0F);

        if (potion.hasStatusIcon()) {
            mc.getTextureManager().bindTexture(GuiContainer.INVENTORY_BACKGROUND);
            int iconIndex = potion.getStatusIconIndex();
            drawTexturedModalRect(0, 0, (iconIndex % 8) * 18, 198 + (iconIndex / 8) * 18, 18, 18);
        }

        // Offset by (-3, -3) so modded renderHUDEffect implementations targeting vanilla's 24x24 box align at (0, 0).
        PotionEffect displayEffect = new PotionEffect(potion, Math.max(1, entry.getRemainingTicks()));
        potion.renderHUDEffect(displayEffect, this, -3, -3, this.zLevel, 1.0F);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    private void drawCooldownIcon(Minecraft mc, HudRenderData.CooldownKind kind, HudLayoutEngine.HudRect bounds) {
        if (kind == HudRenderData.CooldownKind.HEALING) {
            GlStateManager.pushMatrix();
            GlStateManager.enableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            mc.getTextureManager().bindTexture(Gui.ICONS);
            GlStateManager.translate(bounds.getX(), bounds.getY(), 0.0F);
            GlStateManager.scale(bounds.getWidth() / 9.0F, bounds.getHeight() / 9.0F, 1.0F);
            drawTexturedModalRect(0, 0, 16, 0, 9, 9);
            drawTexturedModalRect(0, 0, 52, 0, 9, 9);
            GlStateManager.popMatrix();
            return;
        }

        ItemStack iconStack = (kind == HudRenderData.CooldownKind.MANA) ? getManaIconStack() : getDrinkingIconStack();
        drawItemStackIcon(mc, iconStack, bounds);
    }

    private void drawItemStackIcon(Minecraft mc, ItemStack iconStack, HudLayoutEngine.HudRect bounds) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(bounds.getX(), bounds.getY(), 0.0F);
        GlStateManager.scale(bounds.getWidth() / 16.0F, bounds.getHeight() / 16.0F, 1.0F);
        RenderHelper.enableGUIStandardItemLighting();
        mc.getRenderItem().renderItemAndEffectIntoGUI(iconStack, 0, 0);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    private void drawCenteredScaledString(
            FontRenderer font,
            String text,
            HudLayoutEngine.HudRect bounds,
            float scale,
            int rgb) {
        int rawWidth = font.getStringWidth(text);
        float scaledWidth = rawWidth * scale;
        float drawX = bounds.getX() + (bounds.getWidth() - scaledWidth) * 0.5F;
        drawScaledString(font, text, drawX, bounds.getY(), scale, rgb);
    }

    private void drawScaledString(FontRenderer font, String text, float x, float y, float scale, int rgb) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        font.drawStringWithShadow(text, 0.0F, 0.0F, 0xFF000000 | (rgb & 0xFFFFFF));
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
