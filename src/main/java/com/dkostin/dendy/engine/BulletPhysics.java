package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

import java.util.List;

/**
 * Bullet physics: movement, dynamic map-size boundary checking, seam-spanning sub-brick
 * chipping, steel armor checks, and base destruction. Pure logic — no JavaFX dependency.
 */
public class BulletPhysics {

    private final CollisionDetector collisionDetector;

    public BulletPhysics(CollisionDetector collisionDetector) {
        this.collisionDetector = collisionDetector;
    }

    public record BulletImpact(
        boolean hit,
        TileType hitTile,
        int gridCol,
        int gridRow,
        boolean tileDestroyed,
        int remainingHealth,
        boolean gameOver,
        List<GridPos> affectedCells
    ) {
        public static final BulletImpact NO_HIT =
            new BulletImpact(false, null, -1, -1, false, -1, false, List.of());
    }

    public BulletImpact processTick(Bullet bullet, GameMap map) {
        return processTick(bullet, map, bullet.getPower());
    }

    public BulletImpact processTick(Bullet bullet, GameMap map, int tankPower) {
        bullet.move();

        if (bullet.isOutOfBounds(map.getPixelSize())) {
            bullet.kill();
            return new BulletImpact(true, null, -1, -1, false, -1, false, List.of());
        }

        List<GridPos> hitCells = collisionDetector.findBulletHitCells(bullet, map);
        if (hitCells.isEmpty()) {
            return BulletImpact.NO_HIT;
        }

        GridPos primaryPos = hitCells.get(0);
        TileType primaryTile = map.getTileAt(primaryPos.col(), primaryPos.row());

        boolean primaryDestroyed = false;
        int primaryRemainingHealth = -1;
        boolean gameOver = false;

        for (int i = 0; i < hitCells.size(); i++) {
            GridPos cell = hitCells.get(i);
            int col = cell.col();
            int row = cell.row();
            TileType tile = map.getTileAt(col, row);

            boolean destroyed = false;
            int remaining = -1;

            switch (tile) {
                case METAL -> {
                    if (tankPower >= GameConfig.POWER_TO_DESTROY_METAL) {
                        map.setTileAt(col, row, TileType.EMPTY);
                        destroyed = true;
                    }
                }
                case BLOCKS -> {
                    if (tankPower >= GameConfig.POWER_TO_DESTROY_METAL) {
                        map.setTileAt(col, row, TileType.EMPTY);
                        destroyed = true;
                        remaining = 0;
                    } else {
                        remaining = map.damageAt(
                            col, row, bullet.getDirection(), bullet.getX(), bullet.getY()
                        );
                        destroyed = (remaining == 0);
                    }
                }
                case BRIDGE -> {
                    int dmg = tankPower >= GameConfig.POWER_TO_DESTROY_METAL
                        ? GameConfig.BRIDGE_MAX_HEALTH
                        : 1;
                    remaining = map.damageBridgeAt(col, row, dmg);
                    destroyed = (remaining == 0); // Collapsed into WATER!
                }
                case BIRD -> {
                    map.destroyBaseAt(col, row);
                    destroyed = true;
                    gameOver = true;
                }
                default -> {}
            }

            if (i == 0) {
                primaryDestroyed = destroyed;
                primaryRemainingHealth = remaining;
            }
        }

        bullet.kill();
        return new BulletImpact(
            true,
            primaryTile,
            primaryPos.col(),
            primaryPos.row(),
            primaryDestroyed,
            primaryRemainingHealth,
            gameOver,
            List.copyOf(hitCells)
        );
    }
}
