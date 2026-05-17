package com.dkostin.dendy.controller;

import com.dkostin.dendy.engine.BulletPhysics;
import com.dkostin.dendy.engine.CollisionDetector;
import com.dkostin.dendy.engine.EnemyManager;
import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.model.*;
import com.dkostin.dendy.render.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Controller for the main game screen.
 * Coordinates model, engine, and render layers.
 */
@Slf4j
public class GameController {

    /** Set by MainMenuController before scene transition. */
    public static int selectedMapLvl = 0;

    // --- Model ---
    private GameMap gameMap;
    private Tank playerTank;

    // --- Engine ---
    private final CollisionDetector collisionDetector = new CollisionDetector();
    private final BulletPhysics bulletPhysics = new BulletPhysics(collisionDetector);
    private final MapParser mapParser = new MapParser();
    private EnemyManager enemyManager;

    // --- Render ---
    private final GridRenderer gridRenderer = new GridRenderer();
    private final TankRenderer tankRenderer = new TankRenderer();
    private final BulletRenderer bulletRenderer = new BulletRenderer();

    // --- FXML ---
    @FXML AnchorPane gamePane;
    @FXML private Rectangle tankFirstPlayer;

    private List<Rectangle> blocks;

    @FXML
    public void initialize() {
        AnchorPane innerPane = (AnchorPane) gamePane.getChildren().get(0);
        blocks = gridRenderer.createGrid(innerPane);

        // Load map
        gameMap = mapParser.loadMap(selectedMapLvl);
        gridRenderer.renderMap(gameMap, blocks);

        // Init player tank
        playerTank = Tank.createPlayer(gameMap.getPlayerSpawnX(), gameMap.getPlayerSpawnY());
        tankRenderer.syncToView(playerTank, tankFirstPlayer);
        tankFirstPlayer.toFront();

        // Init enemy system
        enemyManager = new EnemyManager(
            gameMap.getEnemySpawnPositions(),
            collisionDetector, bulletPhysics, tankRenderer, bulletRenderer
        );
        startEnemyLoop();
    }

    @FXML
    public void keyPressed(KeyEvent keyEvent) {
        switch (keyEvent.getCode()) {
            case UP    -> moveTank(Direction.UP);
            case DOWN  -> moveTank(Direction.DOWN);
            case LEFT  -> moveTank(Direction.LEFT);
            case RIGHT -> moveTank(Direction.RIGHT);
            case SPACE -> firePlayerBullet();
            default -> {}
        }
    }

    /**
     * Unified tank movement.
     */
    private void moveTank(Direction direction) {
        playerTank.setDirection(direction);

        if (collisionDetector.canTankMove(playerTank, gameMap)) {
            playerTank.applyMove();
            if (!collisionDetector.canTankMove(playerTank, gameMap)) {
                playerTank.undoMove();
            }
        }

        tankRenderer.syncToView(playerTank, tankFirstPlayer);
    }

    /**
     * Fire a bullet from the player tank.
     */
    private void firePlayerBullet() {
        if (!playerTank.canShoot()) return;
        playerTank.recordShot();

        Bullet bullet = Bullet.fromTank(playerTank);
        Circle bulletView = bulletRenderer.createBulletView(bullet, gamePane);

        Thread vThread = Thread.ofVirtual().start(() -> {
            try {
                while (bullet.isAlive()) {
                    AtomicBoolean done = new AtomicBoolean(false);
                    CountDownLatch latch = new CountDownLatch(1);

                    Platform.runLater(() -> {
                        try {
                            // Check bullet vs enemies first
                            Tank hitEnemy = collisionDetector.checkBulletVsEnemies(
                                bullet, enemyManager.getActiveEnemies());
                            if (hitEnemy != null) {
                                enemyManager.removeEnemy(hitEnemy, gamePane);
                                bullet.kill();
                                bulletRenderer.removeBullet(bulletView, gamePane);
                                done.set(true);
                                if (enemyManager.allEnemiesDefeated()) {
                                    log.info("All enemies defeated! Level complete!");
                                }
                                return;
                            }

                            // Check bullet vs tiles
                            BulletPhysics.BulletImpact impact =
                                bulletPhysics.processTick(bullet, gameMap, playerTank.getPower());

                            bulletRenderer.syncToView(bullet, bulletView);

                            if (impact.hit()) {
                                handleTileImpact(impact, bullet, bulletView);
                                done.set(true);
                            }
                        } catch (Exception e) {
                            bulletRenderer.removeBullet(bulletView, gamePane);
                            log.error("Bullet error", e);
                            done.set(true);
                        } finally {
                            latch.countDown();
                        }
                    });

                    latch.await();
                    if (done.get()) break;
                    Thread.sleep(GameConfig.BULLET_TICK_MS);
                }
            } catch (InterruptedException e) {
                Platform.runLater(() -> bulletRenderer.removeBullet(bulletView, gamePane));
                Thread.currentThread().interrupt();
            }
        });
    }

    /**
     * Fire a bullet from an enemy tank (called on FX thread).
     */
    private void fireEnemyBullet(Bullet bullet) {
        Circle bulletView = bulletRenderer.createBulletView(bullet, gamePane);

        Thread.ofVirtual().start(() -> {
            try {
                while (bullet.isAlive()) {
                    AtomicBoolean done = new AtomicBoolean(false);
                    CountDownLatch latch = new CountDownLatch(1);

                    Platform.runLater(() -> {
                        try {
                            // Check enemy bullet vs player
                            if (collisionDetector.checkBulletVsTank(bullet, playerTank)) {
                                bullet.kill();
                                bulletRenderer.removeBullet(bulletView, gamePane);
                                log.info("Player hit by enemy bullet! Game Over!");
                                done.set(true);
                                return;
                            }

                            // Check bullet vs tiles
                            BulletPhysics.BulletImpact impact =
                                bulletPhysics.processTick(bullet, gameMap, GameConfig.ENEMY_POWER);

                            bulletRenderer.syncToView(bullet, bulletView);

                            if (impact.hit()) {
                                handleTileImpact(impact, bullet, bulletView);
                                done.set(true);
                            }
                        } catch (Exception e) {
                            bulletRenderer.removeBullet(bulletView, gamePane);
                            done.set(true);
                        } finally {
                            latch.countDown();
                        }
                    });

                    latch.await();
                    if (done.get()) break;
                    Thread.sleep(GameConfig.BULLET_TICK_MS);
                }
            } catch (InterruptedException e) {
                Platform.runLater(() -> bulletRenderer.removeBullet(bulletView, gamePane));
                Thread.currentThread().interrupt();
            }
        });
    }

    /**
     * Handle a bullet impact on tiles: update grid visuals and check game over.
     */
    private void handleTileImpact(BulletPhysics.BulletImpact impact, Bullet bullet, Circle bulletView) {
        if (impact.hitTile() == TileType.BLOCKS && impact.gridCol() >= 0) {
            // Model-driven erosion: render based on remaining health
            int index = impact.gridRow() * GameConfig.GRID_SIZE + impact.gridCol();
            if (index >= 0 && index < blocks.size()) {
                gridRenderer.renderDamagedBlock(
                    blocks.get(index),
                    impact.gridCol(),
                    impact.gridRow(),
                    impact.remainingHealth(),
                    bullet.getDirection()
                );
            }
        } else if (impact.tileDestroyed() && impact.gridCol() >= 0) {
            // Metal destroyed at high power
            int index = impact.gridRow() * GameConfig.GRID_SIZE + impact.gridCol();
            if (index >= 0 && index < blocks.size()) {
                gridRenderer.clearTile(blocks.get(index));
            }
        }

        if (impact.gameOver()) {
            log.info("Bird dead! Game Over!");
        }

        bulletRenderer.removeBullet(bulletView, gamePane);
    }

    /**
     * Start the enemy AI loop on a virtual thread.
     */
    private void startEnemyLoop() {
        Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    CountDownLatch latch = new CountDownLatch(1);

                    Platform.runLater(() -> {
                        try {
                            // Try spawning
                            enemyManager.trySpawn(gamePane);

                            // Tick all enemies → get new bullets
                            List<Bullet> newBullets = enemyManager.tick(gameMap);

                            // Fire each enemy bullet
                            for (Bullet bullet : newBullets) {
                                fireEnemyBullet(bullet);
                            }
                        } catch (Exception e) {
                            log.error("Enemy loop error", e);
                        } finally {
                            latch.countDown();
                        }
                    });

                    latch.await();
                    Thread.sleep(GameConfig.ENEMY_TICK_MS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }
}
