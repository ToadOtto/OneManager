package com.onemanager.client.gui.faction;

import com.mojang.blaze3d.platform.NativeImage;
import com.onemanager.OneManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side cache of DynamicTexture logos for factions and temporary edit previews.
 */
@EventBusSubscriber(modid = OneManager.MOD_ID, value = Dist.CLIENT)
public final class FactionLogoCache {
    private record CachedLogo(String hash, ResourceLocation location, DynamicTexture texture) {}

    private static final Map<UUID, CachedLogo> CACHE = new ConcurrentHashMap<>();
    private static CachedLogo previewLogo = null;
    private static int previewSeq = 0;

    private FactionLogoCache() {}

    public static void put(UUID factionId, String hash, byte[] pngBytes) {
        if (factionId == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;

        if (pngBytes == null || pngBytes.length == 0 || hash == null || hash.isEmpty()) {
            remove(factionId);
            return;
        }

        CachedLogo existing = CACHE.get(factionId);
        if (existing != null && hash.equals(existing.hash())) {
            return;
        }

        try (ByteArrayInputStream in = new ByteArrayInputStream(pngBytes)) {
            NativeImage image = NativeImage.read(in);
            DynamicTexture texture = new DynamicTexture(image);
            String shortHash = hash.length() > 10 ? hash.substring(0, 10) : hash;
            String idSanitized = factionId.toString().replace("-", "");
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(
                    OneManager.MOD_ID,
                    "dynamic/faction_logo_" + idSanitized + "_" + shortHash.toLowerCase()
            );
            mc.getTextureManager().register(loc, texture);

            CachedLogo previous = CACHE.put(factionId, new CachedLogo(hash, loc, texture));
            if (previous != null) {
                mc.getTextureManager().release(previous.location());
                previous.texture().close();
            }
        } catch (Exception e) {
            OneManager.LOGGER.error("Failed to decode faction logo for {}", factionId, e);
        }
    }

    public static void remove(UUID factionId) {
        if (factionId == null) return;
        CachedLogo removed = CACHE.remove(factionId);
        if (removed != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.getTextureManager().release(removed.location());
            }
            removed.texture().close();
        }
    }

    public static ResourceLocation getTexture(UUID factionId, String expectedHash) {
        if (factionId == null || expectedHash == null || expectedHash.isEmpty()) {
            return null;
        }
        CachedLogo entry = CACHE.get(factionId);
        if (entry != null && expectedHash.equals(entry.hash())) {
            return entry.location();
        }
        return entry != null ? entry.location() : null;
    }

    public static ResourceLocation setPreviewBytes(byte[] pngBytes) {
        clearPreview();
        if (pngBytes == null || pngBytes.length == 0) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return null;
        try (ByteArrayInputStream in = new ByteArrayInputStream(pngBytes)) {
            NativeImage image = NativeImage.read(in);
            DynamicTexture texture = new DynamicTexture(image);
            previewSeq++;
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(
                    OneManager.MOD_ID,
                    "dynamic/faction_logo_preview_" + previewSeq
            );
            mc.getTextureManager().register(loc, texture);
            previewLogo = new CachedLogo("preview_" + previewSeq, loc, texture);
            return loc;
        } catch (Exception e) {
            OneManager.LOGGER.error("Failed to decode preview faction logo", e);
            return null;
        }
    }

    public static ResourceLocation getPreviewTexture() {
        return previewLogo != null ? previewLogo.location() : null;
    }

    public static void clearPreview() {
        if (previewLogo != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.getTextureManager().release(previewLogo.location());
            }
            previewLogo.texture().close();
            previewLogo = null;
        }
    }

    public static void clearAll() {
        Minecraft mc = Minecraft.getInstance();
        for (CachedLogo entry : CACHE.values()) {
            if (mc != null) {
                mc.getTextureManager().release(entry.location());
            }
            entry.texture().close();
        }
        CACHE.clear();
        clearPreview();
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }
}
