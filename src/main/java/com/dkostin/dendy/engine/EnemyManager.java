package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import com.dkostin.dendy.render.BulletRenderer;
import com.dkostin.dendy.render.TankRenderer;
import javafx.application.Platform;
import javafx.scene.layout.AnchorPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages enemy tank lifecycle: spawning, AI ticking, shooting, and death.
 */
@Slf4j
public class EnemyManager {

    private final List<Tank> activeEnemies = new CopyOnWriteArrayList<>();
    private final Map<Tank, Rectangle> enemyViews = new HashMap<>();
    private final Map<Tank, Long> lastDirectionChangeTimes = new HashMap<>();
    private final List<int[]> spawnPositions;
    private int spawnIndex = 0;
    private int totalSpawned = 0;
    private long lastSpawnTime = 0;

    private final EnemyAI enemyAI;
    private final CollisionDetector collisionDetector;
    private final BulletPhysics bulletPhysics;
    private final TankRenderer tankRenderer;
    private final BulletRenderer bulletRenderer;

    // Active enemy bullets: bullet → circle view
    private final Map<Bullet, Circle> activeBullets = new HashMap<>();

    public EnemyManager(List<int[]> spawnPositions, CollisionDetector collisionDetector,
                        BulletPhysics bulletPhysics, TankRenderer tankRenderer, BulletRenderer bulletRenderer) {
        this.spawnPositions = spawnPositions;
        this.collisionDetector = collisionDetector;
        this.bulletPhysics = bulletPhysics;
        this.tankRenderer = tankRenderer;
        this.bulletRenderer = bulletRenderer;
        this.enemyAI = new EnemyAI(collisionDetector);
    }

    /**
     * Attempt to spawn a new enemy if conditions are met.
     * Must be called on the JavaFX Application Thread.
     */
    public void trySpawn(AnchorPane gamePane) {
        long now = System.currentTimeMillis();
        if (activeEnemies.size() >= GameConfig.MAX_ACTIVE_ENEMIES) return;
        if (totalSpawned >= GameConfig.TOTAL_ENEMIES_PER_LEVEL) return;
        if (now - lastSpawnTime < GameConfig.ENEMY_SPAWN_DELAY_MS) return;
        if (spawnPositions.isEmpty()) return;

        int[] spawnPos = spawnPositions.get(spawnIndex % spawnPositions.size());
        spawnIndex++;

        double x = spawnPos[0] * GameConfig.CELL_SIZE + 1; // +1 to avoid edge overlap
        double y = spawnPos[1] * GameConfig.CELL_SIZE + 1;

        Tank enemy = Tank.createEnemy(x, y);
        Rectangle view = new Rectangle(GameConfig.TANK_SIZE, GameConfig.TANK_SIZE);
        gamePane.getChildren().add(view);
        tankRenderer.syncEnemyToView(enemy, view);
        view.toFront();

        activeEnemies.add(enemy);
        enemyViews.put(enemy, view);
        lastDirectionChangeTimes.put(enemy, now);
        totalSpawned++;
        lastSpawnTime = now;

        log.info("Enemy spawned at ({}, {}). Total spawned: {}", x, y, totalSpawned);
    }

    /**
     * Tick all active enemies: AI decision → move → render → maybe shoot.
     * Must be called on the JavaFX Application Thread.
     */
    public List<Bullet> tick(GameMap map) {
        long now = System.currentTimeMillis();
        List<Bullet> newBullets = new ArrayList<>();

        for (Tank enemy : activeEnemies) {
            if (!enemy.isAlive()) continue;

            // AI: decide direction
            long lastChange = lastDirectionChangeTimes.getOrDefault(enemy, 0L);
            long updated = enemyAI.updateDirection(enemy, map, lastChange, now);
            lastDirectionChangeTimes.put(enemy, updated);

            // Move
            enemyAI.tryMove(enemy, map);

            // Render
            Rectangle view = enemyViews.get(enemy);
            if (view != null) {
                tankRenderer.syncEnemyToView(enemy, view);
            }

            // Shoot
            if (enemyAI.shouldShoot(enemy)) {
                enemy.recordShot();
                Bullet bullet = Bullet.fromTank(enemy);
                newBullets.add(bullet);
            }
        }

        return newBullets;
    }

    /**
     * Remove a dead enemy from the game.
     * Must be called on the JavaFX Application Thread.
     */
    public void removeEnemy(Tank enemy, AnchorPane gamePane) {
        enemy.kill();
        activeEnemies.remove(enemy);
        Rectangle view = enemyViews.remove(enemy);
        lastDirectionChangeTimes.remove(enemy);
        if (view != null) {
            view.setVisible(false);
            gamePane.getChildren().remove(view);
        }
        log.info("Enemy destroyed. Active: {}, Remaining: {}",
                activeEnemies.size(), GameConfig.TOTAL_ENEMIES_PER_LEVEL - totalSpawned + activeEnemies.size());
    }

    public List<Tank> getActiveEnemies() {
        return activeEnemies;
    }

    public int getRemainingCount() {
        return GameConfig.TOTAL_ENEMIES_PER_LEVEL - totalSpawned + activeEnemies.size();
    }

    public boolean allEnemiesDefeated() {
        return totalSpawned >= GameConfig.TOTAL_ENEMIES_PER_LEVEL && activeEnemies.isEmpty();
    }
}
