package com.onemanager.client.gui.faction;

import com.onemanager.faction.FactionBannerData;
import com.onemanager.faction.FactionData;

import java.util.UUID;

/**
 * Mutable client-side edit state for My Faction edit mode.
 * Stored on CharHistoryScreen so background sync packets never wipe unsaved edits.
 */
public class FactionEditDraft {
    public final UUID factionId;
    public String name;
    public String subtitle;
    public String races;
    public String description;
    public String residence;
    public String residenceAddress;
    public int colorRgb;
    public boolean openForJoining;
    public FactionBannerData banner;
    public boolean logoDirty = false;
    public byte[] pendingLogoBytes = null;
    public String errorText = "";

    public FactionEditDraft(FactionData src) {
        this.factionId = src.getId();
        this.name = src.getName();
        this.subtitle = src.getSubtitle();
        this.races = src.getRaces();
        this.description = src.getDescription();
        this.residence = src.getResidence();
        this.residenceAddress = src.getResidenceAddress();
        this.colorRgb = src.getColorRgb();
        this.openForJoining = src.isOpenForJoining();
        this.banner = src.getBanner() != null ? src.getBanner().copy() : FactionBannerData.empty();
    }
}
