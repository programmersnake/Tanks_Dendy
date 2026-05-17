package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

/**
 * Bullet physics: movement, collision resolution, and tile damage.
 * Pure logic — no JavaFX dependency.
 */
public class BulletPhysics {

    private final CollisionDetector collisionDetector;

    public BulletPhysics(CollisionDetector collisionDetector) {
        this.collisionDetector = collisionDetector;
    }

    /**
     * Result of processing one bullet tick.
     *
     * @param hit             true if bullet collided with something
     * @param hitTile         what tile was hit (null for boundary)
     * @param gridCol         grid column of hit tile
     * @param gridRow         grid row of hit tile
     * @param tileDestroyed   true if the tile was completely destroyed (health → 0)
     * @param remainingHealth remaining health of the hit tile (for partial erosion rendering)
     * @param gameOver        true if bird was destroyed
     */
    public record BulletImpact(
        boolean hit,
        TileType hitTile,
        int gridCol,
        int gridRow,
        boolean tileDestroyed,
        int remainingHealth,
        boolean gameOver
    ) {
        public static final BulletImpact NO_HIT = new BulletImpact(false, null, -1, -1, false, -1, false);
    }

    /**
     * Process one tick for a bullet: move it, check collisions, return impact result.
     */
    public BulletImpact processTick(Bullet bullet, GameMap map, int tankPower) {
        bullet.move();

        // Boundary check
        if (bullet.isOutOfBounds()) {
            bullet.kill();
            return new BulletImpact(true, null, -1, -1, false, -1, false);
        }

        // Tile collision check
        TileType hitTile = collisionDetector.checkBulletCollision(bullet, map);
        if (hitTile == null) {
            return BulletImpact.NO_HIT;
        }

        int[] gridPos = collisionDetector.getBulletGridPos(bullet);
        int col = gridPos[0];
        int row = gridPos[1];

        boolean destroyed = false;
        int remainingHealth = -1;
        boolean gameOver = false;

        switch (hitTile) {
            case METAL -> {
                if (tankPower >= GameConfig.POWER_TO_DESTROY_METAL) {
                    map.setTileAt(col, row, TileType.EMPTY);
                    destroyed = true;
                }
                bullet.kill();
            }
            case BLOCKS -> {
                if (tankPower >= GameConfig.POWER_TO_DESTROY_METAL) {
                    // High power: instant destroy
                    map.setTileAt(col, row, TileType.EMPTY);
                    destroyed = true;
                    remainingHealth = 0;
                } else {
                    // Normal power: damage by 1 HP
                    remainingHealth = map.damageAt(col, row);
                    destroyed = (remainingHealth == 0);
                }
                bullet.kill();
            }
            case BIRD -> {
                gameOver = true;
                bullet.kill();
            }
            default -> bullet.kill();
        }

        return new BulletImpact(true, hitTile, col, row, destroyed, remainingHealth, gameOver);
    }
}
