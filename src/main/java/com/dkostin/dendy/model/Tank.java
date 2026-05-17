package com.dkostin.dendy.model;

/**
 * Mutable tank state. Pure Java — no JavaFX dependency.
 * Used for both player tanks and enemy tanks.
 */
public class Tank {

    private double x;
    private double y;
    private Direction direction;
    private int speed;
    private int power;
    private int shotCooldownMs;
    private long lastShotTime;
    private boolean alive;

    public Tank(double x, double y, Direction direction, int speed, int power, int shotCooldownMs) {
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.speed = speed;
        this.power = power;
        this.shotCooldownMs = shotCooldownMs;
        this.lastShotTime = 0;
        this.alive = true;
    }

    /** Creates a player tank with default stats at the given position. */
    public static Tank createPlayer(double x, double y) {
        return new Tank(x, y, Direction.UP,
                GameConfig.DEFAULT_PLAYER_SPEED,
                GameConfig.DEFAULT_PLAYER_POWER,
                GameConfig.DEFAULT_SHOT_COOLDOWN_MS);
    }

    /** Creates an enemy tank at the given spawn position. */
    public static Tank createEnemy(double x, double y) {
        return new Tank(x, y, Direction.DOWN,
                GameConfig.ENEMY_SPEED,
                GameConfig.ENEMY_POWER,
                GameConfig.ENEMY_SHOT_COOLDOWN_MS);
    }

    public boolean canShoot() {
        return alive && System.currentTimeMillis() - lastShotTime >= shotCooldownMs;
    }

    public void recordShot() {
        lastShotTime = System.currentTimeMillis();
    }

    public double nextX() {
        return x + direction.getDx() * speed;
    }

    public double nextY() {
        return y + direction.getDy() * speed;
    }

    public void applyMove() {
        x += direction.getDx() * speed;
        y += direction.getDy() * speed;
    }

    public void undoMove() {
        x -= direction.getDx() * speed;
        y -= direction.getDy() * speed;
    }

    public void kill() { alive = false; }

    // --- Getters and Setters ---

    public double getX() { return x; }
    public double getY() { return y; }
    public void setX(double x) { this.x = x; }
    public void setY(double y) { this.y = y; }

    public Direction getDirection() { return direction; }
    public void setDirection(Direction direction) { this.direction = direction; }

    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }

    public int getPower() { return power; }
    public void setPower(int power) { this.power = power; }

    public int getShotCooldownMs() { return shotCooldownMs; }
    public long getLastShotTime() { return lastShotTime; }
    public boolean isAlive() { return alive; }
}
