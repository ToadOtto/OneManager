package com.onemanager.client.gui.components;

import com.onemanager.client.gui.UiSoundHelper;
import com.onemanager.client.gui.faction.FactionColorTheme;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * Interactive HSV + HEX Color Picker modal body for selecting faction color.
 */
public final class FactionColorPickerOverlay {
    private static final int[] PRESETS = {
            0x2B7EC1, 0xC93030, 0x3BA54A, 0xE88B1A,
            0x8E44AD, 0x16A085, 0xD4AF37, 0xE84393,
            0x3A86FF, 0xFF4757, 0x2ED573, 0xFFA502,
            0x70A1FF, 0x9B59B6, 0xECF0F1, 0x636E72
    };

    private FactionColorPickerOverlay() {}

    public static FlowLayout buildModal(int initialRgb, IntConsumer onApply, Runnable onClose) {
        final float[] hsv = new float[3];
        java.awt.Color.RGBtoHSB((initialRgb >> 16) & 0xFF, (initialRgb >> 8) & 0xFF, initialRgb & 0xFF, hsv);

        FlowLayout modal = Containers.verticalFlow(Sizing.fixed(260), Sizing.content());
        modal.surface(Surface.flat(0xFF14171E).and(Surface.outline(0xFF454B58)));
        modal.padding(Insets.of(12));
        modal.gap(8);
        modal.zIndex(10);

        // Header
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.child(Components.label(Component.literal("Цвет фракции").withStyle(ChatFormatting.WHITE)));
        header.child(Components.spacer());

        FlowLayout xBtn = createFlatButton("✕", 16, 16, 0xFF22262E, 0xFF353B47, 0xFF4A5263, onClose);
        header.child(xBtn);
        modal.child(header);
        modal.child(Components.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofRgb(0xFF2E3442)));

        // Preview + HEX input row
        FlowLayout previewRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        previewRow.verticalAlignment(VerticalAlignment.CENTER);
        previewRow.gap(8);

        final int[] currentRgb = {initialRgb & 0xFFFFFF};
        var previewSwatch = Components.box(Sizing.fixed(28), Sizing.fixed(20));
        previewSwatch.color(Color.ofArgb(0xFF000000 | currentRgb[0])).fill(true);

        FlowLayout swatchFrame = Containers.horizontalFlow(Sizing.fixed(30), Sizing.fixed(22));
        swatchFrame.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        swatchFrame.surface(Surface.flat(0xFF0B0D11).and(Surface.outline(0xFF454B58)));
        swatchFrame.child(previewSwatch);
        previewRow.child(swatchFrame);

        EditBoxComponent hexBox = new EditBoxComponent(Minecraft.getInstance().font, 96, 18, Component.literal("HEX"));
        hexBox.setMaxLength(7);
        hexBox.setValue(FactionColorTheme.formatHex(currentRgb[0]));

        final boolean[] suppressHexListener = {false};
        Runnable syncFromHsv = () -> {
            int rgb = java.awt.Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF;
            currentRgb[0] = rgb;
            previewSwatch.color(Color.ofArgb(0xFF000000 | rgb));
            suppressHexListener[0] = true;
            hexBox.setValue(FactionColorTheme.formatHex(rgb));
            suppressHexListener[0] = false;
        };

        hexBox.setResponder(text -> {
            if (suppressHexListener[0] || text == null) return;
            String clean = text.trim();
            if (clean.startsWith("#")) clean = clean.substring(1);
            if (clean.length() == 6) {
                try {
                    int parsed = Integer.parseInt(clean, 16) & 0xFFFFFF;
                    currentRgb[0] = parsed;
                    java.awt.Color.RGBtoHSB((parsed >> 16) & 0xFF, (parsed >> 8) & 0xFF, parsed & 0xFF, hsv);
                    previewSwatch.color(Color.ofArgb(0xFF000000 | parsed));
                } catch (NumberFormatException ignored) {
                }
            }
        });

        previewRow.child(Components.label(Component.literal("HEX:").withStyle(ChatFormatting.GRAY)));
        previewRow.child(hexBox);
        modal.child(previewRow);

        // SV square + Hue bar row
        FlowLayout pickerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(128));
        pickerRow.gap(8);
        pickerRow.horizontalAlignment(HorizontalAlignment.CENTER);

        SvSquareComponent svSquare = new SvSquareComponent(hsv, 206, 128, syncFromHsv);
        HueBarComponent hueBar = new HueBarComponent(hsv, 22, 128, syncFromHsv);
        pickerRow.child(svSquare);
        pickerRow.child(hueBar);
        modal.child(pickerRow);

        // Preset Swatches (2 rows of 8)
        FlowLayout presetsGrid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetsGrid.gap(4);
        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            row.horizontalAlignment(HorizontalAlignment.CENTER);
            row.gap(4);
            for (int col = 0; col < 8; col++) {
                int pRgb = PRESETS[rowIdx * 8 + col];
                FlowLayout sw = Containers.horizontalFlow(Sizing.fixed(25), Sizing.fixed(16));
                sw.surface(Surface.flat(0xFF000000 | pRgb).and(Surface.outline(0xFF2D3340)));
                sw.cursorStyle(CursorStyle.HAND);
                sw.mouseDown().subscribe((mx, my, btn) -> {
                    if (btn == 0) {
                        UiSoundHelper.playButtonClick();
                        java.awt.Color.RGBtoHSB((pRgb >> 16) & 0xFF, (pRgb >> 8) & 0xFF, pRgb & 0xFF, hsv);
                        syncFromHsv.run();
                        return true;
                    }
                    return false;
                });
                row.child(sw);
            }
            presetsGrid.child(row);
        }
        modal.child(presetsGrid);

        // Confirm / Cancel
        FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        btnRow.horizontalAlignment(HorizontalAlignment.CENTER);
        btnRow.gap(10);
        btnRow.child(createFlatButton("Применить", 112, 20, 0xFF16281D, 0xFF1E3829, 0xFF2D6A44, () -> {
            onApply.accept(currentRgb[0]);
            onClose.run();
        }));
        btnRow.child(createFlatButton("Отмена", 112, 20, 0xFF1A1D24, 0xFF252932, 0xFF353B46, onClose));
        modal.child(btnRow);

        return modal;
    }

    private static FlowLayout createFlatButton(String label, int w, int h, int bg, int hover, int border, Runnable onClick) {
        FlowLayout btn = Containers.horizontalFlow(Sizing.fixed(w), Sizing.fixed(h));
        btn.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        btn.surface(Surface.flat(bg).and(Surface.outline(border)));
        btn.cursorStyle(CursorStyle.HAND);
        btn.child(Components.label(Component.literal(label).withStyle(ChatFormatting.WHITE)));
        btn.mouseEnter().subscribe(() -> btn.surface(Surface.flat(hover).and(Surface.outline(border))));
        btn.mouseLeave().subscribe(() -> btn.surface(Surface.flat(bg).and(Surface.outline(border))));
        btn.mouseDown().subscribe((mx, my, b) -> {
            if (b == 0) {
                UiSoundHelper.playButtonClick();
                onClick.run();
                return true;
            }
            return false;
        });
        return btn;
    }

    private static final class SvSquareComponent extends BaseComponent {
        private final float[] hsv;
        private final int w;
        private final int h;
        private final Runnable onChange;
        private boolean dragging = false;

        SvSquareComponent(float[] hsv, int w, int h, Runnable onChange) {
            this.hsv = hsv;
            this.w = w;
            this.h = h;
            this.onChange = onChange;
            this.sizing(Sizing.fixed(w), Sizing.fixed(h));
            this.cursorStyle(CursorStyle.HAND);
        }

        private void updateAt(double localX, double localY) {
            hsv[1] = (float) Math.max(0.0, Math.min(1.0, localX / w));
            hsv[2] = (float) Math.max(0.0, Math.min(1.0, 1.0 - (localY / h)));
            onChange.run();
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            if (button == 0) {
                dragging = true;
                updateAt(mouseX, mouseY);
                return true;
            }
            return false;
        }

        @Override
        public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
            if (dragging && button == 0) {
                updateAt(mouseX, mouseY);
                return true;
            }
            return false;
        }

        @Override
        public boolean onMouseUp(double mouseX, double mouseY, int button) {
            dragging = false;
            return super.onMouseUp(mouseX, mouseY, button);
        }

        @Override
        public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            int step = 4;
            for (int sy = 0; sy < h; sy += step) {
                float v = 1.0f - (sy + step * 0.5f) / h;
                v = Math.max(0f, Math.min(1f, v));
                for (int sx = 0; sx < w; sx += step) {
                    float s = (sx + step * 0.5f) / w;
                    s = Math.max(0f, Math.min(1f, s));
                    int argb = java.awt.Color.HSBtoRGB(hsv[0], s, v);
                    context.fill(this.x + sx, this.y + sy,
                            this.x + Math.min(w, sx + step),
                            this.y + Math.min(h, sy + step),
                            argb);
                }
            }
            context.renderOutline(this.x, this.y, w, h, 0xFF3E4554);

            int cx = this.x + Math.round(hsv[1] * (w - 1));
            int cy = this.y + Math.round((1.0f - hsv[2]) * (h - 1));
            context.renderOutline(cx - 3, cy - 3, 7, 7, 0xFF000000);
            context.renderOutline(cx - 2, cy - 2, 5, 5, 0xFFFFFFFF);
        }
    }

    private static final class HueBarComponent extends BaseComponent {
        private final float[] hsv;
        private final int w;
        private final int h;
        private final Runnable onChange;
        private boolean dragging = false;

        HueBarComponent(float[] hsv, int w, int h, Runnable onChange) {
            this.hsv = hsv;
            this.w = w;
            this.h = h;
            this.onChange = onChange;
            this.sizing(Sizing.fixed(w), Sizing.fixed(h));
            this.cursorStyle(CursorStyle.HAND);
        }

        private void updateAt(double localY) {
            hsv[0] = (float) Math.max(0.0, Math.min(1.0, localY / h));
            onChange.run();
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            if (button == 0) {
                dragging = true;
                updateAt(mouseY);
                return true;
            }
            return false;
        }

        @Override
        public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
            if (dragging && button == 0) {
                updateAt(mouseY);
                return true;
            }
            return false;
        }

        @Override
        public boolean onMouseUp(double mouseX, double mouseY, int button) {
            dragging = false;
            return super.onMouseUp(mouseX, mouseY, button);
        }

        @Override
        public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            for (int sy = 0; sy < h; sy += 2) {
                float hue = (float) sy / h;
                int argb = java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f);
                context.fill(this.x, this.y + sy, this.x + w, this.y + Math.min(h, sy + 2), argb);
            }
            context.renderOutline(this.x, this.y, w, h, 0xFF3E4554);

            int cy = this.y + Math.round(hsv[0] * (h - 1));
            context.fill(this.x - 1, cy - 1, this.x + w + 1, cy + 2, 0xFF000000);
            context.fill(this.x, cy, this.x + w, cy + 1, 0xFFFFFFFF);
        }
    }
}
