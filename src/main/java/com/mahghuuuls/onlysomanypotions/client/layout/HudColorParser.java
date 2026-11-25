package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.Locale;

/**
 * Pure-Java parser and formatter for #RRGGBB hexadecimal HUD colors.
 */
public final class HudColorParser {
    public static final class ParseResult {
        private final boolean valid;
        private final int rgb;
        private final String canonicalHex;

        public ParseResult(boolean valid, int rgb, String canonicalHex) {
            this.valid = valid;
            this.rgb = rgb & 0xFFFFFF;
            this.canonicalHex = canonicalHex;
        }

        public boolean isValid() {
            return valid;
        }

        public int getRgb() {
            return rgb;
        }

        public String getCanonicalHex() {
            return canonicalHex;
        }
    }

    private HudColorParser() {
    }

    /**
     * Parses a strict #RRGGBB hexadecimal string.
     */
    public static ParseResult parse(String raw) {
        if (raw == null) {
            return new ParseResult(false, 0xFFFFFF, "#FFFFFF");
        }
        String trimmed = raw.trim();
        if (trimmed.length() != 7 || trimmed.charAt(0) != '#') {
            return new ParseResult(false, 0xFFFFFF, "#FFFFFF");
        }
        int rgb = 0;
        for (int i = 1; i < 7; i++) {
            int digit = Character.digit(trimmed.charAt(i), 16);
            if (digit < 0) {
                return new ParseResult(false, 0xFFFFFF, "#FFFFFF");
            }
            rgb = (rgb << 4) | digit;
        }
        return new ParseResult(true, rgb, formatRgb(rgb));
    }

    /**
     * Parses raw #RRGGBB text, returning fallbackHex's color when invalid.
     */
    public static ParseResult parseOrFallback(String raw, String fallbackHex) {
        ParseResult parsed = parse(raw);
        if (parsed.isValid()) {
            return parsed;
        }
        ParseResult fallback = parse(fallbackHex);
        if (fallback.isValid()) {
            return new ParseResult(false, fallback.getRgb(), fallback.getCanonicalHex());
        }
        return new ParseResult(false, 0xFFFFFF, "#FFFFFF");
    }

    public static String formatRgb(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    public static int withAlpha(int rgb, float opacity) {
        float clamped = Math.max(0.0F, Math.min(1.0F, opacity));
        int alpha = Math.round(clamped * 255.0F) & 0xFF;
        return (alpha << 24) | (rgb & 0xFFFFFF);
    }
}
