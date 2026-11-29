package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Collectable battlefield power-ups dropped by bonus-carrier enemies or periodic air-drops.
 */
@Getter
@AllArgsConstructor
public enum PowerUpType {
    STAR("★", "Upgrade"),
    TIME_FREEZE("⏱", "Time Freeze"),
    SHIELD("🛡", "Force Shield"),
    GRENADE("💣", "Grenade Blast"),
    FORTRESS("🧱", "Steel Fortress"),
    EXTRA_LIFE("♥", "Extra Tank");

    private final String symbol;
    private final String displayName;
}
