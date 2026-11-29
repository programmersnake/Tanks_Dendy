package com.dkostin.dendy.model;

import java.util.List;

/**
 * Mutable tank state supporting 1P/2P star-upgrade progression, ice momentum drift,
 * multi-HP armored enemies, and the 2x2-cell Twin-Turret Mega-Tank Boss.
 * Pure Java — no JavaFX or wall-clock dependency.
 */
public class Tank {

    private double x;
    private double y;
    private Direction direction;
    private int speed;
    private int bulletSpeed;
    private int power;
    private int shotCooldownMs;
    private final int sizePx;

    private final BulletOwner owner;
    private final PlayerId playerId;
    private final EnemyType enemyType;
    private boolean bonusCarrier;

    private int hitPoints;
    private final int maxHitPoints;
    private int upgradeTier;
    private int killsTowardNextTier;

    // Ice momentum slide state
    private Direction iceSlideDirection;
    private int iceSlideTicksRemaining;

    private long lastShotTimeMs;
    private boolean hasFiredOnce;
    private long shieldUntilMs;
    private boolean alive;

    public Tank(double x, double y, Direction direction, int speed, int power, int shotCooldownMs) {
        this(
            x, y, direction, speed, GameConfig.DEFAULT_BULLET_SPEED, power, shotCooldownMs,
            GameConfig.TANK_SIZE, BulletOwner.PLAYER, PlayerId.PLAYER_1, null, 1, false
        );
    }

    public Tank(
            double x,
            double y,
            Direction direction,
            int speed,
            int bulletSpeed,
            int power,
            int shotCooldownMs,
            int sizePx,
            BulletOwner owner,
            PlayerId playerId,
            EnemyType enemyType,
            int maxHitPoints,
            boolean bonusCarrier) {
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.speed = speed;
        this.bulletSpeed = bulletSpeed;
        this.power = power;
        this.shotCooldownMs = shotCooldownMs;
        this.sizePx = sizePx;
        this.owner = owner;
        this.playerId = playerId;
        this.enemyType = enemyType;
        this.maxHitPoints = Math.max(1, maxHitPoints);
        this.hitPoints = this.maxHitPoints;
        this.bonusCarrier = bonusCarrier;
        this.upgradeTier = 0;
        this.killsTowardNextTier = 0;
        this.iceSlideTicksRemaining = 0;
        this.lastShotTimeMs = 0L;
        this.hasFiredOnce = false;
        this.shieldUntilMs = 0L;
        this.alive = true;
    }

    public static Tank createPlayer(double x, double y) {
        return createPlayer(x, y, PlayerId.PLAYER_1);
    }

    public static Tank createPlayer(double x, double y, PlayerId playerId) {
        return new Tank(
            x,
            y,
            Direction.UP,
            GameConfig.DEFAULT_PLAYER_SPEED,
            GameConfig.DEFAULT_BULLET_SPEED,
            GameConfig.DEFAULT_PLAYER_POWER,
            GameConfig.DEFAULT_SHOT_COOLDOWN_MS,
            GameConfig.TANK_SIZE,
            BulletOwner.PLAYER,
            playerId,
            null,
            1,
            false
        );
    }

    public static Tank createEnemy(double x, double y) {
        return createEnemy(x, y, EnemyType.BASIC, false);
    }

    public static Tank createEnemy(double x, double y, EnemyType type, boolean bonusCarrier) {
        return new Tank(
            x,
            y,
            Direction.DOWN,
            type.getSpeed(),
            type.getBulletSpeed(),
            type.getPower(),
            type.getShotCooldownMs(),
            type.getSizePx(),
            BulletOwner.ENEMY,
            null,
            type,
            type.getMaxHitPoints(),
            bonusCarrier
        );
    }

    public boolean isPlayer() {
        return owner == BulletOwner.PLAYER;
    }

    public boolean isBoss() {
        return enemyType == EnemyType.BOSS;
    }

    public boolean isBossEnraged() {
        return isBoss() && hitPoints > 0 && hitPoints <= maxHitPoints / 2;
    }

    public boolean promoteUpgradeTier() {
        if (owner != BulletOwner.PLAYER || upgradeTier >= GameConfig.MAX_UPGRADE_TIER) {
            return false;
        }
        setUpgradeTier(upgradeTier + 1);
        return true;
    }

    public void setUpgradeTier(int tier) {
        this.upgradeTier = Math.clamp(tier, 0, GameConfig.MAX_UPGRADE_TIER);
        switch (this.upgradeTier) {
            case 0 -> {
                this.bulletSpeed = GameConfig.DEFAULT_BULLET_SPEED;
                this.shotCooldownMs = GameConfig.DEFAULT_SHOT_COOLDOWN_MS;
                this.power = GameConfig.DEFAULT_PLAYER_POWER;
            }
            case 1 -> {
                this.bulletSpeed = 7;
                this.shotCooldownMs = 440;
                this.power = GameConfig.DEFAULT_PLAYER_POWER;
            }
            case 2 -> {
                this.bulletSpeed = 7;
                this.shotCooldownMs = 280;
                this.power = GameConfig.DEFAULT_PLAYER_POWER;
            }
            case 3 -> {
                this.bulletSpeed = 8;
                this.shotCooldownMs = 260;
                this.power = GameConfig.POWER_TO_DESTROY_METAL;
            }
        }
    }

    public boolean recordEnemyKillForXp() {
        if (owner != BulletOwner.PLAYER || upgradeTier >= GameConfig.MAX_UPGRADE_TIER) {
            return false;
        }
        killsTowardNextTier++;
        if (killsTowardNextTier >= GameConfig.KILLS_PER_AUTO_UPGRADE) {
            killsTowardNextTier = 0;
            return promoteUpgradeTier();
        }
        return false;
    }

    public int applyDamage(int damageAmount) {
        if (!alive) {
            return 0;
        }
        if (owner == BulletOwner.PLAYER && upgradeTier >= GameConfig.MAX_UPGRADE_TIER) {
            setUpgradeTier(upgradeTier - 1);
            return hitPoints;
        }
        boolean wasEnraged = isBossEnraged();
        hitPoints = Math.max(0, hitPoints - Math.max(1, damageAmount));
        if (hitPoints == 0) {
            alive = false;
        } else if (isBoss() && !wasEnraged && isBossEnraged()) {
            // Phase 2 Boss Overdrive: faster treads, rapid twin steel-piercing cannons!
            this.speed = 2;
            this.shotCooldownMs = 650;
            this.bulletSpeed = 7;
            this.power = GameConfig.POWER_TO_DESTROY_METAL;
        }
        return hitPoints;
    }

    // --- Ice Momentum Drift ---

    public void chargeIceMomentum(Direction dir) {
        this.iceSlideDirection = dir;
        this.iceSlideTicksRemaining = GameConfig.ICE_SLIDE_TICKS;
    }

    public boolean consumeIceSlideTick() {
        if (iceSlideTicksRemaining <= 0 || iceSlideDirection == null) {
            return false;
        }
        iceSlideTicksRemaining--;
        return true;
    }

    public void clearIceMomentum() {
        this.iceSlideTicksRemaining = 0;
        this.iceSlideDirection = null;
    }

    public boolean canShoot(long nowMs) {
        if (!alive) {
            return false;
        }
        return !hasFiredOnce || (nowMs - lastShotTimeMs) >= shotCooldownMs;
    }

    public void recordShot(long nowMs) {
        this.lastShotTimeMs = nowMs;
        this.hasFiredOnce = true;
    }

    public boolean isShielded(long nowMs) {
        return alive && nowMs < shieldUntilMs;
    }

    public void grantShield(long untilMs) {
        this.shieldUntilMs = Math.max(this.shieldUntilMs, untilMs);
    }

    public void respawn(double spawnX, double spawnY, Direction spawnDirection, long shieldUntilMs) {
        this.x = spawnX;
        this.y = spawnY;
        this.direction = spawnDirection;
        this.alive = true;
        this.hitPoints = this.maxHitPoints;
        this.killsTowardNextTier = 0;
        clearIceMomentum();
        setUpgradeTier(0);
        this.hasFiredOnce = false;
        this.lastShotTimeMs = 0L;
        this.shieldUntilMs = shieldUntilMs;
    }

    public double nextX() {
        return nextX(speed);
    }

    public double nextX(int step) {
        return x + direction.getDx() * step;
    }

    public double nextY() {
        return nextY(speed);
    }

    public double nextY(int step) {
        return y + direction.getDy() * step;
    }

    public void applyMove() {
        applyMove(speed);
    }

    public void applyMove(int step) {
        x += direction.getDx() * step;
        y += direction.getDy() * step;
    }

    public void undoMove() {
        x -= direction.getDx() * speed;
        y -= direction.getDy() * speed;
    }

    public RectBounds bounds() {
        return new RectBounds(x, y, sizePx, sizePx);
    }

    public RectBounds boundsAt(double candidateX, double candidateY) {
        return new RectBounds(candidateX, candidateY, sizePx, sizePx);
    }

    public void kill() {
        hitPoints = 0;
        clearIceMomentum();
        alive = false;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public void setX(double x) { this.x = x; }
    public void setY(double y) { this.y = y; }

    public Direction getDirection() { return direction; }
    public void setDirection(Direction direction) { this.direction = direction; }

    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }

    public int getBulletSpeed() { return bulletSpeed; }
    public void setBulletSpeed(int bulletSpeed) { this.bulletSpeed = bulletSpeed; }

    public int getPower() { return power; }
    public void setPower(int power) { this.power = power; }

    public int getShotCooldownMs() { return shotCooldownMs; }
    public int getSizePx() { return sizePx; }
    public BulletOwner getOwner() { return owner; }
    public PlayerId getPlayerId() { return playerId; }
    public EnemyType getEnemyType() { return enemyType; }
    public boolean isBonusCarrier() { return bonusCarrier; }
    public void consumeBonusCarrier() { this.bonusCarrier = false; }

    public int getHitPoints() { return hitPoints; }
    public int getMaxHitPoints() { return maxHitPoints; }
    public int getUpgradeTier() { return upgradeTier; }
    public int getKillsTowardNextTier() { return killsTowardNextTier; }

    public Direction getIceSlideDirection() { return iceSlideDirection; }
    public int getIceSlideTicksRemaining() { return iceSlideTicksRemaining; }

    public long getLastShotTimeMs() { return lastShotTimeMs; }
    public long getShieldUntilMs() { return shieldUntilMs; }
    public boolean isAlive() { return alive; }

    /**
     * Spawn twin parallel shells for the 2x2 Mega-Tank Boss, or a single centered shell for normal tanks.
     */
    public List<Bullet> fireProjectiles() {
        if (!isBoss()) {
            return List.of(Bullet.fromTank(this));
        }
        double offsetA = sizePx * 0.28;
        double offsetB = sizePx * 0.72;
        Direction dir = this.direction;

        double x1, y1, x2, y2;
        switch (dir) {
            case UP -> {
                x1 = x + offsetA; y1 = y;
                x2 = x + offsetB; y2 = y;
            }
            case DOWN -> {
                x1 = x + offsetA; y1 = y + sizePx;
                x2 = x + offsetB; y2 = y + sizePx;
            }
            case LEFT -> {
                x1 = x; y1 = y + offsetA;
                x2 = x; y2 = y + offsetB;
            }
            default -> {
                x1 = x + sizePx; y1 = y + offsetA;
                x2 = x + sizePx; y2 = y + offsetB;
            }
        }
        RectBounds insetFootprint = new RectBounds(
            x + 2, y + 2, Math.max(1, sizePx - 4), Math.max(1, sizePx - 4)
        );
        return List.of(
            new Bullet(x1, y1, dir, bulletSpeed, owner, playerId, power, insetFootprint),
            new Bullet(x2, y2, dir, bulletSpeed, owner, playerId, power, insetFootprint)
        );
    }
}
