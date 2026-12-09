package com.onemanager.faction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Persistent record for an individual settlement NPC villager displayed on the Influence Board
 * and inspected via their Faction Villager Dossier popup.
 */
public class NpcVillagerEntry {
    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_PROFESSION = "profession";
    private static final String KEY_RANK = "rank";
    private static final String KEY_LOCATION = "location";
    private static final String KEY_FACTION_ID = "faction_id";
    private static final String KEY_RECRUITED_DATE = "recruited_date";
    private static final String KEY_RECRUITED_DAY = "recruited_day";
    private static final String KEY_WEEKLY_INCOME = "weekly_income";

    private final UUID id;
    private String name;
    private String profession;
    private int rank;
    private String location;
    @Nullable
    private UUID factionId;
    private String recruitedDate;
    private int recruitedDay;
    private int weeklyIncome;

    public NpcVillagerEntry(
            UUID id,
            String name,
            String profession,
            int rank,
            String location,
            @Nullable UUID factionId,
            String recruitedDate,
            int recruitedDay
    ) {
        this(id, name, profession, rank, location, factionId, recruitedDate, recruitedDay, defaultWeeklyIncomeForRank(rank));
    }

    public NpcVillagerEntry(
            UUID id,
            String name,
            String profession,
            int rank,
            String location,
            @Nullable UUID factionId,
            String recruitedDate,
            int recruitedDay,
            int weeklyIncome
    ) {
        this.id = Objects.requireNonNullElseGet(id, UUID::randomUUID);
        this.name = cleanText(name, "Житель");
        this.profession = cleanText(profession, "Разнорабочий");
        this.rank = clampRank(rank);
        this.location = cleanText(location, "Поселение");
        this.factionId = factionId;
        this.recruitedDate = factionId != null ? cleanText(recruitedDate, "День 1") : "";
        this.recruitedDay = factionId != null ? Math.max(1, recruitedDay) : 0;
        this.weeklyIncome = Math.max(0, weeklyIncome);
    }

    public static int defaultWeeklyIncomeForRank(int rank) {
        return switch (clampRank(rank)) {
            case 1 -> 15;
            case 2 -> 25;
            case 3 -> 40;
            case 4 -> 60;
            case 5 -> 85;
            default -> 25;
        };
    }

    private static String cleanText(String value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    public static int clampRank(int rank) {
        return Math.max(1, Math.min(5, rank));
    }

    public static String formatRank(int rank) {
        int clamped = clampRank(rank);
        return switch (clamped) {
            case 1 -> "Новичок (1)";
            case 2 -> "Подмастерье (2)";
            case 3 -> "Ремесленник (3)";
            case 4 -> "Мастер (4)";
            case 5 -> "Грандмастер (5)";
            default -> "Подмастерье (2)";
        };
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = cleanText(name, "Житель");
    }

    public String getProfession() {
        return profession;
    }

    public void setProfession(String profession) {
        this.profession = cleanText(profession, "Разнорабочий");
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = clampRank(rank);
    }

    public String formatRank() {
        return formatRank(this.rank);
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = cleanText(location, "Поселение");
    }

    @Nullable
    public UUID getFactionId() {
        return factionId;
    }

    public void setFactionId(@Nullable UUID factionId) {
        this.factionId = factionId;
        if (factionId == null) {
            this.recruitedDate = "";
            this.recruitedDay = 0;
        }
    }

    public boolean isRecruited() {
        return factionId != null;
    }

    public String getRecruitedDate() {
        return recruitedDate;
    }

    public void setRecruitedDate(String recruitedDate) {
        this.recruitedDate = this.factionId != null && recruitedDate != null ? recruitedDate.trim() : "";
    }

    public int getRecruitedDay() {
        return recruitedDay;
    }

    public void setRecruitedDay(int recruitedDay) {
        this.recruitedDay = this.factionId != null ? Math.max(1, recruitedDay) : 0;
    }

    public int getDaysRecruited(int currentTotalDays) {
        if (this.factionId == null || this.recruitedDay <= 0) {
            return 0;
        }
        return Math.max(0, currentTotalDays - this.recruitedDay);
    }

    public int getWeeklyIncome() {
        return weeklyIncome;
    }

    public void setWeeklyIncome(int weeklyIncome) {
        this.weeklyIncome = Math.max(0, weeklyIncome);
    }

    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY_ID, id);
        tag.putString(KEY_NAME, name);
        tag.putString(KEY_PROFESSION, profession);
        tag.putInt(KEY_RANK, rank);
        tag.putString(KEY_LOCATION, location);
        tag.putInt(KEY_WEEKLY_INCOME, weeklyIncome);
        if (factionId != null) {
            tag.putUUID(KEY_FACTION_ID, factionId);
            tag.putString(KEY_RECRUITED_DATE, recruitedDate);
            tag.putInt(KEY_RECRUITED_DAY, recruitedDay);
        } else {
            tag.putString(KEY_RECRUITED_DATE, "");
            tag.putInt(KEY_RECRUITED_DAY, 0);
        }
        return tag;
    }

    public static NpcVillagerEntry fromNBT(CompoundTag tag) {
        UUID id = tag.hasUUID(KEY_ID) ? tag.getUUID(KEY_ID) : UUID.randomUUID();
        String name = tag.contains(KEY_NAME, Tag.TAG_STRING) ? tag.getString(KEY_NAME) : "Житель";
        String profession = tag.contains(KEY_PROFESSION, Tag.TAG_STRING) ? tag.getString(KEY_PROFESSION) : "Разнорабочий";
        int rank = tag.contains(KEY_RANK, Tag.TAG_ANY_NUMERIC) ? tag.getInt(KEY_RANK) : 1;
        String location = tag.contains(KEY_LOCATION, Tag.TAG_STRING) ? tag.getString(KEY_LOCATION) : "Поселение";
        UUID factionId = tag.hasUUID(KEY_FACTION_ID) ? tag.getUUID(KEY_FACTION_ID) : null;
        String recruitedDate = tag.contains(KEY_RECRUITED_DATE, Tag.TAG_STRING) ? tag.getString(KEY_RECRUITED_DATE) : "";
        int recruitedDay = tag.contains(KEY_RECRUITED_DAY, Tag.TAG_ANY_NUMERIC) ? tag.getInt(KEY_RECRUITED_DAY) : 0;
        int weeklyIncome = tag.contains(KEY_WEEKLY_INCOME, Tag.TAG_ANY_NUMERIC)
                ? tag.getInt(KEY_WEEKLY_INCOME)
                : defaultWeeklyIncomeForRank(rank);
        return new NpcVillagerEntry(id, name, profession, rank, location, factionId, recruitedDate, recruitedDay, weeklyIncome);
    }
}
