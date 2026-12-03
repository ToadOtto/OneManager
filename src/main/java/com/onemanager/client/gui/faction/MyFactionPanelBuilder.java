package com.onemanager.client.gui.faction;

import com.onemanager.client.gui.UiSoundHelper;
import com.onemanager.client.gui.components.EditBoxComponent;
import com.onemanager.client.gui.components.FactionBannerComponent;
import com.onemanager.client.gui.components.FactionColorPickerOverlay;
import com.onemanager.client.gui.components.FactionLogoComponent;
import com.onemanager.client.gui.components.MultiLineEditBoxComponent;
import com.onemanager.client.gui.components.ScaledLabelComponent;
import com.onemanager.data.CharacterWorldData;
import com.onemanager.data.PlayerCharacterData;
import com.onemanager.faction.FactionBannerData;
import com.onemanager.faction.FactionData;
import com.onemanager.faction.FactionManager;
import com.onemanager.network.NetworkHandler;
import com.onemanager.network.UpdateFactionC2SPacket;
import com.onemanager.network.UploadFactionLogoC2SPacket;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Builds the "Моя Фракция" view and edit modes (plus read-only inspection when opened from Influence Board).
 * All outlines and panel tones adapt to the faction's color.
 */
public final class MyFactionPanelBuilder {
    private static final int CONTENT_WRAP_WIDTH = 440;

    private MyFactionPanelBuilder() {}

    public interface HostCallbacks {
        void startEditing(FactionData faction);
        void cancelEditing();
        void requestRebuild();
        void backToInfluenceBoard();
        OverlayContainer<FlowLayout> openModal(FlowLayout modal);
    }

    public static FlowLayout build(
            CharacterWorldData worldData,
            FactionData faction,
            boolean isMyFaction,
            boolean isInspectingFromBoard,
            FactionEditDraft editDraft,
            ScrollContainer.Scrollbar scrollbar,
            HostCallbacks host
    ) {
        if (faction == null) {
            FlowLayout empty = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            empty.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
            empty.padding(Insets.of(16));

            FlowLayout card = Containers.verticalFlow(Sizing.fixed(360), Sizing.content());
            card.surface(Surface.flat(0xFF14171E).and(Surface.outline(0xFF2B313E)));
            card.padding(Insets.of(16));
            card.horizontalAlignment(HorizontalAlignment.CENTER);
            card.gap(6);

            card.child(Components.label(Component.literal("Вы не состоите во фракции").withStyle(ChatFormatting.WHITE)));
            LabelComponent hint = Components.label(Component.literal(
                    "Используйте предмет «Новая Судьба» или «Конструкция Жизни», чтобы выбрать существующую открытую фракцию или создать новую."
            ).withStyle(ChatFormatting.GRAY));
            hint.maxWidth(320);
            card.child(hint);
            empty.child(card);
            return empty;
        }

        boolean editing = isMyFaction && editDraft != null && editDraft.factionId.equals(faction.getId());
        int activeRgb = editing ? editDraft.colorRgb : faction.getColorRgb();
        FactionColorTheme theme = FactionColorTheme.fromRgb(activeRgb);

        FlowLayout themedWrapper = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        themedWrapper.surface(Surface.flat(theme.panelBgArgb()).and(Surface.outline(theme.accentArgb())));
        themedWrapper.padding(Insets.of(8));
        themedWrapper.gap(6);

        if (editing) {
            buildEditMode(themedWrapper, faction, editDraft, theme, scrollbar, host);
        } else {
            buildViewMode(themedWrapper, worldData, faction, isMyFaction, isInspectingFromBoard, theme, scrollbar, host);
        }

        return themedWrapper;
    }

    // =========================================================================
    // VIEW MODE
    // =========================================================================

    private static void buildViewMode(
            FlowLayout root,
            CharacterWorldData worldData,
            FactionData faction,
            boolean isMyFaction,
            boolean isInspectingFromBoard,
            FactionColorTheme theme,
            ScrollContainer.Scrollbar scrollbar,
            HostCallbacks host
    ) {
        // Top action bar
        FlowLayout topBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        topBar.verticalAlignment(VerticalAlignment.CENTER);

        if (isInspectingFromBoard) {
            topBar.child(createButton(
                    "← Назад к Доске Влияния", 160, 20,
                    theme.cardBgArgb(), theme.cardHoverArgb(), theme.accentArgb(),
                    host::backToInfluenceBoard
            ));
        } else {
            topBar.child(Components.label(
                    Component.literal("Обзор фракции").withStyle(ChatFormatting.GRAY)
            ));
        }

        topBar.child(Components.spacer());

        if (isMyFaction) {
            topBar.child(createButton(
                    "Редактировать", 110, 20,
                    theme.cardBgArgb(), theme.cardHoverArgb(), theme.accentArgb(),
                    () -> host.startEditing(faction)
            ));
        } else {
            topBar.child(Components.label(
                    Component.literal("Только просмотр").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
            ));
        }
        root.child(topBar);
        root.child(Components.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofArgb(theme.borderSubtleArgb())));

        // Scrollable content
        FlowLayout scrollContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        scrollContent.horizontalAlignment(HorizontalAlignment.CENTER);
        scrollContent.gap(8);
        scrollContent.padding(Insets.of(4, 8, 6, 6));

        // 1. Identity visual strip: [Logo 64x64] [Banner 32x64] [Color square 20x20]
        FlowLayout visualStrip = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        visualStrip.verticalAlignment(VerticalAlignment.CENTER);
        visualStrip.horizontalAlignment(HorizontalAlignment.CENTER);
        visualStrip.gap(12);
        visualStrip.margins(Insets.top(4));

        FactionLogoComponent logoComp = new FactionLogoComponent(
                faction.getId(), faction.getLogoHash(), faction.getName(), faction.getColorRgb(), 64
        );
        logoComp.tooltip(Component.literal("Символ фракции"));
        visualStrip.child(logoComp);

        FactionBannerComponent bannerComp = new FactionBannerComponent(
                faction.getBanner(), faction.getColorRgb(), 32, 64
        );
        visualStrip.child(bannerComp);

        // Small color square on the right of the banner
        FlowLayout colorBox = Containers.horizontalFlow(Sizing.fixed(22), Sizing.fixed(22));
        colorBox.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        colorBox.surface(Surface.flat(0xFF000000 | faction.getColorRgb()).and(Surface.outline(0xFFFFFFFF)));
        colorBox.tooltip(Component.literal("Цвет фракции: " + FactionColorTheme.formatHex(faction.getColorRgb())));
        visualStrip.child(colorBox);

        scrollContent.child(visualStrip);

        // 2. Large centered faction name (NO BOLD!)
        ScaledLabelComponent bigName = new ScaledLabelComponent(
                Component.literal(faction.getName()),
                1.6f,
                0xFFFFFFFF,
                true
        );
        bigName.sizing(Sizing.fill(100), Sizing.fixed(16));
        bigName.margins(Insets.top(4));
        scrollContent.child(bigName);

        // 3. Smaller italic gray subtitle
        if (!faction.getSubtitle().isEmpty()) {
            ScaledLabelComponent subLbl = new ScaledLabelComponent(
                    Component.literal(faction.getSubtitle()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                    0.95f,
                    0xFF9EA6B4,
                    true
            );
            subLbl.sizing(Sizing.fill(100), Sizing.fixed(10));
            scrollContent.child(subLbl);
        }

        // 4. Info Cards (faction-colored borders)
        FlowLayout cardsCol = Containers.verticalFlow(Sizing.fill(92), Sizing.content());
        cardsCol.gap(6);
        cardsCol.margins(Insets.top(4));

        // Races
        String racesText = faction.getRaces().isEmpty() ? "Любые / не указаны" : faction.getRaces();
        cardsCol.child(createInfoBlock("Расы", racesText, ChatFormatting.WHITE, theme));

        // Description
        String descText = faction.getDescription().isEmpty() ? "Описание пока не заполнено." : faction.getDescription();
        cardsCol.child(createInfoBlock("Описание", descText, faction.getDescription().isEmpty() ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE, theme));

        // Residence & Address
        FlowLayout resBlock = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        resBlock.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        resBlock.padding(Insets.of(8));
        resBlock.gap(3);
        resBlock.child(Components.label(Component.literal("Резиденция").withStyle(ChatFormatting.GRAY)));
        String resName = faction.getResidence().isEmpty() ? "Не установлена" : faction.getResidence();
        String resAddr = faction.getResidenceAddress().isEmpty() ? "Адрес не указан" : faction.getResidenceAddress();
        LabelComponent resLbl = Components.label(
                Component.literal(resName).withStyle(faction.getResidence().isEmpty() ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE)
        );
        resLbl.maxWidth(CONTENT_WRAP_WIDTH);
        resBlock.child(resLbl);
        LabelComponent addrLbl = Components.label(
                Component.literal("Адрес: " + resAddr).withStyle(faction.getResidenceAddress().isEmpty() ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY)
        );
        addrLbl.maxWidth(CONTENT_WRAP_WIDTH);
        resBlock.child(addrLbl);
        cardsCol.child(resBlock);

        // Open for joining status
        FlowLayout recruitBlock = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        recruitBlock.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        recruitBlock.padding(Insets.of(8));
        recruitBlock.verticalAlignment(VerticalAlignment.CENTER);
        recruitBlock.gap(6);
        recruitBlock.child(Components.label(Component.literal("Принимает новых людей:").withStyle(ChatFormatting.GRAY)));
        boolean open = faction.isOpenForJoining();
        recruitBlock.child(Components.label(
                Component.literal(open ? "Да (открытая фракция)" : "Нет (закрытая фракция)")
                        .withStyle(open ? ChatFormatting.GREEN : ChatFormatting.RED)
        ));
        cardsCol.child(recruitBlock);

        // Influence & Players summary
        int infPct = FactionManager.getInfluencePercent(worldData, faction);
        List<PlayerCharacterData> members = FactionManager.getFactionMembers(worldData, faction.getId());
        StringBuilder memberNames = new StringBuilder();
        for (int i = 0; i < members.size(); i++) {
            PlayerCharacterData m = members.get(i);
            String mName = m.hasActiveCharacter() && !m.getActiveCharacter().getName().isEmpty()
                    ? m.getActiveCharacter().getName() + " [" + m.getLastKnownPlayerName() + "]"
                    : m.getLastKnownPlayerName();
            if (i > 0) memberNames.append(", ");
            memberNames.append(mName);
        }
        String statsSummary = "Влияние: " + infPct + "% (" + faction.getRecruitedNpcCount() + " завербованных жителей)\n"
                + "Участники (" + members.size() + "): " + (members.isEmpty() ? "нет игроков" : memberNames.toString());
        cardsCol.child(createInfoBlock("Статус и участники", statsSummary, ChatFormatting.WHITE, theme));

        scrollContent.child(cardsCol);

        ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), scrollContent);
        if (scrollbar != null) {
            scroll.scrollbar(scrollbar);
        }
        scroll.scrollbarThiccness(4);
        root.child(scroll);
    }

    private static FlowLayout createInfoBlock(String title, String body, ChatFormatting bodyColor, FactionColorTheme theme) {
        FlowLayout block = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        block.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        block.padding(Insets.of(8));
        block.gap(3);
        block.child(Components.label(Component.literal(title).withStyle(ChatFormatting.GRAY)));
        LabelComponent lbl = Components.label(Component.literal(body).withStyle(bodyColor));
        lbl.maxWidth(CONTENT_WRAP_WIDTH);
        block.child(lbl);
        return block;
    }

    // =========================================================================
    // EDIT MODE
    // =========================================================================

    private static void buildEditMode(
            FlowLayout root,
            FactionData faction,
            FactionEditDraft draft,
            FactionColorTheme theme,
            ScrollContainer.Scrollbar scrollbar,
            HostCallbacks host
    ) {
        // Header bar
        FlowLayout topBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        topBar.verticalAlignment(VerticalAlignment.CENTER);
        topBar.child(Components.label(Component.literal("Редактирование фракции").withStyle(ChatFormatting.WHITE)));
        topBar.child(Components.spacer());

        topBar.child(createButton(
                "Сохранить", 96, 20,
                0xFF16281D, 0xFF1E3829, 0xFF3FB950,
                () -> onSaveEdit(faction, draft, host)
        ).margins(Insets.right(6)));

        topBar.child(createButton(
                "Отмена", 80, 20,
                0xFF1A1D24, 0xFF252932, theme.borderSubtleArgb(),
                host::cancelEditing
        ));
        root.child(topBar);
        root.child(Components.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofArgb(theme.borderSubtleArgb())));

        FlowLayout form = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        form.padding(Insets.of(4, 10, 6, 6));
        form.gap(8);

        // 1. Visual editors row: Logo | Banner | Color
        FlowLayout visualsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        visualsRow.gap(10);
        visualsRow.verticalAlignment(VerticalAlignment.TOP);

        // 1a. Logo picker card
        FlowLayout logoCard = Containers.verticalFlow(Sizing.content(), Sizing.content());
        logoCard.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        logoCard.padding(Insets.of(8));
        logoCard.gap(5);
        logoCard.horizontalAlignment(HorizontalAlignment.CENTER);
        logoCard.child(Components.label(Component.literal("Символ").withStyle(ChatFormatting.GRAY)));
        ResourceLocation previewTex = draft.logoDirty ? FactionLogoCache.getPreviewTexture() : null;
        String previewHash = (draft.logoDirty && (draft.pendingLogoBytes == null || draft.pendingLogoBytes.length == 0))
                ? ""
                : faction.getLogoHash();
        logoCard.child(new FactionLogoComponent(faction.getId(), previewHash, draft.name, draft.colorRgb, 56, previewTex));
        logoCard.child(createButton(
                "Выбрать с ПК", 104, 18,
                theme.panelBgArgb(), theme.cardHoverArgb(), theme.accentArgb(),
                () -> FactionImagePicker.pickImageAsync(
                        bytes -> {
                            draft.pendingLogoBytes = bytes;
                            draft.logoDirty = true;
                            draft.errorText = "";
                            FactionLogoCache.setPreviewBytes(bytes);
                            host.requestRebuild();
                        },
                        err -> {
                            draft.errorText = err;
                            host.requestRebuild();
                        }
                )
        ));
        logoCard.child(createButton(
                "Сбросить", 104, 16,
                0xFF1A1D24, 0xFF282D38, theme.borderSubtleArgb(),
                () -> {
                    draft.pendingLogoBytes = new byte[0];
                    draft.logoDirty = true;
                    FactionLogoCache.clearPreview();
                    host.requestRebuild();
                }
        ));
        visualsRow.child(logoCard);

        // 1b. Banner picker card (from inventory)
        FlowLayout bannerCard = Containers.verticalFlow(Sizing.content(), Sizing.content());
        bannerCard.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        bannerCard.padding(Insets.of(8));
        bannerCard.gap(5);
        bannerCard.horizontalAlignment(HorizontalAlignment.CENTER);
        bannerCard.child(Components.label(Component.literal("Баннер (флаг)").withStyle(ChatFormatting.GRAY)));
        bannerCard.child(new FactionBannerComponent(draft.banner, draft.colorRgb, 28, 56));
        bannerCard.child(createButton(
                "Из инвентаря", 112, 18,
                theme.panelBgArgb(), theme.cardHoverArgb(), theme.accentArgb(),
                () -> openBannerPickerModal(draft, theme, host)
        ));
        bannerCard.child(createButton(
                "Убрать", 112, 16,
                0xFF1A1D24, 0xFF282D38, theme.borderSubtleArgb(),
                () -> {
                    draft.banner = FactionBannerData.empty();
                    host.requestRebuild();
                }
        ));
        visualsRow.child(bannerCard);

        // 1c. Color picker card
        FlowLayout colorCard = Containers.verticalFlow(Sizing.expand(), Sizing.content());
        colorCard.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        colorCard.padding(Insets.of(8));
        colorCard.gap(6);
        colorCard.horizontalAlignment(HorizontalAlignment.CENTER);
        colorCard.child(Components.label(Component.literal("Цвет фракции").withStyle(ChatFormatting.GRAY)));

        FlowLayout colorSwatchBox = Containers.horizontalFlow(Sizing.fixed(36), Sizing.fixed(36));
        colorSwatchBox.surface(Surface.flat(0xFF000000 | draft.colorRgb).and(Surface.outline(0xFFFFFFFF)));
        colorSwatchBox.cursorStyle(CursorStyle.HAND);
        colorSwatchBox.mouseDown().subscribe((mx, my, btn) -> {
            if (btn == 0) {
                UiSoundHelper.playButtonClick();
                openColorPickerModal(draft, host);
                return true;
            }
            return false;
        });
        colorCard.child(colorSwatchBox);

        colorCard.child(Components.label(Component.literal(FactionColorTheme.formatHex(draft.colorRgb)).withStyle(ChatFormatting.WHITE)));
        colorCard.child(createButton(
                "Выбрать цвет", 112, 18,
                theme.panelBgArgb(), theme.cardHoverArgb(), theme.accentArgb(),
                () -> openColorPickerModal(draft, host)
        ));
        visualsRow.child(colorCard);

        form.child(visualsRow);

        // 2. Text fields
        int fieldW = 430;
        form.child(createLabeledEditBox("Название:", draft.name, FactionData.MAX_NAME_LENGTH, fieldW, val -> draft.name = val));
        form.child(createLabeledEditBox("Подназвание (опционально):", draft.subtitle, FactionData.MAX_SUBTITLE_LENGTH, fieldW, val -> draft.subtitle = val));
        form.child(createLabeledEditBox("Расы (опционально):", draft.races, FactionData.MAX_RACES_LENGTH, fieldW, val -> draft.races = val));

        // Multiline description
        FlowLayout descGroup = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        descGroup.gap(3);
        descGroup.child(Components.label(Component.literal("Описание:").withStyle(ChatFormatting.GRAY)));
        MultiLineEditBoxComponent descBox = new MultiLineEditBoxComponent(
                Minecraft.getInstance().font, fieldW, 64,
                Component.literal("Описание фракции..."), Component.literal("Описание")
        );
        descBox.setCharacterLimit(FactionData.MAX_DESCRIPTION_LENGTH);
        descBox.setValue(draft.description);
        descBox.setValueListener(val -> draft.description = val);
        descGroup.child(descBox);
        form.child(descGroup);

        form.child(createLabeledEditBox("Резиденция:", draft.residence, FactionData.MAX_RESIDENCE_LENGTH, fieldW, val -> draft.residence = val));
        form.child(createLabeledEditBox("Адрес резиденции:", draft.residenceAddress, FactionData.MAX_RESIDENCE_ADDRESS_LENGTH, fieldW, val -> draft.residenceAddress = val));

        // 3. Open / Closed Switch (Green <-> Red)
        FlowLayout switchRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        switchRow.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
        switchRow.padding(Insets.of(8));
        switchRow.verticalAlignment(VerticalAlignment.CENTER);
        switchRow.gap(10);

        LabelComponent switchTitle = Components.label(Component.literal("Принимает новых людей:").withStyle(ChatFormatting.WHITE));
        switchRow.child(switchTitle);
        switchRow.child(Components.spacer());

        boolean isOpen = draft.openForJoining;
        int swBg = isOpen ? 0xFF1A472A : 0xFF4F1A20;
        int swHover = isOpen ? 0xFF236139 : 0xFF6B232B;
        int swBorder = isOpen ? 0xFF3FB950 : 0xFFE5534B;
        String swText = isOpen ? "Открытая (Да)" : "Закрытая (Нет)";

        FlowLayout switchBtn = createButton(
                swText, 130, 20,
                swBg, swHover, swBorder,
                () -> {
                    draft.openForJoining = !draft.openForJoining;
                    host.requestRebuild();
                }
        );
        switchRow.child(switchBtn);
        form.child(switchRow);

        if (draft.errorText != null && !draft.errorText.isEmpty()) {
            LabelComponent errLbl = Components.label(Component.literal(draft.errorText).withStyle(ChatFormatting.RED));
            errLbl.maxWidth(fieldW);
            form.child(errLbl);
        }

        ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), form);
        if (scrollbar != null) {
            scroll.scrollbar(scrollbar);
        }
        scroll.scrollbarThiccness(4);
        root.child(scroll);
    }

    private static FlowLayout createLabeledEditBox(String label, String initial, int maxLen, int width, Consumer<String> onChange) {
        FlowLayout group = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        group.gap(3);
        group.child(Components.label(Component.literal(label).withStyle(ChatFormatting.GRAY)));
        EditBoxComponent box = new EditBoxComponent(Minecraft.getInstance().font, width, 20, Component.literal(label));
        box.setMaxLength(maxLen);
        box.setValue(initial != null ? initial : "");
        box.setResponder(onChange);
        group.child(box);
        return group;
    }

    private static void onSaveEdit(FactionData faction, FactionEditDraft draft, HostCallbacks host) {
        String cleanName = draft.name != null ? draft.name.trim() : "";
        if (cleanName.isEmpty()) {
            draft.errorText = "Название фракции не может быть пустым!";
            host.requestRebuild();
            return;
        }

        NetworkHandler.sendToServer(new UpdateFactionC2SPacket(
                faction.getId().toString(),
                cleanName,
                draft.subtitle != null ? draft.subtitle : "",
                draft.races != null ? draft.races : "",
                draft.description != null ? draft.description : "",
                draft.residence != null ? draft.residence : "",
                draft.residenceAddress != null ? draft.residenceAddress : "",
                draft.colorRgb,
                draft.openForJoining,
                draft.banner
        ));

        if (draft.logoDirty) {
            byte[] payloadBytes = draft.pendingLogoBytes != null ? draft.pendingLogoBytes : new byte[0];
            NetworkHandler.sendToServer(new UploadFactionLogoC2SPacket(faction.getId().toString(), payloadBytes));
        }

        host.cancelEditing();
    }

    private static void openColorPickerModal(FactionEditDraft draft, HostCallbacks host) {
        AtomicReference<OverlayContainer<FlowLayout>> holder = new AtomicReference<>();
        FlowLayout modal = FactionColorPickerOverlay.buildModal(
                draft.colorRgb,
                rgb -> {
                    draft.colorRgb = rgb & 0xFFFFFF;
                    host.requestRebuild();
                },
                () -> {
                    OverlayContainer<FlowLayout> ov = holder.get();
                    if (ov != null) ov.remove();
                }
        );
        holder.set(host.openModal(modal));
    }

    private static void openBannerPickerModal(FactionEditDraft draft, FactionColorTheme theme, HostCallbacks host) {
        Minecraft mc = Minecraft.getInstance();
        List<ItemStack> banners = new ArrayList<>();
        if (mc.player != null) {
            Inventory inv = mc.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof BannerItem) {
                    banners.add(stack.copy());
                }
            }
        }

        FlowLayout modal = Containers.verticalFlow(Sizing.fixed(300), Sizing.content());
        modal.surface(Surface.flat(0xFF14171E).and(Surface.outline(theme.accentArgb())));
        modal.padding(Insets.of(12));
        modal.gap(8);
        modal.zIndex(10);

        final OverlayContainer<FlowLayout> overlay = host.openModal(modal);

        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.child(Components.label(Component.literal("Выбрать баннер из инвентаря").withStyle(ChatFormatting.WHITE)));
        header.child(Components.spacer());
        header.child(createButton("✕", 16, 16, 0xFF22262E, 0xFF353B47, 0xFF4A5263, overlay::remove));
        modal.child(header);
        modal.child(Components.box(Sizing.fill(100), Sizing.fixed(1)).color(Color.ofArgb(theme.borderSubtleArgb())));

        LabelComponent note = Components.label(Component.literal("Узоры и цвет копируются на страницу фракции; предмет остаётся в инвентаре.").withStyle(ChatFormatting.GRAY));
        note.maxWidth(276);
        modal.child(note);

        if (banners.isEmpty()) {
            LabelComponent noneLbl = Components.label(Component.literal("В вашем инвентаре нет ни одного флага (баннера).").withStyle(ChatFormatting.RED));
            noneLbl.maxWidth(276);
            modal.child(noneLbl);
        } else {
            FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            list.gap(4);
            for (ItemStack bannerStack : banners) {
                FactionBannerData data = FactionBannerData.fromItemStack(bannerStack);
                FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(40));
                row.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb())));
                row.padding(Insets.horizontal(8));
                row.gap(8);
                row.verticalAlignment(VerticalAlignment.CENTER);
                row.cursorStyle(CursorStyle.HAND);

                row.child(new FactionBannerComponent(data, draft.colorRgb, 18, 34));

                ItemComponent ic = Components.item(bannerStack);
                ic.sizing(Sizing.fixed(16), Sizing.fixed(16));
                row.child(ic);

                FlowLayout textCol = Containers.verticalFlow(Sizing.expand(), Sizing.content());
                LabelComponent bTitle = Components.label(bannerStack.getHoverName().copy().withStyle(ChatFormatting.WHITE));
                bTitle.maxWidth(190);
                textCol.child(bTitle);
                textCol.child(Components.label(Component.literal("Узоров: " + data.getLayers().size()).withStyle(ChatFormatting.GRAY)));
                row.child(textCol);

                row.mouseEnter().subscribe(() -> row.surface(Surface.flat(theme.cardHoverArgb()).and(Surface.outline(theme.accentArgb()))));
                row.mouseLeave().subscribe(() -> row.surface(Surface.flat(theme.cardBgArgb()).and(Surface.outline(theme.borderSubtleArgb()))));
                row.mouseDown().subscribe((mx, my, btn) -> {
                    if (btn == 0) {
                        UiSoundHelper.playButtonClick();
                        draft.banner = data;
                        overlay.remove();
                        host.requestRebuild();
                        return true;
                    }
                    return false;
                });
                list.child(row);
            }

            ScrollContainer<FlowLayout> scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(Math.min(180, banners.size() * 44)), list);
            scroll.scrollbarThiccness(4);
            modal.child(scroll);
        }
    }

    private static FlowLayout createButton(String text, int w, int h, int bg, int hover, int border, Runnable onClick) {
        FlowLayout btn = Containers.horizontalFlow(Sizing.fixed(w), Sizing.fixed(h));
        btn.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        btn.surface(Surface.flat(bg).and(Surface.outline(border)));
        btn.cursorStyle(CursorStyle.HAND);
        btn.child(Components.label(Component.literal(text).withStyle(ChatFormatting.WHITE)));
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
}
