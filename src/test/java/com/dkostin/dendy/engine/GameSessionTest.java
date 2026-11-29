package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    private static GameMap createArenaMap() {
        GameMap map = new GameMap();
        map.setTileAt(7, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(7, 10, TileType.TANK_PLAYER_UP);
        map.setTileAt(0, 14, TileType.BIRD);
        return map;
    }

    @Test
    void defeatingLastEnemyTransitionsToVictoryAndAwardsScore() {
        GameMap map = createArenaMap();
        GameSession session = new GameSession(0, map, new Random(7L), 3, 1);

        long time = 0L;
        for (int step = 0; step < 200 && session.getState() == GameState.PLAYING; step++) {
            session.update(time, null, true);
            time += GameConfig.FIXED_TIMESTEP_MS;
        }

        assertEquals(GameState.VICTORY, session.getState());
        assertEquals(GameConfig.ENEMY_KILL_SCORE, session.getScore());
        assertEquals(0, session.getEnemyManager().getRemainingCount());
    }

    @Test
    void opposingPlayerAndEnemyBulletsCancelMidAir() {
        GameMap map = createArenaMap();
        GameSession session = new GameSession(0, map, new Random(7L), 3, 1);

        // Spawn BASIC enemy at t=0 (half-cooldown = 850ms -> fires around step 54)
        session.update(0L, null, false);
        boolean sawBothBullets = false;
        boolean cancelledBeforeEnemyDied = false;

        long time = 0L;
        for (int step = 0; step < 90; step++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            boolean fireNow = (step == 54);
            session.update(time, null, fireNow);
            if (session.getActiveBullets().size() == 2) {
                sawBothBullets = true;
            }
            if (sawBothBullets && session.getActiveBullets().isEmpty()
                    && session.getEnemyManager().getActiveEnemies().size() == 1
                    && session.getPlayerLives() == 3) {
                cancelledBeforeEnemyDied = true;
                break;
            }
        }

        assertTrue(sawBothBullets, "Both opposing bullets should be airborne in column 7");
        assertTrue(cancelledBeforeEnemyDied, "Head-on bullets should cancel without hitting either tank");
    }

    @Test
    void twoPlayerCoopSupportsIndependentControlsFriendlyFireProtectionAndSharedVictory() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(7, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(4, 14, TileType.TANK_PLAYER_UP);
        map.setTileAt(10, 14, TileType.TANK_PLAYER2_UP);
        map.setTileAt(7, 14, TileType.BIRD);

        CampaignProgress coopStart = CampaignProgress.fresh(GameMode.TWO_PLAYERS);
        GameSession session = new GameSession(0, map, coopStart, new Random(5L), 1, 0L);

        assertNotNull(session.getPlayer2Tank());
        assertEquals(3, session.getPlayerLives());
        assertEquals(3, session.getPlayer2Lives());

        // Place P1 and P2 in clear row 12 (above the Base in row 14) and fire P1 RIGHT directly into P2
        session.getPlayerTank().setY(12 * GameConfig.CELL_SIZE + 1);
        session.getPlayer2Tank().setY(12 * GameConfig.CELL_SIZE + 1);
        session.update(0L, Direction.RIGHT, true, Direction.UP, false);

        long time = 0L;
        for (int i = 0; i < 60; i++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            session.update(time, null, false, null, false);
        }
        assertEquals(3, session.getPlayer2Lives(), "Friendly fire must never cost teammate lives");

        // Collect a GRENADE power-up with Player 2 -> wipes active enemy, credits P2 score, clears stage!
        session.spawnPowerUpAt(
            session.getPlayer2Tank().getX(),
            session.getPlayer2Tank().getY(),
            PowerUpType.GRENADE,
            time,
            null
        );
        time += GameConfig.FIXED_TIMESTEP_MS;
        session.update(time, null, false, null, false);

        assertEquals(GameState.VICTORY, session.getState());
        assertTrue(session.getPlayer2Score() >= 200);

        // Verify 2P Co-op MVP bonus (+500 pts) was awarded to P2 in StageTally!
        StageTally tally = session.getStageTally();
        assertEquals(PlayerId.PLAYER_2, tally.mvpWinner());
        assertEquals(GameConfig.COOP_MVP_BONUS_SCORE, tally.mvpBonusPoints());
        assertTrue(tally.formatBreakdownTable().contains("CO-OP MVP"));

        CampaignProgress nextStage = session.exportNextStageProgress();
        assertEquals(GameMode.TWO_PLAYERS, nextStage.mode());
        assertEquals(session.getPlayer2Score(), nextStage.player2Score());
    }

    @Test
    void iceMomentumSlidesTankAfterReleasingInputAndDestructibleBridgeSinksEnemyIntoWater() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(2, 12, TileType.TANK_PLAYER_UP);
        map.setTileAt(7, 14, TileType.BIRD);

        // Lay an ICE strip at row 12 cols 3..6 right next to P1 spawn (2, 12)
        for (int c = 3; c <= 6; c++) {
            map.setTileAt(c, 12, TileType.ICE);
        }
        // Place a destructible BRIDGE at (7, 5)
        map.setTileAt(7, 5, TileType.BRIDGE);

        GameSession session = new GameSession(0, map, new Random(4L), 3, 1);

        // 1. Drive RIGHT onto ICE at col 3, then release movement keys -> tank continues gliding!
        session.getPlayerTank().setX(3 * GameConfig.CELL_SIZE + 1);
        session.update(0L, Direction.RIGHT, false);
        double xAfterKeyRelease = session.getPlayerTank().getX();
        session.update(16L, null, false);
        assertTrue(session.getPlayerTank().getX() > xAfterKeyRelease, "Tank must glide on ICE after key release");

        // 2. Position spawned enemy directly on the BRIDGE at (7, 5) and freeze it there while P1 shoots UP
        Tank enemyOnBridge = session.getEnemyManager().getActiveEnemies().get(0);
        enemyOnBridge.setX(7 * GameConfig.CELL_SIZE + 1);
        enemyOnBridge.setY(5 * GameConfig.CELL_SIZE + 1);
        session.getEnemyManager().freezeUntil(60_000L);

        session.getPlayerTank().setX(7 * GameConfig.CELL_SIZE + 1);
        session.getPlayerTank().setY(8 * GameConfig.CELL_SIZE + 1);
        session.getPlayerTank().clearIceMomentum();

        // Note: firing at the bridge from row 8 hits the enemy if enemy is on (7,5), so shoot bridge horizontally from (4,5)!
        session.getPlayerTank().setX(4 * GameConfig.CELL_SIZE + 1);
        session.getPlayerTank().setY(5 * GameConfig.CELL_SIZE + 1);
        // Move enemy slightly to top of cell (7,5) so horizontal shots at y=220 hit the bridge planks first?
        // Even simpler: damage bridge to 1 HP remaining, place enemy center on (7,5) with bullet hitting left edge of (7,5) before enemy x!
        map.damageBridgeAt(7, 5, GameConfig.BRIDGE_MAX_HEALTH - 1);
        enemyOnBridge.setX(7 * GameConfig.CELL_SIZE + 18); // right side of bridge cell, bullet hits bridge at x=280 first!

        long time = 1000L;
        session.update(time, Direction.RIGHT, true);
        for (int i = 0; i < 40 && session.getState() == GameState.PLAYING; i++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            session.update(time, null, false);
        }

        assertEquals(TileType.WATER, map.getTileAt(7, 5), "Destroyed bridge must collapse into WATER");
        assertEquals(GameState.VICTORY, session.getState(), "Enemy standing on collapsed bridge must sink");
    }

    @Test
    void everyFifthStageSpawnsTwinTurretMegaBossWithEnragedPhase() {
        assertTrue(EnemyManager.isBossStage(4));
        assertTrue(EnemyManager.isBossStage(9));
        assertFalse(EnemyManager.isBossStage(3));

        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(7, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(4, 14, TileType.TANK_PLAYER_UP);
        map.setTileAt(7, 14, TileType.BIRD);

        // Stage 4 (5th stage) with 1 Boss enemy
        GameSession bossSession = new GameSession(
            4, map, CampaignProgress.fresh(GameMode.SINGLE_PLAYER), new Random(11L), 1, 0L
        );

        bossSession.update(0L, null, false);
        Tank boss = bossSession.getEnemyManager().getActiveBoss().orElseThrow();
        assertEquals(GameConfig.BOSS_TANK_SIZE, boss.getSizePx());
        assertEquals(2, boss.fireProjectiles().size(), "Mega-Boss must fire twin parallel shells");

        // Drop Boss to <= 50% HP -> triggers Phase 2 Enraged Overdrive!
        boss.applyDamage(boss.getMaxHitPoints() / 2);
        assertTrue(boss.isBossEnraged());
        assertEquals(GameConfig.POWER_TO_DESTROY_METAL, boss.getPower());
    }

    @Test
    void timeFreezeStarAndFortressPowerUpsApplyAndExpireDeterministically() {
        GameMap map = new GameMap(MapSize.SMALL);
        map.setTileAt(6, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(2, 12, TileType.TANK_PLAYER_UP);
        map.setTileAt(6, 12, TileType.BIRD);

        GameSession session = new GameSession(
            0, map, CampaignProgress.fresh(GameMode.SINGLE_PLAYER), new Random(9L), 3, 0L
        );

        double px = session.getPlayerTank().getX();
        double py = session.getPlayerTank().getY();

        // Spawn STAR, TIME_FREEZE, and FORTRESS right under Player 1
        session.spawnPowerUpAt(px, py, PowerUpType.STAR, 0L, null);
        session.spawnPowerUpAt(px, py, PowerUpType.TIME_FREEZE, 0L, null);
        session.spawnPowerUpAt(px, py, PowerUpType.FORTRESS, 0L, null);

        session.update(16L, null, false);

        assertEquals(1, session.getPlayerTank().getUpgradeTier(), "STAR promotes player to 1★");
        assertTrue(session.getEnemyManager().isFrozen(16L), "TIME_FREEZE freezes enemies");
        assertTrue(session.isFortressActive(16L), "FORTRESS reinforces base");
        assertEquals(TileType.METAL, map.getTileAt(5, 12), "Base ring turned into Steel");

        // Advance past FORTRESS_DURATION_MS -> base ring reverts back to BLOCKS!
        long afterFortress = 16L + GameConfig.FORTRESS_DURATION_MS + 16L;
        session.update(afterFortress, null, false);
        assertFalse(session.isFortressActive(afterFortress));
        assertEquals(TileType.BLOCKS, map.getTileAt(5, 12), "Expired fortress reverts to Brick");
    }

    @Test
    void baseDestructionTransitionsImmediatelyToGameOver() {
        GameMap map = new GameMap();
        map.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(7, 12, TileType.TANK_PLAYER_UP);
        map.setTileAt(7, 14, TileType.BIRD);

        GameSession session = new GameSession(0, map, new Random(1L), 3, 5);

        session.update(0L, Direction.DOWN, true);

        long time = 0L;
        for (int step = 0; step < 30 && session.getState() == GameState.PLAYING; step++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            session.update(time, null, false);
        }

        assertEquals(GameState.GAME_OVER, session.getState());
        assertTrue(map.isBaseDestroyed());
    }

    @Test
    void pauseFreezesSimulationUntilResumed() {
        GameSession session = new GameSession(0, createArenaMap(), new Random(1L), 3, 5);
        double initialY = session.getPlayerTank().getY();

        assertTrue(session.togglePause());
        assertEquals(GameState.PAUSED, session.getState());

        List<GameEvent> eventsWhilePaused = session.update(100L, Direction.UP, true);
        assertTrue(eventsWhilePaused.isEmpty());
        assertEquals(initialY, session.getPlayerTank().getY());

        assertTrue(session.togglePause());
        session.update(116L, Direction.UP, true);
        assertTrue(session.getPlayerTank().getY() < initialY);
    }

    @Test
    void bridgeCollapseDrownsCenteredPlayerNudgesPartialBumperAndSkipsStandingShooterFloorboards() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(3, 14, TileType.TANK_PLAYER_UP);
        map.setTileAt(11, 14, TileType.TANK_PLAYER2_UP);
        map.setTileAt(7, 14, TileType.BIRD);
        map.setTileAt(7, 6, TileType.BRIDGE);
        map.setTileAt(7, 5, TileType.BRIDGE);

        GameSession session = new GameSession(
            0, map, CampaignProgress.fresh(GameMode.TWO_PLAYERS), new Random(3L), 2, 0L
        );
        session.getEnemyManager().freezeUntil(120_000L);

        Tank p1 = session.getPlayerTank();
        Tank p2 = session.getPlayer2Tank();

        // 1. Standing ON BRIDGE(7, 6) and firing UP must skip (7, 6) under P1's own treads (0 self-damage!)
        //    while still damaging downstream BRIDGE(7, 5) ahead of P1!
        p1.setX(7 * GameConfig.CELL_SIZE + 1);
        p1.setY(6 * GameConfig.CELL_SIZE + 8); // y = 248, inside (7, 6), not touching (7, 5)
        long time = 1_000L;
        for (int shot = 0; shot < 3; shot++) {
            session.update(time, Direction.UP, true, null, false);
            for (int step = 0; step < 20; step++) {
                time += GameConfig.FIXED_TIMESTEP_MS;
                session.update(time, null, false, null, false);
            }
            time += GameConfig.DEFAULT_SHOT_COOLDOWN_MS;
        }
        assertEquals(TileType.BRIDGE, map.getTileAt(7, 6), "Shooter's own standing bridge cell must stay intact");
        assertEquals(GameConfig.BRIDGE_MAX_HEALTH, map.getHealthAt(7, 6), "Standing bridge cell takes 0 self-damage");
        assertEquals(TileType.WATER, map.getTileAt(7, 5), "Target bridge cell ahead of shooter collapses after 3 shots");

        // 2. Partial bumper overlap (<50% on BRIDGE(7, 6), center on solid (7, 7)):
        //    When P2 collapses BRIDGE(7, 6) from the side, P1 must be nudged safely onto (7, 7) with 0 lives lost!
        p1.setX(7 * GameConfig.CELL_SIZE + 1);
        p1.setY(7 * GameConfig.CELL_SIZE - 10); // y = 270 -> top 8px overlap (7, 6), center cy = 289 is on solid (7, 7)!
        map.damageBridgeAt(7, 6, GameConfig.BRIDGE_MAX_HEALTH - 1); // 1 HP left on (7, 6)

        p2.setX(4 * GameConfig.CELL_SIZE + 1);
        p2.setY(6 * GameConfig.CELL_SIZE + 1);
        session.update(time, null, false, Direction.RIGHT, true);
        for (int step = 0; step < 30; step++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            session.update(time, null, false, null, false);
        }

        assertEquals(TileType.WATER, map.getTileAt(7, 6));
        assertEquals(3, session.getPlayerLives(), "Partial bumper overlap must nudge onto bank without losing a life");
        assertTrue(p1.getY() >= 7 * GameConfig.CELL_SIZE - 2, "P1 must be nudged clear of collapsed water cell");

        // Verify P1 is NOT soft-locked and moves freely on the very next tick!
        double yBeforeMove = p1.getY();
        time += GameConfig.FIXED_TIMESTEP_MS;
        session.update(time, Direction.DOWN, false, null, false);
        assertTrue(p1.getY() > yBeforeMove, "Nudged player must move freely without soft-lock");

        // 3. Center on BRIDGE(9, 6): when collapsed from afar, P1 drowns (-1 life) and respawns at base spawn!
        map.setTileAt(9, 6, TileType.BRIDGE);
        map.damageBridgeAt(9, 6, GameConfig.BRIDGE_MAX_HEALTH - 1);
        p1.setX(9 * GameConfig.CELL_SIZE + 18); // Center (377, 260) inside (9, 6), right of left edge so bullet hits bridge first
        p1.setY(6 * GameConfig.CELL_SIZE + 1);

        p2.setX(6 * GameConfig.CELL_SIZE + 1);
        p2.setY(6 * GameConfig.CELL_SIZE + 1);
        time += GameConfig.DEFAULT_SHOT_COOLDOWN_MS + 100L;
        session.update(time, null, false, Direction.RIGHT, true);
        for (int step = 0; step < 35; step++) {
            time += GameConfig.FIXED_TIMESTEP_MS;
            session.update(time, null, false, null, false);
        }

        assertEquals(TileType.WATER, map.getTileAt(9, 6));
        assertEquals(2, session.getPlayerLives(), "Player centered on collapsed bridge must drown (-1 life)");
        assertEquals(map.getPlayerSpawnX(), p1.getX(), 0.01, "Drowned player must respawn at base spawn X");
        assertEquals(map.getPlayerSpawnY(), p1.getY(), 0.01, "Drowned player must respawn at base spawn Y");
    }
}
