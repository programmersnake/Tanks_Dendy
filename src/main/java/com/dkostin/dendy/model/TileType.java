package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * All tile types on the game grid.
 * Pure model — no JavaFX dependency.
 * <p>
 * Tile behavior is encoded directly on the enum:
 * - passable: tanks can drive over this tile
 * - destructible: bullets can destroy this tile
 * - bulletPassable: bullets fly through without collision
 * - renderOnTop: rendered above other elements (vs. background)
 */
@Getter
@AllArgsConstructor
public enum TileType {
    GRASS(0, true, false, true, true),
    ROAD(1, true, false, true, false),
    EMPTY(2, true, false, true, false),
    METAL(3, false, false, false, true),
    BLOCKS(4, false, true, false, true),
    WATER(5, false, false, true, false),
    BIRD(6, false, true, false, true),
    SPAWN_FOR_ENEMIES(7, true, false, true, false),
    TANK_PLAYER_UP(8, true, false, true, true);

    private final int id;
    private final boolean passable;
    private final boolean destructible;
    private final boolean bulletPassable;
    private final boolean renderOnTop;

    /** Number of tile types available in the map editor. */
    public static final int EDITOR_TILE_COUNT = 6;

    /**
     * Lookup TileType by its numeric ID.
     * @throws IllegalArgumentException if id is unknown
     */
    public static TileType fromId(int id) {
        for (TileType t : values()) {
            if (t.id == id) return t;
        }
        throw new IllegalArgumentException("Unknown tile ID: " + id);
    }

    /**
     * Lookup TileType by its string ID (as stored on Rectangle nodes).
     */
    public static TileType fromStringId(String id) {
        return fromId(Integer.parseInt(id));
    }
}
