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
    void metalBouncesPower1AndDestroysAtPower3() {
        GameMap map = new GameMap();
        map.setTileAt(7, 7, TileType.METAL);

        Bullet weak = new Bullet(285, 285, Direction.RIGHT, 2);
        BulletPhysics.BulletImpact bounce = physics.processTick(weak, map, 1);
        assertTrue(bounce.hit());
        assertFalse(bounce.tileDestroyed());
        assertEquals(TileType.METAL, map.getTileAt(7, 7));

        Bullet strong = new Bullet(285, 285, Direction.RIGHT, 2);
        BulletPhysics.BulletImpact smash = physics.processTick(strong, map, 3);
        assertTrue(smash.tileDestroyed());
        assertEquals(TileType.EMPTY, map.getTileAt(7, 7));
    }

    @Test
    void bricksErodeProgressivelyAcrossFiveIncomingShotsUntilDestroyed() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS); // y = [200..240)

        for (int shot = 1; shot <= GameConfig.BRICK_MAX_HEALTH; shot++) {
            Bullet bullet = new Bullet(220, 196, Direction.DOWN, 4);
            BulletPhysics.BulletImpact impact = BulletPhysics.BulletImpact.NO_HIT;
            while (bullet.isAlive()) {
                impact = physics.processTick(bullet, map, 1);
            }
            assertTrue(impact.hit());
            assertEquals(GameConfig.BRICK_MAX_HEALTH - shot, impact.remainingHealth());
            assertEquals(shot == GameConfig.BRICK_MAX_HEALTH, impact.tileDestroyed());
        }

        assertEquals(TileType.EMPTY, map.getTileAt(5, 5));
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
    void seamBulletsCarvePassableTunnelBetweenTwoAdjacentBrickTiles() {
        GameMap map = new GameMap();
        map.setTileAt(4, 5, TileType.BLOCKS); // x = [160..200)
        map.setTileAt(5, 5, TileType.BLOCKS); // x = [200..240)

        CollisionDetector detector = new CollisionDetector();
        Tank seamTank = Tank.createPlayer(181, 6 * GameConfig.CELL_SIZE);
        seamTank.setDirection(Direction.UP);
        assertFalse(detector.canTankOccupy(181, 5 * GameConfig.CELL_SIZE, map));

        // Fire 4 shots straight UP along the seam x = 200
        for (int shot = 0; shot < GameConfig.BRICK_SUBGRID; shot++) {
            Bullet bullet = Bullet.fromTank(seamTank); // x = 200.0
            BulletPhysics.BulletImpact impact = BulletPhysics.BulletImpact.NO_HIT;
            while (bullet.isAlive()) {
                impact = physics.processTick(bullet, map, 1);
            }
            assertTrue(impact.hit());
            assertEquals(2, impact.affectedCells().size(), "Seam shot must chip both adjacent brick cells");
        }

        // Outer halves of both brick tiles still exist, while the 40px center seam is clear for the tank!
        assertEquals(TileType.BLOCKS, map.getTileAt(4, 5));
        assertEquals(TileType.BLOCKS, map.getTileAt(5, 5));
        assertTrue(detector.canTankOccupy(181, 5 * GameConfig.CELL_SIZE, map),
            "Half-cell aligned tank must pass cleanly through carved seam tunnel");
    }

    @Test
    void birdHitDestroysBaseTileAndTriggersGameOver() {
        GameMap map = new GameMap();
        map.setTileAt(7, 14, TileType.BIRD);

        Bullet bullet = new Bullet(285, 565, Direction.DOWN, 2);
        BulletPhysics.BulletImpact impact = physics.processTick(bullet, map, 1);

        assertTrue(impact.hit());
        assertTrue(impact.tileDestroyed());
        assertTrue(impact.gameOver());
        assertTrue(map.isBaseDestroyed());
        assertEquals(TileType.EMPTY, map.getTileAt(7, 14), "Base tile must be removed once destroyed");
    }
}
