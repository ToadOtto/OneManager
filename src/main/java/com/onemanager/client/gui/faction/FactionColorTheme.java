package com.onemanager.client.gui.faction;

/**
 * Computes dark-UI surface, border, and highlight colors tinted by a faction's RGB color.
 */
public record FactionColorTheme(
        int rgb,
        int accentArgb,
        int borderSubtleArgb,
        int panelBgArgb,
        int cardBgArgb,
        int cardHoverArgb,
        int dominantGlowArgb
) {
    public static FactionColorTheme fromRgb(int rgb) {
        int clean = rgb & 0xFFFFFF;
        int accent = 0xFF000000 | blendRgb(clean, 0xFFFFFF, 0.14f);
        int borderSubtle = 0xFF000000 | blendRgb(0x161A22, clean, 0.68f);
        int panelBg = 0xFF000000 | blendRgb(0x0E1015, clean, 0.20f);
        int cardBg = 0xFF000000 | blendRgb(0x13161E, clean, 0.28f);
        int cardHover = 0xFF000000 | blendRgb(0x1A202D, clean, 0.40f);
        int dominantGlow = 0xFF000000 | blendRgb(clean, 0xFFFFFF, 0.48f);
        return new FactionColorTheme(clean, accent, borderSubtle, panelBg, cardBg, cardHover, dominantGlow);
    }

    public static int blendRgb(int baseRgb, int tintRgb, float factor) {
        factor = Math.max(0.0f, Math.min(1.0f, factor));
        int r1 = (baseRgb >> 16) & 0xFF;
        int g1 = (baseRgb >> 8) & 0xFF;
        int b1 = baseRgb & 0xFF;

        int r2 = (tintRgb >> 16) & 0xFF;
        int g2 = (tintRgb >> 8) & 0xFF;
        int b2 = tintRgb & 0xFF;

        int r = Math.round(r1 + (r2 - r1) * factor);
        int g = Math.round(g1 + (g2 - g1) * factor);
        int b = Math.round(b1 + (b2 - b1) * factor);
        return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public static String formatHex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }
}
