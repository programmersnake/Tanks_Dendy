package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Separates the immutable 30-stage built-in Campaign from user-authored Custom maps.
 */
@Getter
@AllArgsConstructor
public enum MapTrack {
    CAMPAIGN("Campaign"),
    CUSTOM("Custom Maps");

    private final String displayName;

    public boolean isCampaign() {
        return this == CAMPAIGN;
    }

    public boolean isCustom() {
        return this == CUSTOM;
    }
}
