package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CollisionDetectorTest {

    private CollisionDetector detector;

    @BeforeEach
    void setUp() {
        detector = new CollisionDetector();
    }

    @Test
    void tankCanMoveIntoEmptySpace() {
        GameMap map = new GameMap();
        Tank tank = Tank.createPlayer(200, 200);
        tank.setDirection(Direction.RIGHT);
        assertTrue(detector.canTankMove(tank, map));
    }

    @Test
    void tankCannotMovePastTopBoundary() {
        GameMap map = new GameMap();
        Tank tank = Tank.createPlayer(200, 0);
        tank.setDirection(Direction.UP);
        assertFalse(detector.canTankMove(tank, map));
    }

    @Test
    void tankCannotMovePastRightBoundary() {
        GameMap map = new GameMap();
        Tank tank = Tank.createPlayer(GameConfig.GRID_PIXELS - GameConfig.TANK_SIZE, 200);
        tank.setDirection(Direction.RIGHT);
        assertFalse(detector.canTankMove(tank, map));
    }

    @Test
    void tankCanMoveIntoDestroyedBlock() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        // Destroy the block completely
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(5, 5);
        }
        // Tank at edge of cell 4, trying to move right into cell 5
        Tank tank = Tank.createPlayer(4 * GameConfig.CELL_SIZE, 5 * GameConfig.CELL_SIZE);
        tank.setDirection(Direction.RIGHT);
        assertTrue(detector.canTankMove(tank, map), "Should pass through destroyed block");
    }

    @Test
    void tankCannotMoveIntoUndamagedBlock() {
        GameMap map = new GameMap();
        map.setTileAt(6, 5, TileType.BLOCKS);
        // Tank at edge trying to move right into the block
        Tank tank = Tank.createPlayer(5 * GameConfig.CELL_SIZE, 5 * GameConfig.CELL_SIZE);
        tank.setDirection(Direction.RIGHT);
        // Leading edge corners: (200+36, 200+2) → col 5, (200+36, 200+36) → col 5
        // At x=200, nextX=202, leading edge = 202+36=238 → col 5 (not 6)
        // Need to get closer
        tank.setX(5 * GameConfig.CELL_SIZE + GameConfig.CELL_SIZE - GameConfig.TANK_SIZE);
        // x = 200+40-38 = 202, nextX = 204, leading edge = 204+36=240 → col 6
        assertFalse(detector.canTankMove(tank, map), "Should not pass through undamaged block");
    }

    @Test
    void bulletCollisionDetectsMetal() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.METAL);
        Bullet bullet = new Bullet(205, 205, Direction.UP, 2);
        TileType hit = detector.checkBulletCollision(bullet, map);
        assertEquals(TileType.METAL, hit);
    }

    @Test
    void bulletNoCollisionInEmptySpace() {
        GameMap map = new GameMap();
        Bullet bullet = new Bullet(100, 100, Direction.UP, 2);
        TileType hit = detector.checkBulletCollision(bullet, map);
        assertNull(hit);
    }

    @Test
    void bulletCollisionDetectsBlocks() {
        GameMap map = new GameMap();
        map.setTileAt(3, 3, TileType.BLOCKS);
        Bullet bullet = new Bullet(125, 125, Direction.RIGHT, 2);
        TileType hit = detector.checkBulletCollision(bullet, map);
        assertEquals(TileType.BLOCKS, hit);
    }

    @Test
    void bulletPassesThroughDestroyedBlock() {
        GameMap map = new GameMap();
        map.setTileAt(3, 3, TileType.BLOCKS);
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(3, 3);
        }
        Bullet bullet = new Bullet(125, 125, Direction.RIGHT, 2);
        TileType hit = detector.checkBulletCollision(bullet, map);
        assertNull(hit, "Bullet should pass through destroyed block");
    }

    @Test
    void getBulletGridPosCalculatesCorrectly() {
        Bullet bullet = new Bullet(165, 85, Direction.UP, 2);
        int[] pos = detector.getBulletGridPos(bullet);
        assertEquals(4, pos[0]);
        assertEquals(2, pos[1]);
    }

    // --- Tank-vs-bullet tests ---

    @Test
    void bulletHitsTank() {
        Tank tank = Tank.createPlayer(100, 100);
        Bullet bullet = new Bullet(120, 120, Direction.DOWN, 2);
        assertTrue(detector.checkBulletVsTank(bullet, tank));
    }

    @Test
    void bulletMissesTank() {
        Tank tank = Tank.createPlayer(100, 100);
        Bullet bullet = new Bullet(200, 200, Direction.DOWN, 2);
        assertFalse(detector.checkBulletVsTank(bullet, tank));
    }

    @Test
    void bulletDoesNotHitDeadTank() {
        Tank tank = Tank.createPlayer(100, 100);
        tank.kill();
        Bullet bullet = new Bullet(120, 120, Direction.DOWN, 2);
        assertFalse(detector.checkBulletVsTank(bullet, tank));
    }

    @Test
    void checkBulletVsEnemiesFindsHit() {
        Tank enemy1 = Tank.createEnemy(100, 100);
        Tank enemy2 = Tank.createEnemy(300, 300);
        Bullet bullet = new Bullet(310, 310, Direction.DOWN, 2);
        Tank hit = detector.checkBulletVsEnemies(bullet, List.of(enemy1, enemy2));
        assertSame(enemy2, hit);
    }

    @Test
    void checkBulletVsEnemiesReturnsNullOnMiss() {
        Tank enemy = Tank.createEnemy(100, 100);
        Bullet bullet = new Bullet(500, 500, Direction.DOWN, 2);
        Tank hit = detector.checkBulletVsEnemies(bullet, List.of(enemy));
        assertNull(hit);
    }
}
