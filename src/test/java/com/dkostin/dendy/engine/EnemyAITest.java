package com.dkostin.dendy.engine;

import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EnemyAITest {

    private EnemyAI ai;

    @BeforeEach
    void setUp() {
        ai = new EnemyAI(new CollisionDetector(), new Random(42L));
    }

    @Test
    void enemyMovesInOpenSpace() {
        GameMap map = new GameMap();
        Tank enemy = Tank.createEnemy(201, 200);
        ai.tryMove(enemy, map);
        assertEquals(201, enemy.getY());
    }

    @Test
    void enemyDoesNotMoveIntoWall() {
        GameMap map = new GameMap();
        map.setTileAt(5, 6, TileType.METAL);
        Tank enemy = Tank.createEnemy(201, 203);
        enemy.setDirection(Direction.DOWN);

        ai.tryMove(enemy, map);
        assertEquals(203, enemy.getY());
    }

    @Test
    void directionChangesImmediatelyWhenBlockedEvenBeforeTimerExpires() {
        GameMap map = new GameMap();
        map.setTileAt(5, 6, TileType.METAL);

        Tank enemy = Tank.createEnemy(201, 203);
        enemy.setDirection(Direction.DOWN);

        long lastChanged = 1_000L;
        long now = 1_100L; // Well below ENEMY_DIRECTION_CHANGE_MS (2000ms)
        long updated = ai.updateDirection(enemy, map, lastChanged, now);

        assertEquals(now, updated);
        assertNotEquals(Direction.DOWN, enemy.getDirection(), "Blocked enemy must pick a passable direction");
    }

    @Test
    void directionChangesWhenBlockedByAnotherTank() {
        GameMap map = new GameMap();
        Tank enemy = Tank.createEnemy(201, 200);
        Tank otherTank = Tank.createPlayer(201, 238);
        enemy.setDirection(Direction.DOWN);

        long updated = ai.updateDirection(enemy, map, List.of(enemy, otherTank), 1_000L, 1_050L);
        assertEquals(1_050L, updated);
        assertNotEquals(Direction.DOWN, enemy.getDirection());
    }

    @Test
    void shouldShootRespectsDeterministicCooldown() {
        Tank enemy = Tank.createEnemy(200, 200);
        assertTrue(ai.shouldShoot(enemy, 0L));

        enemy.recordShot(500L);
        assertFalse(ai.shouldShoot(enemy, 500L));
        assertFalse(ai.shouldShoot(enemy, 500L + GameConfig.ENEMY_SHOT_COOLDOWN_MS - 1));
        assertTrue(ai.shouldShoot(enemy, 500L + GameConfig.ENEMY_SHOT_COOLDOWN_MS));
    }

    @Test
    void tacticalPathfinderRoutesAroundWaterRiverTowardBridgeSpan() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(7, 14, TileType.BIRD);
        // Horizontal impassable WATER river across row 5, except a single BRIDGE at col 11!
        for (int col = 0; col < 15; col++) {
            map.setTileAt(col, 5, col == 11 ? TileType.BRIDGE : TileType.WATER);
        }

        // Tank at (col=4, row=4) sits right above the river; going DOWN hits water, so optimal step is RIGHT toward col=11!
        var step = ai.findShortestPathStep(new GridPos(4, 4), map.getBasePos(), map);
        assertTrue(step.isPresent());
        assertEquals(Direction.RIGHT, step.get(), "Pathfinder must route horizontally toward the bridge span");
    }

    @Test
    void sniperSnapsAimAndTriggersAlongUnobstructedSightlineUnlessBlockedBySteel() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        Tank sniper = Tank.createEnemy(121, 201, EnemyType.SNIPER, false); // col=3, row=5
        sniper.setDirection(Direction.DOWN);
        Tank player = Tank.createPlayer(361, 201, PlayerId.PLAYER_1); // col=9, row=5 (aligned horizontally to RIGHT)

        long updated = ai.updateDirection(sniper, map, List.of(sniper, player), 0L, 500L);
        assertEquals(500L, updated);
        assertEquals(Direction.RIGHT, sniper.getDirection(), "Sniper must snap toward aligned player");
        assertTrue(ai.shouldShoot(sniper, map, List.of(sniper, player), 500L));

        // Place impenetrable METAL between col=3 and col=9 -> blocks standard sniper sightline
        map.setTileAt(6, 5, TileType.METAL);
        assertTrue(ai.findLineOfSightDirection(sniper, map, List.of(sniper, player)).isEmpty());

        // Enraged Mega-Boss with armor-piercing shells CAN still target through steel!
        Tank enragedBoss = Tank.createEnemy(122, 182, EnemyType.BOSS, false);
        enragedBoss.applyDamage(8); // Trigger enraged Phase 2 (power = POWER_TO_DESTROY_METAL)
        assertEquals(
            Direction.RIGHT,
            ai.findLineOfSightDirection(enragedBoss, map, List.of(enragedBoss, player)).orElse(null)
        );
    }

    @Test
    void enemiesCrossSingleCellTwoRowBridgeFromFarSideOfMapWithoutShootingBridge() {
        GameMap map = new GameMap(MapSize.MEDIUM);
        map.setTileAt(1, 0, TileType.SPAWN_FOR_ENEMIES);   // Far west of bridge
        map.setTileAt(12, 0, TileType.SPAWN_FOR_ENEMIES);  // Directly aligned with bridge!
        map.setTileAt(1, 14, TileType.TANK_PLAYER_UP);
        map.setTileAt(7, 14, TileType.BIRD);
        map.fortifyBaseRing(TileType.BLOCKS);
        map.setTileAt(7, 13, TileType.METAL); // Shield top of base from stray cross-river bullets during travel test

        // Impassable 2-row WATER river across rows 6..7, with ONLY a 1-cell BRIDGE at col 12!
        for (int col = 0; col < 15; col++) {
            TileType tile = (col == 12) ? TileType.BRIDGE : TileType.WATER;
            map.setTileAt(col, 6, tile);
            map.setTileAt(col, 7, tile);
        }

        GameSession session = new GameSession(1, map, new Random(17L), 3, 2);

        long timeMs = 0L;
        for (int tick = 0; tick < 850; tick++) {
            session.update(timeMs, null, false);
            timeMs += GameConfig.FIXED_TIMESTEP_MS;
        }

        // 1. Enemies must NEVER shoot and damage their own bridge crossing!
        assertEquals(TileType.BRIDGE, map.getTileAt(12, 6), "North bridge span must remain intact");
        assertEquals(TileType.BRIDGE, map.getTileAt(12, 7), "South bridge span must remain intact");
        assertEquals(GameConfig.BRIDGE_MAX_HEALTH, map.getHealthAt(12, 6), "Bridge must take 0 friendly enemy fire");

        // 2. Both enemies (from col=1 and col=12) must have crossed rows 6..7 onto the south bank (y >= row 8)!
        List<Tank> enemies = session.getEnemyManager().getActiveEnemies();
        assertEquals(2, enemies.size());
        for (Tank enemy : enemies) {
            assertTrue(
                enemy.getY() >= 8 * GameConfig.CELL_SIZE,
                "Enemy should have crossed the river bridge to south bank, but was at y=" + enemy.getY()
                    + " (x=" + enemy.getX() + ")"
            );
        }
    }

    @Test
    void megaBossCrossesTwoWideDoubleBridgeAcrossRiver() {
        GameMap map = new GameMap(MapSize.LARGE);
        map.setTileAt(9, 0, TileType.SPAWN_FOR_ENEMIES); // Center spawn at col 9
        map.setTileAt(1, 18, TileType.TANK_PLAYER_UP);
        map.setTileAt(9, 18, TileType.BIRD);
        map.fortifyBaseRing(TileType.BLOCKS);
        map.setTileAt(8, 17, TileType.METAL);
        map.setTileAt(9, 17, TileType.METAL);
        map.setTileAt(10, 17, TileType.METAL);

        // Impassable 2-row WATER river across rows 6..7, except a 2-wide double BRIDGE at cols 3..4!
        for (int col = 0; col < 19; col++) {
            TileType tile = (col == 3 || col == 4) ? TileType.BRIDGE : TileType.WATER;
            map.setTileAt(col, 6, tile);
            map.setTileAt(col, 7, tile);
        }

        // Stage 4 is a Boss Stage -> wave 0 spawns the 2x2 Mega-Tank Boss!
        GameSession bossSession = new GameSession(
            4, map, CampaignProgress.fresh(GameMode.SINGLE_PLAYER), new Random(23L), 1, 0L
        );

        long timeMs = 0L;
        for (int tick = 0; tick < 1100; tick++) {
            bossSession.update(timeMs, null, false);
            timeMs += GameConfig.FIXED_TIMESTEP_MS;
        }

        Tank boss = bossSession.getEnemyManager().getActiveBoss().orElseThrow();
        assertEquals(TileType.BRIDGE, map.getTileAt(3, 6), "Double bridge left span must stay intact");
        assertEquals(TileType.BRIDGE, map.getTileAt(4, 6), "Double bridge right span must stay intact");
        assertTrue(
            boss.getY() >= 8 * GameConfig.CELL_SIZE,
            "2x2 Mega-Boss should navigate to cols 3..4 and cross the double bridge, but was at ("
                + boss.getX() + ", " + boss.getY() + ")"
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 6, 7, 8, 9})
    void enemiesSuccessfullyCrossRiversOnAllWorld2RiverBridgeCampaignStages(int stageIdx) {
        MapParser parser = new MapParser(null, true);
        GameMap map = parser.loadMap(LevelRef.campaign(stageIdx));
        // Reinforce base ring with steel during pure navigation simulation so stray cross-river shots
        // do not end the match before enemies finish crossing multiple rivers!
        map.fortifyBaseRing(TileType.METAL);

        GameSession session = new GameSession(
            stageIdx, map, CampaignProgress.fresh(GameMode.SINGLE_PLAYER), new Random(31L), 4, 0L
        );

        long timeMs = 0L;
        int southernThresholdPx = (map.getGridSize() - 4) * GameConfig.CELL_SIZE;
        boolean reachedSouthernStronghold = false;

        for (int tick = 0; tick < 1400; tick++) {
            session.update(timeMs, null, false);
            timeMs += GameConfig.FIXED_TIMESTEP_MS;
            for (Tank enemy : session.getEnemyManager().getActiveEnemies()) {
                if (enemy.getY() >= southernThresholdPx) {
                    reachedSouthernStronghold = true;
                    break;
                }
            }
            if (reachedSouthernStronghold) {
                break;
            }
        }

        assertTrue(
            reachedSouthernStronghold,
            "At least one enemy must cross all river bridges and reach the southern stronghold on LVL" + stageIdx
        );
    }
}
