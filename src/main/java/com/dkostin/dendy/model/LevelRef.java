package com.dkostin.dendy.model;

/**
 * Identifies a specific playable stage within either {@link MapTrack#CAMPAIGN} or {@link MapTrack#CUSTOM}.
 */
public record LevelRef(MapTrack track, int index) {

    public static LevelRef campaign(int index) {
        return new LevelRef(MapTrack.CAMPAIGN, index);
    }

    public static LevelRef custom(int index) {
        return new LevelRef(MapTrack.CUSTOM, index);
    }

    public boolean isCampaign() {
        return track == MapTrack.CAMPAIGN;
    }

    public boolean isCustom() {
        return track == MapTrack.CUSTOM;
    }

    /** Human-friendly 1-based stage label (e.g. "STAGE 01" or "CUSTOM 01"). */
    public String shortLabel() {
        return isCampaign()
            ? String.format("STAGE %02d", index + 1)
            : String.format("CUSTOM %02d", index + 1);
    }
}
