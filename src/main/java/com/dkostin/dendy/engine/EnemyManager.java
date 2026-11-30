package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * Manages enemy wave composition (Basic -> Fast -> Sniper -> Heavy -> 2x2 Mega-Boss every 5th stage),
 * bonus-carrier tagging, 1-second spawn portal telegraphs ({@link PendingSpawn}), AI ticking,
 * and {@code TIME_FREEZE}. Pure engine component — zero JavaFX dependencies.
 */
@Slf4j
public class EnemyManager {

    public record PendingSpawn(
        GridPos pad,
        EnemyType enemyType,
        boolean bonusCarrier,
        long startedAtMs,
        long materializeAtMs
    ) {
        public double progress(long nowMs) {
            long duration = Math.max(1L, materializeAtMs - startedAtMs);
            return Math.clamp((nowMs - startedAtMs) / (double) duration, 0.0, 1.0);
        }
    }

    private final List<Tank> activeEnemies = new ArrayList<>();
    private final Map<Tank, Long> lastDirectionChangeTimes = new HashMap<>();
    private final List<GridPos> spawnPositions;
    private final int totalEnemiesTarget;
    private final int stageLevel;
    private final long portalLeadTimeMs;

    private PendingSpawn pendingSpawn;
    private int spawnIndex = 0;
    private int totalSpawned = 0;
    private long lastSpawnTimeMs = -GameConfig.ENEMY_SPAWN_DELAY_MS;
    private long frozenUntilMs = 0L;

    private final EnemyAI enemyAI;
    private final CollisionDetector collisionDetector;

    public EnemyManager(
            List<GridPos> spawnPositions,
            CollisionDetector collisionDetector,
            EnemyAI enemyAI) {
        this(spawnPositions, collisionDetector, enemyAI, GameConfig.TOTAL_ENEMIES_PER_LEVEL, 0, 0L);
    }

    public EnemyManager(
            List<GridPos> spawnPositions,
            CollisionDetector collisionDetector,
            EnemyAI enemyAI,
            int totalEnemiesTarget) {
        this(spawnPositions, collisionDetector, enemyAI, totalEnemiesTarget, 0, 0L);
    }

    public EnemyManager(
            List<GridPos> spawnPositions,
            CollisionDetector collisionDetector,
            EnemyAI enemyAI,
            int totalEnemiesTarget,
            int stageLevel,
            long portalLeadTimeMs) {
        this.spawnPositions = List.copyOf(spawnPositions);
        this.collisionDetector = collisionDetector;
        this.enemyAI = enemyAI;
        this.stageLevel = Math.max(0, stageLevel);
        this.totalEnemiesTarget = totalEnemiesTarget;
        this.portalLeadTimeMs = Math.max(0L, portalLeadTimeMs);
    }

    /** Every 5th campaign stage (Stage 04, 09, 14, ...) is a Mega-Tank Boss Stage! */
    public static boolean isBossStage(int stageLevel) {
        return stageLevel > 0 && ((stageLevel + 1) % GameConfig.BOSS_STAGE_INTERVAL == 0);
    }

    public static int defaultEnemiesForStage(int stageLevel) {
        return isBossStage(stageLevel) ? 5 : GameConfig.TOTAL_ENEMIES_PER_LEVEL;
    }

    public Optional<Tank> trySpawn(long nowMs, Collection<Tank> existingTanks) {
        return trySpawn(nowMs, existingTanks, null);
    }

    /**
     * Advance spawn portal telegraph and materialize a new enemy (or 2x2 Mega-Boss) when clear.
     */
    public Optional<Tank> trySpawn(long nowMs, Collection<Tank> existingTanks, GameMap map) {
        if (spawnPositions.isEmpty()) {
            return Optional.empty();
        }

        if (pendingSpawn != null) {
            if (nowMs < pendingSpawn.materializeAtMs()) {
                return Optional.empty();
            }
            EnemyType pendingType = pendingSpawn.enemyType();
            double[] xy = resolveSpawnPixel(pendingSpawn.pad(), pendingType, map);
            if (!collisionDetector.isSpawnAreaClear(xy[0], xy[1], pendingType.getSizePx(), existingTanks)) {
                return Optional.empty();
            }
            Tank materialized = instantiateEnemy(
                xy[0], xy[1], pendingType, pendingSpawn.bonusCarrier(), nowMs
            );
            pendingSpawn = null;
            return Optional.of(materialized);
        }

        if (activeEnemies.size() >= GameConfig.MAX_ACTIVE_ENEMIES) {
            return Optional.empty();
        }
        if (totalSpawned >= totalEnemiesTarget) {
            return Optional.empty();
        }
        if (nowMs - lastSpawnTimeMs < GameConfig.ENEMY_SPAWN_DELAY_MS) {
            return Optional.empty();
        }

        EnemyType nextType = selectEnemyTypeForWave(stageLevel, totalSpawned);
        boolean bonus = !nextType.isBoss() && ((totalSpawned + 1) % 3 == 0);

        for (int attempt = 0; attempt < spawnPositions.size(); attempt++) {
            GridPos pad = spawnPositions.get(spawnIndex % spawnPositions.size());
            spawnIndex++;

            // Prefer central spawn pad for the 2x2 Mega-Boss
            if (nextType.isBoss() && spawnPositions.size() >= 2) {
                pad = spawnPositions.get(spawnPositions.size() / 2);
            }

            double[] xy = resolveSpawnPixel(pad, nextType, map);
            GridPos effectivePad = GridPos.fromPixel(xy[0], xy[1]);

            if (collisionDetector.isSpawnAreaClear(xy[0], xy[1], nextType.getSizePx(), existingTanks)) {
                if (portalLeadTimeMs > 0L) {
                    pendingSpawn = new PendingSpawn(
                        effectivePad, nextType, bonus, nowMs, nowMs + portalLeadTimeMs
                    );
                    return Optional.empty();
                }

                return Optional.of(instantiateEnemy(xy[0], xy[1], nextType, bonus, nowMs));
            }
        }

        return Optional.empty();
    }

    private double[] resolveSpawnPixel(GridPos pad, EnemyType type, GameMap map) {
        if (!type.isBoss()) {
            return new double[]{pad.pixelX() + 1, pad.pixelY() + 1};
        }
        int gridSize = map != null ? map.getGridSize() : GameConfig.GRID_SIZE;
        int clampedCol = Math.clamp(pad.col(), 0, Math.max(0, gridSize - 2));
        int clampedRow = Math.clamp(pad.row(), 0, Math.max(0, gridSize - 2));

        if (map != null) {
            // Find nearest unobstructed 2x2 plaza near top of map if pad is tight
            int[] tryCols = {clampedCol, Math.max(0, clampedCol - 1), Math.min(gridSize - 2, clampedCol + 1), gridSize / 2 - 1};
            for (int r = clampedRow; r <= Math.min(2, gridSize - 2); r++) {
                for (int c : tryCols) {
                    double cx = c * GameConfig.CELL_SIZE + 2;
                    double cy = r * GameConfig.CELL_SIZE + 2;
                    if (collisionDetector.canTankOccupy(cx, cy, type.getSizePx(), map)) {
                        return new double[]{cx, cy};
                    }
                }
            }
        }
        return new double[]{clampedCol * GameConfig.CELL_SIZE + 2, clampedRow * GameConfig.CELL_SIZE + 2};
    }

    private Tank instantiateEnemy(
            double x, double y, EnemyType type, boolean bonusCarrier, long nowMs) {
        Tank enemy = Tank.createEnemy(x, y, type, bonusCarrier);
        enemy.recordShot(nowMs - enemy.getShotCooldownMs() / 2);

        activeEnemies.add(enemy);
        lastDirectionChangeTimes.put(enemy, nowMs);
        totalSpawned++;
        lastSpawnTimeMs = nowMs;
        return enemy;
    }

    public static EnemyType selectEnemyTypeForWave(int stageLevel, int waveOrdinal) {
        if (isBossStage(stageLevel) && waveOrdinal == 0) {
            return EnemyType.BOSS;
        }
        int difficulty = stageLevel * 2 + waveOrdinal;
        if (difficulty < 2) {
            return EnemyType.BASIC;
        }
        if (difficulty < 5) {
            return (waveOrdinal % 2 == 0) ? EnemyType.BASIC : EnemyType.FAST;
        }
        if (difficulty < 9) {
            return switch (waveOrdinal % 4) {
                case 0 -> EnemyType.BASIC;
                case 1 -> EnemyType.FAST;
                case 2 -> EnemyType.SNIPER;
                default -> EnemyType.HEAVY;
            };
        }
        return switch (waveOrdinal % 4) {
            case 0 -> EnemyType.FAST;
            case 1 -> EnemyType.SNIPER;
            default -> EnemyType.HEAVY;
        };
    }

    public List<Bullet> tick(GameMap map, long nowMs, Collection<Tank> allLivingTanks) {
        if (isFrozen(nowMs)) {
            return List.of();
        }

        List<Bullet> newBullets = new ArrayList<>();
        for (Tank enemy : activeEnemies) {
            if (!enemy.isAlive()) {
                continue;
            }

            long lastChange = lastDirectionChangeTimes.getOrDefault(enemy, 0L);
            long updated = enemyAI.updateDirection(enemy, map, allLivingTanks, lastChange, nowMs);
            lastDirectionChangeTimes.put(enemy, updated);

            enemyAI.tryMove(enemy, map, allLivingTanks);

            if (enemyAI.shouldShoot(enemy, map, allLivingTanks, nowMs)) {
                enemy.recordShot(nowMs);
                newBullets.addAll(enemy.fireProjectiles());
            }
        }
        return newBullets;
    }

    public Optional<Tank> getActiveBoss() {
        for (Tank enemy : activeEnemies) {
            if (enemy.isAlive() && enemy.isBoss()) {
                return Optional.of(enemy);
            }
        }
        return Optional.empty();
    }

    public void freezeUntil(long untilMs) {
        this.frozenUntilMs = Math.max(this.frozenUntilMs, untilMs);
    }

    public boolean isFrozen(long nowMs) {
        return nowMs < frozenUntilMs;
    }

    public long getRemainingFreezeMs(long nowMs) {
        return Math.max(0L, frozenUntilMs - nowMs);
    }

    public void removeEnemy(Tank enemy) {
        enemy.kill();
        activeEnemies.remove(enemy);
        lastDirectionChangeTimes.remove(enemy);
    }

    public Optional<PendingSpawn> getPendingSpawn() {
        return Optional.ofNullable(pendingSpawn);
    }

    public List<Tank> getActiveEnemies() {
        return Collections.unmodifiableList(activeEnemies);
    }

    public int getTotalSpawned() { return totalSpawned; }
    public int getTotalEnemiesTarget() { return totalEnemiesTarget; }

    public int getRemainingCount() {
        return Math.max(0, totalEnemiesTarget - totalSpawned + activeEnemies.size());
    }

    public boolean allEnemiesDefeated() {
        return totalSpawned >= totalEnemiesTarget
            && activeEnemies.isEmpty()
            && pendingSpawn == null;
    }
}
