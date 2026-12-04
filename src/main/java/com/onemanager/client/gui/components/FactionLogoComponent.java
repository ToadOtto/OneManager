package com.onemanager.client.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import com.onemanager.client.gui.faction.FactionColorTheme;
import com.onemanager.client.gui.faction.FactionLogoCache;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Square faction symbol/logo component.
 * Supports framed mode (My Faction view/edit) and frameless mode (Influence Board: image cropped to size without outer box).
 */
public class FactionLogoComponent extends BaseComponent {
    private final UUID factionId;
    private final String logoHash;
    private final String factionName;
    private final int factionRgb;
    private final int size;
    private final ResourceLocation overrideTexture;
    private final boolean showFrame;

    public FactionLogoComponent(UUID factionId, String logoHash, String factionName, int factionRgb, int size) {
        this(factionId, logoHash, factionName, factionRgb, size, null, true);
    }

    public FactionLogoComponent(UUID factionId, String logoHash, String factionName, int factionRgb, int size, boolean showFrame) {
        this(factionId, logoHash, factionName, factionRgb, size, null, showFrame);
    }

    public FactionLogoComponent(UUID factionId, String logoHash, String factionName, int factionRgb, int size, ResourceLocation overrideTexture) {
        this(factionId, logoHash, factionName, factionRgb, size, overrideTexture, true);
    }

    public FactionLogoComponent(UUID factionId, String logoHash, String factionName, int factionRgb, int size, ResourceLocation overrideTexture, boolean showFrame) {
        this.factionId = factionId;
        this.logoHash = logoHash != null ? logoHash : "";
        this.factionName = factionName != null ? factionName : "?";
        this.factionRgb = factionRgb & 0xFFFFFF;
        this.size = Math.max(16, size);
        this.overrideTexture = overrideTexture;
        this.showFrame = showFrame;
        this.sizing(Sizing.fixed(this.size), Sizing.fixed(this.size));
    }

    @Override
    public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(factionRgb);
        if (showFrame) {
            context.fill(this.x, this.y, this.x + this.size, this.y + this.size, theme.cardBgArgb());
        }

        ResourceLocation tex = overrideTexture != null ? overrideTexture : FactionLogoCache.getTexture(factionId, logoHash);
        int innerPad = showFrame ? 2 : 0;
        int innerSize = Math.max(4, this.size - innerPad * 2);

        if (tex != null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            context.blit(tex, this.x + innerPad, this.y + innerPad, innerSize, innerSize, 0, 0, 1, 1, 1, 1);
        } else {
            if (showFrame) {
                int inset = Math.max(3, this.size / 6);
                context.fill(this.x + inset, this.y + inset, this.x + this.size - inset, this.y + this.size - inset, 0x33000000 | factionRgb);
                context.renderOutline(this.x + inset, this.y + inset, this.size - inset * 2, this.size - inset * 2, theme.borderSubtleArgb());
            } else {
                // Frameless soft emblem disc/badge without any square outline
                int pad = Math.max(4, this.size / 7);
                context.fill(this.x + pad, this.y + pad, this.x + this.size - pad, this.y + this.size - pad, 0x44000000 | factionRgb);
            }

            Font font = Minecraft.getInstance().font;
            if (font != null) {
                String letter = factionName.isEmpty() ? "?" : factionName.substring(0, 1).toUpperCase();
                float textScale = Math.max(1.0f, this.size / 26.0f);
                context.pose().pushPose();
                context.pose().translate(this.x + this.size / 2.0f, this.y + this.size / 2.0f, 0.0f);
                context.pose().scale(textScale, textScale, 1.0f);
                int w = font.width(letter);
                if (!showFrame) {
                    context.drawString(font, letter, -w / 2 + 1, -font.lineHeight / 2 + 1, 0xCC000000, false);
                }
                context.drawString(font, letter, -w / 2, -font.lineHeight / 2, theme.dominantGlowArgb(), false);
                context.pose().popPose();
            }
        }

        if (showFrame) {
            context.renderOutline(this.x, this.y, this.size, this.size, theme.accentArgb());
        }
    }
}
