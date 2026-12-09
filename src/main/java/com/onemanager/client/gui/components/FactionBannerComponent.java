package com.onemanager.client.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.onemanager.client.gui.faction.FactionColorTheme;
import com.onemanager.faction.FactionBannerData;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPattern;
import org.joml.Matrix4f;

/**
 * Renders a flat 2D Minecraft standing banner (1:2 ratio) with base dye color and all pattern layers.
 */
public class FactionBannerComponent extends BaseComponent {
    private final FactionBannerData bannerData;
    private final int factionRgb;
    private final int widthPx;
    private final int heightPx;
    private final boolean showFrame;

    public FactionBannerComponent(FactionBannerData bannerData, int factionRgb, int widthPx, int heightPx) {
        this(bannerData, factionRgb, widthPx, heightPx, true);
    }

    public FactionBannerComponent(FactionBannerData bannerData, int factionRgb, int widthPx, int heightPx, boolean showFrame) {
        this.bannerData = bannerData != null ? bannerData : FactionBannerData.empty();
        this.factionRgb = factionRgb & 0xFFFFFF;
        this.widthPx = Math.max(12, widthPx);
        this.heightPx = Math.max(24, heightPx);
        this.showFrame = showFrame;
        this.sizing(Sizing.fixed(this.widthPx), Sizing.fixed(this.heightPx));
        if (!this.bannerData.hasBanner()) {
            this.tooltip(Component.literal("Баннер не выбран"));
        } else {
            this.tooltip(Component.literal("Баннер фракции (узоров: " + this.bannerData.getLayers().size() + ")"));
        }
    }

    @Override
    public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(factionRgb);
        if (showFrame) {
            context.fill(this.x, this.y, this.x + this.widthPx, this.y + this.heightPx, theme.cardBgArgb());
        }

        int pad = showFrame ? 2 : 0;
        int rx = this.x + pad;
        int ry = this.y + pad;
        int rw = Math.max(8, this.widthPx - pad * 2);
        int rh = Math.max(16, this.heightPx - pad * 2);

        if (!bannerData.hasBanner()) {
            if (showFrame) {
                context.fill(rx + 2, ry + 2, rx + rw - 2, ry + rh - 2, 0x22000000 | factionRgb);
                context.renderOutline(rx + 2, ry + 2, rw - 4, rh - 4, theme.borderSubtleArgb());
                context.renderOutline(this.x, this.y, this.widthPx, this.heightPx, theme.accentArgb());
            } else {
                context.fill(rx, ry, rx + rw, ry + rh, 0xCC000000 | factionRgb);
            }
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, Sheets.BANNER_SHEET);

        // 1. Base banner layer
        TextureAtlasSprite baseSprite = ModelBakery.BANNER_BASE.sprite();
        DyeColor baseColor = DyeColor.byId(bannerData.getBaseColorId());
        drawBannerSpriteFront(context.pose().last().pose(), baseSprite, rx, ry, rw, rh, baseColor.getTextureDiffuseColor());

        // 2. Overlay pattern layers
        if (mc.level != null && !bannerData.getLayers().isEmpty()) {
            Registry<BannerPattern> patternReg = mc.level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
            for (FactionBannerData.BannerLayerEntry layer : bannerData.getLayers()) {
                ResourceLocation patId = ResourceLocation.tryParse(layer.patternKey());
                if (patId == null) continue;
                ResourceKey<BannerPattern> key = ResourceKey.create(Registries.BANNER_PATTERN, patId);
                Holder<BannerPattern> holder = patternReg.getHolder(key).orElse(null);
                if (holder == null) continue;
                Material mat = Sheets.getBannerMaterial(holder);
                TextureAtlasSprite patSprite = mat.sprite();
                DyeColor layerColor = DyeColor.byId(layer.dyeColorId());
                drawBannerSpriteFront(context.pose().last().pose(), patSprite, rx, ry, rw, rh, layerColor.getTextureDiffuseColor());
            }
        }

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        if (showFrame) {
            context.renderOutline(this.x, this.y, this.widthPx, this.heightPx, theme.accentArgb());
        }
    }

    private static void drawBannerSpriteFront(Matrix4f mat, TextureAtlasSprite sprite, int x, int y, int w, int h, int argbColor) {
        if (sprite == null) return;
        float r = ((argbColor >> 16) & 0xFF) / 255.0f;
        float g = ((argbColor >> 8) & 0xFF) / 255.0f;
        float b = (argbColor & 0xFF) / 255.0f;
        RenderSystem.setShaderColor(r, g, b, 1.0f);

        // Standing banner front cloth face occupies (1..21, 1..41) out of the 64x64 banner sprite
        float u0 = sprite.getU(1.0f / 64.0f);
        float u1 = sprite.getU(21.0f / 64.0f);
        float v0 = sprite.getV(1.0f / 64.0f);
        float v1 = sprite.getV(41.0f / 64.0f);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder bb = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(mat, x, y + h, 0.0f).setUv(u0, v1);
        bb.addVertex(mat, x + w, y + h, 0.0f).setUv(u1, v1);
        bb.addVertex(mat, x + w, y, 0.0f).setUv(u1, v0);
        bb.addVertex(mat, x, y, 0.0f).setUv(u0, v0);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }
}
