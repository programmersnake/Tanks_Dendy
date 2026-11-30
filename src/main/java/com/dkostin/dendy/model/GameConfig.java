package com.dkostin.dendy.model;

/**
 * Central constants for the Tanks Dendy game.
 */
public final class GameConfig {

    private GameConfig() {}

    // --- Simulation loop (60 Hz fixed step) ---
    public static final long FIXED_TIMESTEP_MS = 16L;
    public static final long FIXED_TIMESTEP_NS = 16_666_667L;
    public static final long MAX_FRAME_DELTA_NS = 100_000_000L;

    // --- Grid (default MEDIUM 15x15; GameMap also supports SMALL 13x13 and LARGE 19x19) ---
    public static final int CELL_SIZE = 40;
    public static final int HALF_CELL_SIZE = CELL_SIZE / 2;
    public static final int GRID_SIZE = 15;
    public static final int TOTAL_CELLS = GRID_SIZE * GRID_SIZE;
    public static final int GRID_PIXELS = CELL_SIZE * GRID_SIZE; // 600

    // --- Tank, Boss & Upgrade Leveling (0★ .. 3★) ---
    public static final int TANK_SIZE = 38;
    public static final int BOSS_TANK_SIZE = CELL_SIZE * 2 - 4; // 76px (2x2 cell footprint)
    public static final int TURN_SNAP_TOLERANCE_PX = 14;
    public static final int DEFAULT_PLAYER_SPEED = 2;
    public static final int ROAD_SPEED_BONUS = 1;
    public static final int ICE_SLIDE_TICKS = 16;
    public static final int DEFAULT_PLAYER_POWER = 1;
    public static final int DEFAULT_PLAYER_LIVES = 3;
    public static final int DEFAULT_SHOT_COOLDOWN_MS = 500;
    public static final long PLAYER_SPAWN_SHIELD_MS = 2000L;
    public static final int MAX_UPGRADE_TIER = 3;
    public static final int KILLS_PER_AUTO_UPGRADE = 3;

    // --- Bullet ---
    public static final int BULLET_RADIUS = 3;
    public static final int DEFAULT_BULLET_SPEED = 5;

    // --- Sub-tile brick & bridge destruction ---
    public static final int BRICK_SUBGRID = 4;
    public static final int BRICK_SUBCELL_PX = CELL_SIZE / BRICK_SUBGRID; // 10px per brick course
    public static final int BRICK_EROSION_PX = BRICK_SUBCELL_PX;
    public static final int BRICK_MAX_HEALTH = BRICK_SUBGRID; // 4 full-course hits to clear
    public static final int BRIDGE_MAX_HEALTH = 3; // 3 hits collapses bridge into WATER!
    public static final double BULLET_BRICK_BLAST_RADIUS_PX = 14.0;
    public static final int POWER_TO_DESTROY_METAL = 3;

    // --- Power-Ups & Boosts ---
    public static final int POWERUP_SIZE = 30;
    public static final long POWERUP_LIFETIME_MS = 12_000L;
    public static final long POWERUP_PERIODIC_DROP_MS = 18_000L;
    public static final long TIME_FREEZE_DURATION_MS = 8_000L;
    public static final long SHIELD_PICKUP_DURATION_MS = 8_000L;
    public static final long FORTRESS_DURATION_MS = 12_000L;

    // --- Enemy, Boss & Spawn Portal System ---
    public static final int ENEMY_SPEED = EnemyType.BASIC.getSpeed();
    public static final int ENEMY_POWER = EnemyType.BASIC.getPower();
    public static final int ENEMY_SHOT_COOLDOWN_MS = EnemyType.BASIC.getShotCooldownMs();
    public static final int MAX_ACTIVE_ENEMIES = 4;
    public static final int TOTAL_ENEMIES_PER_LEVEL = 12;
    public static final int BOSS_STAGE_INTERVAL = 5; // Every 5th stage (Stage 04, 09, ...)
    public static final int COOP_MVP_BONUS_SCORE = 500;
    public static final long ENEMY_DIRECTION_CHANGE_MS = 2000L;
    public static final long ENEMY_SPAWN_DELAY_MS = 2400L;
    public static final long ENEMY_SPAWN_PORTAL_MS = 1000L;
    public static final int ENEMY_KILL_SCORE = EnemyType.BASIC.getScoreValue();

    // --- Window / Viewport (fixed 820x600 logical resolution across all screens) ---
    public static final String WINDOW_TITLE = "Tanks Dendy";
    public static final int PLAYFIELD_SIZE = 600;
    public static final int SIDEBAR_WIDTH = 220;
    public static final int GAME_WINDOW_WIDTH = PLAYFIELD_SIZE + SIDEBAR_WIDTH; // 820
    public static final int GAME_WINDOW_HEIGHT = PLAYFIELD_SIZE; // 600
}
