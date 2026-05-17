package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BulletPhysicsTest {

    private BulletPhysics physics;

    @BeforeEach
    void setUp() {
        physics = new BulletPhysics(new CollisionDetector());
    }

    @Test
    void bulletMovesForwardOnNoCollision() {
        GameMap map = new GameMap();
        Bullet bullet = new Bullet(300, 300, Direction.UP, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertFalse(impact.hit());
        assertEquals(298, bullet.getY());
        assertTrue(bullet.isAlive());
    }

    @Test
    void bulletDiesOnBoundary() {
        GameMap map = new GameMap();
        Bullet bullet = new Bullet(1, 300, Direction.LEFT, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertTrue(impact.hit());
        assertFalse(bullet.isAlive());
    }

    @Test
    void bulletHitsMetalAndBounces() {
        GameMap map = new GameMap();
        map.setTileAt(7, 7, TileType.METAL);
        Bullet bullet = new Bullet(285, 285, Direction.RIGHT, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertTrue(impact.hit());
        assertEquals(TileType.METAL, impact.hitTile());
        assertFalse(impact.tileDestroyed(), "Power 1 cannot destroy metal");
        assertFalse(bullet.isAlive());
    }

    @Test
    void metalDestroyedAtPower3() {
        GameMap map = new GameMap();
        map.setTileAt(7, 7, TileType.METAL);
        Bullet bullet = new Bullet(285, 285, Direction.RIGHT, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 3);
        assertTrue(impact.tileDestroyed());
        assertEquals(TileType.EMPTY, map.getTileAt(7, 7));
    }

    @Test
    void blocksDamageReducesHealth() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        Bullet bullet = new Bullet(205, 205, Direction.DOWN, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertTrue(impact.hit());
        assertFalse(impact.tileDestroyed());
        assertEquals(GameConfig.BRICK_MAX_HEALTH - 1, impact.remainingHealth());
        assertEquals(TileType.BLOCKS, map.getTileAt(5, 5), "Block should still exist");
    }

    @Test
    void blocksDestroyedAfterMaxHits() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);

        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            Bullet bullet = new Bullet(205, 205, Direction.DOWN, 2);
            BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
            assertTrue(impact.hit());
            if (i < GameConfig.BRICK_MAX_HEALTH - 1) {
                assertFalse(impact.tileDestroyed());
            } else {
                assertTrue(impact.tileDestroyed());
                assertEquals(0, impact.remainingHealth());
            }
        }
        assertEquals(TileType.EMPTY, map.getTileAt(5, 5), "Block should be destroyed");
    }

    @Test
    void blocksInstantDestroyedAtPower3() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        Bullet bullet = new Bullet(205, 205, Direction.DOWN, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 3);
        assertTrue(impact.hit());
        assertTrue(impact.tileDestroyed());
        assertEquals(0, impact.remainingHealth());
        assertEquals(TileType.EMPTY, map.getTileAt(5, 5));
    }

    @Test
    void birdHitTriggersGameOver() {
        GameMap map = new GameMap();
        map.setTileAt(7, 7, TileType.BIRD);
        Bullet bullet = new Bullet(285, 285, Direction.RIGHT, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertTrue(impact.hit());
        assertTrue(impact.gameOver());
        assertFalse(bullet.isAlive());
    }

    @Test
    void bulletPassesThroughDestroyedBlock() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        // Destroy the block
        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(5, 5);
        }
        // Now fire through it
        Bullet bullet = new Bullet(205, 205, Direction.DOWN, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);
        assertFalse(impact.hit(), "Bullet should pass through destroyed block");
        assertTrue(bullet.isAlive());
    }
}
