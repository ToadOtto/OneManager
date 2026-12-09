package com.onemanager;

import com.onemanager.data.ActiveCharacter;
import com.onemanager.data.CharacterWorldData;
import com.onemanager.data.DeadCharacter;
import com.onemanager.data.MailEntry;
import com.onemanager.data.PlayerCharacterData;
import com.onemanager.faction.FactionBannerData;
import com.onemanager.faction.FactionData;
import com.onemanager.faction.FactionHistoryEntry;
import com.onemanager.faction.FactionManager;
import com.onemanager.reputation.ReputationManager;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class FactionDataTest {

    @Test
    public void testFactionAndBannerNbtRoundtrip() {
        FactionBannerData banner = new FactionBannerData(
                true,
                14,
                List.of(
                        new FactionBannerData.BannerLayerEntry("minecraft:skull", 0),
                        new FactionBannerData.BannerLayerEntry("minecraft:border", 4)
                )
        );
        UUID id = UUID.randomUUID();
        FactionData original = new FactionData(
                id,
                "Племя Бургов",
                "Клыки Леса",
                "Орки, Люди",
                "Северные воины и охотники",
                "Крепость Каменный Клык",
                "Северный тракт, 12",
                0xC93030,
                false,
                "abcd1234",
                banner,
                7,
                1700000123456L
        );

        CompoundTag tag = original.toNBT();
        FactionData loaded = FactionData.fromNBT(tag);

        assertEquals(id, loaded.getId());
        assertEquals("Племя Бургов", loaded.getName());
        assertEquals("Клыки Леса", loaded.getSubtitle());
        assertEquals("Орки, Люди", loaded.getRaces());
        assertEquals("Северные воины и охотники", loaded.getDescription());
        assertEquals("Крепость Каменный Клык", loaded.getResidence());
        assertEquals("Северный тракт, 12", loaded.getResidenceAddress());
        assertEquals(0xC93030, loaded.getColorRgb());
        assertFalse(loaded.isOpenForJoining());
        assertEquals("abcd1234", loaded.getLogoHash());
        assertEquals(7, loaded.getRecruitedNpcCount());
        assertEquals(banner, loaded.getBanner());
    }

    @Test
    public void testSeededTestFactionsAndInfluenceMath() {
        CharacterWorldData worldData = new CharacterWorldData();
        worldData.ensureTestFactionsSeeded();

        assertEquals(20, worldData.getTotalNpcPopulation());
        assertEquals(2, worldData.getNeutralNpcCount());
        assertEquals(4, worldData.getAllFactions().size());
        assertEquals(20, FactionManager.getEffectiveTotalNpcPopulation(worldData));
        assertEquals(10, FactionManager.getNeutralPercent(worldData));

        List<FactionData> sorted = FactionManager.getFactionsSortedByInfluence(worldData);
        assertEquals(4, sorted.size());
        assertEquals("Гильдия Магов", sorted.get(0).getName());
        assertEquals(10, sorted.get(0).getRecruitedNpcCount());
        assertEquals(50, FactionManager.getInfluencePercent(worldData, sorted.get(0)));

        assertEquals("Орден Рыцарей", sorted.get(1).getName());
        assertEquals(5, sorted.get(1).getRecruitedNpcCount());
        assertEquals(25, FactionManager.getInfluencePercent(worldData, sorted.get(1)));

        assertEquals("Союз Торговцев", sorted.get(2).getName());
        assertEquals(2, sorted.get(2).getRecruitedNpcCount());
        assertEquals(10, FactionManager.getInfluencePercent(worldData, sorted.get(2)));

        assertEquals("Лесной Клан", sorted.get(3).getName());
        assertEquals(1, sorted.get(3).getRecruitedNpcCount());
        assertEquals(5, FactionManager.getInfluencePercent(worldData, sorted.get(3)));

        Set<UUID> dominant = FactionManager.getDominantFactionIds(worldData);
        assertEquals(1, dominant.size());
        assertTrue(dominant.contains(sorted.get(0).getId()));
    }

    @Test
    public void testEmptyFactionAutoDeletionConservesPopulation() {
        CharacterWorldData worldData = new CharacterWorldData();
        worldData.ensureTestFactionsSeeded();

        FactionData custom = worldData.createFaction("Временная", "Тест", "", "Тестовая", 0x112233);
        assertNotNull(custom);
        custom.setRecruitedNpcCount(4);
        worldData.setTotalNpcPopulation(24); // 10 + 5 + 2 + 1 + 4 + 2 = 24

        UUID playerUuid = UUID.randomUUID();
        assertTrue(worldData.assignPlayerToFaction(playerUuid, custom.getId(), null));
        assertEquals(1, FactionManager.getPlayerMemberCount(worldData, custom.getId()));

        FactionData target = worldData.getFactionByName("Гильдия Магов");
        assertNotNull(target);

        // Switching player away from 'custom' leaves 0 players -> auto-deletes 'custom' and returns 4 NPCs to neutral
        assertTrue(worldData.assignPlayerToFaction(playerUuid, target.getId(), null));
        assertNull(worldData.getFactionById(custom.getId()));
        assertEquals(6, worldData.getNeutralNpcCount());
        assertEquals(24, FactionManager.getEffectiveTotalNpcPopulation(worldData));
    }

    @Test
    public void testPlayerResetForNewDestiny() {
        UUID uuid = UUID.randomUUID();
        PlayerCharacterData pd = new PlayerCharacterData(uuid);
        pd.setActiveCharacter(new ActiveCharacter("Герой", 25, "Эльф", "Высокий", "История", 1000L, true, 500L));
        pd.addDeadCharacter(new DeadCharacter("Предок", 60, List.of("Шахтер"), "Гильдия Магов", 900L, "Старость"));
        pd.addProfession("Шахтер", "01.01.00");
        pd.setProfessionProgress("Шахтер", 80);
        pd.addLicense("Лицензия");
        pd.setStateBrands(12);
        pd.setTaxStatus(-50L);
        pd.setMainProfessionSlots(3);
        pd.setSecondaryProfessionSlots(4);
        pd.addMail(new MailEntry(UUID.randomUUID(), "Заголовок", List.of("Текст письма"), "01.01.2026", false));
        pd.markReputationActionUsed(1, 5000L);
        pd.setFaction(UUID.randomUUID(), "Гильдия Магов");

        pd.resetForNewDestiny();

        assertFalse(pd.hasActiveCharacter());
        assertTrue(pd.getCharacterHistory().isEmpty());
        assertTrue(pd.getProfessions().isEmpty());
        assertTrue(pd.getLicenses().isEmpty());
        assertTrue(pd.getMailbox().isEmpty());
        assertEquals(0, pd.getStateBrands());
        assertEquals(0L, pd.getTaxStatus());
        assertEquals(1, pd.getMainProfessionSlots());
        assertEquals(2, pd.getSecondaryProfessionSlots());
        assertEquals(-1L, pd.getReputationActionLastUsed(1));
        assertEquals("", pd.getFactionId());
        assertEquals("", pd.getFaction());
        assertTrue(pd.hasReceivedStarterDestiny());
    }

    @Test
    public void testReputationFactionInfluenceIntegration() {
        CharacterWorldData worldData = new CharacterWorldData();
        worldData.ensureTestFactionsSeeded();

        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();

        FactionData mages = worldData.getFactionByName("Гильдия Магов");
        FactionData knights = worldData.getFactionByName("Орден Рыцарей");
        assertNotNull(mages);
        assertNotNull(knights);

        worldData.assignPlayerToFaction(p1, mages.getId(), null);
        worldData.assignPlayerToFaction(p2, knights.getId(), null);

        assertEquals(50, ReputationManager.getFactionInfluencePercent(worldData, p1));
        assertEquals(25, ReputationManager.getFactionInfluencePercent(worldData, p2));
        assertEquals(0, ReputationManager.getFactionInfluencePercent(worldData, p3));
    }

    @Test
    public void testFactionHistoryWindowAndPublicSnapshot() {
        FactionData fd = new FactionData(UUID.randomUUID(), "Тест", "", "", "", 0x336699);
        fd.setFoundedDay(12);

        // Old entry outside 2h 20m (168,000 ticks) window
        fd.addHistoryEntry(new FactionHistoryEntry(FactionHistoryEntry.Type.MONEY_INCOME, 999, "Старый доход", "День 1", 1_000L));
        // Fresh entries inside window at tick 200,000
        fd.addHistoryEntry(new FactionHistoryEntry(FactionHistoryEntry.Type.MONEY_INCOME, 300, "Доход с жителей", "День 2", 180_000L));
        fd.addHistoryEntry(new FactionHistoryEntry(FactionHistoryEntry.Type.NPC_RECRUIT, 3, "Вербовка", "День 2", 190_000L));
        fd.addHistoryEntry(new FactionHistoryEntry(FactionHistoryEntry.Type.NPC_LOSS, -1, "Потеря", "День 2", 195_000L));

        List<FactionHistoryEntry> recent = fd.getRecentLiveHistory(200_000L);
        assertEquals(3, recent.size());
        FactionHistoryEntry.HistorySummary summary = FactionHistoryEntry.computeSummary(recent);
        assertEquals(300, summary.totalMoneyDelta());
        assertEquals(2, summary.totalNpcDelta());

        // Public snapshot remains empty until refreshPublicHistorySnapshot is called
        assertTrue(fd.getPublicHistorySnapshot().isEmpty());

        fd.refreshPublicHistorySnapshot(200_000L);
        assertEquals(3, fd.getPublicHistorySnapshot().size());

        // New live entry after snapshot does NOT appear in public snapshot until next 2h 20m refresh
        fd.addHistoryEntry(new FactionHistoryEntry(FactionHistoryEntry.Type.MONEY_INCOME, 150, "Свежий доход", "День 2", 205_000L));
        assertEquals(4, fd.getRecentLiveHistory(205_000L).size());
        assertEquals(3, fd.getPublicHistorySnapshot().size());

        CompoundTag tag = fd.toNBT();
        FactionData loaded = FactionData.fromNBT(tag);
        assertEquals(12, loaded.getFoundedDay());
        assertEquals(5, loaded.getLiveHistory().size());
        assertEquals(3, loaded.getPublicHistorySnapshot().size());
    }

    @Test
    public void testAntiqueAtlasJarAndMetadataPresent() throws Exception {
        java.nio.file.Path jarPath = java.nio.file.Paths.get("mods", "Antique Atlas-1.21.1-8.0.1-NeoForge.jar");
        assertTrue(java.nio.file.Files.isRegularFile(jarPath), "Antique Atlas jar must exist in mods/");

        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(jarPath.toFile())) {
            java.util.zip.ZipEntry tomlEntry = zip.getEntry("META-INF/neoforge.mods.toml");
            assertNotNull(tomlEntry, "Antique Atlas neoforge.mods.toml must exist");
            String toml = new String(zip.getInputStream(tomlEntry).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(toml.contains("modId=\"antiqueatlas\""), "Expected antiqueatlas modId");
            assertTrue(toml.contains("version=\"8.0.1\""), "Expected version 8.0.1");
        }
    }
}
