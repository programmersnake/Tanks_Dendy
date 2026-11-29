package com.dkostin.dendy.model;

/**
 * Active collectable power-up item on the battlefield. Pure Java — no JavaFX dependency.
 */
public class PowerUp {

    private final double x;
    private final double y;
    private final PowerUpType type;
    private final long expiresAtMs;
    private boolean collected;

    public PowerUp(double x, double y, PowerUpType type, long expiresAtMs) {
        this.x = x;
        this.y = y;
        this.type = type;
        this.expiresAtMs = expiresAtMs;
        this.collected = false;
    }

    public boolean isExpired(long nowMs) {
        return collected || nowMs >= expiresAtMs;
    }

    public boolean isExpiringSoon(long nowMs) {
        long remaining = expiresAtMs - nowMs;
        return remaining > 0 && remaining <= 3000L;
    }

    public RectBounds bounds() {
        return new RectBounds(x, y, GameConfig.POWERUP_SIZE, GameConfig.POWERUP_SIZE);
    }

    public void collect() {
        this.collected = true;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public PowerUpType getType() { return type; }
    public long getExpiresAtMs() { return expiresAtMs; }
    public boolean isCollected() { return collected; }
}
