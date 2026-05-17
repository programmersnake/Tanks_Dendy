package com.dkostin.dendy.model;

/**
 * Mutable bullet state. Pure Java — no JavaFX dependency.
 */
public class Bullet {

    private double x;
    private double y;
    private final Direction direction;
    private final int speed;
    private boolean alive;

    public Bullet(double x, double y, Direction direction, int speed) {
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.speed = speed;
        this.alive = true;
    }

    /** Create a bullet spawned from a tank. */
    public static Bullet fromTank(Tank tank) {
        double bx = tank.getX();
        double by = tank.getY();
        int halfTank = GameConfig.TANK_SIZE / 2;

        switch (tank.getDirection()) {
            case UP -> { bx += halfTank + 1; }
            case DOWN -> { bx += halfTank + 1; by += halfTank; }
            case RIGHT -> { bx += halfTank; by += halfTank; }
            case LEFT -> { by += halfTank; }
        }

        return new Bullet(bx, by, tank.getDirection(), GameConfig.DEFAULT_BULLET_SPEED);
    }

    /** Advance bullet one tick. */
    public void move() {
        x += direction.getDx() * speed;
        y += direction.getDy() * speed;
    }

    /** Check if bullet has left the game area. */
    public boolean isOutOfBounds() {
        return x <= 0 || x >= GameConfig.GRID_PIXELS
            || y <= 0 || y >= GameConfig.GRID_PIXELS;
    }

    public void kill() { alive = false; }

    // --- Getters ---

    public double getX() { return x; }
    public double getY() { return y; }
    public Direction getDirection() { return direction; }
    public int getSpeed() { return speed; }
    public boolean isAlive() { return alive; }
}
