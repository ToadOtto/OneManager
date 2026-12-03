package com.onemanager.client.gui.faction;

import com.onemanager.client.gui.UiSoundHelper;
import com.onemanager.client.gui.components.FactionLogoComponent;
import com.onemanager.client.gui.components.InfluenceDonutChartComponent;
import com.onemanager.client.gui.components.ScaledLabelComponent;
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
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Builds the "Доска Влияния" sub-tab modeled on assets/factions/influence_board_schematic.jpg:
 * - Centered donut chart with faction colors, neutral gray segment, glowing dominant %, and State Brand center
 * - Top-4 factions positioned in the 4 corners around the donut (with recruited NPC count next to icon & % box)
 * - 3 centered action stub buttons at the bottom (dismiss token, recruited residents list, recruit token)
 * - Scrollable list below when more than 4 factions exist
 */
public final class InfluenceBoardPanelBuilder {

    private InfluenceBoardPanelBuilder() {}

    public static FlowLayout build(
            CharacterWorldData worldData,
            ScrollContainer.Scrollbar scrollbar,
            Consumer<UUID> onInspectFaction,
            Function<FlowLayout, OverlayContainer<FlowLayout>> modalOpener
    ) {
        FlowLayout root = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        root.horizontalAlignment(HorizontalAlignment.CENTER);

        if (worldData == null) {
            root.child(Components.label(Component.literal("Данные мира недоступны").withStyle(ChatFormatting.GRAY)));
            return root;
        }

        List<FactionData> sorted = FactionManager.getFactionsSortedByInfluence(worldData);
        Set<UUID> dominantIds = FactionManager.getDominantFactionIds(worldData);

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
        int totalNpc = FactionManager.getEffectiveTotalNpcPopulation(worldData);
        int neutralNpc = Math.max(0, worldData.getNeutralNpcCount());
        if (neutralNpc > 0 && totalNpc > 0) {
            double neutralShare = neutralNpc / (double) totalNpc;
            int neutralPct = FactionManager.getNeutralPercent(worldData);
            segments.add(new InfluenceDonutChartComponent.Segment(
                    null, "Нейтральные жители", 0xD0D4DC, neutralNpc, neutralPct, neutralShare, false, true
            ));
        }

        FlowLayout scrollContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        scrollContent.horizontalAlignment(HorizontalAlignment.CENTER);
        scrollContent.padding(Insets.of(4, 8, 4, 4));
        scrollContent.gap(6);

        // Title
        ScaledLabelComponent headerLbl = new ScaledLabelComponent(
                Component.literal("Влияние фракций").withStyle(ChatFormatting.WHITE),
                1.25f,
                0xFFFFFFFF,
                true
        );
        headerLbl.sizing(Sizing.fill(100), Sizing.fixed(14));
        scrollContent.child(headerLbl);

        // Main 3-column layout: Left 2 corners | Donut Chart | Right 2 corners
        FlowLayout boardRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        boardRow.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        boardRow.gap(12);

        FactionData topLeft = sorted.size() > 0 ? sorted.get(0) : null;
        FactionData topRight = sorted.size() > 1 ? sorted.get(1) : null;
        FactionData bottomLeft = sorted.size() > 2 ? sorted.get(2) : null;
        FactionData bottomRight = sorted.size() > 3 ? sorted.get(3) : null;

        FlowLayout leftCol = Containers.verticalFlow(Sizing.fixed(145), Sizing.fixed(210));
        leftCol.horizontalAlignment(HorizontalAlignment.CENTER);
        leftCol.verticalAlignment(VerticalAlignment.CENTER);
        leftCol.gap(18);
        if (topLeft != null) {
            leftCol.child(createCornerCard(worldData, topLeft, dominantIds.contains(topLeft.getId()), onInspectFaction));
        }
        if (bottomLeft != null) {
            leftCol.child(createCornerCard(worldData, bottomLeft, dominantIds.contains(bottomLeft.getId()), onInspectFaction));
        }
        boardRow.child(leftCol);

        // Center Donut Chart
        InfluenceDonutChartComponent chart = new InfluenceDonutChartComponent(segments, 186);
        boardRow.child(chart);

        FlowLayout rightCol = Containers.verticalFlow(Sizing.fixed(145), Sizing.fixed(210));
        rightCol.horizontalAlignment(HorizontalAlignment.CENTER);
        rightCol.verticalAlignment(VerticalAlignment.CENTER);
        rightCol.gap(18);
        if (topRight != null) {
            rightCol.child(createCornerCard(worldData, topRight, dominantIds.contains(topRight.getId()), onInspectFaction));
        }
        if (bottomRight != null) {
            rightCol.child(createCornerCard(worldData, bottomRight, dominantIds.contains(bottomRight.getId()), onInspectFaction));
        }
        boardRow.child(rightCol);

        scrollContent.child(boardRow);

        // Bottom 3 simple icon action buttons (replacing the schematic's bottom bar)
        FlowLayout actionRow = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(28));
        actionRow.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        actionRow.gap(14);
        actionRow.margins(Insets.top(2));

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

        // Button 2: Посмотреть список завербованных жителей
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

        scrollContent.child(actionRow);

        // Overflow list for factions #5+
        if (sorted.size() > 4) {
            scrollContent.child(Components.box(Sizing.fill(90), Sizing.fixed(1)).color(Color.ofRgb(0xFF222630)).margins(Insets.top(4)));
            scrollContent.child(Components.label(
                    Component.literal("Остальные фракции (" + (sorted.size() - 4) + ")").withStyle(ChatFormatting.GRAY)
            ));
            FlowLayout overflowList = Containers.verticalFlow(Sizing.fill(90), Sizing.content());
            overflowList.gap(4);
            for (int i = 4; i < sorted.size(); i++) {
                FactionData f = sorted.get(i);
                overflowList.child(createOverflowRow(worldData, f, dominantIds.contains(f.getId()), onInspectFaction));
            }
            scrollContent.child(overflowList);
        }

        ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), scrollContent);
        if (scrollbar != null) {
            scroll.scrollbar(scrollbar);
        }
        scroll.scrollbarThiccness(4);
        root.child(scroll);
        return root;
    }

    private static FlowLayout createCornerCard(
            CharacterWorldData worldData,
            FactionData faction,
            boolean dominant,
            Consumer<UUID> onInspectFaction
    ) {
        FactionColorTheme theme = FactionColorTheme.fromRgb(faction.getColorRgb());
        int pct = FactionManager.getInfluencePercent(worldData, faction);
        int npcCount = faction.getRecruitedNpcCount();

        FlowLayout card = Containers.verticalFlow(Sizing.fixed(138), Sizing.content());
        card.horizontalAlignment(HorizontalAlignment.CENTER);
        card.padding(Insets.of(6));
        card.gap(4);
        card.cursorStyle(CursorStyle.HAND);

        int bg = dominant ? theme.cardBgArgb() : 0xFF14171E;
        int hover = theme.cardHoverArgb();
        int border = dominant ? theme.accentArgb() : 0xFF262B36;
        card.surface(Surface.flat(bg).and(Surface.outline(border)));
        card.tooltip(Component.literal(faction.getName() + "\nВлияние: " + pct + "% • Жителей: " + npcCount + "\nНажмите для обзора"));

        // Row: [Icon 44x44] + [Recruited NPC counter badge right next to icon]
        FlowLayout iconRow = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        iconRow.verticalAlignment(VerticalAlignment.CENTER);
        iconRow.gap(6);

        iconRow.child(new FactionLogoComponent(
                faction.getId(), faction.getLogoHash(), faction.getName(), faction.getColorRgb(), 44
        ));

        FlowLayout npcBadge = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(18));
        npcBadge.surface(Surface.flat(0xFF101319).and(Surface.outline(theme.borderSubtleArgb())));
        npcBadge.padding(Insets.horizontal(5));
        npcBadge.verticalAlignment(VerticalAlignment.CENTER);
        npcBadge.gap(3);
        ItemComponent villagerIcon = Components.item(new ItemStack(Items.EMERALD));
        villagerIcon.sizing(Sizing.fixed(11), Sizing.fixed(11));
        npcBadge.child(villagerIcon);
        npcBadge.child(Components.label(Component.literal(String.valueOf(npcCount)).withStyle(ChatFormatting.WHITE)));
        iconRow.child(npcBadge);

        card.child(iconRow);

        // Faction Name (NO BOLD!)
        LabelComponent nameLbl = Components.label(Component.literal(faction.getName()).withStyle(ChatFormatting.WHITE));
        nameLbl.maxWidth(124);
        card.child(nameLbl);

        // Percentage box below name (dominant lights up in faction color!)
        FlowLayout pctBox = Containers.horizontalFlow(Sizing.fixed(48), Sizing.fixed(16));
        pctBox.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        int pctBg = dominant ? theme.panelBgArgb() : 0xFF181B23;
        int pctBorder = dominant ? theme.accentArgb() : 0xFF3E4554;
        pctBox.surface(Surface.flat(pctBg).and(Surface.outline(pctBorder)));
        int pctTextCol = dominant ? theme.dominantGlowArgb() : 0xFFFFFFFF;
        pctBox.child(Components.label(Component.literal(pct + "%").withColor(pctTextCol)));
        card.child(pctBox);

        card.mouseEnter().subscribe(() -> card.surface(Surface.flat(hover).and(Surface.outline(theme.accentArgb()))));
        card.mouseLeave().subscribe(() -> card.surface(Surface.flat(bg).and(Surface.outline(border))));
        card.mouseDown().subscribe((mx, my, button) -> {
            if (button == 0 && onInspectFaction != null) {
                UiSoundHelper.playButtonClick();
                onInspectFaction.accept(faction.getId());
                return true;
            }
            return false;
        });

        return card;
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

        row.child(new FactionLogoComponent(faction.getId(), faction.getLogoHash(), faction.getName(), faction.getColorRgb(), 20));
        LabelComponent nameLbl = Components.label(Component.literal(faction.getName()).withStyle(ChatFormatting.WHITE));
        nameLbl.maxWidth(220);
        row.child(nameLbl);
        row.child(Components.spacer());
        row.child(Components.label(Component.literal("Жителей: " + npcCount).withStyle(ChatFormatting.GRAY)));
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
        FlowLayout btn = Containers.horizontalFlow(Sizing.fixed(36), Sizing.fixed(26));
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
