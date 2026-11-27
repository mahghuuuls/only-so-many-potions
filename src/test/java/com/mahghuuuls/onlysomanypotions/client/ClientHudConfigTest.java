package com.mahghuuuls.onlysomanypotions.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import com.mahghuuuls.onlysomanypotions.client.layout.ClientHudSettings;
import com.mahghuuuls.onlysomanypotions.client.layout.EffectDisplayMode;
import com.mahghuuuls.onlysomanypotions.client.layout.HudAnchor;
import com.mahghuuuls.onlysomanypotions.client.layout.HudGrowthDirection;
import com.mahghuuuls.onlysomanypotions.client.layout.HudLayoutOrientation;
import com.mahghuuuls.onlysomanypotions.client.layout.PanelStyle;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Exercises real ClientHudConfig file I/O through Forge Configuration, warning logs, save round-trips,
 * and HUD-only reset isolation from sibling gameplay.cfg.
 */
class ClientHudConfigTest {
    private File previousMcHome;
    private List<String> capturedWarnings;
    private AbstractAppender warningAppender;
    private Logger coreLogger;

    @BeforeEach
    void setUp(@TempDir Path tempDir) throws Exception {
        Field mcHomeField = FMLInjectionData.class.getDeclaredField("minecraftHome");
        mcHomeField.setAccessible(true);
        previousMcHome = (File) mcHomeField.get(null);
        mcHomeField.set(null, tempDir.toFile());

        capturedWarnings = new ArrayList<>();
        coreLogger = (Logger) OnlySoManyPotionsMod.LOGGER;
        warningAppender = new AbstractAppender("ClientHudConfigTestCapture", null, null, false) {
            @Override
            public void append(LogEvent event) {
                if (event.getLevel().name().equals("WARN")) {
                    capturedWarnings.add(event.getMessage().getFormattedMessage());
                }
            }
        };
        warningAppender.start();
        coreLogger.addAppender(warningAppender);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (coreLogger != null && warningAppender != null) {
            coreLogger.removeAppender(warningAppender);
            warningAppender.stop();
        }
        Field mcHomeField = FMLInjectionData.class.getDeclaredField("minecraftHome");
        mcHomeField.setAccessible(true);
        mcHomeField.set(null, previousMcHome);
    }

    @Test
    void initCreatesDefaultsAndWarnsOnMalformedRealForgeConfigEntries(@TempDir Path tempDir) throws IOException {
        Path configDir = tempDir.resolve("config");
        ClientHudConfig.init(configDir.toFile());
        assertEquals(ClientHudSettings.defaults(), ClientHudConfig.get());
        assertTrue(capturedWarnings.isEmpty(), "Clean fresh init must emit zero warnings");

        Path clientHudFile = configDir.resolve("onlysomanypotions").resolve("client-hud.cfg");
        assertTrue(Files.exists(clientHudFile), "Expected generated client-hud.cfg on disk");

        // Write malformed numeric, boolean, hex, enum, and layout/growth entries directly to client-hud.cfg.
        String malformed = String.join(
                "\n",
                "general {",
                "    B:hudEnabled=notabool",
                "    B:keepPanelsOnScreen=true",
                "    B:itemCooldownOverlayEnabled=notabool2",
                "}",
                "effect {",
                "    S:displayMode=INVALID_MODE",
                "    S:anchor=BOGUS_ANCHOR",
                "    I:offsetX=abc",
                "    I:offsetY=-99999",
                "    D:panelScale=9.5",
                "    I:iconSize=2",
                "    D:timerTextScale=notanumber",
                "    I:entrySpacing=99",
                "    S:layout=HORIZONTAL",
                "    S:growthDirection=UP",
                "    D:backgroundOpacity=-0.2",
                "    S:timerColor=not-a-hex",
                "    B:enabled=true",
                "    B:showTimers=true",
                "    B:showSlotCounter=true",
                "}",
                "cooldown {",
                "    S:anchor=BOTTOM_RIGHT",
                "    S:timerColor=#123",
                "}"
        );
        Files.write(clientHudFile, malformed.getBytes(StandardCharsets.UTF_8));

        capturedWarnings.clear();
        ClientHudConfig.reload();

        // Verify real Forge Configuration did NOT silently swallow malformed int/double/boolean entries before warning.
        assertTrue(containsWarning("general.hudEnabled", "notabool"), "Expected boolean warning; got " + capturedWarnings);
        assertTrue(containsWarning("general.itemCooldownOverlayEnabled", "notabool2"), "Expected overlay toggle warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.displayMode", "INVALID_MODE"), "Expected displayMode warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.anchor", "BOGUS_ANCHOR"), "Expected anchor warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.offsetX", "abc"), "Expected non-numeric int warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.offsetY", "-99999"), "Expected clamped int warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.panelScale", "9.5"), "Expected clamped float warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.iconSize", "2"), "Expected clamped iconSize warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.timerTextScale", "notanumber"), "Expected non-numeric double warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.entrySpacing", "99"), "Expected clamped entrySpacing warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.growthDirection", "UP"), "Expected layout/growth mismatch warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.backgroundOpacity", "-0.2"), "Expected clamped opacity warning; got " + capturedWarnings);
        assertTrue(containsWarning("effect.timerColor", "not-a-hex"), "Expected hex warning; got " + capturedWarnings);
        assertTrue(containsWarning("cooldown.timerColor", "#123"), "Expected cooldown hex warning; got " + capturedWarnings);

        PanelStyle effect = ClientHudConfig.get().getEffectPanel();
        assertTrue(ClientHudConfig.get().isHudEnabled());
        assertEquals(HudAnchor.BOTTOM_LEFT, effect.getAnchor());
        assertEquals(8, effect.getOffsetX());
        assertEquals(PanelStyle.MIN_OFFSET, effect.getOffsetY());
        assertEquals(PanelStyle.MAX_PANEL_SCALE, effect.getPanelScale());
        assertEquals(PanelStyle.MIN_ICON_SIZE, effect.getIconSize());
        assertEquals(1.0F, effect.getTimerTextScale());
        assertEquals(PanelStyle.MAX_ENTRY_SPACING, effect.getEntrySpacing());
        assertEquals(HudGrowthDirection.LEFT, effect.getGrowthDirection());
        assertEquals(0.0F, effect.getBackgroundOpacity());
        assertEquals("#FFFFFF", effect.getTimerColorHex());
        assertEquals("#FFD166", ClientHudConfig.get().getCooldownPanel().getTimerColorHex());

        // Verify repaired file preserves full anchor/layout/growth comments.
        String repaired = new String(Files.readAllBytes(clientHudFile), StandardCharsets.UTF_8);
        assertTrue(repaired.contains("TOP_LEFT, TOP_CENTER, TOP_RIGHT"), "Full anchor comment must survive repair");
        assertTrue(repaired.contains("LEFT/RIGHT for HORIZONTAL, UP/DOWN for VERTICAL"), "Full growth comment must survive repair");
    }

    @Test
    void saveAndResetToDefaultsPersistHudOnlyWithoutTouchingGameplayCfg(@TempDir Path tempDir) throws IOException {
        Path configDir = tempDir.resolve("config");
        Path modDir = configDir.resolve("onlysomanypotions");
        Files.createDirectories(modDir);

        Path gameplayFile = modDir.resolve("gameplay.cfg");
        byte[] gameplayBytes = "effect_cap {\n    I:maxCountedEffects=4\n}\ncooldowns {\n    I:drinkingCooldownSeconds=45\n}\n"
                .getBytes(StandardCharsets.UTF_8);
        Files.write(gameplayFile, gameplayBytes);

        ClientHudConfig.init(configDir.toFile());

        PanelStyle customEffect = new PanelStyle(
                false, false, false, HudAnchor.TOP_RIGHT, -24, 18,
                2.25F, 32, 1.5F, 12, HudLayoutOrientation.VERTICAL, HudGrowthDirection.DOWN,
                0.75F, "#00FFAA", "#FFFFFF"
        );
        PanelStyle customCooldown = new PanelStyle(
                true, false, false, HudAnchor.TOP_LEFT, 14, 26,
                1.25F, 24, 0.75F, 6, HudLayoutOrientation.VERTICAL, HudGrowthDirection.UP,
                0.25F, "#FF5500", "#FFD166"
        );
        ClientHudSettings custom = new ClientHudSettings(
                false,
                false,
                false,
                EffectDisplayMode.COMPACT,
                customEffect,
                customCooldown
        );

        ClientHudConfig.save(custom);
        assertEquals(custom, ClientHudConfig.get());

        // Re-initialize from disk to confirm real persistence across client restarts.
        ClientHudConfig.init(configDir.toFile());
        assertEquals(custom, ClientHudConfig.get());

        // Reset HUD to defaults and verify gameplay.cfg is byte-for-byte untouched.
        ClientHudSettings reset = ClientHudConfig.resetToDefaults();
        assertEquals(ClientHudSettings.defaults(), reset);
        ClientHudConfig.init(configDir.toFile());
        assertEquals(ClientHudSettings.defaults(), ClientHudConfig.get());
        assertArrayEquals(gameplayBytes, Files.readAllBytes(gameplayFile), "ClientHudConfig.resetToDefaults must never modify gameplay.cfg");
        assertFalse(Files.readAllBytes(modDir.resolve("client-hud.cfg")).length == 0);
    }

    private boolean containsWarning(String keyFragment, String valueFragment) {
        for (String warning : capturedWarnings) {
            if (warning.contains(keyFragment) && warning.contains(valueFragment)) {
                return true;
            }
        }
        return false;
    }
}
