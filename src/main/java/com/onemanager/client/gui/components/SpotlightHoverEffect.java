package com.onemanager.client.gui.components;

import com.onemanager.client.gui.faction.FactionColorTheme;
import io.wispforest.owo.ui.core.OwoUIDrawContext;

/**
 * Reusable 3-pass Spotlight Hover Effect helper:
 * computes a subtle color-tinted dark scrim (faction color or custom caller RGB)
 * and enforces mandatory DrawContext flushing between Pass 2 and Pass 3.
 */
public final class SpotlightHoverEffect {

    public static final int DEFAULT_MAX_SCRIM_ALPHA = 132;
    public static final float DEFAULT_TINT_STRENGTH = 0.13f;
    public static final int DEFAULT_NEUTRAL_TINT_RGB = 0x8A93A6;

    private SpotlightHoverEffect() {}

    /**
     * Computes an ARGB scrim color using a dark base subtly tinted toward {@code tintRgb}.
     */
    public static int computeTintedScrimArgb(int tintRgb, float dimProgress) {
        return computeTintedScrimArgb(tintRgb, dimProgress, DEFAULT_MAX_SCRIM_ALPHA, DEFAULT_TINT_STRENGTH);
    }

    /**
     * Computes an ARGB scrim color with configurable maximum alpha and tint blend strength.
     */
    public static int computeTintedScrimArgb(int tintRgb, float dimProgress, int maxAlpha, float tintStrength) {
        float clampedProgress = Math.max(0.0f, Math.min(1.0f, dimProgress));
        int clampedMaxAlpha = Math.max(0, Math.min(255, maxAlpha));
        int alpha = Math.round(clampedProgress * clampedMaxAlpha);
        float clampedTint = Math.max(0.0f, Math.min(1.0f, tintStrength));
        int scrimRgb = FactionColorTheme.blendRgb(0x000000, tintRgb & 0xFFFFFF, clampedTint);
        return (alpha << 24) | (scrimRgb & 0xFFFFFF);
    }

    /**
     * Smoothly steps spotlight animation progress toward active (1.0) or inactive (0.0).
     */
    public static float stepProgress(float current, boolean active, float delta) {
        float target = active ? 1.0f : 0.0f;
        float step = Math.min(1.0f, Math.max(0.08f, delta * 0.35f));
        if (current < target) {
            return Math.min(target, current + step);
        } else if (current > target) {
            return Math.max(target, current - step);
        }
        return current;
    }

    /**
     * Pass-2 draw helper: draws the subtly tinted dark scrim and immediately flushes the draw context
     * so Pass-3 spotlighted elements (including direct Tesselator calls) always render on top.
     */
    public static void drawTintedScrim(
            OwoUIDrawContext context,
            int x,
            int y,
            int width,
            int height,
            int tintRgb,
            float dimProgress
    ) {
        drawTintedScrim(context, x, y, width, height, tintRgb, dimProgress, DEFAULT_MAX_SCRIM_ALPHA, DEFAULT_TINT_STRENGTH);
    }

    /**
     * Pass-2 draw helper with custom maximum alpha and tint blend strength.
     */
    public static void drawTintedScrim(
            OwoUIDrawContext context,
            int x,
            int y,
            int width,
            int height,
            int tintRgb,
            float dimProgress,
            int maxAlpha,
            float tintStrength
    ) {
        int argb = computeTintedScrimArgb(tintRgb, dimProgress, maxAlpha, tintStrength);
        if (((argb >>> 24) & 0xFF) <= 0) {
            return;
        }
        context.fill(x, y, x + width, y + height, argb);
        context.flush();
    }
}
