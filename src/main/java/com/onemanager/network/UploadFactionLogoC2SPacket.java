package com.onemanager.network;

import com.onemanager.OneManager;
import com.onemanager.data.CharacterWorldData;
import com.onemanager.data.PlayerCharacterData;
import com.onemanager.faction.FactionData;
import com.onemanager.faction.FactionLogoStorage;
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
 * C2S: Uploads (or clears, when pngBytes is empty) a custom PNG logo for a faction.
 */
public record UploadFactionLogoC2SPacket(
        String factionId,
        byte[] pngBytes
) implements CustomPacketPayload {
    public static final Type<UploadFactionLogoC2SPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OneManager.MOD_ID, "upload_faction_logo_c2s"));

    public static final StreamCodec<ByteBuf, UploadFactionLogoC2SPacket> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.factionId());
                byte[] bytes = msg.pngBytes() != null ? msg.pngBytes() : new byte[0];
                ByteBufCodecs.BYTE_ARRAY.encode(buf, bytes);
            },
            buf -> new UploadFactionLogoC2SPacket(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.byteArray(FactionLogoStorage.MAX_LOGO_BYTES).decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UploadFactionLogoC2SPacket msg, IPayloadContext context) {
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
            FactionData faction = worldData.getFactionById(fId);
            if (faction == null || pd == null || !fId.toString().equals(pd.getFactionId())) {
                player.sendSystemMessage(Component.literal("Вы можете менять логотип только своей фракции!").withStyle(ChatFormatting.RED));
                return;
            }

            byte[] bytes = msg.pngBytes() != null ? msg.pngBytes() : new byte[0];
            if (bytes.length == 0) {
                FactionLogoStorage.deleteLogo(player.server, fId);
                faction.setLogoHash("");
                worldData.setDirty();
                NetworkHandler.broadcastToAll(new SyncFactionLogoS2CPacket(fId.toString(), "", new byte[0]));
                NetworkHandler.broadcastToAll(new SyncAllCharactersPacket(worldData.save(new CompoundTag()), false));
                return;
            }

            if (!FactionLogoStorage.isValidPng(bytes)) {
                player.sendSystemMessage(Component.literal("Некорректный формат или размер логотипа (макс. 64 КБ PNG).").withStyle(ChatFormatting.RED));
                return;
            }

            String hash = FactionLogoStorage.saveLogo(player.server, fId, bytes);
            if (hash.isEmpty()) {
                player.sendSystemMessage(Component.literal("Не удалось сохранить логотип фракции.").withStyle(ChatFormatting.RED));
                return;
            }

            faction.setLogoHash(hash);
            worldData.setDirty();
            NetworkHandler.broadcastToAll(new SyncFactionLogoS2CPacket(fId.toString(), hash, bytes));
            NetworkHandler.broadcastToAll(new SyncAllCharactersPacket(worldData.save(new CompoundTag()), false));
        });
    }
}
