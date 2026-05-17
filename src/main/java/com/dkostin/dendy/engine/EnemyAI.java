package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

import java.util.Random;

/**
 * Simple AI logic for enemy tanks.
 * Pure logic — no JavaFX dependency. Fully testable.
 *
 * Behavior:
 * - Moves in current direction until blocked
 * - Changes direction randomly every ENEMY_DIRECTION_CHANGE_MS
 * - Always changes direction when blocked by a wall/obstacle
 * - Shoots whenever cooldown allows
 */
public class EnemyAI {

    private final CollisionDetector collisionDetector;
    private final Random random = new Random();

    public EnemyAI(CollisionDetector collisionDetector) {
        this.collisionDetector = collisionDetector;
    }

    /**
     * Decide the enemy's next direction. Called each tick.
     *
     * @param enemy            the enemy tank
     * @param map              the game map
     * @param lastDirectionChangeTime  when the enemy last changed direction
     * @param currentTimeMs    current game time
     * @return the last direction change time (updated if changed)
     */
    public long updateDirection(Tank enemy, GameMap map, long lastDirectionChangeTime, long currentTimeMs) {
        boolean isBlocked = !collisionDetector.canTankMove(enemy, map);
        boolean timeToChange = (currentTimeMs - lastDirectionChangeTime) >= GameConfig.ENEMY_DIRECTION_CHANGE_MS;

        if (isBlocked || timeToChange) {
            Direction newDir = pickRandomPassableDirection(enemy, map);
            enemy.setDirection(newDir);
            return currentTimeMs;
        }

        return lastDirectionChangeTime;
    }

    /**
     * Try to move the enemy in its current direction. Does nothing if blocked.
     */
    public void tryMove(Tank enemy, GameMap map) {
        if (collisionDetector.canTankMove(enemy, map)) {
            enemy.applyMove();
        }
    }

    /**
     * Check if the enemy should shoot.
     */
    public boolean shouldShoot(Tank enemy) {
        return enemy.canShoot();
    }

    /**
     * Pick a random direction where movement is possible.
     * Falls back to the current direction if all are blocked.
     */
    private Direction pickRandomPassableDirection(Tank enemy, GameMap map) {
        Direction[] dirs = Direction.values();
        Direction original = enemy.getDirection();

        // Shuffle order for randomness
        Direction[] shuffled = dirs.clone();
        for (int i = shuffled.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Direction temp = shuffled[i];
            shuffled[i] = shuffled[j];
            shuffled[j] = temp;
        }

        for (Direction d : shuffled) {
            enemy.setDirection(d);
            if (collisionDetector.canTankMove(enemy, map)) {
                return d;
            }
        }

        // All blocked — keep original
        enemy.setDirection(original);
        return original;
    }
}
