package com.dkostin.dendy.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The game map: a 15×15 grid of TileType values with health tracking.
 * Pure model — no JavaFX dependency.
 */
public class GameMap {

    private final TileType[][] grid;
    private final int[][] health;
    private double playerSpawnX;
    private double playerSpawnY;
    private final List<int[]> enemySpawnPositions;

    public GameMap() {
        grid = new TileType[GameConfig.GRID_SIZE][GameConfig.GRID_SIZE];
        health = new int[GameConfig.GRID_SIZE][GameConfig.GRID_SIZE];
        enemySpawnPositions = new ArrayList<>();
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                grid[row][col] = TileType.EMPTY;
                health[row][col] = 0;
            }
        }
    }

    /**
     * Build a GameMap from a flat list of string IDs (as parsed from .map files).
     */
    public static GameMap fromFlatList(List<String> elements) {
        GameMap map = new GameMap();
        int index = 0;
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                int id = Integer.parseInt(elements.get(index));
                TileType tile = TileType.fromId(id);

                if (tile == TileType.TANK_PLAYER_UP) {
                    map.playerSpawnX = col * GameConfig.CELL_SIZE;
                    map.playerSpawnY = row * GameConfig.CELL_SIZE;
                    map.grid[row][col] = TileType.GRASS;
                } else if (tile == TileType.SPAWN_FOR_ENEMIES) {
                    map.enemySpawnPositions.add(new int[]{col, row});
                    map.grid[row][col] = tile;
                } else {
                    map.grid[row][col] = tile;
                }

                // Initialize health for destructible tiles
                if (tile == TileType.BLOCKS) {
                    map.health[row][col] = GameConfig.BRICK_MAX_HEALTH;
                }

                index++;
            }
        }
        return map;
    }

    public TileType getTileAt(int col, int row) {
        if (col < 0 || col >= GameConfig.GRID_SIZE || row < 0 || row >= GameConfig.GRID_SIZE) {
            return TileType.METAL;
        }
        return grid[row][col];
    }

    public void setTileAt(int col, int row, TileType tile) {
        grid[row][col] = tile;
        if (tile == TileType.BLOCKS) {
            health[row][col] = GameConfig.BRICK_MAX_HEALTH;
        } else {
            health[row][col] = 0;
        }
    }

    /**
     * Get remaining health of a tile (0 for non-destructible tiles).
     */
    public int getHealthAt(int col, int row) {
        if (col < 0 || col >= GameConfig.GRID_SIZE || row < 0 || row >= GameConfig.GRID_SIZE) {
            return 0;
        }
        return health[row][col];
    }

    /**
     * Damage a tile by 1 HP. If health reaches 0, convert to EMPTY.
     * @return remaining health after damage (0 = destroyed)
     */
    public int damageAt(int col, int row) {
        if (col < 0 || col >= GameConfig.GRID_SIZE || row < 0 || row >= GameConfig.GRID_SIZE) {
            return 0;
        }
        if (health[row][col] > 0) {
            health[row][col]--;
            if (health[row][col] == 0) {
                grid[row][col] = TileType.EMPTY;
            }
        }
        return health[row][col];
    }

    /**
     * Check if a tile is passable — accounts for fully destroyed blocks.
     * This is the ONLY method collision detection should use.
     */
    public boolean isPassableAt(int col, int row) {
        TileType tile = getTileAt(col, row);
        return tile.isPassable();
        // Note: when health reaches 0, damageAt() already sets tile to EMPTY (passable).
        // So this is always correct.
    }

    /**
     * Check if a bullet can pass through a tile.
     */
    public boolean isBulletPassableAt(int col, int row) {
        TileType tile = getTileAt(col, row);
        return tile.isBulletPassable();
    }

    /**
     * Get the tile at a pixel coordinate.
     */
    public TileType getTileAtPixel(double px, double py) {
        int col = (int) px / GameConfig.CELL_SIZE;
        int row = (int) py / GameConfig.CELL_SIZE;
        return getTileAt(col, row);
    }

    /**
     * Convert pixel coordinate to grid column.
     */
    public int pixelToCol(double px) {
        return Math.clamp((int) px / GameConfig.CELL_SIZE, 0, GameConfig.GRID_SIZE - 1);
    }

    /**
     * Convert pixel coordinate to grid row.
     */
    public int pixelToRow(double py) {
        return Math.clamp((int) py / GameConfig.CELL_SIZE, 0, GameConfig.GRID_SIZE - 1);
    }

    /**
     * Convert this map back to a flat list of string IDs for saving.
     */
    public List<String> toFlatList() {
        List<String> result = new ArrayList<>();
        for (int row = 0; row < GameConfig.GRID_SIZE; row++) {
            for (int col = 0; col < GameConfig.GRID_SIZE; col++) {
                result.add(String.valueOf(grid[row][col].getId()));
            }
        }
        return result;
    }

    // --- Getters ---

    public double getPlayerSpawnX() { return playerSpawnX; }
    public double getPlayerSpawnY() { return playerSpawnY; }
    public List<int[]> getEnemySpawnPositions() { return enemySpawnPositions; }
    public TileType[][] getGrid() { return grid; }
}
