package com.onemanager.network;

import com.onemanager.OneManager;
import com.onemanager.client.ClientPacketHandler;
import com.onemanager.faction.FactionLogoStorage;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C: Syncs a faction's PNG logo bytes to the client cache.
 */
public record SyncFactionLogoS2CPacket(
        String factionId,
        String logoHash,
        byte[] pngBytes
) implements CustomPacketPayload {
    public static final Type<SyncFactionLogoS2CPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OneManager.MOD_ID, "sync_faction_logo_s2c"));

    public static final StreamCodec<ByteBuf, SyncFactionLogoS2CPacket> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.factionId());
                ByteBufCodecs.STRING_UTF8.encode(buf, msg.logoHash());
                ByteBufCodecs.BYTE_ARRAY.encode(buf, msg.pngBytes() != null ? msg.pngBytes() : new byte[0]);
            },
            buf -> new SyncFactionLogoS2CPacket(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.byteArray(FactionLogoStorage.MAX_LOGO_BYTES).decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncFactionLogoS2CPacket msg, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketHandler.handleSyncFactionLogo(msg.factionId(), msg.logoHash(), msg.pngBytes()));
    }
}
