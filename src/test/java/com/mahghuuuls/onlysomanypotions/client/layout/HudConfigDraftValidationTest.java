package com.mahghuuuls.onlysomanypotions.client.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for pure-Java HudConfigDraft validation, 3-decimal round-trip stability, preview fallback, and save guardrails.
 */
class HudConfigDraftValidationTest {
    @Test
    void validDraftRoundTripsSettingsBooleansAndNormalizesGrowthDirection() {
        ClientHudSettings baseline = ClientHudSettings.defaults();
        HudConfigDraft draft = HudConfigDraft.fromSettings(baseline);

        draft.hudEnabled = false;
        draft.keepPanelsOnScreen = false;
        draft.itemCooldownOverlayEnabled = false;
        draft.effectDisplayMode = EffectDisplayMode.COMPACT;
        draft.effect.enabled = false;
        draft.effect.showTimers = false;
        draft.effect.showSlotCounter = false;
        draft.effect.anchor = HudAnchor.TOP_CENTER;
        draft.effect.layout = HudLayoutOrientation.VERTICAL;
        draft.effect.growthDirection = HudGrowthDirection.RIGHT; // normalized to DOWN for VERTICAL
        draft.effect.offsetXText = "-120";
        draft.effect.offsetYText = "45";
        draft.effect.panelScaleText = "1.75";
        draft.effect.iconSizeText = "24";
        draft.effect.timerTextScaleText = "1.25";
        draft.effect.entrySpacingText = "8";
        draft.effect.backgroundOpacityText = "0.8";
        draft.effect.timerColorText = "#00ffaa";

        draft.cooldown.enabled = true; // toggle away from false default
        draft.cooldown.showTimers = false;
        draft.cooldown.showSlotCounter = true; // must remain false on cooldown panel
        draft.cooldown.offsetXText = "4096";
        draft.cooldown.offsetYText = "-4096";
        draft.cooldown.panelScaleText = "0.5";
        draft.cooldown.iconSizeText = "8";
        draft.cooldown.timerTextScaleText = "4.0";
        draft.cooldown.entrySpacingText = "0";
        draft.cooldown.backgroundOpacityText = "1.0";
        draft.cooldown.timerColorText = "#123456";

        HudConfigDraft.ValidationResult result = draft.validate(baseline);
        assertTrue(result.isValid(), "Expected valid draft, got errors: " + result.getFieldErrors());

        ClientHudSettings validated = result.toValidatedSettings();
        assertFalse(validated.isHudEnabled());
        assertFalse(validated.isKeepPanelsOnScreen());
        assertFalse(validated.isItemCooldownOverlayEnabled());
        assertEquals(EffectDisplayMode.COMPACT, validated.getEffectDisplayMode());
        assertFalse(validated.getEffectPanel().isEnabled());
        assertFalse(validated.getEffectPanel().isShowTimers());
        assertFalse(validated.getEffectPanel().isShowSlotCounter());
        assertEquals(HudAnchor.TOP_CENTER, validated.getEffectPanel().getAnchor());
        assertEquals(HudLayoutOrientation.VERTICAL, validated.getEffectPanel().getLayout());
        assertEquals(HudGrowthDirection.DOWN, validated.getEffectPanel().getGrowthDirection());
        assertEquals(-120, validated.getEffectPanel().getOffsetX());
        assertEquals(45, validated.getEffectPanel().getOffsetY());
        assertEquals(1.75F, validated.getEffectPanel().getPanelScale(), 0.0001F);
        assertEquals(24, validated.getEffectPanel().getIconSize());
        assertEquals(1.25F, validated.getEffectPanel().getTimerTextScale(), 0.0001F);
        assertEquals(8, validated.getEffectPanel().getEntrySpacing());
        assertEquals(0.8F, validated.getEffectPanel().getBackgroundOpacity(), 0.0001F);
        assertEquals("#00FFAA", validated.getEffectPanel().getTimerColorHex());

        assertTrue(validated.getCooldownPanel().isEnabled());
        assertFalse(validated.getCooldownPanel().isShowTimers());
        assertFalse(validated.getCooldownPanel().isShowSlotCounter());
        assertEquals("#123456", validated.getCooldownPanel().getTimerColorHex());
    }

    @Test
    void threeDecimalFloatValuesRoundTripCleanlyWithoutDirtyDrift() {
        ClientHudSettings baseline = ClientHudSettings.defaults();
        HudConfigDraft draft = HudConfigDraft.fromSettings(baseline);

        draft.effect.panelScaleText = "1.125";
        draft.effect.timerTextScaleText = "1.333";
        draft.effect.backgroundOpacityText = "0.125";
        draft.cooldown.panelScaleText = "2.375";
        draft.cooldown.backgroundOpacityText = "0.875";

        ClientHudSettings saved = draft.validate(baseline).toValidatedSettings();
        assertEquals(1.125F, saved.getEffectPanel().getPanelScale(), 0.0001F);
        assertEquals(1.333F, saved.getEffectPanel().getTimerTextScale(), 0.0001F);
        assertEquals(0.125F, saved.getEffectPanel().getBackgroundOpacity(), 0.0001F);

        // Rebuilding the draft from saved settings must remain clean (equal to savedBaseline).
        HudConfigDraft reopened = HudConfigDraft.fromSettings(saved);
        assertEquals("1.125", reopened.effect.panelScaleText);
        assertEquals("1.333", reopened.effect.timerTextScaleText);
        assertEquals("0.125", reopened.effect.backgroundOpacityText);
        assertEquals("2.375", reopened.cooldown.panelScaleText);
        assertEquals("0.875", reopened.cooldown.backgroundOpacityText);

        HudConfigDraft.ValidationResult reopenedValidation = reopened.validate(saved);
        assertTrue(reopenedValidation.isValid());
        assertEquals(saved, reopenedValidation.toValidatedSettings());
    }

    @Test
    void invalidNumericAndHexFieldsBlockSaveWhilePreviewKeepsValidEdits() {
        ClientHudSettings baseline = ClientHudSettings.defaults();
        HudConfigDraft draft = HudConfigDraft.fromSettings(baseline);

        // Valid edit on cooldown offsetX + invalid edits on effect fields.
        draft.cooldown.offsetXText = "-24";
        draft.effect.offsetXText = "5000";
        draft.effect.offsetYText = "abc";
        draft.effect.panelScaleText = "4.5";
        draft.effect.iconSizeText = "4";
        draft.effect.timerTextScaleText = "0.2";
        draft.effect.entrySpacingText = "-1";
        draft.effect.backgroundOpacityText = "1.5";
        draft.effect.timerColorText = "#GGGGGG";
        draft.cooldown.timerColorText = "FFFFFF";

        HudConfigDraft.ValidationResult result = draft.validate(baseline);
        assertFalse(result.isValid());
        assertEquals(9, result.getFieldErrors().size());
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_OFFSET_X));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_OFFSET_Y));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_PANEL_SCALE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_ICON_SIZE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_TIMER_TEXT_SCALE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_ENTRY_SPACING));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_BG_OPACITY));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_TIMER_COLOR));
        assertTrue(result.hasError(HudConfigDraft.FIELD_COOLDOWN_TIMER_COLOR));
        assertNotNull(result.getFirstErrorMessage());

        assertThrows(IllegalStateException.class, result::toValidatedSettings, "Invalid draft must never produce validated settings");

        // Preview retains valid edits (-24) while safely falling back invalid fields to baseline.
        ClientHudSettings preview = result.toPreviewSettings();
        assertEquals(-24, preview.getCooldownPanel().getOffsetX());
        assertEquals(baseline.getEffectPanel().getOffsetX(), preview.getEffectPanel().getOffsetX());
        assertEquals(baseline.getEffectPanel().getTimerColorHex(), preview.getEffectPanel().getTimerColorHex());
        assertEquals(baseline.getCooldownPanel().getTimerColorHex(), preview.getCooldownPanel().getTimerColorHex());
    }

    @Test
    void extremeNonFiniteEmptyAndOppositeBoundaryInputsFailValidation() {
        ClientHudSettings baseline = ClientHudSettings.defaults();
        HudConfigDraft draft = HudConfigDraft.fromSettings(baseline);

        draft.effect.offsetXText = "-4097";
        draft.effect.offsetYText = " ";
        draft.effect.panelScaleText = "NaN";
        draft.effect.iconSizeText = "65";
        draft.effect.timerTextScaleText = "Infinity";
        draft.effect.entrySpacingText = "33";
        draft.effect.backgroundOpacityText = "-0.01";
        draft.cooldown.panelScaleText = "-Infinity";
        draft.cooldown.backgroundOpacityText = "";

        HudConfigDraft.ValidationResult result = draft.validate(baseline);
        assertFalse(result.isValid());
        assertEquals(9, result.getFieldErrors().size());
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_OFFSET_X));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_OFFSET_Y));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_PANEL_SCALE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_ICON_SIZE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_TIMER_TEXT_SCALE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_ENTRY_SPACING));
        assertTrue(result.hasError(HudConfigDraft.FIELD_EFFECT_BG_OPACITY));
        assertTrue(result.hasError(HudConfigDraft.FIELD_COOLDOWN_PANEL_SCALE));
        assertTrue(result.hasError(HudConfigDraft.FIELD_COOLDOWN_BG_OPACITY));
        assertThrows(IllegalStateException.class, result::toValidatedSettings);
    }

    @Test
    void resetFromSettingsClearsInvalidDraftErrors() {
        ClientHudSettings defaults = ClientHudSettings.defaults();
        HudConfigDraft draft = HudConfigDraft.fromSettings(defaults);
        draft.itemCooldownOverlayEnabled = false;
        draft.effectDisplayMode = EffectDisplayMode.COMPACT;
        draft.cooldown.enabled = true;
        draft.effect.timerColorText = "bad";
        draft.cooldown.offsetYText = "99999";
        assertFalse(draft.validate(defaults).isValid());

        draft.resetFromSettings(defaults);
        HudConfigDraft.ValidationResult afterReset = draft.validate(defaults);
        assertTrue(afterReset.isValid());
        ClientHudSettings reset = afterReset.toValidatedSettings();
        assertTrue(reset.isItemCooldownOverlayEnabled());
        assertEquals(EffectDisplayMode.AUTO, reset.getEffectDisplayMode());
        assertFalse(reset.getCooldownPanel().isEnabled());
        assertEquals(defaults, reset);
    }
}