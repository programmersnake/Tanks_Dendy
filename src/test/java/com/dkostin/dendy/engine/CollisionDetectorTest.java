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
    void tankCannotMovePastBoundaries() {
        GameMap map = new GameMap();
        Tank topTank = Tank.createPlayer(200, 0);
        topTank.setDirection(Direction.UP);
        assertFalse(detector.canTankMove(topTank, map));

        Tank rightTank = Tank.createPlayer(GameConfig.GRID_PIXELS - GameConfig.TANK_SIZE, 200);
        rightTank.setDirection(Direction.RIGHT);
        assertFalse(detector.canTankMove(rightTank, map));
    }

    @Test
    void tankCannotMoveIntoUndamagedBlockButPassesDestroyedBlock() {
        GameMap map = new GameMap();
        map.setTileAt(6, 5, TileType.BLOCKS);

        Tank tank = Tank.createPlayer(5 * GameConfig.CELL_SIZE + GameConfig.CELL_SIZE - GameConfig.TANK_SIZE, 5 * GameConfig.CELL_SIZE);
        tank.setDirection(Direction.RIGHT);
        assertFalse(detector.canTankMove(tank, map));

        for (int i = 0; i < GameConfig.BRICK_MAX_HEALTH; i++) {
            map.damageAt(6, 5, Direction.RIGHT);
        }
        assertTrue(detector.canTankMove(tank, map));
    }

    @Test
    void tryMoveWithCornerSlideNudgesMisalignedTankIntoOpenCorridor() {
        GameMap map = new GameMap();
        // Wall on (4, 4) and (6, 4), leaving a 40px vertical corridor at col 5 (x = [200..240])
        map.setTileAt(4, 4, TileType.METAL);
        map.setTileAt(6, 4, TileType.METAL);

        // Tank flush against row 4 wall (y = 198) and slightly misaligned left (x = 195 vs corridor 201)
        Tank tank = Tank.createPlayer(195, 5 * GameConfig.CELL_SIZE - 2);
        tank.setDirection(Direction.UP);

        assertFalse(detector.canTankMove(tank, map), "Direct upward move hits left wall corner");
        assertTrue(detector.tryMoveWithCornerSlide(tank, map, List.of()), "Corner slide should nudge right");
        assertTrue(tank.getX() > 195, "Tank X should slide toward aligned corridor");
    }

    @Test
    void tankVsTankBlocksCollisionYetPermitsSeparation() {
        GameMap map = new GameMap();
        Tank player = Tank.createPlayer(200, 200);
        Tank blocker = Tank.createEnemy(237, 200);
        player.setDirection(Direction.RIGHT);

        assertFalse(detector.canTankMove(player, map, List.of(blocker)), "Cannot drive into another tank");

        // If already overlapping, moving AWAY must be permitted so tanks never weld together
        player.setDirection(Direction.LEFT);
        assertTrue(detector.canTankMove(player, map, List.of(blocker)), "Must allow separating move");
    }

    @Test
    void bulletFliesThroughErodedBrickPortionAndHitsRemainingPortion() {
        GameMap map = new GameMap();
        map.setTileAt(5, 5, TileType.BLOCKS);
        // Erode top twice (16px: y=[200..216) is now open air, y=[216..240) remains solid brick)
        map.damageAt(5, 5, Direction.DOWN);
        map.damageAt(5, 5, Direction.DOWN);

        Bullet inErodedGap = new Bullet(210, 208, Direction.RIGHT, 5);
        assertNull(detector.checkBulletCollision(inErodedGap, map), "Eroded gap must be bullet-passable");

        Bullet inRemainingBrick = new Bullet(210, 220, Direction.RIGHT, 5);
        assertEquals(TileType.BLOCKS, detector.checkBulletCollision(inRemainingBrick, map));
    }

    @Test
    void roadTileGrantsSpeedBoostToTanks() {
        GameMap map = new GameMap(MapSize.LARGE);
        map.setTileAt(5, 5, TileType.ROAD);

        Tank onRoad = Tank.createPlayer(5 * GameConfig.CELL_SIZE + 1, 5 * GameConfig.CELL_SIZE + 1);
        Tank offRoad = Tank.createPlayer(2 * GameConfig.CELL_SIZE + 1, 2 * GameConfig.CELL_SIZE + 1);

        assertEquals(onRoad.getSpeed() + GameConfig.ROAD_SPEED_BONUS, detector.computeEffectiveSpeed(onRoad, map));
        assertEquals(offRoad.getSpeed(), detector.computeEffectiveSpeed(offRoad, map));
    }

    @Test
    void opposingBulletsCancelWhileFriendlyBulletsDoNot() {
        Bullet playerBullet = new Bullet(300, 300, Direction.UP, 5, BulletOwner.PLAYER, 1);
        Bullet enemyBullet = new Bullet(300, 304, Direction.DOWN, 5, BulletOwner.ENEMY, 1);
        Bullet secondEnemyBullet = new Bullet(300, 304, Direction.DOWN, 5, BulletOwner.ENEMY, 1);

        assertTrue(detector.checkBulletVsBullet(playerBullet, enemyBullet));
        assertFalse(detector.checkBulletVsBullet(enemyBullet, secondEnemyBullet));
    }
}
