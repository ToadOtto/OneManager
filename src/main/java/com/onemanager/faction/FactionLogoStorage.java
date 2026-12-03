package com.onemanager.faction;

import com.onemanager.OneManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Server-side disk storage for custom faction PNG logos:
 * <world>/data/onemanager_factions/<factionId>.png
 */
public final class FactionLogoStorage {
    public static final int MAX_LOGO_BYTES = 65_536; // 64 KB
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private FactionLogoStorage() {}

    public static boolean isValidPng(byte[] bytes) {
        if (bytes == null || bytes.length < PNG_SIGNATURE.length || bytes.length > MAX_LOGO_BYTES) {
            return false;
        }
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (bytes[i] != PNG_SIGNATURE[i]) {
                return false;
            }
        }
        return true;
    }

    public static String sha256Hex(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) {
            return String.valueOf(bytes.length);
        }
    }

    public static Path getLogoDir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("onemanager_factions");
    }

    public static Path getLogoPath(MinecraftServer server, UUID factionId) {
        return getLogoDir(server).resolve(factionId.toString() + ".png");
    }

    public static String saveLogo(MinecraftServer server, UUID factionId, byte[] pngBytes) {
        if (server == null || factionId == null || !isValidPng(pngBytes)) {
            return "";
        }
        try {
            Path dir = getLogoDir(server);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            Files.write(getLogoPath(server, factionId), pngBytes);
            return sha256Hex(pngBytes);
        } catch (Exception e) {
            OneManager.LOGGER.error("Failed to save faction logo for {}", factionId, e);
            return "";
        }
    }

    public static byte[] loadLogo(MinecraftServer server, UUID factionId) {
        if (server == null || factionId == null) {
            return new byte[0];
        }
        try {
            Path path = getLogoPath(server, factionId);
            if (Files.isRegularFile(path)) {
                byte[] bytes = Files.readAllBytes(path);
                if (isValidPng(bytes)) {
                    return bytes;
                }
            }
        } catch (Exception e) {
            OneManager.LOGGER.error("Failed to load faction logo for {}", factionId, e);
        }
        return new byte[0];
    }

    public static void deleteLogo(MinecraftServer server, UUID factionId) {
        if (server == null || factionId == null) {
            return;
        }
        try {
            Files.deleteIfExists(getLogoPath(server, factionId));
        } catch (Exception e) {
            OneManager.LOGGER.error("Failed to delete faction logo for {}", factionId, e);
        }
    }
}
