package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnemyAITest {

    private EnemyAI ai;
    private CollisionDetector detector;

    @BeforeEach
    void setUp() {
        detector = new CollisionDetector();
        ai = new EnemyAI(detector);
    }

    @Test
    void enemyMovesInOpenSpace() {
        GameMap map = new GameMap(); // all EMPTY
        Tank enemy = Tank.createEnemy(200, 200);
        ai.tryMove(enemy, map);
        // Enemy direction is DOWN by default, speed is 1
        assertEquals(201, enemy.getY());
    }

    @Test
    void enemyDoesNotMoveIntoWall() {
        GameMap map = new GameMap();
        // Block the cell below the enemy
        map.setTileAt(5, 6, TileType.METAL);
        Tank enemy = Tank.createEnemy(200, 200);
        enemy.setDirection(Direction.DOWN);
        // Position tank so leading edge is exactly at the wall boundary
        // Cell 6 starts at y=240. Tank size=38, inset=2, so leading edge = y+38-2=y+36.
        // For canTankMove to fail: nextY + 36 must be in cell 6 → nextY + 36 >= 240 → nextY >= 204
        // nextY = y + speed(1) = y + 1. So y >= 203 → set y = 203
        enemy.setY(203);
        double yBefore = enemy.getY();
        ai.tryMove(enemy, map);
        assertEquals(yBefore, enemy.getY(), "Tank should not move into wall");
    }

    @Test
    void directionChangesWhenBlocked() {
        GameMap map = new GameMap();
        // Surround with metal except one direction
        Tank enemy = Tank.createEnemy(200, 200);
        enemy.setDirection(Direction.DOWN);

        // Block current direction
        map.setTileAt(5, 6, TileType.METAL);
        // Position at boundary
        enemy.setY(6 * GameConfig.CELL_SIZE - GameConfig.TANK_SIZE);

        long oldTime = 0;
        long now = System.currentTimeMillis();
        long updatedTime = ai.updateDirection(enemy, map, oldTime, now);

        // Direction should have changed (it was blocked)
        assertEquals(now, updatedTime, "Direction change time should be updated");
    }

    @Test
    void directionChangesOnTimer() {
        GameMap map = new GameMap();
        Tank enemy = Tank.createEnemy(200, 200);

        long oldChangeTime = 0; // Very old
        long now = GameConfig.ENEMY_DIRECTION_CHANGE_MS + 1;

        long updatedTime = ai.updateDirection(enemy, map, oldChangeTime, now);
        assertEquals(now, updatedTime, "Should have changed direction due to timer");
    }

    @Test
    void shouldShootWhenCooldownExpired() {
        Tank enemy = Tank.createEnemy(200, 200);
        assertTrue(ai.shouldShoot(enemy), "Should shoot immediately (never fired)");
    }

    @Test
    void shouldNotShootDuringCooldown() {
        Tank enemy = Tank.createEnemy(200, 200);
        enemy.recordShot();
        assertFalse(ai.shouldShoot(enemy), "Should not shoot during cooldown");
    }
}
