package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EnemyManagerTest {

    @Test
    void enforcesSpawnCooldownActiveCapAndTotalTarget() {
        CollisionDetector detector = new CollisionDetector();
        EnemyAI ai = new EnemyAI(detector, new Random(1L));
        List<GridPos> spawns = List.of(
            new GridPos(0, 0), new GridPos(5, 0), new GridPos(10, 0), new GridPos(14, 0)
        );
        EnemyManager manager = new EnemyManager(spawns, detector, ai, 5);

        List<Tank> allTanks = new ArrayList<>();
        long t = 0L;

        for (int i = 0; i < GameConfig.MAX_ACTIVE_ENEMIES; i++) {
            Tank e = manager.trySpawn(t, allTanks).orElseThrow();
            allTanks.add(e);
            t += GameConfig.ENEMY_SPAWN_DELAY_MS;
        }

        // Active cap reached
        assertTrue(manager.trySpawn(t, allTanks).isEmpty());

        // Defeat one -> final 5th enemy can spawn
        Tank first = allTanks.remove(0);
        manager.removeEnemy(first);
        Tank fifth = manager.trySpawn(t, allTanks).orElseThrow();
        allTanks.add(fifth);

        for (Tank remaining : allTanks) {
            manager.removeEnemy(remaining);
        }
        assertTrue(manager.allEnemiesDefeated());
        assertEquals(0, manager.getRemainingCount());
    }

    @Test
    void spawnPortalTelegraphsBeforeMaterializingAndTimeFreezeHaltsEnemies() {
        CollisionDetector detector = new CollisionDetector();
        EnemyAI ai = new EnemyAI(detector, new Random(2L));
        List<GridPos> spawns = List.of(new GridPos(7, 0));
        EnemyManager manager = new EnemyManager(spawns, detector, ai, 3, 2, 1000L);

        // At t=0, opens a 1000ms pending portal instead of popping in unannounced
        assertTrue(manager.trySpawn(0L, List.of()).isEmpty());
        assertTrue(manager.getPendingSpawn().isPresent());
        assertFalse(manager.allEnemiesDefeated());

        // Still charging at t=999ms
        assertTrue(manager.trySpawn(999L, List.of()).isEmpty());

        // Materializes at t=1000ms!
        Optional<Tank> spawned = manager.trySpawn(1000L, List.of());
        assertTrue(spawned.isPresent());
        assertTrue(manager.getPendingSpawn().isEmpty());

        // Activate TIME_FREEZE until t=9000ms -> enemies neither move nor shoot!
        GameMap map = new GameMap();
        Tank enemy = spawned.get();
        double frozenX = enemy.getX();
        double frozenY = enemy.getY();
        manager.freezeUntil(9000L);
        assertTrue(manager.isFrozen(5000L));

        List<Bullet> bulletsWhileFrozen = manager.tick(map, 5000L, List.of(enemy));
        assertTrue(bulletsWhileFrozen.isEmpty());
        assertEquals(frozenX, enemy.getX(), "Frozen enemy must not move X");
        assertEquals(frozenY, enemy.getY(), "Frozen enemy must not move Y");

        // Once freeze expires at t=9000ms, enemy resumes moving!
        manager.tick(map, 9000L, List.of(enemy));
        assertTrue(enemy.getX() != frozenX || enemy.getY() != frozenY, "Unfrozen enemy resumes movement");
    }

    @Test
    void waveSelectorEscalatesFromBasicToFastSniperAndHeavy() {
        assertEquals(EnemyType.BASIC, EnemyManager.selectEnemyTypeForWave(0, 0));
        assertEquals(EnemyType.FAST, EnemyManager.selectEnemyTypeForWave(0, 3));
        assertEquals(EnemyType.SNIPER, EnemyManager.selectEnemyTypeForWave(2, 2));
        assertEquals(EnemyType.HEAVY, EnemyManager.selectEnemyTypeForWave(2, 3));
    }
}
