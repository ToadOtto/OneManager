package com.onemanager.client.gui.faction;

import com.onemanager.OneManager;
import com.onemanager.client.gui.UiSoundHelper;
import com.onemanager.client.gui.components.FactionLogoComponent;
import com.onemanager.client.gui.components.InfluenceDonutChartComponent;
import com.onemanager.client.gui.components.ScaledLabelComponent;
import com.onemanager.client.gui.components.TextureIconComponent;
import com.onemanager.data.CharacterWorldData;
import com.onemanager.faction.FactionData;
import com.onemanager.faction.FactionManager;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.OverlayContainer;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Builds the "Доска Влияния" sub-tab:
 * - Larger scale matching the Reputation tab
 * - Frameless corner faction groups (borderless cropped logo, centered name, % + villager count row at bottom)
 * - Center donut chart with pixelated all_villagers icon + total resident count, tooltip-only segments
 * - 3-pass synchronized dim & pop-out spotlight hover across faction groups and donut arcs
 * - Click on any faction element or donut segment to open that faction's overview page
 * - 3 centered action stub buttons at the bottom
 */
public final class InfluenceBoardPanelBuilder {
    public static final ResourceLocation TEXTURE_VILLAGER_ICON = ResourceLocation.fromNamespaceAndPath(
            OneManager.MOD_ID, "textures/gui/factions/villager_icon.png"
    );

    private InfluenceBoardPanelBuilder() {}

    public static FlowLayout build(
            CharacterWorldData worldData,
            ScrollContainer.Scrollbar scrollbar,
            Consumer<UUID> onInspectFaction,
            Function<FlowLayout, OverlayContainer<FlowLayout>> modalOpener
    ) {
        if (worldData == null) {
            FlowLayout empty = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            empty.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
            empty.child(Components.label(Component.literal("Данные мира недоступны").withStyle(ChatFormatting.GRAY)));
            return empty;
        }

        List<FactionData> sorted = FactionManager.getFactionsSortedByInfluence(worldData);
        Set<UUID> dominantIds = FactionManager.getDominantFactionIds(worldData);
        int totalNpc = FactionManager.getEffectiveTotalNpcPopulation(worldData);
        int neutralNpc = Math.max(0, worldData.getNeutralNpcCount());

        // Build donut segments
        List<InfluenceDonutChartComponent.Segment> segments = new ArrayList<>();
        for (FactionData f : sorted) {
            double share = FactionManager.getInfluenceShare(worldData, f);
            if (share > 0.0) {
                int pct = FactionManager.getInfluencePercent(worldData, f);
                boolean dom = dominantIds.contains(f.getId());
                segments.add(new InfluenceDonutChartComponent.Segment(
                        f.getId(), f.getName(), f.getColorRgb(), f.getRecruitedNpcCount(), pct, share, dom, false
                ));
            }
        }
        if (neutralNpc > 0 && totalNpc > 0) {
            double neutralShare = neutralNpc / (double) totalNpc;
            int neutralPct = FactionManager.getNeutralPercent(worldData);
            segments.add(new InfluenceDonutChartComponent.Segment(
                    null, "Нейтральные жители", 0xD0D4DC, neutralNpc, neutralPct, neutralShare, false, true
            ));
        }

        InfluenceDonutChartComponent chart = new InfluenceDonutChartComponent(segments, 236, totalNpc, onInspectFaction);
        List<FactionSpotlightGroup> cornerGroups = new ArrayList<>();

        FlowLayout boardContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        boardContent.horizontalAlignment(HorizontalAlignment.CENTER);
        boardContent.padding(Insets.of(4, 6, 4, 4));
        boardContent.gap(10);
        boardContent.allowOverflow(true);

        // Title (NO BOLD!)
        ScaledLabelComponent headerLbl = new ScaledLabelComponent(
                Component.literal("Влияние фракций").withStyle(ChatFormatting.WHITE),
                1.4f,
                0xFFFFFFFF,
                true
        );
        headerLbl.sizing(Sizing.fill(100), Sizing.fixed(16));
        boardContent.child(headerLbl);

        // Main 3-column layout: Left 2 corners | Donut Chart | Right 2 corners
        FlowLayout boardRow = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        boardRow.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        boardRow.gap(22);
        boardRow.allowOverflow(true);

        FactionData topLeft = sorted.size() > 0 ? sorted.get(0) : null;
        FactionData topRight = sorted.size() > 1 ? sorted.get(1) : null;
        FactionData bottomLeft = sorted.size() > 2 ? sorted.get(2) : null;
        FactionData bottomRight = sorted.size() > 3 ? sorted.get(3) : null;

        FlowLayout leftCol = Containers.verticalFlow(Sizing.fixed(168), Sizing.fixed(236));
        leftCol.horizontalAlignment(HorizontalAlignment.CENTER);
        leftCol.verticalAlignment(VerticalAlignment.CENTER);
        leftCol.gap(24);
        leftCol.allowOverflow(true);
        if (topLeft != null) {
            FactionSpotlightGroup g = createCornerGroup(worldData, topLeft, dominantIds.contains(topLeft.getId()), onInspectFaction);
            cornerGroups.add(g);
            leftCol.child(g);
        }
        if (bottomLeft != null) {
            FactionSpotlightGroup g = createCornerGroup(worldData, bottomLeft, dominantIds.contains(bottomLeft.getId()), onInspectFaction);
            cornerGroups.add(g);
            leftCol.child(g);
        }
        boardRow.child(leftCol);

        boardRow.child(chart);

        FlowLayout rightCol = Containers.verticalFlow(Sizing.fixed(168), Sizing.fixed(236));
        rightCol.horizontalAlignment(HorizontalAlignment.CENTER);
        rightCol.verticalAlignment(VerticalAlignment.CENTER);
        rightCol.gap(24);
        rightCol.allowOverflow(true);
        if (topRight != null) {
            FactionSpotlightGroup g = createCornerGroup(worldData, topRight, dominantIds.contains(topRight.getId()), onInspectFaction);
            cornerGroups.add(g);
            rightCol.child(g);
        }
        if (bottomRight != null) {
            FactionSpotlightGroup g = createCornerGroup(worldData, bottomRight, dominantIds.contains(bottomRight.getId()), onInspectFaction);
            cornerGroups.add(g);
            rightCol.child(g);
        }
        boardRow.child(rightCol);

        boardContent.child(boardRow);

        // Bottom 3 simple icon action buttons
        FlowLayout actionRow = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(30));
        actionRow.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        actionRow.gap(18);
        actionRow.margins(Insets.top(4));

        // Button 1: Жетон расторжения отношений
        actionRow.child(createActionIconButton(
                new ItemStack(Items.SHEARS),
                "Жетон расторжения отношений",
                "Купить жетон на снятие вербовки с жителя",
                0xFF28181B, 0xFF3C2227, 0xFF7D343E,
                () -> openStubModal(
                        modalOpener,
                        "Жетон расторжения отношений",
                        "Здесь будет меню покупки жетона для расторжения отношений и снятия вербовки с НПС жителя.\n\nФункционал покупки и НПС жители находятся в разработке.",
                        0xFF7D343E
                )
        ));

        // Button 2: Список завербованных жителей
        actionRow.child(createActionIconButton(
                new ItemStack(Items.WRITABLE_BOOK),
                "Список завербованных жителей",
                "Посмотреть завербованных НПС жителей",
                0xFF1A202C, 0xFF252E3E, 0xFF4A5872,
                () -> openResidentsListStubModal(worldData, sorted, modalOpener)
        ));

        // Button 3: Жетон вербовки жителя
        actionRow.child(createActionIconButton(
                new ItemStack(Items.EMERALD),
                "Жетон вербовки жителя",
                "Купить жетон на вербовку жителя",
                0xFF17271E, 0xFF20392B, 0xFF37764D,
                () -> openStubModal(
                        modalOpener,
                        "Жетон вербовки жителя",
                        "Здесь будет меню покупки жетона для вербовки нейтрального НПС жителя в вашу фракцию.\n\nФункционал покупки и НПС жители находятся в разработке.",
                        0xFF37764D
                )
        ));

        boardContent.child(actionRow);

        SpotlightBoardContainer root = new SpotlightBoardContainer(chart, cornerGroups);
        root.allowOverflow(true);

        if (sorted.size() > 4) {
            boardContent.child(Components.box(Sizing.fill(90), Sizing.fixed(1)).color(Color.ofRgb(0xFF222630)).margins(Insets.top(6)));
            boardContent.child(Components.label(
                    Component.literal("Остальные фракции (" + (sorted.size() - 4) + ")").withStyle(ChatFormatting.GRAY)
            ));
            FlowLayout overflowList = Containers.verticalFlow(Sizing.fill(90), Sizing.content());
            overflowList.gap(4);
            for (int i = 4; i < sorted.size(); i++) {
                FactionData f = sorted.get(i);
                overflowList.child(createOverflowRow(worldData, f, dominantIds.contains(f.getId()), onInspectFaction));
            }
            boardContent.child(overflowList);

            ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fill(100), boardContent);
            if (scrollbar != null) {
                scroll.scrollbar(scrollbar);
            }
            scroll.scrollbarThiccness(4);
            root.setScrollContainer(scroll);
            root.alignment(HorizontalAlignment.CENTER, VerticalAlignment.TOP);
            root.child(scroll);
        } else {
            root.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
            root.child(boardContent);
        }

        return root;
    }

    private static FactionSpotlightGroup createCornerGroup(
            CharacterWorldData worldData,
            FactionData faction,
            boolean dominant,
            Consumer<UUID> onInspectFaction
    ) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(faction.getColorRgb());
        int pct = FactionManager.getInfluencePercent(worldData, faction);
        int npcCount = faction.getRecruitedNpcCount();

        FactionSpotlightGroup group = new FactionSpotlightGroup(faction.getId(), onInspectFaction);
        group.horizontalAlignment(HorizontalAlignment.CENTER);
        group.gap(5);

        // 1. Frameless cropped symbol/logo (64x64)
        group.child(new FactionLogoComponent(
                faction.getId(), faction.getLogoHash(), faction.getName(), faction.getColorRgb(), 64, false
        ));

        // 2. Centered Faction Name (NO BOLD, scaled slightly larger)
        ScaledLabelComponent nameLbl = new ScaledLabelComponent(
                Component.literal(faction.getName()).withStyle(ChatFormatting.WHITE),
                1.1f,
                0xFFFFFFFF,
                true
        );
        nameLbl.sizing(Sizing.fixed(160), Sizing.fixed(12));
        group.child(nameLbl);

        // 3. Bottom stats row: [% box] + [villager_icon + count]
        FlowLayout statsRow = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        statsRow.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        statsRow.gap(6);

        FlowLayout pctBox = Containers.horizontalFlow(Sizing.fixed(48), Sizing.fixed(20));
        pctBox.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        int pctBg = dominant ? theme.panelBgArgb() : 0xFF181B23;
        int pctBorder = dominant ? theme.accentArgb() : 0xFF3E4554;
        pctBox.surface(Surface.flat(pctBg).and(Surface.outline(pctBorder)));
        int pctTextCol = dominant ? theme.dominantGlowArgb() : 0xFFFFFFFF;
        pctBox.child(Components.label(Component.literal(pct + "%").withColor(pctTextCol)));
        statsRow.child(pctBox);

        FlowLayout npcBox = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(20));
        npcBox.surface(Surface.flat(0xFF181B23).and(Surface.outline(0xFF3E4554)));
        npcBox.padding(Insets.horizontal(6));
        npcBox.verticalAlignment(VerticalAlignment.CENTER);
        npcBox.gap(4);
        npcBox.child(new TextureIconComponent(TEXTURE_VILLAGER_ICON, 0, 0, 16, 16, 16, 16, 14, 14));
        npcBox.child(Components.label(Component.literal(String.valueOf(npcCount)).withStyle(ChatFormatting.WHITE)));
        statsRow.child(npcBox);

        group.child(statsRow);
        return group;
    }

    /**
     * Frameless clickable faction element group (logo + name + stats row) supporting Pass-3 spotlight rendering.
     */
    private static final class FactionSpotlightGroup extends FlowLayout {
        final UUID factionId;
        private final Consumer<UUID> onInspectFaction;
        private boolean skipNormalDraw = false;

        FactionSpotlightGroup(UUID factionId, Consumer<UUID> onInspectFaction) {
            super(Sizing.fixed(164), Sizing.content(), Algorithm.VERTICAL);
            this.factionId = factionId;
            this.onInspectFaction = onInspectFaction;
            this.surface(Surface.BLANK);
            this.padding(Insets.of(4));
            this.cursorStyle(CursorStyle.HAND);
            this.allowOverflow(true);

            this.mouseDown().subscribe((mx, my, button) -> {
                if (button == 0 && this.onInspectFaction != null) {
                    UiSoundHelper.playButtonClick();
                    this.onInspectFaction.accept(this.factionId);
                    return true;
                }
                return false;
            });
        }

        void setSkipNormalDraw(boolean skip) {
            this.skipNormalDraw = skip;
        }

        boolean containsPoint(int mouseX, int mouseY) {
            return mouseX >= this.x && mouseX <= this.x + this.width
                    && mouseY >= this.y && mouseY <= this.y + this.height;
        }

        @Override
        public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            if (skipNormalDraw) {
                return;
            }
            super.draw(context, mouseX, mouseY, partialTicks, delta);
        }

        void drawSpotlight(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta, float popProgress) {
            float cx = this.x + this.width / 2.0f;
            float cy = this.y + this.height / 2.0f;
            float scale = 1.0f + 0.075f * popProgress;
            float liftY = -3.5f * popProgress;

            context.pose().pushPose();
            context.pose().translate(cx, cy + liftY, 0.0f);
            context.pose().scale(scale, scale, 1.0f);
            context.pose().translate(-cx, -cy, 0.0f);
            super.draw(context, mouseX, mouseY, partialTicks, delta);
            context.pose().popPose();
        }
    }

    /**
     * 3-pass board container:
     * Pass 1: Draws non-spotlighted elements normally.
     * Pass 2: Draws smooth dim scrim across the board when hovering any faction group or donut arc.
     * Pass 3: Draws the hovered faction's expanded donut arc + popped-out faction group cleanly above the dim scrim.
     */
    private static final class SpotlightBoardContainer extends FlowLayout {
        private final InfluenceDonutChartComponent donutChart;
        private final List<FactionSpotlightGroup> cornerGroups;
        private ScrollContainer<FlowLayout> scrollContainer = null;
        private UUID lastSpotlightFactionId = null;
        private float dimProgress = 0.0f;

        SpotlightBoardContainer(InfluenceDonutChartComponent donutChart, List<FactionSpotlightGroup> cornerGroups) {
            super(Sizing.fill(100), Sizing.fill(100), Algorithm.VERTICAL);
            this.donutChart = donutChart;
            this.cornerGroups = cornerGroups;
        }

        void setScrollContainer(ScrollContainer<FlowLayout> scrollContainer) {
            this.scrollContainer = scrollContainer;
        }

        private boolean isVisibleInScroll(io.wispforest.owo.ui.core.Component comp) {
            if (scrollContainer == null) return true;
            return comp.y() >= scrollContainer.y() - 4
                    && (comp.y() + comp.height()) <= (scrollContainer.y() + scrollContainer.height() + 4);
        }

        @Override
        public void draw(OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            // 1. Detect hovered faction across corner groups & donut arcs
            UUID groupHover = null;
            for (FactionSpotlightGroup g : cornerGroups) {
                if (g.containsPoint(mouseX, mouseY)) {
                    groupHover = g.factionId;
                    break;
                }
            }
            UUID donutHover = donutChart.computeHoveredFactionId(mouseX, mouseY);
            UUID hoveredFaction = groupHover != null ? groupHover : donutHover;

            // 2. Smoothly animate dim/pop-out progress
            float target = hoveredFaction != null ? 1.0f : 0.0f;
            float step = Math.min(1.0f, Math.max(0.08f, delta * 0.35f));
            if (dimProgress < target) {
                dimProgress = Math.min(target, dimProgress + step);
            } else if (dimProgress > target) {
                dimProgress = Math.max(target, dimProgress - step);
            }

            if (hoveredFaction != null) {
                lastSpotlightFactionId = hoveredFaction;
            } else if (dimProgress <= 0.01f) {
                lastSpotlightFactionId = null;
            }

            boolean spotlightActive = lastSpotlightFactionId != null && dimProgress > 0.01f;

            // Pass 1: Normal draw, skipping spotlighted elements to prevent ghosting
            donutChart.setSpotlightState(lastSpotlightFactionId, dimProgress);
            for (FactionSpotlightGroup g : cornerGroups) {
                g.setSkipNormalDraw(spotlightActive && lastSpotlightFactionId.equals(g.factionId));
            }
            super.draw(context, mouseX, mouseY, partialTicks, delta);
            context.flush();
            for (FactionSpotlightGroup g : cornerGroups) {
                g.setSkipNormalDraw(false);
            }

            // Pass 2 & 3: Dim overlay + popped-out spotlighted arc & faction group
            if (spotlightActive) {
                int alpha = Math.round(dimProgress * 130.0f);
                context.fill(this.x, this.y, this.x + this.width, this.y + this.height, (alpha << 24));
                context.flush();

                if (isVisibleInScroll(donutChart)) {
                    donutChart.drawSpotlightArc(context, lastSpotlightFactionId, dimProgress);
                }
                for (FactionSpotlightGroup g : cornerGroups) {
                    if (lastSpotlightFactionId.equals(g.factionId) && isVisibleInScroll(g)) {
                        g.drawSpotlight(context, mouseX, mouseY, partialTicks, delta, dimProgress);
                        break;
                    }
                }
                context.flush();
            }
        }
    }

    private static FlowLayout createOverflowRow(
            CharacterWorldData worldData,
            FactionData faction,
            boolean dominant,
            Consumer<UUID> onInspectFaction
    ) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(faction.getColorRgb());
        int pct = FactionManager.getInfluencePercent(worldData, faction);
        int npcCount = faction.getRecruitedNpcCount();

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        row.surface(Surface.flat(0xFF14171E).and(Surface.outline(0xFF262B36)));
        row.padding(Insets.horizontal(8));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(8);
        row.cursorStyle(CursorStyle.HAND);

        row.child(new FactionLogoComponent(faction.getId(), faction.getLogoHash(), faction.getName(), faction.getColorRgb(), 20, false));
        LabelComponent nameLbl = Components.label(Component.literal(faction.getName()).withStyle(ChatFormatting.WHITE));
        nameLbl.maxWidth(220);
        row.child(nameLbl);
        row.child(Components.spacer());
        row.child(new TextureIconComponent(TEXTURE_VILLAGER_ICON, 0, 0, 16, 16, 16, 16, 12, 12));
        row.child(Components.label(Component.literal(String.valueOf(npcCount)).withStyle(ChatFormatting.GRAY)));
        int pctCol = dominant ? theme.dominantGlowArgb() : 0xFFFFFFFF;
        row.child(Components.label(Component.literal(pct + "%").withColor(pctCol)));

        row.mouseEnter().subscribe(() -> row.surface(Surface.flat(theme.cardHoverArgb()).and(Surface.outline(theme.accentArgb()))));
        row.mouseLeave().subscribe(() -> row.surface(Surface.flat(0xFF14171E).and(Surface.outline(0xFF262B36))));
        row.mouseDown().subscribe((mx, my, btn) -> {
            if (btn == 0 && onInspectFaction != null) {
                UiSoundHelper.playButtonClick();
                onInspectFaction.accept(faction.getId());
                return true;
            }
            return false;
        });
        return row;
    }

    private static FlowLayout createActionIconButton(
            ItemStack iconStack,
            String title,
            String tooltipDesc,
            int bg, int hover, int border,
            Runnable onClick
    ) {
        FlowLayout btn = Containers.horizontalFlow(Sizing.fixed(42), Sizing.fixed(30));
        btn.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        btn.surface(Surface.flat(bg).and(Surface.outline(border)));
        btn.cursorStyle(CursorStyle.HAND);
        btn.tooltip(Component.literal(title + "\n" + tooltipDesc).withStyle(ChatFormatting.GRAY));

        ItemComponent ic = Components.item(iconStack);
        ic.sizing(Sizing.fixed(16), Sizing.fixed(16));
        btn.child(ic);

        btn.mouseEnter().subscribe(() -> btn.surface(Surface.flat(hover).and(Surface.outline(border))));
        btn.mouseLeave().subscribe(() -> btn.surface(Surface.flat(bg).and(Surface.outline(border))));
        btn.mouseDown().subscribe((mx, my, button) -> {
            if (button == 0) {
                UiSoundHelper.playButtonClick();
                onClick.run();
                return true;
            }
            return false;
        });
        return btn;
    }

    private static void openStubModal(
            Function<FlowLayout, OverlayContainer<FlowLayout>> modalOpener,
            String title,
            String body,
            int outlineColor
    ) {
        FlowLayout modal = Containers.verticalFlow(Sizing.fixed(290), Sizing.content());
        modal.surface(Surface.flat(0xFF14171E).and(Surface.outline(outlineColor)));
        modal.padding(Insets.of(12));
        modal.gap(8);
        modal.zIndex(10);

        OverlayContainer<FlowLayout> overlay = modalOpener.apply(modal);

        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.child(Components.label(Component.literal(title).withStyle(ChatFormatting.WHITE)));
        header.child(Components.spacer());
        header.child(createSimpleBtn("✕", 16, 16, 0xFF22262E, 0xFF353B47, 0xFF4A5263, overlay::remove));
        modal.child(header);
        modal.child(Components.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofRgb(0xFF2E3442)));

        LabelComponent bodyLbl = Components.label(Component.literal(body).withStyle(ChatFormatting.GRAY));
        bodyLbl.maxWidth(266);
        modal.child(bodyLbl);

        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        footer.horizontalAlignment(HorizontalAlignment.CENTER);
        footer.child(createSimpleBtn("Закрыть", 110, 20, 0xFF22262E, 0xFF2E3440, 0xFF454B58, overlay::remove));
        modal.child(footer);
    }

    private static void openResidentsListStubModal(
            CharacterWorldData worldData,
            List<FactionData> sorted,
            Function<FlowLayout, OverlayContainer<FlowLayout>> modalOpener
    ) {
        int totalNpc = FactionManager.getEffectiveTotalNpcPopulation(worldData);
        int neutralNpc = Math.max(0, worldData.getNeutralNpcCount());
        StringBuilder sb = new StringBuilder();
        sb.append("Всего НПС в поселении: ").append(totalNpc).append("\n");
        sb.append("Нейтральных (свободных): ").append(neutralNpc).append("\n\n");
        for (FactionData f : sorted) {
            int pct = FactionManager.getInfluencePercent(worldData, f);
            sb.append("• ").append(f.getName()).append(": ")
                    .append(f.getRecruitedNpcCount()).append(" жит. (").append(pct).append("%)\n");
        }
        sb.append("\nПоимённый список НПС жителей появится в следующем обновлении.");
        openStubModal(modalOpener, "Завербованные жители (НПС)", sb.toString(), 0xFF4A5872);
    }

    private static FlowLayout createSimpleBtn(String label, int w, int h, int bg, int hover, int border, Runnable onClick) {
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
}
