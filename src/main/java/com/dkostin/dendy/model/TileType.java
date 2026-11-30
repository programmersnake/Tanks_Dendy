package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/**
 * All tile and spawn marker types represented in map files and on the game grid.
 * Pure model — no JavaFX dependency.
 */
@Getter
@AllArgsConstructor
public enum TileType {
    GRASS(0, "Grass", true, false, true, true, false),
    ROAD(1, "Road (+Speed)", true, false, true, false, false),
    EMPTY(2, "Empty", true, false, true, false, false),
    METAL(3, "Steel", false, false, false, false, false),
    BLOCKS(4, "Brick", false, true, false, false, false),
    WATER(5, "Water", false, false, true, false, false),
    BIRD(6, "Base", false, true, false, false, false),
    SPAWN_FOR_ENEMIES(7, "Enemy Spawn", true, false, true, false, true),
    TANK_PLAYER_UP(8, "P1 Spawn", true, false, true, false, true),
    TANK_PLAYER2_UP(9, "P2 Spawn", true, false, true, false, true),
    ICE(10, "Ice (Slip)", true, false, true, false, false),
    BRIDGE(11, "Bridge", true, true, false, false, false);

    private final int id;
    private final String displayName;
    private final boolean passable;
    private final boolean destructible;
    private final boolean bulletPassable;
    private final boolean renderOnTop;
    private final boolean spawnMarker;

    /** Standard terrain tiles (kept at 6 core tiles for backward-compatible count check). */
    public static final List<TileType> TERRAIN_TILES = List.of(
        EMPTY, BLOCKS, METAL, GRASS, WATER, ROAD
    );

    /** Full editor palette including Ice, Destructible Bridge, Base, and P1/P2/Enemy spawns. */
    public static final List<TileType> EDITOR_PALETTE = List.of(
        EMPTY, BLOCKS, METAL, GRASS, WATER, ROAD, ICE, BRIDGE,
        SPAWN_FOR_ENEMIES, TANK_PLAYER_UP, TANK_PLAYER2_UP, BIRD
    );

    public static final int EDITOR_TILE_COUNT = TERRAIN_TILES.size();

    public static TileType fromId(int id) {
        for (TileType type : values()) {
            if (type.id == id) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown tile ID: " + id);
    }

    public static TileType fromStringId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Tile ID must not be blank");
        }
        try {
            return fromId(Integer.parseInt(id.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid numeric tile ID: '" + id + "'", e);
        }
    }
}
