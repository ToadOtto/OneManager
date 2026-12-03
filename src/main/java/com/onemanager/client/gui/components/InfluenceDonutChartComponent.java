package com.onemanager.client.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.onemanager.client.gui.CharHistoryScreen;
import com.onemanager.client.gui.faction.FactionColorTheme;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Renders the circular influence donut chart with faction-colored arcs, neutral gray arc,
 * percentage labels inside segments (dominant faction glows with its faction color),
 * crisp centered State Brand icon inside the ring, and hover tooltips.
 */
public class InfluenceDonutChartComponent extends BaseComponent {
    private static final List<ClientTooltipComponent> EMPTY_TOOLTIP = Collections.emptyList();

    public record Segment(
            UUID factionId,
            String name,
            int colorRgb,
            int npcCount,
            int percent,
            double share,
            boolean dominant,
            boolean neutral
    ) {}

    private record ArcSpan(Segment segment, double startAngle, double endAngle) {}

    private final List<Segment> segments;
    private final List<ArcSpan> arcs = new ArrayList<>();
    private final int size;
    private final float outerRadius;
    private final float innerRadius;
    private Segment hoveredSegment = null;

    public InfluenceDonutChartComponent(List<Segment> segments, int size) {
        this.segments = segments != null ? segments : Collections.emptyList();
        this.size = Math.max(120, size);
        this.outerRadius = (this.size / 2.0f) - 4.0f;
        this.innerRadius = this.outerRadius * 0.54f;
        this.sizing(Sizing.fixed(this.size), Sizing.fixed(this.size));
        this.tooltip(EMPTY_TOOLTIP);
        computeArcs();
    }

    private void computeArcs() {
        arcs.clear();
        double totalShare = 0.0;
        for (Segment s : segments) {
            if (s.share() > 0.0) {
                totalShare += s.share();
            }
        }
        if (totalShare <= 0.0) return;

        // Start at 12 o'clock (-PI/2) and sweep clockwise (+angle in screen Y-down coords)
        double angle = -Math.PI / 2.0;
        for (Segment s : segments) {
            if (s.share() <= 0.0) continue;
            double sweep = (s.share() / totalShare) * (Math.PI * 2.0);
            arcs.add(new ArcSpan(s, angle, angle + sweep));
            angle += sweep;
        }
    }

    @Override
    public boolean shouldDrawTooltip(double mouseX, double mouseY) {
        return hoveredSegment != null;
    }

    @Override
    public void drawTooltip(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (hoveredSegment == null) return;

        List<Component> lines = new ArrayList<>();
        if (hoveredSegment.neutral()) {
            lines.add(Component.literal("Нейтральные жители").withStyle(ChatFormatting.GRAY));
        } else {
            int col = hoveredSegment.colorRgb();
            lines.add(Component.literal(hoveredSegment.name()).withStyle(st -> st.withColor(col)));
        }
        lines.add(Component.literal("Влияние: " + hoveredSegment.percent() + "%").withStyle(ChatFormatting.WHITE));
        lines.add(Component.literal("Жителей: " + hoveredSegment.npcCount()).withStyle(ChatFormatting.GRAY));
        if (hoveredSegment.dominant()) {
            lines.add(Component.literal("Доминирующая фракция").withStyle(ChatFormatting.GOLD));
        }

        Font font = Minecraft.getInstance().font;
        context.pose().pushPose();
        context.pose().translate(0.0F, 0.0F, 800.0F);
        RenderSystem.disableDepthTest();
        context.renderComponentTooltip(font, lines, mouseX, mouseY);
        context.flush();
        RenderSystem.enableDepthTest();
        context.pose().popPose();
    }

    @Override
    public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        float cx = this.x + this.size / 2.0f;
        float cy = this.y + this.size / 2.0f;

        updateHover(mouseX, mouseY, cx, cy);

        Matrix4f mat = context.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        if (arcs.isEmpty()) {
            drawAnnulusArc(mat, cx, cy, innerRadius, outerRadius, -Math.PI / 2.0, Math.PI * 1.5, 0xFF282D38);
        } else {
            for (ArcSpan arc : arcs) {
                int argb = 0xFF000000 | (arc.segment().colorRgb() & 0xFFFFFF);
                if (hoveredSegment == arc.segment()) {
                    argb = 0xFF000000 | FactionColorTheme.blendRgb(arc.segment().colorRgb(), 0xFFFFFF, 0.16f);
                }
                drawAnnulusArc(mat, cx, cy, innerRadius, outerRadius, arc.startAngle(), arc.endAngle(), argb);
            }
            // Subtle dark ring borders on inner & outer circumference
            drawAnnulusArc(mat, cx, cy, outerRadius - 1.2f, outerRadius, -Math.PI / 2.0, Math.PI * 1.5, 0xCC0A0C10);
            drawAnnulusArc(mat, cx, cy, innerRadius, innerRadius + 1.2f, -Math.PI / 2.0, Math.PI * 1.5, 0xCC0A0C10);
        }

        // Draw crisp centered State Brand icon inside the donut hole (integer 3x scale = 48x48)
        int brandSize = Math.max(32, ((int) (innerRadius * 1.15f) / 16) * 16);
        int bx = Math.round(cx - brandSize / 2.0f);
        int by = Math.round(cy - brandSize / 2.0f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        context.blit(CharHistoryScreen.ICON_STATE_BRAND, bx, by, brandSize, brandSize, 0, 0, 16, 16, 16, 16);

        // Draw percentage numbers inside segments
        Font font = Minecraft.getInstance().font;
        if (font != null) {
            float midRadius = (innerRadius + outerRadius) / 2.0f;
            for (ArcSpan arc : arcs) {
                double sweep = arc.endAngle() - arc.startAngle();
                if (sweep < Math.toRadians(12.0)) {
                    continue;
                }
                double midAngle = (arc.startAngle() + arc.endAngle()) / 2.0;
                float tx = cx + (float) (Math.cos(midAngle) * midRadius);
                float ty = cy + (float) (Math.sin(midAngle) * midRadius);

                String text = String.valueOf(arc.segment().percent());
                int textW = font.width(text);
                int drawX = Math.round(tx - textW / 2.0f);
                int drawY = Math.round(ty - font.lineHeight / 2.0f);

                int textColor = arc.segment().dominant()
                        ? FactionColorTheme.fromRgb(arc.segment().colorRgb()).dominantGlowArgb()
                        : 0xFFFFFFFF;

                drawOutlinedString(context, font, text, drawX, drawY, textColor);
            }
        }
    }

    private void updateHover(int mouseX, int mouseY, float cx, float cy) {
        float dx = mouseX - cx;
        float dy = mouseY - cy;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < innerRadius || dist > outerRadius || arcs.isEmpty()) {
            hoveredSegment = null;
            return;
        }
        double angle = Math.atan2(dy, dx);
        // Normalize angle into [-PI/2, 3*PI/2)
        while (angle < -Math.PI / 2.0) angle += Math.PI * 2.0;
        while (angle >= Math.PI * 1.5) angle -= Math.PI * 2.0;

        hoveredSegment = null;
        for (ArcSpan arc : arcs) {
            if (angle >= arc.startAngle() && angle <= arc.endAngle()) {
                hoveredSegment = arc.segment();
                break;
            }
        }
    }

    private static void drawOutlinedString(OwoUIDrawContext context, Font font, String text, int x, int y, int color) {
        context.drawString(font, text, x - 1, y, 0xFF000000, false);
        context.drawString(font, text, x + 1, y, 0xFF000000, false);
        context.drawString(font, text, x, y - 1, 0xFF000000, false);
        context.drawString(font, text, x, y + 1, 0xFF000000, false);
        context.drawString(font, text, x, y, color, false);
    }

    private static void drawAnnulusArc(Matrix4f mat, float cx, float cy, float rIn, float rOut, double startAngle, double endAngle, int argb) {
        double sweep = endAngle - startAngle;
        if (sweep <= 0.0001) return;

        int steps = Math.max(4, (int) Math.ceil(sweep / Math.toRadians(3.0)));
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder bb = tess.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= steps; i++) {
            double ang = startAngle + sweep * (i / (double) steps);
            float cos = (float) Math.cos(ang);
            float sin = (float) Math.sin(ang);
            bb.addVertex(mat, cx + cos * rOut, cy + sin * rOut, 0.0f).setColor(r, g, b, a);
            bb.addVertex(mat, cx + cos * rIn, cy + sin * rIn, 0.0f).setColor(r, g, b, a);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }
}
