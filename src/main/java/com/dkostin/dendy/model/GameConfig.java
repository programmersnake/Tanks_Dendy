package com.dkostin.dendy.model;

/**
 * Central constants for the Tanks Dendy game.
 * All magic numbers live here — nowhere else.
 */
public final class GameConfig {

    private GameConfig() {} // Utility class

    // --- Grid ---
    public static final int CELL_SIZE = 40;
    public static final int GRID_SIZE = 15;
    public static final int GRID_PIXELS = CELL_SIZE * GRID_SIZE; // 600

    // --- Tank ---
    public static final int TANK_SIZE = 38;
    public static final int DEFAULT_PLAYER_SPEED = 2;
    public static final int DEFAULT_PLAYER_POWER = 1;
    public static final int DEFAULT_SHOT_COOLDOWN_MS = 900;

    // --- Bullet ---
    public static final int BULLET_RADIUS = 3;
    public static final int DEFAULT_BULLET_SPEED = 2;
    public static final int BULLET_TICK_MS = 20;

    // --- Block erosion / health ---
    public static final int BRICK_EROSION_PX = 8;
    public static final int BRICK_MAX_HEALTH = 5; // 40px / 8px = 5 hits to destroy
    public static final int POWER_TO_DESTROY_METAL = 3;

    // --- Enemy ---
    public static final int ENEMY_SPEED = 1;
    public static final int ENEMY_POWER = 1;
    public static final int ENEMY_SHOT_COOLDOWN_MS = 1500;
    public static final int MAX_ACTIVE_ENEMIES = 3;
    public static final int TOTAL_ENEMIES_PER_LEVEL = 10;
    public static final int ENEMY_TICK_MS = 50;
    public static final long ENEMY_DIRECTION_CHANGE_MS = 2000;
    public static final long ENEMY_SPAWN_DELAY_MS = 3000;

    // --- Window ---
    public static final String WINDOW_TITLE = "Tanks";
    public static final int SIDEBAR_WIDTH = 200;
}
