package com.onemanager.client.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import com.onemanager.client.gui.UiSoundHelper;
import com.onemanager.client.gui.faction.FactionColorTheme;
import com.onemanager.faction.NpcVillagerEntry;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Square faction-framed villager head cell used in the Influence Board resident grid
 * and inside the Villager Dossier popup. Supports Pass-3 spotlight pop-out rendering.
 */
public class VillagerHeadCellComponent extends BaseComponent {

    private static final ResourceLocation VILLAGER_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

    private final NpcVillagerEntry villager;
    private final int frameColorRgb;
    private final Runnable onClick;
    private boolean skipNormalDraw = false;

    public VillagerHeadCellComponent(
            NpcVillagerEntry villager,
            int frameColorRgb,
            int cellSize,
            @Nullable Runnable onClick
    ) {
        this.villager = villager;
        this.frameColorRgb = frameColorRgb & 0xFFFFFF;
        this.onClick = onClick;
        int clampedSize = Math.max(8, cellSize);
        this.sizing(Sizing.fixed(clampedSize), Sizing.fixed(clampedSize));
        this.cursorStyle(onClick != null ? CursorStyle.HAND : CursorStyle.POINTER);
    }

    public NpcVillagerEntry getVillager() {
        return villager;
    }

    @Nullable
    public UUID getFactionId() {
        return villager != null ? villager.getFactionId() : null;
    }

    public int getFrameColorRgb() {
        return frameColorRgb;
    }

    public void setSkipNormalDraw(boolean skip) {
        this.skipNormalDraw = skip;
    }

    public boolean containsPoint(int mouseX, int mouseY) {
        return mouseX >= this.x && mouseX <= this.x + this.width
                && mouseY >= this.y && mouseY <= this.y + this.height;
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        if (button == 0 && onClick != null) {
            UiSoundHelper.playButtonClick();
            onClick.run();
            return true;
        }
        return super.onMouseDown(mouseX, mouseY, button);
    }

    @Override
    public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (skipNormalDraw) {
            return;
        }
        drawCell(context, false);
    }

    /**
     * Pass-3 spotlight draw: scales and lifts this villager head cell above the tinted scrim.
     */
    public void drawSpotlight(OwoUIDrawContext context, float popProgress, boolean primaryHover) {
        float clamped = Math.max(0.0f, Math.min(1.0f, popProgress));
        if (clamped <= 0.01f) {
            return;
        }
        float cx = this.x + this.width / 2.0f;
        float cy = this.y + this.height / 2.0f;
        float scale = primaryHover ? (1.0f + 0.18f * clamped) : (1.0f + 0.08f * clamped);
        float liftY = primaryHover ? (-2.5f * clamped) : (-1.0f * clamped);

        context.pose().pushPose();
        context.pose().translate(cx, cy + liftY, 0.0f);
        context.pose().scale(scale, scale, 1.0f);
        context.pose().translate(-cx, -cy, 0.0f);
        drawCell(context, primaryHover);
        context.pose().popPose();
    }

    private void drawCell(OwoUIDrawContext context, boolean highlighted) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(frameColorRgb);
        int bgArgb = highlighted ? theme.cardHoverArgb() : theme.cardBgArgb();
        int borderArgb = highlighted ? theme.dominantGlowArgb() : theme.accentArgb();

        // Background + 1px square faction-colored frame
        context.fill(this.x, this.y, this.x + this.width, this.y + this.height, bgArgb);
        context.fill(this.x, this.y, this.x + this.width, this.y + 1, borderArgb);
        context.fill(this.x, this.y + this.height - 1, this.x + this.width, this.y + this.height, borderArgb);
        context.fill(this.x, this.y, this.x + 1, this.y + this.height, borderArgb);
        context.fill(this.x + this.width - 1, this.y, this.x + this.width, this.y + this.height, borderArgb);

        int pad = this.width >= 18 ? 2 : 1;
        int innerSize = Math.max(4, this.width - pad * 2);
        int innerX = this.x + pad;
        int innerY = this.y + pad;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // Vanilla 64x64 villager face front (u=8, v=9, 8x8)
        context.blit(VILLAGER_TEXTURE, innerX, innerY, innerSize, innerSize, 8, 9, 8, 8, 64, 64);

        // Vanilla 64x64 villager nose overlay (u=26, v=2, 2x4) centered on lower face
        int noseW = Math.max(2, Math.round(innerSize * 0.25f));
        int noseH = Math.max(2, Math.round(innerSize * 0.44f));
        int noseX = innerX + (innerSize - noseW) / 2;
        int noseY = innerY + Math.round(innerSize * 0.50f);
        context.blit(VILLAGER_TEXTURE, noseX, noseY, noseW, noseH, 26, 2, 2, 4, 64, 64);
    }
}
