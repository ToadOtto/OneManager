package com.onemanager.network;

import com.onemanager.OneManager;
import com.onemanager.data.CharacterWorldData;
import com.onemanager.data.PlayerCharacterData;
import com.onemanager.faction.FactionBannerData;
import com.onemanager.faction.FactionData;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * C2S: A faction member updates their faction's profile, color, banner, or open/closed toggle.
 */
public record UpdateFactionC2SPacket(
        String factionId,
        String name,
        String subtitle,
        String races,
        String description,
        String residence,
        String residenceAddress,
        int colorRgb,
        boolean openForJoining,
        FactionBannerData banner
) implements CustomPacketPayload {
    public static final Type<UpdateFactionC2SPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OneManager.MOD_ID, "update_faction_c2s"));

    public static final StreamCodec<ByteBuf, UpdateFactionC2SPacket> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.factionId());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.name());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.subtitle());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.races());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.description());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.residence());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.residenceAddress());
                ByteBufCodecs.VAR_INT.encode(buf, msg.colorRgb());
                ByteBufCodecs.BOOL.encode(buf, msg.openForJoining());
                FactionBannerData.STREAM_CODEC.encode(buf, msg.banner() != null ? msg.banner() : FactionBannerData.empty());
            },
            buf -> new UpdateFactionC2SPacket(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    FactionBannerData.STREAM_CODEC.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateFactionC2SPacket msg, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.server == null) {
                return;
            }
            UUID fId;
            try {
                fId = UUID.fromString(msg.factionId());
            } catch (IllegalArgumentException e) {
                return;
            }

            CharacterWorldData worldData = CharacterWorldData.get(player.server);
            PlayerCharacterData pd = worldData.getPlayerData(player.getUUID());
            if (pd == null || !fId.toString().equals(pd.getFactionId())) {
                player.sendSystemMessage(Component.literal("Вы можете редактировать только свою фракцию!").withStyle(ChatFormatting.RED));
                return;
            }

            String cleanName = msg.name().trim();
            if (cleanName.isEmpty()) {
                player.sendSystemMessage(Component.literal("Название фракции не может быть пустым!").withStyle(ChatFormatting.RED));
                return;
            }
            FactionData duplicate = worldData.getFactionByName(cleanName);
            if (duplicate != null && !duplicate.getId().equals(fId)) {
                player.sendSystemMessage(Component.literal("Фракция с названием «" + cleanName + "» уже существует!").withStyle(ChatFormatting.RED));
                return;
            }

            boolean ok = worldData.updateFaction(
                    fId,
                    cleanName,
                    msg.subtitle(),
                    msg.races(),
                    msg.description(),
                    msg.residence(),
                    msg.residenceAddress(),
                    msg.colorRgb(),
                    msg.openForJoining(),
                    msg.banner()
            );
            if (!ok) {
                player.sendSystemMessage(Component.literal("Не удалось обновить данные фракции.").withStyle(ChatFormatting.RED));
                return;
            }

            NetworkHandler.broadcastToAll(new SyncAllCharactersPacket(worldData.save(new CompoundTag()), false));
            player.sendSystemMessage(Component.literal("Данные фракции «" + cleanName + "» сохранены!").withStyle(ChatFormatting.GREEN));
        });
    }
}
