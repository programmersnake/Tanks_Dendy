package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.random.RandomGenerator;

/**
 * Pure headless game world coordinator supporting 1P & 2P Co-op, Ice momentum drift,
 * destructible Bridge collapse over water, 2x2 Mega-Tank Boss stages, 0★..3★ leveling,
 * 6 battlefield power-ups, and end-of-stage {@link StageTally} with 2P MVP bonus.
 */
@Slf4j
public class GameSession {

    private final int levelNumber;
    private final GameMode gameMode;
    private final GameMap gameMap;
    private final RandomGenerator random;
    private final CollisionDetector collisionDetector;
    private final BulletPhysics bulletPhysics;
    private final EnemyManager enemyManager;

    private final Tank player1Tank;
    private final Tank player2Tank;

    private final List<Bullet> activeBullets = new ArrayList<>();
    private final List<PowerUp> activePowerUps = new ArrayList<>();

    private final Map<EnemyType, Integer> p1KillsByType = new EnumMap<>(EnemyType.class);
    private final Map<EnemyType, Integer> p2KillsByType = new EnumMap<>(EnemyType.class);
    private int p1StagePoints = 0;
    private int p2StagePoints = 0;
    private StageTally finalStageTally;

    private GameState state = GameState.PLAYING;
    private int player1Lives;
    private int player2Lives;
    private int player1Score;
    private int player2Score;

    private long nextPeriodicPowerUpMs = GameConfig.POWERUP_PERIODIC_DROP_MS;
    private long fortressExpiresAtMs = 0L;
    private boolean fortressActive = false;

    public GameSession(int levelNumber, GameMap gameMap) {
        this(
            levelNumber,
            gameMap,
            CampaignProgress.fresh(GameMode.SINGLE_PLAYER),
            new Random(),
            EnemyManager.defaultEnemiesForStage(levelNumber),
            GameConfig.ENEMY_SPAWN_PORTAL_MS
        );
    }

    public GameSession(int levelNumber, GameMap gameMap, CampaignProgress progress) {
        this(
            levelNumber,
            gameMap,
            progress,
            new Random(),
            EnemyManager.defaultEnemiesForStage(levelNumber),
            GameConfig.ENEMY_SPAWN_PORTAL_MS
        );
    }

    /** Deterministic single-player constructor used by headless unit tests (0ms portal lead). */
    public GameSession(
            int levelNumber,
            GameMap gameMap,
            RandomGenerator random,
            int initialLives,
            int totalEnemies) {
        this(
            levelNumber,
            gameMap,
            new CampaignProgress(GameMode.SINGLE_PLAYER, initialLives, 0, 0, 0, 0, 0),
            random,
            totalEnemies,
            0L
        );
    }

    public GameSession(
            int levelNumber,
            GameMap gameMap,
            CampaignProgress progress,
            RandomGenerator random,
            int totalEnemies,
            long portalLeadTimeMs) {
        this.levelNumber = levelNumber;
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.gameMode = progress.mode();
        this.random = Objects.requireNonNull(random, "random");
        this.collisionDetector = new CollisionDetector();
        this.bulletPhysics = new BulletPhysics(collisionDetector);
        EnemyAI enemyAI = new EnemyAI(collisionDetector, random);
        this.enemyManager = new EnemyManager(
            gameMap.getEnemySpawnPositions(),
            collisionDetector,
            enemyAI,
            totalEnemies,
            levelNumber,
            portalLeadTimeMs
        );

        this.player1Lives = progress.player1Lives();
        this.player1Score = progress.player1Score();
        this.player1Tank = Tank.createPlayer(
            gameMap.getPlayerSpawnX(), gameMap.getPlayerSpawnY(), PlayerId.PLAYER_1
        );
        this.player1Tank.setUpgradeTier(progress.player1UpgradeTier());
        if (this.player1Lives <= 0) {
            this.player1Tank.kill();
        }

        if (gameMode.isTwoPlayer()) {
            this.player2Lives = progress.player2Lives();
            this.player2Score = progress.player2Score();
            this.player2Tank = Tank.createPlayer(
                gameMap.getPlayer2SpawnX(), gameMap.getPlayer2SpawnY(), PlayerId.PLAYER_2
            );
            this.player2Tank.setUpgradeTier(progress.player2UpgradeTier());
            if (this.player2Lives <= 0) {
                this.player2Tank.kill();
            }
        } else {
            this.player2Lives = 0;
            this.player2Score = 0;
            this.player2Tank = null;
        }
    }

    public List<GameEvent> update(long nowMs, Direction p1MoveDir, boolean p1Fire) {
        return update(nowMs, p1MoveDir, p1Fire, null, false);
    }

    public List<GameEvent> update(
            long nowMs,
            Direction p1MoveDir,
            boolean p1Fire,
            Direction p2MoveDir,
            boolean p2Fire) {
        if (state != GameState.PLAYING) {
            return List.of();
        }

        List<GameEvent> events = new ArrayList<>();

        // 0. Check temporary base steel-fortress expiration
        if (fortressActive && nowMs >= fortressExpiresAtMs) {
            fortressActive = false;
            for (GridPos pos : gameMap.fortifyBaseRing(TileType.BLOCKS)) {
                events.add(new GameEvent.TileUpdated(pos, gameMap.getTileAt(pos.col(), pos.row())));
            }
        }

        // 1. Player 1 & Player 2 movement (including slippery ICE drift!) + firing
        List<Tank> livingTanks = collectLivingTanks();
        processPlayerInput(player1Tank, p1MoveDir, p1Fire, nowMs, livingTanks, events);
        if (player2Tank != null) {
            processPlayerInput(player2Tank, p2MoveDir, p2Fire, nowMs, livingTanks, events);
        }

        // 2. Power-up periodic air-drops, expirations, and player pickups
        updatePowerUps(nowMs, events);
        if (state != GameState.PLAYING) {
            return events;
        }

        // 3. Enemy spawn portal & AI tick (respects TIME_FREEZE and Boss 2x2 spawns)
        List<Tank> activeTanksForTick = collectLivingTanks();
        enemyManager.trySpawn(nowMs, activeTanksForTick, gameMap).ifPresent(enemy -> {
            activeTanksForTick.add(enemy);
            events.add(new GameEvent.EnemySpawned(enemy));
        });

        List<Bullet> enemyBullets = enemyManager.tick(gameMap, nowMs, activeTanksForTick);
        for (Bullet eb : enemyBullets) {
            activeBullets.add(eb);
            events.add(new GameEvent.BulletSpawned(eb));
        }

        // 4. Bullet movement, mid-air cancellation, tank hits, and sub-brick/bridge impacts
        stepBullets(nowMs, events);

        return events;
    }

    private void processPlayerInput(
            Tank tank,
            Direction moveDir,
            boolean fireRequested,
            long nowMs,
            List<Tank> livingTanks,
            List<GameEvent> events) {
        if (tank == null || !tank.isAlive()) {
            return;
        }
        if (moveDir != null) {
            tank.setDirection(moveDir);
            boolean moved = collisionDetector.tryMoveWithCornerSlide(tank, gameMap, livingTanks);
            if (moved && collisionDetector.isTankOnIce(tank, gameMap)) {
                tank.chargeIceMomentum(moveDir);
            } else if (!collisionDetector.isTankOnIce(tank, gameMap)) {
                tank.clearIceMomentum();
            }
        } else if (collisionDetector.isTankOnIce(tank, gameMap) && tank.consumeIceSlideTick()) {
            Direction slideDir = tank.getIceSlideDirection();
            Direction facing = tank.getDirection();
            tank.setDirection(slideDir);
            if (collisionDetector.canTankMoveByStep(tank, 1, gameMap, livingTanks)) {
                tank.applyMove(1);
            } else {
                tank.clearIceMomentum();
            }
            tank.setDirection(facing);
        } else {
            tank.clearIceMomentum();
        }

        if (fireRequested && tank.canShoot(nowMs)) {
            tank.recordShot(nowMs);
            for (Bullet bullet : tank.fireProjectiles()) {
                activeBullets.add(bullet);
                events.add(new GameEvent.BulletSpawned(bullet));
            }
        }
    }

    private void updatePowerUps(long nowMs, List<GameEvent> events) {
        if (nowMs >= nextPeriodicPowerUpMs) {
            nextPeriodicPowerUpMs = nowMs + GameConfig.POWERUP_PERIODIC_DROP_MS;
            if (activePowerUps.size() < 2) {
                spawnRandomPowerUp(nowMs, events);
            }
        }

        Iterator<PowerUp> it = activePowerUps.iterator();
        while (it.hasNext()) {
            PowerUp item = it.next();
            if (item.isExpired(nowMs)) {
                it.remove();
                events.add(new GameEvent.PowerUpRemoved(item));
                continue;
            }

            Tank collector = null;
            if (collisionDetector.checkTankVsPowerUp(player1Tank, item, nowMs)) {
                collector = player1Tank;
            } else if (collisionDetector.checkTankVsPowerUp(player2Tank, item, nowMs)) {
                collector = player2Tank;
            }

            if (collector != null) {
                item.collect();
                it.remove();
                applyPowerUp(collector, item, nowMs, events);
                if (state != GameState.PLAYING) {
                    return;
                }
            }
        }
    }

    public PowerUp spawnPowerUpAt(
            double x, double y, PowerUpType type, long nowMs, List<GameEvent> events) {
        PowerUp powerUp = new PowerUp(x, y, type, nowMs + GameConfig.POWERUP_LIFETIME_MS);
        activePowerUps.add(powerUp);
        if (events != null) {
            events.add(new GameEvent.PowerUpSpawned(powerUp));
        }
        return powerUp;
    }

    private void spawnRandomPowerUp(long nowMs, List<GameEvent> events) {
        collisionDetector.findRandomPassableCellForPowerUp(gameMap, random).ifPresent(cell -> {
            PowerUpType[] types = PowerUpType.values();
            PowerUpType chosen = types[random.nextInt(types.length)];
            double px = cell.pixelX() + (GameConfig.CELL_SIZE - GameConfig.POWERUP_SIZE) * 0.5;
            double py = cell.pixelY() + (GameConfig.CELL_SIZE - GameConfig.POWERUP_SIZE) * 0.5;
            spawnPowerUpAt(px, py, chosen, nowMs, events);
        });
    }

    private void applyPowerUp(
            Tank collector, PowerUp item, long nowMs, List<GameEvent> events) {
        PlayerId pid = collector.getPlayerId();
        awardScore(pid, 100);

        events.add(new GameEvent.PowerUpCollected(pid, item));
        events.add(new GameEvent.PowerUpRemoved(item));
        events.add(new GameEvent.ImpactEffect(
            item.getX() + GameConfig.POWERUP_SIZE * 0.5,
            item.getY() + GameConfig.POWERUP_SIZE * 0.5,
            Direction.UP,
            GameEvent.ImpactKind.POWERUP_PICKUP
        ));

        switch (item.getType()) {
            case STAR -> {
                if (collector.promoteUpgradeTier()) {
                    events.add(new GameEvent.PlayerUpgraded(pid, collector.getUpgradeTier()));
                }
            }
            case TIME_FREEZE ->
                enemyManager.freezeUntil(nowMs + GameConfig.TIME_FREEZE_DURATION_MS);
            case SHIELD ->
                collector.grantShield(nowMs + GameConfig.SHIELD_PICKUP_DURATION_MS);
            case EXTRA_LIFE -> {
                if (pid == PlayerId.PLAYER_2) {
                    player2Lives++;
                } else {
                    player1Lives++;
                }
            }
            case FORTRESS -> {
                fortressActive = true;
                fortressExpiresAtMs = nowMs + GameConfig.FORTRESS_DURATION_MS;
                for (GridPos pos : gameMap.fortifyBaseRing(TileType.METAL)) {
                    events.add(new GameEvent.TileUpdated(pos, gameMap.getTileAt(pos.col(), pos.row())));
                }
            }
            case GRENADE -> {
                List<Tank> doomed = new ArrayList<>(enemyManager.getActiveEnemies());
                for (Tank enemy : doomed) {
                    if (enemy.isBoss()) {
                        // Grenade deals massive 5-HP blast to Mega-Boss rather than trivial instant-kill!
                        int rem = enemy.applyDamage(5);
                        if (rem > 0) {
                            events.add(new GameEvent.EnemyDamaged(enemy, rem));
                            continue;
                        }
                    }
                    destroyEnemyAndCredit(enemy, pid, Direction.UP, events);
                }
                if (enemyManager.allEnemiesDefeated()) {
                    transitionTo(GameState.VICTORY, events);
                }
            }
        }
    }

    private void stepBullets(long nowMs, List<GameEvent> events) {
        cancelOpposingBullets(events);

        for (Bullet bullet : activeBullets) {
            if (!bullet.isAlive()) {
                continue;
            }
            processSingleBulletStep(bullet, nowMs, events);
            if (state != GameState.PLAYING) {
                break;
            }
        }

        if (state == GameState.PLAYING) {
            cancelOpposingBullets(events);
        }

        activeBullets.removeIf(b -> !b.isAlive());
    }

    private void cancelOpposingBullets(List<GameEvent> events) {
        for (int i = 0; i < activeBullets.size(); i++) {
            Bullet a = activeBullets.get(i);
            if (!a.isAlive()) continue;
            for (int j = i + 1; j < activeBullets.size(); j++) {
                Bullet b = activeBullets.get(j);
                if (!b.isAlive()) continue;
                if (collisionDetector.checkBulletVsBullet(a, b)) {
                    a.kill();
                    b.kill();
                    double midX = (a.getX() + b.getX()) * 0.5;
                    double midY = (a.getY() + b.getY()) * 0.5;
                    events.add(new GameEvent.ImpactEffect(
                        midX, midY, a.getDirection(), GameEvent.ImpactKind.BULLET_CLASH
                    ));
                    events.add(new GameEvent.BulletRemoved(a));
                    events.add(new GameEvent.BulletRemoved(b));
                    break;
                }
            }
        }
    }

    private void processSingleBulletStep(Bullet bullet, long nowMs, List<GameEvent> events) {
        if (resolveBulletVsTanks(bullet, nowMs, events)) {
            return;
        }

        BulletPhysics.BulletImpact impact =
            bulletPhysics.processTick(bullet, gameMap, bullet.getPower());

        if (impact.hit()) {
            double maxCoord = gameMap.getPixelSize() - 2.0;
            double clampedX = Math.clamp(bullet.getX(), 2.0, maxCoord);
            double clampedY = Math.clamp(bullet.getY(), 2.0, maxCoord);

            if (impact.affectedCells().isEmpty()) {
                events.add(new GameEvent.ImpactEffect(
                    clampedX, clampedY, bullet.getDirection(), GameEvent.ImpactKind.METAL_SPARK
                ));
            } else {
                for (GridPos cell : impact.affectedCells()) {
                    TileType updatedTile = gameMap.getTileAt(cell.col(), cell.row());
                    events.add(new GameEvent.TileUpdated(cell, updatedTile));
                    if (updatedTile == TileType.WATER) {
                        // A destructible BRIDGE just collapsed into WATER — drown centered tanks
                        // and nudge partially overhanging tanks safely onto solid bank!
                        resolveTanksOnCollapsedBridge(cell, bullet, nowMs, events);
                    }
                }

                GameEvent.ImpactKind kind = switch (impact.hitTile()) {
                    case BLOCKS, BRIDGE -> GameEvent.ImpactKind.BRICK_DEBRIS;
                    case BIRD -> GameEvent.ImpactKind.BASE_EXPLOSION;
                    default -> GameEvent.ImpactKind.METAL_SPARK;
                };
                events.add(new GameEvent.ImpactEffect(
                    clampedX, clampedY, bullet.getDirection(), kind
                ));

                if (impact.gameOver()) {
                    GridPos hitPos = new GridPos(impact.gridCol(), impact.gridRow());
                    events.add(new GameEvent.BaseDestroyed(hitPos));
                    transitionTo(GameState.GAME_OVER, events);
                    log.info("Base destroyed on level {}! Game Over.", levelNumber);
                }
            }

            events.add(new GameEvent.BulletRemoved(bullet));
            return;
        }

        resolveBulletVsTanks(bullet, nowMs, events);
    }

    private void resolveTanksOnCollapsedBridge(
            GridPos waterCell, Bullet sourceBullet, long nowMs, List<GameEvent> events) {
        RectBounds cellRect = new RectBounds(
            waterCell.pixelX(), waterCell.pixelY(), GameConfig.CELL_SIZE, GameConfig.CELL_SIZE
        );
        PlayerId crediter = sourceBullet.getSourcePlayerId() != null
            ? sourceBullet.getSourcePlayerId()
            : PlayerId.PLAYER_1;

        // 1. Resolve Enemy Tanks (Center on collapsed bridge -> sink; Partial edge overlap -> nudge onto bank)
        List<Tank> enemySnapshot = new ArrayList<>(enemyManager.getActiveEnemies());
        for (Tank enemy : enemySnapshot) {
            if (!collisionDetector.doesTankInsetOverlapCell(enemy, waterCell)) {
                continue;
            }
            double cx = enemy.getX() + enemy.getSizePx() * 0.5;
            double cy = enemy.getY() + enemy.getSizePx() * 0.5;
            if (cellRect.containsPoint(cx, cy)) {
                destroyEnemyAndCredit(enemy, crediter, sourceBullet.getDirection(), events);
            } else if (!collisionDetector.tryNudgeTankOutOfCell(enemy, waterCell, gameMap, collectLivingTanks())) {
                destroyEnemyAndCredit(enemy, crediter, sourceBullet.getDirection(), events);
            }
        }

        // 2. Resolve Player 1 & Player 2 Tanks (Center -> drown & respawn (-1 life); Partial -> nudge onto bank)
        resolvePlayerOnCollapsedBridge(player1Tank, PlayerId.PLAYER_1, waterCell, cellRect, nowMs, events);
        if (player2Tank != null && state == GameState.PLAYING) {
            resolvePlayerOnCollapsedBridge(player2Tank, PlayerId.PLAYER_2, waterCell, cellRect, nowMs, events);
        }

        if (enemyManager.allEnemiesDefeated() && state == GameState.PLAYING) {
            transitionTo(GameState.VICTORY, events);
        }
    }

    private void resolvePlayerOnCollapsedBridge(
            Tank player,
            PlayerId playerId,
            GridPos waterCell,
            RectBounds cellRect,
            long nowMs,
            List<GameEvent> events) {
        if (player == null || !player.isAlive() || !collisionDetector.doesTankInsetOverlapCell(player, waterCell)) {
            return;
        }
        double cx = player.getX() + player.getSizePx() * 0.5;
        double cy = player.getY() + player.getSizePx() * 0.5;

        if (cellRect.containsPoint(cx, cy)) {
            drownPlayerInWater(player, playerId, nowMs, events);
        } else if (!collisionDetector.tryNudgeTankOutOfCell(player, waterCell, gameMap, collectLivingTanks())) {
            drownPlayerInWater(player, playerId, nowMs, events);
        }
    }

    private void drownPlayerInWater(
            Tank targetPlayer, PlayerId playerId, long nowMs, List<GameEvent> events) {
        double cx = targetPlayer.getX() + targetPlayer.getSizePx() * 0.5;
        double cy = targetPlayer.getY() + targetPlayer.getSizePx() * 0.5;
        events.add(new GameEvent.ImpactEffect(
            cx, cy, Direction.DOWN, GameEvent.ImpactKind.TANK_EXPLOSION
        ));
        decrementLifeAndRespawnOrGameOver(targetPlayer, playerId, nowMs, events);
    }

    private boolean resolveBulletVsTanks(Bullet bullet, long nowMs, List<GameEvent> events) {
        if (!bullet.isAlive()) {
            return true;
        }

        if (bullet.getOwner() == BulletOwner.PLAYER) {
            Tank teammate = (bullet.getSourcePlayerId() == PlayerId.PLAYER_2) ? player1Tank : player2Tank;
            if (teammate != null && collisionDetector.checkBulletVsTank(bullet, teammate)) {
                bullet.kill();
                events.add(new GameEvent.ImpactEffect(
                    bullet.getX(), bullet.getY(), bullet.getDirection(), GameEvent.ImpactKind.METAL_SPARK
                ));
                events.add(new GameEvent.BulletRemoved(bullet));
                return true;
            }

            Tank hitEnemy = collisionDetector.checkBulletVsEnemies(
                bullet, enemyManager.getActiveEnemies()
            );
            if (hitEnemy != null) {
                bullet.kill();
                events.add(new GameEvent.BulletRemoved(bullet));

                if (hitEnemy.isBonusCarrier()) {
                    hitEnemy.consumeBonusCarrier();
                    spawnRandomPowerUp(nowMs, events);
                }

                int damage = bullet.getPower() >= GameConfig.POWER_TO_DESTROY_METAL ? 2 : 1;
                int remainingHp = hitEnemy.applyDamage(damage);

                if (remainingHp > 0) {
                    events.add(new GameEvent.ImpactEffect(
                        bullet.getX(), bullet.getY(), bullet.getDirection(), GameEvent.ImpactKind.METAL_SPARK
                    ));
                    events.add(new GameEvent.EnemyDamaged(hitEnemy, remainingHp));
                    return true;
                }

                PlayerId shooterId = bullet.getSourcePlayerId() != null
                    ? bullet.getSourcePlayerId()
                    : PlayerId.PLAYER_1;
                destroyEnemyAndCredit(hitEnemy, shooterId, bullet.getDirection(), events);

                if (enemyManager.allEnemiesDefeated()) {
                    transitionTo(GameState.VICTORY, events);
                    log.info("Level {} cleared! Total score: {}", levelNumber, getScore());
                }
                return true;
            }
        } else if (bullet.getOwner() == BulletOwner.ENEMY) {
            if (collisionDetector.checkBulletVsTank(bullet, player1Tank)) {
                handleEnemyBulletHitPlayer(bullet, player1Tank, PlayerId.PLAYER_1, nowMs, events);
                return true;
            }
            if (player2Tank != null && collisionDetector.checkBulletVsTank(bullet, player2Tank)) {
                handleEnemyBulletHitPlayer(bullet, player2Tank, PlayerId.PLAYER_2, nowMs, events);
                return true;
            }
        }
        return false;
    }

    private void destroyEnemyAndCredit(
            Tank enemy, PlayerId shooterId, Direction impactDir, List<GameEvent> events) {
        double cx = enemy.getX() + enemy.getSizePx() * 0.5;
        double cy = enemy.getY() + enemy.getSizePx() * 0.5;
        EnemyType type = enemy.getEnemyType() != null ? enemy.getEnemyType() : EnemyType.BASIC;
        int pts = type.getScoreValue();

        enemyManager.removeEnemy(enemy);
        awardScore(shooterId, pts);
        recordKillInTally(shooterId, type);

        Tank shooterTank = (shooterId == PlayerId.PLAYER_2 && player2Tank != null)
            ? player2Tank
            : player1Tank;
        if (shooterTank.recordEnemyKillForXp()) {
            events.add(new GameEvent.PlayerUpgraded(shooterId, shooterTank.getUpgradeTier()));
        }

        events.add(new GameEvent.ImpactEffect(
            cx, cy, impactDir,
            enemy.isBoss() ? GameEvent.ImpactKind.BASE_EXPLOSION : GameEvent.ImpactKind.TANK_EXPLOSION
        ));
        events.add(new GameEvent.EnemyDestroyed(enemy, pts));
    }

    private void recordKillInTally(PlayerId shooterId, EnemyType type) {
        if (shooterId == PlayerId.PLAYER_2 && gameMode.isTwoPlayer()) {
            p2KillsByType.merge(type, 1, Integer::sum);
        } else {
            p1KillsByType.merge(type, 1, Integer::sum);
        }
    }

    private void handleEnemyBulletHitPlayer(
            Bullet bullet,
            Tank targetPlayer,
            PlayerId playerId,
            long nowMs,
            List<GameEvent> events) {
        bullet.kill();
        events.add(new GameEvent.BulletRemoved(bullet));

        if (targetPlayer.isShielded(nowMs)) {
            events.add(new GameEvent.ImpactEffect(
                bullet.getX(), bullet.getY(), bullet.getDirection(), GameEvent.ImpactKind.METAL_SPARK
            ));
            return;
        }

        if (targetPlayer.getUpgradeTier() >= GameConfig.MAX_UPGRADE_TIER) {
            targetPlayer.applyDamage(1);
            targetPlayer.grantShield(nowMs + 800L);
            events.add(new GameEvent.ImpactEffect(
                bullet.getX(), bullet.getY(), bullet.getDirection(), GameEvent.ImpactKind.METAL_SPARK
            ));
            events.add(new GameEvent.PlayerUpgraded(playerId, targetPlayer.getUpgradeTier()));
            return;
        }

        double cx = targetPlayer.getX() + targetPlayer.getSizePx() * 0.5;
        double cy = targetPlayer.getY() + targetPlayer.getSizePx() * 0.5;
        events.add(new GameEvent.ImpactEffect(
            cx, cy, bullet.getDirection(), GameEvent.ImpactKind.TANK_EXPLOSION
        ));
        decrementLifeAndRespawnOrGameOver(targetPlayer, playerId, nowMs, events);
    }

    private void decrementLifeAndRespawnOrGameOver(
            Tank targetPlayer, PlayerId playerId, long nowMs, List<GameEvent> events) {
        int remainingLives;
        if (playerId == PlayerId.PLAYER_2) {
            player2Lives = Math.max(0, player2Lives - 1);
            remainingLives = player2Lives;
        } else {
            player1Lives = Math.max(0, player1Lives - 1);
            remainingLives = player1Lives;
        }

        if (remainingLives <= 0) {
            targetPlayer.kill();
        } else {
            double sx = (playerId == PlayerId.PLAYER_2)
                ? gameMap.getPlayer2SpawnX()
                : gameMap.getPlayerSpawnX();
            double sy = (playerId == PlayerId.PLAYER_2)
                ? gameMap.getPlayer2SpawnY()
                : gameMap.getPlayerSpawnY();
            targetPlayer.respawn(sx, sy, Direction.UP, nowMs + GameConfig.PLAYER_SPAWN_SHIELD_MS);
            events.add(new GameEvent.PlayerRespawned(playerId, targetPlayer));
        }

        boolean allPlayersOut = !isAnyPlayerAlive();
        events.add(new GameEvent.PlayerHit(playerId, remainingLives, allPlayersOut));

        if (allPlayersOut) {
            transitionTo(GameState.GAME_OVER, events);
            log.info("All players out of lives on level {}! Game Over.", levelNumber);
        }
    }

    private boolean isAnyPlayerAlive() {
        boolean p1Alive = player1Tank.isAlive() && player1Lives > 0;
        boolean p2Alive = player2Tank != null && player2Tank.isAlive() && player2Lives > 0;
        return p1Alive || p2Alive;
    }

    private void awardScore(PlayerId playerId, int points) {
        if (playerId == PlayerId.PLAYER_2 && gameMode.isTwoPlayer()) {
            player2Score += points;
            p2StagePoints += points;
        } else {
            player1Score += points;
            p1StagePoints += points;
        }
    }

    public CampaignProgress exportNextStageProgress() {
        int nextP1Lives = Math.max(1, player1Lives);
        int nextP1Tier = player1Tank.isAlive() ? player1Tank.getUpgradeTier() : 0;
        int nextP2Lives = gameMode.isTwoPlayer() ? Math.max(1, player2Lives) : 0;
        int nextP2Tier = (player2Tank != null && player2Tank.isAlive()) ? player2Tank.getUpgradeTier() : 0;
        return new CampaignProgress(
            gameMode,
            nextP1Lives,
            nextP1Tier,
            player1Score,
            nextP2Lives,
            nextP2Tier,
            player2Score
        );
    }

    public boolean togglePause() {
        if (state == GameState.PLAYING) {
            state = GameState.PAUSED;
            return true;
        } else if (state == GameState.PAUSED) {
            state = GameState.PLAYING;
            return true;
        }
        return false;
    }

    private void transitionTo(GameState nextState, List<GameEvent> events) {
        if (this.state != nextState) {
            this.state = nextState;
            if (nextState == GameState.VICTORY || nextState == GameState.GAME_OVER) {
                finalizeStageTally(nextState == GameState.VICTORY);
            }
            events.add(new GameEvent.StateChanged(nextState));
        }
    }

    private void finalizeStageTally(boolean victory) {
        PlayerId mvp = null;
        int bonus = 0;
        if (victory && gameMode.isTwoPlayer() && (p1StagePoints > 0 || p2StagePoints > 0)) {
            if (p1StagePoints > p2StagePoints) {
                mvp = PlayerId.PLAYER_1;
                bonus = GameConfig.COOP_MVP_BONUS_SCORE;
                player1Score += bonus;
            } else if (p2StagePoints > p1StagePoints) {
                mvp = PlayerId.PLAYER_2;
                bonus = GameConfig.COOP_MVP_BONUS_SCORE;
                player2Score += bonus;
            }
        }
        this.finalStageTally = new StageTally(
            levelNumber,
            gameMode,
            p1KillsByType,
            p2KillsByType,
            p1StagePoints,
            p2StagePoints,
            mvp,
            bonus,
            getScore()
        );
    }

    public StageTally getStageTally() {
        if (finalStageTally != null) {
            return finalStageTally;
        }
        return new StageTally(
            levelNumber, gameMode, p1KillsByType, p2KillsByType,
            p1StagePoints, p2StagePoints, null, 0, getScore()
        );
    }

    private List<Tank> collectLivingTanks() {
        List<Tank> tanks = new ArrayList<>(enemyManager.getActiveEnemies().size() + 2);
        if (player1Tank.isAlive()) {
            tanks.add(player1Tank);
        }
        if (player2Tank != null && player2Tank.isAlive()) {
            tanks.add(player2Tank);
        }
        for (Tank enemy : enemyManager.getActiveEnemies()) {
            if (enemy.isAlive()) {
                tanks.add(enemy);
            }
        }
        return tanks;
    }

    public int getLevelNumber() { return levelNumber; }
    public GameMode getGameMode() { return gameMode; }
    public GameMap getGameMap() { return gameMap; }
    public Tank getPlayerTank() { return player1Tank; }
    public Tank getPlayer2Tank() { return player2Tank; }
    public EnemyManager getEnemyManager() { return enemyManager; }
    public List<Bullet> getActiveBullets() { return Collections.unmodifiableList(activeBullets); }
    public List<PowerUp> getActivePowerUps() { return Collections.unmodifiableList(activePowerUps); }
    public GameState getState() { return state; }

    public int getPlayerLives() { return player1Lives; }
    public int getPlayer2Lives() { return player2Lives; }
    public int getPlayer1Score() { return player1Score; }
    public int getPlayer2Score() { return player2Score; }
    public int getScore() { return player1Score + player2Score; }

    public boolean isFortressActive(long nowMs) {
        return fortressActive && nowMs < fortressExpiresAtMs;
    }

    public long getRemainingFortressMs(long nowMs) {
        return fortressActive ? Math.max(0L, fortressExpiresAtMs - nowMs) : 0L;
    }
}
