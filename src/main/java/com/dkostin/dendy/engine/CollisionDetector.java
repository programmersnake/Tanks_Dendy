package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

import java.util.List;

/**
 * Pure-math collision detection. No JavaFX dependency.
 * Fully unit-testable.
 */
public class CollisionDetector {

    /**
     * Check if a tank can move in its current direction without hitting a solid tile.
     * Checks the two leading-edge corners of the tank in the direction of travel.
     */
    public boolean canTankMove(Tank tank, GameMap map) {
        double nextX = tank.nextX();
        double nextY = tank.nextY();
        Direction dir = tank.getDirection();

        // Boundary check
        if (nextX < 0 || nextX + GameConfig.TANK_SIZE > GameConfig.GRID_PIXELS
         || nextY < 0 || nextY + GameConfig.TANK_SIZE > GameConfig.GRID_PIXELS) {
            return false;
        }

        // Check the two leading-edge corners
        double corner1X, corner1Y, corner2X, corner2Y;
        switch (dir) {
            case UP -> {
                corner1X = nextX + 2;         corner1Y = nextY + 2;
                corner2X = nextX + GameConfig.TANK_SIZE - 2; corner2Y = nextY + 2;
            }
            case DOWN -> {
                corner1X = nextX + 2;         corner1Y = nextY + GameConfig.TANK_SIZE - 2;
                corner2X = nextX + GameConfig.TANK_SIZE - 2; corner2Y = nextY + GameConfig.TANK_SIZE - 2;
            }
            case LEFT -> {
                corner1X = nextX + 2;         corner1Y = nextY + 2;
                corner2X = nextX + 2;         corner2Y = nextY + GameConfig.TANK_SIZE - 2;
            }
            case RIGHT -> {
                corner1X = nextX + GameConfig.TANK_SIZE - 2; corner1Y = nextY + 2;
                corner2X = nextX + GameConfig.TANK_SIZE - 2; corner2Y = nextY + GameConfig.TANK_SIZE - 2;
            }
            default -> { return true; }
        }

        int col1 = (int) corner1X / GameConfig.CELL_SIZE;
        int row1 = (int) corner1Y / GameConfig.CELL_SIZE;
        int col2 = (int) corner2X / GameConfig.CELL_SIZE;
        int row2 = (int) corner2Y / GameConfig.CELL_SIZE;

        return map.isPassableAt(col1, row1) && map.isPassableAt(col2, row2);
    }

    /**
     * Check what tile a bullet is currently overlapping.
     * Returns null if bullet is in a passable/bullet-passable tile (no collision).
     */
    public TileType checkBulletCollision(Bullet bullet, GameMap map) {
        int col = (int) bullet.getX() / GameConfig.CELL_SIZE;
        int row = (int) bullet.getY() / GameConfig.CELL_SIZE;

        if (map.isBulletPassableAt(col, row)) {
            return null; // no collision
        }
        return map.getTileAt(col, row);
    }

    /**
     * Get the grid coordinates of the tile a bullet is in.
     */
    public int[] getBulletGridPos(Bullet bullet) {
        int col = (int) bullet.getX() / GameConfig.CELL_SIZE;
        int row = (int) bullet.getY() / GameConfig.CELL_SIZE;
        return new int[]{col, row};
    }

    /**
     * Check if a bullet overlaps a tank (AABB intersection).
     */
    public boolean checkBulletVsTank(Bullet bullet, Tank tank) {
        if (!tank.isAlive()) return false;
        double bx = bullet.getX();
        double by = bullet.getY();
        double tx = tank.getX();
        double ty = tank.getY();
        return bx >= tx && bx <= tx + GameConfig.TANK_SIZE
            && by >= ty && by <= ty + GameConfig.TANK_SIZE;
    }

    /**
     * Check if a bullet hit any enemy in the list. Returns the hit enemy, or null.
     */
    public Tank checkBulletVsEnemies(Bullet bullet, List<Tank> enemies) {
        for (Tank enemy : enemies) {
            if (checkBulletVsTank(bullet, enemy)) {
                return enemy;
            }
        }
        return null;
    }
}
