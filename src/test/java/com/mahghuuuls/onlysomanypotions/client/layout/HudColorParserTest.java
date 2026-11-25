package com.mahghuuuls.onlysomanypotions.client.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudColorParserTest {
    @Test
    void parsesValidHexColorsAndCanonicalizesCase() {
        HudColorParser.ParseResult white = HudColorParser.parse("#ffffff");
        assertTrue(white.isValid());
        assertEquals(0xFFFFFF, white.getRgb());
        assertEquals("#FFFFFF", white.getCanonicalHex());

        HudColorParser.ParseResult gold = HudColorParser.parse(" #ffd166 ");
        assertTrue(gold.isValid());
        assertEquals(0xFFD166, gold.getRgb());
        assertEquals("#FFD166", gold.getCanonicalHex());

        HudColorParser.ParseResult black = HudColorParser.parse("#000000");
        assertTrue(black.isValid());
        assertEquals(0x000000, black.getRgb());
        assertEquals("#000000", black.getCanonicalHex());
    }

    @Test
    void rejectsMalformedHexStringsAndFallsBackCleanly() {
        String[] invalidInputs = new String[] {null, "", "FFFFFF", "#FFF", "#12345", "#1234567", "#GGGGGG", "red", "#12 345"};
        for (String input : invalidInputs) {
            HudColorParser.ParseResult result = HudColorParser.parseOrFallback(input, "#FFD166");
            assertFalse(result.isValid(), "Expected invalid for input: " + input);
            assertEquals(0xFFD166, result.getRgb());
            assertEquals("#FFD166", result.getCanonicalHex());
        }
    }

    @Test
    void buildsArgbWithClampedOpacity() {
        assertEquals(0x00FFFFFF, HudColorParser.withAlpha(0xFFFFFF, -0.5F));
        assertEquals(0x80101318, HudColorParser.withAlpha(0x101318, 0.5F));
        assertEquals(0xFFFFD166, HudColorParser.withAlpha(0xFFD166, 2.0F));
    }
}
